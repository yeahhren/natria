package net.caffeinemc.mods.sodium.client.render.vertex;

import net.minecraft.client.render.vertex.BufferBuilder;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;

import org.jspecify.annotations.Nullable;

public class VertexConsumerUtils {
    /**
     * Attempt to convert a {@link BufferBuilder} into a {@link VertexBufferWriter}. If this fails, return null
     * and log a message.
     * @param consumer the consumer to convert
     * @return a {@link VertexBufferWriter}, or null if the consumer does not support this
     */
    public static @Nullable VertexBufferWriter convertOrLog(BufferBuilder consumer) {
        VertexBufferWriter writer = VertexBufferWriter.tryOf(consumer);

        if (writer == null) {
            VertexConsumerTracker.logBadConsumer(consumer);
        }

        return writer;
    }
}
