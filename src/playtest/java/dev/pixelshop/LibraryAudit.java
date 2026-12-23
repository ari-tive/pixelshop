package dev.pixelshop;

import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import static dev.pixelshop.FileAudit.check;

final class LibraryAudit {
    int stage,waits;
    boolean started;
    final List<Path> created=new ArrayList<>();
    Editor editor;
    void cleanup() {
        for(Path path:created) try {Files.deleteIfExists(path);}
        catch(java.io.IOException ex) {ex.printStackTrace();}
        created.clear();
    }
    void shot(Minecraft mc,String name) {
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
            try(image) {image.writeToFile(Path.of(name+".png"));}
            catch(Exception ex) {throw new RuntimeException(ex);}
        });
    }
    void type(String text) {
        text.codePoints().forEach(cp->editor.charTyped(new CharacterEvent(cp)));
    }
    boolean tick(Minecraft mc,Screen screen,Consumer<String> click) throws Exception {
        var g=Pixelshop.current;
        switch(stage++) {
            case 0 -> {
                started=true;
                g=new Grade();g.options.mode=Options.Mode.Professional;
                g.set(11,74);
                Pixelshop.current=g;
                for(String name:List.of("Blue hour","Copper light","Moonlit ridge","Winter sky","Soft daylight","Rainy afternoon")) {
                    if(Files.exists(Library.file(name))) throw new AssertionError("Test preset already exists");
                }
                for(String name:List.of("Blue hour","Copper light")) {
                    Library.save(name,Grade.presets.get("Cold"));
                    created.add(Library.file(name));
                }
                editor=new Editor(null);
                mc.gui.setScreen(editor);
            }
            case 1 -> editor.mouseScrolled(25,80,0,-1);
            case 2,3,4,5,6 -> editor.mouseScrolled(25,80,0,-1);
            case 7 -> click.accept("Custom presets");
            case 8 -> click.accept("Save current");
            case 9 -> type("Winter sky");
            case 10 -> {
                shot(mc,"Preset-save");
                click.accept("Confirm name");check(g.name.equals("Winter sky"),"Save");
                created.add(Library.file("Winter sky"));
            }
            case 11 -> click.accept("Rename");
            case 12 -> type("Blue hour");
            case 13 -> {
                click.accept("Confirm name");check(!editor.settings.message.isEmpty(),"Name collision");
                editor.settings.replace=true;type("Moonlit ridge");
            }
            case 14 -> {
                click.accept("Confirm name");check(g.name.equals("Moonlit ridge"),"Rename");
                created.add(Library.file(g.name));
            }
            case 15 -> click.accept("Duplicate");
            case 16 -> type("Rainy afternoon");
            case 17 -> {
                click.accept("Confirm name");
                check(Library.read("Rainy afternoon").values[11]==74,"Duplicate");
                created.add(Library.file("Rainy afternoon"));
            }
            case 18 -> {
                g.set(11,10);
                click.accept("Load");
                check(g.values[11]==74,"Load");
            }
            case 19 -> {
                Path config=Files.createTempFile(Cube.folder,"import-",".json");
                created.add(config);
                Files.writeString(config,"""
                    {"saturation":83,"exposure":0,"lut":"Amber","options":{"professional":false,"timer":10}}
                    """);
                editor.settings.library.importFile(config);
                editor.settings.replace=true;
                type("Soft daylight");
            }
            case 20 -> {
                click.accept("Confirm name");check(Files.exists(Library.file("Soft daylight")),"Import");
                created.add(Library.file("Soft daylight"));
                var imported=Library.read("Soft daylight");
                check(imported.lut.equals("Amber") && imported.values[11]==83,"Imported grade");
                check(g.options.pro() && g.options.timer==0,"Preserved workspace");
                editor.mouseScrolled(editor.width-20,100,0,8);
            }
            case 21 -> {
                shot(mc,"Preset-library");
                click.accept("Shortcuts");
            }
            case 22 -> click.accept("Key 0");
            case 23 -> click.accept("Look Blue hour");
            case 24 -> {
                check("Blue hour".equals(g.options.shortcuts.get("0")),"Shortcut");
                shot(mc,"Preset-shortcuts");
                click.accept("Photography");
            }
            case 25 -> click.accept("option0");
            case 26 -> click.accept("option2");
            case 27 -> {
                check(g.options.width(g)==122880 && g.options.height(g)==69120,"128K");
                shot(mc,"Extreme-settings");
                click.accept("Done");
                check(Grade.load().options.extreme==128,"Persist size");
                Capture.request(mc);
            }
            case 28 -> {
                check(screen instanceof ExtremeConfirm,"Confirmation");
                shot(mc,"Extreme-128");
                screen.mouseClicked(new MouseButtonEvent(screen.width/2+64,screen.height/2+58,new MouseButtonInfo(0,0)),false);
            }
            case 29 -> {
                if(screen==null && ++waits<30) {stage--;return false;}
                check(screen instanceof Capture,"128K countdown");
            }
            case 30 -> screen.onClose();
            case 31 -> {
                check(screen==null,"Cancellation");
                cleanup();
                Pixelshop.current=new Grade();
                Pixelshop.current.save();
                System.out.println("LIBRARY AND EXTREME UI COMPLETE");
                return true;
            }
        }
        return false;
    }
}
