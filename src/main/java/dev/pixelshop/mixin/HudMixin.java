package dev.pixelshop.mixin;

import dev.pixelshop.Pixelshop;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

@Mixin(Hud.class)
abstract class HudMixin {
    @org.spongepowered.asm.mixin.injection.Inject(method="extractRenderState",at=@At("TAIL"))
    private void overlay(net.minecraft.client.gui.GuiGraphicsExtractor gui,net.minecraft.client.DeltaTracker time,
                         org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        dev.pixelshop.Feedback.draw(gui);
    }
    @ModifyExpressionValue(method="extractRenderState",at=@At(value="FIELD",target="Lnet/minecraft/client/gui/Hud;isHidden:Z"))
    private boolean editorPreview(boolean hidden) {
        return hidden || Pixelshop.editing();
    }
}
