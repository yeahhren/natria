package net.caffeinemc.mods.sodium.client.render.immediate.atlas;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import net.caffeinemc.mods.sodium.client.model.quad.BakedQuadView;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.CaptureFixedFunction;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.Capturer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.client.render.model.block.BakedQuad;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Direction;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30C;

import java.nio.IntBuffer;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * Rasterizes and caches items into an atlas.
 * This technique was stolen from modern minecraft
 */
public class ItemSpriteAtlas {
    public static final int PADDING = 4;
    private static final int CELL_UNITS = 16 + PADDING * 2;
    private static final int RASTER_BUDGET = 24;

    private static final int[] NO_TINTS = new int[0];
    private static final Map<BakedModel, int[]> MODEL_TINTS = new WeakHashMap<>();
    private static final Map<BakedModel, Boolean> MODEL_STATIC = new WeakHashMap<>();

    private static Predicate<BakedModel> dynamicModels = model -> false;

    private static ItemSpriteAtlas instance;
    private static int frameScale;
    private static int rastersThisFrame;
    private static boolean failed;

    private static final ItemSpriteIdentifier LOOKUP = new ItemSpriteIdentifier(4);
    private static final IntBuffer VIEWPORT = BufferUtils.createIntBuffer(16);

    private final int scale;
    private final int cellPixels;
    private final int columns;
    private final int capacity;
    private final int size;

    private int texture;
    private int depth;
    private int framebuffer;

    private final Object2IntLinkedOpenHashMap<ItemSpriteIdentifier> cells = new Object2IntLinkedOpenHashMap<>();
    private final IntArrayList freeCells = new IntArrayList();
    private int nextCell;

    private ItemSpriteAtlas(int scale) {
        this.scale = scale;
        this.cellPixels = CELL_UNITS * scale;

        int maxSize = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
        int size = 1024;

        while (size < maxSize && (size / this.cellPixels) * (size / this.cellPixels) < 1024 && size < 4096) {
            size *= 2;
        }

        this.size = Math.min(size, maxSize);
        this.columns = this.size / this.cellPixels;
        this.capacity = this.columns * this.columns;
        this.cells.defaultReturnValue(-1);

        if (this.capacity <= 0) {
            throw new IllegalStateException("GUI scale too large for an item atlas");
        }

        this.create();
    }

