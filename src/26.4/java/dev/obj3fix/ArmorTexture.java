package dev.obj3fix;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

final class ArmorTexture extends TextureProvider2d {
    private final int width;
    private final int height;
    private final byte[] pixels;

    private ArmorTexture(NativeImage image) {
        width = image.getWidth();
        height = image.getHeight();
        var bytes = image.getPixelBytes();
        pixels = new byte[bytes.remaining()];
        bytes.get(pixels);
    }

    static void register(Identifier id, NativeImage image) {
        try (image) {
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ArmorTexture(image));
        }
    }

    @Override
    public TextureContents prepareState(ResourceManager resources, Identifier id) {
        var image = new NativeImage(width, height, false);
        image.getPixelBytes().put(pixels);
        return new TextureContents(image, null);
    }
}
