package dev.pixelshop;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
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
    private final java.util.Map<String,String> details;
    private final Path file, temp;
    private final byte[] strip;
    private final Png png;
    private Png raw;
    private byte[] rawStrip;
    private Path rawFile,rawTemp;
    private int writes;
    private final ExecutorService writer=Executors.newSingleThreadExecutor();
    private final long start=System.nanoTime();
    private int tile;
    private boolean waiting,closed,complete;
    private long lastProgress=start;
    private Matrix4f frozen;
    private Preview preview;
    private final LocalPlayer player;
    private final ClientInput previousInput, lockedInput=new ClientInput();
    private final boolean online;
    private Vec3 position;
    private static long deadline;
    private static LocalPlayer pending;
    private static double secondsPerTile=.085;

    private static int remainingShots;
    static void request(Minecraft mc) {
        var o=Pixelshop.current.options;
        if(pending==null && o.extremeEnabled()) {
            mc.gui.setScreen(new ExtremeConfirm(mc,Pixelshop.current));
            return;
        }
        schedule(mc);
    }
    static void schedule(Minecraft mc) {
        var o=Pixelshop.current.options;
        remainingShots=o.pro() && !o.extremeEnabled()?Math.clamp(o.burst,1,10)-1:0;
        int delay=Math.max(o.width(Pixelshop.current)>3840 || o.height(Pixelshop.current)>2160?5:0,o.pro()?o.timer:0);
        if(pending!=null) {
            pending=null;
            mc.gui.hud.setOverlayMessage(Component.literal("Photo cancelled"),false);
        } else if(delay==0) start(mc);
        else {
            pending=mc.player;
            deadline=System.nanoTime()+delay*1_000_000_000L;
        }
    }
    static void tick(Minecraft mc) {
        if(pending==null) return;
        if(pending!=mc.player || mc.gui.screen()!=null || mc.level==null) {
            pending=null;
            mc.gui.hud.setOverlayMessage(Component.empty(),false);
            return;
        }
        int remaining=(int)Math.ceil((deadline-System.nanoTime())*1e-9);
        if(remaining<=0) {
            pending=null;
            mc.gui.hud.setOverlayMessage(Component.empty(),false);
            start(mc);
            return;
        }
        var g=Pixelshop.current;
        int width=g.options.width(g),height=g.options.height(g);
        long seconds=estimate(mc,width,height);
        mc.gui.hud.setOverlayMessage(Component.literal(width+"×"+height+" in "+remaining+"s · Movement locks ~"+seconds+"s · Press again to cancel"),false);
    }
    static long estimate(Minecraft mc,int width,int height) {
        var target=mc.gameRenderer.mainRenderTarget();
        long tiles=(long)Math.ceilDiv(width,Math.max(1,target.width-2*PAD))*
            Math.ceilDiv(height,Math.max(1,stripHeight(target.height,width)));
        return Math.max(1,Math.round(tiles*secondsPerTile));
    }
    private static int stripHeight(int height,int width) {
        long budget=width>30720?Math.clamp(Runtime.getRuntime().maxMemory()/10,48L<<20,176L<<20):48L<<20;
        return Math.min(height-2*PAD,(int)(budget/(3L*width)));
    }

    static void start(Minecraft mc) {
        if(mc.player==null || mc.level==null) return;
        try { mc.gui.setScreen(new Capture(mc,mc.getSingleplayerServer()==null || mc.getSingleplayerServer().isPublished())); }
        catch(IOException ex) { mc.gui.hud.setOverlayMessage(Component.literal("Photo failed: "+ex.getMessage()),false); }
    }
    Capture(Minecraft mc,boolean online) throws IOException {
        super(Component.literal("pixelshop"));
        player=mc.player;
        previousInput=player.input;
        this.online=online;
        grade=Pixelshop.current.copy();
        w=grade.options.width(grade);
        h=grade.options.height(grade);
        details=Feedback.describe(grade,w,h);
        var target=mc.gameRenderer.mainRenderTarget();
        fw=target.width; fh=target.height;
        tw=fw-2*PAD; th=stripHeight(fh,w);
        if(tw<64 || th<64) throw new IOException("Enlarge the game window");
        cols=Math.ceilDiv(w,tw); rows=Math.ceilDiv(h,th);
        Path dir=Files.createDirectories(PhotoStorage.directory(grade.options));
        boolean keep=grade.options.pro() && grade.options.original;
        PhotoStorage.check(Files.getFileStore(dir),dir);
        String stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss.SSS"));
        file=dir.resolve("pixelshop_"+stamp+"_"+w+"x"+h+".png");
        temp=file.resolveSibling(file.getFileName()+".part");
        strip=new byte[3*w*th];
        png=new Png(temp,w,h);
        if(keep) {
            rawFile=dir.resolve("pixelshop_"+stamp+"_original.png");
            rawTemp=rawFile.resolveSibling(rawFile.getFileName()+".part");
            rawStrip=new byte[strip.length];
            try {raw=new Png(rawTemp,w,h);}
            catch(IOException ex) {png.close(); Files.deleteIfExists(temp);throw ex;}
        }
        player.input=lockedInput;
    }
    private int x() { return tile%cols*tw; }
    private int y() { return tile/cols*th; }

    Matrix4f project(Matrix4f original) {
        if(preview==null || closed || (!online && !minecraft.isPaused())) return original;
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
        if (closed) return;
        if (player!=minecraft.player || target.width!=fw || target.height!=fh) {
            fail("Capture interrupted"); return;
        }
        if(preview==null) {
            Pixelshop.pass.apply(target,grade,0,0,1,1);
            preview=new Preview(target);
            position=player.position();
        }
        if(online && (position.distanceToSqr(player.position())>.01 || player.hurtTime>0)) {
            fail("Photo cancelled: you moved or took damage"); return;
        }
        if (!waiting && frozen!=null) readTile(target);
        preview.show(target);
    }
    private void readTile(RenderTarget target) {
        int x=x(), y=y();
        writes=raw==null?1:2;
        if(raw!=null) Screenshot.takeScreenshot(target,image->{
            if(closed) {image.close();return;}
            writer.execute(()->write(image,x,y,rawStrip,raw));
        });
        Pixelshop.pass.apply(target,grade,(float)(x-PAD)/w,1f-(float)(y-PAD+fh)/h,(float)fw/w,(float)fh/h);
        waiting=true;
        Screenshot.takeScreenshot(target,image -> {
            if (closed) { image.close(); return; }
            writer.execute(()->write(image,x,y,strip,png));
        });
    }
    private void write(NativeImage image,int x,int y,byte[] strip,Png png) {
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
                if(--writes!=0) return;
                lastProgress=System.nanoTime();
                waiting=false;
                if (++tile==cols*rows) {
                    secondsPerTile=(System.nanoTime()-start)*1e-9/tile;
                    complete=true;
                    onClose();
                }
            });
        } catch(Exception ex) { minecraft.execute(()->fail("Photo failed: "+ex.getMessage())); }
    }
    private void fail(String reason) {
        if(!closed) { onClose(); minecraft.gui.hud.setOverlayMessage(Component.literal(reason),false); }
    }
    @Override public void removed() {
        if(closed) return;
        closed=true;
        if(player.input==lockedInput) player.input=previousInput;
        if(preview!=null) preview.close();
        writer.execute(()->{
            try {
                png.close();
                if(raw!=null) {
                    raw.close();
                    if(complete) Files.move(rawTemp,rawFile);
                    else Files.deleteIfExists(rawTemp);
                }
                if(complete) {
                    Files.move(temp,file);
                    Path output=file;
                    try { if(!grade.options.extremeEnabled()) output=Output.finish(file,grade,w,h); }
                    catch(IOException ex) { minecraft.execute(()->minecraft.gui.hud.setOverlayMessage(Component.literal("Clean PNG saved · "+ex.getMessage()),false)); }
                    Path saved=output;

                    minecraft.execute(()->{
                        if(minecraft.player==player) {
                            Feedback.saved(file,details);
                            if(remainingShots>0 && minecraft.gui.screen()==null) {
                                remainingShots--;
                                pending=player;
                                deadline=System.nanoTime()+(w>3840 || h>2160?5_000_000_000L:600_000_000L);
                            }
                        }
                        if(minecraft.player==player) player.sendSystemMessage(Component.literal("Saved "+saved.getFileName()+" ")
                            .append(link("Open file",saved)).append(" ").append(link("Open folder",file.getParent())));
                    });
                } else Files.deleteIfExists(temp);
            } catch(IOException ex) {
                minecraft.execute(()->minecraft.gui.hud.setOverlayMessage(Component.literal("Could not save photo"),false));
            }
        });
        writer.shutdown();
    }
    private static Component link(String name,Path path) {
        return Component.literal("["+name+"]").withStyle(style->style.withColor(0x83bcff)
            .withUnderlined(true).withClickEvent(new ClickEvent.OpenFile(path.toAbsolutePath())));
    }
    @Override public boolean isPauseScreen() { return !online; }
    @Override public void extractBackground(GuiGraphicsExtractor g,int x,int y,float t) {}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float t) {
        int cx=width/2,cy=height-65,total=cols*rows;
        g.fill(cx-121,cy-45,cx+121,cy+31,0xb5191b20);
        g.centeredText(font,Component.literal("pixelshop   /   "+w+" × "+h),cx,cy-37,0xff83bcff);
        long seconds=tile<2?0:(long)Math.ceil((System.nanoTime()-start)*1e-9*(total-tile)/tile);
        String eta=tile<2?"Estimating time":seconds>=60?"~"+Math.ceilDiv(seconds,60)+" min left":"~"+seconds+" s left";
        g.centeredText(font,Component.literal("Movement locked   ·   "+eta),cx,cy-15,0xffffffff);
        g.fill(cx-100,cy,cx+100,cy+3,0xff414652);
        g.fill(cx-100,cy,cx-100+(int)(tile*200L/total),cy+3,0xff83bcff);
        g.centeredText(font,Component.literal((tile*100L/total)+"%   ·   "+tile+"/"+total+"   ·   Esc to cancel"),cx,cy+13,0xffb0bbcc);
        if(online) g.centeredText(font,Component.literal("Server is live · You can still take damage"),cx,cy-60,0xffffc57a);
    }
}
