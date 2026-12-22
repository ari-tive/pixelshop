package dev.pixelshop;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;

import java.awt.Color;
import java.io.IOException;
import java.util.*;

final class Editor extends Screen {
    private static final int WHITE=0xffeff3f8, DIM=0xffabb4c2, BLUE=0xff70b5ff, PANEL=0xff25272c;
    private static final List<String> tabs=new ArrayList<>(Grade.pages.keySet());
    private final Screen parent;
    final Histogram histogram=new Histogram();
    boolean showHistogram;
    private final Grade original=Pixelshop.current.copy();
    private final Deque<Grade> undo=new ArrayDeque<>(), redo=new ArrayDeque<>();
    private final List<Hit> hits=new ArrayList<>();
    private record Hit(int x,int y,int w,int h,Runnable action) {}
    private GuiGraphicsExtractor draw;
    private int left, mx, my, scroll, focused=-1, dragging=-1, wheel=-1, wheelX,wheelY;
    private boolean saved, doubleClick,openingGallery;
    private String page="Light", error="";
    private static Grade grade() { return Pixelshop.current; }
    Editor(Screen parent) {
        super(Component.literal("pixelshop"));
        this.parent=parent;
    }
    private void checkpoint() {
        undo.push(grade().copy());
        if (undo.size()>80) undo.removeLast();
        redo.clear();
    }
    private void history(Deque<Grade> from,Deque<Grade> to) {
        if (!from.isEmpty()) { to.push(grade()); Pixelshop.current=from.pop(); }
    }
    private void preset(String name) {
        checkpoint();
        int size=grade().resolution;
        Pixelshop.current=Grade.presets.get(name).copy();
        grade().resolution=size;
        if (page.equals("Presets")) select("Color");
    }
    private void select(String tab) { page=tab; scroll=0; focused=-1; }
    private void done() {
        try { grade().save(); saved=true; onClose(); }
        catch (IOException ex) { error="Could not save pixelshop.json"; }
    }
    @Override public void onClose() { minecraft.gui.setScreen(parent); }
    @Override public void removed() {
        Pixelshop.compare=false;
        if (!saved && !openingGallery) Pixelshop.current=original;
        openingGallery=false;
    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int x,int y,float t) {}
    private void text(String label,int x,int y,int color) { draw.text(font,label,x,y,color,false); }
    private void button(int x,int y,int w,String label,boolean active,Runnable action) {
        boolean hover=mx>=x && mx<x+w && my>=y && my<y+16;
        draw.fill(x,y,x+w,y+16,active?0xff275488:hover?0xff494e58:0xff33363d);
        text(label,x+(w-font.width(label))/2,y+4,active?0xffffffff:hover?BLUE:WHITE);
        hits.add(new Hit(x,y,w,16,action));
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float t) {
        draw=g; mx=x; my=y; hits.clear();
        left=width-Math.clamp(width/3,204,278);
        int w=width-left;
        g.fill(0,0,width,23,0xff191b1f);
        g.fill(left,23,width,height-24,PANEL);
        g.fill(0,height-24,width,height,0xff191b1f);
        text("pixelshop",7,8,BLUE);
        button(65,4,91,grade().name+" v",page.equals("Presets"),()->select("Presets"));
        button(width-155,4,46,"Undo",false,()->history(undo,redo));
        button(width-106,4,46,"Redo",false,()->history(redo,undo));
        button(width-57,4,52,"Reset",false,()->preset("Neutral"));
        for(int i=0;i<tabs.size();i++) {
            String tab=tabs.get(i);
            button(left+3+i%3*((w-4)/3),26+i/3*18,(w-4)/3-2,tab,tab.equals(page),()->select(tab));
        }
        button(5,height-64,80,"Screenshots",false,()->{
            openingGallery=true;
            minecraft.gui.setScreen(new Gallery(this));
        });
        if(minecraft.level!=null) button(5,height-44,60,"RGB",showHistogram,()->showHistogram=!showHistogram);
        if(showHistogram && minecraft.level!=null) histogram.draw(g);
        int top=101, bottom=height-26;
        if (page.equals("Presets")) {
            int i=0;
            for (String name:Grade.presets.keySet()) {
                button(left+4+i%2*(w/2),top+18*(i/2),w/2-7,name,name.equals(grade().name),()->preset(name));
                i++;
            }
        } else {
            List<Integer> ids=Grade.pages.get(page);
            int extra=page.equals("Grading")?76:page.equals("Curves")?63:0;
            scroll=Math.clamp(scroll,0,Math.max(0,top+extra+ids.size()*24-bottom));
            g.enableScissor(left,top,width,bottom);
            int row=top-scroll;
            if (page.equals("Grading")) {
                for(int i=0;i<4;i++) wheel(i,left+w*(2*i+1)/8,row+26);
            } else if (page.equals("Curves")) curves(row);
            row+=extra;
            for(int id:ids) {
                if(row<bottom && row+24>top) slider(id,row,top,bottom);
                row+=24;
            }
            g.disableScissor();
            if (row>bottom) text("v",width-8,bottom-9,BLUE);
        }
        button(5,height-20,60,"Compare",Pixelshop.compare,()->Pixelshop.compare=true);
        int col=70;
        for(int k:new int[]{4,8,32}) {
            button(col,height-20,32,k+"K",grade().resolution==k,()->grade().resolution=k);
            col+=34;
        }
        button(width-112,height-20,53,"Cancel",false,this::onClose);
        button(width-56,height-20,51,"Done",true,this::done);
        if (minecraft.level==null) text("Join a world to preview",6,32,DIM);
        if (!error.isEmpty()) text(error,5,height-36,0xffff7060);
    }
    private void curves(int y) {
        int[] colors={WHITE,0xffff7878,0xff71db90,BLUE};
        for(int c=0;c<4;c++) {
            int x=left+5+c*((width-left-6)/4);
            draw.fill(x,y,x+46,y+46,0xff15171a);
            for(int i=0;i<44;i++) {
                int segment=i/11, id=70+c*3+segment;
                int a=segment==0?0:grade().values[id-1], b=segment==3?255:grade().values[id];
                int h=y+44-(a+(b-a)*(i%11)/11)*43/255;
                draw.fill(x+1+i,h,x+2+i,h+2,colors[c]);
            }
            text(List.of("RGB","Red","Green","Blue").get(c),x+3,y+49,colors[c]);
        }
    }
    private void wheel(int i,int x,int y) {
        int id=19+i*3;
        for(int a=-20;a<=20;a+=2) for(int b=-20;b<=20;b+=2) {
            double r=Math.hypot(a,b);
            if (r<=20) draw.fill(x+a,y+b,x+a+2,y+b+2,Color.HSBtoRGB((float)(Math.atan2(b,a)/(2*Math.PI)),(float)r/20,.94f));
        }
        double angle=Math.toRadians(grade().values[id]),r=grade().values[id+1]/5.;
        int u=x+(int)(Math.cos(angle)*r),v=y+(int)(Math.sin(angle)*r);
        draw.fill(u-2,v-2,u+3,v+3,0xff111111);
        draw.fill(u-1,v-1,u+2,v+2,WHITE);
        String label=List.of("Dark","Mid","Light","All").get(i);
        text(label,x-font.width(label)/2,y+27,DIM);
        if (y+21>=101 && y-21<height-26)
            hits.add(new Hit(x-21,Math.max(y-21,101),43,Math.min(height-26,y+22)-Math.max(101,y-21),()->{
                checkpoint(); wheel=id; wheelX=x; wheelY=y; drag(mx,my);
            }));
    }
    private void slider(int id,int y,int top,int bottom) {
        Grade.Control c=Grade.controls.get(id);
        int x=left+10, w=width-x-14, n=grade().values[id];
        text(c.label(),x,y+2,focused==id?BLUE:WHITE);
        String value=c.format(n);
        text(value,x+w-font.width(value),y+2,n==c.start()?DIM:BLUE);
        int marker=x+w*(c.start()-c.min())/(c.max()-c.min());
        int handle=x+w*(n-c.min())/(c.max()-c.min());
        draw.fill(x,y+16,x+w,y+18,0xff595e68);
        if (c.max()==360 || id==12 || id==8 || id==9 || id==11) {
            for (int i=0;i<36;i++) {
                float pos=i/35f;
                int color=switch(id) {
                    case 8 -> Color.HSBtoRGB(pos<.5f?.61f:.11f,Math.abs(2*pos-1),.9f);
                    case 9 -> Color.HSBtoRGB(pos<.5f?.35f:.85f,Math.abs(2*pos-1),.9f);
                    case 11 -> Color.HSBtoRGB(.57f,pos,.9f);
                    default -> Color.HSBtoRGB(pos+(id==12?.5f:0f),.75f,.94f);
                };
                draw.fill(x+i*w/36,y+16,x+(i+1)*w/36,y+18,color);
            }
        }
        draw.fill(marker,y+14,marker+1,y+20,DIM);
        if (handle!=marker && c.max()!=360 && (id<8 || id>12)) draw.fill(Math.min(marker,handle),y+16,Math.max(marker,handle),y+18,BLUE);
        draw.fill(handle-2,y+13,handle+3,y+21,WHITE);
        hits.add(new Hit(x-4,Math.max(y,top),w+8,Math.min(bottom,y+24)-Math.max(y,top),()->{
            focused=id;
            if (doubleClick) { checkpoint(); grade().set(id,c.start()); }
            else if(my>=y+10) { checkpoint(); dragging=id; drag(mx,my); }
        }));
    }
    private void drag(double x,double y) {
        if (wheel>=0) {
            double a=x-wheelX,b=y-wheelY;
            grade().set(wheel,(int)Math.round((360+Math.toDegrees(Math.atan2(b,a)))%360));
            grade().set(wheel+1,(int)Math.round(5*Math.hypot(a,b)));
        } else if (dragging>=0) {
            var c=Grade.controls.get(dragging);
            grade().set(dragging,c.min()+(int)Math.round((c.max()-c.min())*(x-left-10)/(width-left-24)));
        }
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        mx=(int)e.x(); my=(int)e.y(); doubleClick=twice;
        if(e.button()==0) for(Hit h:hits) if(mx>=h.x && mx<h.x+h.w && my>=h.y && my<h.y+h.h) {
            h.action.run(); return true;
        }
        return false;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) { drag(e.x(),e.y()); return true; }
    @Override public boolean mouseReleased(MouseButtonEvent e) {
        dragging=wheel=-1; Pixelshop.compare=false; return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        scroll-=(int)Math.round(24*dy); return true;
    }
    @Override public boolean keyPressed(KeyEvent e) {
        if (focused>=0 && (e.key()==263 || e.key()==262)) {
            checkpoint(); grade().set(focused,grade().values[focused]+(e.key()==262?1:-1)); return true;
        }
        return super.keyPressed(e);
    }
}
