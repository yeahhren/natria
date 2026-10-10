package net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.InstanceGroup;

public class CuboidGeometry {
    public final int quadCount;
    public final float[] positions;
    public final float[] texCoords;
    public final float[] normals;
    public final int[] colors;
    public final float minX;
    public final float minY;
    public final float minZ;
    public final float maxX;
    public final float maxY;
    public final float maxZ;

    public CuboidModel cuboids;

    public int arenaVertex = -1;
    public int arenaGeneration = -1;
    public int frameStamp;
    public int frameCount;
    public int lastFrameCount;
    public InstanceGroup activeGroup;
    public int activeFlush = -1;

    public CuboidGeometry(int quadCount, float[] positions, float[] texCoords, float[] normals) {
        this(quadCount, positions, texCoords, normals, null);
    }

    public CuboidGeometry(int quadCount, float[] positions, float[] texCoords, float[] normals, int[] colors) {
        this.colors = colors;
        this.quadCount = quadCount;
        this.positions = positions;
        this.texCoords = texCoords;
        this.normals = normals;

        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        float maxZ = Float.NEGATIVE_INFINITY;

        for (int i = 0; i < positions.length; i += 3) {
            minX = Math.min(minX, positions[i]);
            minY = Math.min(minY, positions[i + 1]);
            minZ = Math.min(minZ, positions[i + 2]);
            maxX = Math.max(maxX, positions[i]);
            maxY = Math.max(maxY, positions[i + 1]);
            maxZ = Math.max(maxZ, positions[i + 2]);
        }

        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
    }
}
