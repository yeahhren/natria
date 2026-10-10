package net.caffeinemc.mods.sodium.client.render.immediate.text;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.resource.Identifier;
import org.lwjgl.system.MemoryUtil;

import java.util.ArrayList;
import java.util.List;

public class TextMesh {
    public final Identifier[] textures;
    public final int[] segmentStarts;
    public final int[] segmentCounts;
    public final float[] vertices;
    public final int[] colors;
    private final float[] advances;
    private final boolean shadow;
    public final float finalRed;
    public final float finalGreen;
    public final float finalBlue;
    public final float finalAlpha;
    public final Identifier finalTexture;
    public int width = -1;

    private TextMesh(Builder builder, float red, float green, float blue, float alpha) {
        int segments = builder.textures.size();
        this.textures = builder.textures.toArray(new Identifier[0]);
        this.segmentStarts = builder.starts.toIntArray();
        this.segmentCounts = builder.counts.toIntArray();
        this.vertices = builder.vertices.toFloatArray();
        this.colors = builder.colors.toIntArray();
        this.advances = builder.advances.toFloatArray();
        this.shadow = builder.shadow;
        this.finalRed = red;
        this.finalGreen = green;
        this.finalBlue = blue;
        this.finalAlpha = alpha;
        this.finalTexture = segments > 0 ? this.textures[segments - 1] : null;
    }

    public int result(float x) {
        if (this.shadow) {
            return Math.max((int) (x + 1.0F + this.advances[0]), (int) (x + this.advances[1]));
        }

        return (int) (x + this.advances[0]);
    }

    public static class Builder {
        private final float originX;
        private final float originY;
        private final boolean shadow;
        private final List<Identifier> textures = new ArrayList<>();
        private final IntArrayList starts = new IntArrayList();
        private final IntArrayList counts = new IntArrayList();
        private final FloatArrayList vertices = new FloatArrayList();
        private final IntArrayList colors = new IntArrayList();
        private final FloatArrayList advances = new FloatArrayList();
        private boolean invalid;

        public Builder(float originX, float originY, boolean shadow) {
            this.originX = originX;
            this.originY = originY;
            this.shadow = shadow;
        }

        public void invalidate() {
            this.invalid = true;
        }

        public void addAdvance(float advance) {
            this.advances.add(advance);
        }

        public void addSegment(Identifier texture, long address, int vertexCount) {
            this.textures.add(texture);
            this.starts.add(this.colors.size());
            this.counts.add(vertexCount);

            for (int i = 0; i < vertexCount; i++) {
                long vertex = address + i * 24L;

                this.vertices.add(MemoryUtil.memGetFloat(vertex) - this.originX);
                this.vertices.add(MemoryUtil.memGetFloat(vertex + 4) - this.originY);
                this.vertices.add(MemoryUtil.memGetFloat(vertex + 8));
                this.vertices.add(MemoryUtil.memGetFloat(vertex + 12));
                this.vertices.add(MemoryUtil.memGetFloat(vertex + 16));
                this.colors.add(MemoryUtil.memGetInt(vertex + 20));
            }
        }

        public TextMesh build(float red, float green, float blue, float alpha) {
            if (this.invalid || this.advances.size() != (this.shadow ? 2 : 1)) {
                return null;
            }

            return new TextMesh(this, red, green, blue, alpha);
        }
    }
}
