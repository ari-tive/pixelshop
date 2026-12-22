package dev.pixelshop.mixin;

import dev.pixelshop.Pixelshop;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
    @ModifyArg(method="renderLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"),index=0)
    private org.joml.Matrix4f tileProjection(org.joml.Matrix4f original) {
        return Pixelshop.project(original);
    }

    @Inject(method="renderItemInHand",at=@At("HEAD"),cancellable=true)
    private void hideHand(CallbackInfo ci) { if(Pixelshop.capturing() || Pixelshop.editing()) ci.cancel(); }

    @Inject(method="render", at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/fog/FogRenderer;endFrame()V"))
    private void grade(CallbackInfo ci) { Pixelshop.render(); }
}
