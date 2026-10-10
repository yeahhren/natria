package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import net.caffeinemc.mods.sodium.client.gpu.api.device.DeviceFeatures;
import net.caffeinemc.mods.sodium.client.gpu.api.device.DeviceLimits;
import net.caffeinemc.mods.sodium.client.gpu.api.device.GpuBackend;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.opengl.GLCapabilities;

public class GlCaps {
    public final GLCapabilities caps;
    public final GpuBackend backend;
    public final DeviceFeatures features;
    public final DeviceLimits limits;
    public final String vendor;
    public final String renderer;
    public final String version;
    public final int major;
    public final int minor;

    public final boolean arbBufferStorage;
    public final boolean arbDrawElementsBaseVertex;
    public final boolean arbCopyBuffer;
    public final boolean arbMapBufferRange;
    public final boolean arbVertexAttribBinding;
    public final boolean arbSamplerObjects;
    public final boolean arbSync;
    public final boolean arbVertexArrayObject;
    public final boolean arbTextureFloat;
    public final boolean arbFramebufferObject;
    public final boolean extFramebufferObject;
    public final boolean arbDrawBuffersBlend;

    public GlCaps(GpuBackend forced) {
        this.caps = GL.getCapabilities();
        this.vendor = String.valueOf(GL11C.glGetString(GL11C.GL_VENDOR));
        this.renderer = String.valueOf(GL11C.glGetString(GL11C.GL_RENDERER));
        this.version = String.valueOf(GL11C.glGetString(GL11C.GL_VERSION));

        int[] parsed = parseVersion(this.version);
        this.major = parsed[0];
        this.minor = parsed[1];

        this.arbBufferStorage = this.caps.OpenGL44 || this.caps.GL_ARB_buffer_storage;
        this.arbDrawElementsBaseVertex = this.caps.OpenGL32 || this.caps.GL_ARB_draw_elements_base_vertex;
        this.arbCopyBuffer = this.caps.OpenGL31 || this.caps.GL_ARB_copy_buffer;
        this.arbMapBufferRange = this.caps.OpenGL30 || this.caps.GL_ARB_map_buffer_range;
        this.arbVertexAttribBinding = this.caps.OpenGL43 || this.caps.GL_ARB_vertex_attrib_binding;
        this.arbSamplerObjects = this.caps.OpenGL33 || this.caps.GL_ARB_sampler_objects;
        this.arbSync = this.caps.OpenGL32 || this.caps.GL_ARB_sync;
        this.arbVertexArrayObject = this.caps.OpenGL30 || this.caps.GL_ARB_vertex_array_object;
        this.arbTextureFloat = this.caps.OpenGL30 || this.caps.GL_ARB_texture_float;
        this.arbFramebufferObject = this.caps.OpenGL30 || this.caps.GL_ARB_framebuffer_object;
        this.extFramebufferObject = this.caps.GL_EXT_framebuffer_object;
        this.arbDrawBuffersBlend = this.caps.OpenGL40 || this.caps.GL_ARB_draw_buffers_blend;

        boolean supportsModern = this.caps.OpenGL33;

        if (forced == GpuBackend.GL33 && !supportsModern) {
            throw new IllegalStateException("The OpenGL 3.3 backend was requested, but the context only provides " + this.version);
        }

        this.backend = forced != null ? forced : (supportsModern ? GpuBackend.GL33 : GpuBackend.GL21);

        boolean modern = this.backend == GpuBackend.GL33;

        this.features = new DeviceFeatures(
                modern && this.arbBufferStorage,
                modern,
                modern,
                modern,
                this.arbDrawElementsBaseVertex,
                this.arbCopyBuffer,
                this.arbMapBufferRange,
                modern,
                modern,
                modern && this.arbVertexAttribBinding,
                modern && (this.caps.OpenGL43 || this.caps.GL_ARB_multi_draw_indirect),
                this.arbTextureFloat && (this.arbFramebufferObject || this.extFramebufferObject),
                true,
                modern || this.caps.GL_ARB_shader_texture_lod
        );

        this.limits = new DeviceLimits(
                modern ? Math.max(1, GL11C.glGetInteger(GL31C.GL_UNIFORM_BUFFER_OFFSET_ALIGNMENT)) : 16,
                GL11C.glGetInteger(GL11C.GL_MAX_TEXTURE_SIZE),
                GL11C.glGetInteger(GL20C.GL_MAX_DRAW_BUFFERS),
                GL11C.glGetInteger(GL20C.GL_MAX_VERTEX_UNIFORM_COMPONENTS)
        );
    }

    private static int[] parseVersion(String version) {
        try {
            int dot = version.indexOf('.');
            int start = dot - 1;

            while (start > 0 && Character.isDigit(version.charAt(start - 1))) {
                start--;
            }

            int end = dot + 1;

            while (end < version.length() && Character.isDigit(version.charAt(end))) {
                end++;
            }

            return new int[] { Integer.parseInt(version.substring(start, dot)), Integer.parseInt(version.substring(dot + 1, end)) };
        } catch (RuntimeException e) {
            return new int[] { 2, 1 };
        }
    }
}
