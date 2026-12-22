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

final class Pass {
    private static final RenderPipeline glass=RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath("pixelshop","glass"))
        .withVertexShader("core/screenquad")
        .withFragmentShader(Identifier.fromNamespaceAndPath("pixelshop","core/glass"))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withBindGroupLayout(BindGroupLayout.builder().withSampler("Scene").withSampler("InterfaceMask").build()).build();
    static final RenderPipeline pipeline = RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath("pixelshop","grade"))
        .withVertexShader("core/screenquad")
        .withFragmentShader(Identifier.fromNamespaceAndPath("pixelshop","core/grade"))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withBindGroupLayout(BindGroupLayout.builder().withSampler("Scene")
            .withUniform("Settings", UniformType.UNIFORM_BUFFER).build()).build();
    final ByteBuffer data = ByteBuffer.allocateDirect(164*4).order(ByteOrder.nativeOrder());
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
        if (g.neutral()) return;
        var device = RenderSystem.getDevice();
        if (settings==null) settings=device.createBuffer(()->"pixelshop settings",
            GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,data.capacity());
        prepare(target);
        data.clear();
        for (int n:g.values) data.putFloat(n);
        data.putFloat(x).putFloat(y).putFloat(w).putFloat(h).flip();
        var encoder=device.createCommandEncoder();
        encoder.writeToBuffer(settings.slice(),data);
        encoder.copyTextureToTexture(target.getColorTexture(),scratch.getColorTexture(),0,0,0,0,0,target.width,target.height);
        try (var pass=encoder.createRenderPass(()->"pixelshop",target.getColorTextureView(),Optional.empty())) {
            pass.setPipeline(pipeline);
            pass.bindTexture("Scene",scratch.getColorTextureView(),RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.setUniform("Settings",settings);
            pass.draw(3,1,0,0);
        }
    }
    void close() {
        if (scratch!=null) scratch.destroyBuffers();
        if (settings!=null) settings.close();
        scratch=null;
        settings=null;
    }
}
