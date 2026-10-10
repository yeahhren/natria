package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL31C;

public class GlBufferBinding {
    public static int bindForWrite(GlCaps caps, int handle) {
        int target = caps.arbCopyBuffer ? GL31C.GL_COPY_WRITE_BUFFER : GL15C.GL_ARRAY_BUFFER;
        GL15C.glBindBuffer(target, handle);
        return target;
    }

    public static void unbindAfterWrite(GlCaps caps, int target) {
        GL15C.glBindBuffer(target, 0);
    }
}
