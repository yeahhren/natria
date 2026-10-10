package net.caffeinemc.mods.sodium.client.render.immediate.capture;

import net.caffeinemc.mods.sodium.client.gpu.backend.gl.GlStateSnapshot;
import net.caffeinemc.mods.sodium.client.render.immediate.QuadRenderer;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidModel;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidTextures;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidGeometry;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.retainment.RetainedSet;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.ARBDrawInstanced;
import org.lwjgl.opengl.ARBInstancedArrays;
import org.lwjgl.opengl.ARBDrawElementsBaseVertex;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;
import java.util.List;

public class CaptureRenderer {
    private static final String VERTEX_SHADER = """
            #version 120

            attribute vec3 a_Position;
            attribute vec2 a_TexCoord;
            attribute vec4 a_Color;
            attribute vec4 a_Overlay;
            attribute vec2 a_LightCoord;
            attribute float a_AlphaRef;
            attribute vec4 a_Flags;

            uniform mat4 u_Projection;
            uniform float u_FogRadial;

            varying vec2 v_TexCoord;
            varying vec4 v_Color;
            varying vec4 v_Overlay;
            varying vec2 v_LightCoord;
            varying float v_AlphaRef;
            varying vec4 v_Flags;
            varying float v_FogDistance;

            void main() {
                gl_Position = u_Projection * vec4(a_Position, 1.0);

                v_TexCoord = a_TexCoord;
                v_Color = a_Color;
                v_Overlay = a_Overlay;
                v_LightCoord = a_LightCoord;
                v_AlphaRef = a_AlphaRef;
                v_Flags = a_Flags;
                v_FogDistance = u_FogRadial > 0.5 ? length(a_Position) : abs(a_Position.z);
            }
            """;

    private static final String INSTANCED_VERTEX_SHADER = """
            attribute vec3 a_Position;
            attribute vec2 a_TexCoord;
            attribute vec3 a_Normal;
            attribute vec4 a_VertexColor;

            uniform vec4 u_Instances[NATRIA_INSTANCE_VECTORS];
            uniform mat4 u_Projection;
            uniform float u_FogRadial;
            uniform vec3 u_Light0;
            uniform vec3 u_Light1;

            varying vec2 v_TexCoord;
            varying vec4 v_Color;
            varying vec4 v_Overlay;
            varying vec2 v_LightCoord;
            varying float v_AlphaRef;
            varying vec4 v_Flags;
            varying float v_FogDistance;

            void main() {
                int base = gl_InstanceIDARB * 7;
                vec4 row0 = u_Instances[base];
                vec4 row1 = u_Instances[base + 1];
                vec4 row2 = u_Instances[base + 2];
                vec4 extra = u_Instances[base + 6];

                vec4 position = vec4(a_Position, 1.0);
                vec3 eye = vec3(dot(row0, position), dot(row1, position), dot(row2, position));
                gl_Position = u_Projection * vec4(eye, 1.0);

                vec4 color = u_Instances[base + 3] * a_VertexColor;
                float bits = extra.w;

                if (mod(bits, 2.0) > 0.5) {
                    vec3 normal = vec3(dot(row0.xyz, a_Normal), dot(row1.xyz, a_Normal), dot(row2.xyz, a_Normal));
                    float length2 = dot(normal, normal);

                    if (length2 > 0.0) {
                        normal *= inversesqrt(length2);
                    }

                    float factor = 0.4;

                    if (mod(floor(bits * 0.5), 2.0) > 0.5) {
                        factor += 0.6 * max(0.0, dot(normal, u_Light0));
                    }

                    if (bits > 3.5) {
                        factor += 0.6 * max(0.0, dot(normal, u_Light1));
                    }

                    color.rgb = min(color.rgb * factor, vec3(1.0));
                }

                v_TexCoord = a_TexCoord;
                v_Color = color;
                v_Overlay = u_Instances[base + 4];
                v_LightCoord = extra.xy;
                v_AlphaRef = extra.z;
                v_Flags = u_Instances[base + 5];
                v_FogDistance = u_FogRadial > 0.5 ? length(eye) : abs(eye.z);
            }
            """;

    private static final String CUBOID_VERTEX_SHADER = """
            #version 120

            attribute vec3 a_Corner;
            attribute vec3 a_CoefficientsU;
            attribute vec3 a_CoefficientsV;
            attribute vec3 a_Normal;
            attribute vec4 a_Row0;
            attribute vec4 a_Row1;
            attribute vec4 a_Row2;
            attribute vec4 a_Min;
            attribute vec4 a_Max;
            attribute vec4 a_Size;
            attribute vec4 a_Uv;
            attribute vec4 a_InstanceColor;
            attribute vec4 a_InstanceOverlay;
            attribute vec4 a_InstanceFlags;
            attribute vec2 a_InstanceLight;

            uniform mat4 u_Projection;
            uniform float u_FogRadial;
            uniform vec3 u_Light0;
            uniform vec3 u_Light1;

            varying vec2 v_TexCoord;
            varying vec4 v_Color;
            varying vec4 v_Overlay;
            varying vec2 v_LightCoord;
            varying float v_AlphaRef;
            varying vec4 v_Flags;
            varying float v_FogDistance;
            varying float v_Layer;

            void main() {
                vec4 position = vec4(mix(a_Min.xyz, a_Max.xyz, a_Corner), 1.0);
                vec3 eye = vec3(dot(a_Row0, position), dot(a_Row1, position), dot(a_Row2, position));
                gl_Position = u_Projection * vec4(eye, 1.0);

                vec4 color = a_InstanceColor;
                float bits = a_Size.w;

                if (mod(bits, 2.0) > 0.5) {
                    vec3 normal = vec3(dot(a_Row0.xyz, a_Normal), dot(a_Row1.xyz, a_Normal), dot(a_Row2.xyz, a_Normal));
                    float length2 = dot(normal, normal);

                    if (length2 > 0.0) {
                        normal *= inversesqrt(length2);
                    }

                    float factor = 0.4;

                    if (mod(floor(bits * 0.5), 2.0) > 0.5) {
                        factor += 0.6 * max(0.0, dot(normal, u_Light0));
                    }

                    if (bits > 3.5) {
                        factor += 0.6 * max(0.0, dot(normal, u_Light1));
                    }

                    color.rgb = min(color.rgb * factor, vec3(1.0));
                }

                v_TexCoord = vec2(a_Uv.x + dot(a_CoefficientsU, a_Size.xyz), a_Uv.y + dot(a_CoefficientsV, a_Size.xyz)) * a_Uv.zw;
                v_Color = color;
                v_Overlay = a_InstanceOverlay;
                v_LightCoord = a_InstanceLight;
                v_AlphaRef = a_Min.w;
                v_Flags = a_InstanceFlags;
                v_FogDistance = u_FogRadial > 0.5 ? length(eye) : abs(eye.z);
                v_Layer = a_Max.w;
            }
            """;

    private static final String PARTICLE_VERTEX_SHADER = """
            #version 120

            attribute vec2 a_Corner;
            attribute vec4 a_Particle;
            attribute vec4 a_ParticleUv;
            attribute vec4 a_ParticleColor;
            attribute vec2 a_ParticleLight;

            uniform mat4 u_ModelView;
            uniform mat4 u_Projection;
            uniform vec3 u_AxisA;
            uniform vec3 u_AxisB;
            uniform float u_FogRadial;
            uniform float u_AlphaRef;
            uniform vec4 u_Flags;

            varying vec2 v_TexCoord;
            varying vec4 v_Color;
            varying vec4 v_Overlay;
            varying vec2 v_LightCoord;
            varying float v_AlphaRef;
            varying vec4 v_Flags;
            varying float v_FogDistance;

            void main() {
                vec3 position = a_Particle.xyz + (a_Corner.x * u_AxisA + a_Corner.y * u_AxisB) * a_Particle.w;
                vec4 eye = u_ModelView * vec4(position, 1.0);
                gl_Position = u_Projection * eye;

                v_TexCoord = vec2(mix(a_ParticleUv.z, a_ParticleUv.x, a_Corner.x * 0.5 + 0.5), mix(a_ParticleUv.w, a_ParticleUv.y, a_Corner.y * 0.5 + 0.5));
                v_Color = a_ParticleColor;
                v_Overlay = vec4(0.0);
                v_LightCoord = a_ParticleLight;
                v_AlphaRef = u_AlphaRef;
                v_Flags = u_Flags;
                v_FogDistance = u_FogRadial > 0.5 ? length(eye.xyz) : abs(eye.z);
            }
            """;

