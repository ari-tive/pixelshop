package dev.pixelshop;

import java.io.*;
import java.nio.file.*;
import java.util.zip.Inflater;

public final class ExtremeAudit {
    public static void main(String[] args) throws Exception {
        var dir=Files.createTempDirectory(Path.of("local"),"extreme-");
        var png=dir.resolve("pixelshop_test.png");
        int width=122880,height=69120,block=16;
        try {
            byte[] pixels=new byte[width*block*3];
            for(int x=0;x<width*block;x++) {
                pixels[x*3]=(byte)(x%width/512);
                pixels[x*3+1]=(byte)100;
            }
            try(var out=new Png(png,width,height)) {
                for(int y=0;y<height;y+=block) {
                    out.rows(pixels,block);
                    if(y%15360==0) System.out.println("128K rows "+y);
                }
            }
            var picture=Photos.read(Photos.list(dir).getFirst());
            if(picture.width()!=width || picture.height()!=height ||
               (picture.image().getRGB(1279,719)&0xffffff)!=0xef6400) throw new AssertionError("Preview");
            var inflater=new Inflater();
            try(var input=new DataInputStream(new BufferedInputStream(Files.newInputStream(png)))) {
                input.skipNBytes(33);
                byte[] scratch=new byte[256*1024];
                while(true) {
                    int size=input.readInt();
                    if(input.readInt()!=0x49444154) break;
                    inflater.setInput(input.readNBytes(size));
                    while(!inflater.needsInput() && !inflater.finished()) inflater.inflate(scratch);
                    input.skipNBytes(4);
                }
                if(!inflater.finished() || inflater.getBytesWritten()!=(3L*width+1)*height)
                    throw new AssertionError("Truncated data");
                System.out.println("128K PASSED "+inflater.getBytesWritten()+" bytes, "+Files.size(png)+" on disk");
            } finally {inflater.end();}
        } finally {
            Files.deleteIfExists(png);
            Files.deleteIfExists(dir);
        }
    }
}
