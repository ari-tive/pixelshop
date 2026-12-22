package dev.pixelshop;

import java.util.*;
import net.fabricmc.loader.api.FabricLoader;

final class Options {
    static final boolean LITE=FabricLoader.getInstance().getModContainer("pixelshop").orElseThrow().getMetadata().getName().endsWith(" Lite");
    static final String[] corners={"Top right","Top left","Bottom right","Bottom left"};
    static final String[] fields={"Coordinates","Dimension","Exposure","Field of view","Resolution","Preset","Date & time","Temperature","Saturation","Yaw","Biome"};
    boolean professional,performance,bake,adaptive=true,details=true,flicker=true;
    int panelWidth,inset,extreme;
    boolean extremeEnabled() { return pro() && (extreme==64 || extreme==128); }
    int corner=1,seconds=5,flash=45,scale=100,opacity=100,accent,grid,timer,burst=1,ratio,customWidth,customHeight;
    int quality=94,format,waterCorner=2,transition=2;
    String watermark="",logo="",screenshotFolder="";
    boolean original,transparent,profiles,showFps;
    Set<String> hidden=new HashSet<>(List.of("Temperature","Saturation","Yaw","Biome"));
    Set<Integer> pins=new LinkedHashSet<>();
    Map<String,String> rules=new LinkedHashMap<>(), shortcuts=new LinkedHashMap<>(),albums=new LinkedHashMap<>();
    Set<String> favorites=new HashSet<>();
    boolean pro() { return !LITE && professional; }
    boolean fast() { return performance || LITE; }
    void normalize() {
        screenshotFolder=PhotoStorage.normalize(screenshotFolder);
        corner=Math.clamp(corner,0,3); waterCorner=Math.clamp(waterCorner,0,3);
        ratio=Math.clamp(ratio,0,5); format=Math.clamp(format,0,2);
        grid=Math.clamp(grid,0,3); scale=Math.clamp(scale,70,150);
        timer=Math.clamp(timer,0,120); flash=Math.clamp(flash,1,100);
        pins.removeIf(i->i==null || i<0 || i>=160);
        Objects.requireNonNull(hidden); Objects.requireNonNull(favorites);
        Objects.requireNonNull(rules); Objects.requireNonNull(shortcuts); Objects.requireNonNull(albums);
        Objects.requireNonNull(watermark); Objects.requireNonNull(logo);
    }
    Options copy() { return Grade.gson.fromJson(Grade.gson.toJson(this),Options.class); }
    int width(Grade g) { return extremeEnabled()?extreme*960:pro() && customWidth>0?Math.clamp(customWidth,64,30720):g.resolution*960; }
    int height(Grade g) {
        if(extremeEnabled()) return extreme*540;
        if(!pro()) return g.resolution*540;
        int w=width(g);
        return Math.clamp(switch(ratio) {
            case 1 -> w;
            case 2 -> w*3/4;
            case 3 -> w*9/21;
            case 4 -> w*16/9;
            case 5 -> customHeight;
            default -> w*9/16;
        },64,30720);
    }
}
