package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import net.minecraft.resource.Identifier;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GlShaderLoader {
    private static final Pattern INCLUDE = Pattern.compile("^\\s*#\\s*(?:include|import)\\s+<([a-z0-9_.\\-]+):([a-z0-9_./\\-]+)>\\s*$", Pattern.MULTILINE);
    private static final Pattern VERSION = Pattern.compile("^\\s*#\\s*version\\s+[^\\n]*$", Pattern.MULTILINE);
    private static final Pattern SSO_EXTENSION = Pattern.compile("^\\s*#\\s*extension\\s+GL_ARB_separate_shader_objects\\s*:\\s*\\w+\\s*$", Pattern.MULTILINE);
    private static final Pattern VARYING_LOCATION_OUT = Pattern.compile("layout\\s*\\(\\s*location\\s*=\\s*\\d+\\s*\\)\\s*(?=(?:flat\\s+|smooth\\s+|noperspective\\s+)?out\\b)");
    private static final Pattern VARYING_LOCATION_IN = Pattern.compile("layout\\s*\\(\\s*location\\s*=\\s*\\d+\\s*\\)\\s*(?=(?:flat\\s+|smooth\\s+|noperspective\\s+)?in\\b)");

    public enum Stage {
        VERTEX("vsh"),
        FRAGMENT("fsh");

        final String extension;

        Stage(String extension) {
            this.extension = extension;
        }
    }

    public static String load(Identifier id, Stage stage, boolean legacy, List<String> defines) {
        String path = id.getPath() + "." + stage.extension;
        String source;

        if (legacy) {
            source = readResource(id.getNamespace(), "shaders/gl21/" + path);

            if (source == null) {
                throw new RuntimeException("Missing OpenGL 2.1 variant of shader " + id + " (" + stage + ")");
            }
        } else {
            source = readResource(id.getNamespace(), "shaders/" + path);
        }

        if (source == null) {
            throw new RuntimeException("Shader source not found: " + id + " (" + stage + ")");
        }

        String processed = resolveIncludes(source, legacy, new HashSet<>());

        return finish(processed, stage, legacy, defines);
    }

    private static String resolveIncludes(String source, boolean legacy, Set<String> included) {
        Matcher matcher = INCLUDE.matcher(source);
        StringBuilder builder = new StringBuilder();

        while (matcher.find()) {
            String namespace = matcher.group(1);
            String path = matcher.group(2);
            String key = namespace + ":" + path;
            String replacement = "";

            if (included.add(key)) {
                String include = readInclude(namespace, path, legacy);

                if (include == null) {
                    throw new RuntimeException("Shader include not found: " + key);
                }

                replacement = resolveIncludes(include, legacy, included);
            }

            matcher.appendReplacement(builder, Matcher.quoteReplacement(replacement));
        }

        matcher.appendTail(builder);

        return builder.toString();
    }

    @Nullable
    private static String readInclude(String namespace, String path, boolean legacy) {
        String source = null;

        if (legacy) {
            source = readResource(namespace, "shaders/gl21/include/" + path);

            if (source == null) {
                source = readResource("sodium", "shaders/gl21/include/" + namespace + "/" + path);
            }
        }

        if (source == null) {
            source = readResource(namespace, "shaders/include/" + path);
        }

        if (source == null) {
            source = readResource("sodium", "shaders/include/" + namespace + "/" + path);
        }

        return source;
    }

    private static String finish(String source, Stage stage, boolean legacy, List<String> defines) {
        String body = VERSION.matcher(source).replaceFirst("");
        StringBuilder header = new StringBuilder();

        if (legacy) {
            header.append("#version 120\n");
        } else {
            body = SSO_EXTENSION.matcher(body).replaceAll("");
            body = (stage == Stage.VERTEX ? VARYING_LOCATION_OUT : VARYING_LOCATION_IN).matcher(body).replaceAll("");
            header.append("#version 330 core\n");
        }

        for (String define : defines) {
            header.append("#define ").append(define).append('\n');
        }

        header.append("#line 1\n");

        return header + body;
    }

    @Nullable
    private static String readResource(String namespace, String path) {
        String resource = "/assets/" + namespace + "/" + path;

        try (InputStream stream = GlShaderLoader.class.getResourceAsStream(resource)) {
            if (stream == null) {
                return null;
            }

            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read shader resource " + resource, e);
        }
    }
}
