package dev.pixelshop;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.*;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class Pixelshop implements ClientModInitializer {
    static Grade current;
    static boolean compare;
    static final Pass pass = new Pass();
    public void onInitializeClient() {
        current=Grade.load();
        var category=KeyMapping.Category.register(Identifier.fromNamespaceAndPath("pixelshop","controls"));
        var edit=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.pixelshop.edit",GLFW.GLFW_KEY_RIGHT_SHIFT,category));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (edit.consumeClick()) if (mc.gui.screen()==null && mc.level!=null)
                mc.gui.setScreen(new Editor(null));
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> pass.close());
    }
    public static void render() {
        var mc=Minecraft.getInstance();
        if (!compare && mc.level!=null) pass.apply(mc.gameRenderer.mainRenderTarget(),current,0,0,1,1);
    }
}
