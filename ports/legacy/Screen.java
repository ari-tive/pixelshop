package dev.pixelshop;

import net.minecraft.*;
import java.util.ArrayList;

abstract class Screen extends class_437 {
    final class_310 minecraft=class_310.method_1551();
    int width,height;
    final TextMetrics font=new TextMetrics();
    private record Button(String label,int x,int y,int w,Runnable action) {}
    private final ArrayList<Button> buttons=new ArrayList<>();
    private EditBox field;
    private long lastClick;
    private int lastX,lastY;
    Screen(String name){super(class_2561.method_43470(name));}
    @Override protected void method_25426() {
        width=minecraft.method_22683().method_4486();
        height=minecraft.method_22683().method_4502();
        rebuildWidgets();
    }
    @Override public void method_25432(){removed();}
    @Override public boolean method_25421(){return isPauseScreen();}
    @Override public void method_25419(){onClose();}
    protected void init(){}
    void rebuildWidgets(){buttons.clear();field=null;init();}
    void widget(String label,int x,int y,int w,Runnable action){buttons.add(new Button(label,x,y,w,action));}
    EditBox edit(int x,int y,int w){return field=new EditBox(x,y,w);}
    public void removed(){}
    public boolean isPauseScreen(){return false;}
    public void onClose(){minecraft.method_1507(null);}
    public void extractRenderState(Overlay gui,int x,int y,float tick) {
        for(Button b:buttons) {
            boolean hot=x>=b.x && x<b.x+b.w && y>=b.y && y<b.y+18;
            gui.fill(b.x,b.y,b.x+b.w,b.y+18,hot?0xff4077a9:0xff394556);
            gui.centeredText(font,b.label,b.x+b.w/2,b.y+5,0xffffffff);
        }
        if(field!=null) {
            gui.fill(field.x,field.y,field.x+field.w,field.y+18,field.selected?0xff385681:0xff12161e);
            gui.text(font,font.plainSubstrByWidth(field.value+"|",field.w-8,true),field.x+3,field.y+5,0xffffffff);
        }
    }
    public boolean keyPressed(KeyEvent e) {
        if(e.key()==256){onClose();return true;}
        if(field!=null) {
            if(e.key()==259) field.setValue(field.selected?"":field.value.substring(0,Math.max(0,field.value.length()-1)));
            if(e.key()==65 && (e.modifiers()&2)!=0) field.selected=true;
            return true;
        }
        return false;
    }
    public boolean charTyped(CharacterEvent e){
        if(field==null || !e.isAllowedChatCharacter()) return false;
        field.setValue((field.selected?"":field.value)+e.codepointAsString());return true;
    }
    public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        if(e.button()==0) for(Button b:buttons)
            if(e.x()>=b.x && e.x()<b.x+b.w && e.y()>=b.y && e.y()<b.y+18){b.action.run();return true;}
        return false;
    }
    public boolean mouseReleased(MouseButtonEvent e){return false;}
    public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){return false;}
    public boolean mouseScrolled(double x,double y,double dx,double dy){return false;}
    boolean click(double x,double y,int button){
        long now=System.nanoTime();
        boolean twice=now-lastClick<300000000 && Math.abs(lastX-x)<3 && Math.abs(lastY-y)<3;
        lastClick=now;lastX=(int)x;lastY=(int)y;
        return mouseClicked(new MouseButtonEvent(x,y,button),twice);
    }
    // Input signatures are generated for each Minecraft family.
}

record KeyEvent(int key,int modifiers){}
record MouseButtonEvent(double x,double y,int button){}
record CharacterEvent(int cp) {
    boolean isAllowedChatCharacter(){return cp>=32 && cp!=127 && cp!=167;}
    String codepointAsString(){return Character.toString(cp);}
}
final class EditBox {
    final int x,y,w;
    boolean selected=true;
    String value="";
    EditBox(int x,int y,int w){this.x=x;this.y=y;this.w=w;}
    void setValue(String s){value=s.substring(0,Math.min(s.length(),184));selected=false;}
    String getValue(){return value;}
}
