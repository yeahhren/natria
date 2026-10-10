package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import net.caffeinemc.mods.sodium.client.gpu.api.buffers.GpuBuffer;
import net.caffeinemc.mods.sodium.client.gpu.api.buffers.GpuBufferSlice;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.RenderPass;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.RenderTargetBinding;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.BlendFunction;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.ColorTargetState;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.CompiledRenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.DepthStencilState;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.IndexType;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.RenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.UniformType;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.GpuSampler;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.GpuTextureView;
import net.caffeinemc.mods.sodium.client.gpu.api.vertex.VertexFormat;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.opengl.ARBDrawElementsBaseVertex;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.GL40C;
import org.lwjgl.opengl.GL43C;
import org.lwjgl.system.MemoryUtil;

import it.unimi.dsi.fastutil.objects.Object2ObjectArrayMap;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

public class GlRenderPass implements RenderPass {
    private static final int MAX_UNITS = 16;

    private final GlDevice device;
    private final GlCaps caps;
    private final GlCommandEncoder encoder;
    private final boolean modern;
    private final GlStateSnapshot snapshot = new GlStateSnapshot();
    @Nullable
    private final RenderTargetBinding target;
    private int previousFramebuffer = -1;

    @Nullable
    private GlRenderPipeline pipeline;
    @Nullable
    private VertexFormat legacyEnabledFormat;
    private int[] legacyEnabledLocations;

    private int vertexBufferHandle;
    private long vertexBufferOffset = -1;
    private int indexBufferHandle;
    private int indexType = GL11C.GL_UNSIGNED_INT;
    private int indexTypeBytes = 4;

    private int unitsTouched;
    private final boolean[] samplerBound = new boolean[MAX_UNITS];
    private final boolean[] texelBound = new boolean[MAX_UNITS];
    private final int[] pushConstantCache = new int[64];
    private boolean pushConstantCacheValid;
    private boolean closed;
    private boolean customBlendEquation;
    private final Object2ObjectArrayMap<String, TextureBinding> textures = new Object2ObjectArrayMap<>();

    GlRenderPass(GlDevice device, GlCommandEncoder encoder, @Nullable RenderTargetBinding target) {
        this.device = device;
        this.caps = device.caps();
        this.encoder = encoder;
        this.modern = device.isModern();
        this.target = target;

        this.snapshot.capture();

        if (target != null) {
            this.previousFramebuffer = GL11C.glGetInteger(GL30C.GL_FRAMEBUFFER_BINDING);
            GlFramebuffers.bind(this.caps, target.framebufferId());
        }

        GlStateManager.disableAlphaTest();
    }

    @Override
    public void setPipeline(CompiledRenderPipeline compiled) {
        GlRenderPipeline pipeline = (GlRenderPipeline) compiled;

        if (this.pipeline == pipeline) {
            return;
        }

        this.disableLegacyArrays();

        this.pipeline = pipeline;
        this.pushConstantCacheValid = false;
        this.vertexBufferHandle = 0;
        this.vertexBufferOffset = -1;
        this.indexBufferHandle = 0;

        GL20C.glUseProgram(pipeline.program());

        RenderPipeline info = pipeline.info();
        applyDepthState(info.getDepthStencilState());

        if (info.isCull()) {
            GlStateManager.enableCull();
        } else {
            GlStateManager.disableCull();
        }

        applyColorTargets(info);

        if (this.modern) {
            GL30C.glBindVertexArray(pipeline.vertexArray());
        } else if (pipeline.vertexFormat != null) {
            GlVertexSetup.enableArrays(pipeline.vertexFormat, pipeline.attributeLocations);
            this.legacyEnabledFormat = pipeline.vertexFormat;
            this.legacyEnabledLocations = pipeline.attributeLocations;
        }

        for (var entry : this.textures.object2ObjectEntrySet()) {
            this.bindTexture(entry.getKey(), entry.getValue().view(), entry.getValue().sampler());
        }
    }

    private void applyDepthState(@Nullable DepthStencilState state) {
        if (state == null) {
            GlStateManager.disableDepthTest();
            GlStateManager.depthMask(false);
            GlStateManager.disablePolygonOffset();
            return;
        }

        GlStateManager.enableDepthTest();
        GlStateManager.depthFunc(state.depthFunc());
        GlStateManager.depthMask(state.depthWrite());

        if (state.depthBiasScale() != 0.0f || state.depthBiasConstant() != 0.0f) {
            GlStateManager.enablePolygonOffset();
            GlStateManager.polygonOffset(state.depthBiasScale(), state.depthBiasConstant());
        } else {
            GlStateManager.disablePolygonOffset();
        }
    }

