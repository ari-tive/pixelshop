package dev.pixelshop;

import java.awt.Color;
import java.awt.Font;
import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import static dev.pixelshop.Canvas.alpha;

final class PresetPanel {
    private final Settings menu;
    private final Editor editor;
    private final Grade grade;
    private final List<String> names=new ArrayList<>();
    private String selected="",slot="";
    private boolean shortcuts;
    private int visible=1;

    PresetPanel(Settings menu) {
        this.menu=menu;
        editor=menu.parent;
        grade=menu.g;
        refresh(grade.name);
    }
    private void refresh(String focus) {
        names.clear();
        for(String file:Library.entries(Library.suffix))
            names.add(file.substring(0,file.length()-Library.suffix.length()));
        names.sort(String.CASE_INSENSITIVE_ORDER);
        selected=names.contains(focus)?focus:names.isEmpty()?"":names.getFirst();
        menu.offset=Math.max(0,names.indexOf(selected));
    }
    private void switchTab(boolean keys) {
        slot="";shortcuts=keys;menu.offset=0;menu.message="";
    }
    boolean back() {
        if(!slot.isEmpty()) {switchTab(true);return true;}
        return false;
    }
    private void save(String title,String initial,Grade source) {
        menu.ask(title,initial,name->menu.attempt(()->{
            try { Library.save(name,source); }
            catch(FileAlreadyExistsException ex) {throw new IOException("Name already in use");}
            if(source==grade) grade.name=name;
            refresh(name);
        }));
    }
    void importFile(Path path) throws IOException {
        String filename=path.getFileName().toString();
        String base=filename.replaceFirst("(?i)(\\.look)?\\.json$","");
        var config=Library.decode(path,base);
        if(base.length()>48) base=base.substring(0,48);
        save("Import preset",base,config);
    }
    private void browse() {
        menu.attempt(()->{
            Files.createDirectories(Cube.folder);
            String path=TinyFileDialogs.tinyfd_openFileDialog("Import Pixel Shop preset or config",Cube.folder.toString(),null,"JSON",false);
            if(path!=null) importFile(Path.of(path));
        });
    }
    private void apply() {
        menu.attempt(()->{
            Grade next=Library.read(selected);
            if(!next.lut.isBlank()) Cube.load(next.lut);
            editor.checkpoint();
            Library.apply(grade,next);
        });
    }
    private void rename() {
        String before=selected;
        menu.ask("Rename preset",before,name->menu.attempt(()->{
            if(name.equals(before)) return;
            try { Files.move(Library.file(before),Library.destination(name)); }
            catch(FileAlreadyExistsException ex) {throw new IOException("Name already in use");}
            for(Grade item:List.of(grade,editor.original)) {
                if(item.name.equals(before)) item.name=name;
                item.options.rules.replaceAll((k,v)->v.equals(before)?name:v);
                item.options.shortcuts.replaceAll((k,v)->v.equals(before)?name:v);
            }
            refresh(name);
        }));
    }
    private void button(String key,String text,int x,int y,int w,int h,boolean highlight,Runnable action) {
        editor.button(key,text,x,y,w,h,highlight,()->menu.run(action));
    }
    private String fit(Canvas ui,String s,int width,int size,boolean fromEnd) {
        var metrics=ui.g.getFontMetrics(new Font(Font.SANS_SERIF,Font.BOLD,size));
        if(metrics.stringWidth(s)<=width) return s;
        while(!s.isEmpty() && metrics.stringWidth(s+"…")>width) {
            s=fromEnd?s.substring(s.offsetByCodePoints(0,1)):s.substring(0,s.offsetByCodePoints(s.length(),-1));
        }
        return fromEnd?"…"+s:s+"…";
    }
    void draw(Canvas ui,int left,int right,int top,int bottom) {
        var p=ui.style;
        int x=left+13,w=right-left-26,y=top+12;
        ui.panel(left,top,right-left,bottom-top);
        ui.icon("Filter",x+9,y+12,p.accent);
        ui.text("Custom presets",x+26,y+12,15,p.text,true,0);
        button("Settings back",menu.prompt==null && slot.isEmpty()?"Close":"Back",x+w-50,y,50,25,false,menu::back);
        y+=37;
        if(menu.prompt!=null) {
            ui.line(x,y,x+w,y,alpha(p.text,36),1);
            ui.text(menu.prompt,x+2,y+28,15,p.text,true,0);
            ui.text("PRESET NAME",x+2,y+61,10,p.sub,true,0);
            ui.text(menu.input.length()+" / 48",x+w-2,y+61,10,p.sub,false,1);
            ui.box(x,y+73,w,37,8,alpha(p.accent,130));
            ui.box(x+1,y+74,w-2,35,7,alpha(p.base,248));
            String input=fit(ui,menu.input,w-28,13,true);
            if(menu.replace && !input.isEmpty()) ui.box(x+7,y+80,w-14,23,4,alpha(p.accent,65));
            ui.text(input.isEmpty()?"Enter a name":input+"│",x+12,y+91,13,input.isEmpty()?p.sub:p.text,false,0);
            ui.text(menu.message.isEmpty()?"Enter to confirm   ·   Esc to go back":fit(ui,menu.message,w-8,11,false),
                x+2,y+128,11,menu.message.isEmpty()?p.sub:p.accent,false,0);
            button("Cancel name","Cancel",x,y+153,w/3,31,false,menu::back);
            button("Confirm name",menu.prompt,x+w/3+7,y+153,w-w/3-7,31,true,menu::submit);
            return;
        }
        int half=w/2;
        ui.box(x,y,w,30,9,alpha(p.text,14));
        for(int i=0;i<2;i++) {
            boolean keys=i==1,active=keys==shortcuts;
            int u=x+i*half;
            String title=keys?"Shortcuts":"Library";
            boolean hot=editor.region(title,u,y,half,30,()->switchTab(keys));
            if(active || hot) ui.box(u+3,y+3,half-6,24,6,alpha(active?p.accent:p.text,active?53:20));
            ui.center(title,u+half/2,y+15,12,active?p.accent:p.sub,active);
        }
        y+=42;
        if(shortcuts && slot.isEmpty()) {
            ui.text("Bind keys in Minecraft Controls",x+2,y+10,11,p.sub,false,0);
            y+=24;
            for(int i=0;i<4;i++) {
                String key=Integer.toString(i);
                String name=grade.options.shortcuts.getOrDefault(key,"Unassigned");
                if(editor.region("Key "+key,x,y,w,37,()->{slot=key;menu.offset=0;}))
                    ui.box(x,y,w,36,8,alpha(p.text,22));
                ui.box(x+3,y+6,25,25,7,alpha(p.accent,40));
                ui.center(""+(i+1),x+16,y+18,12,p.accent,true);
                ui.text(fit(ui,name,w-70,12,false),x+39,y+18,12,p.text,false,0);
                ui.center("›",x+w-12,y+18,17,p.sub,false);
                y+=39;
            }
            return;
        }
        List<String> rows=names;
        int end=bottom-56;
        if(shortcuts) {
            rows=new ArrayList<>();
            rows.add(""); rows.addAll(names); rows.addAll(Grade.presets.keySet());
            ui.text("Assign shortcut "+(Integer.parseInt(slot)+1),x+2,y+10,13,p.text,true,0);
            y+=27;end=bottom-34;
        } else {
            button("Save current","+  Save current",x,y,w-90,30,true,()->save("Save preset","",grade));
            button("Import","Import",x+w-83,y,83,30,false,this::browse);
            y+=39;
            ui.text("SAVED   "+names.size(),x+2,y+10,10,p.sub,true,0);
            boolean hover=editor.region("Open folder",x+w-83,y-2,83,23,()->menu.run(()->menu.attempt(()->{
                Files.createDirectories(Cube.folder);
                net.minecraft.util.Util.getPlatform().openPath(Cube.folder);
            })));
            ui.text("Open folder  ↗",x+w-2,y+10,11,hover?p.text:p.accent,false,1);
            y+=25;
        }
        int rowH=32;
        visible=Math.max(1,(end-y)/rowH);
        menu.offset=Math.clamp(menu.offset,0,Math.max(0,rows.size()-visible));
        if(rows.isEmpty()) {
            ui.box(x,y,w,end-y,9,alpha(p.text,10));
            int middle=(y+end)/2;
            ui.center("No saved presets",x+w/2,middle-10,13,p.text,true);
            ui.center("Save this grade or import a JSON file.",x+w/2,middle+11,11,p.sub,false);
        }
        for(int i=0;i<visible && i+menu.offset<rows.size();i++) {
            String name=rows.get(i+menu.offset);
            int v=y+i*rowH;
            boolean chosen=shortcuts?grade.options.shortcuts.getOrDefault(slot,"").equals(name):name.equals(selected);
            boolean active=!shortcuts && grade.name.equals(name);
            boolean hot=editor.region("Look "+name,x,v,w-5,30,()->{
                if(shortcuts) {
                    menu.run(()->{menu.assign(grade.options.shortcuts,slot,name);switchTab(true);});
                } else {selected=name;menu.message="";}
            });
            if(chosen || hot) ui.box(x,v,w-5,30,7,alpha(chosen?p.accent:p.text,chosen?44:18));
            if(chosen) ui.box(x+1,v+6,3,18,2,new Color(p.accent));
            ui.icon("Balance",x+20,v+15,chosen?p.accent:p.sub);
            ui.text(fit(ui,name.isEmpty()?"Unassigned":name,w-(active?97:49),12,false),x+37,v+15,12,chosen?p.accent:p.text,chosen,0);
            if(active) ui.text("Active",x+w-14,v+15,10,p.accent,true,1);
        }
        if(rows.size()>visible) {
            int h=visible*rowH;
            ui.box(x+w-2,y+h*menu.offset/rows.size(),3,Math.max(7,h*visible/rows.size()),2,alpha(p.sub,140));
        }
        if(!menu.message.isEmpty()) ui.center(fit(ui,menu.message,w,10,false),x+w/2,bottom-52,10,p.accent,true);
        else if(!shortcuts && !selected.isEmpty() && (names.indexOf(selected)<menu.offset || names.indexOf(selected)>=menu.offset+visible))
            ui.center(fit(ui,"Selected: "+selected,w,10,false),x+w/2,bottom-51,10,p.sub,true);
        if(!shortcuts && !selected.isEmpty()) {
            int third=(w-12)/3;
            button("Load","Load",x,bottom-40,third,28,true,this::apply);
            button("Rename","Rename",x+third+6,bottom-40,third,28,false,this::rename);
            button("Duplicate","Duplicate",x+2*third+12,bottom-40,w-2*third-12,28,false,()->menu.attempt(()->{
                String initial=selected.length()<=43?selected+" copy":"";
                save("Duplicate preset",initial,Library.read(selected));
            }));
        }
    }
}
