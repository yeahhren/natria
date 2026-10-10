package net.caffeinemc.mods.sodium.client.gpu.device.context;

import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.RenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.RenderPass;

public class GLDrawContext extends DrawContext {
    @Override
    public void setContext(RenderPass pass, RenderPipeline pipeline) {
        this.pass = pass;
    }

    @Override
    public void rotate() {

    }

    @Override
    public void delete() {

    }

    @Override
    public void endDraw() {

    }
}
