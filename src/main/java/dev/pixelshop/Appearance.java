package dev.pixelshop;

enum Appearance {
    Glass(0xdc121a27,0xc3233044,0xf4f8ff,0xbecde1,0x83ccff,0x0c2339,true),
    Graphite(0xff202124,0xff2e2f33,0xfafafa,0xbec1c7,0x83b7ff,0x14223a,false),
    Iris(0xe71b152d,0xcd392858,0xfdf7ff,0xd4c8e9,0xd4acff,0x281642,true),
    Pearl(0xf2f2f5fa,0xe4ffffff,0x162439,0x42556e,0x1864c1,0xffffff,true);

    final int base,top,text,sub,accent,onAccent;
    final boolean glass;
    Appearance(int base,int top,int text,int sub,int accent,int onAccent,boolean glass) {
        this.base=base; this.top=top; this.text=text; this.sub=sub;
        this.accent=accent; this.onAccent=onAccent; this.glass=glass;
    }
}
