package net.caffeinemc.mods.sodium.client.gpu.device.context;

import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.RenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.RenderPass;
import net.caffeinemc.mods.sodium.client.gpu.device.backend.DrawBackend;

public abstract class DrawContext {
    protected RenderPass pass;

    public static DrawContext create() {
        if (DrawBackend.BACKEND == DrawBackend.OPENGL) {
            return new GLDrawContext();
        }

        throw new IllegalStateException("Unknown backend");
    }

    public RenderPass getPass() {
        return this.pass;
    }

    public abstract void setContext(RenderPass pass, RenderPipeline pipeline);

    public abstract void rotate();

    public abstract void delete();

    public abstract void endDraw();
}
