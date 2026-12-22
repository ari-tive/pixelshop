package dev.pixelshop;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Screenshot;

final class Histogram {
    final int[][] bins=new int[3][96];
    int revision;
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
                revision++;
                refresh=System.nanoTime()+(Pixelshop.current.options.fast()?2_000_000_000L:900_000_000L);
            } finally { pending=false; }
        });
    }
}
