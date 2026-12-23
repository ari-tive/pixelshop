package dev.pixelshop;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.*;
import java.util.*;

final class Grade {
    record Control(String key, String label, int min, int max, int start, int units) {
        int clamp(int n) { return Math.clamp(n, min, max); }
        String format(int n) {
            if (units == 100) return String.format(Locale.ROOT, "%+.2f EV", n / 100.0);
            return (min < 0 && n > 0 ? "+" : "") + n + (max == 360 ? "°" : "");
        }
    }
    static final List<Control> controls = new ArrayList<>();
    static final Map<String,List<Integer>> pages = new LinkedHashMap<>();
    static final Map<String,Grade> presets = new LinkedHashMap<>();
    static final String[] bands = {"Red","Orange","Yellow","Green","Aqua","Blue","Purple","Magenta"};
    static final String[] zones = {"Shadow","Midtone","Highlight","Global"};
    static final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    static final Path file = FabricLoader.getInstance().getConfigDir().resolve("pixelshop.json");

    static void add(String page, String label, int min, int max, int start) {
        String key = label.substring(0,1).toLowerCase(Locale.ROOT) + label.substring(1).replace(" ","");
        pages.computeIfAbsent(page, k -> new ArrayList<>()).add(controls.size());
        controls.add(new Control(key,label,min,max,start,key.equals("exposure") ? 100 : 1));
    }
    static void signed(String page, String... names) {
        for (String name : names) add(page,name,-100,100,0);
    }
    static {
        add("Light","Exposure",-500,500,0);
        signed("Light","Brightness","Contrast","Highlights","Shadows","Whites","Blacks","Offset");
        signed("Color","Temperature","Tint","Vibrance");
        add("Color","Saturation",0,200,100);
        add("Color","Hue",-180,180,0);
        signed("Color","Lightness");
        add("Levels","Input Black",0,254,0);
        add("Levels","Input White",1,255,255);
        add("Levels","Gamma",10,300,100);
        add("Levels","Output Black",0,255,0);
        add("Levels","Output White",0,255,255);
        for (String zone : zones) {
            add("Grading",zone+" Hue",0,360,0);
            add("Grading",zone+" Saturation",0,100,0);
            signed("Grading",zone+" Luminance");
        }
        signed("Grading","Balance");
        add("Grading","Blending",0,100,50);
        for (String band : bands) signed("Mixer",band+" Hue",band+" Saturation",band+" Luminance");
        add("Filter","Filter Density",0,100,0);
        for (String ch : List.of("Red","Green","Blue")) add("Filter","Filter "+ch,0,255,255);
        add("Filter","Preserve Luminosity",0,1,1);
        signed("Effects","Vignette","Clarity","Texture","Dehaze");
        add("Effects","Grain",0,100,0);
        add("Effects","Invert",0,100,0);
        add("Effects","Posterize",0,32,0);
        add("Effects","Threshold",0,255,0);
        for (String ch : List.of("RGB","Red","Green","Blue"))
            for (int i=1;i<=3;i++) add("Curves",ch+" "+(25*i),0,255,i*64);
        for (String zone : List.of("Dark","Middle","Light"))
            signed("Balance",zone+" Red",zone+" Green",zone+" Blue");
        for (String out : List.of("Red","Green","Blue"))
            for (String in : List.of("Red","Green","Blue"))
                add("Channels",out+" from "+in,-200,200,out.equals(in)?100:0);
        for (String band : List.of("Reds","Yellows","Greens","Cyans","Blues","Magentas","Whites","Neutrals","Blacks"))
            signed("Selective",band+" Cyan",band+" Magenta",band+" Yellow",band+" Black");
        add("Mapping","Mono Mix",0,100,0);
        for(String band : List.of("Red","Yellow","Green","Cyan","Blue","Magenta"))
            signed("Mapping",band+" Gray");
        add("Mapping","Gradient Mix",0,100,0);
        for(String end : List.of("Start","End"))
            for(String channel : List.of("Red","Green","Blue"))
                add("Mapping",end+" "+channel,0,255,end.equals("Start")?0:255);
        add("Mapping","Colorize Hue",0,360,0);
        add("Mapping","Colorize Strength",0,100,0);
        add("Selective","Relative",0,1,0);
        add("Effects","Grain Size",1,8,1);
        add("Effects","Midpoint",0,100,50);
        add("Effects","Feather",1,100,100);
        add("Mixer","Point Hue",0,360,0);
        add("Mixer","Point Range",1,180,30);
        signed("Mixer","Point Shift","Point Chroma");
        if(controls.size()!=160) throw new IllegalStateException("Unexpected shader parameter count");
        try (var stream = Grade.class.getResourceAsStream("/assets/pixelshop/presets.json")) {
            var root = JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(stream))).getAsJsonObject();
            root.getAsJsonObject("presets").entrySet().forEach(e -> {
                Grade g = new Grade();
                g.read(e.getValue().getAsJsonObject());
                g.name = e.getKey();
                presets.put(g.name,g);
            });
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    String name = "Neutral";
    Options options=new Options();
    int[] fx=Effects.defaults.clone();
    String lut="";
    int resolution = 4;
    Appearance appearance=Appearance.Glass;
    boolean histogram=true;
    boolean includeGui;
    int[] values = controls.stream().mapToInt(Control::start).toArray();
    Grade copy() {
        Grade g = new Grade();
        g.name = name;
        g.options=options.copy();
        g.fx=fx.clone();
        g.lut=lut;
        g.resolution = resolution;
        g.appearance=appearance;
        g.histogram=histogram;
        g.includeGui=includeGui;
        g.values = values.clone();
        return g;
    }
    boolean neutral() {
        for (int i=0;i<values.length;i++) if (values[i]!=controls.get(i).start) return false;
        return true;
    }
    void set(int i, int n) {
        n = controls.get(i).clamp(n);
        if (i==14) n = Math.min(n,values[15]-1);
        if (i==15) n = Math.max(n,values[14]+1);
        if (values[i]!=n) { values[i]=n; name="Custom"; }
    }
    void read(JsonObject obj) {
        if (obj.has("filterColor")) {
            int rgb = Integer.decode(obj.get("filterColor").getAsString());
            obj.addProperty("filterRed",rgb>>16 & 255);
            obj.addProperty("filterGreen",rgb>>8 & 255);
            obj.addProperty("filterBlue",rgb & 255);
        }
        for (int i=0;i<values.length;i++) {
            Control c = controls.get(i);
            if (!obj.has(c.key)) continue;
            JsonPrimitive p = obj.getAsJsonPrimitive(c.key);
            set(i,p.isBoolean() ? (p.getAsBoolean()?1:0) : Math.round(p.getAsFloat()*c.units));
        }
    }
    static Grade load() {
        return load(file,file.resolveSibling("pixelshop-lite.json"));
    }
    static Grade load(Path primary,Path legacyLite) {
        boolean lite=!Files.exists(primary);
        Path source=lite?legacyLite:primary;
        if (Files.exists(source)) try {
            var obj = JsonParser.parseString(Files.readString(source)).getAsJsonObject();
            Grade g = new Grade();
            g.read(obj);
            if(obj.has("options")) {
                var settings=obj.getAsJsonObject("options");
                g.options=gson.fromJson(settings,Options.class);
                if(!settings.has("mode") && settings.has("professional") && settings.get("professional").getAsBoolean())
                    g.options.mode=Options.Mode.Professional;
            }
            if(lite) g.options.mode=Options.Mode.Lightweight;
            g.options.normalize();
            if(obj.has("fx")) g.fx=Effects.read(obj.get("fx"));
            if(obj.has("lut")) g.lut=obj.get("lut").getAsString();
            if(obj.has("appearance")) for(var look:Appearance.values())
                if(look.name().equals(obj.get("appearance").getAsString())) g.appearance=look;
            if(obj.has("histogram")) g.histogram=obj.get("histogram").getAsBoolean();
            if(obj.has("includeGui")) g.includeGui=obj.get("includeGui").getAsBoolean();
            int k = obj.get("resolution").getAsInt();
            if (k==8 || k==32) g.resolution=k;
            Grade preset = presets.get(obj.get("preset").getAsString());
            g.name = preset!=null && Arrays.equals(preset.values,g.values) ? preset.name : "Custom";
            if(g.options.pro() && preset==null && obj.has("preset")) {
                String name=obj.get("preset").getAsString();
                if(name.length()<=48) g.name=name;
            }
            return g;
        } catch (Exception e) { LoggerFactory.getLogger("pixelshop").warn("Cannot read settings",e); }
        return new Grade();
    }
    void save() throws IOException { save(file); }
    void save(Path file) throws IOException {
        JsonObject obj = new JsonObject();
        obj.addProperty("preset",name);
        obj.add("options",gson.toJsonTree(options));
        obj.add("fx",gson.toJsonTree(fx));
        obj.addProperty("lut",lut);
        obj.addProperty("resolution",resolution);
        obj.addProperty("appearance",appearance.name());
        obj.addProperty("histogram",histogram);
        obj.addProperty("includeGui",includeGui);
        for (int i=0;i<values.length;i++) {
            Control c=controls.get(i);
            obj.addProperty(c.key,(double)values[i]/c.units);
        }
        Path tmp=file.resolveSibling(file.getFileName()+".tmp");
        Files.writeString(tmp,gson.toJson(obj));
        Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
    }
}
