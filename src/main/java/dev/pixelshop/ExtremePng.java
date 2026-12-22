package dev.pixelshop;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Path;
import java.util.zip.CRC32;

final class ExtremePng {
    static final int BYTES=1280*720*3;
    static boolean supports(int w,int h) {
        return w==61440 && h==34560 || w==122880 && h==69120;
    }
    static int width(Path path) throws IOException {
        try(var file=new RandomAccessFile(path.toFile(),"r")) {
            if(file.length()<33 || file.readLong()!=0x89504e470d0a1a0aL) return 0;
            file.seek(16);
            int w=file.readInt();
            return supports(w,file.readInt())?w:0;
        }
    }
    static Photos.Picture preview(Path path,int w) throws IOException {
        try(var file=new RandomAccessFile(path.toFile(),"r")) {
            if(file.length()<BYTES+24) throw new IOException("Missing preview");
            file.seek(file.length()-BYTES-24);
            if(file.readInt()!=BYTES || file.readInt()!=0x70735448) throw new IOException("Missing pixelshop preview");
            byte[] data=new byte[BYTES];
            file.readFully(data);
            CRC32 crc=new CRC32();
            crc.update(new byte[]{'p','s','T','H'});
            crc.update(data);
            if((int)crc.getValue()!=file.readInt()) throw new IOException("Damaged preview");
            var photo=new BufferedImage(1280,720,BufferedImage.TYPE_INT_RGB);
            int i=0;
            for(int y=0;y<720;y++) for(int x=0;x<1280;x++)
                photo.setRGB(x,y,(data[i++]&255)<<16|(data[i++]&255)<<8|data[i++]&255);
            return new Photos.Picture(photo,w,w*9/16);
        }
    }
}
