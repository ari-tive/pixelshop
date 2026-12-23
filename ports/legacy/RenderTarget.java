package dev.pixelshop;

import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.function.Supplier;
import static org.lwjgl.opengl.GL33C.*;

class RenderTarget implements AutoCloseable {
    final int width,height,id,depth;
    RenderTarget(int w,int h,int id,int depth) {
        width=w;height=h;this.id=id;this.depth=depth;
    }
    RenderTarget(int w,int h) {
        this(w,h,glGenTextures(),0);
        int old=glGetInteger(GL_TEXTURE_BINDING_2D);
        glBindTexture(GL_TEXTURE_2D,id);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,w,h,0,GL_BGRA,GL_UNSIGNED_BYTE,0L);
        glBindTexture(GL_TEXTURE_2D,old);
    }
    void destroyBuffers(){close();}
    public void close(){glDeleteTextures(id);}
}

final class NativeImage extends BufferedImage implements AutoCloseable {
    final int[] pixels;
    NativeImage(int w,int h,boolean clear) {
        super(w,h,TYPE_INT_ARGB);
        pixels=((java.awt.image.DataBufferInt)getRaster().getDataBuffer()).getData();
    }
    void setPixel(int x,int y,int rgb){pixels[y*getWidth()+x]=rgb;}
    int getPixel(int x,int y){return pixels[y*getWidth()+x];}
    public void close(){flush();}
}

final class DynamicTexture extends RenderTarget {
    private final NativeImage image;
    DynamicTexture(String name,int w,int h,boolean clear){super(w,h);image=new NativeImage(w,h,false);}
    DynamicTexture(Supplier<String> name,NativeImage pixels){super(pixels.getWidth(),pixels.getHeight());image=pixels;upload();}
    NativeImage getPixels(){return image;}
    int getTextureView(){return id;}
    void upload() {
        int old=glGetInteger(GL_TEXTURE_BINDING_2D);
        glBindTexture(GL_TEXTURE_2D,id);
        try(PixelStore ignored=new PixelStore(false)){
            glTexSubImage2D(GL_TEXTURE_2D,0,0,0,width,height,GL_BGRA,GL_UNSIGNED_BYTE,image.pixels);
        } finally {glBindTexture(GL_TEXTURE_2D,old);}
    }
}

final class Screenshot {
    static void takeScreenshot(RenderTarget target,Consumer<NativeImage> action) {
        int w=target.width,h=target.height;
        NativeImage image=new NativeImage(w,h,false);
        int old=glGetInteger(GL_TEXTURE_BINDING_2D);
        glBindTexture(GL_TEXTURE_2D,target.id);
        try(PixelStore ignored=new PixelStore(true)){
            glGetTexImage(GL_TEXTURE_2D,0,GL_BGRA,GL_UNSIGNED_BYTE,image.pixels);
        } finally {glBindTexture(GL_TEXTURE_2D,old);}
        int[] tmp=new int[w];
        for(int y=0;y<h/2;y++) {
            int a=y*w,b=(h-y-1)*w;
            System.arraycopy(image.pixels,a,tmp,0,w);
            System.arraycopy(image.pixels,b,image.pixels,a,w);
            System.arraycopy(tmp,0,image.pixels,b,w);
        }
        action.accept(image);
    }
}

final class Preview implements AutoCloseable {
    final RenderTarget still;
    Preview(RenderTarget target) {
        still=new RenderTarget(target.width,target.height);
        Pixelshop.pass.blit(still,target.id,"preview",false);
    }
    void show(RenderTarget target){Pixelshop.pass.blit(target,still.id,"photo",true);}
    public void close(){still.close();}
}

final class PixelStore implements AutoCloseable {
    private static final int[] PACK={GL_PACK_ROW_LENGTH,GL_PACK_SKIP_ROWS,GL_PACK_SKIP_PIXELS,GL_PACK_ALIGNMENT};
    private static final int[] UNPACK={GL_UNPACK_ROW_LENGTH,GL_UNPACK_SKIP_ROWS,GL_UNPACK_SKIP_PIXELS,GL_UNPACK_ALIGNMENT};
    private final int[] keys,values=new int[4];
    PixelStore(boolean read){
        keys=read?PACK:UNPACK;
        for(int i=0;i<keys.length;i++){
            values[i]=glGetInteger(keys[i]);
            glPixelStorei(keys[i],i==3?4:0);
        }
    }
    public void close(){
        for(int i=0;i<keys.length;i++) glPixelStorei(keys[i],values[i]);
    }
}

final class State implements AutoCloseable {
    final int program=glGetInteger(GL_CURRENT_PROGRAM),vao=glGetInteger(GL_VERTEX_ARRAY_BINDING);
    final int read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING),draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
    final int active=glGetInteger(GL_ACTIVE_TEXTURE);
    final int[] view=new int[4],textures=new int[3],samplers=new int[3];
    final int[] caps={GL_CULL_FACE,GL_DEPTH_TEST,GL_SCISSOR_TEST,GL_BLEND,GL_FRAMEBUFFER_SRGB,GL_STENCIL_TEST};
    final boolean[] enabled=new boolean[caps.length];
    final int[] factors={glGetInteger(GL_BLEND_SRC_RGB),glGetInteger(GL_BLEND_DST_RGB),
        glGetInteger(GL_BLEND_SRC_ALPHA),glGetInteger(GL_BLEND_DST_ALPHA)};
    final int readBuffer=glGetInteger(GL_PIXEL_PACK_BUFFER_BINDING),writeBuffer=glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
    final java.nio.ByteBuffer mask=org.lwjgl.BufferUtils.createByteBuffer(4);
    State() {
        glGetIntegerv(GL_VIEWPORT,view);
        glGetBooleanv(GL_COLOR_WRITEMASK,mask);
        glColorMask(true,true,true,true);
        for(int i=0;i<caps.length;i++){enabled[i]=glIsEnabled(caps[i]);glDisable(caps[i]);}
        for(int i=2;i>=0;i--) {
            glActiveTexture(GL_TEXTURE0+i);
            textures[i]=glGetInteger(GL_TEXTURE_BINDING_2D);
            samplers[i]=glGetInteger(GL_SAMPLER_BINDING);
            glBindSampler(i,0);
        }
        glBindBuffer(GL_PIXEL_PACK_BUFFER,0);glBindBuffer(GL_PIXEL_UNPACK_BUFFER,0);
    }
    public void close() {
        glBindBuffer(GL_PIXEL_PACK_BUFFER,readBuffer);glBindBuffer(GL_PIXEL_UNPACK_BUFFER,writeBuffer);
        for(int i=0;i<3;i++) {
            glActiveTexture(GL_TEXTURE0+i);
            glBindTexture(GL_TEXTURE_2D,textures[i]);glBindSampler(i,samplers[i]);
        }
        glActiveTexture(active);
        glBindVertexArray(vao);glUseProgram(program);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        glViewport(view[0],view[1],view[2],view[3]);
        glColorMask(mask.get(0)!=0,mask.get(1)!=0,mask.get(2)!=0,mask.get(3)!=0);
        glBlendFuncSeparate(factors[0],factors[1],factors[2],factors[3]);
        for(int i=0;i<caps.length;i++) if(enabled[i]) glEnable(caps[i]);else glDisable(caps[i]);
    }
}
