package dev.pixelshop;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.BossEvent;
import java.nio.file.Path;
import java.util.*;

final class GuiChecks {
    private int stage;
    private void shot(Minecraft mc,String file) {
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
            try(image) { image.writeToFile(Path.of(file+".png")); }
            catch(Exception e) { throw new RuntimeException(e); }
        });
    }
    void tick(Minecraft mc,java.util.function.Consumer<String> click) {
        switch(stage++) {
            case 0 -> {
                var boss=new ServerBossEvent(UUID.randomUUID(),Component.literal("Test boss"),BossEvent.BossBarColor.PURPLE,BossEvent.BossBarOverlay.PROGRESS);
                mc.gui.hud.getBossOverlay().update(ClientboundBossEventPacket.createAddPacket(boss));
                Pixelshop.current=Grade.presets.get("Grayscale").copy();
            }
            case 1 -> shot(mc,"HudOff");
            case 2 -> mc.gui.setScreen(new Editor(null));
            case 3 -> {
                shot(mc,"CheckboxOff");
                click.accept("Include GUI");
            }
            case 4 -> {
                shot(mc,"CheckboxOn");
                click.accept("Presets");
            }
            case 5 -> click.accept("Grayscale");
            case 6 -> {
                click.accept("Done");
                if(!Grade.load().includeGui) throw new AssertionError("Include GUI not saved");
            }
            case 7 -> shot(mc,"HudOn");
            case 8 -> mc.gui.setScreen(new Screen(Component.literal("Color test")) {
                @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float delta) {
                    g.fill(25,25,80,80,0xffff0000);
                    g.fill(80,25,135,80,0xff00ff00);
                }
            });
            case 9 -> shot(mc,"ScreenOn");
            case 10 -> Pixelshop.current.includeGui=false;
            case 11 -> shot(mc,"ScreenOff");
            case 12 -> mc.gui.setScreen(null);
            case 13 -> {
                System.out.println("GUI CHECKS COMPLETE");
                if(!Boolean.getBoolean("pixelshop.audit")) mc.stop();
            }
        }
    }
}
