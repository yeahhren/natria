package net.caffeinemc.mods.sodium.client.gpu.api.device;

public record DeviceFeatures(boolean persistentMapping,
                             boolean vertexArrayObjects,
                             boolean uniformBuffers,
                             boolean texelBuffers,
                             boolean baseVertex,
                             boolean copyBuffer,
                             boolean mapBufferRange,
                             boolean integerAttributes,
                             boolean samplerObjects,
                             boolean vertexAttribBinding,
                             boolean multiDrawIndirect,
                             boolean floatRenderTargets,
                             boolean multipleRenderTargets,
                             boolean shaderTextureLod) {
}
