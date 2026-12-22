package dev.pixelshop;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.nio.ByteOrder;

final class Canvas implements AutoCloseable {
    private BufferedImage buffer;
    DynamicTexture texture;
    Graphics2D g;
    Appearance style;
    int width,height;
    private final Font regular=new Font(Font.SANS_SERIF,Font.PLAIN,12);
    private final Font bold=regular.deriveFont(Font.BOLD);
    void begin(int w,int h,int pixels,int lines,Appearance theme) {
        width=w; height=h; style=theme;
        if(buffer==null || buffer.getWidth()!=pixels || buffer.getHeight()!=lines) {
            close();
            buffer=new BufferedImage(pixels,lines,BufferedImage.TYPE_INT_ARGB);
            texture=new DynamicTexture("pixelshop editor",pixels,lines,false);
        }
        graphics(w,h,pixels,lines);
    }
    BufferedImage offline(int w,int h,int pixels,int lines,Appearance theme) {
        style=theme;
        buffer=new BufferedImage(pixels,lines,BufferedImage.TYPE_INT_ARGB);
        graphics(w,h,pixels,lines);
        return buffer;
    }
    private void graphics(int w,int h,int pixels,int lines) {
        g=buffer.createGraphics();
        g.setComposite(AlphaComposite.Clear);
        g.fillRect(0,0,pixels,lines);
        g.setComposite(AlphaComposite.SrcOver);
        g.scale((double)pixels/w,(double)lines/h);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }
    void end() {
        g.dispose();
        var out=texture.getPixels().getPixelBytes().order(ByteOrder.LITTLE_ENDIAN).asIntBuffer();
        int[] data=((DataBufferInt)buffer.getRaster().getDataBuffer()).getData();
        for(int pixel:data) out.put((pixel&0xff00ff00)|((pixel>>16)&255)|((pixel&255)<<16));
        texture.upload();
    }
    void display(GuiGraphicsExtractor gui,int w,int h) {
        gui.blit(texture.getTextureView(),RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),
            0,0,w,h,0,1,0,1);
    }
    @Override public void close() {
        if(texture!=null) texture.close();
        texture=null; buffer=null;
    }
    static Color alpha(int rgb,int a) { return new Color((rgb&0xffffff)|(a<<24),true); }
    void stroke(float w) { g.setStroke(new BasicStroke(w,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND)); }
    void line(int x,int y,int endX,int endY,Color c,float weight) {
        stroke(weight); g.setColor(c); g.drawLine(x,y,endX,endY);
    }
    void box(int x,int y,int w,int h,int r,Paint paint) {
        g.setPaint(paint); g.fillRoundRect(x,y,w,h,r*2,r*2);
    }
    void dot(int x,int y,int r,Color c) {
        g.setColor(c); g.fillOval(x-r,y-r,r*2,r*2);
    }
    void panel(int x,int y,int w,int h) {
        int radius=14;
        for(int i=3;i>0;i--) box(x-i,y+2-i,w+2*i,h+2*i,radius+i,alpha(0,16));
        box(x,y,w,h,radius,new GradientPaint(x,y,new Color(style.top,true),x+w/3f,y+h,new Color(style.base,true)));
        stroke(1);
        g.setPaint(new GradientPaint(x,y,alpha(0xffffff,95),x+w/2f,y+h,alpha(style.text,35)));
        g.drawRoundRect(x,y,w,h,radius*2,radius*2);
    }
    void text(String s,int x,int y,int size,int rgb,boolean strong,int align) {
        g.setFont((strong?bold:regular).deriveFont((float)size));
        var metrics=g.getFontMetrics();
        int dx=align==0?0:metrics.stringWidth(s)/align;
        g.setColor(new Color(rgb));
        g.drawString(s,x-dx,y+(metrics.getAscent()-metrics.getDescent())/2);
    }
    void label(String s,int x,int y) { text(s,x,y,12,style.text,false,0); }
    void center(String s,int x,int y,int size,int color,boolean strong) { text(s,x,y,size,color,strong,2); }
    void mark(int x,int y) {
        for(int i=0;i<7;i++) {
            var transform=g.getTransform();
            g.rotate(i*2*Math.PI/7,x,y);
            box(x-3,y-13,7,10,3,Color.getHSBColor(.53f+i/7f,.65f,1f));
            g.setTransform(transform);
        }
    }
    void icon(String key,int x,int y,int color) {
        var transform=g.getTransform();
        g.translate(x,y);
        g.setColor(new Color(color));
        stroke(1.45f);
        switch(key) {
            case "Light" -> {
                g.drawOval(-4,-4,8,8);
                for(int i=0;i<8;i++) { g.drawLine(6,0,8,0); g.rotate(Math.PI/4); }
            }
            case "Color" -> { g.drawOval(-7,-7,14,14); g.fillArc(-5,-5,10,10,-90,180); }
            case "Grading" -> { g.drawOval(-4,-7,8,8); g.drawOval(-8,-1,8,8); g.drawOval(0,-1,8,8); }
            case "Curves" -> { g.drawRoundRect(-7,-7,14,14,3,3); g.draw(new CubicCurve2D.Float(-7,6,5,6,-5,-6,7,-6)); }
            case "Levels","Histogram" -> { for(int i=-2;i<=2;i++) g.drawLine(i*3,6,i*3,new int[]{1,-4,-7,-1,-3}[i+2]); }
            case "Balance","Mixer" -> {
                for(int i=-1;i<=1;i++) { g.drawLine(-7,i*5,7,i*5); g.fillOval((i==0?3:-3)-2,i*5-2,4,4); }
            }
            case "Effects" -> g.drawPolygon(new int[]{0,2,7,2,0,-2,-7,-2},new int[]{-8,-2,0,2,8,2,0,-2},8);
            case "Filter" -> { g.drawOval(-7,-7,11,11); g.drawOval(-4,-4,11,11); }
            case "Selective" -> { g.drawOval(-6,-6,12,12); g.drawLine(-8,0,8,0); g.drawLine(0,-8,0,8); }
            case "Mapping" -> { for(int i=0;i<4;i++) { g.setColor(alpha(color,55+i*65)); g.fillRect(-7+4*i,-6,3,12); } }
            case "Channels" -> { for(int i=0;i<3;i++) g.drawRoundRect(-7+3*i,-7+3*i,9,9,2,2); }
            case "Photos" -> { g.drawRoundRect(-8,-6,16,12,3,3); g.drawOval(-4,-4,3,3); g.drawPolyline(new int[]{-7,-1,2,7},new int[]{5,1,-2,3},4); }
            case "Compare" -> { g.drawRoundRect(-8,-5,16,10,2,2); g.drawLine(0,-8,0,8); }
            case "Undo","Redo" -> {
                if(key.equals("Redo")) g.scale(-1,1);
                g.drawPolyline(new int[]{-3,-7,-3},new int[]{-7,-3,1},3);
                g.drawLine(-7,-3,2,-3); g.drawArc(-2,-3,9,9,-90,180); g.drawLine(2,6,-2,6);
            }
            case "Reset" -> {
                stroke(1.65f);
                g.draw(new Arc2D.Double(-6,-6,12,12,215,305,Arc2D.OPEN));
                g.drawPolyline(new int[]{-6,-6,-1},new int[]{-7,-2,-2},3);
            }
            case "Down" -> g.drawPolyline(new int[]{-4,0,4},new int[]{-2,2,-2},3);
        }
        g.setTransform(transform);
    }
}
