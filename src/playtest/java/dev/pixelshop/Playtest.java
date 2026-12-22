package dev.pixelshop;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import java.nio.file.*;
import java.util.*;

public class Playtest implements ClientModInitializer {
    int tick, stage, index;
    long requested;
    boolean preview;
    net.minecraft.client.player.ClientInput input;
    private void click(Screen screen,int x,int y) {
        var event=new MouseButtonEvent(x,y,new MouseButtonInfo(0,0));
        if(!screen.mouseClicked(event,false)) throw new AssertionError("Missed control");
        screen.mouseReleased(event);
    }
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            try {
                if (++tick>18000) throw new AssertionError("Timeout");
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
                    var editor=new Editor(null);
                    editor.showHistogram=true;
                    mc.gui.setScreen(editor);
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
                    if (index==grades.size()) { stage++; click(screen,85,10); }
                    else Pixelshop.current=grades.get(index++).copy();
                } else if(stage==4 && screen instanceof Editor) {
                    click(screen,screen.width-50,108);
                    if (Pixelshop.current.values[11]!=0) throw new AssertionError("Grayscale");
                    stage++;
                } else if(stage==5 && screen instanceof Editor) {
                    click(screen,screen.width-85,189);
                    if (!Pixelshop.current.name.equals("Custom") || Pixelshop.current.values[11]==0)
                        throw new AssertionError("Custom");
                    click(screen,screen.width-130,10);
                    if (!Pixelshop.current.name.equals("Grayscale")) throw new AssertionError("Undo");
                    click(screen,screen.width-25,screen.height-12);
                    if (!Grade.load().name.equals("Grayscale")) throw new AssertionError("Save");
                    stage++;
                } else if(stage==6 && screen==null) {
                    Pixelshop.current=Grade.presets.get("Cold").copy();
                    Pixelshop.current.resolution=8;
                    input=mc.player.input;
                    requested=System.nanoTime();
                    Capture.request(mc);
                    stage++;
                } else if(stage==7 && screen instanceof Capture && !preview) {
                    if(System.nanoTime()-requested<5_000_000_000L || mc.player.input==input)
                        throw new AssertionError("Countdown or input lock");
                    preview=true;
                    Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
                        try(image) { image.writeToFile(Path.of("Preview.png")); }
                        catch(Exception ex) { throw new RuntimeException(ex); }
                    });
                } else if(stage==7 && preview && screen==null) {
                    if(mc.player.input!=input) throw new AssertionError("Input not restored");
                    Pixelshop.current.resolution=32;
                    Capture.start(mc);
                    if (!(mc.gui.screen() instanceof Capture)) throw new AssertionError("32K did not open");
                    stage++;
                } else if(stage==8 && screen instanceof Capture && !Boolean.getBoolean("pixelshop.largePhotos")) {
                    screen.onClose();
                } else if(stage==8 && screen==null) {
                    Pixelshop.current.resolution=4;
                    mc.gui.setScreen(new Capture(mc,true));
                    stage++;
                } else if(stage==9 && screen==null) {
                    if(mc.player.input!=input) throw new AssertionError("Input not restored");
                    mc.gui.setScreen(new Editor(null));
                    stage++;
                } else if(stage==10 && screen instanceof Editor) {
                    click(screen,25,screen.height-56);
                    stage++;
                } else if(stage==11 && screen instanceof Gallery) {
                    if(!((Gallery)screen).ready()) return;
                    Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
                        try(image) { image.writeToFile(Path.of("Gallery.png")); }
                        catch(Exception ex) { throw new RuntimeException(ex); }
                    });
                    click(screen,screen.width-150,screen.height-14);
                    stage++;
                } else if(stage==12 && screen instanceof Gallery) {
                    screen.onClose();
                    click(screen,screen.width-88,screen.height-14);
                    stage++;
                } else if(stage==13 && screen instanceof Gallery) {
                    screen.onClose();
                    click(screen,screen.width-30,screen.height-14);
                    stage++;
                } else if(stage==14 && screen instanceof Gallery) {
                    screen.onClose();
                    screen.onClose();
                    stage++;
                } else if(stage==15 && screen instanceof Editor) {
                    System.out.println("PLAYTEST COMPLETE");
                    mc.stop();
                }
            } catch(Throwable e) { e.printStackTrace(); mc.stop(); }
        });
    }
}
