package net.caffeinemc.mods.sodium.client.render.immediate;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.resource.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;

public class CloudRenderer {
    private static final Identifier CLOUDS_LOCATION = new Identifier("textures/environment/clouds.png");
    private static final float EPSILON = 9.765625E-4F;
    private static final float FANCY_UV_SCALE = 0.00390625F;
    private static final float FAST_UV_SCALE = 4.8828125E-4F;
    private static final int STRIDE = 20;

    private static final int GROUP_BOTTOM = 0;
    private static final int GROUP_TOP = 1;
    private static final int GROUP_SIDE_X = 2;
    private static final int GROUP_SIDE_Z = 3;
    private static final float[] GROUP_SHADE = { 0.7F, 1.0F, 0.9F, 0.8F };

    private int fancyBuffer;
    private final int[] groupFirst = new int[4];
    private final int[] groupCount = new int[4];

    private int fastBuffer;
    private int fastCount;

    public void render(Minecraft minecraft, ClientWorld world, int ticks, float tickDelta, int anaglyphRenderPass, boolean fancy) {
        Entity camera = minecraft.getCamera();
        float cameraY = (float) (camera.prevY + (camera.y - camera.prevY) * tickDelta);
        double time = ticks + tickDelta;
        double cameraX = camera.lastX + (camera.x - camera.lastX) * tickDelta;
        double cameraZ = camera.lastZ + (camera.z - camera.lastZ) * tickDelta;

        Vec3d cloudColor = world.getCloudColor(tickDelta);
        float red = (float) cloudColor.x;
        float green = (float) cloudColor.y;
        float blue = (float) cloudColor.z;

        if (anaglyphRenderPass != 2) {
            float anaglyphRed = (red * 30.0F + green * 59.0F + blue * 11.0F) / 100.0F;
            float anaglyphGreen = (red * 30.0F + green * 70.0F) / 100.0F;
            float anaglyphBlue = (red * 30.0F + blue * 70.0F) / 100.0F;
            red = anaglyphRed;
            green = anaglyphGreen;
            blue = anaglyphBlue;
        }

        GlStateManager.disableCull();
        minecraft.getTextureManager().bind(CLOUDS_LOCATION);
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

        if (fancy) {
            this.renderFancy(world, cameraY, time, cameraX, cameraZ, red, green, blue, anaglyphRenderPass);
        } else {
            this.renderFast(world, cameraY, time, cameraX, cameraZ, red, green, blue);
        }

        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
    }

    private void renderFancy(ClientWorld world, float cameraY, double time, double cameraX, double cameraZ, float red, float green, float blue, int anaglyphRenderPass) {
        if (this.fancyBuffer == 0) {
            this.buildFancy();
        }

        double offsetX = (cameraX + time * 0.03F) / 12.0;
        double offsetZ = cameraZ / 12.0 + 0.33F;
        float height = world.dimension.getCloudHeight() - cameraY + 0.33F;
        offsetX -= MathHelper.floor(offsetX / 2048.0) * 2048;
        offsetZ -= MathHelper.floor(offsetZ / 2048.0) * 2048;

        float textureU = MathHelper.floor(offsetX) * FANCY_UV_SCALE;
        float textureV = MathHelper.floor(offsetZ) * FANCY_UV_SCALE;
        float fractionX = (float) (offsetX - MathHelper.floor(offsetX));
        float fractionZ = (float) (offsetZ - MathHelper.floor(offsetZ));

        GlStateManager.scalef(12.0F, 1.0F, 12.0F);
        GlStateManager.translatef(-fractionX, height, -fractionZ);

        this.beginDraw(this.fancyBuffer, textureU, textureV);

        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0) {
                GlStateManager.colorMask(false, false, false, false);
            } else {
                switch (anaglyphRenderPass) {
                    case 0 -> GlStateManager.colorMask(false, true, true, true);
                    case 1 -> GlStateManager.colorMask(true, false, false, true);
                    case 2 -> GlStateManager.colorMask(true, true, true, true);
                    default -> {
                    }
                }
            }

