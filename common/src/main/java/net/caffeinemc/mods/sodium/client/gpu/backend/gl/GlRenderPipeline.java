package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.BindGroupLayout;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.CompiledRenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.RenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.UniformType;
import net.caffeinemc.mods.sodium.client.gpu.api.vertex.VertexFormat;
import net.caffeinemc.mods.sodium.client.gpu.api.vertex.VertexFormatElement;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL31C;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GlRenderPipeline implements CompiledRenderPipeline {
    private static final Logger LOGGER = LoggerFactory.getLogger("Natria/RenderPipeline");

    private static final Pattern PUSH_CONSTANT_BLOCK = Pattern.compile("layout\\s*\\(\\s*push_constant\\s*\\)\\s*uniform\\s+\\w+\\s*\\{([^}]*)}");
    private static final Pattern MEMBER = Pattern.compile("\\b(float|int|uint|bool|vec2|vec3|vec4|ivec2|ivec3|ivec4|uvec2|uvec3|uvec4|mat4)\\s+(\\w+)\\s*;");

    private final RenderPipeline info;
    private final GlDevice device;
    private final int program;
    private final boolean valid;

    final Map<String, Binding> bindings = new HashMap<>();
    final PushConstant[] pushConstants;
    int textureUnitCount;
    final int[] attributeLocations;
    final VertexFormat vertexFormat;

    private int vertexArray;

    private GlRenderPipeline(GlDevice device, RenderPipeline info, int program, boolean valid, PushConstant[] pushConstants,
                             int textureUnitCount, int[] attributeLocations, VertexFormat vertexFormat) {
        this.device = device;
        this.info = info;
        this.program = program;
        this.valid = valid;
        this.pushConstants = pushConstants;
        this.textureUnitCount = textureUnitCount;
        this.attributeLocations = attributeLocations;
        this.vertexFormat = vertexFormat;
    }

    static GlRenderPipeline compile(GlDevice device, RenderPipeline info) {
        boolean legacy = !device.isModern();

        String vertexSource = GlShaderLoader.load(info.getVertexShader(), GlShaderLoader.Stage.VERTEX, legacy, info.getShaderDefines());
        String fragmentSource = GlShaderLoader.load(info.getFragmentShader(), GlShaderLoader.Stage.FRAGMENT, legacy, info.getShaderDefines());

        int vertexShader = compileShader(GL20C.GL_VERTEX_SHADER, vertexSource, info);
        int fragmentShader = compileShader(GL20C.GL_FRAGMENT_SHADER, fragmentSource, info);

        int program = GL20C.glCreateProgram();
        GL20C.glAttachShader(program, vertexShader);
        GL20C.glAttachShader(program, fragmentShader);

        VertexFormat format = info.getVertexBindings().isEmpty() ? null : info.getVertexBindings().values().iterator().next();
        int[] attributeLocations = new int[format == null ? 0 : format.getElements().size()];

        if (format != null) {
            for (VertexFormatElement element : format.getElements()) {
                GL20C.glBindAttribLocation(program, element.index(), element.name());
                attributeLocations[element.index()] = element.index();
            }
        }

        if (!legacy) {
            int targets = Math.max(1, info.getColorTargetStates().size());

            for (int i = 0; i < targets; i++) {
                GL30C.glBindFragDataLocation(program, i, i == 0 ? "fragColor" : "fragColor" + i);
            }
        }

        GL20C.glLinkProgram(program);

        String log = GL20C.glGetProgramInfoLog(program);

        if (!log.isBlank()) {
            LOGGER.warn("Program link log for {}: {}", info, log);
        }

        GL20C.glDetachShader(program, vertexShader);
        GL20C.glDetachShader(program, fragmentShader);
        GL20C.glDeleteShader(vertexShader);
        GL20C.glDeleteShader(fragmentShader);

        if (GL20C.glGetProgrami(program, GL20C.GL_LINK_STATUS) != GL11C.GL_TRUE) {
            GL20C.glDeleteProgram(program);
            throw new RuntimeException("Failed to link program for pipeline " + info + ": " + log);
        }

        if (format != null) {
            for (VertexFormatElement element : format.getElements()) {
                int location = GL20C.glGetAttribLocation(program, element.name());

                if (location >= 0) {
                    attributeLocations[element.index()] = location;
                }
            }
        }

        PushConstant[] pushConstants = parsePushConstants(program, vertexSource + "\n" + fragmentSource, info);

        GlRenderPipeline pipeline = new GlRenderPipeline(device, info, program, true, pushConstants, 0, attributeLocations, format);
        pipeline.textureUnitCount = pipeline.assignBindings(legacy);

        return pipeline;
    }

    private int assignBindings(boolean legacy) {
        int unit = 0;
        int blockBinding = 0;

        GL20C.glUseProgram(this.program);

        for (BindGroupLayout layout : this.info.getBindGroupLayouts()) {
            for (BindGroupLayout.Entry entry : layout.entries()) {
                switch (entry.type()) {
                    case COMBINED_IMAGE_SAMPLER -> {
                        int location = GL20C.glGetUniformLocation(this.program, entry.name());

                        if (location >= 0) {
                            GL20C.glUniform1i(location, unit);
                        }

                        this.bindings.put(entry.name(), new Binding(UniformType.COMBINED_IMAGE_SAMPLER, unit, location, 0, 0));
                        unit++;
                    }
                    case TEXEL_BUFFER -> {
                        int location = GL20C.glGetUniformLocation(this.program, entry.name());

                        if (location >= 0) {
                            GL20C.glUniform1i(location, unit);
                            int internalFormat = GlFormats.texelFormat(entry.texelFormat());
                            this.bindings.put(entry.name(), new Binding(UniformType.TEXEL_BUFFER, unit, location, internalFormat, 0));
                            unit++;
                        }
                    }
                    case UNIFORM_BUFFER -> {
                        if (legacy) {
                            int location = GL20C.glGetUniformLocation(this.program, entry.name());

                            if (location < 0) {
                                location = GL20C.glGetUniformLocation(this.program, entry.name() + "[0]");
                            }

                            int count = 0;

                            if (location >= 0) {
                                count = activeArraySize(this.program, entry.name());
                            }

                            this.bindings.put(entry.name(), new Binding(UniformType.UNIFORM_BUFFER, -1, location, 0, count));
                        } else {
                            int index = GL31C.glGetUniformBlockIndex(this.program, entry.name());

                            if (index != GL31C.GL_INVALID_INDEX) {
                                GL31C.glUniformBlockBinding(this.program, index, blockBinding);
                                this.bindings.put(entry.name(), new Binding(UniformType.UNIFORM_BUFFER, blockBinding, -1, 0, 0));
                                blockBinding++;
                            }
                        }
                    }
                }
            }
        }

        GL20C.glUseProgram(0);

        return unit;
    }

    private static int activeArraySize(int program, String name) {
        int count = GL20C.glGetProgrami(program, GL20C.GL_ACTIVE_UNIFORMS);

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer size = stack.mallocInt(1);
            IntBuffer type = stack.mallocInt(1);

            for (int i = 0; i < count; i++) {
                String uniform = GL20C.glGetActiveUniform(program, i, size, type);

                if (uniform.equals(name) || uniform.equals(name + "[0]")) {
                    return size.get(0);
                }
            }
        }

        return 0;
    }

    private static PushConstant[] parsePushConstants(int program, String source, RenderPipeline info) {
        if (info.getPushConstantSize() <= 0) {
            return new PushConstant[0];
        }

        Matcher block = PUSH_CONSTANT_BLOCK.matcher(source);

        if (!block.find()) {
            throw new RuntimeException("Pipeline " + info + " declares push constants but no push_constant block was found in its shaders");
        }

        List<PushConstant> constants = new ArrayList<>();
        Matcher member = MEMBER.matcher(block.group(1));
        int offset = 0;

        Object2IntOpenHashMap<String> activeTypes = activeUniformTypes(program);

        while (member.find()) {
            String type = member.group(1);
            String name = member.group(2);

            int size = sizeOf(type);
            int alignment = alignmentOf(type);
            offset = (offset + alignment - 1) & -alignment;

            int location = GL20C.glGetUniformLocation(program, name);
            int glType = activeTypes.getOrDefault(name, -1);

            if (location >= 0 && glType != -1) {
                constants.add(new PushConstant(name, offset, location, glType));
            }

            offset += size;
        }

        return constants.toArray(new PushConstant[0]);
    }

    private static Object2IntOpenHashMap<String> activeUniformTypes(int program) {
        Object2IntOpenHashMap<String> types = new Object2IntOpenHashMap<>();
        int count = GL20C.glGetProgrami(program, GL20C.GL_ACTIVE_UNIFORMS);

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer size = stack.mallocInt(1);
            IntBuffer type = stack.mallocInt(1);

            for (int i = 0; i < count; i++) {
                String name = GL20C.glGetActiveUniform(program, i, size, type);
                types.put(name, type.get(0));
            }
        }

        return types;
    }

    private static int sizeOf(String type) {
        return switch (type) {
            case "float", "int", "uint", "bool" -> 4;
            case "vec2", "ivec2", "uvec2" -> 8;
            case "vec3", "ivec3", "uvec3" -> 12;
            case "vec4", "ivec4", "uvec4" -> 16;
            case "mat4" -> 64;
            default -> throw new IllegalArgumentException("Unsupported push constant type " + type);
        };
    }

    private static int alignmentOf(String type) {
        return switch (type) {
            case "float", "int", "uint", "bool" -> 4;
            case "vec2", "ivec2", "uvec2" -> 8;
            default -> 16;
        };
    }

    private static int compileShader(int type, String source, RenderPipeline info) {
        int shader = GL20C.glCreateShader(type);
        GL20C.glShaderSource(shader, source);
        GL20C.glCompileShader(shader);

        String log = GL20C.glGetShaderInfoLog(shader);

        if (GL20C.glGetShaderi(shader, GL20C.GL_COMPILE_STATUS) != GL11C.GL_TRUE) {
            GL20C.glDeleteShader(shader);
            throw new RuntimeException("Failed to compile " + (type == GL20C.GL_VERTEX_SHADER ? "vertex" : "fragment") + " shader for pipeline " + info + ": " + log + "\n" + source);
        }

        if (!log.isBlank()) {
            LOGGER.warn("Shader compile log for {}: {}", info, log);
        }

        return shader;
    }

    public int program() {
        return this.program;
    }

    int vertexArray() {
        if (this.vertexArray == 0) {
            this.vertexArray = GL30C.glGenVertexArrays();
            GlVertexSetup.setupFormat(this.device.caps(), this.vertexArray, this.vertexFormat, this.attributeLocations);
        }

        return this.vertexArray;
    }

    @Override
    public RenderPipeline info() {
        return this.info;
    }

    @Override
    public boolean isValid() {
        return this.valid;
    }

    void delete() {
        if (this.vertexArray != 0) {
            GL30C.glDeleteVertexArrays(this.vertexArray);
            this.vertexArray = 0;
        }

        GL20C.glDeleteProgram(this.program);
    }

    record Binding(UniformType type, int unitOrBinding, int location, int internalFormat, int arrayLength) {
    }

    record PushConstant(String name, int offset, int location, int glType) {
    }
}
