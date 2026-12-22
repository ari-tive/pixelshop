package dev.pixelshop;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class Library {
    record Look(int[] values,int[] fx,String lut) {}
    static final String suffix=".look.json";
    static Path destination(String name) throws IOException {
        if(name.isBlank() || name.length()>48) throw new IOException("Use 1–48 characters");
        if(Grade.presets.keySet().stream().anyMatch(name::equalsIgnoreCase) || name.equalsIgnoreCase("Custom"))
            throw new IOException("That name is reserved");
        return file(name);
    }
    static Path file(String name) throws IOException {
        if(!name.equals(name.strip()) || name.endsWith(".") || name.chars().anyMatch(c->c<32 || "<>:\"/\\|?*".indexOf(c)>=0))
            throw new IOException("Choose a valid file name");
        return Cube.path(name+suffix);
    }
    static void save(String name,Grade g) throws IOException {
        Files.writeString(destination(name),Grade.gson.toJson(new Look(g.values,g.fx,g.lut)),StandardOpenOption.CREATE_NEW);
    }
    static Grade read(String name) throws IOException {
        if(Grade.presets.containsKey(name)) return Grade.presets.get(name).copy();
        return decode(file(name),name);
    }
    static Grade decode(Path path,String name) throws IOException {
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS) || Files.size(path)>1048576) throw new IOException("Choose a JSON file up to 1 MB");
        try {
            var obj=com.google.gson.JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            if(!obj.has("values")) {
                if(!obj.has("saturation") || !obj.has("exposure")) throw new IOException("Choose a Pixel Shop preset or config");
                var g=new Grade();
                g.read(obj);
                if(obj.has("fx")) g.fx=Effects.read(obj.get("fx"));
                if(obj.has("lut")) g.lut=obj.get("lut").getAsString();
                g.name=name;
                return g;
            }
            return decodeLook(Grade.gson.fromJson(obj,Look.class),name);
        } catch(RuntimeException ex) {throw new IOException("Invalid preset data",ex);}
    }
    static Grade decodeLook(Look data,String name) throws IOException {
        Grade g=new Grade();
        if(data.values.length!=160) throw new IOException("Unsupported preset");
        g.set(15,data.values[15]);
        for(int i=0;i<160;i++) g.set(i,data.values[i]);
        if(data.fx!=null) g.fx=Effects.read(Grade.gson.toJsonTree(data.fx));
        g.lut=Objects.requireNonNullElse(data.lut,"");
        g.name=name;
        return g;
    }
    static List<String> entries(String extension) {
        try(var stream=Files.list(Files.createDirectories(Cube.folder))) {
            return stream.filter(p->Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)).map(p->p.getFileName().toString())
                .filter(n->n.toLowerCase(Locale.ROOT).endsWith(extension)).sorted().toList();
        } catch(IOException ex) { return List.of(); }
    }
    static void apply(Grade dest,Grade src) {
        dest.values=src.values.clone();
        dest.fx=src.fx.clone();
        dest.lut=src.lut;
        dest.name=src.name;
    }
    static List<String> contexts(Minecraft mc) {
        if(mc.level==null || mc.player==null) return List.of();
        var pos=mc.player.blockPosition();
        var result=new ArrayList<String>();
        if(mc.getCurrentServer()!=null) result.add("Server "+mc.getCurrentServer().ip);
        else if(mc.getSingleplayerServer()!=null) result.add("World "+mc.getSingleplayerServer().getWorldData().getLevelName());
        mc.level.getBiome(pos).unwrapKey().ifPresent(k->result.add("Biome "+k.identifier()));
        result.add("Weather "+(mc.level.isThundering()?"Thunder":mc.level.isRaining()?"Rain":"Clear"));
        result.add("Time "+(Math.floorMod(mc.level.getOverworldClockTime(),24000)<13000?"Day":"Night"));
        result.add("Dimension "+mc.level.dimension().identifier());
        return result;
    }
    static Grade base,from,to;
    static String active="";
    static int ticks,progress;
    static void tick(Minecraft mc) {
        Grade g=Pixelshop.current;
        Options o=g.options;
        if(mc.gui.screen()!=null) return;
        if(!o.pro() || !o.profiles || mc.level==null) {
            if(base!=null) apply(g,base);
            base=from=to=null; active=""; return;
        }
        if(ticks++%20==0) {
            String key=contexts(mc).stream().map(o.rules::get).filter(Objects::nonNull).findFirst().orElse("");
            if(!key.equals(active)) {
                active=key;
                try {
                    if(base==null) base=g.copy();
                    to=key.isEmpty()?base:read(key);
                    from=g.copy();
                    progress=0;
                } catch(Exception e) { mc.gui.hud.setOverlayMessage(Component.literal("Preset unavailable: "+key),false); }
            }
        }
        if(to==null) return;
        float t=Math.min(1f,++progress/(float)Math.max(1,20*o.transition));
        if(t==1) { apply(g,to); to=from=null; }
        else {
            for(int i=0;i<160;i++) g.set(i,Math.round(from.values[i]+(to.values[i]-from.values[i])*t));
            for(int i=0;i<22;i++) g.fx[i]=Math.round(from.fx[i]+(to.fx[i]-from.fx[i])*t);
        }
    }
}
