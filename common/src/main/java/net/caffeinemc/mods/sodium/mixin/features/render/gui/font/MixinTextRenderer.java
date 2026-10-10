package net.caffeinemc.mods.sodium.mixin.features.render.gui.font;

import net.caffeinemc.mods.sodium.client.render.immediate.text.BatchedTextRenderer;
import net.caffeinemc.mods.sodium.client.render.immediate.text.TextLayouts;
import net.caffeinemc.mods.sodium.client.util.LruMap;
import net.caffeinemc.mods.sodium.client.render.immediate.text.TextMesh;
import net.caffeinemc.mods.sodium.client.render.immediate.text.TextMeshIdentifier;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import org.lwjgl.system.MemoryUtil;

import net.minecraft.client.render.TextRenderer;
import net.minecraft.client.resource.manager.ResourceManager;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.texture.TextureManager;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.BufferUploader;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.resource.Identifier;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// TODO (for ren): trial instancing?
@Mixin(TextRenderer.class)
public abstract class MixinTextRenderer implements BatchedTextRenderer {
    @Shadow
    @Final
    private Identifier fontLocation;

    @Shadow
    @Final
    private TextureManager textureManager;

    @Shadow
    private float x;

    @Shadow
    private float y;

    @Shadow
    private int[] characterWidths;

    @Shadow
    private boolean unicode;

    @Shadow
    private byte[] glyphSizes;

    @Shadow
    private Identifier getFontPage(int page) {
        throw new AssertionError();
    }

    @Unique
    private final BufferBuilder sodium$batch = new BufferBuilder(16384);

    @Unique
    private final BufferUploader sodium$uploader = new BufferUploader();

    @Unique
    private Identifier sodium$batchTexture;

    @Unique
    private int sodium$deferred;

    @Unique
    private TextMesh.Builder sodium$recording;

    @Unique
    private final TextMeshIdentifier sodium$lookup = new TextMeshIdentifier();

    @Unique
    private int sodium$meshGeneration = -1;

    @Unique
    private final LruMap<TextMeshIdentifier, TextMesh> sodium$meshes = new LruMap<>(4096, true);

    @Unique
    private final LruMap<TextMeshIdentifier, Boolean> sodium$candidates = new LruMap<>(1024, false);

    @Shadow
    private boolean bidirectional;

    @Shadow
    public abstract int draw(String text, float x, float y, int color, boolean shadow);

    @Unique
    private int sodium$deferredSkipped;

    @Unique
    private boolean sodium$layoutOnly;

    @Shadow
    public abstract int getWidth(String text);

    @Override
    public void sodium$beginDeferred() {
        if (Capturer.isRegionActive()) {
            this.sodium$deferredSkipped++;
            return;
        }

        this.sodium$deferred++;
    }

    @Override
    public void sodium$endDeferred() {
        if (this.sodium$deferredSkipped > 0) {
            this.sodium$deferredSkipped--;
            return;
        }

        if (this.sodium$deferred > 0 && --this.sodium$deferred == 0) {
            this.sodium$flush();
        }
    }

    @Inject(method = "drawBasicGlyph", at = @At("HEAD"), cancellable = true)
    private void batchBasicGlyph(int index, boolean italic, CallbackInfoReturnable<Float> cir) {
        int u = index % 16 * 8;
        int v = index / 16 * 8;
        int skew = italic ? 1 : 0;
        int width = this.characterWidths[index];
        float extent = width - 0.01F;

        this.sodium$prepare(this.fontLocation);

        float u0 = u / 128.0F;
        float v0 = v / 128.0F;
        float u1 = (u + extent - 1.0F) / 128.0F;
        float v1 = (v + 7.99F) / 128.0F;

        this.sodium$quad(this.x + skew, this.y, u0, v0,
                this.x - skew, this.y + 7.99F, u0, v1,
                this.x + extent - 1.0F - skew, this.y + 7.99F, u1, v1,
                this.x + extent - 1.0F + skew, this.y, u1, v0);

        cir.setReturnValue((float) width);
    }

