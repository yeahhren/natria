package net.caffeinemc.mods.sodium.client.render.viewport;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;

public class Camera {
    private final Vec3d position;
    private final Vec3d renderOrigin;
    private final float xRot;
    private final float yRot;

    public Camera(Vec3d position, Vec3d renderOrigin, float xRot, float yRot) {
        this.position = position;
        this.renderOrigin = renderOrigin;
        this.xRot = xRot;
        this.yRot = yRot;
    }

    public static Camera of(Entity entity, float tickDelta) {
        double x = entity.prevX + (entity.x - entity.prevX) * tickDelta;
        double y = entity.prevY + (entity.y - entity.prevY) * tickDelta;
        double z = entity.prevZ + (entity.z - entity.prevZ) * tickDelta;

        float pitch = entity.lastPitch + (entity.pitch - entity.lastPitch) * tickDelta;
        float yaw = entity.lastYaw + (entity.yaw - entity.lastYaw) * tickDelta;

        return new Camera(new Vec3d(x, y + entity.getEyeHeight(), z), new Vec3d(x, y, z), pitch, yaw);
    }

    public Vec3d position() {
        return this.position;
    }

    public Vec3d renderOrigin() {
        return this.renderOrigin;
    }

    public float xRot() {
        return this.xRot;
    }

    public float yRot() {
        return this.yRot;
    }
}
