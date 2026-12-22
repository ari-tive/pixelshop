package dev.pixelshop;

final class Palette {
    final int base,top,text,sub,accent,onAccent;
    Palette(Grade grade) {
        var theme=grade.appearance;
        var options=grade.options;
        int opacity=options.pro()?Math.clamp(options.opacity,50,100):100;
        base=alpha(theme.base,opacity);
        top=alpha(theme.top,opacity);
        text=theme.text;
        sub=theme.sub;
        accent=options.pro() && options.accent>0
            ? java.awt.Color.HSBtoRGB(options.accent/360f,.57f,theme==Appearance.Pearl?.54f:1f)&0xffffff
            : theme.accent;
        onAccent=theme.onAccent;
    }
    static int alpha(int color,int percent) {
        return color&0xffffff | ((color>>>24)*percent/100)<<24;
    }
}