    private void applyColorTargets(RenderPipeline info) {
        var targets = info.getColorTargetStates();
        ColorTargetState primary = targets.get(0);

        GlStateManager.colorMask(primary.writesRed(), primary.writesGreen(), primary.writesBlue(), primary.writesAlpha());

        boolean anyBlend = false;

        for (ColorTargetState state : targets) {
            if (state.blendFunction().isPresent()) {
                anyBlend = true;
                break;
            }
        }

        if (!anyBlend) {
            GlStateManager.disableBlend();
            return;
        }

        GlStateManager.enableBlend();

        if (targets.size() > 1 && this.caps.arbDrawBuffersBlend) {
            for (int i = 0; i < targets.size(); i++) {
                BlendFunction function = targets.get(i).blendFunction().orElse(null);

                if (function == null) {
                    GL40C.glBlendFuncSeparatei(i, GL11C.GL_ONE, GL11C.GL_ZERO, GL11C.GL_ONE, GL11C.GL_ZERO);
                    GL40C.glBlendEquationSeparatei(i, GL14C.GL_FUNC_ADD, GL14C.GL_FUNC_ADD);
                } else {
                    GL40C.glBlendFuncSeparatei(i, function.srcColor(), function.dstColor(), function.srcAlpha(), function.dstAlpha());
                    GL40C.glBlendEquationSeparatei(i, function.colorEquation(), function.alphaEquation());
                }

                this.customBlendEquation = true;

                if (this.modern) {
                    ColorTargetState state = targets.get(i);
                    GL30C.glColorMaski(i, state.writesRed(), state.writesGreen(), state.writesBlue(), state.writesAlpha());
                }
            }

            GlStateManager.BLEND.sfactorRGB = -1;
        } else {
            BlendFunction function = primary.blendFunction().orElse(BlendFunction.TRANSLUCENT);
            GlStateManager.blendFuncSeparate(function.srcColor(), function.dstColor(), function.srcAlpha(), function.dstAlpha());

            if (function.hasCustomEquation() || this.customBlendEquation) {
                GL20C.glBlendEquationSeparate(function.colorEquation(), function.alphaEquation());
                this.customBlendEquation = function.hasCustomEquation();
            }
        }
    }

    @Override
    public void setUniform(String name, @Nullable GpuTextureView textureView, @Nullable GpuSampler sampler) {
        this.textures.put(name, new TextureBinding(textureView, sampler));

        if (this.pipeline != null) {
            this.bindTexture(name, textureView, sampler);
        }
    }

    private void bindTexture(String name, @Nullable GpuTextureView textureView, @Nullable GpuSampler sampler) {
        GlRenderPipeline.Binding binding = this.binding(name);

        if (binding == null || binding.type() != UniformType.COMBINED_IMAGE_SAMPLER || binding.location() < 0) {
            return;
        }

        int unit = binding.unitOrBinding();

        GlStateManager.activeTexture(GLX.GL_TEXTURE0 + unit);
        GlStateManager.bindTexture(textureView != null ? textureView.glId() : 0);

        if (this.modern && this.caps.features.samplerObjects()) {
            int handle = sampler != null ? sampler.glId() : 0;

            if (handle != 0 || this.samplerBound[unit]) {
                GL33C.glBindSampler(unit, handle);
                this.samplerBound[unit] = handle != 0;
            }
        }

        if (textureView != null && sampler instanceof GlSamplerCache.GlSampler glSampler && glSampler.glId() == 0) {
            glSampler.applyToBoundTexture();
        }

        this.unitsTouched = Math.max(this.unitsTouched, unit + 1);
    }

    @Override
    public void setUniform(String name, GpuBuffer value) {
        this.setUniform(name, value.slice());
    }