    @Inject(method = "drawUnicodeGlyph", at = @At("HEAD"), cancellable = true)
    private void batchUnicodeGlyph(char chr, boolean italic, CallbackInfoReturnable<Float> cir) {
        if (this.glyphSizes[chr] == 0) {
            cir.setReturnValue(0.0F);
            return;
        }

        this.sodium$prepare(this.getFontPage(chr / 256));

        int start = (this.glyphSizes[chr] & 255) >>> 4;
        int end = (this.glyphSizes[chr] & 15) + 1;
        float u = chr % 16 * 16 + start;
        float v = (chr & 255) / 16 * 16;
        float extent = end - start - 0.02F;
        float skew = italic ? 1.0F : 0.0F;

        float u0 = u / 256.0F;
        float v0 = v / 256.0F;
        float u1 = (u + extent) / 256.0F;
        float v1 = (v + 15.98F) / 256.0F;

        this.sodium$quad(this.x + skew, this.y, u0, v0,
                this.x - skew, this.y + 7.99F, u0, v1,
                this.x + extent / 2.0F - skew, this.y + 7.99F, u1, v1,
                this.x + extent / 2.0F + skew, this.y, u1, v0);

        cir.setReturnValue((end - start) / 2.0F + 1.0F);
    }

    @Unique
    private void sodium$prepare(Identifier texture) {
        if (this.sodium$batchTexture != null && this.sodium$batchTexture != texture && !this.sodium$batchTexture.equals(texture)) {
            this.sodium$flush();
        }

        if (this.sodium$batchTexture == null) {
            this.sodium$batchTexture = texture;
            this.sodium$batch.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        }
    }

    @Unique
    private void sodium$quad(float x0, float y0, float u0, float v0, float x1, float y1, float u1, float v1,
                             float x2, float y2, float u2, float v2, float x3, float y3, float u3, float v3) {
        var color = GlStateManager.COLOR;
        BufferBuilder batch = this.sodium$batch;

        batch.vertex(x0, y0, 0.0).texture(u0, v0).color(color.r, color.g, color.b, color.a).nextVertex();
        batch.vertex(x1, y1, 0.0).texture(u1, v1).color(color.r, color.g, color.b, color.a).nextVertex();
        batch.vertex(x2, y2, 0.0).texture(u2, v2).color(color.r, color.g, color.b, color.a).nextVertex();
        batch.vertex(x3, y3, 0.0).texture(u3, v3).color(color.r, color.g, color.b, color.a).nextVertex();
    }

    @Override
    public void sodium$flush() {
        Identifier texture = this.sodium$batchTexture;

        if (texture == null) {
            return;
        }

        this.sodium$batchTexture = null;

        if (this.sodium$layoutOnly) {
            this.sodium$batch.end();
            this.sodium$recording.addSegment(texture, MemoryUtil.memAddress0(this.sodium$batch.getBuffer()), this.sodium$batch.getVertexCount());
            this.sodium$batch.clear();
            return;
        }

        var color = GlStateManager.COLOR;
        float r = color.r;
        float g = color.g;
        float b = color.b;
        float a = color.a;

        this.textureManager.bind(texture);
        this.sodium$batch.end();

        if (this.sodium$recording != null) {
            this.sodium$recording.addSegment(texture, MemoryUtil.memAddress0(this.sodium$batch.getBuffer()), this.sodium$batch.getVertexCount());
        }

        this.sodium$uploader.end(this.sodium$batch);

        GlStateManager.clearColor();
        GlStateManager.color4f(r, g, b, a);
    }

