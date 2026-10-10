package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import net.caffeinemc.mods.sodium.client.gpu.api.commands.GpuFence;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL32C;

public class GlFence implements GpuFence {
    private long sync;
    private boolean signaled;

    GlFence(boolean useSync) {
        if (useSync) {
            this.sync = GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
        } else {
            GL11C.glFlush();
        }
    }

    @Override
    public boolean awaitCompletion(long timeoutNS) {
        if (this.signaled) {
            return true;
        }

        if (this.sync == 0L) {
            if (timeoutNS > 0L) {
                GL11C.glFinish();
                this.signaled = true;
            }

            return this.signaled;
        }

        int result = GL32C.glClientWaitSync(this.sync, timeoutNS > 0L ? GL32C.GL_SYNC_FLUSH_COMMANDS_BIT : 0, timeoutNS);

        if (result == GL32C.GL_ALREADY_SIGNALED || result == GL32C.GL_CONDITION_SATISFIED) {
            this.signaled = true;
        }

        return this.signaled;
    }

    @Override
    public void close() {
        if (this.sync != 0L) {
            GL32C.glDeleteSync(this.sync);
            this.sync = 0L;
        }
    }
}
