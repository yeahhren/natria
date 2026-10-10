package net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid;

import net.minecraft.client.render.model.Box;
import net.minecraft.client.render.model.Polygon;
import net.minecraft.client.render.model.Vertex;

import java.util.List;

public class CuboidModel {
    public static final int VERTICES = 24;
    public static final int FLOATS = 12;

    public static final int[][] CORNERS = {
            {
                    1, 0, 1, 1, 0, 0, 1, 1, 0, 1, 1, 1, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0,
                    1, 0, 1, 0, 0, 1, 0, 0, 0, 1, 0, 0, 1, 1, 0, 0, 1, 0, 0, 1, 1, 1, 1, 1,
                    1, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1
            },
            {
                    0, 1, 1, 0, 1, 0, 0, 0, 0, 0, 0, 1, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1, 0, 0,
                    0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1, 0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 1, 0,
                    0, 1, 0, 1, 1, 0, 1, 0, 0, 0, 0, 0, 1, 1, 1, 0, 1, 1, 0, 0, 1, 1, 0, 1
            }
    };

    public static final int[][] U_COEFFICIENTS = {
            {
                    1, 0, 2, 1, 0, 1, 1, 0, 1, 1, 0, 2, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 1,
                    1, 0, 1, 0, 0, 1, 0, 0, 1, 1, 0, 1, 2, 0, 1, 1, 0, 1, 1, 0, 1, 2, 0, 1,
                    1, 0, 1, 0, 0, 1, 0, 0, 1, 1, 0, 1, 2, 0, 2, 1, 0, 2, 1, 0, 2, 2, 0, 2
            },
            {
                    1, 0, 2, 1, 0, 1, 1, 0, 1, 1, 0, 2, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 1,
                    1, 0, 1, 0, 0, 1, 0, 0, 1, 1, 0, 1, 2, 0, 1, 1, 0, 1, 1, 0, 1, 2, 0, 1,
                    1, 0, 1, 0, 0, 1, 0, 0, 1, 1, 0, 1, 2, 0, 2, 1, 0, 2, 1, 0, 2, 2, 0, 2
            }
    };

    public static final int[][] V_COEFFICIENTS = {
            {
                    0, 0, 1, 0, 0, 1, 0, 1, 1, 0, 1, 1, 0, 0, 1, 0, 0, 1, 0, 1, 1, 0, 1, 1,
                    0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0,
                    0, 0, 1, 0, 0, 1, 0, 1, 1, 0, 1, 1, 0, 0, 1, 0, 0, 1, 0, 1, 1, 0, 1, 1
            },
            {
                    0, 1, 1, 0, 1, 1, 0, 0, 1, 0, 0, 1, 0, 1, 1, 0, 1, 1, 0, 0, 1, 0, 0, 1,
                    0, 0, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 1,
                    0, 1, 1, 0, 1, 1, 0, 0, 1, 0, 0, 1, 0, 1, 1, 0, 1, 1, 0, 0, 1, 0, 0, 1
            }
    };

    public static final int[][] NORMALS = {
            {
                    1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, -1, 0, 0, -1, 0, 0, -1, 0, 0, -1, 0, 0,
                    0, -1, 0, 0, -1, 0, 0, -1, 0, 0, -1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0,
                    0, 0, -1, 0, 0, -1, 0, 0, -1, 0, 0, -1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 1
            },
            {
                    -1, 0, 0, -1, 0, 0, -1, 0, 0, -1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0,
                    0, -1, 0, 0, -1, 0, 0, -1, 0, 0, -1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0,
                    0, 0, -1, 0, 0, -1, 0, 0, -1, 0, 0, -1, 0, 0, 1, 0, 0, 1, 0, 0, 1, 0, 0, 1
            }
    };

    private static final float POSITION_EPSILON = 1.0E-4F;
    private static final float TEXTURE_EPSILON = 1.0E-5F;

    public final int count;
    public final float[] data;
    public final float inverseWidth;
    public final float inverseHeight;

    private CuboidModel(int count, float[] data, float inverseWidth, float inverseHeight) {
        this.count = count;
        this.data = data;
        this.inverseWidth = inverseWidth;
        this.inverseHeight = inverseHeight;
    }

    public static CuboidModel bake(List<Box> boxes, float scale, float textureWidth, float textureHeight) {
        if (boxes.isEmpty() || textureWidth <= 0.0F || textureHeight <= 0.0F) {
            return null;
        }

        float[] data = new float[boxes.size() * FLOATS];

        for (int i = 0; i < boxes.size(); i++) {
            if (!bakeBox(boxes.get(i), scale, textureWidth, textureHeight, data, i * FLOATS)) {
                return null;
            }
        }

        return new CuboidModel(boxes.size(), data, 1.0F / textureWidth, 1.0F / textureHeight);
    }