    private void create() {
        int previousTexture = GlStateManager.TEXTURES[GlStateManager.texture].texture;
        int previousFramebuffer = GL11.glGetInteger(GL30C.GL_FRAMEBUFFER_BINDING);

        this.texture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, this.texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, 33085, 0);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, this.size, this.size, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (IntBuffer) null);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture);

        this.depth = GL30C.glGenRenderbuffers();
        GL30C.glBindRenderbuffer(GL30C.GL_RENDERBUFFER, this.depth);
        GL30C.glRenderbufferStorage(GL30C.GL_RENDERBUFFER, 0x88F0, this.size, this.size);
        GL30C.glBindRenderbuffer(GL30C.GL_RENDERBUFFER, 0);

        this.framebuffer = GL30C.glGenFramebuffers();
        GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, this.framebuffer);
        GL30C.glFramebufferTexture2D(GL30C.GL_FRAMEBUFFER, GL30C.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, this.texture, 0);
        GL30C.glFramebufferRenderbuffer(GL30C.GL_FRAMEBUFFER, 0x821A, GL30C.GL_RENDERBUFFER, this.depth);

        int status = GL30C.glCheckFramebufferStatus(GL30C.GL_FRAMEBUFFER);
        GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, previousFramebuffer);

        if (status != GL30C.GL_FRAMEBUFFER_COMPLETE) {
            this.destroy();
            throw new IllegalStateException("GUI item atlas framebuffer incomplete: 0x" + Integer.toHexString(status));
        }
    }

    private void destroy() {
        if (this.framebuffer != 0) {
            GL30C.glDeleteFramebuffers(this.framebuffer);
            this.framebuffer = 0;
        }

        if (this.depth != 0) {
            GL30C.glDeleteRenderbuffers(this.depth);
            this.depth = 0;
        }

        if (this.texture != 0) {
            GlStateManager.deleteTextures(this.texture);
            this.texture = 0;
        }
    }

    public static boolean isDynamic(BakedModel model) {
        return model.isCustomRenderer() || dynamicModels.test(model);
    }

    public static int[] modelTintIndices(BakedModel model) {
        return tintIndices(model);
    }

    public static void setDynamicModels(Predicate<BakedModel> predicate) {
        dynamicModels = predicate;
    }

    public static void beginFrame(int scale) {
        frameScale = scale;
        rastersThisFrame = 0;
    }

    public static void clear() {
        Capturer.invalidateRetained();

        if (instance != null) {
            Capturer.barrier();
            instance.destroy();
            instance = null;
        }

        MODEL_TINTS.clear();
        MODEL_STATIC.clear();
    }

    public static boolean canUse(ItemStack stack, BakedModel model) {
        if (failed || frameScale <= 0 || !Capturer.isRegionActive() || stack.hasEnchantmentGlint()) {
            return false;
        }

        Boolean cached = MODEL_STATIC.get(model);

        if (cached == null) {
            cached = isStatic(model);
            MODEL_STATIC.put(model, cached);
        }

        return cached;
    }

    private static boolean isStatic(BakedModel model) {
        if (model.isCustomRenderer() || dynamicModels.test(model)) {
            return false;
        }

        for (Direction direction : Direction.values()) {
            if (!isStatic(model.getQuads(direction))) {
                return false;
            }
        }

        return isStatic(model.getQuads());
    }

    private static boolean isStatic(List<BakedQuad> quads) {
        for (int i = 0; i < quads.size(); i++) {
            TextureAtlasSprite sprite = ((BakedQuadView) quads.get(i)).getSprite();

            if (sprite != null && (sprite.getClass() != TextureAtlasSprite.class || sprite.getFrameCount() > 1)) {
                return false;
            }
        }

        return true;
    }

    private static int[] tintIndices(BakedModel model) {
        int[] tints = MODEL_TINTS.get(model);

        if (tints != null) {
            return tints;
        }

        IntArrayList indices = new IntArrayList();

        for (Direction direction : Direction.values()) {
            collectTints(model.getQuads(direction), indices);
        }

        collectTints(model.getQuads(), indices);

        tints = indices.isEmpty() ? NO_TINTS : indices.toIntArray();
        MODEL_TINTS.put(model, tints);

        return tints;
    }

    private static void collectTints(List<BakedQuad> quads, IntArrayList indices) {
        for (int i = 0; i < quads.size(); i++) {
            BakedQuad quad = quads.get(i);

            if (quad.hasTint() && !indices.contains(quad.getTintIndex())) {
                indices.add(quad.getTintIndex());
            }
        }
    }

    private static boolean isPixelAligned(Matrix4f modelView) {
        if (Math.abs(modelView.m00() - 1.0F) > 1.0E-6F || Math.abs(modelView.m11() - 1.0F) > 1.0E-6F
                || modelView.m01() != 0.0F || modelView.m10() != 0.0F) {
            return false;
        }

        float pixelX = modelView.m30() * frameScale;
        float pixelY = modelView.m31() * frameScale;

        return Math.abs(pixelX - Math.round(pixelX)) < 1.0E-3F && Math.abs(pixelY - Math.round(pixelY)) < 1.0E-3F;
    }

    public static boolean draw(ItemStack stack, BakedModel model, int x, int y, float zOffset, Runnable rasterizer) {
        if (!isPixelAligned(Capturer.currentModelView())) {
            return false;
        }

        if (instance == null || instance.scale != frameScale) {
            if (instance != null) {
                clear();
            }

            try {
                instance = new ItemSpriteAtlas(frameScale);
            } catch (RuntimeException e) {
                failed = true;
                Capturer.LOGGER.error("Failed to create the GUI item atlas", e);
                return false;
            }
        }

        int[] indices = tintIndices(model);
        ItemSpriteIdentifier key = LOOKUP;
        key.ensureCapacity(indices.length);

        for (int i = 0; i < indices.length; i++) {
            key.tints[i] = stack.getItem().getColorTint(stack, indices[i]);
        }

        int lighting = model.isGui3d() ? lightingSignature() : 0;
        key.set(model, indices.length, lighting, GameRenderer.anaglyphEnabled);

        return instance.drawCached(key, x, y, zOffset, rasterizer);
    }

    private static int lightingSignature() {
        if (!CaptureFixedFunction.lightsValid) {
            return 1;
        }

        int hash = 17;
        hash = hash * 31 + Float.floatToIntBits(CaptureFixedFunction.LIGHT_0_EYE.x);
        hash = hash * 31 + Float.floatToIntBits(CaptureFixedFunction.LIGHT_0_EYE.y);
        hash = hash * 31 + Float.floatToIntBits(CaptureFixedFunction.LIGHT_0_EYE.z);
        hash = hash * 31 + Float.floatToIntBits(CaptureFixedFunction.LIGHT_1_EYE.x);
        hash = hash * 31 + Float.floatToIntBits(CaptureFixedFunction.LIGHT_1_EYE.y);
        hash = hash * 31 + Float.floatToIntBits(CaptureFixedFunction.LIGHT_1_EYE.z);
        hash = hash * 31 + (GlStateManager.LIGHT_STATES[0].enabled ? 1 : 0);
        hash = hash * 31 + (GlStateManager.LIGHT_STATES[1].enabled ? 2 : 0);

        return hash == 0 ? 2 : hash;
    }

    private boolean drawCached(ItemSpriteIdentifier key, int x, int y, float zOffset, Runnable rasterizer) {
        int cell = this.cells.getAndMoveToLast(key);

        if (cell < 0) {
            if (rastersThisFrame >= RASTER_BUDGET) {
                return false;
            }

            rastersThisFrame++;
            cell = this.allocate();

            if (!this.rasterize(cell, rasterizer)) {
                this.freeCells.add(cell);
                return false;
            }

            this.cells.putAndMoveToLast(key.copy(), cell);
        }

        int column = cell % this.columns;
        int row = cell / this.columns;
        float size = this.size;
        float u0 = column * this.cellPixels / size;
        float u1 = (column + 1) * this.cellPixels / size;
        float vTop = (row + 1) * this.cellPixels / size;
        float vBottom = row * this.cellPixels / size;

        GlStateManager.enableBlend();
        GlStateManager.blendFunc(770, 771);
        GlStateManager.enableAlphaTest();
        GlStateManager.alphaFunc(516, 0.1F);
        GlStateManager.disableLighting();
        GlStateManager.enableTexture();
        GlStateManager.color4f(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.bindTexture(this.texture);

        float x0 = x - PADDING;
        float y0 = y - PADDING;
        float x1 = x0 + CELL_UNITS;
        float y1 = y0 + CELL_UNITS;

        return Capturer.submitPremultipliedQuad(x0, y0, x1, y1, 100.0F + zOffset, u0, vTop, u1, vBottom);
    }

    private int allocate() {
        if (!this.freeCells.isEmpty()) {
            return this.freeCells.removeInt(this.freeCells.size() - 1);
        }

        if (this.nextCell < this.capacity) {
            return this.nextCell++;
        }

        Capturer.invalidateRetained();
        return this.cells.removeFirstInt();
    }

    private boolean rasterize(int cell, Runnable rasterizer) {
        int column = cell % this.columns;
        int row = cell / this.columns;
        int cellX = column * this.cellPixels;
        int cellY = row * this.cellPixels;

        Capturer.barrier();

        int previousFramebuffer = GL11.glGetInteger(GL30C.GL_FRAMEBUFFER_BINDING);
        VIEWPORT.clear();
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, VIEWPORT);
        int viewportX = VIEWPORT.get(0);
        int viewportY = VIEWPORT.get(1);
        int viewportWidth = VIEWPORT.get(2);
        int viewportHeight = VIEWPORT.get(3);

        GlStateManager.ColorMask mask = GlStateManager.COLOR_MASK;
        boolean maskR = mask.r;
        boolean maskG = mask.g;
        boolean maskB = mask.b;
        boolean maskA = mask.a;
        boolean depthTest = GlStateManager.DEPTH.state.enabled;
        boolean depthMask = GlStateManager.DEPTH.mask;
        int depthFunc = GlStateManager.DEPTH.func;
        GlStateManager.Clear clear = GlStateManager.CLEAR;
        float clearRed = clear.color.r;
        float clearGreen = clear.color.g;
        float clearBlue = clear.color.b;
        float clearAlpha = clear.color.a;
        double clearDepth = clear.depth;

        boolean success = false;

        GLX.bindFramebuffer(GLX.GL_FRAMEBUFFER, this.framebuffer);
        GlStateManager.viewport(cellX, cellY, this.cellPixels, this.cellPixels);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(cellX, cellY, this.cellPixels, this.cellPixels);

        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.depthMask(true);
        GlStateManager.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
        GlStateManager.clearDepth(1.0);
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);

        GlStateManager.enableDepthTest();
        GlStateManager.depthFunc(515);

        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0.0, CELL_UNITS, CELL_UNITS, 0.0, 1000.0, 3000.0);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.translatef(0.0F, 0.0F, -2000.0F);

        try {
            rasterizer.run();
            Capturer.barrier();
            success = true;
        } catch (RuntimeException e) {
            failed = true;
            Capturer.LOGGER.error("Failed to rasterize a GUI item, disabling the item atlas", e);
            Capturer.barrier();
        } finally {
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();

            GL11.glDisable(GL11.GL_SCISSOR_TEST);

            GlStateManager.clearColor(clearRed, clearGreen, clearBlue, clearAlpha);
            GlStateManager.clearDepth(clearDepth);
            GlStateManager.colorMask(maskR, maskG, maskB, maskA);
            GlStateManager.depthMask(depthMask);
            GlStateManager.depthFunc(depthFunc);
            GlStateManager.DEPTH.state.setEnabled(depthTest);

            GLX.bindFramebuffer(GLX.GL_FRAMEBUFFER, previousFramebuffer);
            GlStateManager.viewport(viewportX, viewportY, viewportWidth, viewportHeight);
        }

        return success;
    }
}
