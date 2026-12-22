package dev.pixelshop;

import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.*;

final class Output {
    static void clip(BufferedImage image) {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new Transferable() {
                public DataFlavor[] getTransferDataFlavors() { return new DataFlavor[]{DataFlavor.imageFlavor}; }
                public boolean isDataFlavorSupported(DataFlavor flavor) { return DataFlavor.imageFlavor.equals(flavor); }
                public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
                    if(!isDataFlavorSupported(flavor)) throw new UnsupportedFlavorException(flavor);
                    return image;
                }
            },null);
        } catch(HeadlessException | IllegalStateException ignored) {}
    }
    static void decorate(BufferedImage image,Grade grade) throws IOException {
        var o=grade.options;
        int w=image.getWidth(),h=image.getHeight();
        if(o.transparent) {
            int[] f=grade.fx;
            int radius=Math.max(1,f[1])*4;
            for(int y=0;y<h;y++) for(int x=0;x<w;x++) {
                int c=image.getRGB(x,y),r=(c>>16&255)-f[2],g=(c>>8&255)-f[3],b=(c&255)-f[4];
                if(r*r+g*g+b*b<=radius*radius) image.setRGB(x,y,0);
            }
        }
        Graphics2D graphics=image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            int pad=Math.max(8,h/35);
            graphics.setFont(new Font(Font.SANS_SERIF,Font.BOLD,pad));
            boolean left=(o.waterCorner&1)!=0,top=o.waterCorner<2;
            int x=left?pad:w-pad-graphics.getFontMetrics().stringWidth(o.watermark),y=top?pad*2:h-pad;
            graphics.setColor(new Color(0x99000000,true));graphics.drawString(o.watermark,x+1,y+1);
            graphics.setColor(Color.WHITE);graphics.drawString(o.watermark,x,y);
            if(!o.logo.isBlank()) {
                var path=Cube.path(o.logo);
                if(!o.logo.endsWith(".png") || Files.size(path)>4000000) throw new IOException("Choose a small PNG logo");
                var logo=ImageIO.read(path.toFile());
                if(logo!=null) {
                    int a=Math.min(w/4,3*pad*logo.getWidth()/logo.getHeight());
                    graphics.drawImage(logo,left?pad:w-pad-a,top?3*pad:h-6*pad,a,3*pad,null);
                }
            }
        } finally { graphics.dispose(); }
    }
    static Path finish(Path file,Grade grade,int w,int h) throws IOException {
        var o=grade.options;
        if(!o.pro() || o.format==0 && !o.transparent && o.watermark.isBlank() && o.logo.isBlank()) return file;
        if((long)w*h>34000000) throw new IOException("Use 34 MP or less for processing");
        var image=new BufferedImage(w,h,o.transparent?BufferedImage.TYPE_INT_ARGB:BufferedImage.TYPE_INT_RGB);
        var graphics=image.createGraphics();
        graphics.drawImage(ImageIO.read(file.toFile()),0,0,null);
        graphics.dispose();
        decorate(image,grade);
        String ext=o.format==1 && !o.transparent?"jpg":o.format==2?"webp":"png";
        var dest=file.resolveSibling(file.getFileName().toString().replace(".png","-processed."+ext));
        var tmp=Files.createTempFile(file.getParent(),"pixelshop-",".part");
        try {
            if(ext.equals("webp")) {
                var process=new ProcessBuilder("ffmpeg","-loglevel","error","-i","pipe:0","-quality",""+o.quality,"-f","webp","-y",tmp.toString())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                try(var out=process.getOutputStream()) { ImageIO.write(image,"png",out); }
                try { if(process.waitFor()!=0) throw new IOException("WebP encoder failed"); }
                catch(InterruptedException ex) { process.destroy(); Thread.currentThread().interrupt(); throw new IOException(ex); }
            } else {
                var writer=ImageIO.getImageWritersByFormatName(ext).next();
                try(var output=ImageIO.createImageOutputStream(tmp.toFile())) {
                    writer.setOutput(output);
                    var params=writer.getDefaultWriteParam();
                    if(ext.equals("jpg")) {
                        params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                        params.setCompressionQuality(o.quality/100f);
                    }
                    writer.write(null,new IIOImage(image,null,null),params);
                } finally { writer.dispose(); }
            }
            return Files.move(tmp,dest);
        } finally { Files.deleteIfExists(tmp); }
    }
}
