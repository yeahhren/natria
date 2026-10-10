package net.caffeinemc.mods.sodium.mixin.core.world.chunk;

import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkStatus;
import net.caffeinemc.mods.sodium.client.render.chunk.map.ChunkTrackerHolder;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldChunk.class)
public class MixinWorldChunk {
    @Shadow
    @Final
    private World world;

    @Shadow
    @Final
    public int chunkX;

    @Shadow
    @Final
    public int chunkZ;

    @Inject(method = "update", at = @At("RETURN"))
    private void onChunkDataReceived(byte[] data, int sections, boolean full, CallbackInfo ci) {
        if (this.world instanceof ClientWorld clientWorld) {
            ChunkTrackerHolder.get(clientWorld)
                    .onChunkStatusAdded(this.chunkX, this.chunkZ, ChunkStatus.FLAG_ALL);
        }
    }
}
