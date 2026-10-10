package net.caffeinemc.mods.sodium.mixin.features.render.world;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.render.world.ChunkBufferBuilders;
import net.minecraft.client.render.world.ChunkRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.concurrent.BlockingQueue;

@Mixin(ChunkRenderDispatcher.class)
public class MixinChunkRenderDispatcher {
    @WrapWithCondition(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/lang/Thread;start()V"))
    private boolean skipWorkerThreads(Thread thread) {
        return false;
    }

    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "()Lnet/minecraft/client/render/world/ChunkBufferBuilders;"))
    private ChunkBufferBuilders skipBufferAllocation(Operation<ChunkBufferBuilders> original) {
        return null;
    }

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/BlockingQueue;add(Ljava/lang/Object;)Z"))
    private boolean skipBufferQueue(BlockingQueue<?> queue, Object element, Operation<Boolean> original) {
        return false;
    }
}
