package net.caffeinemc.mods.sodium.mixin.features.render.map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.texture.TextureManager;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.client.render.vertex.Tesselator;
import net.minecraft.resource.Identifier;
import net.minecraft.world.map.MapDecoration;
import net.minecraft.world.map.SavedMapData;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.render.MapRenderer$Texture")
public class MixinMapRendererTexture {
    @Unique
    private static final Identifier MAP_ICONS_LOCATION = new Identifier("textures/map/map_icons.png");

    @Shadow
    @Final
    private SavedMapData mapData;

    @Shadow
    @Final
    private Identifier currentTexture;

    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private void drawBatched(boolean inItemFrame, CallbackInfo ci) {
        ci.cancel();

        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder bufferBuilder = tesselator.getBuffer();

        textureManager.bind(this.currentTexture);
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(1, 771, 0, 1);
        GlStateManager.disableAlphaTest();
        bufferBuilder.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX);
        bufferBuilder.vertex(0.0F, 128.0F, -0.01F).texture(0.0, 1.0).nextVertex();
        bufferBuilder.vertex(128.0F, 128.0F, -0.01F).texture(1.0, 1.0).nextVertex();
        bufferBuilder.vertex(128.0F, 0.0F, -0.01F).texture(1.0, 0.0).nextVertex();
        bufferBuilder.vertex(0.0F, 0.0F, -0.01F).texture(0.0, 0.0).nextVertex();
        tesselator.end();
        GlStateManager.enableAlphaTest();
        GlStateManager.disableBlend();
        textureManager.bind(MAP_ICONS_LOCATION);

        bufferBuilder.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX);

        int index = 0;

        for (MapDecoration decoration : this.mapData.decorations.values()) {
            if (inItemFrame && decoration.getType() != 1) {
                continue;
            }

            float originX = decoration.getX() / 2.0F + 64.0F;
            float originY = decoration.getY() / 2.0F + 64.0F;
            float angle = (float) Math.toRadians(decoration.getRotation() * 360 / 16.0F);
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            float depth = -0.02F + 3.0F * (index * -0.001F);

            byte type = decoration.getType();
            float u0 = (type % 4) / 4.0F;
            float v0 = (type / 4) / 4.0F;
            float u1 = (type % 4 + 1) / 4.0F;
            float v1 = (type / 4 + 1) / 4.0F;

            sodium$vertex(bufferBuilder, originX, originY, cos, sin, depth, -1.0F, 1.0F, u0, v0);
            sodium$vertex(bufferBuilder, originX, originY, cos, sin, depth, 1.0F, 1.0F, u1, v0);
            sodium$vertex(bufferBuilder, originX, originY, cos, sin, depth, 1.0F, -1.0F, u1, v1);
            sodium$vertex(bufferBuilder, originX, originY, cos, sin, depth, -1.0F, -1.0F, u0, v1);

            index++;
        }

        tesselator.end();
    }

    @Unique
    private static void sodium$vertex(BufferBuilder bufferBuilder, float originX, float originY, float cos, float sin, float depth,
                                      float x, float y, float u, float v) {
        float localX = (x - 0.125F) * 4.0F;
        float localY = (y + 0.125F) * 4.0F;

        bufferBuilder.vertex(originX + cos * localX - sin * localY, originY + sin * localX + cos * localY, depth)
                .texture(u, v)
                .nextVertex();
    }
}
