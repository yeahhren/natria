package net.caffeinemc.mods.sodium.client.render.entity;

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.living.LivingEntity;
import net.minecraft.entity.living.mob.MobEntity;
import net.minecraft.entity.living.mob.monster.GuardianEntity;
import net.minecraft.entity.living.mob.monster.boss.Boss;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.util.math.Box;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

// Really simply query based occlusion culling
// It sucks, but it's probably the best way
public class EntityOcclusion {
    private static final double MARGIN = 0.5;
    private static final double EYE_MARGIN = 1.0;
    private static final double MAX_VOLUME = 64.0 * 64.0 * 64.0;
    private static final int EXPIRY_FRAMES = 240;
    private static final int BOX_FLOATS = 24 * 3;

    private static final Reference2ObjectOpenHashMap<Entity, Query> QUERIES = new Reference2ObjectOpenHashMap<>();
    private static final List<Query> ISSUE = new ArrayList<>();

    private static FloatBuffer vertices = MemoryUtil.memAllocFloat(BOX_FLOATS * 64);
    private static long frame;
    private static boolean enabled;

    public static void beginFrame() {
        frame++;
        ISSUE.clear();
        enabled = SodiumClientMod.options().performance.entityOcclusionCulling && GL.getCapabilities().OpenGL15;

        if (!enabled && !QUERIES.isEmpty()) {
            clear();
        }

        if ((frame & 63) == 0) {
            expire();
        }
    }

    public static boolean isOccluded(Entity entity, double cameraX, double cameraY, double cameraZ) {
        if (!enabled || !isCullable(entity)) {
            return false;
        }

        Box box = entity.getShape();
        double motion = Math.max(Math.max(Math.abs(entity.x - entity.prevX), Math.abs(entity.x - entity.lastX)),
                Math.max(Math.max(Math.abs(entity.y - entity.prevY), Math.abs(entity.y - entity.lastY)),
                        Math.max(Math.abs(entity.z - entity.prevZ), Math.abs(entity.z - entity.lastZ))));
        double expand = MARGIN + motion;

        double minX = box.minX - expand - cameraX;
        double minY = box.minY - expand - cameraY;
        double minZ = box.minZ - expand - cameraZ;
        double maxX = box.maxX + expand - cameraX;
        double maxY = box.maxY + expand - cameraY;
        double maxZ = box.maxZ + expand - cameraZ;

        if ((maxX - minX) * (maxY - minY) * (maxZ - minZ) > MAX_VOLUME) {
            return false;
        }

        if (minX < EYE_MARGIN && maxX > -EYE_MARGIN && minY < 2.0 + EYE_MARGIN && maxY > -EYE_MARGIN && minZ < EYE_MARGIN && maxZ > -EYE_MARGIN) {
            forget(entity);
            return false;
        }

        Query query = QUERIES.computeIfAbsent(entity, k -> new Query());

        query.lastSeen = frame;
        poll(query);

        if (!query.pending && !query.queued) {
            query.minX = (float) minX;
            query.minY = (float) minY;
            query.minZ = (float) minZ;
            query.maxX = (float) maxX;
            query.maxY = (float) maxY;
            query.maxZ = (float) maxZ;
            query.queued = true;
            ISSUE.add(query);
        }

        return query.occluded;
    }

