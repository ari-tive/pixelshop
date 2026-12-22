package dev.pixelshop;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.renderer.texture.DynamicTexture;
import java.util.*;
import java.util.function.Consumer;
import java.nio.file.*;

final class RenderAudit {
    record Pair(String label,Grade a,Grade b) {}
    final Queue<Pair> jobs=new ArrayDeque<>();
    final List<String> problems=new ArrayList<>();
    final Map<String,Long> hashes=new HashMap<>();
    final Pass pass=new Pass();
    DynamicTexture source;
    TextureTarget target;
    int count,read;
    Path cube;
    void pair(String label,Grade a,Grade b) {
        a.options.adaptive=b.options.adaptive=false;
        jobs.add(new Pair(label,a,b));
        count++;
    }
    void setup(Minecraft mc) throws Exception {
        source=new DynamicTexture("color chart",96,64,false);
        Random rng=new Random(3879);
        for(int y=0;y<64;y++) for(int x=0;x<96;x++) {
            int pixel=y<32?java.awt.Color.HSBtoRGB(x/96f,.8f,y/31f):rng.nextInt();
            source.getPixels().setPixel(x,y,pixel|0xff000000);
        }
        source.upload();
        target=new TextureTarget("audit",96,64,false,mc.gameRenderer.mainRenderTarget().getColorTexture().getFormat());
        for(var entry:Grade.presets.entrySet()) pair(entry.getKey(),new Grade(),entry.getValue().copy());
        for(int i=0;i<160;i++) {
            if(Options.LITE && !(i<=13 || i>=57 && i<=69 || i>=153 && i<=155)) continue;
            Grade a=new Grade();
            if(i>=19 && i<=28 && (i-19)%3==0) a.set(i+1,75);
            if(i==31 || i==32) a.set(20,80);
            if(i>=57 && i<=61) { a.set(58,40); if(i!=57) a.set(57,80); }
            if(i>=137 && i<=142) a.set(136,85);
            if(i>=143 && i<=149) { a.set(145,85); if(i!=143) a.set(143,80); }
            if(i==150) a.set(151,80);
            if(i==152) a.set(100,70);
            if(i==153) a.set(66,80);
            if(i==154 || i==155) a.set(62,80);
            if(i==156 || i==157) a.set(158,65);
            var b=a.copy();
            var c=Grade.controls.get(i);
            int v=c.min()+(c.max()-c.min())*4/5;
            if(Math.abs(a.values[i]-v)<5) v=a.values[i]==c.min()?c.max():c.min();
            b.set(i,v);
            pair(i+" "+c.label(),a,b);
        }
        if(!Options.LITE) {
            cube=Files.createTempFile(Files.createDirectories(Cube.folder),"test-",".cube");
            Files.writeString(cube,"LUT_3D_SIZE 2\n1 1 1\n0 1 1\n1 0 1\n0 0 1\n1 1 0\n0 1 0\n1 0 0\n0 0 0\n");
            for(String name:List.of("Amber","Glacier","Faded film",cube.getFileName().toString())) {
                var b=new Grade(); b.options.professional=true;b.lut=name;
                pair("LUT "+name,new Grade(),b);
            }
            for(int i=0;i<Effects.names.length;i++) {
                if(i==15 || i==16) continue;
                var a=new Grade();
                a.options.professional=true;
                if(i<8 || i==21) a.set(0,130);
                if(i>=2 && i<=4) a.fx[1]=45;
                if(i==19 || i==20) a.fx[18]=80;
                var b=a.copy();
                b.fx[i]=i==7?1:i==0 || i==6?25:80;
                pair("FX "+Effects.names[i],a,b);
            }
        }
        System.out.println("AUDIT queued "+count);
    }
    void draw(Grade g,Consumer<Long> next) {
        var encoder=RenderSystem.getDevice().createCommandEncoder();
        try(var render=encoder.createRenderPass(()->"test input",target.getColorTextureView(),Optional.empty())) {
            render.setPipeline(PhotoEdit.COPY);
            render.bindTexture("Scene",source.getTextureView(),RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            render.draw(3,1,0,0);
        }
        pass.apply(target,g,0,0,1,1);
        Screenshot.takeScreenshot(target,image->{
            try(image) {
                long hash=1;
                for(int y=0;y<64;y++) for(int x=0;x<96;x++) hash=31*hash+image.getPixel(x,y);
                next.accept(hash);
            }
        });
    }
    void sample(String key,long value) {
        Long prev=hashes.put(key,value);
        if(prev==null) return;
        read++;
        if((value==prev)!=key.equals("Neutral")) problems.add(key);
    }
    boolean tick(Minecraft mc) throws Exception {
        if(source==null) setup(mc);
        for(int i=0;i<10 && !jobs.isEmpty();i++) {
            var p=jobs.remove();
            draw(p.a,h->sample(p.label,h));
            draw(p.b,h->sample(p.label,h));
        }
        if(read<count) return false;
        System.out.println("AUDIT rendered "+read+" pairs. Failures "+problems);
        pass.close();source.close();target.destroyBuffers();
        if(cube!=null) Files.deleteIfExists(cube);
        return true;
    }
}
