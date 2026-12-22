package dev.pixelshop;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.resources.Identifier;
import java.util.Optional;

final class Preview implements AutoCloseable {
    private static final RenderPipeline BLUR=RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath("pixelshop","preview"))
        .withVertexShader("core/screenquad")
        .withFragmentShader(Identifier.fromNamespaceAndPath("pixelshop","core/preview"))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withBindGroupLayout(BindGroupLayout.builder().withSampler("Scene").build()).build();
    private final TextureTarget still;

    Preview(RenderTarget target) {
        still=new TextureTarget("pixelshop preview",target.width,target.height,false,target.getColorTexture().getFormat());
        var encoder=RenderSystem.getDevice().createCommandEncoder();
        try(var pass=encoder.createRenderPass(()->"pixelshop preview",still.getColorTextureView(),Optional.empty())) {
            pass.setPipeline(BLUR);
            pass.bindTexture("Scene",target.getColorTextureView(),RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.draw(3,1,0,0);
        }
    }
    void show(RenderTarget target) {
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(
            still.getColorTexture(),target.getColorTexture(),0,0,0,0,0,target.width,target.height);
    }
    @Override public void close() { still.destroyBuffers(); }
}
