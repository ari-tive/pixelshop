package dev.pixelshop;

import java.awt.*;
import static org.lwjgl.opengl.GL33C.*;

final class TextMetrics {
    static final Font font=new Font(Font.SANS_SERIF,Font.PLAIN,10);
    static final java.awt.font.FontRenderContext context=new java.awt.font.FontRenderContext(null,true,true);
    int width(String s){return (int)Math.ceil(font.getStringBounds(s,context).getWidth());}
    String plainSubstrByWidth(String s,int width){return plainSubstrByWidth(s,width,false);}
    String plainSubstrByWidth(String s,int w,boolean back){
        while(!s.isEmpty() && width(s)>w) s=back?s.substring(1):s.substring(0,s.length()-1);
        return s;
    }
}

final class Overlay {
    static final TextMetrics font=new TextMetrics();
    final RenderTarget target;
    final int width,height;
    private DynamicTexture layer;
    private Graphics2D g;
    Overlay(RenderTarget target,int width,int height){this.target=target;this.width=width;this.height=height;}
    private Graphics2D graphics() {
        if(g==null) {
            layer=new DynamicTexture("overlay",width,height,true);
            g=layer.getPixels().createGraphics();
            g.setFont(TextMetrics.font);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        }
        return g;
    }
    void fill(int x,int y,int x2,int y2,int color) {
        graphics().setColor(new Color(color,true));g.fillRect(x,y,x2-x,y2-y);
    }
    void text(TextMetrics f,String text,int x,int y,int color,boolean... shadow) {
        graphics().setColor(new Color(color,true));g.drawString(text,x,y+9);
    }
    void centeredText(TextMetrics f,String s,int x,int y,int color){text(f,s,x-f.width(s)/2,y,color);}
    void setTooltipForNextFrame(String s,int x,int y){
        int u=Math.max(2,Math.min(width-font.width(s)-6,x+6));
        fill(u-2,y-15,u+font.width(s)+2,y-1,0xee171820);text(font,s,u,y-14,-1);
    }
    void flush(){
        if(g==null) return;
        g.dispose();g=null;layer.upload();
        paint(layer.id,0,0,width,height,false);layer.close();layer=null;
    }
    void paint(int id,int x,int y,int w,int h,boolean flip) {
        flush();
        glEnable(GL_BLEND);glBlendFuncSeparate(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
        Pixelshop.pass.draw(target,id,"photo",flip,0,x*target.width/width,(height-y-h)*target.height/height,
            w*target.width/width,h*target.height/height);
        glDisable(GL_BLEND);
    }
}
