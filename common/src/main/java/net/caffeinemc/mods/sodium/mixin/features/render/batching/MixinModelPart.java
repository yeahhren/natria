package net.caffeinemc.mods.sodium.mixin.features.render.batching;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidModel;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidGeometry;
import net.minecraft.client.render.model.Box;
import net.minecraft.client.render.model.ModelPart;
import net.minecraft.client.render.model.Polygon;
import net.minecraft.client.render.model.Vertex;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ModelPart.class)
public class MixinModelPart {
    @Shadow
    public List<Box> boxes;

    @Shadow
    public float textureWidth;

    @Shadow
    public float textureHeight;

    @Unique
    private CuboidGeometry sodium$geometry;

    @Inject(method = "compile", at = @At("HEAD"))
    private void beginCompile(float scale, CallbackInfo ci) {
        Capturer.pushBypass();
    }

    @Inject(method = "compile", at = @At("RETURN"))
    private void endCompile(float scale, CallbackInfo ci) {
        Capturer.popBypass();
        this.sodium$geometry = sodium$bake(this.boxes, scale);
        this.sodium$geometry.cuboids = CuboidModel.bake(this.boxes, scale, this.textureWidth, this.textureHeight);
    }

    @WrapWithCondition(method = { "render", "renderForceTransform" }, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/platform/GlStateManager;callList(I)V"))
    private boolean captureGeometry(int list) {
        CuboidGeometry geometry = this.sodium$geometry;

        return geometry == null || !Capturer.tryModelPart(geometry);
    }

    @Unique
    private static CuboidGeometry sodium$bake(List<Box> boxes, float scale) {
        int quads = 0;

        for (Box box : boxes) {
            quads += box.faces.length;
        }

        float[] positions = new float[quads * 12];
        float[] texCoords = new float[quads * 8];
        float[] normals = new float[quads * 3];
        int quad = 0;

        for (Box box : boxes) {
            for (Polygon polygon : box.faces) {
                Vertex[] vertices = polygon.vertices;
                Vec3d edge = vertices[1].pos.subtractFrom(vertices[0].pos);
                Vec3d other = vertices[1].pos.subtractFrom(vertices[2].pos);
                Vec3d normal = other.cross(edge).normalize();

                normals[quad * 3] = Capturer.byteNormal((byte) ((int) ((float) normal.x * 127.0F) & 0xFF));
                normals[quad * 3 + 1] = Capturer.byteNormal((byte) ((int) ((float) normal.y * 127.0F) & 0xFF));
                normals[quad * 3 + 2] = Capturer.byteNormal((byte) ((int) ((float) normal.z * 127.0F) & 0xFF));

                for (int i = 0; i < 4; i++) {
                    Vertex vertex = vertices[i];
                    int index = quad * 4 + i;

                    positions[index * 3] = (float) (vertex.pos.x * scale);
                    positions[index * 3 + 1] = (float) (vertex.pos.y * scale);
                    positions[index * 3 + 2] = (float) (vertex.pos.z * scale);
                    texCoords[index * 2] = vertex.u;
                    texCoords[index * 2 + 1] = vertex.v;
                }

                quad++;
            }
        }

        return new CuboidGeometry(quads, positions, texCoords, normals);
    }
}
