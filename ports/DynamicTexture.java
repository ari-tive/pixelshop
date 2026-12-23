package dev.pixelshop;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.function.Supplier;

final class DynamicTexture implements AutoCloseable {
    private final NativeImage pixels;
    private final GpuTexture texture;
    private final GpuTextureView view;

    DynamicTexture(String name,int width,int height,boolean clear) {
        this(name,new NativeImage(width,height,clear));
    }
    DynamicTexture(Supplier<String> name,NativeImage image) {
        this(name.get(),image);
        upload();
    }
    private DynamicTexture(String name,NativeImage image) {
        pixels=image;
        var device=RenderSystem.getDevice();
        texture=device.createTexture(name,GpuTexture.USAGE_TEXTURE_BINDING|GpuTexture.USAGE_COPY_DST,
            GpuFormat.RGBA8_UNORM,image.getWidth(),image.getHeight(),1,1);
        view=device.createTextureView(texture);
    }
    void upload() {pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(),texture);}
    NativeImage getPixels() {return pixels;}
    GpuTextureView getTextureView() {return view;}
    public void close() {view.close();texture.close();pixels.close();}
}
