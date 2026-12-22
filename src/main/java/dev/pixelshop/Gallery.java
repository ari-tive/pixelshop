package dev.pixelshop;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.*;

final class Gallery extends Screen {
    private static final ExecutorService reader=Executors.newSingleThreadExecutor(
        Thread.ofPlatform().daemon().name("pixelshop previews").factory());
    private enum Mode { BROWSE, RENAME, DELETE }
    private final Screen parent;
    private Mode mode=Mode.BROWSE;
    private List<Photos.Entry> files=List.of();
    private Photos.Entry selected;
    private int scroll,sidebar,rows,generation;
    private String status="",error="",dimensions="";
    private EditBox name;
    private DynamicTexture texture;
    private Future<?> job;
    private boolean loaded,expanded,exporting;
    private String filter="All";
    private void cycle() {
        var categories=new java.util.ArrayList<>(java.util.List.of("All","Favorites"));
        categories.addAll(new java.util.TreeSet<>(Pixelshop.current.options.albums.values()));
        filter=categories.get((categories.indexOf(filter)+1)%categories.size());
        refresh(null);
    }
    private boolean showDetails=Pixelshop.current.options.details;
    private void flipCard() { showDetails=!showDetails; select(selected); rebuildWidgets(); }
    private void export() {
        if(exporting || selected==null) return;
        var entry=selected;
        var g=Pixelshop.current.copy();
        exporting=true;
        reader.submit(()->{
            try {
                var path=Export.copy(entry,g,true);
                minecraft.execute(()->{exporting=false; refresh(path);});
            } catch(Exception e) {
                minecraft.execute(()->{exporting=false;error=e.getMessage();});
            }
        });
    }

