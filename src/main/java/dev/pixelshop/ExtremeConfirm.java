package dev.pixelshop;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.nio.file.Files;
import java.util.Locale;
import static dev.pixelshop.Canvas.alpha;

final class ExtremeConfirm extends Screen {
    private final Canvas ui=new Canvas();
    private final Grade grade;
    private final long minutes;
    private final String space;
    private int hover=-2;
    private int x,y,w,h;
    ExtremeConfirm(Minecraft mc,Grade g) {
        super(Component.literal("Experimental screenshot"));
        grade=g;
        var o=g.options;
        minutes=Math.ceilDiv(Capture.estimate(mc,o.width(g),o.height(g)),60);
        String free;
        try {
            var dir=Files.createDirectories(PhotoStorage.directory(o));
            free=String.format(Locale.ROOT,"%.2f GB free",Files.getFileStore(dir).getUsableSpace()/1e9);
        } catch(Exception ex) { free="Free space unknown"; }
        space=free;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void extractBackground(GuiGraphicsExtractor gui,int x,int y,float t) {}
    private int hit(double mx,double my) {
        if(w==0 || h==0) return -1;
        double u=(mx-x)*440/w,v=(my-y)*252/h;
        if(v<193 || v>229) return -1;
        return u>=24 && u<211?0:u>=222 && u<416?1:-1;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if(e.button()!=0) return false;
        int option=hit(e.x(),e.y());
        if(option<0) return false;
        onClose();
        if(option==1 && minecraft.player!=null) Capture.schedule(minecraft);
        return true;
    }
    @Override public void removed() {ui.close();}
    @Override public void extractRenderState(GuiGraphicsExtractor gui,int mx,int my,float t) {
        w=Math.min(320,Math.min(width-10,(height-10)*440/252));h=w*252/440;
        x=(width-w)/2;y=(height-h)/2;
        int hot=hit(mx,my);
        if(hot!=hover || ui.texture==null) {
            hover=hot;
            var o=grade.options;
            var p=new Palette(grade);
            ui.begin(440,252,880,504,p);
            ui.panel(5,5,430,240);
            ui.text("EXPERIMENTAL    /    "+o.extreme+"K",26,30,12,p.accent,true,0);
            ui.text(o.width(grade)+" × "+o.height(grade)+" px",26,59,22,p.text,true,0);
            ui.text("Movement locks for about "+minutes+" min. Esc cancels.",26,90,14,p.text,true,0);
            ui.text("The server keeps running in multiplayer.",26,111,13,p.sub,false,0);
            double raw=3.0*o.width(grade)*o.height(grade)*(o.original?2:1);
            ui.text(String.format(Locale.ROOT,"%s   ·   %.1f GB before compression",space,raw/1e9),26,140,13,p.text,false,0);
            ui.text((o.original?"Graded + original":"One graded PNG")+"   ·   Some viewers cannot open this size.",26,161,12,p.sub,false,0);
            ui.box(24,193,187,36,9,alpha(p.text,hot==0?52:24));
            ui.center("Cancel",117,211,14,p.text,true);
            ui.box(222,193,194,36,9,alpha(p.accent,hot==1?220:255));
            ui.center("Start countdown",319,211,14,p.onAccent,true);
            ui.end();
        }
        gui.fill(0,0,width,height,0x77000000);
        gui.pose().pushMatrix();
        gui.pose().translate(x,y);
        ui.display(gui,w,h);
        gui.pose().popMatrix();
    }
}