    @Override
    public void setUniform(String name, GpuBufferSlice value) {
        GlRenderPipeline.Binding binding = this.binding(name);

        if (binding == null) {
            return;
        }

        GlBuffer buffer = (GlBuffer) value.buffer();

        if (binding.type() == UniformType.UNIFORM_BUFFER) {
            if (this.modern) {
                GL30C.glBindBufferRange(GL31C.GL_UNIFORM_BUFFER, binding.unitOrBinding(), buffer.handle(), value.offset(), value.length());
            } else if (binding.location() >= 0 && binding.arrayLength() > 0) {
                ByteBuffer storage = buffer.isClientStorage() ? buffer.clientStorage() : null;

                if (storage == null) {
                    throw new IllegalStateException("Uniform buffers must use client storage on the OpenGL 2.1 backend");
                }

                int vectors = (int) Math.min(binding.arrayLength(), value.length() / 16);
                GL20C.nglUniform4fv(binding.location(), vectors, MemoryUtil.memAddress(storage) + value.offset());
            }
        } else if (binding.type() == UniformType.TEXEL_BUFFER && this.modern && binding.location() >= 0) {
            int unit = binding.unitOrBinding();
            GlTexelBufferView view = buffer.getOrCreateTexelView(binding.internalFormat());

            GlStateManager.activeTexture(GLX.GL_TEXTURE0 + unit);
            GL11C.glBindTexture(GL31C.GL_TEXTURE_BUFFER, view.texture());
            this.texelBound[unit] = true;
            this.unitsTouched = Math.max(this.unitsTouched, unit + 1);
        }
    }

    private GlRenderPipeline.@Nullable Binding binding(String name) {
        if (this.pipeline == null) {
            throw new IllegalStateException("No pipeline is bound");
        }

        return this.pipeline.bindings.get(name);
    }

    @Override
    public void pushConstants(ByteBuffer value) {
        GlRenderPipeline pipeline = this.pipeline;

        if (pipeline == null) {
            throw new IllegalStateException("No pipeline is bound");
        }

        long address = MemoryUtil.memAddress(value);
        int limit = value.remaining();
        int[] cache = this.pushConstantCache;
        boolean valid = this.pushConstantCacheValid;

        for (GlRenderPipeline.PushConstant constant : pipeline.pushConstants) {
            int offset = constant.offset();
            int words = wordsOf(constant.glType());

            if (offset + (words << 2) > limit) {
                continue;
            }

            int cacheIndex = offset >> 2;
            boolean changed = !valid;

            for (int i = 0; i < words; i++) {
                int word = MemoryUtil.memGetInt(address + offset + ((long) i << 2));

                if (cache[cacheIndex + i] != word) {
                    cache[cacheIndex + i] = word;
                    changed = true;
                }
            }

            if (!changed) {
                continue;
            }

            long pointer = address + offset;
            int location = constant.location();

            switch (constant.glType()) {
                case GL11C.GL_FLOAT -> GL20C.glUniform1f(location, MemoryUtil.memGetFloat(pointer));
                case GL20C.GL_FLOAT_VEC2 -> GL20C.nglUniform2fv(location, 1, pointer);
                case GL20C.GL_FLOAT_VEC3 -> GL20C.nglUniform3fv(location, 1, pointer);
                case GL20C.GL_FLOAT_VEC4 -> GL20C.nglUniform4fv(location, 1, pointer);
                case GL11C.GL_INT, GL20C.GL_BOOL -> GL20C.glUniform1i(location, MemoryUtil.memGetInt(pointer));
                case GL20C.GL_INT_VEC2 -> GL20C.nglUniform2iv(location, 1, pointer);
                case GL20C.GL_INT_VEC3 -> GL20C.nglUniform3iv(location, 1, pointer);
                case GL20C.GL_INT_VEC4 -> GL20C.nglUniform4iv(location, 1, pointer);
                case GL11C.GL_UNSIGNED_INT -> GL30C.glUniform1ui(location, MemoryUtil.memGetInt(pointer));
                case GL30C.GL_UNSIGNED_INT_VEC2 -> GL30C.nglUniform2uiv(location, 1, pointer);
                case GL30C.GL_UNSIGNED_INT_VEC3 -> GL30C.nglUniform3uiv(location, 1, pointer);
                case GL30C.GL_UNSIGNED_INT_VEC4 -> GL30C.nglUniform4uiv(location, 1, pointer);
                case GL20C.GL_FLOAT_MAT4 -> GL20C.nglUniformMatrix4fv(location, 1, false, pointer);
                default -> throw new IllegalStateException("Unsupported push constant type 0x" + Integer.toHexString(constant.glType()));
            }
        }

        this.pushConstantCacheValid = true;
    }

