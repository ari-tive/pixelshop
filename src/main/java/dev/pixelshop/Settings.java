package dev.pixelshop;

import java.util.*;
import java.util.function.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class Settings extends Screen {
    final Editor parent;
    final Grade g=Pixelshop.current;
    final Options o=g.options;
    record Action(String label,Runnable run) {}
    final List<Action> items=new ArrayList<>();
    String page,message="",query="",prompt;
    int offset;
    EditBox input;
    Consumer<String> accept;
    Settings(Editor parent,String page) {
        super(Component.literal("pixelshop"));
        this.parent=parent;
        this.page=page;
    }
    void go(String next) { page=next; offset=0; message=""; prompt=null; rebuildWidgets(); }
    void add(String name,Runnable action) { items.add(new Action(name,action)); }
    void tab(String label) { add(label+"  ›",()->go(label)); }
    void toggle(String label,boolean value,Runnable action) { add(label+"   "+(value?"ON":"OFF"),action); }
    void ask(String name,String initial,Consumer<String> set) {
        prompt=name;
        query=initial;
        accept=set;
        rebuildWidgets();
    }
    void number(String name,int value,int min,int max,IntConsumer set) {
        add(name+"   "+value,()->ask(name+"  ("+min+" … "+max+")",""+value,s->set.accept(Math.clamp(Integer.parseInt(s),min,max))));
    }
    void value(int i) {
        var c=Grade.controls.get(i);
        ask(c.label()+"  ("+c.format(c.min())+" … "+c.format(c.max())+")",Double.toString((double)g.values[i]/c.units()),s->{
            parent.checkpoint();
            g.set(i,(int)Math.round(Double.parseDouble(s)*c.units()));
        });
    }
    void button(String label,int x,int y,int w,Runnable run) {
        addRenderableWidget(Button.builder(Component.literal(font.plainSubstrByWidth(label,w-10)),b->{
            try { message=""; run.run(); }
            catch(Exception e) { message=Objects.toString(e.getMessage(),"Invalid value"); }
            if(minecraft.gui.screen()==this && prompt==null) rebuildWidgets();
        }).bounds(x,y,w,19).build());
    }
    @Override protected void init() {
        int x=width/2-146;
        if(page.startsWith("Value ") && prompt==null) { value(Integer.parseInt(page.substring(6))); return; }
        if(prompt!=null) {
            input=addRenderableWidget(new EditBox(font,x,64,292,20,Component.literal(prompt)));
            input.setMaxLength(100);
            input.setValue(query);
            setInitialFocus(input);
            button("Apply",x,90,144,()->{
                accept.accept(input.getValue().trim());
                prompt=null;
                if(page.startsWith("Value ")) onClose();
            });
            button("Cancel",x+148,90,144,this::onClose);
            return;
        }
        items.clear();
        populate();
        int count=Math.max(1,(height-77)/21);
        offset=Math.clamp(offset,0,Math.max(0,items.size()-count));
        for(int i=0;i<count && i+offset<items.size();i++) {
            var a=items.get(i+offset);
            button(a.label,x,30+i*21,292,a.run);
        }
        if(offset>0) button("Previous",x,height-25,81,()->offset-=count);
        button(page.equals("Settings")?"Back to editor":"Back",x+85,height-25,122,this::onClose);
        if(offset+count<items.size()) button("Next",x+211,height-25,81,()->offset+=count);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        if(prompt==null) { offset-=(int)Math.signum(dy); rebuildWidgets(); }
        return true;
    }
    @Override public void onClose() {
        if(prompt!=null && !page.startsWith("Value ")) { prompt=null; rebuildWidgets(); }
        else if(page.equals("Settings") || page.startsWith("Value ")) minecraft.gui.setScreen(parent);
        else go("Settings");
    }
    @Override public void extractBackground(GuiGraphicsExtractor gui,int x,int y,float t) {
        var style=g.appearance;
        gui.fill(width/2-153,3,width/2+153,height-2,style.base);
        gui.centeredText(font,Component.literal(prompt==null?page:prompt),width/2,13,0xff000000|style.accent);
        gui.centeredText(font,Component.literal(font.plainSubstrByWidth(message,290)),width/2,height-39,0xff000000|style.text);
    }
    private void populate() {
        switch(page) {
            case "Settings" -> {
                if(!Options.LITE) toggle("Professional mode",o.pro(),()->o.professional=!o.professional);
                toggle("Screenshot flicker",o.flicker,()->o.flicker=!o.flicker);
                toggle("Screenshot details",o.details,()->o.details=!o.details);
                tab("Details and position");
                toggle("Low-end mode",o.performance,()->o.performance=!o.performance);
                if(o.pro()) {
                    tab("Grading and masks"); tab("Cinematic effects"); tab("Photography");
                    tab("Custom presets"); tab("Intelligent profiles"); tab("Search and pins"); tab("Workspace");
                }
            }
            case "Details and position" -> {
                add("Position   "+Options.corners[o.corner],()->o.corner=(o.corner+1)%4);
                number("Display seconds",o.seconds,1,30,v->o.seconds=v);
                number("Flash strength",o.flash,1,100,v->o.flash=v);
                for(String f:Options.fields) toggle(f,!o.hidden.contains(f),()->{ if(!o.hidden.remove(f)) o.hidden.add(f); });
            }
            case "Workspace" -> {
                number("UI scale %",o.scale,70,150,v->o.scale=v);
                toggle("Performance indicator",o.showFps,()->o.showFps=!o.showFps);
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
            case "Grading and masks","Cinematic effects" -> {
                for(int i=0;i<Effects.names.length;i++) {
                    if((i>=8 && i<21)!=page.startsWith("Cinematic")) continue;
                    int id=i;
                    number(Effects.names[i],g.fx[i],0,Effects.max(i),v->{parent.checkpoint();g.fx[id]=v;g.name="Custom";});
                }
            }
            case "Photography" -> {
                add("Grid   "+List.of("Off","Thirds","Golden ratio","Center").get(o.grid),()->o.grid=(o.grid+1)%4);
                number("Timer (seconds)",o.timer,0,120,v->o.timer=v);
                number("Burst count",o.burst,1,10,v->o.burst=v);
                add("Aspect   "+List.of("16:9","1:1","4:3","21:9","9:16","Custom").get(o.ratio),()->o.ratio=(o.ratio+1)%6);
                number("Width (0 uses toolbar)",o.customWidth,0,30720,v->o.customWidth=v);
                number("Custom height",o.customHeight,64,30720,v->o.customHeight=v);
                toggle("Save metadata JSON",o.metadata,()->o.metadata=!o.metadata);
            }
        }
    }
}
