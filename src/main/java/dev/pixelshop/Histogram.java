package dev.pixelshop;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class Histogram {
    private static final int[] colors={0xbaff6060,0xba59dc88,0xba589bff};
    private final int[][] bins=new int[3][96];
    private boolean pending;
    private long refresh;

    void sample(RenderTarget target) {
        if(pending || System.nanoTime()<refresh) return;
        pending=true;
        Screenshot.takeScreenshot(target,image->{
            try(image) {
                for(int[] channel:bins) java.util.Arrays.fill(channel,0);
                int dx=Math.max(1,image.getWidth()/192),dy=Math.max(1,image.getHeight()/108);
                for(int y=0;y<image.getHeight();y+=dy) for(int x=0;x<image.getWidth();x+=dx) {
                    int pixel=image.getPixel(x,y);
                    for(int c=0;c<3;c++) bins[c][((pixel>>(16-8*c))&255)*96/256]++;
                }
                refresh=System.nanoTime()+500_000_000L;
            } finally { pending=false; }
        });
    }
    void draw(GuiGraphicsExtractor g) {
        int peak=1;
        for(int[] channel:bins) for(int n:channel) peak=Math.max(peak,n);
        g.fill(5,28,109,79,0xda16191e);
        for(int x=0;x<96;x++) for(int c=0;c<3;c++) {
            int h=(int)(43*Math.sqrt((double)bins[c][x]/peak));
            if(h>0) g.fill(x+9,75-h,x+10,75,colors[c]);
        }
    }
}
