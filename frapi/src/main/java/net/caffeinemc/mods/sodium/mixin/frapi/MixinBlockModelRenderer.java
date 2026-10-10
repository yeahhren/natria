package net.caffeinemc.mods.sodium.mixin.frapi;

import net.caffeinemc.mods.sodium.client.render.frapi.ModelOverrides;
import net.caffeinemc.mods.sodium.client.render.frapi.SodiumRenderer;
import net.caffeinemc.mods.sodium.client.render.frapi.render.NonTerrainBlockRenderContext;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.block.BlockModelRenderer;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockModelRenderer.class)
public class MixinBlockModelRenderer {
    @Unique
    private static final ThreadLocal<Context> CONTEXTS = ThreadLocal.withInitial(Context::new);

    @Inject(method = "render(Lnet/minecraft/world/WorldView;Lnet/minecraft/client/render/model/block/BakedModel;Lnet/minecraft/block/state/BlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/client/render/vertex/BufferBuilder;Z)Z", at = @At("HEAD"), cancellable = true)
    private void onRender(WorldView world, BakedModel model, BlockState state, BlockPos pos, BufferBuilder bufferBuilder, boolean checkShouldRenderFace, CallbackInfoReturnable<Boolean> cir) {
        if (!ModelOverrides.overridesBlockQuads(model)) {
            return;
        }

        Context context = CONTEXTS.get();
        context.bufferBuilder = bufferBuilder;

        NonTerrainBlockRenderContext renderer = checkShouldRenderFace ? context.culled : context.unculled;
        renderer.tesselateBlock(context.emitter, pos.getX(), pos.getY(), pos.getZ(), world, pos, state, model, MathHelper.hashCode(pos.getX(), pos.getY(), pos.getZ()));

        context.bufferBuilder = null;
        cir.setReturnValue(true);
    }

    @Unique
    private static class Context {
        private BufferBuilder bufferBuilder;
        private final QuadEmitter emitter = SodiumRenderer.INSTANCE.quadEmitter(quad -> quad.buffer(this.bufferBuilder));
        private final NonTerrainBlockRenderContext culled = new NonTerrainBlockRenderContext(Minecraft.isAmbientOcclusionEnabled(), true);
        private final NonTerrainBlockRenderContext unculled = new NonTerrainBlockRenderContext(Minecraft.isAmbientOcclusionEnabled(), false);
    }
}
