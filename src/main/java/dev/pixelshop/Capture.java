package dev.pixelshop;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.*;

final class Capture extends Screen {
    private static final int PAD=8;
    private final int w,h,tw,th,cols,rows,fw,fh;
    private final Grade grade;
    private final Path file, temp;
    private final byte[] strip;
    private final Png png;
    private final ExecutorService writer=Executors.newSingleThreadExecutor();
    private final long start=System.nanoTime();
    private int tile;
    private boolean waiting,closed,complete;
    private long lastProgress=start;
    private Matrix4f frozen;

    static void start(Minecraft mc) {
        if(mc.getSingleplayerServer()==null || mc.getSingleplayerServer().isPublished()) {
            mc.gui.hud.setOverlayMessage(Component.literal("High resolution needs a pausable singleplayer world"),false);
            return;
        }
        try { mc.gui.setScreen(new Capture(mc)); }
        catch(IOException ex) { mc.gui.hud.setOverlayMessage(Component.literal("Photo failed: "+ex.getMessage()),false); }
    }
    private Capture(Minecraft mc) throws IOException {
        super(Component.literal("pixelshop"));
        grade=Pixelshop.current.copy();
        w=grade.resolution*960;
        h=grade.resolution*540;
        var target=mc.gameRenderer.mainRenderTarget();
        fw=target.width; fh=target.height;
        tw=fw-2*PAD; th=Math.min(fh-2*PAD,Math.max(128,48*1024*1024/(3*w)));
        if(tw<64 || th<64) throw new IOException("Enlarge the game window");
        cols=Math.ceilDiv(w,tw); rows=Math.ceilDiv(h,th);
        Path dir=Files.createDirectories(mc.gameDirectory.toPath().resolve("screenshots"));
        if(Files.getFileStore(dir).getUsableSpace()<3L*w*h+67108864L) throw new IOException("Insufficient disk space");
        String stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss.SSS"));
        file=dir.resolve("pixelshop_"+stamp+"_"+grade.resolution+"K.png");
        temp=file.resolveSibling(file.getFileName()+".part");
        strip=new byte[3*w*th];
        png=new Png(temp,w,h);
    }
    private int x() { return tile%cols*tw; }
    private int y() { return tile/cols*th; }

    Matrix4f project(Matrix4f original) {
        if(!minecraft.isPaused() || closed) return original;
        if(frozen==null) frozen=new Matrix4f(original);
        float scale=Math.max((float)w/fw,(float)h/fh);
        float tx=(float)(w-2*x()+2*PAD)/fw-1;
        float ty=1-(float)(h-2*y()+2*PAD)/fh;
        return new Matrix4f().translation(tx,ty,0).scale(scale,scale,1).mul(frozen);
    }
    void capture(RenderTarget target) {
        if(!closed && System.nanoTime()-lastProgress>30_000_000_000L) {
            fail("Photo timed out"); return;
        }
        if (closed || waiting || frozen==null) return;
        if (!minecraft.isPaused() || target.width!=fw || target.height!=fh) {
            fail("Capture interrupted"); return;
        }
        int x=x(), y=y();
        Pixelshop.pass.apply(target,grade,(float)(x-PAD)/w,1f-(float)(y-PAD+fh)/h,(float)fw/w,(float)fh/h);
        waiting=true;
        Screenshot.takeScreenshot(target,image -> {
            if (closed) { image.close(); return; }
            writer.execute(()->write(image,x,y));
        });
    }
    private void write(NativeImage image,int x,int y) {
        try(image) {
            int count=Math.min(th,h-y);
            for(int j=0;j<count;j++) {
                int i=3*(j*w+x);
                for(int k=0;k<Math.min(tw,w-x);k++) {
                    int rgb=image.getPixel(k+PAD,j+PAD);
                    strip[i++]=(byte)(rgb>>16);
                    strip[i++]=(byte)(rgb>>8);
                    strip[i++]=(byte)rgb;
                }
            }
            if (x+tw>=w) png.rows(strip,count);
            minecraft.execute(()->{
                if (closed) return;
                lastProgress=System.nanoTime();
                waiting=false;
                if (++tile==cols*rows) { complete=true; onClose(); }
            });
        } catch(Exception ex) { minecraft.execute(()->fail("Photo failed: "+ex.getMessage())); }
    }
    private void fail(String reason) {
        if(!closed) { onClose(); minecraft.gui.hud.setOverlayMessage(Component.literal(reason),false); }
    }
    @Override public void removed() {
        if(closed) return;
        closed=true;
        writer.execute(()->{
            try {
                png.close();
                if(complete) {
                    Files.move(temp,file);
                    minecraft.execute(()->minecraft.gui.hud.setOverlayMessage(Component.literal("Saved "+file.getFileName()),false));
                } else Files.deleteIfExists(temp);
            } catch(IOException ex) {
                minecraft.execute(()->minecraft.gui.hud.setOverlayMessage(Component.literal("Could not save photo"),false));
            }
        });
        writer.shutdown();
    }
    @Override public boolean isPauseScreen() { return true; }
    @Override public void extractBackground(GuiGraphicsExtractor g,int x,int y,float t) {}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float t) {
        int cx=width/2,cy=height/2,total=cols*rows;
        g.fill(0,0,width,height,0xff191b20);
        g.centeredText(font,Component.literal("pixelshop   /   "+grade.resolution+"K"),cx,cy-37,0xff83bcff);
        String eta=tile<2?"Estimating time":("About "+(long)Math.ceil((System.nanoTime()-start)*1e-9*(total-tile)/tile)+" s left");
        g.centeredText(font,Component.literal("Stay still   ·   "+eta),cx,cy-15,0xffffffff);
        g.fill(cx-100,cy,cx+100,cy+3,0xff414652);
        g.fill(cx-100,cy,cx-100+tile*200/total,cy+3,0xff83bcff);
        g.centeredText(font,Component.literal(tile+" / "+total+" tiles   ·   Esc to cancel"),cx,cy+13,0xffb0bbcc);
    }
}
