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
    private static final String MARKER=".pixelshop-playtest";
    private boolean creatingWorld;
    private Path storageTest,firstShot;
    int tick, stage, index,checks;
    int bursts;
    long timerStart;
    final LibraryAudit library=new LibraryAudit();
    final PanelAudit panels=new PanelAudit();
    final RenderAudit audit=new RenderAudit();
    final InteractionAudit interactions=new InteractionAudit();
    boolean interacted;
    boolean rendered,guiDone,uiDone,extended;
    final boolean auditing=Boolean.getBoolean("pixelshop.audit");
    final GuiChecks guiChecks=new GuiChecks();
    long requested;
    boolean preview;
    net.minecraft.client.player.ClientInput input;
    int frame;
    private void studio(net.minecraft.client.Minecraft mc,Screen screen) {
        String[] steps={"Color","Grading","Appearance","Iris","Curves","Appearance","Pearl","Light","Appearance","Graphite","Presets","Grayscale","Done"};
        if(frame>0) {
            String file="Studio-"+frame+"-"+steps[frame-1]+".png";
            Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
                try(image) { image.writeToFile(Path.of(file)); }
                catch(Exception ex) { throw new RuntimeException(ex); }
            });
        }
        if(frame==2) {
            var p=((Editor)screen).location("wheel0",.72,.69);
            click(screen,p.x,p.y);
            if(Pixelshop.current.values[20]==0) throw new AssertionError("Wheel");
        }
        if(frame==5) {
            var p=((Editor)screen).location("curve2",.5,.5);
            var event=new MouseButtonEvent(p.x,p.y,new MouseButtonInfo(0,0));
            if(!screen.mouseClicked(event,false)) throw new AssertionError("Curve point");
            var end=new MouseButtonEvent(p.x,p.y-9,new MouseButtonInfo(0,0));
            screen.mouseDragged(end,0,-9);
            screen.mouseReleased(end);
            if(Pixelshop.current.values[71]<=128) throw new AssertionError("Curve drag");
        }
        click(screen,steps[frame++]);
        if(frame==steps.length) {
            Grade saved=Grade.load();
            if(saved.appearance!=Appearance.Graphite || saved.values[11]!=0) throw new AssertionError("Appearance or preset");
            System.out.println("STUDIO COMPLETE");
            if(Boolean.getBoolean("pixelshop.full")) {
                Pixelshop.current=new Grade();
                mc.gui.setScreen(new Editor(null));
            } else mc.stop();
        }
    }
    private void click(Screen screen,String control) {
        var p=((Editor)screen).location(control,.5,.5);
        click(screen,p.x,p.y);
    }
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
                if (tick<60 || mc.gui.overlay()!=null) return;
                if(auditing && screen instanceof TitleScreen && !rendered) {
                    rendered=audit.tick(mc);
                    if(rendered) FileAudit.run();
                    return;
                }
                if(tick%10!=0) return;
                if(creatingWorld && mc.level!=null && mc.getSingleplayerServer()!=null) {
                    var world=mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
                    Files.createFile(world.resolve(MARKER));
                    creatingWorld=false;
                }
                if (stage==0 && screen!=null && screen.getClass().getSimpleName().equals("AccessibilityOnboardingScreen")) {
                    mc.gui.setScreen(new TitleScreen());
                } else if(Boolean.getBoolean("pixelshop.panels") && screen instanceof TitleScreen) {
                    Pixelshop.current=new Grade();
                    mc.gui.setScreen(new Editor(null));
                } else if(Boolean.getBoolean("pixelshop.panels") && screen instanceof Editor editor) {
                    if(panels.tick(editor,key->click(editor,key))) mc.stop();
                } else if(Boolean.getBoolean("pixelshop.liteCheck") && screen instanceof TitleScreen) {
                    if(!Options.LITE || Pixelshop.current.options.pro()) throw new AssertionError("Lite edition");
                    mc.gui.setScreen(new Editor(null));
                } else if(Boolean.getBoolean("pixelshop.liteCheck") && screen instanceof Editor editor) {
                    if(index==0) click(screen,"Settings");
                    else if(index==2) {
                        if(editor.settings.items.stream().anyMatch(a->a.label().contains("Professional"))) throw new AssertionError("Lite controls");
                        click(screen,"Settings back");
                    } else if(index==4) click(screen,"Presets");
                    else if(index==6) click(screen,"Grayscale");
                    else if(index==8) {
                        if(Pixelshop.current.values[11]!=0) throw new AssertionError("Grayscale preset");
                        System.out.println("LITE COMPLETE");
                        mc.stop();
                    }
                    index++;
                } else if (stage==0 && screen instanceof TitleScreen) {
                    stage++;
                    mc.options.pauseOnLostFocus=false;
                    mc.options.renderDistance().set(4);
                    mc.options.simulationDistance().set(5);
                    var saves=mc.getLevelSource().getBaseDir();
                    Files.createDirectories(saves);
                    try(var dirs=Files.list(saves)) {
                        var existing=dirs.filter(p->Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS))
                            .filter(p->Files.isRegularFile(p.resolve(MARKER),LinkOption.NOFOLLOW_LINKS)).findFirst();
                        if(existing.isPresent()) {
                            stage=2;
                            String id=existing.get().getFileName().toString();
                            System.out.println("Reusing playtest world "+id);
                            mc.createWorldOpenFlows().openWorld(id,mc::stop);
                        } else CreateWorldScreen.openFresh(mc,mc::stop);
                    }
                } else if (stage==1 && screen instanceof CreateWorldScreen) {
                    var create=CreateWorldScreen.class.getDeclaredMethod("onCreate");
                    create.setAccessible(true);
                    stage++;
                    creatingWorld=true;
                    create.invoke(screen);
                } else if(stage==2 && Boolean.getBoolean("pixelshop.library") && mc.level!=null && (screen==null || library.started)) {
                    if(library.tick(mc,screen,key->click(screen,key))) mc.stop();
                } else if(stage==2 && (Boolean.getBoolean("pixelshop.storage") || Boolean.getBoolean("pixelshop.extreme")) && mc.level!=null && (screen==null || index>0)) {
                    if(index==0) {
                        var g=new Grade();
                        g.resolution=32;
                        if(Boolean.getBoolean("pixelshop.extreme")) {
                            g.options.professional=true; g.options.extreme=64;
                        }
                        var folder=Files.createTempDirectory(mc.gameDirectory.toPath().toAbsolutePath().normalize(),"Photo test ");
                        storageTest=folder;
                        PhotoStorage.select(g.options,folder.toString());
                        g.save();
                        Pixelshop.current=Grade.load();
                        if(!PhotoStorage.directory(Pixelshop.current.options).equals(folder)) throw new AssertionError("Folder persistence");
                        System.out.println("STORAGE free "+Files.getFileStore(folder).getUsableSpace()+" folder "+folder);
                        Feedback.last=null;
                        Screenshot.grab(mc,false);
                        index++;
                    } else if(index==1 && Feedback.last!=null) {
                        if(!Feedback.last.getParent().equals(PhotoStorage.directory(Pixelshop.current.options))) throw new AssertionError("F2 path");
                        System.out.println("STORAGE F2 passed");
                        firstShot=Feedback.last;
                        Feedback.last=null;
                        Capture.request(mc);
                        index++;
                    } else if(index==2 && screen instanceof ExtremeConfirm) {
                        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
                            try(image) {image.writeToFile(Path.of("Extreme-confirm.png"));} catch(Exception e) {throw new RuntimeException(e);}
                        });
                        click(screen,screen.width/2+64,screen.height/2+58);
                    } else if(index==2 && screen instanceof Capture) {
                        index++;
                    } else if(index==3 && screen==null && Feedback.last!=null) {
                        var dir=PhotoStorage.directory(Pixelshop.current.options);
                        if(!Feedback.last.getParent().equals(dir) || Photos.list(dir).size()!=2) throw new AssertionError("F8 path");
                        var photo=Photos.list(dir).getFirst();
                        var picture=Photos.read(photo);
                        int k=Boolean.getBoolean("pixelshop.extreme")?64:32;
                        if(picture.width()!=k*960 || picture.height()!=k*540 || Feedback.read(photo.path()).isEmpty())
                            throw new AssertionError("Wrong dimensions or sidecar");
                        System.out.println("STORAGE "+k+"K passed "+Files.size(photo.path())+" bytes");
                        Pixelshop.current.options.extreme=0;
                        Pixelshop.current.options.screenshotFolder="";
                        Pixelshop.current.save();
                        for(Path shot:List.of(firstShot,Feedback.last)) {
                            if(!storageTest.equals(shot.normalize().getParent())) throw new AssertionError("Unexpected photo path");
                            Files.deleteIfExists(Feedback.side(shot));
                            Files.delete(shot);
                        }
                        Files.delete(storageTest);
                        mc.stop();
                    }
                } else if(stage==2 && auditing && !guiDone && mc.level!=null && (screen==null || checks>0)) {
                    guiChecks.tick(mc,key->click(screen,key));
                    if(++checks==14) {guiDone=true;checks=0;}
                } else if(stage==2 && auditing && !uiDone && mc.level!=null && (screen==null || checks>0)) {
                    switch(checks++) {
                        case 0 -> {
                            Pixelshop.current=new Grade();
                            Pixelshop.current.histogram=false;
                            Pixelshop.current.options.performance=true;
                            mc.gui.setScreen(new Editor(null));
                        }
                        case 1 -> click(screen,"Histogram");
                        case 3 -> {
                            var e=(Editor)screen;
                            if(!e.showHistogram || e.histogram.revision==0) throw new AssertionError("No low-end histogram");
                            click(screen,"Settings");
                        }
                        case 4 -> {
                            var e=(Editor)screen;
                            if(Options.LITE) {
                                if(e.settings.items.stream().anyMatch(a->a.label().contains("Professional"))) throw new AssertionError("Pro in Lite");
                            } else click(screen,"option0");
                        }
                        case 5 -> {
                            if(!Options.LITE) click(screen,"LUTs");
                            else click(screen,"Settings back");
                        }
                        case 6 -> {if(!Options.LITE) click(screen,"option0");}
                        case 7 -> {
                            if(!Options.LITE) {
                                if(!Pixelshop.current.lut.equals("Amber")) throw new AssertionError("Enable LUT");
                                click(screen,"option2");
                            }
                        }
                        case 8 -> {
                            if(!Options.LITE && !Pixelshop.current.lut.equals("Glacier")) throw new AssertionError("Select LUT");
                            Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
                                try(image) {image.writeToFile(Path.of(Options.LITE?"Lite-panel.png":"Full-panel.png"));}
                                catch(Exception ex) {throw new RuntimeException(ex);}
                            });
                        }
                        case 9 -> {if(!Options.LITE) click(screen,"option0");}
                        case 10 -> {
                            if(!Pixelshop.current.lut.isEmpty()) throw new AssertionError("Disable LUT");
                            if(!Options.LITE) click(screen,"Presets");
                        }
                        case 12 -> {
                            if(!Options.LITE) click(screen,"Neutral");
                            else click(screen,"Color");
                        }
                        case 13 -> click(screen,"Cancel");
                        case 14 -> {
                            System.out.println("AUDIT UI COMPLETE "+(Options.LITE?"Lite":"Full"));
                            uiDone=true;checks=0;
                        }
                    }
                } else if(stage==2 && auditing && uiDone && !interacted && mc.level!=null) {
                    interacted=interactions.tick(mc,screen,key->click(screen,key));
                    if(interacted) System.out.println("AUDIT interactions complete");
                } else if (stage==2 && mc.level!=null && (Boolean.getBoolean("pixelshop.features") || extended) && (screen==null || index>0)) {
                    if(index==0) {
                        Pixelshop.current=new Grade();
                        Pixelshop.current.appearance=Appearance.Iris;
                        mc.gui.setScreen(new Editor(null));
                    } else if(index==2) click(screen,"Settings");
                    else if(index==4) {
                        click(screen,"option0");
                        if(!Pixelshop.current.options.pro()) throw new AssertionError("Professional");
                    } else if(index==6) {
                        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image->{
                            try(image) { image.writeToFile(Path.of("Iris-settings.png")); }
                            catch(Exception ex) { throw new RuntimeException(ex); }
                        });
                        click(screen,"Done");
                        var g=Pixelshop.current;
                        g.options.customWidth=1280;
                        g.options.bake=true;
                        g.set(70,68);
                        g.options.original=true;
                        g.options.format=1;
                        g.options.watermark="pixelshop";
                        g.options.adaptive=false;
                    } else if(index==8) {
                        if(!Pixelshop.pass.label().equals("Cached LUT")) throw new AssertionError("Bake");
                        var g=Pixelshop.current;
                        g.fx[8]=30; g.fx[9]=30; g.fx[15]=15;
                    } else if(index==11) {
                        Feedback.start=0; Feedback.last=null;
                        Screenshot.grab(mc,false);
                    } else if(index>=15 && index<60 && Feedback.last==null) {
                        // Wait for the vanilla writer to finish before selecting the new file.
                    } else if(index>=15 && Feedback.last!=null && Feedback.start!=0 && !Feedback.last.getFileName().toString().startsWith("pixelshop_")) {
                        if(Feedback.last==null || Feedback.read(Feedback.last).isEmpty() || !Feedback.lines.containsKey("Coordinates")) throw new AssertionError("F2 details");
                        var entry=Photos.list(Feedback.last.getParent()).stream().filter(p->p.path().equals(Feedback.last)).findFirst().orElseThrow();
                        var colors=new HashSet<Integer>();
                        var test=Pixelshop.current.copy();
                        for(var theme:Appearance.values()) {
                            test.appearance=theme;
                            var path=Path.of(theme+"-details.png");
                            Files.copy(Export.copy(entry,test,true),path,StandardCopyOption.REPLACE_EXISTING);
                            var stamped=javax.imageio.ImageIO.read(path.toFile());
                            colors.add(stamped.getRGB(stamped.getWidth()/14,stamped.getHeight()/12));
                        }
                        if(colors.size()!=4) throw new AssertionError("Theme mismatch");
                        var renamed=entry.rename("pixelshop-test-"+System.currentTimeMillis());
                        if(Feedback.read(renamed).isEmpty() || Files.exists(Feedback.side(entry.path()))) throw new AssertionError("Rename");
                        var renamedEntry=Photos.list(renamed.getParent()).stream().filter(p->p.path().equals(renamed)).findFirst().orElseThrow();
                        renamedEntry.rename(entry.stem());
                        Feedback.start=0;
                        index=60;
                        Pixelshop.current.options.timer=1;
                        Pixelshop.current.options.burst=2;
                        timerStart=System.nanoTime();
                        Capture.request(mc);
                    } else if(index>17 && screen==null && Feedback.start!=0) {
                        if(!Feedback.lines.get("Resolution").startsWith("1280")) throw new AssertionError("F8 details");
                        var entry=Photos.list(Feedback.last.getParent()).stream().filter(p->p.path().equals(Feedback.last)).findFirst().orElseThrow();
                        var side=Feedback.side(entry.path());
                        if(!Files.exists(side) || !Files.exists(entry.path().resolveSibling(entry.stem()+"-processed.jpg"))) throw new AssertionError("Capture output");
                        if(System.nanoTime()-timerStart<1_000_000_000L) throw new AssertionError("Timer too early");
                        if(!Files.exists(entry.path().resolveSibling(entry.stem().replace("1280x720","original")+".png"))) throw new AssertionError("Missing ungraded version");
                        if(++bursts<2) {Feedback.start=0;return;}
                        System.out.println("AUDIT F2 all themes, timer, burst, original and processed copies passed");
                        var gallery=new Gallery(null);
                        mc.gui.setScreen(new Editor(gallery,entry));
                    } else if(index>17 && screen instanceof Editor ed && ed.photo!=null && ed.photo.target!=null) {
                        if(!ed.photo.busy) {
                            if(ed.photo.rotation==0) {ed.photo.rotation=1;ed.photo.flip=true;ed.photo.crop=10;ed.photo.size=50;ed.photo.dirty=true;}
                            else ed.photo.save(false);
                        }
                    } else if(index>17 && screen instanceof Gallery gallery && gallery.ready()) {
                        var latest=Photos.list(Feedback.last.getParent()).getFirst();
                        if(!latest.stem().contains("-edit-") || Photos.read(latest).width()!=288 || Photos.read(latest).height()!=512) throw new AssertionError("Photo rotation");
                        System.out.println("FEATURES COMPLETE");
                        mc.stop();
                    } else if(index>140) throw new AssertionError("Capture stalled");
                    index++;
                } else if (stage==2 && mc.level!=null && (screen==null || index>0) && Boolean.getBoolean("pixelshop.guiChecks")) {
                    index++;
                    guiChecks.tick(mc,key->click(screen,key));
                } else if (stage==2 && mc.level!=null && screen==null) {
                    stage++;
                    if(Boolean.getBoolean("pixelshop.studio")) Pixelshop.current=Grade.presets.get("Golden Hour").copy();
                    var editor=new Editor(null);
                    editor.showHistogram=true;
                    mc.gui.setScreen(editor);
                } else if (stage==3 && screen instanceof Editor) {
                    if(Boolean.getBoolean("pixelshop.studio") && frame<13) { studio(mc,screen); return; }
                    var grades=new ArrayList<>(Grade.presets.values());
                    if (index>0) {
                        String name=grades.get(index-1).name;
                        System.out.println("TEST grade "+name);
                        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),image -> {
                            try(image) { image.writeToFile(Path.of(name+".png")); }
                            catch(Exception ex) { throw new RuntimeException(ex); }
                        });
                    }
                    if (index==grades.size()) { stage++; click(screen,"Presets"); }
                    else Pixelshop.current=grades.get(index++).copy();
                } else if(stage==4 && screen instanceof Editor) {
                    click(screen,"Grayscale");
                    if (Pixelshop.current.values[11]!=0) throw new AssertionError("Grayscale");
                    stage++;
                } else if(stage==5 && screen instanceof Editor) {
                    var p=((Editor)screen).location("slider11",.65,.77);
                    click(screen,p.x,p.y);
                    if (!Pixelshop.current.name.equals("Custom") || Pixelshop.current.values[11]==0)
                        throw new AssertionError("Custom");
                    click(screen,"Undo");
                    if (!Pixelshop.current.name.equals("Grayscale")) throw new AssertionError("Undo");
                    click(screen,"Done");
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
                    if (!(mc.gui.screen() instanceof Capture)) {
                        if(!auditing || Files.getFileStore(mc.gameDirectory.toPath()).getUsableSpace()>1700000000L) throw new AssertionError("32K did not open");
                        System.out.println("AUDIT 32K insufficient disk guard");
                    }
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
                    click(screen,"Screenshots");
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
                    if(auditing && !Options.LITE) {
                        screen.onClose(); extended=true; stage=2;index=0;
                    } else mc.stop();
                }
            } catch(Throwable e) { e.printStackTrace(); library.cleanup(); mc.stop(); }
        });
    }
}