    private static final String FRAGMENT_SHADER_BODY = """
            uniform sampler2D u_Textures[7];
            uniform sampler2D u_Lightmap;
            uniform vec4 u_FogParams;
            uniform vec3 u_FogColor;
            uniform float u_Premultiply;

            varying vec2 v_TexCoord;
            varying vec4 v_Color;
            varying vec4 v_Overlay;
            varying vec2 v_LightCoord;
            varying float v_AlphaRef;
            varying vec4 v_Flags;
            varying float v_FogDistance;

            #ifdef NATRIA_ARRAY
            uniform sampler2DArray u_Array;
            varying float v_Layer;
            #endif

            vec4 sampleSlot(float slot, vec2 uv) {
            #if defined(NATRIA_ARRAY)
                return texture2DArray(u_Array, vec3(uv, v_Layer));
            #elif defined(NATRIA_SLOTS)
                vec2 dx = dFdx(uv);
                vec2 dy = dFdy(uv);

                if (slot < 0.5) {
                    return texture2DGradARB(u_Textures[0], uv, dx, dy);
                } else if (slot < 1.5) {
                    return texture2DGradARB(u_Textures[1], uv, dx, dy);
                } else if (slot < 2.5) {
                    return texture2DGradARB(u_Textures[2], uv, dx, dy);
                } else if (slot < 3.5) {
                    return texture2DGradARB(u_Textures[3], uv, dx, dy);
                } else if (slot < 4.5) {
                    return texture2DGradARB(u_Textures[4], uv, dx, dy);
                } else if (slot < 5.5) {
                    return texture2DGradARB(u_Textures[5], uv, dx, dy);
                }

                return texture2DGradARB(u_Textures[6], uv, dx, dy);
            #else
                return texture2D(u_Textures[0], uv);
            #endif
            }

            void main() {
                vec4 color = v_Color;
                float mode = floor(v_Flags.z * 3.0 + 0.5);
                float encoded = floor(v_Flags.w * 255.0 + 0.5);
                float slot = floor(encoded / 32.0);
                bool premultiplied = mod(floor(encoded / 16.0), 2.0) > 0.5;
                bool overlay = mode == 1.0 || mode == 3.0;
                bool opaque = mode >= 2.0;

                if (v_Flags.x > 0.5) {
                    vec4 texel = sampleSlot(slot, v_TexCoord);
                    color.rgb *= texel.rgb;
                    color.a = overlay ? texel.a : color.a * texel.a;
                }

                if (overlay) {
                    color.rgb = mix(color.rgb, v_Overlay.rgb, v_Overlay.a);
                }

                if (v_Flags.y > 0.5) {
                    color *= texture2D(u_Lightmap, v_LightCoord);
                }

                if (v_AlphaRef >= 0.0 && color.a <= v_AlphaRef) {
                    discard;
                }

                if (u_FogParams.w > 0.5) {
                    float factor;

                    if (u_FogParams.w < 1.5) {
                        factor = (u_FogParams.y - v_FogDistance) / (u_FogParams.y - u_FogParams.x);
                    } else if (u_FogParams.w < 2.5) {
                        factor = exp(-u_FogParams.z * v_FogDistance);
                    } else {
                        float scaled = u_FogParams.z * v_FogDistance;
                        factor = exp(-scaled * scaled);
                    }

                    color.rgb = mix(u_FogColor, color.rgb, clamp(factor, 0.0, 1.0));
                }

                if (opaque) {
                    color.a = 1.0;
                }

                if (u_Premultiply > 0.5 && !premultiplied) {
                    color.rgb *= color.a;
                }

                gl_FragColor = color;
            }
            """;

    private static final int ATTRIBUTE_POSITION = 0;
    private static final int ATTRIBUTE_TEX_COORD = 1;
    private static final int ATTRIBUTE_COLOR = 2;
    private static final int ATTRIBUTE_OVERLAY = 3;
    private static final int ATTRIBUTE_LIGHT_COORD = 4;
    private static final int ATTRIBUTE_ALPHA_REF = 5;
    private static final int ATTRIBUTE_FLAGS = 6;

