package dev.pixelshop;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;

final class PhotoEdit implements AutoCloseable {
    static final RenderPipeline COPY=RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath("pixelshop","photo"))
        .withVertexShader("core/screenquad")
        .withFragmentShader(Identifier.fromNamespaceAndPath("pixelshop","core/photo"))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withBindGroupLayout(BindGroupLayout.builder().withSampler("Scene").build()).build();
    final Photos.Entry entry;
    final Editor editor;
    BufferedImage source;
    DynamicTexture texture;
    TextureTarget target;
    int crop,rotation,size=100;
    boolean flip,dirty=true,busy,closed,confirm,clipboard;
    String status="Loading…";
    PhotoEdit(Editor editor,Photos.Entry entry) {
        this.editor=editor; this.entry=entry;
        var mc=Minecraft.getInstance();
        CompletableFuture.runAsync(()->{
            try {
                entry.verify();
                var photo=Photos.read(entry);
                if((long)photo.width()*photo.height()>9000000 || Math.max(photo.width(),photo.height())>8192)
                    throw new IOException("Edit limit is 9 MP and 8192 px per side");
                var pixels=ImageIO.read(entry.path().toFile());
                mc.execute(()->{if(!closed) {source=pixels;status="";}});
            } catch(Exception e) { mc.execute(()->status=e.getMessage()); }
        });
    }
    void tools(Settings panel) {
        var options=editor.original.options;
        String name=entry.name();
        panel.toggle("Favorite",options.favorites.contains(name),()->{
            if(!options.favorites.remove(name)) options.favorites.add(name);
        });
        panel.add("Album   "+options.albums.getOrDefault(name,"None"),()->panel.ask("Album name or blank",options.albums.getOrDefault(name,""),s->{
            if(s.isBlank()) options.albums.remove(name); else options.albums.put(name,s);
        }));
        panel.number("Crop edges %",crop,0,45,v->{crop=v;dirty=true;});
        panel.number("Resize %",size,10,100,v->{size=v;dirty=true;});
        panel.add("Rotate   "+rotation*90+"°",()->{rotation=(rotation+1)%4;dirty=true;});
        panel.toggle("Mirror",flip,()->{flip=!flip;dirty=true;});
        panel.toggle("Copy to clipboard on save",clipboard,()->clipboard=!clipboard);
        panel.add(confirm?"Confirm overwrite":"Overwrite original…",()->{ if(confirm) save(true); else confirm=true; });
        panel.add("Save edited copy",()->save(false));
    }
    void upload() {
        int dx=source.getWidth()*crop/100,dy=source.getHeight()*crop/100;
        int w=Math.max(1,(source.getWidth()-2*dx)*size/100),h=Math.max(1,(source.getHeight()-2*dy)*size/100);
        int a=rotation%2==0?w:h,b=rotation%2==0?h:w;
        BufferedImage scaled=new BufferedImage(a,b,BufferedImage.TYPE_INT_ARGB);
        var graphics=scaled.createGraphics();
        graphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.translate(a*.5,b*.5);
        graphics.rotate(rotation*Math.PI/2);
        graphics.scale(flip?-1:1,1);
        graphics.translate(-w*.5,-h*.5);
        graphics.drawImage(source,0,0,w,h,dx,dy,source.getWidth()-dx,source.getHeight()-dy,null);
        graphics.dispose();
        release();
        texture=new DynamicTexture("pixelshop source",a,b,false);
        for(int y=0;y<b;y++) for(int x=0;x<a;x++) texture.getPixels().setPixel(x,y,scaled.getRGB(x,y));
        texture.upload();
        target=new TextureTarget("pixelshop photo",a,b,false,Minecraft.getInstance().gameRenderer.mainRenderTarget().getColorTexture().getFormat());
        dirty=false;
    }
    void render(GuiGraphicsExtractor gui,int w,int h) {
        gui.fill(0,0,w,h,0xff111419);
        if(source!=null && !busy) {
            if(dirty) upload();
            var sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            try(var pass=RenderSystem.getDevice().createCommandEncoder().createRenderPass(()->"pixelshop source",target.getColorTextureView(),Optional.empty())) {
                pass.setPipeline(COPY);
                pass.bindTexture("Scene",texture.getTextureView(),sampler);
                pass.draw(3,1,0,0);
            }
            if(!Pixelshop.compare) Pixelshop.pass.apply(target,Pixelshop.current,0,0,1,1);
            if(editor.showHistogram) editor.histogram.sample(target);
            double scale=Math.min(w*.45/target.width,h*.69/target.height);
            int a=(int)(scale*target.width),b=(int)(scale*target.height),x=(int)(w*.43)-a/2,y=(h-b)/2;
            gui.blit(target.getColorTextureView(),sampler,x,y,x+a,y+b,0,1,1,0);
        }
        if(status!=null && !status.isEmpty()) gui.centeredText(Minecraft.getInstance().font,net.minecraft.network.chat.Component.literal(status),w/2,h/2,0xffffffff);
    }
    void save(boolean overwrite) {
        if(busy || target==null || dirty) return;
        busy=true;status="Saving…";
        var mc=Minecraft.getInstance();
        var grade=Pixelshop.current.copy();
        Screenshot.takeScreenshot(target,image->CompletableFuture.runAsync(()->{
            try(image) {
                var result=new BufferedImage(image.getWidth(),image.getHeight(),BufferedImage.TYPE_INT_ARGB);
                for(int y=0;y<image.getHeight();y++) for(int x=0;x<image.getWidth();x++) result.setRGB(x,y,image.getPixel(x,y));
                Output.decorate(result,grade);
                Path path=entry.path();
                Path dest=overwrite?path:path.resolveSibling(entry.stem()+"-edit-"+System.currentTimeMillis()+".png");
                var tmp=Files.createTempFile(path.getParent(),"pixelshop-edit-",".part");
                try {
                    ImageIO.write(result,"png",tmp.toFile());
                    if(overwrite) { entry.verify();Files.move(tmp,dest,StandardCopyOption.REPLACE_EXISTING); }
                    else Files.move(tmp,dest);
                } finally { Files.deleteIfExists(tmp); }
                if(clipboard) Output.clip(result);
                mc.execute(()->{if(!closed) editor.onClose();});
            } catch(Exception ex) { mc.execute(()->{status=ex.getMessage();busy=false;}); }
        }));
    }
    void release() {
        if(texture!=null) texture.close();
        if(target!=null) target.destroyBuffers();
        texture=null;target=null;
    }
    @Override public void close() {closed=true;release();source=null;}
}
