package dev.pixelshop;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;
import net.minecraft.network.chat.Component;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.LinearGradientPaint;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.*;
import static dev.pixelshop.Canvas.alpha;

final class Editor extends Screen {
    private static final List<String> essentials=List.of("Light","Color","Filter","Effects");
    void switchMode(Options.Mode mode) {
        grade().options.mode=mode;
        if(grade().options.lightweight() && !essentials.contains(page)) page="Color";
        navOffset=scroll=0;
        focused=-1;
        collapsed=false;
        clearPreviews();
        dirty=true;
    }
    private static final List<String> tools=List.of("Light","Color","Grading","Curves","Mixer","Levels",
        "Balance","Channels","Selective","Mapping","Filter","Effects");
    private static final List<String> titles=List.of("Light","Color","Color grading","Tone curve","Color mixer","Levels",
        "Color balance","Channels","Selective color","Gradient map","Photo filter","Effects");
    private final Screen parent;
    final Histogram histogram=new Histogram();
    boolean showHistogram;
    final Grade original=Pixelshop.current.copy();
    private final Deque<Grade> undo=new ArrayDeque<>(), redo=new ArrayDeque<>();
    private final Canvas ui=new Canvas();
    private final List<com.mojang.blaze3d.pipeline.TextureTarget> previews=new ArrayList<>();
    private boolean collapsed;
    void thumbnail(com.mojang.blaze3d.pipeline.RenderTarget scene) {
        if(!popup.equals("Presets") || !grade().options.pro() || grade().options.fast() || photo!=null) return;
        int index=previews.size();
        if(index>=Grade.presets.size()) return;
        var small=new com.mojang.blaze3d.pipeline.TextureTarget("pixelshop swatch",92,76,false,scene.getColorTexture().getFormat());
        var encoder=com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder();
        try(var pass=encoder.createRenderPass(()->"pixelshop swatch",small.getColorTextureView(),Optional.empty())) {
            pass.setPipeline(PhotoEdit.COPY);
            pass.bindTexture("Scene",scene.getColorTextureView(),com.mojang.blaze3d.systems.RenderSystem.getSamplerCache()
                .getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR));
            pass.draw(3,1,0,0);
        }
        Pixelshop.pass.apply(small,Grade.presets.values().stream().skip(index).findFirst().orElseThrow(),0,0,1,1);
        previews.add(small);
    }
    private void clearPreviews() {
        for(var preview:previews) preview.destroyBuffers();
        previews.clear();
    }
    private Palette style;
    private record Hit(String key,int x,int y,int w,int h,Runnable action) {
        boolean contains(int u,int v) { return u>=x && u<x+w && v>=y && v<y+h; }
    }
    private final List<Hit> hits=new ArrayList<>();
    private String page="Color",popup="",error="",hover="";
    int mx,my;
    private boolean resizing,moving,splitDrag;
    private int grab;
    private int W,H,left,right,top,bottom,scroll,focused=-1,dragging=-1,wheel=-1,curve=-1;
    private int wheelX,wheelY,radius,curveY,curveHeight,channel,revision=-1;
    private boolean saved,twice,openingGallery,dirty=true;
    private Grade rendered;
    private static Grade grade() { return Pixelshop.current; }
    void backdrop(com.mojang.blaze3d.pipeline.RenderTarget target) {
        if(photo==null && showHistogram) histogram.sample(target);
        if(ui.texture!=null && grade().appearance.glass && !grade().options.fast()) Pixelshop.pass.frost(target,ui.texture.getTextureView());
    }
    Editor(Screen parent) {
        super(Component.literal("pixelshop"));
        this.parent=parent;
        showHistogram=original.histogram;
    }
    PhotoEdit photo;
    Editor(Gallery gallery,Photos.Entry entry) {
        this(gallery);
        Pixelshop.current=new Grade();
        grade().appearance=original.appearance;
        grade().options=original.options.copy();
        photo=new PhotoEdit(this,entry);
        settings=new Settings(this,"Photo edit");
    }
    Settings settings;
    void settings(String tab) {
        focused=-1;
        if(settings!=null && settings.page.equals("Settings") && tab.equals("Settings")) settings=null;
        else settings=new Settings(this,tab);
        dirty=true;
    }
    void pick(Settings owner,String tool) {
        if(photo!=null) {owner.message="Sample in the live editor";return;}
        if(minecraft.level==null) { owner.message="Join a world first"; return; }
        openingGallery=true;
        minecraft.gui.setScreen(new Picker(owner,tool));
    }
    void checkpoint() {
        undo.push(grade().copy());
        if(undo.size()>80) undo.removeLast();
        redo.clear();
    }
    void timeline(Settings menu) {
        int index=0;
        for(Grade snapshot:undo) {
            int count=++index;
            menu.add("Undo "+count+"   "+snapshot.name,()->{
                for(int i=0;i<count;i++) history(undo,redo);
            });
        }
        if(index==0) menu.add("No previous edits",menu::back);
    }
    private void history(Deque<Grade> from,Deque<Grade> to) {
        if(from.isEmpty()) return;
        to.push(grade().copy());
        replace(from.pop());
    }
    private void replace(Grade next) {
        next.appearance=grade().appearance;
        next.resolution=grade().resolution;
        next.histogram=showHistogram;
        next.includeGui=grade().includeGui;
        next.options=grade().options;
        Pixelshop.current=next;
        settings=null;
    }
    private void preset(String name) {
        checkpoint();
        replace(Grade.presets.get(name).copy());
        popup="";
        if(name.equals("Grayscale")) select("Color");
    }
    private void select(String tab) { settings=null; page=tab; scroll=0; focused=-1; channel=0; }
    private void done() {
        if(photo!=null) { photo.save(false);return; }
        try { grade().histogram=showHistogram; grade().save(); saved=true; onClose(); }
        catch(IOException ex) { error="Could not save pixelshop.json"; }
    }
    @Override public void onClose() {
        if(!popup.isEmpty()) { popup=""; dirty=true; return; }
        minecraft.gui.setScreen(parent);
    }
    @Override public void removed() {
        Pixelshop.compare=false;
        if(!saved && !openingGallery) {
            Pixelshop.current=original;
            if(photo!=null) photo.close();
        }
        openingGallery=false;
        clearPreviews();
        ui.close();
        dirty=true;
    }
    @Override public void extractBackground(GuiGraphicsExtractor gui,int x,int y,float t) {}
    private Hit hit(int x,int y) {
        for(int i=hits.size()-1;i>=0;i--) if(hits.get(i).contains(x,y)) return hits.get(i);
        return null;
    }
    java.awt.Point location(String key,double across,double down) {
        var box=hits.stream().filter(h->h.key.equals(key)).findFirst().orElseThrow(()->new IllegalArgumentException(key));
        return new java.awt.Point((int)((box.x+box.w*across)*width/W),(int)((box.y+box.h*down)*height/H));
    }
    boolean region(String key,int x,int y,int w,int h,Runnable action) {
        hits.add(new Hit(key,x,y,w,h,action));
        return key.equals(hover);
    }
    void button(String key,String label,int x,int y,int w,int h,boolean active,Runnable action) {
        boolean over=region(key,x,y,w,h,action);
        ui.box(x,y,w,h,8,active?new Color(style.accent):alpha(style.text,over?45:19));
        ui.center(label,x+w/2,y+h/2,12,active?style.onAccent:style.text,active);
    }
    private void tool(String key,int x,int y,boolean enabled,Runnable action) {
        if(region(key,x,y,32,30,action) && enabled) ui.box(x,y,32,30,8,alpha(style.text,32));
        ui.icon(key,x+16,y+15,enabled?style.text:style.sub);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor gui,int x,int y,float t) {
        var window=minecraft.getWindow();
        int pw=window.getWidth(),ph=window.getHeight();
        if(pw<=0 || ph<=0) return;
        double scale=Math.min(Math.max(1,Math.min(pw/1120.,ph/640.)),Math.min(pw/780.,ph/470.));
        if(grade().options.pro()) scale=Math.min(Math.min(pw/780.,ph/470.),scale*grade().options.scale/100.);
        int w=(int)Math.round(pw/scale),h=(int)Math.round(ph/scale);
        if(w!=W || h!=H) dirty=true;
        W=w; H=h;
        mx=x*W/width; my=y*H/height;
        Hit over=hit(mx,my);
        String key=over==null?"":over.key;
        if(!hover.equals(key)) { hover=key; dirty=true; }
        if(dirty || rendered!=grade() || revision!=histogram.revision) {
            dirty=false; rendered=grade(); style=new Palette(grade()); revision=histogram.revision;
            double factor=Math.min(1,Math.min(1920./pw,1200./ph));
            ui.begin(W,H,Math.max(1,(int)(pw*factor)),Math.max(1,(int)(ph*factor)),style);
            hits.clear();
            draw();
            ui.end();
        }
        if(photo!=null) photo.render(gui,width,height);
        ui.display(gui,width,height);
        if(popup.equals("Presets") && grade().options.pro()) {
            for(int i=0;i<previews.size();i++) {
                int u=235+i%2*152,v=100+i/2*33;
                gui.blit(previews.get(i).getColorTextureView(),com.mojang.blaze3d.systems.RenderSystem.getSamplerCache()
                    .getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR),
                    u*width/W,v*height/H,(u+23)*width/W,(v+19)*height/H,0,1,0,1);
            }
        }
    }
    private void draw() {
        var o=grade().options;
        int span=o.pro() && o.panelWidth>0?Math.clamp(o.panelWidth,266,Math.min(460,W-260)):Math.clamp(W/3,278,318)-12;
        right=W-12-(o.pro()?Math.clamp(o.inset,0,W-span-182):0);
        left=right-span;
        bottom=H-71;
        if(minecraft.level==null && photo==null) {
            ui.box(0,0,W,H,0,new GradientPaint(0,0,new Color(0x2c394c),W,H,new Color(0x12161f)));
            ui.center("Join a world to preview", (left+155)/2,H/2,14,0xced9ee,false);
        }
        ui.panel(12,12,W-24,46);
        ui.mark(39,35);
        ui.text("Pixel Shop",60,29,16,style.text,true,0);
        ui.text("by aritive",61,46,11,style.sub,false,0);
        ui.line(156,24,156,46,alpha(style.text,48),1);
        ui.text("Preset",172,35,12,style.sub,false,0);
        boolean over=region("Presets",220,20,151,30,()->{clearPreviews();popup="Presets";});
        ui.box(220,20,151,30,8,alpha(style.text,over?44:21));
        ui.text(grade().name.length()>16?grade().name.substring(0,15)+"…":grade().name,232,35,12,style.text,true,0);
        ui.icon("Down",355,35,style.sub);
        int check=W-402;
        boolean guiHover=region("Include GUI",check-4,20,97,30,()->grade().includeGui=!grade().includeGui);
        if(guiHover) ui.box(check-4,20,97,30,7,alpha(style.text,24));
        ui.box(check,28,14,14,4,new Color(grade().includeGui?style.accent:style.sub));
        if(grade().includeGui) {
            ui.line(check+3,35,check+6,38,new Color(style.onAccent),1.8f);
            ui.line(check+6,38,check+11,32,new Color(style.onAccent),1.8f);
        } else ui.box(check+1,29,12,12,3,new Color(style.base));
        ui.label("Include GUI",check+20,35);
        tool("Undo",W-307,20,!undo.isEmpty(),()->history(undo,redo));
        tool("Redo",W-273,20,!redo.isEmpty(),()->history(redo,undo));
        tool("Reset",W-239,20,true,()->preset("Neutral"));
        ui.label("Reset",W-207,35);
        region("Reset label",W-207,20,40,30,()->preset("Neutral"));
        ui.line(W-158,24,W-158,46,alpha(style.text,48),1);
        boolean look=region("Appearance",W-147,20,125,30,()->popup="Appearance");
        ui.box(W-147,20,125,30,8,alpha(style.text,look?44:20));
        ui.dot(W-131,35,6,new Color(style.accent));
        ui.text("Appearance",W-119,35,12,style.text,false,0);
        ui.icon("Down",W-36,35,style.sub);
        navigation();
        inspector();
        if(o.pro()) {
            if(region("Resize panel",left-6,74,10,bottom-80,()->resizing=true))
                ui.box(left-3,85,3,bottom-100,2,alpha(style.accent,160));
            region("Move panel",left+8,69,right-left-87,8,()->{moving=true;grab=mx-right;});
            ui.box((right+left)/2-16,72,32,2,1,alpha(style.sub,90));
            if(grade().fx[21]>0) {
                int pos=W*grade().fx[21]/100;
                ui.line(pos,64,pos,bottom,new Color(style.accent),1);
                ui.dot(pos,H/2,6,new Color(style.accent));
                region("Split handle",pos-9,H/2-12,18,24,()->splitDrag=true);
            }
        }
        ui.panel(12,H-58,W-24,46);
        int y=H-50;
        if(region("Screenshots",22,y,126,30,()->{
            if(photo!=null) {settings=new Settings(this,"Photo edit");return;}
            settings=null;
            openingGallery=true;
            minecraft.gui.setScreen(new Gallery(this));
        })) ui.box(22,y,126,30,8,alpha(style.text,24));
        ui.icon("Photos",39,y+15,style.text);
        ui.label(photo==null?"Screenshots":"Photo tools",56,y+15);
        ui.line(156,y+4,156,y+26,alpha(style.text,48),1);
        ui.box(170,y,139,30,9,alpha(style.text,16));
        int kx=173;
        if(o.extremeEnabled()) {
            button("Clear extreme",o.extreme+"K  ·  Experimental ×",170,y,139,30,true,()->o.extreme=0);
        } else for(int k:new int[]{4,8,32}) {
            boolean active=grade().resolution==k;
            boolean hot=region(k+"K",kx,y+3,43,24,()->grade().resolution=k);
            if(active || hot) ui.box(kx,y+3,43,24,7,alpha(active?style.accent:style.text,active?55:26));
            ui.center(k+"K",kx+21,y+15,12,active?style.accent:style.sub,true);
            kx+=45;
        }
        int cx=Math.clamp(W/2,365,W-380);
        boolean comparing=region("Compare",cx-51,y,102,30,()->Pixelshop.compare=true);
        ui.box(cx-51,y,102,30,8,alpha(style.accent,Pixelshop.compare?80:comparing?45:20));
        ui.icon("Compare",cx-34,y+15,style.accent);
        ui.label("Compare",cx-19,y+15);
        button("Settings","Settings",W-323,y,122,30,settings!=null && settings.page.equals("Settings"),()->settings("Settings"));
        button("Cancel","Cancel",W-192,y,78,30,false,this::onClose);
        button("Done",photo==null?"Done":"Save copy",W-106,y,82,30,true,this::done);
        if(!error.isEmpty()) ui.center(error,W/2,H/2,14,0xff6767,true);
        if(!popup.isEmpty()) popover();
        else if(o.pro() && !hover.isEmpty()) {
            String hint=switch(hover) {
                case "Move panel" -> "Drag to move the inspector";
                case "Resize panel" -> "Drag to resize";
                case "Settings" -> "Professional tools and screenshot preferences";
                case "Compare" -> "Hold to preview the original";
                default -> hover.startsWith("slider")?"Click the value to type · Right-click to pin":"";
            };
            if(!hint.isEmpty()) {
                int x=Math.clamp(mx,12,W-274); y=Math.max(10,my-31);
                ui.box(x,y,260,24,7,new Color(style.base));
                ui.center(hint,x+130,y+12,10,style.text,false);
            }
        }
    }
    private int navOffset;
    static final List<String> advanced=List.of("LUTs","Grading and masks","Cinematic effects","Photography",
        "Custom presets","Intelligent profiles","Search and pins","Workspace","History");
    private void navigation() {
        boolean folding=grade().options.pro();
        ui.panel(12,69,144,folding && collapsed?36:bottom-69);
        if(folding) {
            region("Collapse",12,69,144,32,()->collapsed=!collapsed);
            ui.icon("Down",140,88,style.accent);
        }
        ui.text("ADJUSTMENTS",27,89,10,style.sub,true,0);
        if(folding && collapsed) return;
        var rows=new ArrayList<>(grade().options.lightweight()?essentials:tools);
        if(folding) {
            rows.addAll(2,advanced.subList(0,3));
            rows.addAll(advanced.subList(3,advanced.size()));
        }
        int count=folding?Math.min(rows.size(),(bottom-110)/24):rows.size();
        int spacing=Math.min(37,(bottom-109)/count);
        navOffset=Math.clamp(navOffset,0,rows.size()-count);
        for(int i=0;i<count;i++) {
            String tab=rows.get(i+navOffset);
            int y=102+i*spacing,id=tools.indexOf(tab);
            boolean active=id>=0?settings==null && page.equals(tab):settings!=null && settings.page.equals(tab);
            boolean hot=region(tab,19,y,130,spacing,()->{
                if(id<0) { focused=-1;settings=new Settings(this,tab); }
                else select(tab);
            });
            if(active || hot) ui.box(19,y,130,spacing-1,8,alpha(active?style.accent:style.text,active?48:22));
            int ink=active?style.accent:style.text;
            if(id>=0) ui.icon(tab,35,y+spacing/2,ink);
            else ui.dot(34,y+spacing/2,3,new Color(style.accent));
            ui.text(id<0?tab:titles.get(id),id<0?44:52,y+spacing/2,id<0?11:12,ink,active,0);
        }
        if(count<rows.size()) {
            int height=count*spacing;
            ui.box(149,102+height*navOffset/rows.size(),3,height*count/rows.size(),2,alpha(style.accent,150));
        }
    }
    private void popover() {
        hits.clear();
        region("Close",0,0,W,H,()->popup="");
        ui.box(0,0,W,H,0,alpha(0,75));
        boolean themes=popup.equals("Appearance");
        int x=themes?W-208:220,w=themes?186:318,h=themes?179:244;
        ui.box(x,57,w,h,13,new Color(style.base));
        ui.panel(x,57,w,h);
        ui.text(themes?"Appearance":"Presets",x+14,77,13,style.text,true,0);
        if(themes) {
            int y=94;
            for(var a:Appearance.values()) {
                boolean hot=region(a.name(),x+7,y,w-14,33,()->{ grade().appearance=a; popup=""; });
                if(hot || a==grade().appearance) ui.box(x+7,y,w-14,32,7,alpha(style.text,24));
                ui.box(x+14,y+6,32,21,6,new Color(a.base));
                ui.box(x+19,y+11,5,11,2,new Color(a.accent));
                ui.box(x+27,y+11,13,4,2,new Color(a.sub));
                ui.label(a.name(),x+57,y+16);
                if(a==grade().appearance) ui.dot(x+w-24,y+16,4,new Color(style.accent));
                y+=34;
            }
        } else {
            int i=0;
            for(String name:Grade.presets.keySet()) {
                int u=x+8+i%2*152,v=94+i/2*33;
                boolean active=grade().name.equals(name);
                boolean hot=region(name,u,v,150,31,()->preset(name));
                if(hot || active) ui.box(u,v,150,31,7,alpha(style.accent,active?55:29));
                int[] swatches={0xafb1b6,0x828282,0x87c5ff,0xffbe68,0x1fc4c3,0xcaa2a5,0xc2cbd2,0xc48742,0x60ad67,0x9479df,0x81e4fa,0xffbed7};
                ui.box(u+7,v+6,23,19,5,new GradientPaint(u+7,v+6,new Color(swatches[i]).darker(),u+30,v+24,new Color(i==4?0xff9642:swatches[i]).brighter()));
                ui.text(name,u+38,v+15,12,active?style.accent:style.text,active,0);
                i++;
            }
        }
    }
    private void inspector() {
        int w=right-left;
        if(settings!=null && settings.library!=null) {
            settings.library.draw(ui,left,right,69,bottom);
            return;
        }
        boolean chart=showHistogram;
        int panel=chart?159:109;
        boolean available=minecraft.level!=null || photo!=null;
        if(!available) panel=69;
        if(available) {
        ui.panel(left,69,w,panel-79);
        ui.icon("Histogram",left+19,85,style.accent);
        ui.text("Histogram",left+36,85,12,style.text,true,0);
        ui.text("RGB",right-36,85,10,style.sub,true,1);
        ui.icon("Down",right-18,85,style.sub);
        region("Histogram",left,69,w,panel-79,()->{ showHistogram=!showHistogram; scroll=0; });
        if(chart) graph(left+14,99,w-28,41);
        }
        if(settings!=null) { settings.draw(ui,left,right,bottom,panel); return; }
        ui.panel(left,panel,w,bottom-panel);
        ui.icon(page,left+21,panel+20,style.accent);
        ui.text(titles.get(tools.indexOf(page)),left+39,panel+20,14,style.text,true,0);
        if(region("Reset section",right-37,panel+5,31,30,()->{
            checkpoint();
            for(int id:Grade.pages.get(page)) grade().set(id,Grade.controls.get(id).start());
        })) ui.box(right-37,panel+5,31,30,7,alpha(style.text,25));
        ui.icon("Reset",right-21,panel+20,style.sub);
        ui.line(left+13,panel+37,right-13,panel+37,alpha(style.text,33),1);
        top=panel+41;
        int extra=switch(page) { case "Grading" -> 196; case "Curves" -> 170; default -> 0; };
        int rowH=Math.clamp((bottom-7-top)/6,32,43);
        var ids=Grade.pages.get(page);
        int size=extra+ids.size()*rowH,view=bottom-7-top;
        scroll=Math.clamp(scroll,0,Math.max(0,size-view));
        ui.g.setClip(left,top,w,view);
        int y=top-scroll;
        if(page.equals("Grading")) wheels(y);
        if(page.equals("Curves")) curves(y);
        y+=extra;
        for(int id:ids) {
            if(y<bottom-7 && y+rowH>top) slider(id,y,rowH);
            y+=rowH;
        }
        ui.g.setClip(null);
        if(size>view) {
            int thumb=Math.max(14,view*view/size);
            ui.box(right-6,top+(view-thumb)*scroll/(size-view),3,thumb,1,alpha(style.text,97));
        }
    }
    private void graph(int x,int y,int w,int h) {
        ui.box(x,y,w,h,5,alpha(0,grade().appearance==Appearance.Pearl?160:66));
        int max=1;
        for(int[] bins:histogram.bins) for(int n:bins) max=Math.max(max,n);
        for(int i=1;i<4;i++) ui.line(x+i*w/4,y+1,x+i*w/4,y+h-1,alpha(0xffffff,35),1);
        for(int c=0;c<3;c++) {
            int color=new int[]{0xff6778,0x4cde91,0x66adff}[c];
            Path2D.Float path=new Path2D.Float();
            path.moveTo(x,y+h);
            for(int i=0;i<96;i++) path.lineTo(x+w*i/95f,y+h-1-(h-4)*Math.sqrt((double)histogram.bins[c][i]/max));
            path.lineTo(x+w,y+h);
            ui.g.setColor(alpha(color,99)); ui.g.fill(path);
            ui.g.setColor(alpha(color,210)); ui.stroke(1); ui.g.draw(path);
        }
    }
    private boolean rowHit(String key,int x,int y,int w,int h,Runnable action) {
        int first=Math.max(top,y),last=Math.min(bottom-7,y+h);
        return first<last && region(key,x,first,w,last-first,action);
    }
    private void slider(int id,int y,int height) {
        Grade.Control c=Grade.controls.get(id);
        int x=left+17,w=right-17-x,n=grade().values[id];
        int mid=y+height/2,track=mid+8;
        boolean over=rowHit("slider"+id,x-5,y,w+10,height,()->{
            focused=id;
            if(twice) { checkpoint(); grade().set(id,c.start()); }
            else if(c.max()==1) { checkpoint(); grade().set(id,1-grade().values[id]); }
            else if(grade().options.pro() && my<track-6) settings("Value "+id);
            else if(my>=track-6) { checkpoint(); dragging=id; drag(mx,my); }
        });
        boolean toggle=c.max()==1;
        ui.text((grade().options.pro() && grade().options.pins.contains(id)?"★ ":"")+c.label(),x,toggle?mid:mid-6,12,focused==id?style.accent:style.text,false,0);
        if(toggle) {
            ui.box(right-49,mid-9,32,18,9,n==1?new Color(style.accent):alpha(style.text,65));
            ui.dot(right-(n==1?26:40),mid,6,new Color(n==1?style.onAccent:style.text));
            return;
        }
        String value=c.format(n)+(id==11?"%":"");
        int field=id==0?68:42;
        ui.box(right-17-field,mid-14,field,16,5,alpha(style.text,over?35:17));
        ui.center(value,right-17-field/2,mid-6,11,n==c.start()?style.sub:style.accent,false);
        int marker=x+w*(c.start()-c.min())/(c.max()-c.min());
        int handle=x+w*(n-c.min())/(c.max()-c.min());
        Color[] stops=null;
        if(c.max()==360 || id==12) {
            stops=new Color[7];
            for(int i=0;i<7;i++) stops[i]=Color.getHSBColor(i/6f+(id==12?.5f:0f),.78f,.98f);
        } else if(id==8 || id==9) {
            stops=new Color[]{new Color(id==8?0x458dff:0x51e398),new Color(0xcbd0dc),new Color(id==8?0xffcd47:0xfa66d1)};
        } else if(id==10 || id==11) {
            stops=new Color[]{new Color(0x929aa8),new Color(id==11?0xff6778:0x4bceff)};
        }
        if(stops!=null) {
            float[] fractions=new float[stops.length];
            for(int i=0;i<stops.length;i++) fractions[i]=(float)i/(stops.length-1);
            ui.box(x,track-2,w,4,2,new LinearGradientPaint(x,0,x+w,0,fractions,stops));
        } else {
            ui.box(x,track-2,w,4,2,alpha(style.text,64));
            ui.box(Math.min(marker,handle),track-2,Math.abs(marker-handle),4,2,new Color(style.accent));
        }
        ui.line(marker,track-4,marker,track+4,alpha(style.text,145),1);
        ui.dot(handle,track,6,alpha(0,120));
        ui.dot(handle,track,5,Color.WHITE);
        ui.dot(handle,track,3,new Color(over || focused==id?style.accent:0x343840));
    }
    private static BufferedImage disc;
    private void wheels(int y) {
        if(disc==null) {
            disc=new BufferedImage(192,192,BufferedImage.TYPE_INT_ARGB);
            for(int i=0;i<192;i++) for(int j=0;j<192;j++) {
                double a=i-95.5,b=j-95.5,r=Math.hypot(a,b);
                if(r<96) disc.setRGB(i,j,Color.HSBtoRGB((float)(Math.atan2(b,a)/(2*Math.PI)),(float)r/96,.99f));
            }
        }
        int middle=(left+right)/2;
        wheel(1,middle,y+48,37,"Midtones");
        wheel(0,middle-65,y+127,38,"Shadows");
        wheel(2,middle+65,y+127,38,"Highlights");
        wheel(3,right-37,y+31,17,"Global");
    }
    private void wheel(int index,int x,int y,int r,String name) {
        int id=19+index*3;
        ui.dot(x,y,r+3,alpha(style.text,50));
        ui.dot(x,y,r+2,new Color(0x171a21));
        ui.g.drawImage(disc,x-r,y-r,r*2,r*2,null);
        double angle=Math.toRadians(grade().values[id]),distance=grade().values[id+1]*r/100.;
        int u=x+(int)Math.round(Math.cos(angle)*distance),v=y+(int)Math.round(Math.sin(angle)*distance);
        ui.dot(u,v,5,Color.BLACK); ui.dot(u,v,4,Color.WHITE); ui.dot(u,v,2,Color.DARK_GRAY);
        ui.center(name,x,y+r+13,11,style.text,false);
        rowHit("wheel"+index,x-r,y-r,2*r+1,2*r+1,()->{
            checkpoint(); wheel=id; wheelX=x; wheelY=y; radius=r; drag(mx,my);
        });
    }
    private void curves(int y) {
        int x=left+19,w=right-x-19,h=122;
        int[] colors={style.text,0xf96a71,0x57d584,0x589fff};
        for(int i=0;i<4;i++) {
            int c=i,px=x+i*w/4;
            if(rowHit("channel"+i,px,y+3,w/4,23,()->channel=c) || channel==i)
                ui.box(px,y+3,w/4-2,23,6,alpha(style.text,28));
            ui.center(List.of("RGB","Red","Green","Blue").get(i),px+w/8,y+14,11,colors[i],true);
        }
        int start=y+35;
        ui.box(x,start,w,h,5,alpha(0,75));
        for(int i=1;i<4;i++) {
            ui.line(x+i*w/4,start,x+i*w/4,start+h,alpha(style.text,50),1);
            ui.line(x,start+i*h/4,x+w,start+i*h/4,alpha(style.text,50),1);
        }
        ui.line(x,start+h,x+w,start,alpha(style.text,70),1);
        int px=x,py=start+h;
        for(int i=1;i<=4;i++) {
            int id=70+channel*3+i-1;
            int u=x+i*w/4,v=i==4?start:start+h-grade().values[id]*h/255;
            ui.line(px,py,u,v,new Color(colors[channel]),2);
            if(i!=4) {
                ui.dot(u,v,5,new Color(style.accent));
                ui.dot(u,v,3,new Color(style.onAccent));
                rowHit("curve"+i,u-10,v-10,21,21,()->{
                    checkpoint(); curve=id; curveY=start; curveHeight=h;
                });
            }
            px=u;py=v;
        }
    }
    private void drag(double x,double y) {
        if(wheel>=0) {
            double a=x-wheelX,b=y-wheelY;
            grade().set(wheel,(int)Math.round((360+Math.toDegrees(Math.atan2(b,a)))%360));
            grade().set(wheel+1,(int)Math.round(100*Math.hypot(a,b)/radius));
        } else if(curve>=0) grade().set(curve,(int)Math.round(255*(1-(y-curveY)/curveHeight)));
        else if(dragging>=0) {
            var c=Grade.controls.get(dragging);
            grade().set(dragging,c.min()+(int)Math.round((c.max()-c.min())*(x-left-17)/(right-left-34)));
        }
        dirty=true;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick) {
        mx=(int)(e.x()*W/width); my=(int)(e.y()*H/height); twice=doubleClick;
        Hit target=hit(mx,my);
        if(e.button()==1 && grade().options.pro() && target!=null && target.key.startsWith("slider")) {
            int id=Integer.parseInt(target.key.substring(6));
            var pins=grade().options.pins;
            if(!pins.remove(id)) pins.add(id);
            dirty=true;
            return true;
        }
        if(e.button()!=0 || target==null) return false;
        target.action.run(); dirty=true; return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) {
        if(resizing || moving || splitDrag) {
            int x=(int)(e.x()*W/width);
            if(resizing) grade().options.panelWidth=Math.clamp(right-x,266,460);
            if(moving) grade().options.inset=Math.max(0,W-12-x+grab);
            if(splitDrag) grade().fx[21]=Math.clamp(x*100/W,1,99);
            dirty=true;return true;
        }
        if(settings!=null && settings.drag!=null) { settings.move((int)(e.x()*W/width)); dirty=true; return true; }
        drag(e.x()*W/width,e.y()*H/height); return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) {
        resizing=moving=splitDrag=false;
        if(settings!=null) settings.drag=null;
        dragging=wheel=curve=-1; Pixelshop.compare=false; dirty=true; return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        if(grade().options.pro() && x*W/width<=156 && popup.isEmpty()) navOffset-=(int)Math.signum(dy)*2;
        else if(settings!=null) settings.offset-=(int)Math.signum(dy);
        else if(popup.isEmpty()) scroll-=(int)Math.round(36*dy);
        dirty=true; return true;
    }
    @Override public boolean charTyped(CharacterEvent e) {
        if(popup.isEmpty() && settings!=null && settings.prompt!=null && e.isAllowedChatCharacter()) {
            settings.type(e.codepointAsString()); dirty=true; return true;
        }
        return super.charTyped(e);
    }
    @Override public boolean keyPressed(KeyEvent e) {
        if(settings!=null && popup.isEmpty()) {
            dirty=true;
            if(e.key()==256) { settings.back(); return true; }
            if(settings.prompt!=null) {
                if(e.key()==257 || e.key()==335) settings.submit();
                else if(e.key()==86 && (e.modifiers()&2)!=0 && settings.library!=null) {
                    String clip=minecraft.keyboardHandler.getClipboard().strip();
                    if(clip.length()<=48) settings.type(clip);
                }
                else if(e.key()==259) {
                    settings.input=settings.replace?"":settings.input.substring(0,settings.input.isEmpty()?0:settings.input.offsetByCodePoints(settings.input.length(),-1));
                    settings.replace=false;
                } else if(e.key()==65 && (e.modifiers()&2)!=0) settings.replace=true;
                return true;
            }
        }
        if(popup.isEmpty() && focused>=0 && (e.key()==263 || e.key()==262)) {
            checkpoint(); grade().set(focused,grade().values[focused]+(e.key()==262?1:-1));
            dirty=true; return true;
        }
        return super.keyPressed(e);
    }
}
