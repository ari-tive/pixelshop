package dev.pixelshop;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import java.util.*;
import java.util.function.Consumer;
import static dev.pixelshop.FileAudit.check;

final class InteractionAudit {
    int step;
    Editor editor;
    void set(String page) {
        editor.settings=null;
        editor.settings(page);
    }
    void action(String prefix) {
        var settings=editor.settings;
        var item=settings.items.stream().filter(a->a.label().startsWith(prefix)).findFirst().orElseThrow(()->new AssertionError(prefix));
        item.run().run();
    }
    void profiles(Minecraft mc) {
        var g=Pixelshop.current;
        var o=g.options;
        o.profiles=true;o.transition=1;
        var keys=Library.contexts(mc);
        check(keys.size()>=4,"No profile contexts");
        for(var key:keys) {
            o.rules.put(key,"Grayscale");
            for(int i=0;i<20;i++) Library.tick(mc);
            check(g.values[11]==0,"Fade "+key);
            o.rules.clear();
            for(int i=0;i<20;i++) Library.tick(mc);
            check(g.values[11]==100,"Restore "+key);
        }
        o.profiles=false;
        Library.tick(mc);
        System.out.println("AUDIT profile transitions "+keys.size());
    }
    boolean tick(Minecraft mc,Screen screen,Consumer<String> click) {
        var g=Pixelshop.current;
        switch(step++) {
            case 0 -> {
                Pixelshop.current=g=new Grade();
                if(!Options.LITE) {g.options.professional=true;profiles(mc);}
                editor=new Editor(null);
                mc.gui.setScreen(editor);
            }
            case 1 -> click.accept("Settings");
            case 2 -> {
                action("Screenshot flicker");action("Screenshot details");action("Low-end mode");
                check(!g.options.flicker && !g.options.details && g.options.performance,"Common switches");
                action("Details and position");
            }
            case 3 -> {
                var before=Set.copyOf(g.options.hidden);
                for(var key:Options.fields) {
                    action(key);
                    check(before.contains(key)!=g.options.hidden.contains(key),key);
                    action(key);
                }
                for(int i=0;i<4;i++) action("Position");
                check(g.options.corner==1,"Corner cycle");
                click.accept("Color");
            }
            case 4 -> click.accept("Presets");
            case 5 -> click.accept("Grayscale");
            case 6 -> click.accept("Undo");
            case 7 -> {check(g.values[11]==100,"Undo");click.accept("Redo");}
            case 8 -> {check(g.values[11]==0,"Redo");click.accept("Reset");}
            case 9 -> {
                check(g.values[11]==100,"Reset");
                if(Options.LITE) {click.accept("Cancel");return true;}
                var p=editor.location("slider11",.5,.25);
                editor.mouseClicked(new MouseButtonEvent(p.x,p.y,new MouseButtonInfo(1,0)),false);
                check(g.options.pins.contains(11),"Pin");
                set("Search and pins");
            }
            case 10 -> {action("Search adjustments");editor.settings.input="saturation";editor.settings.submit();}
            case 11 -> {
                check(editor.settings.items.size()>2,"Search");
                action("★");editor.settings.input="66";editor.settings.submit();
                check(g.values[11]==66,"Numeric entry");
                set("Workspace");
            }
            case 12 -> {
                action("Performance indicator");action("Adaptive quality");action("Bake static grades");
                check(g.options.showFps && !g.options.adaptive && g.options.bake,"Workspace");
                set("Photography");
            }
            case 13 -> {
                action("Keep ungraded");action("Grid");action("Output");action("Aspect");
                check(g.options.original && g.options.grid==1 && g.options.format==1 && g.options.ratio==1,"Photography");
                set("Grading and masks");
            }
            case 14 -> action("Auto exposure");
            case 15 -> {if(screen!=editor) {step--;break;}action("Auto color");}
            case 16 -> {if(screen!=editor) {step--;break;}action("Color picker");}
            case 17,20 -> {
                check(screen instanceof Picker,"Picker did not open");
                screen.mouseClicked(new MouseButtonEvent(screen.width/2,screen.height/2,new MouseButtonInfo(0,0)),false);
            }
            case 18 -> {
                if(screen!=editor) {step--;break;}
                check(editor.settings.message.contains("HSL"),"Color readout");
            }
            case 19 -> action("White balance eyedropper");
            case 21 -> {
                if(screen!=editor) {step--;break;}
                set("LUTs");
            }
            case 22 -> {action("Glacier");click.accept("Done");}
            case 23 -> {
                var saved=Grade.load();
                check(saved.lut.equals("Glacier") && saved.options.pins.contains(11) && saved.options.grid==1,"Save settings");
                Pixelshop.current=new Grade();
                System.out.println("AUDIT settings, search, pins, photography, sampling and persistence passed");
                return true;
            }
        }
        return false;
    }
}
