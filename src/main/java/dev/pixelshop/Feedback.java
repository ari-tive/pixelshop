package dev.pixelshop;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Feedback {
    static java.nio.file.Path last;
    static Map<String,String> lines=Map.of();
    static long start;

    static Map<String,String> describe(Grade g,int w,int h) {
        var mc=Minecraft.getInstance();
        var data=new LinkedHashMap<String,String>();
        if(mc.player!=null && mc.level!=null) {
            var pos=mc.player.blockPosition();
            data.put("Coordinates",pos.toShortString());
            data.put("Dimension",mc.level.dimension().identifier().getPath());
            data.put("Yaw",Math.round(mc.player.getYRot())+"°");
            mc.level.getBiome(pos).unwrapKey().ifPresent(key->data.put("Biome",key.identifier().getPath()));
        }
        data.put("Exposure",Grade.controls.get(0).format(g.values[0]));
        data.put("Field of view",Math.round(mc.gameRenderer.mainCamera().getFov())+"°");
        data.put("Resolution",w+" × "+h);
        data.put("Preset",g.name);
        data.put("Date & time",LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
        data.put("Temperature",""+g.values[8]);
        data.put("Saturation",g.values[11]+"%");
        data.keySet().removeAll(g.options.hidden);
        return data;
    }
    public static void saved(java.nio.file.Path path,int w,int h) {
        saved(path,describe(Pixelshop.current,w,h));
    }
    static java.nio.file.Path side(java.nio.file.Path photo) {
        return photo.resolveSibling(photo.getFileName()+".pixelshop.json");
    }
    static Map<String,String> read(java.nio.file.Path photo) {
        var file=side(photo);
        var result=new LinkedHashMap<String,String>();
        try {
            if(java.nio.file.Files.isRegularFile(file,java.nio.file.LinkOption.NOFOLLOW_LINKS) && java.nio.file.Files.size(file)<16384) {
                var json=com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(file)).getAsJsonObject();
                for(String field:Options.fields) if(json.has(field)) result.put(field,json.get(field).getAsString());
            }
        } catch(Exception ignored) {}
        return result;
    }
    static void saved(java.nio.file.Path path,Map<String,String> fields) {
        lines=fields; last=path;
        start=System.nanoTime();
        if(fields.isEmpty()) return;
        try {
            java.nio.file.Files.writeString(side(path),Grade.gson.toJson(fields),java.nio.file.StandardOpenOption.CREATE_NEW);
        } catch(java.io.IOException ex) {
            Minecraft.getInstance().gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal("Saved photo without details"),false);
        }
    }
    static void stamp(java.awt.image.BufferedImage image,Map<String,String> values,Grade grade) {
        var bitmap=bitmap(image.getWidth(),image.getHeight(),values,grade);
        if(bitmap==null) return;
        int w=image.getWidth(),height=image.getHeight(),corner=grade.options.corner;
        int gap=Math.max(1,(int)(.018*Math.min(w,height)));
        var graphics=image.createGraphics();
        graphics.drawImage(bitmap,(corner&1)==0?w-bitmap.getWidth()-gap:gap,corner<2?gap:height-bitmap.getHeight()-gap,null);
        graphics.dispose();
    }
    static java.awt.image.BufferedImage bitmap(int w,int height,Map<String,String> values,Grade grade) {
        var lines=new LinkedHashMap<>(values);
        lines.keySet().removeAll(grade.options.hidden);
        if(lines.isEmpty()) return null;
        var style=new Palette(grade);
        int h=46+lines.size()*17;
        double scale=Math.min(w*.245/270,height*.34/h);
        int cw=Math.max(1,(int)(270*scale)),ch=Math.max(1,(int)(h*scale));

        var card=new Canvas();
        var bitmap=card.offline(270,h,cw,ch,style);
        card.panel(4,4,262,h-10);
        card.mark(26,24);
        card.text("pixelshop",48,24,14,style.accent,true,0);
        int y=44;
        for(var entry:lines.entrySet()) {
            card.text(entry.getKey(),17,y,12,style.sub,false,0);
            String s=entry.getValue();
            if(s.length()>20) s=s.substring(0,19)+"…";
            card.text(s,252,y,12,style.text,true,1);
            y+=17;
        }
        card.g.dispose();
        return bitmap;
    }
    public static void draw(GuiGraphicsExtractor gui) {
        var mc=Minecraft.getInstance();
        if(mc.gui.screen()!=null || Pixelshop.current==null) return;
        Grade g=Pixelshop.current;
        Options o=g.options;
        int w=mc.getWindow().getGuiScaledWidth(),h=mc.getWindow().getGuiScaledHeight();
        if(o.pro() && o.grid!=0) {
            double d=o.grid==1?1./3:o.grid==2?.382:.5;
            for(double f:new double[]{d,1-d}) {
                int x=(int)(w*f),y=(int)(h*f);
                gui.fill(x,0,x+1,h,0x88ffffff);
                gui.fill(0,y,w,y+1,0x88ffffff);
                if(d==.5) break;
            }
        }
        if(o.pro() && o.showFps) gui.text(mc.font,mc.getFps()+" FPS · "+Pixelshop.pass.label(),5,h-14,0xffffffff);
        double age=(System.nanoTime()-start)*1e-9;
        if(start==0 || age>o.seconds) return;
        if(o.flicker && age<.26 && !o.performance) {
            for(int i=0;i<16;i++) {
                int c=(int)(o.flash*2.3*(1-age/.26)*(1-i/16.))<<24|0xffffff;
                int x=w*i/80,y=h*i/80,u=w*(i+1)/80,v=h*(i+1)/80;
                gui.fill(x,y,w-x,v,c); gui.fill(x,h-v,w-x,h-y,c);
                gui.fill(x,v,u,h-v,c); gui.fill(w-u,v,w-x,h-v,c);
            }
        }
    }
}