    @Inject(method = "drawLayer(Ljava/lang/String;Z)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/platform/GlStateManager;disableTexture()V"))
    private void flushBeforeBars(String text, boolean shadow, CallbackInfo ci) {
        if (this.sodium$recording != null) {
            this.sodium$recording.invalidate();
        }

        this.sodium$flush();
    }

    @Inject(method = "drawLayer(Ljava/lang/String;Z)V", at = @At("RETURN"))
    private void flushAfterLayer(String text, boolean shadow, CallbackInfo ci) {
        if (this.sodium$deferred == 0) {
            this.sodium$flush();
        }
    }

    @Inject(method = "reload", at = @At("RETURN"))
    private void invalidateLayouts(ResourceManager resourceManager, CallbackInfo ci) {
        TextLayouts.invalidate();
    }

    @Inject(method = "setUnicode", at = @At("HEAD"))
    private void invalidateLayoutsOnUnicode(boolean unicode, CallbackInfo ci) {
        if (this.unicode != unicode) {
            TextLayouts.invalidate();
        }
    }

    @Inject(method = "drawLayer(Ljava/lang/String;FFIZ)I", at = @At("RETURN"))
    private void recordAdvance(String text, float x, float y, int color, boolean shadow, CallbackInfoReturnable<Integer> cir) {
        if (this.sodium$recording != null) {
            this.sodium$recording.addAdvance(this.x - x);
        }
    }

    @Inject(method = "draw(Ljava/lang/String;FFIZ)I", at = @At("HEAD"), cancellable = true)
    private void drawCachedMesh(String text, float x, float y, int color, boolean shadow, CallbackInfoReturnable<Integer> cir) {
        if (text == null || this.sodium$recording != null || this.sodium$deferred > 0 || !Capturer.isRegionActive()) {
            return;
        }

        if (sodium$hasDynamicFormatting(text) || !Capturer.canCapture()) {
            return;
        }

        int generation = TextLayouts.generation();

        if (generation != this.sodium$meshGeneration) {
            this.sodium$meshGeneration = generation;
            this.sodium$meshes.clear();
            this.sodium$candidates.clear();
        }

        TextMeshIdentifier key = this.sodium$lookup.set(text, color, shadow, this.unicode, this.bidirectional);
        TextMesh mesh = this.sodium$meshes.get(key);

        if (mesh == null) {
            if (this.sodium$candidates.remove(key) == null) {
                this.sodium$candidates.put(key.copy(), Boolean.TRUE);
                return;
            }

            TextMesh.Builder builder = new TextMesh.Builder(x, y, shadow);
            this.sodium$recording = builder;

            int result;

            try {
                result = this.draw(text, x, y, color, shadow);
            } finally {
                this.sodium$recording = null;
            }

            var current = GlStateManager.COLOR;
            TextMesh built = builder.build(current.r, current.g, current.b, current.a);

            if (built != null) {
                this.sodium$meshes.put(key.copy(), built);
            }

            cir.setReturnValue(result);
            return;
        }

        GlStateManager.enableAlphaTest();

        for (int i = 0; i < mesh.textures.length; i++) {
            this.textureManager.bind(mesh.textures[i]);
            Capturer.submitTextQuads(mesh.vertices, mesh.colors, mesh.segmentStarts[i], mesh.segmentCounts[i], x, y);
        }

        GlStateManager.clearColor();
        GlStateManager.color4f(mesh.finalRed, mesh.finalGreen, mesh.finalBlue, mesh.finalAlpha);

        cir.setReturnValue(mesh.result(x));
    }

    @Override
    public TextMesh sodium$layout(String text) {
        if (text == null || this.sodium$recording != null || sodium$hasDynamicFormatting(text)) {
            return null;
        }

        int generation = TextLayouts.generation();

        if (generation != this.sodium$meshGeneration) {
            this.sodium$meshGeneration = generation;
            this.sodium$meshes.clear();
            this.sodium$candidates.clear();
        }

        TextMeshIdentifier key = this.sodium$lookup.set(text, -1, false, this.unicode, this.bidirectional);
        TextMesh mesh = this.sodium$meshes.get(key);

        if (mesh == null) {
            this.sodium$flush();

            var color = GlStateManager.COLOR;
            float r = color.r;
            float g = color.g;
            float b = color.b;
            float a = color.a;

            TextMesh.Builder builder = new TextMesh.Builder(0.0F, 0.0F, false);
            this.sodium$recording = builder;
            this.sodium$layoutOnly = true;

            try {
                this.draw(text, 0.0F, 0.0F, -1, false);
                this.sodium$flush();
            } finally {
                this.sodium$recording = null;
                this.sodium$layoutOnly = false;
            }

            var current = GlStateManager.COLOR;
            mesh = builder.build(current.r, current.g, current.b, current.a);

            GlStateManager.clearColor();
            GlStateManager.color4f(r, g, b, a);

            if (mesh == null) {
                return null;
            }

            this.sodium$meshes.put(key.copy(), mesh);
        }

        if (mesh.width < 0) {
            mesh.width = this.getWidth(text);
        }

        return mesh;
    }

    @Unique
    private static boolean sodium$hasDynamicFormatting(String text) {
        int index = text.indexOf('\u00a7');

        while (index >= 0 && index + 1 < text.length()) {
            char code = Character.toLowerCase(text.charAt(index + 1));

            if (code == 'k' || code == 'm' || code == 'n') {
                return true;
            }

            index = text.indexOf('\u00a7', index + 1);
        }

        return false;
    }
}
