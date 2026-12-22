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
        var builder=RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath("pixelshop",name))
        .withVertexShader("core/screenquad")
        .withFragmentShader(Identifier.fromNamespaceAndPath("pixelshop","core/grade"))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withBindGroupLayout(BindGroupLayout.builder().withSampler("Scene")
            .withUniform("Settings", UniformType.UNIFORM_BUFFER).build());
        if(define!=null) builder.withShaderDefine(define);
        return builder.build();
    }
    private static final RenderPipeline full=pipeline("grade",null);
    private static final RenderPipeline basic=pipeline("basic","BASIC_GRADE");
    private static final RenderPipeline saturation=pipeline("saturation","SATURATION_ONLY");
    private static final int[] defaults=Grade.controls.stream().mapToInt(Grade.Control::start).toArray();
    private final ByteBuffer data = ByteBuffer.allocateDirect(168*4).order(ByteOrder.nativeOrder());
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
        boolean dirty=!Arrays.equals(g.values,cached);
        if(dirty) update(g.values);
        if(selected==null) return;
        var device = RenderSystem.getDevice();
        if (settings==null) settings=device.createBuffer(()->"pixelshop settings",
            GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,data.capacity());
        prepare(target);
        var encoder=device.createCommandEncoder();
        if(dirty || lastX!=x || lastY!=y || lastW!=w || lastH!=h) {
            data.position(164*4);
            data.putFloat(x).putFloat(y).putFloat(w).putFloat(h).flip();
            encoder.writeToBuffer(settings.slice(),data);
            lastX=x; lastY=y; lastW=w; lastH=h;
        }
        encoder.copyTextureToTexture(target.getColorTexture(),scratch.getColorTexture(),0,0,0,0,0,target.width,target.height);
        try (var pass=encoder.createRenderPass(()->"pixelshop",target.getColorTextureView(),Optional.empty())) {
            pass.setPipeline(selected);
            pass.bindTexture("Scene",scratch.getColorTextureView(),RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.setUniform("Settings",settings);
            pass.draw(3,1,0,0);
        }
    }
    String label() { return selected==null?"Bypass":selected==basic?"Basic":selected==saturation?"Saturation":"Full"; }
    void close() {
        if (scratch!=null) scratch.destroyBuffers();
        if (settings!=null) settings.close();
        scratch=null;
        settings=null;
        lastW=0;
    }
}