    private static final GlStateSnapshot SNAPSHOT = new GlStateSnapshot();
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);

    private static int program;
    private static StreamBuffer stream;
    private static long staging;
    private static int stagingCapacity;
    private static boolean failed;

    private static int uniformProjection;
    private static int uniformFogRadial;
    private static int uniformFogParams;
    private static int uniformFogColor;
    private static int uniformPremultiply;

    private static final int[] SLOT_UNITS = { 0, 2, 3, 4, 5, 6, 7 };
    private static final int[] RESTORE_FILTERS = new int[CaptureBatch.MAX_SLOTS];

    private static boolean radialFog;

    public static boolean isAvailable() {
        if (program == 0 && !failed) {
            try {
                create();
            } catch (RuntimeException e) {
                failed = true;
                Capturer.LOGGER.error("Failed to create the immediate batching program, falling back to vanilla rendering", e);
            }
        }

        return program != 0;
    }

    private static void create() {
        int vertex = compile(GL20.GL_VERTEX_SHADER, VERTEX_SHADER);
        boolean slots = GL.getCapabilities().GL_ARB_shader_texture_lod;
        String header = slots
                ? "#version 120\n#extension GL_ARB_shader_texture_lod : require\n#define NATRIA_SLOTS\n"
                : "#version 120\n";
        int fragment = compile(GL20.GL_FRAGMENT_SHADER, header + FRAGMENT_SHADER_BODY);
        CaptureBatch.slotLimit = slots ? CaptureBatch.MAX_SLOTS : 1;

        int handle = GL20.glCreateProgram();
        GL20.glAttachShader(handle, vertex);
        GL20.glAttachShader(handle, fragment);
        GL20.glBindAttribLocation(handle, ATTRIBUTE_POSITION, "a_Position");
        GL20.glBindAttribLocation(handle, ATTRIBUTE_TEX_COORD, "a_TexCoord");
        GL20.glBindAttribLocation(handle, ATTRIBUTE_COLOR, "a_Color");
        GL20.glBindAttribLocation(handle, ATTRIBUTE_OVERLAY, "a_Overlay");
        GL20.glBindAttribLocation(handle, ATTRIBUTE_LIGHT_COORD, "a_LightCoord");
        GL20.glBindAttribLocation(handle, ATTRIBUTE_ALPHA_REF, "a_AlphaRef");
        GL20.glBindAttribLocation(handle, ATTRIBUTE_FLAGS, "a_Flags");
        GL20.glLinkProgram(handle);

        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);

        if (GL20.glGetProgrami(handle, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) {
            String log = GL20.glGetProgramInfoLog(handle);
            GL20.glDeleteProgram(handle);
            throw new RuntimeException("Failed to link program: " + log);
        }

        uniformProjection = GL20.glGetUniformLocation(handle, "u_Projection");
        uniformFogRadial = GL20.glGetUniformLocation(handle, "u_FogRadial");
        uniformFogParams = GL20.glGetUniformLocation(handle, "u_FogParams");
        uniformFogColor = GL20.glGetUniformLocation(handle, "u_FogColor");
        uniformPremultiply = GL20.glGetUniformLocation(handle, "u_Premultiply");

        GL20.glUseProgram(handle);
        for (int i = 0; i < CaptureBatch.MAX_SLOTS; i++) {
            int location = GL20.glGetUniformLocation(handle, "u_Textures[" + i + "]");

            if (location >= 0) {
                GL20.glUniform1i(location, SLOT_UNITS[i]);
            }
        }
        GL20.glUniform1i(GL20.glGetUniformLocation(handle, "u_Lightmap"), 1);
        GL20.glUseProgram(0);

        radialFog = GL.getCapabilities().GL_NV_fog_distance;

        try {
            createInstanced(header);
        } catch (RuntimeException e) {
            instancedProgram = 0;
            Capturer.LOGGER.warn("Instanced rendering is unavailable, entity geometry will be transformed on the CPU", e);
        }

        try {
            createParticle(header);
        } catch (RuntimeException e) {
            particleProgram = 0;
            Capturer.LOGGER.warn("Particle instancing is unavailable, particles will be batched as vertices", e);
        }

        try {
            createCuboid(header);
        } catch (RuntimeException e) {
            cuboidProgram = 0;
            Capturer.LOGGER.warn("Cuboid instancing is unavailable, entity models will use per-part instancing", e);
        }
        stream = new StreamBuffer(16L << 20);
        program = handle;
    }

    private static final String[] INSTANCED_ATTRIBUTES = {
            "a_Position", "a_TexCoord", "a_Normal", "a_VertexColor"
    };

    private static final int ARENA_STRIDE = 36;

    private static int instancedProgram;
    private static boolean modernInstancing;
    private static int instancedProjection;
    private static int instancedFogRadial;
    private static int instancedFogParams;
    private static int instancedFogColor;
    private static int instancedPremultiply;
    private static int instancedLight0;
    private static int instancedLight1;

    private static int arenaBuffer;
    private static int arenaCapacity;
    private static int arenaUsed;
    private static int arenaGeneration;
    private static int instancedInstances;
    private static int instanceLimit;
    private static boolean baseVertex;

    public static boolean isInstancingAvailable() {
        return instancedProgram != 0;
    }

    private static final String[] PARTICLE_ATTRIBUTES = {
            "a_Corner", "a_Particle", "a_ParticleUv", "a_ParticleColor", "a_ParticleLight"
    };

    private static int particleProgram;
    private static boolean particleModernDraw;
    private static int particleModelView;
    private static int particleProjection;
    private static int particleAxisA;
    private static int particleAxisB;
    private static int particleFogRadial;
    private static int particleFogParams;
    private static int particleFogColor;
    private static int particlePremultiply;
    private static int particleAlphaRef;
    private static int particleFlags;
    private static int particleCornerBuffer;

    public static boolean isParticleInstancingAvailable() {
        return particleProgram != 0;
    }

    private static void createParticle(String fragmentHeader) {
        var caps = GL.getCapabilities();

        if (!caps.OpenGL31 && !caps.GL_ARB_draw_instanced) {
            throw new IllegalStateException("Instanced drawing is not supported");
        }

        if (!caps.OpenGL33 && !caps.GL_ARB_instanced_arrays) {
            throw new IllegalStateException("Instanced vertex attributes are not supported");
        }

        particleModernDraw = caps.OpenGL31;
        modernDivisor = caps.OpenGL33;

        int vertex = compile(GL20.GL_VERTEX_SHADER, PARTICLE_VERTEX_SHADER);
        int fragment = compile(GL20.GL_FRAGMENT_SHADER, fragmentHeader + FRAGMENT_SHADER_BODY);

        int handle = GL20.glCreateProgram();
        GL20.glAttachShader(handle, vertex);
        GL20.glAttachShader(handle, fragment);

        for (int i = 0; i < PARTICLE_ATTRIBUTES.length; i++) {
            GL20.glBindAttribLocation(handle, i, PARTICLE_ATTRIBUTES[i]);
        }

        GL20.glLinkProgram(handle);
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);

        if (GL20.glGetProgrami(handle, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) {
            String log = GL20.glGetProgramInfoLog(handle);
            GL20.glDeleteProgram(handle);
            throw new RuntimeException("Failed to link particle program: " + log);
        }

        particleModelView = GL20.glGetUniformLocation(handle, "u_ModelView");
        particleProjection = GL20.glGetUniformLocation(handle, "u_Projection");
        particleAxisA = GL20.glGetUniformLocation(handle, "u_AxisA");
        particleAxisB = GL20.glGetUniformLocation(handle, "u_AxisB");
        particleFogRadial = GL20.glGetUniformLocation(handle, "u_FogRadial");
        particleFogParams = GL20.glGetUniformLocation(handle, "u_FogParams");
        particleFogColor = GL20.glGetUniformLocation(handle, "u_FogColor");
        particlePremultiply = GL20.glGetUniformLocation(handle, "u_Premultiply");
        particleAlphaRef = GL20.glGetUniformLocation(handle, "u_AlphaRef");
        particleFlags = GL20.glGetUniformLocation(handle, "u_Flags");

        GL20.glUseProgram(handle);

        for (int i = 0; i < CaptureBatch.MAX_SLOTS; i++) {
            int location = GL20.glGetUniformLocation(handle, "u_Textures[" + i + "]");

            if (location >= 0) {
                GL20.glUniform1i(location, SLOT_UNITS[i]);
            }
        }

        GL20.glUniform1i(GL20.glGetUniformLocation(handle, "u_Lightmap"), 1);
        GL20.glUseProgram(0);

        float[] corners = { -1.0F, -1.0F, -1.0F, 1.0F, 1.0F, 1.0F, 1.0F, -1.0F };

        particleCornerBuffer = GL15.glGenBuffers();
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, particleCornerBuffer);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, corners, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);

        particleProgram = handle;
    }

    private static void drawParticles(CaptureBatch batch, boolean premultiply, long base) {
        GL20.glUseProgram(particleProgram);

        MATRIX.clear();
        batch.modelView.get(MATRIX);
        GL20.glUniformMatrix4fv(particleModelView, false, MATRIX);
        MATRIX.clear();
        batch.projection.get(MATRIX);
        GL20.glUniformMatrix4fv(particleProjection, false, MATRIX);

        float[] axes = batch.particleAxes;
        GL20.glUniform3f(particleAxisA, axes[0], 0.0F, axes[2]);
        GL20.glUniform3f(particleAxisB, axes[3], axes[1], axes[4]);

        CaptureState key = batch.key;
        GL20.glUniform1f(particleFogRadial, radialFog ? 1.0F : 0.0F);
        GL20.glUniform4f(particleFogParams, key.fogStart, key.fogEnd, key.fogDensity, fogModeIndex(key.fogMode));
        GL20.glUniform3f(particleFogColor, key.fogRed, key.fogGreen, key.fogBlue);
        GL20.glUniform1f(particlePremultiply, premultiply ? 1.0F : 0.0F);
        GL20.glUniform1f(particleAlphaRef, batch.particleAlphaRef);

        int flags = batch.particleFlags;
        GL20.glUniform4f(particleFlags, (flags & 0xFF) / 255.0F, ((flags >>> 8) & 0xFF) / 255.0F, ((flags >>> 16) & 0xFF) / 255.0F, (flags >>> 24) / 255.0F);

        for (int i = 0; i < PARTICLE_ATTRIBUTES.length; i++) {
            GL20.glEnableVertexAttribArray(i);
        }

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, particleCornerBuffer);
        GL20.glVertexAttribPointer(0, 2, GL11.GL_FLOAT, false, 8, 0L);

        int stride = CaptureBatch.PARTICLE_STRIDE;

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, stream.handle());
        GL20.glVertexAttribPointer(1, 4, GL11.GL_FLOAT, false, stride, base);
        GL20.glVertexAttribPointer(2, 4, GL11.GL_FLOAT, false, stride, base + 16);
        GL20.glVertexAttribPointer(3, 4, GL11.GL_UNSIGNED_BYTE, true, stride, base + 32);
        GL20.glVertexAttribPointer(4, 2, GL11.GL_UNSIGNED_SHORT, true, stride, base + 36);

        for (int i = 1; i < PARTICLE_ATTRIBUTES.length; i++) {
            setDivisor(i, 1);
        }

        QuadRenderer.bindFor(1);

        if (particleModernDraw) {
            GL31.glDrawElementsInstanced(GL11.GL_TRIANGLES, 6, GL11.GL_UNSIGNED_INT, 0L, batch.particleCount);
        } else {
            ARBDrawInstanced.glDrawElementsInstancedARB(GL11.GL_TRIANGLES, 6, GL11.GL_UNSIGNED_INT, 0L, batch.particleCount);
        }

        for (int i = 1; i < PARTICLE_ATTRIBUTES.length; i++) {
            setDivisor(i, 0);
        }

        for (int i = 0; i < PARTICLE_ATTRIBUTES.length; i++) {
            GL20.glDisableVertexAttribArray(i);
        }
    }

    private static final String[] CUBOID_ATTRIBUTES = {
            "a_Corner", "a_CoefficientsU", "a_CoefficientsV", "a_Normal",
            "a_Row0", "a_Row1", "a_Row2", "a_Min", "a_Max", "a_Size", "a_Uv",
            "a_InstanceColor", "a_InstanceOverlay", "a_InstanceFlags", "a_InstanceLight"
    };

    private static final int CUBOID_MESH_ATTRIBUTES = 4;
    private static final int CUBOID_MESH_STRIDE = 48;
    private static final int CUBOID_INDICES = 36;

    private static int cuboidProgram;
    private static boolean cuboidModernDraw;
    private static boolean modernDivisor;
    private static int cuboidArrayProgram;
    private static final int[] CUBOID_UNIFORMS = new int[6];
    private static final int[] CUBOID_ARRAY_UNIFORMS = new int[6];
    private static final int UNIFORM_PROJECTION = 0;
    private static final int UNIFORM_FOG_RADIAL = 1;
    private static final int UNIFORM_FOG_PARAMS = 2;
    private static final int UNIFORM_FOG_COLOR = 3;
    private static final int UNIFORM_LIGHT_0 = 4;
    private static final int UNIFORM_LIGHT_1 = 5;
    private static final int ARRAY_UNIT = 8;

    private static int cuboidMeshBuffer;

    public static boolean isCuboidInstancingAvailable() {
        return cuboidProgram != 0;
    }

    public static boolean isCuboidArrayAvailable() {
        return cuboidArrayProgram != 0;
    }

    private static int linkCuboid(String fragmentHeader, int[] uniforms) {
        int vertex = compile(GL20.GL_VERTEX_SHADER, CUBOID_VERTEX_SHADER);
        int fragment = compile(GL20.GL_FRAGMENT_SHADER, fragmentHeader + FRAGMENT_SHADER_BODY);

        int handle = GL20.glCreateProgram();
        GL20.glAttachShader(handle, vertex);
        GL20.glAttachShader(handle, fragment);

        for (int i = 0; i < CUBOID_ATTRIBUTES.length; i++) {
            GL20.glBindAttribLocation(handle, i, CUBOID_ATTRIBUTES[i]);
        }

        GL20.glLinkProgram(handle);
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);

        if (GL20.glGetProgrami(handle, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) {
            String log = GL20.glGetProgramInfoLog(handle);
            GL20.glDeleteProgram(handle);
            throw new RuntimeException("Failed to link cuboid program: " + log);
        }

        uniforms[UNIFORM_PROJECTION] = GL20.glGetUniformLocation(handle, "u_Projection");
        uniforms[UNIFORM_FOG_RADIAL] = GL20.glGetUniformLocation(handle, "u_FogRadial");
        uniforms[UNIFORM_FOG_PARAMS] = GL20.glGetUniformLocation(handle, "u_FogParams");
        uniforms[UNIFORM_FOG_COLOR] = GL20.glGetUniformLocation(handle, "u_FogColor");
        uniforms[UNIFORM_LIGHT_0] = GL20.glGetUniformLocation(handle, "u_Light0");
        uniforms[UNIFORM_LIGHT_1] = GL20.glGetUniformLocation(handle, "u_Light1");

        GL20.glUseProgram(handle);

        for (int i = 0; i < CaptureBatch.MAX_SLOTS; i++) {
            int location = GL20.glGetUniformLocation(handle, "u_Textures[" + i + "]");

            if (location >= 0) {
                GL20.glUniform1i(location, SLOT_UNITS[i]);
            }
        }

        GL20.glUniform1i(GL20.glGetUniformLocation(handle, "u_Lightmap"), 1);
        GL20.glUniform1f(GL20.glGetUniformLocation(handle, "u_Premultiply"), 0.0F);

        int array = GL20.glGetUniformLocation(handle, "u_Array");

        if (array >= 0) {
            GL20.glUniform1i(array, ARRAY_UNIT);
        }

        GL20.glUseProgram(0);

        return handle;
    }

    private static void createCuboid(String fragmentHeader) {
        var caps = GL.getCapabilities();

        if (!caps.OpenGL31 && !caps.GL_ARB_draw_instanced) {
            throw new IllegalStateException("Instanced drawing is not supported");
        }

        if (!caps.OpenGL33 && !caps.GL_ARB_instanced_arrays) {
            throw new IllegalStateException("Instanced vertex attributes are not supported");
        }

        int attributes = GL11.glGetInteger(GL20.GL_MAX_VERTEX_ATTRIBS);

        if (attributes < CUBOID_ATTRIBUTES.length) {
            throw new IllegalStateException("Not enough vertex attributes for cuboid instancing: " + attributes);
        }

        cuboidModernDraw = caps.OpenGL31;
        modernDivisor = caps.OpenGL33;

        int handle = linkCuboid(fragmentHeader, CUBOID_UNIFORMS);

        if (CuboidTextures.isSupported()) {
            try {
                cuboidArrayProgram = linkCuboid("#version 120\n#extension GL_EXT_texture_array : require\n#define NATRIA_ARRAY\n", CUBOID_ARRAY_UNIFORMS);
            } catch (RuntimeException e) {
                cuboidArrayProgram = 0;
                Capturer.LOGGER.warn("Texture arrays are unavailable, entity models will be grouped by texture", e);
            }
        }

        long size = 2L * CuboidModel.VERTICES * CUBOID_MESH_STRIDE;
        long mesh = MemoryUtil.nmemAlloc(size);

        try {
            for (int mirror = 0; mirror < 2; mirror++) {
                for (int i = 0; i < CuboidModel.VERTICES; i++) {
                    long pointer = mesh + (long) (mirror * CuboidModel.VERTICES + i) * CUBOID_MESH_STRIDE;

                    for (int axis = 0; axis < 3; axis++) {
                        int index = i * 3 + axis;
                        MemoryUtil.memPutFloat(pointer + axis * 4L, CuboidModel.CORNERS[mirror][index]);
                        MemoryUtil.memPutFloat(pointer + 12 + axis * 4L, CuboidModel.U_COEFFICIENTS[mirror][index]);
                        MemoryUtil.memPutFloat(pointer + 24 + axis * 4L, CuboidModel.V_COEFFICIENTS[mirror][index]);
                        MemoryUtil.memPutFloat(pointer + 36 + axis * 4L, CuboidModel.NORMALS[mirror][index]);
                    }
                }
            }

            cuboidMeshBuffer = GL15.glGenBuffers();
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, cuboidMeshBuffer);
            GL15.nglBufferData(GL15.GL_ARRAY_BUFFER, size, mesh, GL15.GL_STATIC_DRAW);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        } finally {
            MemoryUtil.nmemFree(mesh);
        }

        cuboidProgram = handle;
    }

    private static void createInstanced(String fragmentHeader) {
        var caps = GL.getCapabilities();
        modernInstancing = caps.OpenGL31;
        baseVertex = caps.OpenGL32 || caps.GL_ARB_draw_elements_base_vertex;

        if (!caps.GL_ARB_draw_instanced) {
            throw new IllegalStateException("Instanced drawing is not supported");
        }

        int components = GL11.glGetInteger(GL20.GL_MAX_VERTEX_UNIFORM_COMPONENTS);
        instanceLimit = Math.min(256, (components - 64) / (InstanceGroup.VECTORS * 4));

        if (instanceLimit < 8) {
            throw new IllegalStateException("Not enough vertex uniform components for instancing: " + components);
        }

        String vertexHeader = "#version 120\n#extension GL_ARB_draw_instanced : require\n#define NATRIA_INSTANCE_VECTORS " + (instanceLimit * InstanceGroup.VECTORS) + "\n";
        int vertex = compile(GL20.GL_VERTEX_SHADER, vertexHeader + INSTANCED_VERTEX_SHADER);
        int fragment = compile(GL20.GL_FRAGMENT_SHADER, fragmentHeader + FRAGMENT_SHADER_BODY);

        int handle = GL20.glCreateProgram();
        GL20.glAttachShader(handle, vertex);
        GL20.glAttachShader(handle, fragment);

        for (int i = 0; i < INSTANCED_ATTRIBUTES.length; i++) {
            GL20.glBindAttribLocation(handle, i, INSTANCED_ATTRIBUTES[i]);
        }

        GL20.glLinkProgram(handle);
        GL20.glDeleteShader(vertex);
        GL20.glDeleteShader(fragment);

        if (GL20.glGetProgrami(handle, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) {
            String log = GL20.glGetProgramInfoLog(handle);
            GL20.glDeleteProgram(handle);
            throw new RuntimeException("Failed to link instanced program: " + log);
        }

        instancedProjection = GL20.glGetUniformLocation(handle, "u_Projection");
        instancedFogRadial = GL20.glGetUniformLocation(handle, "u_FogRadial");
        instancedFogParams = GL20.glGetUniformLocation(handle, "u_FogParams");
        instancedFogColor = GL20.glGetUniformLocation(handle, "u_FogColor");
        instancedPremultiply = GL20.glGetUniformLocation(handle, "u_Premultiply");
        instancedLight0 = GL20.glGetUniformLocation(handle, "u_Light0");
        instancedLight1 = GL20.glGetUniformLocation(handle, "u_Light1");
        instancedInstances = GL20.glGetUniformLocation(handle, "u_Instances");

        GL20.glUseProgram(handle);

        for (int i = 0; i < CaptureBatch.MAX_SLOTS; i++) {
            int location = GL20.glGetUniformLocation(handle, "u_Textures[" + i + "]");

            if (location >= 0) {
                GL20.glUniform1i(location, SLOT_UNITS[i]);
            }
        }

        GL20.glUniform1i(GL20.glGetUniformLocation(handle, "u_Lightmap"), 1);
        GL20.glUniform1f(instancedPremultiply, 0.0F);
        GL20.glUseProgram(0);

        arenaBuffer = GL15.glGenBuffers();
        instancedProgram = handle;
    }

    private static void bindArena(long offset) {
        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, ARENA_STRIDE, offset);
        GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, ARENA_STRIDE, offset + 12);
        GL20.glVertexAttribPointer(2, 3, GL11.GL_FLOAT, false, ARENA_STRIDE, offset + 20);
        GL20.glVertexAttribPointer(3, 4, GL11.GL_UNSIGNED_BYTE, true, ARENA_STRIDE, offset + 32);
    }

    private static boolean ensureArena(List<InstanceGroup> groups) {
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, arenaBuffer);

        while (true) {
            boolean grown = false;

            for (InstanceGroup group : groups) {
                if (group.cuboid) {
                    continue;
                }

                CuboidGeometry geometry = group.geometry;

                if (geometry.arenaGeneration == arenaGeneration) {
                    continue;
                }

                int vertices = geometry.quadCount * 4;

                if (arenaUsed + vertices > arenaCapacity) {
                    arenaCapacity = Math.max(arenaCapacity * 2, Math.max(65536, vertices * 2));
                    arenaGeneration++;
                    arenaUsed = 0;
                    GL15.nglBufferData(GL15.GL_ARRAY_BUFFER, (long) arenaCapacity * ARENA_STRIDE, 0L, GL15.GL_STATIC_DRAW);
                    grown = true;
                    break;
                }

                long data = MemoryUtil.nmemAlloc((long) vertices * ARENA_STRIDE);

                try {
                    for (int i = 0; i < vertices; i++) {
                        long pointer = data + (long) i * ARENA_STRIDE;
                        int quad = i >> 2;

                        MemoryUtil.memPutFloat(pointer, geometry.positions[i * 3]);
                        MemoryUtil.memPutFloat(pointer + 4, geometry.positions[i * 3 + 1]);
                        MemoryUtil.memPutFloat(pointer + 8, geometry.positions[i * 3 + 2]);
                        MemoryUtil.memPutFloat(pointer + 12, geometry.texCoords[i * 2]);
                        MemoryUtil.memPutFloat(pointer + 16, geometry.texCoords[i * 2 + 1]);
                        MemoryUtil.memPutFloat(pointer + 20, geometry.normals[quad * 3]);
                        MemoryUtil.memPutFloat(pointer + 24, geometry.normals[quad * 3 + 1]);
                        MemoryUtil.memPutFloat(pointer + 28, geometry.normals[quad * 3 + 2]);
                        MemoryUtil.memPutInt(pointer + 32, geometry.colors != null ? geometry.colors[i] : 0xFFFFFFFF);
                    }

                    GL15.nglBufferSubData(GL15.GL_ARRAY_BUFFER, (long) arenaUsed * ARENA_STRIDE, (long) vertices * ARENA_STRIDE, data);
                } finally {
                    MemoryUtil.nmemFree(data);
                }

                geometry.arenaVertex = arenaUsed;
                geometry.arenaGeneration = arenaGeneration;
                arenaUsed += vertices;
            }

            if (!grown) {
                return true;
            }
        }
    }

    public static void drawInstanced(List<InstanceGroup> groups) {
        boolean geometry = false;
        boolean cuboids = false;

        for (InstanceGroup group : groups) {
            if (group.cuboid) {
                cuboids |= group.instanceCount + group.mirroredCount > 0;
            } else {
                geometry |= group.instanceCount > 0;
            }
        }

        geometry &= instancedProgram != 0;
        cuboids &= cuboidProgram != 0;

        if (!geometry && !cuboids) {
            return;
        }

        SNAPSHOT.capture();

        int cullMode = GlStateManager.CULL.mode;
        int previousTexture = GlStateManager.texture;

        GlStateManager.ALPHA_TEST.state.setEnabled(false);
        GlStateManager.BLEND.state.setEnabled(false);

        if (geometry) {
            drawGeometryGroups(groups);
        }

        if (cuboids) {
            drawCuboidGroups(groups);
        }

        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL20.glUseProgram(0);

        SNAPSHOT.restore(8);
        GlStateManager.cullFace(cullMode);
        GlStateManager.activeTexture(GLX.GL_TEXTURE0 + previousTexture);

        GlStateManager.Color color = GlStateManager.COLOR;

        if (color.r >= 0.0F) {
            GL11.glColor4f(color.r, color.g, color.b, color.a);
        }

        GL11.glNormal3f(CaptureFixedFunction.normalX, CaptureFixedFunction.normalY, CaptureFixedFunction.normalZ);
    }

    private static void drawGeometryGroups(List<InstanceGroup> groups) {
        int maxQuads = 0;

        for (InstanceGroup group : groups) {
            if (!group.cuboid && group.instanceCount > 0) {
                maxQuads = Math.max(maxQuads, group.geometry.quadCount);
            }
        }

        if (maxQuads == 0) {
            return;
        }

        ensureArena(groups);

        GL20.glUseProgram(instancedProgram);
        GL20.glUniform1f(instancedFogRadial, radialFog ? 1.0F : 0.0F);
        QuadRenderer.bindFor(maxQuads);

        for (int i = 0; i < INSTANCED_ATTRIBUTES.length; i++) {
            GL20.glEnableVertexAttribArray(i);
        }

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, arenaBuffer);

        if (baseVertex) {
            bindArena(0L);
        }

        resetGroupState();

        for (InstanceGroup group : groups) {
            if (group.cuboid || group.instanceCount == 0) {
                continue;
            }

            applyGroupState(group, instancedProjection, instancedLight0, instancedLight1, instancedFogParams, instancedFogColor);

            int arenaVertex = group.geometry.arenaVertex;

            if (!baseVertex) {
                bindArena((long) arenaVertex * ARENA_STRIDE);
            }

            int indexCount = group.geometry.quadCount * 6;

            for (int first = 0; first < group.instanceCount; first += instanceLimit) {
                int count = Math.min(instanceLimit, group.instanceCount - first);

                GL20.nglUniform4fv(instancedInstances, count * InstanceGroup.VECTORS, group.address + (long) first * InstanceGroup.STRIDE);

                if (baseVertex) {
                    if (modernInstancing) {
                        GL32.glDrawElementsInstancedBaseVertex(GL11.GL_TRIANGLES, indexCount, GL11.GL_UNSIGNED_INT, 0L, count, arenaVertex);
                    } else {
                        ARBDrawElementsBaseVertex.glDrawElementsInstancedBaseVertex(GL11.GL_TRIANGLES, indexCount, GL11.GL_UNSIGNED_INT, 0L, count, arenaVertex);
                    }
                } else if (modernInstancing) {
                    GL31.glDrawElementsInstanced(GL11.GL_TRIANGLES, indexCount, GL11.GL_UNSIGNED_INT, 0L, count);
                } else {
                    ARBDrawInstanced.glDrawElementsInstancedARB(GL11.GL_TRIANGLES, indexCount, GL11.GL_UNSIGNED_INT, 0L, count);
                }
            }

            restoreGroupFilters(group);
        }

        for (int i = 0; i < INSTANCED_ATTRIBUTES.length; i++) {
            GL20.glDisableVertexAttribArray(i);
        }
    }

    private static void drawCuboidGroups(List<InstanceGroup> groups) {
        int total = 0;

        for (InstanceGroup group : groups) {
            if (group.cuboid) {
                group.firstInstance = total;
                total += group.instanceCount + group.mirroredCount;
            }
        }

        QuadRenderer.bindFor(12);

        for (int i = 0; i < CUBOID_ATTRIBUTES.length; i++) {
            GL20.glEnableVertexAttribArray(i);
        }

        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, cuboidMeshBuffer);
        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, CUBOID_MESH_STRIDE, 0L);
        GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, CUBOID_MESH_STRIDE, 12L);
        GL20.glVertexAttribPointer(2, 3, GL11.GL_FLOAT, false, CUBOID_MESH_STRIDE, 24L);
        GL20.glVertexAttribPointer(3, 3, GL11.GL_FLOAT, false, CUBOID_MESH_STRIDE, 36L);

        long staging = stream.begin((long) total * InstanceGroup.CUBOID_STRIDE);

        for (InstanceGroup group : groups) {
            if (!group.cuboid) {
                continue;
            }

            long pointer = staging + (long) group.firstInstance * InstanceGroup.CUBOID_STRIDE;
            long normalBytes = (long) group.instanceCount * InstanceGroup.CUBOID_STRIDE;

            if (group.instanceCount > 0) {
                MemoryUtil.memCopy(group.address, pointer, normalBytes);
            }

            if (group.mirroredCount > 0) {
                MemoryUtil.memCopy(group.mirroredAddress, pointer + normalBytes, (long) group.mirroredCount * InstanceGroup.CUBOID_STRIDE);
            }
        }

        long base = stream.end();

        for (int i = CUBOID_MESH_ATTRIBUTES; i < CUBOID_ATTRIBUTES.length; i++) {
            setDivisor(i, 1);
        }

        drawCuboidPass(groups, base, false);

        if (cuboidArrayProgram != 0) {
            drawCuboidPass(groups, base, true);
        }

        stream.release();

        for (int i = CUBOID_MESH_ATTRIBUTES; i < CUBOID_ATTRIBUTES.length; i++) {
            setDivisor(i, 0);
        }

        for (int i = 0; i < CUBOID_ATTRIBUTES.length; i++) {
            GL20.glDisableVertexAttribArray(i);
        }
    }

    private static void drawCuboidPass(List<InstanceGroup> groups, long base, boolean arrays) {
        int[] uniforms = arrays ? CUBOID_ARRAY_UNIFORMS : CUBOID_UNIFORMS;
        boolean bound = false;
        int boundArray = -1;

        for (InstanceGroup group : groups) {
            if (!group.cuboid || group.instanceCount + group.mirroredCount == 0 || (group.arrayBucket >= 0) != arrays) {
                continue;
            }

            if (!bound) {
                GL20.glUseProgram(arrays ? cuboidArrayProgram : cuboidProgram);
                GL20.glUniform1f(uniforms[UNIFORM_FOG_RADIAL], radialFog ? 1.0F : 0.0F);
                resetGroupState();
                bound = true;
            }

            applyGroupState(group, uniforms[UNIFORM_PROJECTION], uniforms[UNIFORM_LIGHT_0], uniforms[UNIFORM_LIGHT_1],
                    uniforms[UNIFORM_FOG_PARAMS], uniforms[UNIFORM_FOG_COLOR]);

            if (arrays && group.arrayBucket != boundArray) {
                bindArray(CuboidTextures.arrayTexture(group.arrayBucket));
                boundArray = group.arrayBucket;
            }

            if (group.instanceCount > 0) {
                bindCuboidInstances(base, group.firstInstance);
                drawCuboids(0, group.instanceCount);
            }

            if (group.mirroredCount > 0) {
                bindCuboidInstances(base, group.firstInstance + group.instanceCount);
                drawCuboids(CUBOID_INDICES, group.mirroredCount);
            }

            restoreGroupFilters(group);
        }

        if (boundArray != -1) {
            bindArray(0);
        }
    }

    private static void bindArray(int texture) {
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + ARRAY_UNIT);
        GL11.glBindTexture(GL30C.GL_TEXTURE_2D_ARRAY, texture);
        GL13.glActiveTexture(GL13.GL_TEXTURE0 + GlStateManager.texture);
    }

    private static void bindCuboidInstances(long base, int firstInstance) {
        int stride = InstanceGroup.CUBOID_STRIDE;
        long offset = base + (long) firstInstance * stride;

        GL20.glVertexAttribPointer(4, 4, GL11.GL_FLOAT, false, stride, offset);
        GL20.glVertexAttribPointer(5, 4, GL11.GL_FLOAT, false, stride, offset + 16);
        GL20.glVertexAttribPointer(6, 4, GL11.GL_FLOAT, false, stride, offset + 32);
        GL20.glVertexAttribPointer(7, 4, GL11.GL_FLOAT, false, stride, offset + 48);
        GL20.glVertexAttribPointer(8, 4, GL11.GL_FLOAT, false, stride, offset + 64);
        GL20.glVertexAttribPointer(9, 4, GL11.GL_FLOAT, false, stride, offset + 80);
        GL20.glVertexAttribPointer(10, 4, GL11.GL_FLOAT, false, stride, offset + 96);
        GL20.glVertexAttribPointer(11, 4, GL11.GL_UNSIGNED_BYTE, true, stride, offset + 112);
        GL20.glVertexAttribPointer(12, 4, GL11.GL_UNSIGNED_BYTE, true, stride, offset + 116);
        GL20.glVertexAttribPointer(13, 4, GL11.GL_UNSIGNED_BYTE, true, stride, offset + 120);
        GL20.glVertexAttribPointer(14, 2, GL11.GL_UNSIGNED_SHORT, true, stride, offset + 124);
    }

    private static void drawCuboids(int firstIndex, int count) {
        long offset = (long) firstIndex * Integer.BYTES;

        if (cuboidModernDraw) {
            GL31.glDrawElementsInstanced(GL11.GL_TRIANGLES, CUBOID_INDICES, GL11.GL_UNSIGNED_INT, offset, count);
        } else {
            ARBDrawInstanced.glDrawElementsInstancedARB(GL11.GL_TRIANGLES, CUBOID_INDICES, GL11.GL_UNSIGNED_INT, offset, count);
        }
    }

    private static void setDivisor(int index, int divisor) {
        if (modernDivisor) {
            GL33.glVertexAttribDivisor(index, divisor);
        } else {
            ARBInstancedArrays.glVertexAttribDivisorARB(index, divisor);
        }
    }

    private static int lastProjection;
    private static int lastLights;
    private static int lastFogMode;
    private static float lastFogStart;
    private static float lastFogEnd;
    private static float lastFogDensity;
    private static float lastFogRed;
    private static float lastFogGreen;
    private static float lastFogBlue;

    private static void resetGroupState() {
        lastProjection = -1;
        lastLights = -1;
        lastFogMode = -1;
        lastFogStart = Float.NaN;
        lastFogEnd = Float.NaN;
        lastFogDensity = Float.NaN;
        lastFogRed = Float.NaN;
        lastFogGreen = Float.NaN;
        lastFogBlue = Float.NaN;
    }

    private static void applyGroupState(InstanceGroup group, int projection, int light0, int light1, int fogParams, int fogColor) {
        CaptureState key = group.key;

        if (key.projectionVersion != lastProjection) {
            MATRIX.clear();
            group.projection.get(MATRIX);
            GL20.glUniformMatrix4fv(projection, false, MATRIX);
            lastProjection = key.projectionVersion;
        }

        if (group.lightsVersion != lastLights) {
            GL20.glUniform3f(light0, group.light0.x, group.light0.y, group.light0.z);
            GL20.glUniform3f(light1, group.light1.x, group.light1.y, group.light1.z);
            lastLights = group.lightsVersion;
        }

        if (key.fogMode != lastFogMode || key.fogStart != lastFogStart || key.fogEnd != lastFogEnd || key.fogDensity != lastFogDensity) {
            GL20.glUniform4f(fogParams, key.fogStart, key.fogEnd, key.fogDensity, fogModeIndex(key.fogMode));
            lastFogMode = key.fogMode;
            lastFogStart = key.fogStart;
            lastFogEnd = key.fogEnd;
            lastFogDensity = key.fogDensity;
        }

        if (key.fogRed != lastFogRed || key.fogGreen != lastFogGreen || key.fogBlue != lastFogBlue) {
            GL20.glUniform3f(fogColor, key.fogRed, key.fogGreen, key.fogBlue);
            lastFogRed = key.fogRed;
            lastFogGreen = key.fogGreen;
            lastFogBlue = key.fogBlue;
        }

        GlStateManager.DEPTH.state.setEnabled(key.depthTest);

        if (key.depthTest) {
            GlStateManager.depthFunc(key.depthFunc);
        }

        GlStateManager.depthMask(key.depthMask);
        GlStateManager.CULL.state.setEnabled(key.cull);

        if (key.cull) {
            GlStateManager.cullFace(key.cullMode);
        }

        GlStateManager.colorMask((key.colorMask & 1) != 0, (key.colorMask & 2) != 0, (key.colorMask & 4) != 0, (key.colorMask & 8) != 0);
        GlStateManager.POLYGON_OFFSET.fill.setEnabled(key.polygonOffset);

        if (key.polygonOffset) {
            GlStateManager.polygonOffset(key.polygonOffsetFactor, key.polygonOffsetUnits);
        }

        if (key.lightmap != -1) {
            GlStateManager.activeTexture(GLX.GL_TEXTURE1);
            GlStateManager.bindTexture(key.lightmap);
        }

        for (int slot = 0; slot < group.slotCount; slot++) {
            GlStateManager.activeTexture(GLX.GL_TEXTURE0 + SLOT_UNITS[slot]);
            GlStateManager.bindTexture(group.slotTextures[slot]);
            RESTORE_FILTERS[slot] = applyFilter(group.slotTextures[slot], group.slotFilters[slot]);
        }
    }

    private static void restoreGroupFilters(InstanceGroup group) {
        for (int slot = 0; slot < group.slotCount; slot++) {
            if (RESTORE_FILTERS[slot] != -1) {
                GlStateManager.activeTexture(GLX.GL_TEXTURE0 + SLOT_UNITS[slot]);
                setFilter(RESTORE_FILTERS[slot]);
            }
        }
    }

    private static int compile(int type, String source) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);

        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) != GL11.GL_TRUE) {
            String log = GL20.glGetShaderInfoLog(shader);
            GL20.glDeleteShader(shader);
            throw new RuntimeException("Failed to compile shader: " + log);
        }

        return shader;
    }

    public static void draw(List<CaptureBatch> batches) {
        draw(batches, stream.handle(), true, GL15.GL_STREAM_DRAW);
    }

    public static int drawRetained(List<CaptureBatch> batches, boolean upload, int target) {
        if (target == 0) {
            target = GL15.glGenBuffers();
        }

        draw(batches, target, upload, GL15.GL_STATIC_DRAW);

        return target;
    }

    public static void drawRetainedInstanced(List<InstanceGroup> groups, boolean upload, RetainedSet set) {
        drawInstanced(groups);
    }

    private static void draw(List<CaptureBatch> batches, int target, boolean upload, int usage) {
        int totalVertices = 0;
        int quadVertices = 0;

        for (CaptureBatch batch : batches) {
            batch.firstVertex = totalVertices;
            totalVertices += (batch.vertexCount + 3) & ~3;

            if (!batch.key.lines) {
                quadVertices = Math.max(quadVertices, totalVertices);
            }
        }

        int totalBytes = totalVertices * CaptureBatch.STRIDE;
        boolean streaming = usage == GL15.GL_STREAM_DRAW;
        long uploadBytes = totalBytes;

        if (streaming) {
            for (CaptureBatch batch : batches) {
                if (batch.particleCount > 0) {
                    batch.particleOffset = uploadBytes;
                    uploadBytes += (long) batch.particleCount * CaptureBatch.PARTICLE_STRIDE;
                }
            }
        }

        if (uploadBytes == 0) {
            return;
        }

        SNAPSHOT.capture();

        int cullMode = GlStateManager.CULL.mode;
        int previousTexture = GlStateManager.texture;

        long base = 0L;

        if (streaming) {
            long pointer = stream.begin(uploadBytes);

            for (CaptureBatch batch : batches) {
                int size = batch.byteSize();

                if (size > 0) {
                    MemoryUtil.memCopy(batch.address, pointer + (long) batch.firstVertex * CaptureBatch.STRIDE, size);
                }

                if (batch.particleCount > 0) {
                    MemoryUtil.memCopy(batch.particleAddress, pointer + batch.particleOffset, (long) batch.particleCount * CaptureBatch.PARTICLE_STRIDE);
                }
            }

            base = stream.end();
        } else {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, target);
        }

        if (upload && !streaming && totalBytes > 0) {
            if (totalBytes > stagingCapacity) {
                stagingCapacity = Math.max(totalBytes, stagingCapacity * 2);
                staging = staging == 0L ? MemoryUtil.nmemAlloc(stagingCapacity) : MemoryUtil.nmemRealloc(staging, stagingCapacity);
            }

            for (CaptureBatch batch : batches) {
                int size = batch.byteSize();

                if (size > 0) {
                    MemoryUtil.memCopy(batch.address, staging + (long) batch.firstVertex * CaptureBatch.STRIDE, size);
                }
            }

            GL15.nglBufferData(GL15.GL_ARRAY_BUFFER, totalBytes, staging, usage);
        }

        GL20.glUseProgram(program);
        setupAttributes(base);

        if (quadVertices > 0) {
            QuadRenderer.bindFor(quadVertices / 4);
        }

        GL20.glUniform1f(uniformFogRadial, radialFog ? 1.0F : 0.0F);

        GlStateManager.ALPHA_TEST.state.setEnabled(false);

        int lastProjection = -1;
        int lastFogMode = -1;
        float lastFogStart = Float.NaN;
        float lastFogEnd = Float.NaN;
        float lastFogDensity = Float.NaN;
        float lastFogRed = Float.NaN;
        float lastFogGreen = Float.NaN;
        float lastFogBlue = Float.NaN;
        float lastLineWidth = -1.0F;
        boolean lastPremultiply = false;

        GL20.glUniform1f(uniformPremultiply, 0.0F);

        for (CaptureBatch batch : batches) {
            if (batch.vertexCount == 0 && batch.particleCount == 0) {
                continue;
            }

            CaptureState key = batch.key;

            if (key.projectionVersion != lastProjection) {
                MATRIX.clear();
                batch.projection.get(MATRIX);
                GL20.glUniformMatrix4fv(uniformProjection, false, MATRIX);
                lastProjection = key.projectionVersion;
            }

            if (key.fogMode != lastFogMode || key.fogStart != lastFogStart || key.fogEnd != lastFogEnd || key.fogDensity != lastFogDensity) {
                GL20.glUniform4f(uniformFogParams, key.fogStart, key.fogEnd, key.fogDensity, fogModeIndex(key.fogMode));
                lastFogMode = key.fogMode;
                lastFogStart = key.fogStart;
                lastFogEnd = key.fogEnd;
                lastFogDensity = key.fogDensity;
            }

            if (key.fogRed != lastFogRed || key.fogGreen != lastFogGreen || key.fogBlue != lastFogBlue) {
                GL20.glUniform3f(uniformFogColor, key.fogRed, key.fogGreen, key.fogBlue);
                lastFogRed = key.fogRed;
                lastFogGreen = key.fogGreen;
                lastFogBlue = key.fogBlue;
            }

            GlStateManager.BLEND.state.setEnabled(batch.blended);

            boolean premultiply = batch.blended && key.blendSrc == CaptureState.BLEND_STANDARD_SRC && key.blendDst == CaptureState.BLEND_STANDARD_DST;

            if (batch.blended) {
                if (premultiply) {
                    GlStateManager.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
                } else {
                    GlStateManager.blendFuncSeparate(key.blendSrc, key.blendDst, key.blendSrc, key.blendDst);
                }
            }

            if (premultiply != lastPremultiply) {
                GL20.glUniform1f(uniformPremultiply, premultiply ? 1.0F : 0.0F);
                lastPremultiply = premultiply;
            }

            GlStateManager.DEPTH.state.setEnabled(key.depthTest);

            if (key.depthTest) {
                GlStateManager.depthFunc(key.depthFunc);
            }

            GlStateManager.depthMask(key.depthMask);

            GlStateManager.CULL.state.setEnabled(key.cull);

            if (key.cull) {
                GlStateManager.cullFace(key.cullMode);
            }

            GlStateManager.colorMask((key.colorMask & 1) != 0, (key.colorMask & 2) != 0, (key.colorMask & 4) != 0, (key.colorMask & 8) != 0);

            GlStateManager.POLYGON_OFFSET.fill.setEnabled(key.polygonOffset);

            if (key.polygonOffset) {
                GlStateManager.polygonOffset(key.polygonOffsetFactor, key.polygonOffsetUnits);
            }

            if (key.lines && key.lineWidth != lastLineWidth) {
                GL11.glLineWidth(key.lineWidth);
                lastLineWidth = key.lineWidth;
            }

            if (key.lightmap != -1) {
                GlStateManager.activeTexture(GLX.GL_TEXTURE1);
                GlStateManager.bindTexture(key.lightmap);
            }

            for (int slot = 0; slot < batch.slotCount; slot++) {
                GlStateManager.activeTexture(GLX.GL_TEXTURE0 + SLOT_UNITS[slot]);
                GlStateManager.bindTexture(batch.slotTextures[slot]);
                RESTORE_FILTERS[slot] = applyFilter(batch.slotTextures[slot], batch.slotFilters[slot]);
            }

            if (batch.particleCount > 0) {
                if (streaming && particleProgram != 0) {
                    teardownAttributes();
                    drawParticles(batch, premultiply, base + batch.particleOffset);
                    GL20.glUseProgram(program);
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, target);
                    setupAttributes(base);

                    if (quadVertices > 0) {
                        QuadRenderer.bindFor(quadVertices / 4);
                    }
                }
            } else if (key.lines) {
                GL11.glDrawArrays(GL11.GL_LINES, batch.firstVertex, batch.vertexCount);
            } else {
                GL11.glDrawElements(GL11.GL_TRIANGLES, (batch.vertexCount / 4) * 6, GL11.GL_UNSIGNED_INT, (long) (batch.firstVertex / 4) * 6L * Integer.BYTES);
            }

            for (int slot = 0; slot < batch.slotCount; slot++) {
                if (RESTORE_FILTERS[slot] != -1) {
                    GlStateManager.activeTexture(GLX.GL_TEXTURE0 + SLOT_UNITS[slot]);
                    setFilter(RESTORE_FILTERS[slot]);
                }
            }
        }

        if (streaming) {
            stream.release();
        }

        if (lastLineWidth >= 0.0F) {
            GL11.glLineWidth(CaptureFixedFunction.lineWidth);
        }

        teardownAttributes();
        GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL20.glUseProgram(0);

        SNAPSHOT.restore(8);
        GlStateManager.cullFace(cullMode);
        GlStateManager.activeTexture(GLX.GL_TEXTURE0 + previousTexture);

        GlStateManager.Color color = GlStateManager.COLOR;

        if (color.r >= 0.0F) {
            GL11.glColor4f(color.r, color.g, color.b, color.a);
        }

        GL11.glNormal3f(CaptureFixedFunction.normalX, CaptureFixedFunction.normalY, CaptureFixedFunction.normalZ);
    }

    private static int applyFilter(int texture, int wanted) {
        if (wanted == -1) {
            return -1;
        }

        int current = CaptureFixedFunction.getTextureFilter(texture);

        if (current == -1 || current == wanted) {
            return -1;
        }

        setFilter(wanted);

        return current;
    }

    private static void setFilter(int filter) {
        boolean blur = (filter & 1) != 0;
        boolean mipmap = (filter & 2) != 0;
        int min = blur ? (mipmap ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_LINEAR) : (mipmap ? GL11.GL_NEAREST_MIPMAP_LINEAR : GL11.GL_NEAREST);
        int mag = blur ? GL11.GL_LINEAR : GL11.GL_NEAREST;

        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, min);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, mag);
    }

    private static float fogModeIndex(int mode) {
        return switch (mode) {
            case GL11.GL_LINEAR -> 1.0F;
            case GL11.GL_EXP -> 2.0F;
            case GL11.GL_EXP2 -> 3.0F;
            default -> 0.0F;
        };
    }

    private static void setupAttributes(long base) {
        int stride = CaptureBatch.STRIDE;

        GL20.glEnableVertexAttribArray(ATTRIBUTE_POSITION);
        GL20.glVertexAttribPointer(ATTRIBUTE_POSITION, 3, GL11.GL_FLOAT, false, stride, base);
        GL20.glEnableVertexAttribArray(ATTRIBUTE_TEX_COORD);
        GL20.glVertexAttribPointer(ATTRIBUTE_TEX_COORD, 2, GL11.GL_FLOAT, false, stride, base + 12);
        GL20.glEnableVertexAttribArray(ATTRIBUTE_COLOR);
        GL20.glVertexAttribPointer(ATTRIBUTE_COLOR, 4, GL11.GL_UNSIGNED_BYTE, true, stride, base + 20);
        GL20.glEnableVertexAttribArray(ATTRIBUTE_OVERLAY);
        GL20.glVertexAttribPointer(ATTRIBUTE_OVERLAY, 4, GL11.GL_UNSIGNED_BYTE, true, stride, base + 24);
        GL20.glEnableVertexAttribArray(ATTRIBUTE_LIGHT_COORD);
        GL20.glVertexAttribPointer(ATTRIBUTE_LIGHT_COORD, 2, GL11.GL_UNSIGNED_SHORT, true, stride, base + 28);
        GL20.glEnableVertexAttribArray(ATTRIBUTE_ALPHA_REF);
        GL20.glVertexAttribPointer(ATTRIBUTE_ALPHA_REF, 1, GL11.GL_FLOAT, false, stride, base + 32);
        GL20.glEnableVertexAttribArray(ATTRIBUTE_FLAGS);
        GL20.glVertexAttribPointer(ATTRIBUTE_FLAGS, 4, GL11.GL_UNSIGNED_BYTE, true, stride, base + 36);
    }

    private static void teardownAttributes() {
        for (int i = ATTRIBUTE_POSITION; i <= ATTRIBUTE_FLAGS; i++) {
            GL20.glDisableVertexAttribArray(i);
        }
    }
}
