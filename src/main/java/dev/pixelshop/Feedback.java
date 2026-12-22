package dev.pixelshop;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Feedback {
    static final Canvas card=new Canvas();
    static Map<String,String> lines=Map.of();
    static long start;
    static Appearance theme;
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
    public static void saved(int w,int h) { saved(describe(Pixelshop.current,w,h)); }
    static void saved(Map<String,String> fields) {
        lines=fields;
        start=System.nanoTime();
        theme=null;
    }
    private static void paint(Appearance style) {
        int h=46+lines.size()*17;
        card.begin(270,h,540,h*2,style);
        card.panel(4,4,262,h-10);
        card.mark(26,24);
        card.text("Screenshot saved",48,24,14,style.accent,true,0);
        int y=44;
        for(var entry:lines.entrySet()) {
            card.text(entry.getKey(),17,y,12,style.sub,false,0);
            String s=entry.getValue();
            if(s.length()>20) s=s.substring(0,19)+"…";
            card.text(s,252,y,12,style.text,true,1);
            y+=17;
        }
        card.end();
        theme=style;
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
        if(!o.details || lines.isEmpty()) return;
        if(theme!=g.appearance || card.texture==null) paint(g.appearance);
        double s=Math.min(.61,Math.min((w-12.)/270,(h-12.)/card.height));
        int cw=(int)(270*s),ch=(int)(card.height*s);
        gui.pose().pushMatrix();
        gui.pose().translate((o.corner&1)==0?w-cw-5:5,o.corner<2?5:h-ch-5);
        card.display(gui,cw,ch);
        gui.pose().popMatrix();
    }
}
