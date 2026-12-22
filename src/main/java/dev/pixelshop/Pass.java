package dev.pixelshop;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.resources.Identifier;
import java.nio.*;
import java.util.Optional;
import java.util.Arrays;

final class Pass {
    private static final RenderPipeline glass=RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath("pixelshop","glass"))
        .withVertexShader("core/screenquad")
        .withFragmentShader(Identifier.fromNamespaceAndPath("pixelshop","core/glass"))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withBindGroupLayout(BindGroupLayout.builder().withSampler("Scene").withSampler("InterfaceMask").build()).build();
    private static RenderPipeline pipeline(String name, String define) {
        var layout=BindGroupLayout.builder().withSampler("Scene");
        if(name.equals("lookup")) layout.withSampler("Baked");
        if(name.equals("professional")) layout.withSampler("CubeMap").withSampler("Depth");
        var builder=RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath("pixelshop",name))
        .withVertexShader("core/screenquad")
        .withFragmentShader(Identifier.fromNamespaceAndPath("pixelshop","core/grade"))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withBindGroupLayout(layout.withUniform("Settings", UniformType.UNIFORM_BUFFER).build());
        if(define!=null) builder.withShaderDefine(define);
        return builder.build();
    }
    private static final RenderPipeline bake=pipeline("bake","BAKE");
    private static final RenderPipeline lookup=pipeline("lookup","LOOKUP");
    private TextureTarget table;
    private boolean valid,usingTable;
    private static final RenderPipeline professional=pipeline("professional","PROFESSIONAL");
    private final int[] effects=Effects.defaults.clone();
    private final int[] active=Effects.defaults.clone();
    private String bad="";
    private static final RenderPipeline full=pipeline("grade",null);
    private static final RenderPipeline basic=pipeline("basic","BASIC_GRADE");
    private static final RenderPipeline saturation=pipeline("saturation","SATURATION_ONLY");
    private static final int[] defaults=Grade.controls.stream().mapToInt(Grade.Control::start).toArray();
    private final ByteBuffer data = ByteBuffer.allocateDirect(192*4).order(ByteOrder.nativeOrder());
    private final int[] cached=defaults.clone();
    private RenderPipeline selected;
    private float lastX,lastY,lastW,lastH;

    private boolean changed(int from,int to) {
        return !Arrays.equals(cached,from,to,defaults,from,to);
    }
    private void update(int[] values) {
        System.arraycopy(values,0,cached,0,cached.length);
        boolean mixer=changed(12,13) || changed(33,57) || changed(158,160);
        boolean curves=changed(70,82);
        boolean selective=changed(100,136);
        boolean wheels=changed(19,31);
        if(!changed(0,11) && !changed(12,160)) selected=cached[11]==100?null:saturation;
        else if(!mixer && !changed(62,65) && !changed(66,160)) selected=basic;
        else selected=full;
        data.clear();
        for(int n:values) data.putFloat(n);
        data.putFloat(mixer?1:0).putFloat(curves?1:0).putFloat(selective?1:0).putFloat(wheels?1:0);
    }
    TextureTarget scratch;
    GpuBuffer settings;

    private void prepare(RenderTarget target) {
        if (scratch==null) scratch=new TextureTarget("pixelshop",target.width,target.height,false,target.getColorTexture().getFormat());
        if (scratch.width!=target.width || scratch.height!=target.height) scratch.resize(target.width,target.height);
    }
    void frost(RenderTarget target,com.mojang.blaze3d.textures.GpuTextureView mask) {
        prepare(target);
        var encoder=RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(target.getColorTexture(),scratch.getColorTexture(),0,0,0,0,0,target.width,target.height);
        try(var pass=encoder.createRenderPass(()->"pixelshop glass",target.getColorTextureView(),Optional.empty())) {
            pass.setPipeline(glass);
            var sampler=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            pass.bindTexture("Scene",scratch.getColorTextureView(),sampler);
            pass.bindTexture("InterfaceMask",mask,sampler);
            pass.draw(3,1,0,0);
        }
    }

    void apply(RenderTarget target, Grade g, float x, float y, float w, float h) {
        System.arraycopy(g.options.pro()?g.fx:Effects.defaults,0,active,0,24);
        if(g.options.pro() && !g.lut.isEmpty() && (!g.lut.equals(bad) || g.lut.equals(Cube.loaded))) {
            try { Cube.load(g.lut); active[23]=Cube.size;bad=""; }
            catch(Exception e) { bad=g.lut;g.lut=""; }
        }
        boolean reduced=g.options.fast() || (g.options.adaptive && net.minecraft.client.Minecraft.getInstance().getFps()<30);
        if(reduced && !Pixelshop.capturing()) {
            active[8]=active[12]=active[15]=0;
        }
        if(target.getDepthTextureView()==null) active[15]=0;
        if(Pixelshop.capturing()) active[7]=active[21]=active[13]=0;
        boolean dirty=!Arrays.equals(g.values,cached) || !Arrays.equals(effects,active);
        if(dirty) System.arraycopy(active,0,effects,0,24);
        if(dirty) { update(g.values); valid=false; }
        usingTable=selected==full && (g.options.fast() || g.options.pro() && g.options.bake)
            && !changed(62,65) && !changed(66,67) && !changed(68,70) && !Pixelshop.capturing();
        if(!Arrays.equals(active,Effects.defaults)) {selected=professional;usingTable=false;}
        if(selected==null || active[0]==0) return;
        var device = RenderSystem.getDevice();
        if (settings==null) settings=device.createBuffer(()->"pixelshop settings",
            GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,data.capacity());
        prepare(target);
        var encoder=device.createCommandEncoder();
        if(dirty || lastX!=x || lastY!=y || lastW!=w || lastH!=h) {
            data.position(164*4);
            data.putFloat(x).putFloat(y).putFloat(w).putFloat(h);
            for(int n:active) data.putFloat(n);
            data.flip();
            encoder.writeToBuffer(settings.slice(),data);
            lastX=x; lastY=y; lastW=w; lastH=h;
        }
        encoder.copyTextureToTexture(target.getColorTexture(),scratch.getColorTexture(),0,0,0,0,0,target.width,target.height);
        if(usingTable && !valid) {
            if(table==null) table=new TextureTarget("pixelshop LUT",32,1024,false,target.getColorTexture().getFormat());
            try(var pass=encoder.createRenderPass(()->"pixelshop bake",table.getColorTextureView(),Optional.empty())) {
                pass.setPipeline(bake);
                pass.bindTexture("Scene",scratch.getColorTextureView(),RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
                pass.setUniform("Settings",settings);
                pass.draw(3,1,0,0);
                valid=true;
            }
        }
        try (var pass=encoder.createRenderPass(()->"pixelshop",target.getColorTextureView(),Optional.empty())) {
            pass.setPipeline(usingTable?lookup:selected);
            if(usingTable) pass.bindTexture("Baked",table.getColorTextureView(),RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.bindTexture("Scene",scratch.getColorTextureView(),RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            if(selected==professional) {
                var nearest=RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
                pass.bindTexture("Depth",target.getDepthTextureView()==null?scratch.getColorTextureView():target.getDepthTextureView(),nearest);
                pass.bindTexture("CubeMap",active[23]==0?scratch.getColorTextureView():Cube.texture.getTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            }
            pass.setUniform("Settings",settings);
            pass.draw(3,1,0,0);
        }
    }
    String label() { return Pixelshop.bypassed || selected==null?"Bypass":usingTable?"Cached LUT":selected==basic?"Basic":selected==saturation?"Saturation":"Full"; }
    void close() {
        Cube.close();
        if(table!=null) table.destroyBuffers();
        table=null;valid=false;
        if (scratch!=null) scratch.destroyBuffers();
        if (settings!=null) settings.close();
        scratch=null;
        settings=null;
        lastW=0;
    }
}
