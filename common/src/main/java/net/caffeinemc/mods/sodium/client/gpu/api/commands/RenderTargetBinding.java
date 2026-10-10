package net.caffeinemc.mods.sodium.client.gpu.api.commands;

public interface RenderTargetBinding {
    int framebufferId();

    int width();

    int height();

    int colorAttachmentCount();
}
