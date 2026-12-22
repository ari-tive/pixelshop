package dev.pixelshop;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import java.nio.file.*;
import java.util.*;

public class Playtest implements ClientModInitializer {
    int tick, stage, index;
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            try {
                if (++tick>6000) throw new AssertionError("Timeout");
                var screen=mc.gui.screen();
                if (tick%200==0) System.out.println("TEST "+stage+" "+screen);
                if (tick<60 || tick%10!=0 || mc.gui.overlay()!=null) return;
                if (stage==0 && screen!=null && screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen")) {
                    mc.gui.setScreen(new TitleScreen());
                } else if (stage==0 && screen instanceof TitleScreen) {
                    stage++;
                    mc.options.renderDistance().set(4);
                    mc.options.simulationDistance().set(5);
                    CreateWorldScreen.openFresh(mc,mc::stop);
                } else if (stage==1 && screen instanceof CreateWorldScreen) {
                    var create=CreateWorldScreen.class.getDeclaredMethod("onCreate");
                    create.setAccessible(true);
                    stage++;
                    create.invoke(screen);
                } else if (stage==2 && mc.level!=null && screen==null) {
                    stage++;
                    mc.gui.setScreen(new Editor(null));
                } else if (stage==3 && screen instanceof Editor) {
                    var grades=new ArrayList<>(Grade.presets.values());
                    if (index>0) {
                        String name=grades.get(index-1).name;
                        System.out.println("TEST grade "+name);
                        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image -> {
                            try(image) { image.writeToFile(Path.of(name+".png")); }
                            catch(Exception ex) { throw new RuntimeException(ex); }
                        });
                    }
                    if (index==grades.size()) { stage++; screen.onClose(); }
                    else Pixelshop.current=grades.get(index++).copy();
                } else if(stage==4) {
                    System.out.println("PLAYTEST COMPLETE");
                    mc.stop();
                }
            } catch(Throwable e) { e.printStackTrace(); mc.stop(); }
        });
    }
}