    private static int wordsOf(int glType) {
        return switch (glType) {
            case GL20C.GL_FLOAT_VEC2, GL20C.GL_INT_VEC2, GL30C.GL_UNSIGNED_INT_VEC2 -> 2;
            case GL20C.GL_FLOAT_VEC3, GL20C.GL_INT_VEC3, GL30C.GL_UNSIGNED_INT_VEC3 -> 3;
            case GL20C.GL_FLOAT_VEC4, GL20C.GL_INT_VEC4, GL30C.GL_UNSIGNED_INT_VEC4 -> 4;
            case GL20C.GL_FLOAT_MAT4 -> 16;
            default -> 1;
        };
    }

    @Override
    public void enableScissor(int x, int y, int width, int height) {
        GL11C.glEnable(GL11C.GL_SCISSOR_TEST);
        GL11C.glScissor(x, y, width, height);
    }

    @Override
    public void disableScissor() {
        GL11C.glDisable(GL11C.GL_SCISSOR_TEST);
    }

    @Override
    public void setVertexBuffer(int slot, @Nullable GpuBufferSlice vertexBuffer) {
        GlRenderPipeline pipeline = this.pipeline;

        if (pipeline == null || pipeline.vertexFormat == null) {
            throw new IllegalStateException("No pipeline with a vertex format is bound");
        }

        if (vertexBuffer == null) {
            return;
        }

        GlBuffer buffer = (GlBuffer) vertexBuffer.buffer();
        int handle = buffer.handle();
        long offset = vertexBuffer.offset();

        if (handle == this.vertexBufferHandle && offset == this.vertexBufferOffset) {
            return;
        }

        if (this.modern && this.caps.features.vertexAttribBinding()) {
            GL43C.glBindVertexBuffer(0, handle, offset, pipeline.vertexFormat.getVertexSize());
        } else {
            GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, handle);
            GlVertexSetup.bindPointers(this.caps, pipeline.vertexFormat, pipeline.attributeLocations, offset);
        }

