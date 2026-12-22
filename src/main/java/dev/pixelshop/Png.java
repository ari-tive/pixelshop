package dev.pixelshop;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.util.zip.*;

final class Png implements AutoCloseable {
    private final DataOutputStream out;
    private final Deflater deflater=new Deflater(1);
    private final byte[] buffer=new byte[65536];
    private final int stride;
    private final byte[] scanline;
    private final byte[] thumb;
    private final int step,height;
    private int remaining;
    private final Path path;
    private final FileStore store;
    private int sinceCheck;

    Png(Path path,int width,int height) throws IOException {
        this.path=path;
        store=Files.getFileStore(path.toAbsolutePath().getParent());
        PhotoStorage.check(store,path);
        stride=Math.multiplyExact(width,3);
        this.height=height;
        scanline=new byte[stride+1];
        scanline[0]=1;
        step=width/1280;
        thumb=ExtremePng.supports(width,height)?new byte[ExtremePng.BYTES]:null;
        remaining=height;
        out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(path)));
        try {
            out.writeLong(0x89504e470d0a1a0aL);
            byte[] header=ByteBuffer.allocate(13).putInt(width).putInt(height).put((byte)8).put((byte)2).array();
            chunk("IHDR",header,13);
        } catch(IOException ex) { close(); throw ex; }
    }
    private void chunk(String type,byte[] bytes,int size) throws IOException {
        sinceCheck+=size+12;
        if(sinceCheck>=4*1024*1024) {
            PhotoStorage.check(store,path);
            sinceCheck=0;
        }
        CRC32 crc=new CRC32();
        out.writeInt(size);
        out.writeBytes(type);
        for(int i=0;i<4;i++) crc.update(type.charAt(i));
        out.write(bytes,0,size);
        crc.update(bytes,0,size);
        out.writeInt((int)crc.getValue());
    }
    private void flushBlock() throws IOException {
        int n=deflater.deflate(buffer);
        if(n>0) chunk("IDAT",buffer,n);
    }
    void rows(byte[] rgb,int count) throws IOException {
        if (count>remaining) throw new IOException("Too many rows");
        for(int row=0;row<count;row++) {
            int start=row*stride;
            int y=height-remaining+row;
            if(thumb!=null && y%step==step/2) {
                int j=y/step*1280*3;
                for(int x=step/2;x<stride/3;x+=step) {
                    int i=start+x*3;
                    thumb[j++]=rgb[i]; thumb[j++]=rgb[i+1]; thumb[j++]=rgb[i+2];
                }
            }
            for(int x=0;x<stride;x++)
                scanline[x+1]=(byte)(rgb[start+x]-(x<3?0:rgb[start+x-3]));
            deflater.setInput(scanline);
            while(!deflater.needsInput()) flushBlock();
        }
        remaining-=count;
        if(remaining==0) {
            deflater.finish();
            while(!deflater.finished()) flushBlock();
            if(thumb!=null) chunk("psTH",thumb,thumb.length);
            chunk("IEND",buffer,0);
        }
    }
    public void close() throws IOException { deflater.end(); out.close(); }
}