    Gallery(Screen parent) {
        super(Component.literal("Screenshots"));
        this.parent=parent;
    }
    boolean ready() { return texture!=null; }
    private void button(String label,int x,int y,int w,Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,y,w,18).build());
    }
    @Override protected void init() {
        sidebar=Math.clamp(width/3,100,180);
        rows=Math.max(1,(height-58)/21);
        if(!loaded) {
            loaded=true;
            refresh(null);
            return;
        }
        if(mode==Mode.BROWSE && selected!=null && !Feedback.read(selected.path()).isEmpty()) {
            button(showDetails?"Details on":"Details off",expanded?5:width-194,4,72,this::flipCard);
            if(showDetails) button("Export",expanded?81:width-248,4,52,this::export);
        }
        if(expanded) {
            button("Back",width-54,4,50,()->expand(false));
            return;
        }
        int bottom=height-23;
        if(mode==Mode.BROWSE) {
            if(Pixelshop.current.options.pro()) button(font.plainSubstrByWidth(filter,Math.max(40,width-268)),5,4,Math.min(100,width-258),this::cycle);
            button("Back",width-55,4,50,this::onClose);
            button("Refresh",width-119,4,60,()->refresh(selected==null?null:selected.path()));
            if(selected!=null) {
                if(Pixelshop.current.options.pro()) button("Edit",60,bottom,47,()->{
                    loaded=false;
                    minecraft.gui.setScreen(new Editor(this,selected));
                });
                button("<",5,bottom,24,()->step(-1));
                button(">",32,bottom,24,()->step(1));
                button("View",width-178,bottom,50,()->expand(true));
                button("Rename",width-124,bottom,62,()->mode(Mode.RENAME));
                button("Delete",width-58,bottom,53,()->mode(Mode.DELETE));
            }
        } else {
            if(mode==Mode.RENAME) {
                name=addRenderableWidget(new EditBox(font,7,bottom,width-139,18,Component.literal("File name")));
                name.setMaxLength(184);
                name.setValue(selected.stem());
                setInitialFocus(name);
            }
            boolean deleting=mode==Mode.DELETE;
            button("Cancel",width-(deleting?65:126),bottom,57,()->mode(Mode.BROWSE));
            button(deleting?"Delete":"Save",width-(deleting?130:65),bottom,60,this::commit);
        }
    }
    private void commit() {
        try {
            Path next=null;
            if(mode==Mode.RENAME) next=selected.rename(name.getValue());
            else if(mode==Mode.DELETE) selected.delete();
            var options=Pixelshop.current.options;
            var album=options.albums.remove(selected.name());
            boolean favorite=options.favorites.remove(selected.name());
            if(next!=null) {
                if(album!=null) options.albums.put(next.getFileName().toString(),album);
                if(favorite) options.favorites.add(next.getFileName().toString());
            }
            mode=Mode.BROWSE;
            refresh(next);
        } catch(IOException | RuntimeException e) {
            error=e.getMessage()==null?"Could not change file":e.getMessage();
        }
    }
    private void mode(Mode next) { mode=next; error=""; rebuildWidgets(); }
    private void expand(boolean next) { expanded=next; rebuildWidgets(); }
    private void refresh(Path path) {
        error="";
        try {
            files=Photos.list(minecraft.gameDirectory.toPath().resolve("screenshots"));
            var o=Pixelshop.current.options;
            if(!filter.equals("All")) files.removeIf(p->filter.equals("Favorites")?!o.favorites.contains(p.name()):!filter.equals(o.albums.get(p.name())));
        } catch(IOException e) { files=List.of(); error="Could not read screenshots folder"; }
        select(files.stream().filter(f->f.path().equals(path)).findFirst().orElse(files.isEmpty()?null:files.getFirst()));
        rebuildWidgets();
    }
    private void release() {
        generation++;
        if(job!=null) job.cancel(false);
        if(texture!=null) { texture.close(); texture=null; }
    }
    private void select(Photos.Entry photo) {
        release();
        selected=photo;
        dimensions="";
        if(photo==null) { status="No PNG screenshots yet"; scroll=0; return; }
        int index=files.indexOf(photo);
        scroll=Math.clamp(scroll,Math.max(0,index-rows+1),Math.min(index,Math.max(0,files.size()-rows)));
        status="Loading preview...";
        int token=generation;
        var grade=Pixelshop.current.copy();
        boolean stamp=showDetails;
        job=reader.submit(()->{
            try {
                var picture=Photos.read(photo);
                if(stamp) Feedback.stamp(picture.image(),Feedback.read(photo.path()),grade);
                minecraft.execute(()->{
                    if(generation!=token) return;
                    var src=picture.image();
                    NativeImage pixels=new NativeImage(src.getWidth(),src.getHeight(),false);
                    for(int y=0;y<src.getHeight();y++) for(int x=0;x<src.getWidth();x++)
                        pixels.setPixel(x,y,src.getRGB(x,y));
                    texture=new DynamicTexture(()->"pixelshop photo",pixels);
                    dimensions=picture.width()+" × "+picture.height();
                    status="";
                });
            } catch(Exception ex) {
                minecraft.execute(()->{ if(generation==token) status="Preview unavailable"; });
            }
        });
    }
    private void step(int direction) {
        if(!files.isEmpty()) { select(files.get(Math.floorMod(files.indexOf(selected)+direction,files.size()))); rebuildWidgets(); }
    }
    @Override public void removed() { release(); }
    @Override public void onClose() {
        if(expanded) expand(false);
        else if(mode!=Mode.BROWSE) mode(Mode.BROWSE);
        else minecraft.gui.setScreen(parent);
    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int x,int y,float t) {}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float t) {
        g.fill(0,0,width,height,0xff15171b);
        int left=expanded?0:sidebar+4, top=expanded?0:28, bottom=expanded?height:height-49;
        if(texture!=null) {
            var pixels=texture.getPixels();
            double ratio=Math.min((width-left-4.)/pixels.getWidth(),(bottom-top-2.)/pixels.getHeight());
            int w=Math.max(1,(int)(pixels.getWidth()*ratio)),h=Math.max(1,(int)(pixels.getHeight()*ratio));
            int u=(width+left-w)/2,v=(top+bottom-h)/2;
            g.blit(texture.getTextureView(),RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR),
                u,v,u+w,v+h,0,1,0,1);
        } else g.centeredText(font,Component.literal(status),(left+width)/2,(top+bottom)/2,0xffced6df);
        if(!expanded) {
            g.fill(0,0,width,26,0xff22252b);
            if(!Pixelshop.current.options.pro()) g.text(font,width<360?"Photos":"Photos / "+files.size(),8,9,0xff92c9ff,false);
            g.fill(0,27,sidebar,height-27,0xff202328);
            for(int i=0;i<rows && scroll+i<files.size();i++) {
                var file=files.get(scroll+i);
                int row=29+i*21;
                if(file==selected) g.fill(3,row,sidebar-3,row+20,0xff285584);
                String label=file.stem();
                if(font.width(label)>sidebar-14) label="..."+font.plainSubstrByWidth(label,sidebar-24,true);
                g.text(font,label,7,row+6,0xfff1f4fa,false);
                if(x<sidebar && y>=row && y<row+20) g.setTooltipForNextFrame(Component.literal(file.name()),x,y);
            }
            if(selected!=null) {
                String info=mode==Mode.DELETE?"Delete "+selected.name()+"?":dimensions+"  "+selected.name();
                g.text(font,font.plainSubstrByWidth(info,width-sidebar-10),sidebar+5,height-44,
                    mode==Mode.DELETE?0xffff8c85:0xffd3dbe6,false);
            }
            if(mode==Mode.DELETE) g.text(font,"Delete forever?",6,height-18,0xffff8880,false);
            if(!error.isEmpty()) {
                g.fill(0,height-57,width,height-29,0xff351c22);
                g.text(font,font.plainSubstrByWidth(error,width-12),6,height-48,0xffffaba6,false);
            }
        }
        super.extractRenderState(g,x,y,t);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        if(mode!=Mode.BROWSE) return false;
        if(expanded) step(dy>0?-1:1);
        else scroll=Math.clamp(scroll-(int)Math.signum(dy)*3,0,Math.max(0,files.size()-rows));
        return true;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if(super.mouseClicked(e,twice)) return true;
        if(mode!=Mode.BROWSE || e.button()!=0) return false;
        if(expanded) { expand(false); return true; }
        if(e.x()<sidebar && e.y()>=29 && e.y()<29+21*rows) {
            int index=scroll+((int)e.y()-29)/21;
            if(index<files.size()) {
                if(files.get(index)!=selected) { select(files.get(index)); rebuildWidgets(); }
                if(twice) expand(true);
            }
        } else if(e.x()>sidebar && e.y()>28 && e.y()<height-49 && texture!=null) expand(true);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent event) {
        if(mode==Mode.RENAME && event.key()==GLFW.GLFW_KEY_ENTER) { commit(); return true; }
        if(mode==Mode.BROWSE) {
            if(event.key()==GLFW.GLFW_KEY_LEFT) { step(-1); return true; }
            if(event.key()==GLFW.GLFW_KEY_RIGHT) { step(1); return true; }
        }
        return super.keyPressed(event);
    }
}
