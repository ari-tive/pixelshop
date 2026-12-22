package dev.pixelshop;

import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.pipeline.RenderTarget;

final class Picker extends Screen {
    final Settings owner;
    final String tool;
    int x=-1,y;
    boolean waiting;
    Picker(Settings owner,String tool) {
        super(Component.literal(tool));
        this.owner=owner; this.tool=tool;
    }
    @Override public void onClose() { minecraft.gui.setScreen(owner.parent); }
    @Override public void extractBackground(GuiGraphicsExtractor gui,int x,int y,float t) {}
    @Override public void extractRenderState(GuiGraphicsExtractor gui,int x,int y,float t) {
        gui.centeredText(font,Component.literal(tool+" · Click scene to sample"),width/2,12,0xffffffff);
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice) {
        x=(int)event.x(); y=(int)event.y(); return true;
    }
    void sample(RenderTarget target) {
        if(waiting || x<0 && !tool.startsWith("Auto")) return;
        waiting=true;
        Screenshot.takeScreenshot(target,img->{
            try(img) {
                int w=img.getWidth(),h=img.getHeight();
                int rgb=img.getPixel(Math.clamp(x*w/width,0,w-1),Math.clamp(y*h/height,0,h-1));
                int r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;
                if(tool.startsWith("Auto")) {
                    int count=0;
                    r=g=b=0;
                    for(int j=0;j<h;j+=Math.max(1,h/80)) for(int i=0;i<w;i+=Math.max(1,w/120)) {
                        int p=img.getPixel(i,j);
                        r+=p>>16&255; g+=p>>8&255; b+=p&255; count++;
                    }
                    r/=count; g/=count; b/=count;
                }
                if(minecraft.gui.screen()!=this) return;
                Grade grade=owner.g;
                owner.parent.checkpoint();
                if(tool.equals("Auto exposure")) grade.set(0,(int)Math.round(100*Math.log(118/Math.max(1.,.213*r+.715*g+.072*b))/Math.log(2)));
                else if(tool.equals("Color picker")) {
                    grade.fx[2]=r; grade.fx[3]=g; grade.fx[4]=b;
                    var hsv=java.awt.Color.RGBtoHSB(r,g,b,null);
                    float l=hsv[2]*(1-hsv[1]/2),s=l==0 || l==1?0:(hsv[2]-l)/Math.min(l,1-l);
                    owner.message=String.format("#%06X  RGB %d %d %d  HSL %.0f %.0f %.0f",rgb&0xffffff,r,g,b,hsv[0]*360,s*100,l*100);
                } else {
                    grade.set(8,(b-r)*2);
                    grade.set(9,2*g-r-b);
                }
                onClose();
            }
        });
    }
}
