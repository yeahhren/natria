package net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.chest;

import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.resource.metadata.AnimationMetadata;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;

public class PaddedSprite extends TextureAtlasSprite {
    private float contentWidth = 1.0F;
    private float contentHeight = 1.0F;

    public PaddedSprite(String name) {
        super(name);
    }

    @Override
    public void load(BufferedImage[] images, AnimationMetadata animation) throws IOException {
        BufferedImage source = images[0];
        int width = source.getWidth();
        int height = source.getHeight();
        int size = Math.max(width, height);
        int minimum = 1 << (images.length - 1);

        if (Integer.bitCount(width) != 1 || Integer.bitCount(height) != 1 || size < minimum || Math.min(width, height) * 2 < size) {
            throw new RuntimeException("Unsupported block entity texture size " + width + "x" + height);
        }

        BufferedImage padded = source;

        if (width != height) {
            padded = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = padded.createGraphics();
            graphics.drawImage(source, 0, 0, null);
            graphics.dispose();
        }

        BufferedImage[] levels = new BufferedImage[images.length];
        levels[0] = padded;

        super.load(levels, null);

        this.contentWidth = width / (float) size;
        this.contentHeight = height / (float) size;
    }

    public float getContentU(float u) {
        return this.getU(u * this.contentWidth * 16.0F);
    }

    public float getContentV(float v) {
        return this.getV(v * this.contentHeight * 16.0F);
    }
}
