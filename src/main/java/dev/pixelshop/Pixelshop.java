package dev.pixelshop;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.*;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class Pixelshop implements ClientModInitializer {
    static Grade current;
    static boolean compare,bypassed;
    static final Pass pass = new Pass();
    public void onInitializeClient() {
        current=Grade.load();
        var category=KeyMapping.Category.register(Identifier.fromNamespaceAndPath("pixelshop","controls"));
        var edit=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.pixelshop.edit",GLFW.GLFW_KEY_RIGHT_SHIFT,category));
        var photo=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.pixelshop.photo",GLFW.GLFW_KEY_F8,category));
        var bypass=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.pixelshop.bypass",GLFW.GLFW_KEY_UNKNOWN,category));
        var shortcuts=new KeyMapping[Options.LITE?0:4];
        for(int i=0;i<shortcuts.length;i++) shortcuts[i]=KeyMappingHelper.registerKeyMapping(new KeyMapping("key.pixelshop.slot"+i,GLFW.GLFW_KEY_UNKNOWN,category));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while(bypass.consumeClick()) bypassed=!bypassed;
            for(int i=0;i<shortcuts.length;i++) while(shortcuts[i].consumeClick()) {
                var name=current.options.shortcuts.get(""+i);
                if(current.options.pro() && name!=null) try { Library.apply(current,Library.read(name)); }
                catch(Exception ignored) {}
            }
            Library.tick(mc);
            while (photo.consumeClick()) if (mc.gui.screen()==null && mc.level!=null) Capture.request(mc);
            while (edit.consumeClick()) if (mc.gui.screen()==null && mc.level!=null)
                mc.gui.setScreen(new Editor(null));
            Capture.tick(mc);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> pass.close());
    }
    public static void render() {
        var mc=Minecraft.getInstance();
        if(mc.gui.screen() instanceof ExtremeConfirm) return;
        if(mc.gui.screen() instanceof Editor editor) {
            if(editor.photo!=null) return;
            editor.thumbnail(mc.gameRenderer.mainRenderTarget());
        }
        if(mc.gui.screen() instanceof Picker picker) { picker.sample(mc.gameRenderer.mainRenderTarget()); return; }
        if(mc.gui.screen() instanceof Capture capture) capture.capture(mc.gameRenderer.mainRenderTarget());
        else if (!bypassed && !compare && (!current.includeGui || editing()) && mc.level!=null) pass.apply(mc.gameRenderer.mainRenderTarget(),current,0,0,1,1);
        if(mc.gui.screen() instanceof Editor editor && mc.level!=null)
            editor.backdrop(mc.gameRenderer.mainRenderTarget());
    }
    public static void beforePresent() {
        if(bypassed || current==null || !current.includeGui || compare) return;
        var mc=Minecraft.getInstance();
        if(!mc.isGameLoadFinished() || mc.gui.screen() instanceof ExtremeConfirm || capturing() || mc.gui.screen() instanceof Gallery || mc.gui.screen() instanceof Picker || editing()) return;
        var target=mc.gameRenderer.mainRenderTarget();
        if(target.getColorTextureView()!=null) pass.apply(target,current,0,0,1,1);
    }
    public static boolean editing() {
        var mc=Minecraft.getInstance();
        return mc!=null && mc.gui!=null && mc.gui.screen() instanceof Editor;
    }
    public static boolean capturing() {
        return Minecraft.getInstance().gui.screen() instanceof Capture;
    }
    public static org.joml.Matrix4f project(org.joml.Matrix4f projection) {
        return Minecraft.getInstance().gui.screen() instanceof Capture capture ? capture.project(projection) : projection;
    }
}
