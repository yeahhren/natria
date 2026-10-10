package net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.chest;

import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.buffers.ChunkModelBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.DefaultMaterials;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.caffeinemc.mods.sodium.client.world.LevelSlice;
import net.minecraft.block.Block;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.render.model.Box;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.client.render.model.Polygon;
import net.minecraft.client.render.model.Vertex;
import net.minecraft.client.render.model.block.entity.ChestModel;
import net.minecraft.client.render.model.block.entity.LargeChestModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class ChestMeshBaker {
    private static final Material MATERIAL = DefaultMaterials.CUTOUT_MIPPED;

    private static final int STRIDE = 5;
    private static final int QUAD_SIZE = 4 * STRIDE + 3;

    private static final Vec3d LIGHT_0 = new Vec3d(0.2F, 1.0, -0.7F).normalize();
    private static final Vec3d LIGHT_1 = new Vec3d(-0.2F, 1.0, 0.7F).normalize();

    private static final boolean CHRISTMAS;

    static {
        Calendar calendar = Calendar.getInstance();
        CHRISTMAS = calendar.get(Calendar.MONTH) + 1 == 12 && calendar.get(Calendar.DAY_OF_MONTH) >= 24 && calendar.get(Calendar.DAY_OF_MONTH) <= 26;
    }

    private static class Templates {
        static final float[] SINGLE = build(new ChestModel());
        static final float[] LARGE = build(new LargeChestModel());
    }

    private final ChunkVertexEncoder.Vertex[] vertices = ChunkVertexEncoder.Vertex.uninitializedQuad();

    public boolean tryBake(LevelSlice slice, BlockState state, BlockEntity blockEntity, BlockPos pos, BlockPos modelOffset, ChunkBuildBuffers buffers) {
        if (blockEntity instanceof ChestBlockEntity chest) {
            return this.bakeChest(slice, state, chest, pos, modelOffset, buffers);
        } else if (blockEntity instanceof EnderChestBlockEntity enderChest) {
            return this.bakeEnderChest(slice, state, enderChest, pos, modelOffset, buffers);
        }

        return false;
    }

    private boolean bakeChest(LevelSlice slice, BlockState state, ChestBlockEntity chest, BlockPos pos, BlockPos modelOffset, ChunkBuildBuffers buffers) {
        Block block = state.getBlock();

        if (!(block instanceof ChestBlock chestBlock)) {
            return false;
        }

        int type = chestBlock.type;
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();

        if (isSameChest(slice, x, y, z - 1, type) || isSameChest(slice, x - 1, y, z, type)) {
            return true;
        }

        if (chest.animationProgress != 0.0F || chest.lastAnimationProgress != 0.0F) {
            return false;
        }

        int metadata = block.getMetadataFromState(state);

        if (metadata < 2 || metadata > 5) {
            return false;
        }

        boolean east = isSameChest(slice, x + 1, y, z, type);
        boolean south = isSameChest(slice, x, y, z + 1, type);
        boolean large = east || south;

        if ((east && modelOffset.getX() == 15) || (south && modelOffset.getZ() == 15)) {
            return false;
        }

        int texture = CHRISTMAS ? ChestSprites.CHRISTMAS : (type == 1 ? ChestSprites.TRAPPED : ChestSprites.NORMAL);
        PaddedSprite sprite = ChestSprites.get(texture, large);

        if (sprite == null) {
            return false;
        }

        float offsetX = 0.0F;
        float offsetZ = 0.0F;

        if (metadata == 2 && east) {
            offsetX = 1.0F;
        }

        if (metadata == 5 && south) {
            offsetZ = -1.0F;
        }

        this.emit(large ? Templates.LARGE : Templates.SINGLE, sprite, metadata, offsetX, offsetZ, slice.getLightColor(pos, 0), modelOffset, buffers);

        return true;
    }

    private boolean bakeEnderChest(LevelSlice slice, BlockState state, EnderChestBlockEntity chest, BlockPos pos, BlockPos modelOffset, ChunkBuildBuffers buffers) {
        if (chest.animationProgress != 0.0F || chest.lastAnimationProgress != 0.0F) {
            return false;
        }

        PaddedSprite sprite = ChestSprites.get(ChestSprites.ENDER, false);

        if (sprite == null) {
            return false;
        }

        int metadata = state.getBlock().getMetadataFromState(state);

        this.emit(Templates.SINGLE, sprite, metadata, 0.0F, 0.0F, slice.getLightColor(pos, 0), modelOffset, buffers);

        return true;
    }

    private static boolean isSameChest(LevelSlice slice, int x, int y, int z, int type) {
        Block block = slice.getBlockState(x, y, z).getBlock();

        return block instanceof ChestBlock chestBlock && chestBlock.type == type;
    }

    private void emit(float[] template, PaddedSprite sprite, int metadata, float offsetX, float offsetZ, int light, BlockPos modelOffset, ChunkBuildBuffers buffers) {
        float cos;
        float sin;

        switch (metadata) {
            case 2 -> {
                cos = -1.0F;
                sin = 0.0F;
            }
            case 4 -> {
                cos = 0.0F;
                sin = 1.0F;
            }
            case 5 -> {
                cos = 0.0F;
                sin = -1.0F;
            }
            default -> {
                cos = 1.0F;
                sin = 0.0F;
            }
        }

        float originX = modelOffset.getX();
        float originY = modelOffset.getY();
        float originZ = modelOffset.getZ();

        ChunkModelBuilder builder = buffers.get(MATERIAL);
        ChunkVertexEncoder.Vertex[] vertices = this.vertices;
        int materialBits = MATERIAL.bits();

        for (int quad = 0; quad < template.length; quad += QUAD_SIZE) {
            int normalIndex = quad + 4 * STRIDE;
            float modelNormalX = template[normalIndex];
            float modelNormalY = template[normalIndex + 1];
            float modelNormalZ = template[normalIndex + 2];

            float normalX = cos * modelNormalX + sin * modelNormalZ;
            float normalY = -modelNormalY;
            float normalZ = -(-sin * modelNormalX + cos * modelNormalZ);

            int color = shade(normalX, normalY, normalZ);

            for (int i = 0; i < 4; i++) {
                int index = quad + i * STRIDE;
                float px = template[index] - 0.5F;
                float py = template[index + 1] - 0.5F;
                float pz = template[index + 2] - 0.5F;

                float rx = cos * px + sin * pz + offsetX + 0.5F;
                float ry = py + 0.5F;
                float rz = -sin * px + cos * pz + offsetZ + 0.5F;

                ChunkVertexEncoder.Vertex vertex = vertices[i];
                vertex.x = originX + rx;
                vertex.y = originY + 1.0F - ry;
                vertex.z = originZ + 1.0F - rz;
                vertex.color = color;
                vertex.ao = 1.0F;
                vertex.u = sprite.getContentU(template[index + 3]);
                vertex.v = sprite.getContentV(template[index + 4]);
                vertex.light = light;
            }

            builder.getVertexBuffer(facing(normalX, normalY, normalZ)).push(vertices, materialBits);
        }

        builder.addSprite(sprite);
    }

    private static ModelQuadFacing facing(float x, float y, float z) {
        if (x > 0.999F) {
            return ModelQuadFacing.POS_X;
        } else if (x < -0.999F) {
            return ModelQuadFacing.NEG_X;
        } else if (y > 0.999F) {
            return ModelQuadFacing.POS_Y;
        } else if (y < -0.999F) {
            return ModelQuadFacing.NEG_Y;
        } else if (z > 0.999F) {
            return ModelQuadFacing.POS_Z;
        } else if (z < -0.999F) {
            return ModelQuadFacing.NEG_Z;
        }

        return ModelQuadFacing.UNASSIGNED;
    }

    private static int shade(float x, float y, float z) {
        double light = 0.4
                + 0.6 * Math.max(0.0, x * LIGHT_0.x + y * LIGHT_0.y + z * LIGHT_0.z)
                + 0.6 * Math.max(0.0, x * LIGHT_1.x + y * LIGHT_1.y + z * LIGHT_1.z);

        int value = (int) Math.round(Math.min(1.0, light) * 255.0);

        return 0xFF000000 | (value << 16) | (value << 8) | value;
    }

    private static float[] build(ChestModel model) {
        List<float[]> quads = new ArrayList<>();

        addPart(quads, model.lid);
        addPart(quads, model.lock);
        addPart(quads, model.base);

        float[] data = new float[quads.size() * QUAD_SIZE];

        for (int i = 0; i < quads.size(); i++) {
            System.arraycopy(quads.get(i), 0, data, i * QUAD_SIZE, QUAD_SIZE);
        }

        return data;
    }

    private static void addPart(List<float[]> quads, ModelPart part) {
        for (Box box : part.boxes) {
            for (Polygon polygon : box.faces) {
                Vertex[] corners = polygon.vertices;
                Vec3d edge = corners[1].pos.subtractFrom(corners[0].pos);
                Vec3d other = corners[1].pos.subtractFrom(corners[2].pos);
                Vec3d normal = other.cross(edge).normalize();

                float[] quad = new float[QUAD_SIZE];

                for (int i = 0; i < 4; i++) {
                    Vertex vertex = corners[i];
                    int index = i * STRIDE;

                    quad[index] = (float) ((part.x + vertex.pos.x) * 0.0625F);
                    quad[index + 1] = (float) ((part.y + vertex.pos.y) * 0.0625F);
                    quad[index + 2] = (float) ((part.z + vertex.pos.z) * 0.0625F);
                    quad[index + 3] = vertex.u;
                    quad[index + 4] = vertex.v;
                }

                quad[4 * STRIDE] = (float) normal.x;
                quad[4 * STRIDE + 1] = (float) normal.y;
                quad[4 * STRIDE + 2] = (float) normal.z;

                quads.add(quad);
            }
        }
    }
}