    private static boolean bakeBox(Box box, float scale, float textureWidth, float textureHeight, float[] data, int offset) {
        Polygon[] faces = box.faces;

        if (faces == null || faces.length != 6) {
            return false;
        }

        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        float minU = Float.POSITIVE_INFINITY, minV = Float.POSITIVE_INFINITY;

        for (Polygon face : faces) {
            if (face == null || face.vertices == null || face.vertices.length != 4 || face.vertexCount != 4) {
                return false;
            }

            for (Vertex vertex : face.vertices) {
                float x = (float) vertex.pos.x;
                float y = (float) vertex.pos.y;
                float z = (float) vertex.pos.z;

                minX = Math.min(minX, x);
                minY = Math.min(minY, y);
                minZ = Math.min(minZ, z);
                maxX = Math.max(maxX, x);
                maxY = Math.max(maxY, y);
                maxZ = Math.max(maxZ, z);
                minU = Math.min(minU, vertex.u);
                minV = Math.min(minV, vertex.v);
            }
        }

        float sizeX = Math.round(box.maxX - box.minX);
        float sizeY = Math.round(box.maxY - box.minY);
        float sizeZ = Math.round(box.maxZ - box.minZ);

        if (Math.abs(box.maxX - box.minX - sizeX) > POSITION_EPSILON || Math.abs(box.maxY - box.minY - sizeY) > POSITION_EPSILON
                || Math.abs(box.maxZ - box.minZ - sizeZ) > POSITION_EPSILON) {
            return false;
        }

        float u = Math.round(minU * textureWidth);
        float v = Math.round(minV * textureHeight);
        float[] min = { minX, minY, minZ };
        float[] max = { maxX, maxY, maxZ };
        float[] size = { sizeX, sizeY, sizeZ };

        int mirror;

        if (matches(faces, 0, min, max, size, u, v, textureWidth, textureHeight)) {
            mirror = 0;
        } else if (matches(faces, 1, min, max, size, u, v, textureWidth, textureHeight)) {
            mirror = 1;
        } else {
            return false;
        }

        data[offset] = minX * scale;
        data[offset + 1] = minY * scale;
        data[offset + 2] = minZ * scale;
        data[offset + 3] = maxX * scale;
        data[offset + 4] = maxY * scale;
        data[offset + 5] = maxZ * scale;
        data[offset + 6] = sizeX;
        data[offset + 7] = sizeY;
        data[offset + 8] = sizeZ;
        data[offset + 9] = u;
        data[offset + 10] = v;
        data[offset + 11] = mirror;

        return true;
    }

    private static boolean matches(Polygon[] faces, int mirror, float[] min, float[] max, float[] size, float u, float v,
                                   float textureWidth, float textureHeight) {
        int[] corners = CORNERS[mirror];
        int[] coefficientsU = U_COEFFICIENTS[mirror];
        int[] coefficientsV = V_COEFFICIENTS[mirror];

        for (int face = 0; face < 6; face++) {
            Vertex[] vertices = faces[face].vertices;

            for (int corner = 0; corner < 4; corner++) {
                Vertex vertex = vertices[corner];
                int index = (face * 4 + corner) * 3;

                if (!near(vertex.pos.x, corners[index] == 1 ? max[0] : min[0])
                        || !near(vertex.pos.y, corners[index + 1] == 1 ? max[1] : min[1])
                        || !near(vertex.pos.z, corners[index + 2] == 1 ? max[2] : min[2])) {
                    return false;
                }

                float expectedU = (u + coefficientsU[index] * size[0] + coefficientsU[index + 1] * size[1] + coefficientsU[index + 2] * size[2]) / textureWidth;
                float expectedV = (v + coefficientsV[index] * size[0] + coefficientsV[index + 1] * size[1] + coefficientsV[index + 2] * size[2]) / textureHeight;

                if (Math.abs(vertex.u - expectedU) > TEXTURE_EPSILON || Math.abs(vertex.v - expectedV) > TEXTURE_EPSILON) {
                    return false;
                }
            }
        }

        return true;
    }

    private static boolean near(double value, float expected) {
        return Math.abs(value - expected) <= POSITION_EPSILON * Math.max(1.0F, Math.abs(expected));
    }
}
