package dev.pixelshop.mixin;

import dev.pixelshop.Pixelshop;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

@Mixin(Hud.class)
abstract class HudMixin {
    @ModifyExpressionValue(method="extractRenderState",at=@At(value="FIELD",target="Lnet/minecraft/client/gui/Hud;isHidden:Z"))
    private boolean editorPreview(boolean hidden) {
        return hidden || Pixelshop.editing();
    }
}
