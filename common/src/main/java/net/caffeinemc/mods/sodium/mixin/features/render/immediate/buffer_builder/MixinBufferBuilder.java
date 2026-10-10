package net.caffeinemc.mods.sodium.mixin.features.render.immediate.buffer_builder;

import net.minecraft.client.render.platform.MemoryTracker;
import net.minecraft.client.render.vertex.BufferBuilder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;

@Mixin(BufferBuilder.class)
public class MixinBufferBuilder {
    @Shadow
    private ByteBuffer byteBuffer;

    @Shadow
    private IntBuffer intBuffer;

    @Shadow
    private ShortBuffer shortBuffer;

    @Shadow
    private FloatBuffer floatBuffer;

    @Inject(method = "grow", at = @At("HEAD"), cancellable = true)
    private void growGeometrically(int amount, CallbackInfo ci) {
        ci.cancel();

        if (amount <= this.intBuffer.remaining()) {
            return;
        }

        int position = this.intBuffer.position();
        long required = (long) (position + amount) * 4L;
        int capacity = (int) Math.clamp(required, (long) this.byteBuffer.capacity() * 2L, Integer.MAX_VALUE - 8);

        ByteBuffer buffer = MemoryTracker.createByteBuffer(capacity);
        ByteBuffer source = this.byteBuffer.duplicate();
        source.clear();
        buffer.put(source);
        buffer.clear();

        this.byteBuffer = buffer;
        this.floatBuffer = buffer.asFloatBuffer();
        this.intBuffer = buffer.asIntBuffer();
        this.intBuffer.position(position);
        this.shortBuffer = buffer.asShortBuffer();
        this.shortBuffer.position(position << 1);
    }
}