    public static void issueQueries() {
        if (!enabled || ISSUE.isEmpty()) {
            ISSUE.clear();
            return;
        }

        int count = ISSUE.size();

        if (vertices.capacity() < count * BOX_FLOATS) {
            MemoryUtil.memFree(vertices);
            vertices = MemoryUtil.memAllocFloat(Math.max(count, vertices.capacity() / BOX_FLOATS * 2) * BOX_FLOATS);
        }

        FloatBuffer buffer = vertices;
        buffer.clear();

        for (Query query : ISSUE) {
            putBox(buffer, query);
        }

        buffer.flip();

        boolean colorR = GlStateManager.COLOR_MASK.r;
        boolean colorG = GlStateManager.COLOR_MASK.g;
        boolean colorB = GlStateManager.COLOR_MASK.b;
        boolean colorA = GlStateManager.COLOR_MASK.a;
        boolean depthMask = GlStateManager.DEPTH.mask;
        boolean depthTest = GlStateManager.DEPTH.state.enabled;
        int depthFunc = GlStateManager.DEPTH.func;
        boolean cull = GlStateManager.CULL.state.enabled;
        boolean texture = GlStateManager.TEXTURES[GlStateManager.texture].state.enabled;
        boolean alpha = GlStateManager.ALPHA_TEST.state.enabled;
        boolean fog = GlStateManager.FOG.state.enabled;
        boolean lighting = GlStateManager.LIGHTING.enabled;

        GlStateManager.colorMask(false, false, false, false);
        GlStateManager.depthMask(false);
        GlStateManager.enableDepthTest();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.disableCull();
        GlStateManager.disableTexture();
        GlStateManager.disableAlphaTest();
        GlStateManager.disableFog();
        GlStateManager.disableLighting();

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        GL11.glVertexPointer(3, GL11.GL_FLOAT, 0, buffer);

        for (int i = 0; i < count; i++) {
            Query query = ISSUE.get(i);

            if (query.id == 0) {
                query.id = GL15.glGenQueries();
            }

            GL15.glBeginQuery(GL15.GL_SAMPLES_PASSED, query.id);
            GL11.glDrawArrays(GL11.GL_QUADS, i * 24, 24);
            GL15.glEndQuery(GL15.GL_SAMPLES_PASSED);

            query.queued = false;
            query.pending = true;
        }

        GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);

        GlStateManager.colorMask(colorR, colorG, colorB, colorA);
        GlStateManager.depthMask(depthMask);
        GlStateManager.depthFunc(depthFunc);

        if (!depthTest) {
            GlStateManager.disableDepthTest();
        }

        if (cull) {
            GlStateManager.enableCull();
        }

        if (texture) {
            GlStateManager.enableTexture();
        }

        if (alpha) {
            GlStateManager.enableAlphaTest();
        }

        if (fog) {
            GlStateManager.enableFog();
        }

        if (lighting) {
            GlStateManager.enableLighting();
        }

        ISSUE.clear();
    }

    private static boolean isCullable(Entity entity) {
        if (entity instanceof LivingEntity) {
            if (entity instanceof PlayerEntity || entity instanceof Boss || entity instanceof GuardianEntity || entity.hasCustomName()) {
                return false;
            }

            return !(entity instanceof MobEntity mob) || !mob.isLeashed();
        }

        return entity instanceof ItemEntity || entity instanceof ExperienceOrbEntity;
    }

    private static void poll(Query query) {
        if (!query.pending) {
            return;
        }

        if (GL15.glGetQueryObjecti(query.id, GL15.GL_QUERY_RESULT_AVAILABLE) == GL11.GL_FALSE) {
            return;
        }

        query.occluded = GL15.glGetQueryObjecti(query.id, GL15.GL_QUERY_RESULT) == 0;
        query.pending = false;
    }

    private static void putBox(FloatBuffer buffer, Query query) {
        float x0 = query.minX, y0 = query.minY, z0 = query.minZ;
        float x1 = query.maxX, y1 = query.maxY, z1 = query.maxZ;

        quad(buffer, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        quad(buffer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
        quad(buffer, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        quad(buffer, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        quad(buffer, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        quad(buffer, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
    }

    private static void quad(FloatBuffer buffer, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        buffer.put(ax).put(ay).put(az).put(bx).put(by).put(bz).put(cx).put(cy).put(cz).put(dx).put(dy).put(dz);
    }

    private static void forget(Entity entity) {
        Query query = QUERIES.remove(entity);

        if (query != null && query.id != 0) {
            GL15.glDeleteQueries(query.id);
        }

        if (query != null) {
            ISSUE.remove(query);
        }
    }

    private static void expire() {
        Iterator<Query> iterator = QUERIES.values().iterator();

        while (iterator.hasNext()) {
            Query query = iterator.next();

            if (frame - query.lastSeen > EXPIRY_FRAMES) {
                if (query.id != 0) {
                    GL15.glDeleteQueries(query.id);
                }

                iterator.remove();
            }
        }
    }

    public static void clear() {
        for (Query query : QUERIES.values()) {
            if (query.id != 0) {
                GL15.glDeleteQueries(query.id);
            }
        }

        QUERIES.clear();
        ISSUE.clear();
    }

    private static class Query {
        int id;
        boolean pending;
        boolean queued;
        boolean occluded;
        long lastSeen;
        float minX, minY, minZ, maxX, maxY, maxZ;
    }
}
