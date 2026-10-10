package net.caffeinemc.mods.sodium.mixin.features.textures.animations.tracking;

import net.caffeinemc.mods.sodium.client.model.quad.BakedQuadView;
import net.caffeinemc.mods.sodium.api.texture.SpriteUtil;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.render.block.BlockModelRenderer;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.client.render.model.block.BakedQuad;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.WorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(BlockModelRenderer.class)
public class MixinBlockModelRenderer {
    @Inject(method = "render(Lnet/minecraft/world/WorldView;Lnet/minecraft/client/render/model/block/BakedModel;Lnet/minecraft/block/state/BlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/client/render/vertex/BufferBuilder;Z)Z", at = @At("HEAD"))
    private void preRenderBlockInWorld(WorldView world, BakedModel model, BlockState state, BlockPos pos, BufferBuilder bufferBuilder, boolean checkShouldRenderFace, CallbackInfoReturnable<Boolean> cir) {
        for (Direction direction : Direction.values()) {
            sodium$markQuads(model.getQuads(direction));
        }

        sodium$markQuads(model.getQuads());
    }

    @Inject(method = "renderQuads(FFFFLjava/util/List;)V", at = @At("HEAD"))
    private void preRenderQuads(float brightness, float r, float g, float b, List<BakedQuad> quads, CallbackInfo ci) {
        sodium$markQuads(quads);
    }

    @Unique
    private static void sodium$markQuads(List<BakedQuad> quads) {
        for (int i = 0; i < quads.size(); i++) {
            TextureAtlasSprite sprite = ((BakedQuadView) quads.get(i)).getSprite();

            if (sprite != null && SpriteUtil.INSTANCE.hasAnimation(sprite)) {
                SpriteUtil.INSTANCE.markSpriteActive(sprite);
            }
        }
    }
}
