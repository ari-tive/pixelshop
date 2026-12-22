package dev.pixelshop;

import java.nio.file.*;
import java.io.*;
import net.minecraft.client.renderer.texture.DynamicTexture;

final class Cube {
    static final Path folder=Grade.file.resolveSibling("pixelshop");
    static DynamicTexture texture;
    static String loaded="";
    static int size;
    static final java.util.List<String> builtins=java.util.List.of("Amber","Glacier","Faded film");
    static void builtin(String name) {
        var next=new DynamicTexture("pixelshop LUT",16,256,false);
        for(int b=0;b<16;b++) for(int g=0;g<16;g++) for(int r=0;r<16;r++) {
            int red=r*17,green=g*17,blue=b*17;
            switch(name) {
                case "Amber" -> {red=Math.min(255,red+24); green=Math.min(255,green+6); blue=blue*4/5;}
                case "Glacier" -> {red=red*4/5; green=Math.min(255,green+7); blue=Math.min(255,blue+23);}
                default -> {red=25+red*7/8;green=21+green*5/6;blue=35+blue*3/4;}
            }
            next.getPixels().setPixel(r,g+16*b,0xff000000|red<<16|green<<8|blue);
        }
        next.upload();
        close();
        texture=next; loaded=name; size=16;
    }
    static Path path(String name) throws IOException {
        if(name.isBlank() || !name.equals(Path.of(name).getFileName().toString()) || name.contains(":") || name.contains(".."))
            throw new IOException("Use a file name only");
        Files.createDirectories(folder);
        var file=folder.resolve(name);
        if(Files.isSymbolicLink(file)) throw new IOException("Links are unsupported");
        return file;
    }
    static int channel(String value) {
        return Math.clamp(Math.round(Float.parseFloat(value)*255),0,255);
    }
    static void load(String name) throws IOException {
        if(loaded.equals(name)) return;
        if(name.isEmpty()) { close(); return; }
        if(builtins.contains(name)) { builtin(name); return; }
        Path file=path(name);
        if(!name.toLowerCase(java.util.Locale.ROOT).endsWith(".cube") || Files.size(file)>24000000) throw new IOException("Unsupported LUT");
        int n=0,count=0;
        int[] rgb=null;
        try(var reader=Files.newBufferedReader(file)) {
            for(String line;(line=reader.readLine())!=null;) {
                line=line.split("#",2)[0].trim();
                if(line.isEmpty() || line.startsWith("TITLE")) continue;
                String[] fields=line.split("\\s+");
                if(fields[0].equals("LUT_3D_SIZE") && n==0) {
                    n=Integer.parseInt(fields[1]);
                    if(n<2 || n>64) throw new IOException("Use a 2–64 point 3D LUT");
                    rgb=new int[n*n*n];
                } else if(fields[0].startsWith("DOMAIN_")) {
                    for(int i=1;i<4;i++) if(Float.parseFloat(fields[i])!=(fields[0].endsWith("MAX")?1:0))
                        throw new IOException("Requires a 0–1 domain");
                } else {
                    if(fields.length!=3 || rgb==null || count>=rgb.length) throw new IOException("Invalid cube");
                    rgb[count++]=0xff000000|channel(fields[0])<<16|channel(fields[1])<<8|channel(fields[2]);
                }
            }
        }
        if(rgb==null || count!=rgb.length) throw new IOException("Incomplete cube");
        var next=new DynamicTexture("pixelshop LUT",n,n*n,false);
        for(int i=0;i<count;i++) next.getPixels().setPixel(i%n,i/n,rgb[i]);
        next.upload();
        close();
        texture=next; loaded=name; size=n;
    }
    static void close() {
        if(texture!=null) texture.close();
        texture=null; loaded=""; size=0;
    }
}
