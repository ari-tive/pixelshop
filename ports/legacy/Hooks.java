package dev.pixelshop.mixin;

import dev.pixelshop.Pixelshop;
import net.minecraft.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=class_757.class,remap=false)
abstract class Renderer {
    @Inject(method="method_3188",at=@At("RETURN"))
    private void world(CallbackInfo ci){Pixelshop.world();}
    @Inject(method="method_3192",at=@At("RETURN"))
    private void frame(CallbackInfo ci){Pixelshop.frame();}
    @Inject(method="method_3172",at=@At("HEAD"),cancellable=true)
    private void hand(CallbackInfo ci){if(Pixelshop.editing()) ci.cancel();}
    @Inject(method="method_22973",at=@At("RETURN"),cancellable=true)
    private void project(CallbackInfoReturnable<Object> ci){
        if(Pixelshop.capturing()) ci.setReturnValue(Pixelshop.projection(ci.getReturnValue()));
    }
}

@Mixin(value=class_310.class,remap=false)
abstract class Client {
    @Inject(method="method_1574",at=@At("TAIL"))
    private void tick(CallbackInfo ci){Pixelshop.tick();}
}

@Mixin(value=class_329.class,remap=false)
abstract class Hud {
    @Inject(method="method_1753",at=@At("HEAD"),cancellable=true)
    private void hud(CallbackInfo ci){if(Pixelshop.editing()) ci.cancel();}
}

@Mixin(value=class_318.class,remap=false)
abstract class Photos {
    @Inject(method="method_1659",at=@At("HEAD"),cancellable=true)
    private static void shot(java.io.File dir,class_276 target,java.util.function.Consumer<class_2561> callback,CallbackInfo ci){
        if(target==class_310.method_1551().method_1522()){
            Pixelshop.screenshot(callback);
            ci.cancel();
        }
    }
}
