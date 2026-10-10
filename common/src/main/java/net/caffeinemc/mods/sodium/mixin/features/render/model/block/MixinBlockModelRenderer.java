package net.caffeinemc.mods.sodium.mixin.features.render.model.block;

import net.caffeinemc.mods.sodium.client.render.immediate.ItemMeshIdentifier;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidGeometry;
import net.minecraft.client.render.block.BlockModelRenderer;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.client.render.model.block.BakedQuad;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@Mixin(BlockModelRenderer.class)
public class MixinBlockModelRenderer {
    @Unique
    private static final Map<BakedModel, Map<ItemMeshIdentifier, CuboidGeometry>> sodium$geometry = new WeakHashMap<>();

    @Unique
    private static final Direction[] sodium$DIRECTIONS = Direction.values();

    @Inject(method = "render(Lnet/minecraft/client/render/model/block/BakedModel;FFFF)V", at = @At("HEAD"), cancellable = true)
    private void renderModelInstanced(BakedModel model, float brightness, float r, float g, float b, CallbackInfo ci) {
        if (!Capturer.isRegionActive()) {
            return;
        }

        ItemMeshIdentifier key = new ItemMeshIdentifier(Float.floatToIntBits(brightness),
                new int[] { Float.floatToIntBits(r), Float.floatToIntBits(g), Float.floatToIntBits(b) }, false);
        Map<ItemMeshIdentifier, CuboidGeometry> variants = sodium$geometry.get(model);
        CuboidGeometry geometry = variants != null ? variants.get(key) : null;

        if (geometry == null) {
            geometry = sodium$build(model, brightness, r, g, b);

            if (geometry == null) {
                return;
            }

            if (variants == null) {
                variants = new HashMap<>();
                sodium$geometry.put(model, variants);
            }

            if (variants.size() < 64) {
                variants.put(key, geometry);
            }
        }

        if (Capturer.tryModelPart(geometry)) {
            ci.cancel();
        }
    }

    @Unique
    private static CuboidGeometry sodium$build(BakedModel model, float brightness, float r, float g, float b) {
        List<BakedQuad> quads = new ArrayList<>();

        for (Direction direction : sodium$DIRECTIONS) {
            quads.addAll(model.getQuads(direction));
        }

        quads.addAll(model.getQuads());

        int count = quads.size();

        if (count == 0) {
            return null;
        }

        float[] positions = new float[count * 12];
        float[] texCoords = new float[count * 8];
        float[] normals = new float[count * 3];
        int[] colors = new int[count * 4];

        int plain = sodium$color(brightness, brightness, brightness);
        int tinted = sodium$color(r * brightness, g * brightness, b * brightness);

        for (int quad = 0; quad < count; quad++) {
            BakedQuad bakedQuad = quads.get(quad);
            int[] vertices = bakedQuad.getVertices();

            if (vertices.length != 28) {
                return null;
            }

            int color = bakedQuad.hasTint() ? tinted : plain;

            for (int corner = 0; corner < 4; corner++) {
                int source = corner * 7;
                int vertex = quad * 4 + corner;

                positions[vertex * 3] = Float.intBitsToFloat(vertices[source]);
                positions[vertex * 3 + 1] = Float.intBitsToFloat(vertices[source + 1]);
                positions[vertex * 3 + 2] = Float.intBitsToFloat(vertices[source + 2]);
                texCoords[vertex * 2] = Float.intBitsToFloat(vertices[source + 4]);
                texCoords[vertex * 2 + 1] = Float.intBitsToFloat(vertices[source + 5]);
                colors[vertex] = color;
            }

            Vec3i normal = bakedQuad.getFace().getNormal();
            normals[quad * 3] = (byte) (normal.getX() * 127) / 127.0F;
            normals[quad * 3 + 1] = (byte) (normal.getY() * 127) / 127.0F;
            normals[quad * 3 + 2] = (byte) (normal.getZ() * 127) / 127.0F;
        }

        return new CuboidGeometry(count, positions, texCoords, normals, colors);
    }

    @Unique
    private static int sodium$color(float r, float g, float b) {
        int red = MathHelper.clamp((int) (r * 255.0F), 0, 255);
        int green = MathHelper.clamp((int) (g * 255.0F), 0, 255);
        int blue = MathHelper.clamp((int) (b * 255.0F), 0, 255);

        return 0xFF000000 | blue << 16 | green << 8 | red;
    }
}
