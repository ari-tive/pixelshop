package dev.pixelshop;

import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

final class Export {
    private static Path large(Photos.Entry entry,Grade g,int w,int h) throws IOException {
        var path=entry.path();
        if(!ExtremePng.supports(w,h) && (!entry.name().startsWith("pixelshop_") || w>30720 || h>30720)) throw new IOException("Large export requires a pixelshop capture");
        var dest=path.resolveSibling(entry.stem()+"-details-"+System.currentTimeMillis()+".png");
        PhotoStorage.check(Files.getFileStore(path),path);
        int scale=Math.max(1,Math.ceilDiv(w,6000));
        var card=Feedback.bitmap(w/scale,Math.max(1,h/scale),Feedback.read(path),g);
        if(card==null) throw new IOException("No visible details");
        int gap=Math.max(1,(int)(.018*Math.min(w,h))),corner=g.options.corner;
        int left=(corner&1)==0?w-card.getWidth()*scale-gap:gap;
        int top=corner<2?gap:h-card.getHeight()*scale-gap;
        var tmp=Files.createTempFile(path.getParent(),"pixelshop-",".part");
        try {
            try(var input=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)));
                var output=new Png(tmp,w,h)) {
                input.skipNBytes(33);
                var chunks=new InputStream() {
                    int remaining;
                    public int read() throws IOException { byte[] a=new byte[1]; return read(a,0,1)<0?-1:a[0]&255; }
                    public int read(byte[] a,int off,int len) throws IOException {
                        if(remaining==0) {
                            remaining=input.readInt();
                            if(input.readInt()!=0x49444154 || remaining<=0) return -1;
                        }
                        int n=Math.min(remaining,len);
                        input.readFully(a,off,n);
                        remaining-=n;
                        if(remaining==0) input.skipNBytes(4);
                        return n;
                    }
                };
                try(var rows=new DataInputStream(new java.util.zip.InflaterInputStream(chunks,new java.util.zip.Inflater(),65536))) {
                    byte[] row=new byte[3*w];
                    for(int y=0;y<h;y++) {
                        if(rows.read()!=1) throw new IOException("Unsupported large PNG filter");
                        rows.readFully(row);
                        for(int i=3;i<row.length;i++) row[i]+=row[i-3];
                        if(y>=top && y<top+card.getHeight()*scale) {
                            for(int x=0;x<card.getWidth()*scale;x++) {
                                int pixel=card.getRGB(x/scale,(y-top)/scale),alpha=pixel>>>24;
                                for(int c=0;c<3;c++) {
                                    int i=(x+left)*3+c;
                                    row[i]=(byte)(((row[i]&255)*(255-alpha)+(pixel>>(16-8*c)&255)*alpha)/255);
                                }
                            }
                        }
                        output.rows(row,1);
                    }
                }
            }
            return Files.move(tmp,dest);
        } finally { Files.deleteIfExists(tmp); }
    }
    static Path copy(Photos.Entry entry,Grade g,boolean stamp) throws IOException {
        entry.verify();
        var path=entry.path();
        int extreme=ExtremePng.width(path);
        if(extreme>0) {
            ExtremePng.preview(path,extreme);
            return large(entry,g,extreme,extreme*9/16);
        }
        try(var input=ImageIO.createImageInputStream(path.toFile())) {
            var reader=ImageIO.getImageReaders(input).next();
            try {
                reader.setInput(input);
                int w=reader.getWidth(0),h=reader.getHeight(0);
                if((long)w*h>34000000) return large(entry,g,w,h);
                var image=reader.read(0);
                if(stamp) Feedback.stamp(image,Feedback.read(path),g);
                var dest=path.resolveSibling(entry.stem()+"-details-"+System.currentTimeMillis()+".png");
                try(var out=Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW)) {
                    ImageIO.write(image,"png",out);
                }
                return dest;
            } finally { reader.dispose(); }
        }
    }
}
