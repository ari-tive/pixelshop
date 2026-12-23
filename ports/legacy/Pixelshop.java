package dev.pixelshop;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.*;
import java.nio.file.*;
import java.util.concurrent.CompletableFuture;
import org.lwjgl.glfw.GLFW;

public final class Pixelshop implements ClientModInitializer {
    static Grade current;
    static boolean bypassed,compare;
    static final Pass pass=new Pass();
    static int fps=60;
    static int frames;
    static long start;
    private static final class_304[] keys=new class_304[7];

    public void onInitializeClient() {
        current=Grade.load();
        var category="key.category.pixelshop.controls";
        String[] names={"edit","photo","bypass","slot0","slot1","slot2","slot3"};
        for(int i=0;i<keys.length;i++)
            keys[i]=KeyBindingHelper.registerKeyBinding(new class_304("key.pixelshop."+names[i],
                    i==0?GLFW.GLFW_KEY_RIGHT_SHIFT:i==1?GLFW.GLFW_KEY_F8:-1,category));
    }
    public static void tick() {
        if(current==null) return;
        var mc=class_310.method_1551();
        Library.tick(mc);
        for(int i=0;i<keys.length;i++) while(keys[i].method_1436()) {
            if(mc.field_1687==null || mc.field_1755!=null) continue;
            if(i==0) mc.method_1507(new Editor(null));
            else if(i==1) Capture.request(mc);
            else if(i==2) bypassed=!bypassed;
            else if(current.options.pro()) {
                var name=current.options.shortcuts.get(""+(i-3));
                if(name!=null) try{Library.apply(current,Library.read(name));}
                catch(Exception ex){notifyUser("Preset unavailable: "+name);}
            }
        }
        Capture.tick(mc);
    }
    static void notifyUser(String message) {
        class_310.method_1551().field_1705.method_1758(class_2561.method_43470(message),false);
    }
    public static boolean capturing(){return class_310.method_1551().field_1755 instanceof Capture;}
    public static boolean editing(){return class_310.method_1551().field_1755 instanceof Screen;}
    static RenderTarget target(){
        var mc=class_310.method_1551();
        var f=mc.method_1522();
        var w=mc.method_22683();
        return new RenderTarget(w.method_4489(),w.method_4506(),f.method_30277(),f.method_30278());
    }
    public static Object projection(Object matrix) {
        if(class_310.method_1551().field_1755 instanceof Capture shot)
            return shot.project((org.joml.Matrix4f)matrix);
        return matrix;
    }
    static boolean grading(){
        return !compare && !bypassed && (!current.neutral() || current.options.pro() &&
            (!current.lut.isEmpty() || !java.util.Arrays.equals(current.fx,Effects.defaults)));
    }
    public static void world() {
        var screen=class_310.method_1551().field_1755;
        if(current==null || !(screen instanceof Screen) && (current.includeGui || !grading())) return;
        try(State state=new State()){
            var t=target();
            if(screen instanceof Capture shot) shot.capture(t);
            else if(screen instanceof Picker picker) picker.sample(t);
            else if(!(screen instanceof Gallery || screen instanceof Editor e && e.photo!=null)){
                if(grading()) pass.apply(t,current,0,0,1,1);
                if(screen instanceof Editor editor) {
                    editor.thumbnail(t);
                    editor.backdrop(t);
                }
            }
        }
    }
    public static void frame(){
        if(current==null) return;
        long now=System.nanoTime();
        frames++;
        if(now-start>1000000000L){fps=frames;frames=0;start=now;}
        var mc=class_310.method_1551();
        var screen=mc.field_1755;
        var o=current.options;
        boolean overlay=screen==null && mc.field_1687!=null &&
            (o.pro() && (o.grid!=0 || o.showFps) || now-Feedback.start<260000000L);
        boolean include=current.includeGui && !(screen instanceof Screen) && grading();
        if(!(screen instanceof Screen) && !include && !overlay) return;
        try(State state=new State()){
            var t=target();
            if(include) pass.apply(t,current,0,0,1,1);
            var win=mc.method_22683();
            var gui=new Overlay(t,win.method_4486(),win.method_4502());
            if(screen instanceof Screen editor){
                int x=(int)(mc.field_1729.method_1603()*gui.width/Math.max(1,win.method_4480()));
                int y=(int)(mc.field_1729.method_1604()*gui.height/Math.max(1,win.method_4507()));
                editor.extractRenderState(gui,x,y,0);
            } else if(overlay) Feedback.draw(gui);
            gui.flush();
        }
    }
    private static class_2561 link(String label,Path p){
        return class_2561.method_43470("["+label+"]").method_27694(style->style.method_36139(0x83bcff)
            .method_30938(true).method_10958(new class_2558(class_2558.class_2559.field_11746,p.toAbsolutePath().toString())));
    }
    static class_2561 saved(Path file){
        return class_2561.method_43470("Saved "+file.getFileName()+" ").method_10852(link("Open file",file))
            .method_27693(" ").method_10852(link("Open folder",file.getParent()));
    }
    public static void screenshot(java.util.function.Consumer<class_2561> callback) {
        var mc=class_310.method_1551();
        var grade=current.copy();
        var t=target();
        var details=Feedback.describe(grade,t.width,t.height);
        try(State state=new State()){
            Screenshot.takeScreenshot(t,image->CompletableFuture.runAsync(()->{
                try(image){
                    var folder=Files.createDirectories(PhotoStorage.directory(grade.options));
                    var file=folder.resolve(java.time.LocalDateTime.now().format(
                        java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss.SSS"))+".png");
                    for(int i=0;i<image.pixels.length;i++) image.pixels[i]|=0xff000000;
                    try(var out=Files.newOutputStream(file,StandardOpenOption.CREATE_NEW)){
                        javax.imageio.ImageIO.write(image,"png",out);
                    }
                    mc.execute(()->{Feedback.saved(file,details);callback.accept(saved(file));});
                } catch(Exception ex){mc.execute(()->callback.accept(class_2561.method_43470("Screenshot failed: "+ex.getMessage())));}
            }));
        }
    }
}
