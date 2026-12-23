package dev.pixelshop;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.input.*;
import static dev.pixelshop.FileAudit.check;

final class PanelAudit {
    private final List<String> rows=new ArrayList<>(List.of("Light","Color","Grading","Curves","Mixer","Levels","Balance","Channels","Selective","Mapping","Filter","Effects"));
    private int phase,index,wait;
    private String last="";
    PanelAudit() {
        rows.addAll(2,Editor.advanced.subList(0,3));
        rows.addAll(Editor.advanced.subList(3,Editor.advanced.size()));
    }
    private void configs() throws Exception {
        var dir=java.nio.file.Files.createTempDirectory("pixelshop-modes");
        var primary=dir.resolve("pixelshop.json");
        var legacy=dir.resolve("pixelshop-lite.json");
        try {
            check(Grade.load(primary,legacy).options.mode==Options.Mode.Normal,"New install");
            String beta="""
                {"preset":"Custom","resolution":8,"saturation":73,"options":{"professional":true,"timer":3}}
                """;
            java.nio.file.Files.writeString(legacy,beta.replace("true","false"));
            var lite=Grade.load(primary,legacy);
            check(lite.options.lightweight() && lite.options.fast() && lite.values[11]==73,"Beta Lite");
            java.nio.file.Files.writeString(primary,beta);
            var full=Grade.load(primary,legacy);
            check(full.options.pro() && full.options.timer==3 && full.resolution==8,"Beta Full priority");
            for(var mode:Options.Mode.values()) {
                full.options.mode=mode;
                full.save(primary);
                var saved=Grade.load(primary,legacy);
                check(saved.options.mode==mode && saved.values[11]==73 && saved.options.timer==3,"Saved "+mode);
            }
            check(java.nio.file.Files.readString(legacy).equals(beta.replace("true","false")),"Legacy file changed");
            System.out.println("CONFIG MIGRATION COMPLETE");
        } finally {
            java.nio.file.Files.deleteIfExists(primary);
            java.nio.file.Files.deleteIfExists(legacy);
            java.nio.file.Files.deleteIfExists(dir);
        }
    }
    boolean tick(Editor editor,Consumer<String> click) throws Exception {
        var g=Pixelshop.current;
        switch(phase) {
            case 0 -> {configs();click.accept("Settings");}
            case 1 -> click.accept("Professional");
            case 2 -> {
                check(g.options.pro(),"Mode");
                if(!last.isEmpty()) {
                    if(Editor.advanced.contains(last)) {
                        check(editor.settings!=null && editor.settings.page.equals(last) && (editor.settings.library!=null || !editor.settings.items.isEmpty()),last);
                    } else {
                        check(editor.settings==null,last);
                        if(last.equals("Grading")) editor.location("wheel0",.5,.5);
                        else if(last.equals("Curves")) editor.location("curve1",.5,.5);
                        else editor.location("slider"+Grade.pages.get(last).getFirst(),.5,.5);
                    }
                    last="";
                }
                if(index<rows.size()) {
                    String row=rows.get(index);
                    try {editor.location(row,.5,.5);}
                    catch(IllegalArgumentException e) {
                        if(wait++>12) throw new AssertionError("Cannot scroll to "+row);
                        editor.mouseScrolled(30,80,0,-1);
                        return false;
                    }
                    click.accept(row);
                    last=row;index++;
                    return false;
                }
                System.out.println("AUDIT clicked all "+rows.size()+" adjustment sections");
                click.accept("Collapse");
            }
            case 3 -> click.accept("Collapse");
            case 4 -> {
                var point=editor.location("Resize panel",.5,.5);
                var event=new MouseButtonEvent(point.x,point.y,new MouseButtonInfo(0,0));
                editor.mouseClicked(event,false);
                editor.mouseDragged(new MouseButtonEvent(point.x-25,point.y,new MouseButtonInfo(0,0)),-25,0);
                editor.mouseReleased(event);
                check(g.options.panelWidth>266,"Resize");
            }
            case 5 -> {
                var point=editor.location("Move panel",.5,.5);
                var event=new MouseButtonEvent(point.x,point.y,new MouseButtonInfo(0,0));
                editor.mouseClicked(event,false);
                editor.mouseDragged(new MouseButtonEvent(point.x-12,point.y,new MouseButtonInfo(0,0)),-12,0);
                editor.mouseReleased(event);
                check(g.options.inset>0,"Move");
            }
            case 6 -> click.accept("Appearance");
            case 7 -> click.accept("Pearl");
            case 8 -> {
                check(g.appearance==Appearance.Pearl,"Appearance");
                click.accept("Settings");
            }
            case 9 -> {g.options.extreme=64;g.set(11,73);click.accept("Lightweight");}
            case 10 -> {
                check(g.options.lightweight() && g.options.fast() && !g.options.extremeEnabled(),"Lightweight");
                for(String tab:List.of("Light","Color","Filter","Effects")) editor.location(tab,.5,.5);
                try {editor.location("Curves",.5,.5);throw new AssertionError("Hidden curves");}
                catch(IllegalArgumentException expected) {}
                for(String tab:Editor.advanced) {
                    try {editor.location(tab,.5,.5);throw new AssertionError("Still visible "+tab);}
                    catch(IllegalArgumentException expected) {}
                }
                net.minecraft.client.Screenshot.takeScreenshot(net.minecraft.client.Minecraft.getInstance().gameRenderer.mainRenderTarget(),image->{
                    try(image) {image.writeToFile(java.nio.file.Path.of("Gamma-modes.png"));}
                    catch(Exception ex) {throw new RuntimeException(ex);}
                });
                click.accept("Normal");
            }
            case 11 -> {
                check(g.options.mode==Options.Mode.Normal && !g.options.fast(),"Normal");
                editor.location("Curves",.5,.5);
                click.accept("Professional");
            }
            case 12 -> {
                check(g.options.extremeEnabled() && g.values[11]==73,"Restore Pro settings");
                click.accept("Lightweight");
            }
            case 13 -> click.accept("Presets");
            case 14 -> click.accept("Grayscale");
            case 15 -> {
                check(g.values[11]==0 && g.options.lightweight(),"Lightweight preset");
                System.out.println("PANEL CHECKS COMPLETE");
                return true;
            }
        }
        phase++;
        return false;
    }
}
