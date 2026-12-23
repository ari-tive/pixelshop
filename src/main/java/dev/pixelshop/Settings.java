package dev.pixelshop;

import java.util.*;
import java.util.function.*;
import java.awt.Color;
import static dev.pixelshop.Canvas.alpha;

final class Settings {
    final Editor parent;
    final Grade g=Pixelshop.current;
    final Options o=g.options;
    record Action(String label,Runnable run) {}
    final List<Action> items=new ArrayList<>();
    String page,message="",query="",prompt;
    int offset;
    PresetPanel library;
    String input="";
    String lastLut="Amber";
    boolean replace;
    record Range(int min,int max,int value,IntConsumer set) {}
    final Map<Integer,Range> numbers=new HashMap<>();
    Range drag;
    int start,width;
    Consumer<String> accept;
    Settings(Editor parent,String page) {
        this.parent=parent;
        this.page=page;
        if(page.equals("Custom presets")) library=new PresetPanel(this);
        if(!g.lut.isEmpty()) lastLut=g.lut;
        if(page.startsWith("Value ")) value(Integer.parseInt(page.substring(6)));
    }
    void go(String next) { page=next; offset=0; message=""; prompt=null; drag=null; }
    void add(String name,Runnable action) { items.add(new Action(name,action)); }
    void tab(String label) { add(label+"  ›",()->go(label)); }
    void toggle(String label,boolean value,Runnable action) { add(label+"   "+(value?"ON":"OFF"),action); }
    void ask(String name,String initial,Consumer<String> set) {
        prompt=name;
        input=initial;
        replace=true;
        accept=set;
    }
    void number(String name,int value,int min,int max,IntConsumer set) {
        numbers.put(items.size(),new Range(min,max,value,set));
        add(name+"   "+value,()->ask(name+"  ("+min+" … "+max+")",""+value,s->set.accept(Math.clamp(Integer.parseInt(s),min,max))));
    }
    void value(int i) {
        var c=Grade.controls.get(i);
        ask(c.label()+"  ("+c.format(c.min())+" … "+c.format(c.max())+")",Double.toString((double)g.values[i]/c.units()),s->{
            parent.checkpoint();
            g.set(i,(int)Math.round(Double.parseDouble(s)*c.units()));
        });
    }
    void back() {
        if(library!=null && library.back()) return;
        if(prompt!=null && !page.startsWith("Value ")) { prompt=null; message=""; }
        else if(page.equals("Extreme sizes")) go("Photography");
        else if(page.equals("Settings") || page.startsWith("Value ")) parent.settings=null;
        else if(Editor.advanced.contains(page)) parent.settings=null;
        else go("Settings");
    }
    void run(Runnable action) {
        message="";
        try { action.run(); }
        catch(Exception e) { message=Objects.toString(e.getMessage(),"Invalid value"); }
    }
    void submit() {
        run(()->{ parent.checkpoint(); accept.accept(input.trim()); prompt=null; if(page.startsWith("Value ")) back(); });
    }
    void type(String text) {
        if(replace) input="";
        replace=false;
        if(input.length()+text.length()<=(library==null?100:48)) input+=text;
        if(library!=null) message="";
    }
    void move(int x) {
        if(drag==null) return;
        double fraction=Math.clamp((x-start)/(double)width,0.,1.);
        drag.set.accept((int)Math.round(drag.min+fraction*(drag.max-drag.min)));
    }
    String shorten(String text,int n) { return text.length()>n?text.substring(0,n-1)+"…":text; }
    void draw(Canvas ui,int left,int right,int bottom,int panel) {
        var style=ui.style;
        int w=right-left,x=left+11;
        ui.panel(left,panel,w,bottom-panel);
        ui.icon("Balance",left+22,panel+22,style.accent);
        ui.text(page.startsWith("Value ")?"Adjustment":page,left+39,panel+22,14,style.text,true,0);
        parent.button("Settings back",(page.equals("Settings") || Editor.advanced.contains(page)) && prompt==null?"Close":"Back",right-62,panel+9,52,25,false,this::back);
        ui.line(x,panel+41,right-11,panel+41,alpha(style.text,40),1);
        if(prompt!=null) {
            ui.text(shorten(prompt,35),x+4,panel+67,12,style.sub,true,0);
            ui.box(x,panel+85,w-22,33,7,alpha(style.accent,replace?60:25));
            ui.text((input.length()>30?"…"+input.substring(input.length()-30):input)+"|",x+9,panel+101,13,style.text,false,0);
            parent.button("Apply value","Apply",x,panel+131,w-22,29,true,this::submit);
            ui.text("Enter to apply   ·   Esc to cancel",x+5,panel+179,11,style.sub,false,0);
        } else {
            items.clear(); numbers.clear(); populate();
            int count=Math.max(1,(bottom-panel-83)/35);
            offset=Math.clamp(offset,0,Math.max(0,items.size()-count));
            start=x+8; width=w-39;
            for(int i=offset;i<Math.min(offset+count,items.size());i++) {
                Action action=items.get(i);
                String label=action.label;
                int y=panel+47+(i-offset)*35;
                if(page.equals("Settings") && label.equals("Mode")) {
                    int span=w-22;
                    ui.box(x,y,span,32,9,alpha(style.text,16));
                    int u=x+3;
                    for(var mode:Options.Mode.values()) {
                        int size=mode==Options.Mode.Normal?(span-6)/4:mode==Options.Mode.Lightweight?(span-6)*3/8:x+span-3-u;
                        boolean active=o.mode==mode;
                        boolean hot=parent.region(mode.name(),u,y,size,32,()->parent.switchMode(mode));
                        if(active || hot) ui.box(u,y+3,size,26,7,active?new Color(style.accent):alpha(style.text,26));
                        ui.center(mode.name(),u+size/2,y+16,11,active?style.onAccent:style.text,active);
                        u+=size;
                    }
                    continue;
                }
                if(action.run==null) {
                    ui.text(label,x+6,y+16,11,style.sub,false,0);
                    continue;
                }
                Range range=numbers.get(i);
                boolean hot=parent.region("option"+i,x,y,w-22,33,()->{
                    if(range!=null && parent.my>=y+19) { parent.checkpoint(); drag=range;move(parent.mx); }
                    else run(action.run);
                });
                boolean toggle=label.endsWith("   ON") || label.endsWith("   OFF");
                boolean on=label.endsWith("   ON");
                boolean tab=label.endsWith("  ›");
                ui.box(x,y,w-22,32,8,alpha(style.text,hot?38:12));
                int split=label.indexOf("   ");
                String title=split<0?label:label.substring(0,split);
                if(tab && split<0) title=title.substring(0,title.length()-3);
                ui.text(shorten(title,split>=0?25:30),x+9,y+(range==null?16:11),12,style.text,false,0);
                if(toggle) {
                    ui.box(right-54,y+8,33,17,9,alpha(on?style.accent:style.sub,on?255:80));
                    ui.dot(right-(on?30:45),y+16,6,new Color(on?style.onAccent:style.text));
                } else if(tab) ui.center("›",right-27,y+15,20,style.accent,true);
                else if(split>=0) ui.text(shorten(label.substring(split+3),10),right-20,y+(range==null?16:11),11,style.accent,true,1);
                if(range!=null) {
                    int fill=(int)((long)width*(range.value-range.min)/(range.max-range.min));
                    ui.box(start,y+24,width,3,2,alpha(style.text,55));
                    ui.box(start,y+24,fill,3,2,new Color(style.accent));
                    ui.dot(start+fill,y+25,4,new Color(style.accent));
                }
            }
            if(items.size()>count) {
                parent.button("Up","‹",x,bottom-32,32,24,false,()->offset=Math.max(0,offset-count));
                parent.button("Down","›",right-43,bottom-32,32,24,false,()->offset+=count);
                if(message.isEmpty()) ui.center((offset+1)+" – "+Math.min(items.size(),offset+count)+"  /  "+items.size(),(left+right)/2,bottom-20,11,style.sub,false);
            }
        }
        if(!message.isEmpty()) {
            ui.box(x,bottom-66,w-22,32,7,new Color(style.base));
            ui.center(shorten(message,44),(left+right)/2,bottom-50,10,style.text,false);
        }
    }
    interface Operation { void run() throws Exception; }
    void attempt(Operation task) {
        try { task.run(); } catch(Exception e) { throw new IllegalArgumentException(Objects.toString(e.getMessage(),"Invalid selection")); }
    }
    void assign(Map<String,String> map,String key,String name) {
        if(name.isEmpty()) map.remove(key);
        else attempt(()->{ Library.read(name); map.put(key,name); });
    }
    void lut(String name) {
        attempt(()->{
            Cube.load(name);
            parent.checkpoint();
            if(!name.isEmpty()) lastLut=name;
            g.lut=name;
            g.name="Custom";
        });
    }
    private void populate() {
        switch(page) {
            case "Photo edit" -> parent.photo.tools(this);
            case "Settings" -> {
                if(parent.photo!=null) tab("Photo edit");
                else add("Mode",null);
                if(parent.photo==null) tab("Screenshot folder");
                toggle("Screenshot flicker",o.flicker,()->o.flicker=!o.flicker);
                toggle("Screenshot details",o.details,()->o.details=!o.details);
                tab("Details and position");
                if(!o.lightweight()) toggle("Low-end mode",o.performance,()->o.performance=!o.performance);

            }
            case "Screenshot folder" -> {
                add("Choose folder…",()->attempt(()->{
                    if(PhotoStorage.choose(o)) message="Click Done to save";
                }));
                add("Open current folder",()->attempt(()->{
                    var path=java.nio.file.Files.createDirectories(PhotoStorage.directory(o));
                    net.minecraft.util.Util.getPlatform().openPath(path);
                }));
                add("Restore Minecraft default",()->{o.screenshotFolder="";message="Click Done to save";});
                String path=PhotoStorage.directory(o).toAbsolutePath().normalize().toString();
                for(int i=0;i<path.length();i+=28)
                    add(path.substring(i,Math.min(i+28,path.length())),null);
            }
            case "Details and position" -> {
                add("Position   "+Options.corners[o.corner],()->o.corner=(o.corner+1)%4);

                number("Flash strength",o.flash,1,100,v->o.flash=v);
                for(String f:Options.fields) toggle(f,!o.hidden.contains(f),()->{ if(!o.hidden.remove(f)) o.hidden.add(f); });
            }
            case "History" -> parent.timeline(this);
            case "Workspace" -> {
                number("Accent hue (0 default)",o.accent,0,360,v->o.accent=v);
                number("Panel opacity %",o.opacity,50,100,v->o.opacity=v);
                add("Reset panel position",()->{o.panelWidth=0;o.inset=0;});
                number("UI scale %",o.scale,70,150,v->o.scale=v);
                toggle("Performance indicator",o.showFps,()->o.showFps=!o.showFps);
                toggle("Bake static grades",o.bake,()->o.bake=!o.bake);
                toggle("Adaptive quality",o.adaptive,()->o.adaptive=!o.adaptive);
            }
            case "Search and pins" -> {
                add("Search adjustments",()->ask("Search","",s->query=s));
                for(int i:o.pins) add("★ "+Grade.controls.get(i).label(),()->value(i));
                for(int i=0;i<Grade.controls.size();i++) {
                    int id=i;
                    var c=Grade.controls.get(i);
                    if(c.label().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)))
                        add(c.label()+"   "+c.format(g.values[i]),()->value(id));
                }
            }
            case "Intelligent profiles" -> {
                toggle("Auto switch",o.profiles,()->o.profiles=!o.profiles);
                number("Fade seconds",o.transition,0,30,v->o.transition=v);
                for(String key:Library.contexts(net.minecraft.client.Minecraft.getInstance()))
                    add(key+"   "+o.rules.getOrDefault(key,"None"),()->ask("Preset name or blank","",s->assign(o.rules,key,s)));
                for(String key:o.rules.keySet()) add("Remove   "+key,()->o.rules.remove(key));
            }
            case "Grading and masks","Cinematic effects" -> {
                if(page.startsWith("Grading")) {
                    for(String tool:List.of("Auto exposure","Auto color","Color picker","White balance eyedropper"))
                        add(tool,()->{ parent.pick(this,tool); });
                }
                for(int i=0;i<Effects.names.length;i++) {
                    if((i>=8 && i!=21)!=page.startsWith("Cinematic")) continue;
                    int id=i;
                    number(Effects.names[i],g.fx[i],0,Effects.max(i),v->{g.fx[id]=v;g.name="Custom";});
                }
            }
            case "LUTs" -> {
                toggle("Apply LUT",!g.lut.isEmpty(),()->lut(g.lut.isEmpty()?lastLut:""));
                for(String name:Cube.builtins) add(name+(name.equals(g.lut)?"   Active":""),()->lut(name));
                add("Open .cube folder",()->attempt(()->{
                    java.nio.file.Files.createDirectories(Cube.folder);
                    net.minecraft.util.Util.getPlatform().openPath(Cube.folder);
                }));
                add("Refresh imported LUTs",()->{ if(!g.lut.isEmpty()) {Cube.close();lut(g.lut);} });
                for(String name:Library.entries(".cube")) add(name+(name.equals(g.lut)?"   Active":""),()->lut(name));
            }
            case "Extreme sizes" -> {
                add("Experimental  ·  16:9 PNG",null);
                toggle("64K  61,440 × 34,560",o.extreme==64,()->o.extreme=o.extreme==64?0:64);
                toggle("128K  122,880 × 69,120",o.extreme==128,()->o.extreme=o.extreme==128?0:128);
                add("F8 asks before each capture",null);
                add("Overrides size and burst",null);
            }
            case "Photography" -> {
                tab("Extreme sizes");
                add("Grid   "+List.of("Off","Thirds","Golden ratio","Center").get(o.grid),()->o.grid=(o.grid+1)%4);
                number("Timer (seconds)",o.timer,0,120,v->o.timer=v);
                number("Burst count",o.burst,1,10,v->o.burst=v);
                add("Aspect   "+List.of("16:9","1:1","4:3","21:9","9:16","Custom").get(o.ratio),()->o.ratio=(o.ratio+1)%6);
                number("Width (0 uses toolbar)",o.customWidth,0,30720,v->o.customWidth=v);
                number("Custom height",o.customHeight,64,30720,v->o.customHeight=v);
                toggle("Keep ungraded photo",o.original,()->o.original=!o.original);
                add("Output   "+List.of("PNG","JPEG","WebP").get(o.format),()->o.format=(o.format+1)%3);
                number("Quality",o.quality,1,100,v->o.quality=v);
                toggle("Remove mask color",o.transparent,()->o.transparent=!o.transparent);
                add("Watermark   "+o.watermark,()->ask("Watermark text",o.watermark,v->o.watermark=v));
                add("Logo   "+o.logo,()->ask("PNG in config/pixelshop",o.logo,v->o.logo=v));
                add("Placement   "+Options.corners[o.waterCorner],()->o.waterCorner=(o.waterCorner+1)%4);

            }
        }
    }
}
