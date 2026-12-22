package dev.pixelshop.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.pixelshop.Feedback;

@Mixin(Screenshot.class)
abstract class ScreenshotMixin {
    @ModifyVariable(method="lambda$grab$2",at=@At("STORE"),index=4)
    private static java.io.File screenshotDirectory(java.io.File directory) {
        return dev.pixelshop.PhotoStorage.vanilla(directory);
    }

    @Inject(method="lambda$grab$3",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/platform/NativeImage;writeToFile(Ljava/io/File;)V",shift=At.Shift.AFTER))
    private static void saved(NativeImage image,java.io.File file,java.util.function.Consumer<?> callback,CallbackInfo ci) {
        int w=image.getWidth(),h=image.getHeight();
        Minecraft.getInstance().execute(()->Feedback.saved(file.toPath(),w,h));
    }
}