            for (int group = 0; group < 4; group++) {
                if (group == GROUP_BOTTOM && !(height > -5.0F)) {
                    continue;
                }

                if (group == GROUP_TOP && !(height <= 5.0F)) {
                    continue;
                }

                float shade = GROUP_SHADE[group];
                GlStateManager.color4f(red * shade, green * shade, blue * shade, 0.8F);
                QuadRenderer.drawQuads(this.groupFirst[group], this.groupCount[group]);
            }
        }

        this.endDraw();
    }

    private void renderFast(ClientWorld world, float cameraY, double time, double cameraX, double cameraZ, float red, float green, float blue) {
        if (this.fastBuffer == 0) {
            this.buildFast();
        }

        double offsetX = cameraX + time * 0.03F;
        double offsetZ = cameraZ;
        offsetX -= MathHelper.floor(offsetX / 2048.0) * 2048;
        offsetZ -= MathHelper.floor(offsetZ / 2048.0) * 2048;

        float height = world.dimension.getCloudHeight() - cameraY + 0.33F;

        GlStateManager.translatef(0.0F, height, 0.0F);

        this.beginDraw(this.fastBuffer, (float) (offsetX * FAST_UV_SCALE), (float) (offsetZ * FAST_UV_SCALE));
        GlStateManager.color4f(red, green, blue, 0.8F);
        QuadRenderer.drawQuads(0, this.fastCount);
        this.endDraw();
    }

    private void beginDraw(int buffer, float textureU, float textureV) {
        GlStateManager.matrixMode(GL11.GL_TEXTURE);
        GlStateManager.pushMatrix();
        GlStateManager.translatef(textureU, textureV, 0.0F);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, buffer);
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0L);
        GL11.glTexCoordPointer(2, GL11.GL_FLOAT, STRIDE, 12L);
    }

    private void endDraw() {
        GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);

        GlStateManager.matrixMode(GL11.GL_TEXTURE);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
    }

    private void buildFancy() {
        FloatArrayList[] groups = new FloatArrayList[4];

        for (int i = 0; i < 4; i++) {
            groups[i] = new FloatArrayList();
        }

        for (int cellX = -3; cellX <= 4; cellX++) {
            for (int cellZ = -3; cellZ <= 4; cellZ++) {
                float x = cellX * 8;
                float z = cellZ * 8;

                FloatArrayList bottom = groups[GROUP_BOTTOM];
                vertex(bottom, x, 0.0F, z + 8.0F, x, z + 8.0F);
                vertex(bottom, x + 8.0F, 0.0F, z + 8.0F, x + 8.0F, z + 8.0F);
                vertex(bottom, x + 8.0F, 0.0F, z, x + 8.0F, z);
                vertex(bottom, x, 0.0F, z, x, z);

                FloatArrayList top = groups[GROUP_TOP];
                float topY = 4.0F - EPSILON;
                vertex(top, x, topY, z + 8.0F, x, z + 8.0F);
                vertex(top, x + 8.0F, topY, z + 8.0F, x + 8.0F, z + 8.0F);
                vertex(top, x + 8.0F, topY, z, x + 8.0F, z);
                vertex(top, x, topY, z, x, z);

                FloatArrayList sideX = groups[GROUP_SIDE_X];

                if (cellX > -1) {
                    for (int i = 0; i < 8; i++) {
                        float px = x + i;
                        float u = x + i + 0.5F;
                        vertex(sideX, px, 0.0F, z + 8.0F, u, z + 8.0F);
                        vertex(sideX, px, 4.0F, z + 8.0F, u, z + 8.0F);
                        vertex(sideX, px, 4.0F, z, u, z);
                        vertex(sideX, px, 0.0F, z, u, z);
                    }
                }

                if (cellX <= 1) {
                    for (int i = 0; i < 8; i++) {
                        float px = x + i + 1.0F - EPSILON;
                        float u = x + i + 0.5F;
                        vertex(sideX, px, 0.0F, z + 8.0F, u, z + 8.0F);
                        vertex(sideX, px, 4.0F, z + 8.0F, u, z + 8.0F);
                        vertex(sideX, px, 4.0F, z, u, z);
                        vertex(sideX, px, 0.0F, z, u, z);
                    }
                }

                FloatArrayList sideZ = groups[GROUP_SIDE_Z];

                if (cellZ > -1) {
                    for (int i = 0; i < 8; i++) {
                        float pz = z + i;
                        float v = z + i + 0.5F;
                        vertex(sideZ, x, 4.0F, pz, x, v);
                        vertex(sideZ, x + 8.0F, 4.0F, pz, x + 8.0F, v);
                        vertex(sideZ, x + 8.0F, 0.0F, pz, x + 8.0F, v);
                        vertex(sideZ, x, 0.0F, pz, x, v);
                    }
                }

                if (cellZ <= 1) {
                    for (int i = 0; i < 8; i++) {
                        float pz = z + i + 1.0F - EPSILON;
                        float v = z + i + 0.5F;
                        vertex(sideZ, x, 4.0F, pz, x, v);
                        vertex(sideZ, x + 8.0F, 4.0F, pz, x + 8.0F, v);
                        vertex(sideZ, x + 8.0F, 0.0F, pz, x + 8.0F, v);
                        vertex(sideZ, x, 0.0F, pz, x, v);
                    }
                }
            }
        }

        FloatArrayList data = new FloatArrayList();
        int first = 0;

        for (int group = 0; group < 4; group++) {
            int count = groups[group].size() / 5;
            this.groupFirst[group] = first;
            this.groupCount[group] = count;
            first += count;

            FloatArrayList values = groups[group];

            for (int i = 0; i < values.size(); i += 5) {
                data.add(values.getFloat(i));
                data.add(values.getFloat(i + 1));
                data.add(values.getFloat(i + 2));
                data.add(values.getFloat(i + 3) * FANCY_UV_SCALE);
                data.add(values.getFloat(i + 4) * FANCY_UV_SCALE);
            }
        }

        this.fancyBuffer = upload(data);
    }

    private void buildFast() {
        FloatArrayList data = new FloatArrayList();

        for (int x = -256; x < 256; x += 32) {
            for (int z = -256; z < 256; z += 32) {
                fastVertex(data, x, z + 32);
                fastVertex(data, x + 32, z + 32);
                fastVertex(data, x + 32, z);
                fastVertex(data, x, z);
            }
        }

        this.fastCount = data.size() / 5;
        this.fastBuffer = upload(data);
    }

    private static void vertex(FloatArrayList data, float x, float y, float z, float u, float v) {
        data.add(x);
        data.add(y);
        data.add(z);
        data.add(u);
        data.add(v);
    }

    private static void fastVertex(FloatArrayList data, float x, float z) {
        data.add(x);
        data.add(0.0F);
        data.add(z);
        data.add(x * FAST_UV_SCALE);
        data.add(z * FAST_UV_SCALE);
    }

    private static int upload(FloatArrayList data) {
        FloatBuffer buffer = MemoryUtil.memAllocFloat(data.size());

        try {
            buffer.put(data.elements(), 0, data.size()).flip();

            int handle = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, handle);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buffer, GL15.GL_STATIC_DRAW);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);

            return handle;
        } finally {
            MemoryUtil.memFree(buffer);
        }
    }

    public void destroy() {
        if (this.fancyBuffer != 0) {
            GL15.glDeleteBuffers(this.fancyBuffer);
            this.fancyBuffer = 0;
        }

        if (this.fastBuffer != 0) {
            GL15.glDeleteBuffers(this.fastBuffer);
            this.fastBuffer = 0;
        }
    }
}