        this.vertexBufferHandle = handle;
        this.vertexBufferOffset = offset;
    }

    @Override
    public void setIndexBuffer(GpuBuffer indexBuffer, IndexType indexType) {
        int handle = ((GlBuffer) indexBuffer).handle();

        if (handle != this.indexBufferHandle) {
            GL15C.glBindBuffer(GL15C.GL_ELEMENT_ARRAY_BUFFER, handle);
            this.indexBufferHandle = handle;
        }

        this.indexType = indexType.glType;
        this.indexTypeBytes = indexType.bytes;
    }

    private int mode() {
        return this.pipeline.info().getPrimitiveTopology().glMode;
    }

    @Override
    public void draw(int vertexCount, int instanceCount, int firstVertex, int firstInstance) {
        if (instanceCount > 1 && this.modern) {
            GL31C.glDrawArraysInstanced(this.mode(), firstVertex, vertexCount, instanceCount);
        } else {
            GL11C.glDrawArrays(this.mode(), firstVertex, vertexCount);
        }
    }

    @Override
    public void drawIndexed(int indexCount, int instanceCount, int firstIndex, int vertexOffset, int firstInstance) {
        long indices = (long) firstIndex * this.indexTypeBytes;

        if (vertexOffset == 0) {
            GL11C.glDrawElements(this.mode(), indexCount, this.indexType, indices);
        } else if (this.modern) {
            GL32C.glDrawElementsBaseVertex(this.mode(), indexCount, this.indexType, indices, vertexOffset);
        } else if (this.caps.arbDrawElementsBaseVertex) {
            ARBDrawElementsBaseVertex.glDrawElementsBaseVertex(this.mode(), indexCount, this.indexType, indices, vertexOffset);
        } else {
            this.drawWithRebasedPointers(indexCount, indices, vertexOffset);
        }
    }

    @Override
    public void multiDraw(IntBuffer firstVertices, IntBuffer vertexCounts, int drawCount) {
        if (drawCount <= 0) {
            return;
        }

        GL14C.nglMultiDrawArrays(this.mode(), MemoryUtil.memAddress(firstVertices), MemoryUtil.memAddress(vertexCounts), drawCount);
    }

    @Override
    public void multiDrawIndexed(PointerBuffer firstIndexOffsets, IntBuffer indexCounts, IntBuffer vertexOffsets, int drawCount) {
        if (drawCount <= 0) {
            return;
        }

        int mode = this.mode();

        if (this.modern) {
            GL32C.nglMultiDrawElementsBaseVertex(mode, MemoryUtil.memAddress(indexCounts), this.indexType,
                    MemoryUtil.memAddress(firstIndexOffsets), drawCount, MemoryUtil.memAddress(vertexOffsets));
        } else if (this.caps.arbDrawElementsBaseVertex) {
            ARBDrawElementsBaseVertex.nglMultiDrawElementsBaseVertex(mode, MemoryUtil.memAddress(indexCounts), this.indexType,
                    MemoryUtil.memAddress(firstIndexOffsets), drawCount, MemoryUtil.memAddress(vertexOffsets));
        } else {
            long pCounts = MemoryUtil.memAddress(indexCounts);
            long pOffsets = MemoryUtil.memAddress(firstIndexOffsets);
            long pBase = MemoryUtil.memAddress(vertexOffsets);

            for (int i = 0; i < drawCount; i++) {
                int count = MemoryUtil.memGetInt(pCounts + ((long) i << 2));
                long offset = MemoryUtil.memGetAddress(pOffsets + ((long) i * PointerBuffer.POINTER_SIZE));
                int baseVertex = MemoryUtil.memGetInt(pBase + ((long) i << 2));

                this.drawWithRebasedPointers(count, offset, baseVertex);
            }

            this.vertexBufferOffset = -1;
        }
    }

    private void drawWithRebasedPointers(int count, long indexOffset, int baseVertex) {
        GlRenderPipeline pipeline = this.pipeline;
        VertexFormat format = pipeline.vertexFormat;
        long base = this.vertexBufferOffset + (long) baseVertex * format.getVertexSize();

        GlVertexSetup.bindPointers(this.caps, format, pipeline.attributeLocations, base);
        GL11C.glDrawElements(this.mode(), count, this.indexType, indexOffset);
        GlVertexSetup.bindPointers(this.caps, format, pipeline.attributeLocations, this.vertexBufferOffset);
    }

    private void disableLegacyArrays() {
        if (this.legacyEnabledFormat != null) {
            GlVertexSetup.disableArrays(this.legacyEnabledFormat, this.legacyEnabledLocations);
            this.legacyEnabledFormat = null;
            this.legacyEnabledLocations = null;
        }
    }

    @Override
    public void close() {
        if (this.closed) {
            return;
        }

        this.closed = true;

        if (this.modern) {
            GL30C.glBindVertexArray(0);
        } else {
            this.disableLegacyArrays();
        }

        GL15C.glBindBuffer(GL15C.GL_ARRAY_BUFFER, 0);
        GL15C.glBindBuffer(GL15C.GL_ELEMENT_ARRAY_BUFFER, 0);

        for (int unit = 0; unit < MAX_UNITS; unit++) {
            if (this.samplerBound[unit]) {
                GL33C.glBindSampler(unit, 0);
            }

            if (this.texelBound[unit]) {
                GlStateManager.activeTexture(GLX.GL_TEXTURE0 + unit);
                GL11C.glBindTexture(GL31C.GL_TEXTURE_BUFFER, 0);
            }
        }

        if (this.pipeline != null && this.pipeline.info().getColorTargetStates().size() > 1 && this.modern) {
            for (int i = 0; i < this.pipeline.info().getColorTargetStates().size(); i++) {
                GL30C.glColorMaski(i, true, true, true, true);
            }
        }

        if (this.customBlendEquation) {
            GL20C.glBlendEquationSeparate(GL14C.GL_FUNC_ADD, GL14C.GL_FUNC_ADD);
        }

        GL20C.glUseProgram(0);

        if (this.target != null && this.previousFramebuffer >= 0) {
            GlFramebuffers.bind(this.caps, this.previousFramebuffer);
        }

        if (GlStateManager.BLEND.sfactorRGB == -1) {
            GlStateManager.BLEND.sfactorRGB = 0;
            GL11C.glBlendFunc(GL11C.GL_ONE, GL11C.GL_ZERO);
            GlStateManager.BLEND.sfactorRGB = GL11C.GL_ONE;
            GlStateManager.BLEND.dfactorRGB = GL11C.GL_ZERO;
            GlStateManager.BLEND.sfactorAlpha = GL11C.GL_ONE;
            GlStateManager.BLEND.dfactorAlpha = GL11C.GL_ZERO;
        }

        this.snapshot.restore(this.unitsTouched);
        this.encoder.onPassClosed(this);
    }

    private record TextureBinding(@Nullable GpuTextureView view, @Nullable GpuSampler sampler) {
    }
}
