package net.caffeinemc.mods.sodium.client.render.immediate.capture;

import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidModel;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidTextures;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.cuboid.CuboidGeometry;
import net.caffeinemc.mods.sodium.client.render.immediate.capture.retainment.RetainedSet;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.VertexFormat;
import net.minecraft.client.render.vertex.VertexFormatElement;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Responsible for all kinds of batching work.
 * Not recommeended to read this if you dont want brain damage.
 */
public class Capturer {
    public static final Logger LOGGER = LoggerFactory.getLogger("Natria Immediate Batching");

    private static final int LOOKBACK = 64;
    private static final int MAX_BATCHES = 2048;
    private static final int MAX_VERTICES = 1 << 20;

    private static final int MIN_INSTANCES = 4;
    private static final int CUBOID_LOOKBACK = 8;

    private static final List<CaptureBatch> BATCHES = new ArrayList<>();
    private static final List<CaptureBatch> POOL = new ArrayList<>();
    private static final List<CaptureBatch> DEFERRED = new ArrayList<>();
    private static final List<InstanceGroup> GROUPS = new ArrayList<>();
    private static final List<InstanceGroup> GROUP_POOL = new ArrayList<>();

    public static final RetainedSet HUD = new RetainedSet();
    public static final RetainedSet HUD_LATE = new RetainedSet();
    public static final RetainedSet DEBUG = new RetainedSet();
    public static final RetainedSet HAND = new RetainedSet();

    private static final List<RetainedSet> SETS = List.of(HUD, HUD_LATE, DEBUG, HAND);

    private static final CaptureState DRAW = new CaptureState();
    private static final Matrix3f NORMAL_MATRIX = new Matrix3f();
    private static final FloatBuffer SCRATCH = BufferUtils.createFloatBuffer(16);

    private static boolean instancingRegion;
    private static boolean particleInstancing;
    private static CaptureBatch particleBatch;
    private static int frameId = 1;
    private static int flushId;

    private static int deferDepth;

    private static boolean retaining;
    private static boolean retainBroken;
    private static RetainedSet retainingSet;

    private static int regionDepth;
    private static int bypassDepth;
    private static boolean flushing;
    private static boolean programBound;
    private static int pendingVertices;

    private static float[] inPosition = new float[3 * 256];
    private static float[] inTexture = new float[2 * 256];
    private static float[] inNormal = new float[3 * 256];
    private static int[] inColor = new int[256];
    private static int[] inLight = new int[256];

    private static float[] outPosition = new float[3 * 256];
    private static float[] outTexture = new float[2 * 256];
    private static int[] outColor = new int[256];
    private static int[] outLight = new int[256];

    private static boolean recording;
    private static CuboidGeometry recorded;
    private static boolean recordFailed;

    private static boolean hasColor;
    private static boolean hasTexture;
    private static boolean hasLight;
    private static boolean hasNormal;

    private static float boundsMinX;
    private static float boundsMinY;
    private static float boundsMaxX;
    private static float boundsMaxY;
    private static boolean unbounded;

    private static float lastNormalX;
    private static float lastNormalY;
    private static float lastNormalZ;
    private static float lastFactor;
    private static int lastSourceColor;
    private static int lastLitColor;

    public static boolean tracking() {
        return regionDepth > 0 && !flushing;
    }

    public static boolean isRegionActive() {
        return regionDepth > 0;
    }

    public static boolean beginRegion() {
        return beginRegion(false);
    }

    public static boolean beginRegion(boolean instancing) {
        if (regionDepth == 0) {
            if (!CaptureRenderer.isAvailable()) {
                return false;
            }

            CaptureMatrices.syncFromGl();
            instancingRegion = instancing && (CaptureRenderer.isInstancingAvailable() || CaptureRenderer.isCuboidInstancingAvailable());
        }

        regionDepth++;

        return true;
    }

    public static void endRegion() {
        if (regionDepth == 0) {
            return;
        }

        if (regionDepth == 1) {
            flush();
            CaptureMatrices.finishToGl();
            CaptureFixedFunction.syncToGl();
        }

        regionDepth--;
    }

    public static void resetFrame() {
        frameId++;
        CuboidTextures.beginFrame();

        if (regionDepth == 0) {
            return;
        }

        LOGGER.warn("Immediate batching region was left open, closing it");
        retaining = false;
        retainingSet = null;
        invalidateRetained();
        regionDepth = 1;
        bypassDepth = 0;
        deferDepth = 0;
        programBound = false;
        endRegion();
    }

    public static boolean beginRetained(RetainedSet set) {
        if (regionDepth == 0 || flushing || bypassDepth > 0 || retaining) {
            return false;
        }

        flush();
        retaining = true;
        retainBroken = false;
        retainingSet = set;

        return true;
    }

    public static boolean endRetained() {
        if (!retaining) {
            return false;
        }

        RetainedSet set = retainingSet;
        retaining = false;
        retainingSet = null;

        if (retainBroken) {
            set.valid = false;
            flush();
            return false;
        }

        if (!DEFERRED.isEmpty()) {
            BATCHES.addAll(DEFERRED);
            DEFERRED.clear();
        }

        POOL.addAll(set.batches);
        set.batches.clear();
        set.batches.addAll(BATCHES);
        BATCHES.clear();
        GROUP_POOL.addAll(set.groups);
        set.groups.clear();
        set.groups.addAll(GROUPS);
        GROUPS.clear();
        flushId++;
        pendingVertices = 0;

        flushing = true;

        try {
            CaptureRenderer.drawRetainedInstanced(set.groups, true, set);
            set.buffer = CaptureRenderer.drawRetained(set.batches, true, set.buffer);
        } finally {
            flushing = false;
        }

        set.valid = true;

        return true;
    }

    public static boolean replayRetained(RetainedSet set) {
        if (!set.valid || regionDepth == 0 || flushing || bypassDepth > 0) {
            return false;
        }

        flush();
        flushing = true;

        try {
            CaptureRenderer.drawRetainedInstanced(set.groups, false, set);
            CaptureRenderer.drawRetained(set.batches, false, set.buffer);
        } finally {
            flushing = false;
        }

        return true;
    }

    public static void clearRetained(RetainedSet set) {
        POOL.addAll(set.batches);
        set.batches.clear();
        GROUP_POOL.addAll(set.groups);
        set.groups.clear();
        set.valid = true;
    }

    public static void invalidateRetained() {
        for (RetainedSet set : SETS) {
            set.valid = false;
        }
    }

    public static void pushDeferred() {
        deferDepth++;
    }

    public static void popDeferred() {
        if (deferDepth > 0) {
            deferDepth--;
        }
    }

    public static void pushBypass() {
        bypassDepth++;
    }

    public static void popBypass() {
        bypassDepth--;
    }

    private static void markBroken() {
        retainBroken = true;
    }

    public static void barrier() {
        if (retaining) {
            markBroken();
        }

        if (regionDepth > 0 && bypassDepth == 0) {
            flush();
        }
    }

    public static void prepareNative() {
        if (retaining) {
            markBroken();
        }

        if (regionDepth > 0 && bypassDepth == 0 && !flushing) {
            flush();
            CaptureMatrices.applyTopsToGl();
            CaptureFixedFunction.syncToGl();

            if (GlStateManager.COLOR.r < 0.0F) {
                int color = CaptureFixedFunction.lastVertexColor;
                GL11.glColor4ub((byte) color, (byte) (color >>> 8), (byte) (color >>> 16), (byte) (color >>> 24));
            }
        }
    }

    public static void setProgramBound(boolean bound) {
        prepareNative();
        programBound = bound;
    }

    public static boolean trySubmit(BufferBuilder builder) {
        if (regionDepth == 0 || flushing || bypassDepth > 0) {
            return false;
        }

        if (!programBound && capture(builder)) {
            return true;
        }

        prepareNative();

        return false;
    }

    public static boolean tryModelPart(CuboidGeometry geometry) {
        if (regionDepth == 0 || flushing || bypassDepth > 0) {
            return false;
        }

        if (!programBound && captureModelPart(geometry)) {
            return true;
        }

        prepareNative();

        return false;
    }

    public static void beginRecording() {
        recording = true;
        recorded = null;
        recordFailed = false;
    }

    public static CuboidGeometry endRecording() {
        recording = false;
        CuboidGeometry result = recordFailed ? null : recorded;
        recorded = null;
        return result;
    }

    private static void record(int count, int mode) {
        if (recorded != null || mode != GL11.GL_QUADS || !hasTexture || !hasNormal || (count & 3) != 0) {
            recordFailed = true;
            return;
        }

        int quads = count / 4;
        float[] positions = Arrays.copyOf(inPosition, count * 3);
        float[] texCoords = Arrays.copyOf(inTexture, count * 2);
        float[] normals = new float[quads * 3];

        for (int quad = 0; quad < quads; quad++) {
            normals[quad * 3] = inNormal[quad * 12];
            normals[quad * 3 + 1] = inNormal[quad * 12 + 1];
            normals[quad * 3 + 2] = inNormal[quad * 12 + 2];
        }

        int[] colors = hasColor ? Arrays.copyOf(inColor, count) : null;

        recorded = new CuboidGeometry(quads, positions, texCoords, normals, colors);
    }

    public static Matrix4f currentModelView() {
        return CaptureMatrices.MODELVIEW.top();
    }

    public static boolean submitPremultipliedQuad(float x0, float y0, float x1, float y1, float z, float u0, float v0, float u1, float v1) {
        if (regionDepth == 0 || flushing || bypassDepth > 0 || programBound) {
            return false;
        }

        if (!DRAW.evaluate(false)) {
            return false;
        }

        DRAW.premultiplied = true;
        DRAW.lighting = false;

        ensureInput(4);

        hasColor = false;
        hasTexture = true;
        hasLight = false;
        hasNormal = false;

        setInput(0, x0, y1, z, u0, v1);
        setInput(1, x1, y1, z, u1, v1);
        setInput(2, x1, y0, z, u1, v0);
        setInput(3, x0, y0, z, u0, v0);

        reinterpret(4, GL11.GL_QUADS);

        return true;
    }

    public static void setParticleInstancing(boolean enabled) {
        particleInstancing = enabled && CaptureRenderer.isParticleInstancingAvailable();
        particleBatch = null;
    }

    public static long reserveParticle(float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ) {
        if (!particleInstancing || regionDepth == 0 || flushing || bypassDepth > 0 || programBound || deferDepth > 0 || retaining) {
            return 0L;
        }

        int texture = GlStateManager.TEXTURES[0].texture;
        boolean depthMask = GlStateManager.DEPTH.mask;
        CaptureBatch batch = particleBatch;

        if (batch == null || BATCHES.isEmpty() || BATCHES.get(BATCHES.size() - 1) != batch
                || !batch.continuesParticles(rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ, texture, depthMask)) {
            batch = beginParticleBatch(rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ, texture, depthMask);

            if (batch == null) {
                return 0L;
            }
        }

        return batch.reserveParticle();
    }

    private static CaptureBatch beginParticleBatch(float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ,
                                                   int texture, boolean depthMask) {
        particleBatch = null;

        if (!DRAW.evaluate(false) || DRAW.lighting || (DRAW.textured && (CaptureMatrices.TEXTURE[0].top().properties() & Matrix4f.PROPERTY_IDENTITY) == 0)) {
            return null;
        }

        if (BATCHES.size() + DEFERRED.size() >= MAX_BATCHES) {
            flush();
        }

        CaptureState draw = DRAW;
        CaptureBatch batch = obtainBatch();
        batch.reset(draw, CaptureMatrices.PROJECTION.top());
        batch.beginParticles(CaptureMatrices.MODELVIEW.top(), rotationX, rotationZ, rotationYZ, rotationXY, rotationXZ, texture, depthMask);

        int slot = batch.slot(draw);
        batch.particleFlags = flags(draw, slot);
        batch.particleAlphaRef = draw.alphaRef;
        batch.include(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, draw.opaque, !draw.forceOpaque);

        BATCHES.add(batch);
        particleBatch = batch;

        return batch;
    }

    public static void writeParticle(long pointer, float x, float y, float z, float scale, float minU, float minV, float maxU, float maxV,
                                     float red, float green, float blue, float alpha, int light) {
        MemoryUtil.memPutFloat(pointer, x);
        MemoryUtil.memPutFloat(pointer + 4, y);
        MemoryUtil.memPutFloat(pointer + 8, z);
        MemoryUtil.memPutFloat(pointer + 12, scale);
        MemoryUtil.memPutFloat(pointer + 16, minU);
        MemoryUtil.memPutFloat(pointer + 20, minV);
        MemoryUtil.memPutFloat(pointer + 24, maxU);
        MemoryUtil.memPutFloat(pointer + 28, maxV);
        MemoryUtil.memPutInt(pointer + 32, ((int) (red * 255.0F) & 0xFF) | (((int) (green * 255.0F) & 0xFF) << 8)
                | (((int) (blue * 255.0F) & 0xFF) << 16) | (((int) (alpha * 255.0F) & 0xFF) << 24));

        MemoryUtil.memPutInt(pointer + 36, transformLight((short) (light >>> 16), (short) light));
    }

    public static CaptureState evaluateDraw() {
        return canCapture() ? DRAW : null;
    }

    public static int currentLight() {
        return transformLight(CaptureFixedFunction.lightU, CaptureFixedFunction.lightV);
    }

    private static int transformLight(float u, float v) {
        Matrix4f texture1 = CaptureMatrices.TEXTURE[1].top();
        float s = texture1.m00() * u + texture1.m10() * v + texture1.m30();
        float t = texture1.m01() * u + texture1.m11() * v + texture1.m31();

        return unorm16(s) | (unorm16(t) << 16);
    }

    public static CaptureBatch deferredBatch(CaptureState key, int vertices) {
        if (BATCHES.size() + DEFERRED.size() >= MAX_BATCHES || pendingVertices + vertices > MAX_VERTICES) {
            flush();
        }

        CaptureBatch batch = null;

        for (int i = 0; i < DEFERRED.size(); i++) {
            CaptureBatch candidate = DEFERRED.get(i);

            if (candidate.accepts(key)) {
                candidate.key.absorb(key);
                batch = candidate;
                break;
            }
        }

        if (batch == null) {
            batch = obtainBatch();
            batch.reset(key, CaptureMatrices.PROJECTION.top());
            DEFERRED.add(batch);
        }

        batch.include(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, false, true);
        pendingVertices += vertices;

        return batch;
    }

    public static boolean canCapture() {
        return regionDepth > 0 && !flushing && bypassDepth == 0 && !programBound && DRAW.evaluate(false);
    }

    public static void submitTextQuads(float[] vertices, int[] colors, int start, int count, float offsetX, float offsetY) {
        if (count == 0 || !DRAW.evaluate(false)) {
            return;
        }

        ensureInput(count);

        hasColor = true;
        hasTexture = true;
        hasLight = false;
        hasNormal = false;

        for (int i = 0; i < count; i++) {
            int source = (start + i) * 5;

            inPosition[i * 3] = vertices[source] + offsetX;
            inPosition[i * 3 + 1] = vertices[source + 1] + offsetY;
            inPosition[i * 3 + 2] = vertices[source + 2];
            inTexture[i * 2] = vertices[source + 3];
            inTexture[i * 2 + 1] = vertices[source + 4];
            inColor[i] = colors[start + i];
        }

        reinterpret(count, GL11.GL_QUADS);

        CaptureFixedFunction.lastVertexColor = colors[start + count - 1];
    }

    private static void setInput(int index, float x, float y, float z, float u, float v) {
        inPosition[index * 3] = x;
        inPosition[index * 3 + 1] = y;
        inPosition[index * 3 + 2] = z;
        inTexture[index * 2] = u;
        inTexture[index * 2 + 1] = v;
    }

    public static boolean onMatrixMode(int mode) {
        if (!tracking()) {
            return true;
        }

        CaptureMatrices.setMode(mode);

        return false;
    }

    private static boolean untrackedMatrix() {
        if (CaptureMatrices.isCurrentTracked()) {
            return false;
        }

        prepareNative();

        return true;
    }

    public static boolean onPushMatrix() {
        if (!tracking()) {
            return true;
        }

        if (untrackedMatrix()) {
            return true;
        }

        CaptureMatrices.current().push();

        return false;
    }

    public static boolean onPopMatrix() {
        if (!tracking()) {
            return true;
        }

        if (untrackedMatrix()) {
            return true;
        }

        MatrixStack stack = CaptureMatrices.current();

        if (stack.pop()) {
            return false;
        }

        prepareNative();
        GL11.glPopMatrix();

        int name = switch (CaptureMatrices.mode()) {
            case GL11.GL_PROJECTION -> GL11.GL_PROJECTION_MATRIX;
            case GL11.GL_TEXTURE -> GL11.GL_TEXTURE_MATRIX;
            default -> GL11.GL_MODELVIEW_MATRIX;
        };

        SCRATCH.clear();
        GL11.glGetFloatv(name, SCRATCH);
        stack.reset(SCRATCH);

        return false;
    }

    public static boolean onLoadIdentity() {
        if (!tracking() || untrackedMatrix()) {
            return true;
        }

        CaptureMatrices.current().loadIdentity();

        return false;
    }

    public static boolean onTranslate(float x, float y, float z) {
        if (!tracking() || untrackedMatrix()) {
            return true;
        }

        CaptureMatrices.current().translate(x, y, z);

        return false;
    }

    public static boolean onScale(float x, float y, float z) {
        if (!tracking() || untrackedMatrix()) {
            return true;
        }

        CaptureMatrices.current().scale(x, y, z);

        return false;
    }

    public static boolean onRotate(float angle, float x, float y, float z) {
        if (!tracking() || untrackedMatrix()) {
            return true;
        }

        CaptureMatrices.current().rotate(angle, x, y, z);

        return false;
    }

    public static boolean onOrtho(double left, double right, double bottom, double top, double near, double far) {
        if (!tracking() || untrackedMatrix()) {
            return true;
        }

        CaptureMatrices.current().ortho(left, right, bottom, top, near, far);

        return false;
    }

    public static boolean onPerspective(float fovY, float aspect, float near, float far) {
        if (!tracking() || untrackedMatrix()) {
            return true;
        }

        CaptureMatrices.current().perspective(fovY, aspect, near, far);

        return false;
    }

    public static boolean onMultMatrix(FloatBuffer matrix) {
        if (!tracking() || untrackedMatrix()) {
            return true;
        }

        CaptureMatrices.current().multiply(matrix);

        return false;
    }

    public static boolean onGetFloat(int name, FloatBuffer buffer) {
        if (!tracking()) {
            return true;
        }

        if (name == GL11.GL_MODELVIEW_MATRIX || name == GL11.GL_PROJECTION_MATRIX
                || (name == GL11.GL_TEXTURE_MATRIX && GlStateManager.texture < CaptureMatrices.TEXTURE_UNITS)) {
            CaptureMatrices.readCurrent(name, buffer);
            return false;
        }

        prepareNative();

        return true;
    }

    private static void flush() {
        if (flushing) {
            return;
        }

        if (retaining) {
            markBroken();
        }

        if (!DEFERRED.isEmpty()) {
            BATCHES.addAll(DEFERRED);
            DEFERRED.clear();
        }

        if (!GROUPS.isEmpty()) {
            flushing = true;

            try {
                CaptureRenderer.drawInstanced(GROUPS);
            } finally {
                GROUP_POOL.addAll(GROUPS);
                GROUPS.clear();
                flushId++;
                flushing = false;
            }
        }

        if (BATCHES.isEmpty()) {
            return;
        }

        flushing = true;

        try {
            CaptureRenderer.draw(BATCHES);
        } finally {
            POOL.addAll(BATCHES);
            BATCHES.clear();
            pendingVertices = 0;
            flushing = false;
        }
    }

    private static boolean capture(BufferBuilder builder) {
        int count = builder.getVertexCount();

        if (count == 0) {
            return true;
        }

        int mode = builder.getDrawMode();
        boolean lines;

        switch (mode) {
            case GL11.GL_LINES, GL11.GL_LINE_STRIP, GL11.GL_LINE_LOOP -> lines = true;
            case GL11.GL_TRIANGLES, GL11.GL_TRIANGLE_STRIP, GL11.GL_TRIANGLE_FAN, GL11.GL_QUADS, GL11.GL_QUAD_STRIP, GL11.GL_POLYGON -> lines = false;
            default -> {
                return false;
            }
        }

        VertexFormat format = builder.getFormat();
        int stride = format.getVertexSize();
        int positionOffset = -1;
        int colorOffset = -1;
        int textureOffset = -1;
        int lightOffset = -1;
        int normalOffset = -1;

        List<VertexFormatElement> elements = format.getElements();

        for (int i = 0; i < elements.size(); i++) {
            VertexFormatElement element = elements.get(i);
            VertexFormatElement.Type type = element.getType();
            int offset = format.getOffset(i);

            switch (element.getUsage()) {
                case POSITION -> {
                    if (type != VertexFormatElement.Type.FLOAT || element.getCount() != 3) {
                        return false;
                    }

                    positionOffset = offset;
                }
                case COLOR -> {
                    if (type != VertexFormatElement.Type.UBYTE || element.getCount() != 4) {
                        return false;
                    }

                    colorOffset = offset;
                }
                case UV -> {
                    if (element.getIndex() == 0 && type == VertexFormatElement.Type.FLOAT && element.getCount() == 2) {
                        textureOffset = offset;
                    } else if (element.getIndex() == 1 && type == VertexFormatElement.Type.SHORT && element.getCount() == 2) {
                        lightOffset = offset;
                    } else {
                        return false;
                    }
                }
                case NORMAL -> {
                    if (type != VertexFormatElement.Type.BYTE || element.getCount() != 3) {
                        return false;
                    }

                    normalOffset = offset;
                }
                case PADDING -> {
                }
                default -> {
                    return false;
                }
            }
        }

        if (positionOffset < 0 || !DRAW.evaluate(lines)) {
            return false;
        }

        ensureInput(count);

        long base = MemoryUtil.memAddress0(builder.getBuffer());

        hasColor = colorOffset >= 0;
        hasTexture = textureOffset >= 0;
        hasLight = lightOffset >= 0;
        hasNormal = normalOffset >= 0;

        for (int i = 0; i < count; i++) {
            long vertex = base + (long) i * stride;

            inPosition[i * 3] = MemoryUtil.memGetFloat(vertex + positionOffset);
            inPosition[i * 3 + 1] = MemoryUtil.memGetFloat(vertex + positionOffset + 4);
            inPosition[i * 3 + 2] = MemoryUtil.memGetFloat(vertex + positionOffset + 8);

            if (hasColor) {
                inColor[i] = MemoryUtil.memGetInt(vertex + colorOffset);
            }

            if (hasTexture) {
                inTexture[i * 2] = MemoryUtil.memGetFloat(vertex + textureOffset);
                inTexture[i * 2 + 1] = MemoryUtil.memGetFloat(vertex + textureOffset + 4);
            }

            if (hasLight) {
                inLight[i] = MemoryUtil.memGetInt(vertex + lightOffset);
            }

            if (hasNormal) {
                inNormal[i * 3] = byteNormal(MemoryUtil.memGetByte(vertex + normalOffset));
                inNormal[i * 3 + 1] = byteNormal(MemoryUtil.memGetByte(vertex + normalOffset + 1));
                inNormal[i * 3 + 2] = byteNormal(MemoryUtil.memGetByte(vertex + normalOffset + 2));
            }
        }

        if (recording) {
            record(count, mode);
        }

        reinterpret(count, mode);

        if (hasColor) {
            CaptureFixedFunction.lastVertexColor = inColor[count - 1];
            GlStateManager.clearColor();
        }

        if (hasLight) {
            int light = inLight[count - 1];
            CaptureFixedFunction.setLightCoord((short) light, (short) (light >>> 16), true);
        }

        return true;
    }

    private static boolean captureModelPart(CuboidGeometry geometry) {
        int quads = geometry.quadCount;

        if (quads == 0) {
            return true;
        }

        if (!DRAW.evaluate(false)) {
            return false;
        }

        CaptureState draw = DRAW;

        if (draw.textured && (CaptureMatrices.TEXTURE[0].top().properties() & Matrix4f.PROPERTY_IDENTITY) == 0) {
            return captureModelPartGeneric(geometry);
        }

        Matrix4f modelView = CaptureMatrices.MODELVIEW.top();
        Matrix4f projection = CaptureMatrices.PROJECTION.top();

        if (geometry.frameStamp != frameId) {
            geometry.lastFrameCount = geometry.frameStamp == frameId - 1 ? geometry.frameCount : 0;
            geometry.frameCount = 0;
            geometry.frameStamp = frameId;
        }

        geometry.frameCount++;

        if (instancingRegion && draw.opaque && geometry.cuboids != null && CaptureRenderer.isCuboidInstancingAvailable()
                && isRigid(modelView, draw.normalize)) {
            addCuboids(geometry.cuboids, draw, modelView);
            return true;
        }

        if (instancingRegion && draw.opaque && geometry.lastFrameCount >= MIN_INSTANCES && CaptureRenderer.isInstancingAvailable()
                && isRigid(modelView, draw.normalize)) {
            addInstance(geometry, draw, modelView);
            return true;
        }

        float m00 = modelView.m00();
        float m01 = modelView.m01();
        float m02 = modelView.m02();
        float m10 = modelView.m10();
        float m11 = modelView.m11();
        float m12 = modelView.m12();
        float m20 = modelView.m20();
        float m21 = modelView.m21();
        float m22 = modelView.m22();
        float m30 = modelView.m30();
        float m31 = modelView.m31();
        float m32 = modelView.m32();

        float centerX = (geometry.minX + geometry.maxX) * 0.5F;
        float centerY = (geometry.minY + geometry.maxY) * 0.5F;
        float centerZ = (geometry.minZ + geometry.maxZ) * 0.5F;
        float extentX = (geometry.maxX - geometry.minX) * 0.5F;
        float extentY = (geometry.maxY - geometry.minY) * 0.5F;
        float extentZ = (geometry.maxZ - geometry.minZ) * 0.5F;

        float eyeCenterX = m00 * centerX + m10 * centerY + m20 * centerZ + m30;
        float eyeCenterY = m01 * centerX + m11 * centerY + m21 * centerZ + m31;
        float eyeCenterZ = m02 * centerX + m12 * centerY + m22 * centerZ + m32;
        float eyeExtentX = Math.abs(m00) * extentX + Math.abs(m10) * extentY + Math.abs(m20) * extentZ;
        float eyeExtentY = Math.abs(m01) * extentX + Math.abs(m11) * extentY + Math.abs(m21) * extentZ;
        float eyeExtentZ = Math.abs(m02) * extentX + Math.abs(m12) * extentY + Math.abs(m22) * extentZ;

        computeBounds(projection, eyeCenterX - eyeExtentX, eyeCenterY - eyeExtentY, eyeCenterZ - eyeExtentZ,
                eyeCenterX + eyeExtentX, eyeCenterY + eyeExtentY, eyeCenterZ + eyeExtentZ);

        int vertices = quads * 4;

        if (BATCHES.size() + DEFERRED.size() >= MAX_BATCHES || pendingVertices + vertices > MAX_VERTICES) {
            flush();
        }

        CaptureBatch batch = selectBatch();

        if (unbounded) {
            batch.include(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, draw.opaque, !draw.forceOpaque);
        } else {
            batch.include(boundsMinX, boundsMinY, boundsMaxX, boundsMaxY, draw.opaque, !draw.forceOpaque);
        }

        long pointer = batch.reserve(vertices);
        pendingVertices += vertices;

        int slot = batch.slot(draw);
        int flags = flags(draw, slot);
        int overlay = draw.overlay ? CaptureFixedFunction.overlayColor : 0;
        float alphaRef = draw.alphaRef;

        int light = draw.lightmapped ? currentLight() : 0;

        int baseColor = currentColor();
        boolean lighting = draw.lighting;
        boolean light0 = lighting && GlStateManager.LIGHT_STATES[0].enabled;
        boolean light1 = lighting && GlStateManager.LIGHT_STATES[1].enabled;

        float n00 = 0.0F, n01 = 0.0F, n02 = 0.0F, n10 = 0.0F, n11 = 0.0F, n12 = 0.0F, n20 = 0.0F, n21 = 0.0F, n22 = 0.0F;

        if (lighting) {
            modelView.normal(NORMAL_MATRIX);
            n00 = NORMAL_MATRIX.m00();
            n01 = NORMAL_MATRIX.m01();
            n02 = NORMAL_MATRIX.m02();
            n10 = NORMAL_MATRIX.m10();
            n11 = NORMAL_MATRIX.m11();
            n12 = NORMAL_MATRIX.m12();
            n20 = NORMAL_MATRIX.m20();
            n21 = NORMAL_MATRIX.m21();
            n22 = NORMAL_MATRIX.m22();
        }

        float l0x = CaptureFixedFunction.LIGHT_0_EYE.x;
        float l0y = CaptureFixedFunction.LIGHT_0_EYE.y;
        float l0z = CaptureFixedFunction.LIGHT_0_EYE.z;
        float l1x = CaptureFixedFunction.LIGHT_1_EYE.x;
        float l1y = CaptureFixedFunction.LIGHT_1_EYE.y;
        float l1z = CaptureFixedFunction.LIGHT_1_EYE.z;
        boolean normalize = draw.normalize;

        float[] positions = geometry.positions;
        float[] texCoords = geometry.texCoords;
        float[] normals = geometry.normals;

        int[] vertexColors = geometry.colors;

        for (int quad = 0; quad < quads; quad++) {
            float factor = 1.0F;

            if (lighting) {
                float nx = normals[quad * 3];
                float ny = normals[quad * 3 + 1];
                float nz = normals[quad * 3 + 2];

                float tx = n00 * nx + n10 * ny + n20 * nz;
                float ty = n01 * nx + n11 * ny + n21 * nz;
                float tz = n02 * nx + n12 * ny + n22 * nz;

                if (normalize) {
                    float length = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);

                    if (length > 0.0F) {
                        float inverse = 1.0F / length;
                        tx *= inverse;
                        ty *= inverse;
                        tz *= inverse;
                    }
                }

                factor = 0.4F;

                if (light0) {
                    factor += 0.6F * Math.max(0.0F, tx * l0x + ty * l0y + tz * l0z);
                }

                if (light1) {
                    factor += 0.6F * Math.max(0.0F, tx * l1x + ty * l1y + tz * l1z);
                }
            }

            int quadColor = lighting ? scaleColor(baseColor, factor) : baseColor;

            for (int corner = 0; corner < 4; corner++) {
                int vertex = quad * 4 + corner;
                int color = quadColor;

                if (vertexColors != null) {
                    color = lighting ? scaleColor(vertexColors[vertex], factor) : vertexColors[vertex];
                }

                float x = positions[vertex * 3];
                float y = positions[vertex * 3 + 1];
                float z = positions[vertex * 3 + 2];

                MemoryUtil.memPutFloat(pointer, m00 * x + m10 * y + m20 * z + m30);
                MemoryUtil.memPutFloat(pointer + 4, m01 * x + m11 * y + m21 * z + m31);
                MemoryUtil.memPutFloat(pointer + 8, m02 * x + m12 * y + m22 * z + m32);
                MemoryUtil.memPutFloat(pointer + 12, texCoords[vertex * 2]);
                MemoryUtil.memPutFloat(pointer + 16, texCoords[vertex * 2 + 1]);
                MemoryUtil.memPutInt(pointer + 20, color);
                MemoryUtil.memPutInt(pointer + 24, overlay);
                MemoryUtil.memPutInt(pointer + 28, light);
                MemoryUtil.memPutFloat(pointer + 32, alphaRef);
                MemoryUtil.memPutInt(pointer + 36, flags);

                pointer += CaptureBatch.STRIDE;
            }
        }

        if (vertexColors != null) {
            CaptureFixedFunction.lastVertexColor = vertexColors[vertexColors.length - 1];
            GlStateManager.clearColor();
        }

        return true;
    }

    private static boolean isRigid(Matrix4f matrix, boolean normalize) {
        float ax = matrix.m00(), ay = matrix.m01(), az = matrix.m02();
        float bx = matrix.m10(), by = matrix.m11(), bz = matrix.m12();
        float cx = matrix.m20(), cy = matrix.m21(), cz = matrix.m22();

        float a = ax * ax + ay * ay + az * az;
        float b = bx * bx + by * by + bz * bz;
        float c = cx * cx + cy * cy + cz * cz;

        if (a <= 0.0F || Math.abs(a - b) > a * 1.0E-3F || Math.abs(a - c) > a * 1.0E-3F) {
            return false;
        }

        if (Math.abs(ax * bx + ay * by + az * bz) > a * 1.0E-3F || Math.abs(ax * cx + ay * cy + az * cz) > a * 1.0E-3F
                || Math.abs(bx * cx + by * cy + bz * cz) > a * 1.0E-3F) {
            return false;
        }

        return normalize || Math.abs(a - 1.0F) < 1.0E-3F;
    }

    private static void addInstance(CuboidGeometry geometry, CaptureState draw, Matrix4f modelView) {
        int lightsVersion = CaptureFixedFunction.lightsVersion;
        InstanceGroup group = geometry.activeFlush == flushId ? geometry.activeGroup : null;

        if (group == null || !group.matches(geometry, draw, lightsVersion)) {
            group = obtainGroup();
            group.reset(geometry, draw, CaptureMatrices.PROJECTION.top(), lightsVersion);
            GROUPS.add(group);
            geometry.activeGroup = group;
            geometry.activeFlush = flushId;
        }

        group.key.absorb(draw);

        int slot = group.slot(draw);
        int flags = flags(draw, slot);

        int light = draw.lightmapped ? currentLight() : 0;
        float lightS = (light & 0xFFFF) / 65535.0F;
        float lightT = (light >>> 16) / 65535.0F;

        float lightingBits = lightingBits(draw);

        long pointer = group.reserve();

        MemoryUtil.memPutFloat(pointer, modelView.m00());
        MemoryUtil.memPutFloat(pointer + 4, modelView.m10());
        MemoryUtil.memPutFloat(pointer + 8, modelView.m20());
        MemoryUtil.memPutFloat(pointer + 12, modelView.m30());
        MemoryUtil.memPutFloat(pointer + 16, modelView.m01());
        MemoryUtil.memPutFloat(pointer + 20, modelView.m11());
        MemoryUtil.memPutFloat(pointer + 24, modelView.m21());
        MemoryUtil.memPutFloat(pointer + 28, modelView.m31());
        MemoryUtil.memPutFloat(pointer + 32, modelView.m02());
        MemoryUtil.memPutFloat(pointer + 36, modelView.m12());
        MemoryUtil.memPutFloat(pointer + 40, modelView.m22());
        MemoryUtil.memPutFloat(pointer + 44, modelView.m32());
        putUnorm8(pointer + 48, geometry.colors != null ? 0xFFFFFFFF : currentColor());
        putUnorm8(pointer + 64, draw.overlay ? CaptureFixedFunction.overlayColor : 0);
        putUnorm8(pointer + 80, flags);
        MemoryUtil.memPutFloat(pointer + 96, lightS);
        MemoryUtil.memPutFloat(pointer + 100, lightT);
        MemoryUtil.memPutFloat(pointer + 104, draw.alphaRef);
        MemoryUtil.memPutFloat(pointer + 108, lightingBits);

        if (geometry.colors != null) {
            CaptureFixedFunction.lastVertexColor = geometry.colors[geometry.colors.length - 1];
            GlStateManager.clearColor();
        }
    }

    private static InstanceGroup cuboidGroup(CaptureState draw, int lightsVersion, int bucket) {
        int scanned = 0;

        for (int i = GROUPS.size() - 1; i >= 0 && scanned < CUBOID_LOOKBACK; i--) {
            InstanceGroup candidate = GROUPS.get(i);

            if (!candidate.cuboid) {
                continue;
            }

            scanned++;

            if (candidate.arrayBucket != bucket) {
                continue;
            }

            if (bucket >= 0 ? candidate.matchesState(null, draw, lightsVersion) : candidate.matches(null, draw, lightsVersion)) {
                return candidate;
            }
        }

        InstanceGroup group = obtainGroup();
        group.reset(null, draw, CaptureMatrices.PROJECTION.top(), lightsVersion);
        group.arrayBucket = bucket;
        GROUPS.add(group);

        return group;
    }

    private static void addCuboids(CuboidModel model, CaptureState draw, Matrix4f modelView) {
        int bucket = -1;
        float layer = 0.0F;

        if (draw.textured && draw.textureFilter <= 0 && CaptureRenderer.isCuboidArrayAvailable()) {
            int entry = CuboidTextures.resolve(draw.texture);

            if (entry != -1) {
                bucket = entry >>> 16;
                layer = entry & 0xFFFF;
            }
        }

        InstanceGroup group = cuboidGroup(draw, CaptureFixedFunction.lightsVersion, bucket);
        group.key.absorb(draw);

        int slot = bucket >= 0 ? 0 : group.slot(draw);
        int flags = flags(draw, slot);
        int overlay = draw.overlay ? CaptureFixedFunction.overlayColor : 0;
        int color = currentColor();
        int light = draw.lightmapped ? currentLight() : 0;
        float alphaRef = draw.alphaRef;
        float lightingBits = lightingBits(draw);

        float m00 = modelView.m00(), m10 = modelView.m10(), m20 = modelView.m20(), m30 = modelView.m30();
        float m01 = modelView.m01(), m11 = modelView.m11(), m21 = modelView.m21(), m31 = modelView.m31();
        float m02 = modelView.m02(), m12 = modelView.m12(), m22 = modelView.m22(), m32 = modelView.m32();
        float inverseWidth = model.inverseWidth;
        float inverseHeight = model.inverseHeight;
        float[] data = model.data;

        for (int i = 0; i < model.count; i++) {
            int offset = i * CuboidModel.FLOATS;
            long pointer = group.reserveCuboid(data[offset + 11] != 0.0F);

            MemoryUtil.memPutFloat(pointer, m00);
            MemoryUtil.memPutFloat(pointer + 4, m10);
            MemoryUtil.memPutFloat(pointer + 8, m20);
            MemoryUtil.memPutFloat(pointer + 12, m30);
            MemoryUtil.memPutFloat(pointer + 16, m01);
            MemoryUtil.memPutFloat(pointer + 20, m11);
            MemoryUtil.memPutFloat(pointer + 24, m21);
            MemoryUtil.memPutFloat(pointer + 28, m31);
            MemoryUtil.memPutFloat(pointer + 32, m02);
            MemoryUtil.memPutFloat(pointer + 36, m12);
            MemoryUtil.memPutFloat(pointer + 40, m22);
            MemoryUtil.memPutFloat(pointer + 44, m32);
            MemoryUtil.memPutFloat(pointer + 48, data[offset]);
            MemoryUtil.memPutFloat(pointer + 52, data[offset + 1]);
            MemoryUtil.memPutFloat(pointer + 56, data[offset + 2]);
            MemoryUtil.memPutFloat(pointer + 60, alphaRef);
            MemoryUtil.memPutFloat(pointer + 64, data[offset + 3]);
            MemoryUtil.memPutFloat(pointer + 68, data[offset + 4]);
            MemoryUtil.memPutFloat(pointer + 72, data[offset + 5]);
            MemoryUtil.memPutFloat(pointer + 76, layer);
            MemoryUtil.memPutFloat(pointer + 80, data[offset + 6]);
            MemoryUtil.memPutFloat(pointer + 84, data[offset + 7]);
            MemoryUtil.memPutFloat(pointer + 88, data[offset + 8]);
            MemoryUtil.memPutFloat(pointer + 92, lightingBits);
            MemoryUtil.memPutFloat(pointer + 96, data[offset + 9]);
            MemoryUtil.memPutFloat(pointer + 100, data[offset + 10]);
            MemoryUtil.memPutFloat(pointer + 104, inverseWidth);
            MemoryUtil.memPutFloat(pointer + 108, inverseHeight);
            MemoryUtil.memPutInt(pointer + 112, color);
            MemoryUtil.memPutInt(pointer + 116, overlay);
            MemoryUtil.memPutInt(pointer + 120, flags);
            MemoryUtil.memPutInt(pointer + 124, light);
        }
    }

    private static CaptureBatch obtainBatch() {
        return POOL.isEmpty() ? new CaptureBatch() : POOL.remove(POOL.size() - 1);
    }

    private static InstanceGroup obtainGroup() {
        return GROUP_POOL.isEmpty() ? new InstanceGroup() : GROUP_POOL.remove(GROUP_POOL.size() - 1);
    }

    private static int flags(CaptureState draw, int slot) {
        int mode = (draw.overlay ? 1 : 0) | (draw.forceOpaque ? 2 : 0);

        return (draw.textured ? 0xFF : 0) | (draw.lightmapped ? 0xFF00 : 0) | ((mode * 85) << 16) | ((slot * 32 + (draw.premultiplied ? 16 : 0)) << 24);
    }

    private static float lightingBits(CaptureState draw) {
        if (!draw.lighting) {
            return 0.0F;
        }

        return 1.0F + (GlStateManager.LIGHT_STATES[0].enabled ? 2.0F : 0.0F) + (GlStateManager.LIGHT_STATES[1].enabled ? 4.0F : 0.0F);
    }

    private static void putUnorm8(long pointer, int value) {
        MemoryUtil.memPutFloat(pointer, (value & 0xFF) / 255.0F);
        MemoryUtil.memPutFloat(pointer + 4, ((value >>> 8) & 0xFF) / 255.0F);
        MemoryUtil.memPutFloat(pointer + 8, ((value >>> 16) & 0xFF) / 255.0F);
        MemoryUtil.memPutFloat(pointer + 12, (value >>> 24) / 255.0F);
    }

    private static boolean captureModelPartGeneric(CuboidGeometry geometry) {
        int count = geometry.quadCount * 4;

        ensureInput(count);

        hasColor = geometry.colors != null;
        hasTexture = true;
        hasLight = false;
        hasNormal = true;

        if (hasColor) {
            System.arraycopy(geometry.colors, 0, inColor, 0, count);
        }

        System.arraycopy(geometry.positions, 0, inPosition, 0, count * 3);
        System.arraycopy(geometry.texCoords, 0, inTexture, 0, count * 2);

        for (int i = 0; i < count; i++) {
            int quad = i >> 2;
            inNormal[i * 3] = geometry.normals[quad * 3];
            inNormal[i * 3 + 1] = geometry.normals[quad * 3 + 1];
            inNormal[i * 3 + 2] = geometry.normals[quad * 3 + 2];
        }

        reinterpret(count, GL11.GL_QUADS);

        return true;
    }

    public static float byteNormal(byte value) {
        return (2.0F * value + 1.0F) / 255.0F;
    }

    private static void ensureInput(int count) {
        if (inColor.length >= count) {
            return;
        }

        int capacity = Math.max(count, inColor.length * 2);

        inPosition = new float[capacity * 3];
        inTexture = new float[capacity * 2];
        inNormal = new float[capacity * 3];
        inColor = new int[capacity];
        inLight = new int[capacity];

        outPosition = new float[capacity * 3];
        outTexture = new float[capacity * 2];
        outColor = new int[capacity];
        outLight = new int[capacity];
    }

    private static int currentColor() {
        GlStateManager.Color color = GlStateManager.COLOR;

        if (color.r < 0.0F) {
            return CaptureFixedFunction.lastVertexColor;
        }

        return CaptureFixedFunction.pack(color.r, color.g, color.b, color.a);
    }

    // reinterprets the vertices to the target representation
    // nasty, but it works
    // TODO (for ren): optimise this as it is a very hot path
    private static void reinterpret(int count, int mode) {
        CaptureState draw = DRAW;
        Matrix4f modelView = CaptureMatrices.MODELVIEW.top();
        Matrix4f projection = CaptureMatrices.PROJECTION.top();
        Matrix4f texture0 = CaptureMatrices.TEXTURE[0].top();
        Matrix4f texture1 = CaptureMatrices.TEXTURE[1].top();

        boolean transformTexture = draw.textured && (texture0.properties() & Matrix4f.PROPERTY_IDENTITY) == 0;
        boolean lighting = draw.lighting;
        boolean light0 = lighting && GlStateManager.LIGHT_STATES[0].enabled;
        boolean light1 = lighting && GlStateManager.LIGHT_STATES[1].enabled;

        if (lighting) {
            modelView.normal(NORMAL_MATRIX);
        }

        int constantColor = hasColor ? 0 : currentColor();
        float lightU = CaptureFixedFunction.lightU;
        float lightV = CaptureFixedFunction.lightV;

        float eyeMinX = Float.POSITIVE_INFINITY;
        float eyeMinY = Float.POSITIVE_INFINITY;
        float eyeMinZ = Float.POSITIVE_INFINITY;
        float eyeMaxX = Float.NEGATIVE_INFINITY;
        float eyeMaxY = Float.NEGATIVE_INFINITY;
        float eyeMaxZ = Float.NEGATIVE_INFINITY;

        boolean constantLight = draw.lightmapped && !hasLight;
        int constantLightPacked = 0;

        if (constantLight) {
            float s0 = texture1.m00() * lightU + texture1.m10() * lightV + texture1.m30();
            float t0 = texture1.m01() * lightU + texture1.m11() * lightV + texture1.m31();
            constantLightPacked = unorm16(s0) | (unorm16(t0) << 16);
        }

        float l0x = CaptureFixedFunction.LIGHT_0_EYE.x;
        float l0y = CaptureFixedFunction.LIGHT_0_EYE.y;
        float l0z = CaptureFixedFunction.LIGHT_0_EYE.z;
        float l1x = CaptureFixedFunction.LIGHT_1_EYE.x;
        float l1y = CaptureFixedFunction.LIGHT_1_EYE.y;
        float l1z = CaptureFixedFunction.LIGHT_1_EYE.z;

        for (int i = 0; i < count; i++) {
            float x = inPosition[i * 3];
            float y = inPosition[i * 3 + 1];
            float z = inPosition[i * 3 + 2];

            float ex = modelView.m00() * x + modelView.m10() * y + modelView.m20() * z + modelView.m30();
            float ey = modelView.m01() * x + modelView.m11() * y + modelView.m21() * z + modelView.m31();
            float ez = modelView.m02() * x + modelView.m12() * y + modelView.m22() * z + modelView.m32();

            outPosition[i * 3] = ex;
            outPosition[i * 3 + 1] = ey;
            outPosition[i * 3 + 2] = ez;

            if (ex < eyeMinX) {
                eyeMinX = ex;
            }

            if (ex > eyeMaxX) {
                eyeMaxX = ex;
            }

            if (ey < eyeMinY) {
                eyeMinY = ey;
            }

            if (ey > eyeMaxY) {
                eyeMaxY = ey;
            }

            if (ez < eyeMinZ) {
                eyeMinZ = ez;
            }

            if (ez > eyeMaxZ) {
                eyeMaxZ = ez;
            }

            int color = hasColor ? inColor[i] : constantColor;

            if (lighting) {
                float nx = hasNormal ? inNormal[i * 3] : CaptureFixedFunction.normalX;
                float ny = hasNormal ? inNormal[i * 3 + 1] : CaptureFixedFunction.normalY;
                float nz = hasNormal ? inNormal[i * 3 + 2] : CaptureFixedFunction.normalZ;

                if (i == 0 || nx != lastNormalX || ny != lastNormalY || nz != lastNormalZ) {
                    float tx = NORMAL_MATRIX.m00() * nx + NORMAL_MATRIX.m10() * ny + NORMAL_MATRIX.m20() * nz;
                    float ty = NORMAL_MATRIX.m01() * nx + NORMAL_MATRIX.m11() * ny + NORMAL_MATRIX.m21() * nz;
                    float tz = NORMAL_MATRIX.m02() * nx + NORMAL_MATRIX.m12() * ny + NORMAL_MATRIX.m22() * nz;

                    if (draw.normalize) {
                        float length = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);

                        if (length > 0.0F) {
                            tx /= length;
                            ty /= length;
                            tz /= length;
                        }
                    }

                    float factor = 0.4F;

                    if (light0) {
                        factor += 0.6F * Math.max(0.0F, tx * l0x + ty * l0y + tz * l0z);
                    }

                    if (light1) {
                        factor += 0.6F * Math.max(0.0F, tx * l1x + ty * l1y + tz * l1z);
                    }

                    lastNormalX = nx;
                    lastNormalY = ny;
                    lastNormalZ = nz;
                    lastFactor = factor;
                    lastSourceColor = color;
                    lastLitColor = scaleColor(color, factor);
                } else if (color != lastSourceColor) {
                    lastSourceColor = color;
                    lastLitColor = scaleColor(color, lastFactor);
                }

                color = lastLitColor;
            }

            outColor[i] = color;

            float u = hasTexture ? inTexture[i * 2] : 0.0F;
            float v = hasTexture ? inTexture[i * 2 + 1] : 0.0F;

            if (transformTexture) {
                float s = texture0.m00() * u + texture0.m10() * v + texture0.m30();
                float t = texture0.m01() * u + texture0.m11() * v + texture0.m31();
                float q = texture0.m03() * u + texture0.m13() * v + texture0.m33();

                if (q != 1.0F && q != 0.0F) {
                    s /= q;
                    t /= q;
                }

                u = s;
                v = t;
            }

            outTexture[i * 2] = u;
            outTexture[i * 2 + 1] = v;

            if (constantLight) {
                outLight[i] = constantLightPacked;
            } else if (draw.lightmapped) {
                int packed = inLight[i];
                float lu = (short) packed;
                float lv = (short) (packed >>> 16);

                float s = texture1.m00() * lu + texture1.m10() * lv + texture1.m30();
                float t = texture1.m01() * lu + texture1.m11() * lv + texture1.m31();

                outLight[i] = unorm16(s) | (unorm16(t) << 16);
            } else {
                outLight[i] = 0;
            }
        }

        computeBounds(projection, eyeMinX, eyeMinY, eyeMinZ, eyeMaxX, eyeMaxY, eyeMaxZ);

        if (draw.lines) {
            unbounded = true;
        }

        emit(count, mode);
    }

    private static void computeBounds(Matrix4f projection, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        unbounded = false;
        boundsMinX = Float.POSITIVE_INFINITY;
        boundsMinY = Float.POSITIVE_INFINITY;
        boundsMaxX = Float.NEGATIVE_INFINITY;
        boundsMaxY = Float.NEGATIVE_INFINITY;

        for (int corner = 0; corner < 8; corner++) {
            float x = (corner & 1) == 0 ? minX : maxX;
            float y = (corner & 2) == 0 ? minY : maxY;
            float z = (corner & 4) == 0 ? minZ : maxZ;

            float w = projection.m03() * x + projection.m13() * y + projection.m23() * z + projection.m33();

            if (w <= 1.0E-6F) {
                unbounded = true;
                return;
            }

            float cx = (projection.m00() * x + projection.m10() * y + projection.m20() * z + projection.m30()) / w;
            float cy = (projection.m01() * x + projection.m11() * y + projection.m21() * z + projection.m31()) / w;

            boundsMinX = Math.min(boundsMinX, cx);
            boundsMinY = Math.min(boundsMinY, cy);
            boundsMaxX = Math.max(boundsMaxX, cx);
            boundsMaxY = Math.max(boundsMaxY, cy);
        }
    }

    private static int unorm16(float value) {
        if (value <= 0.0F) {
            return 0;
        }

        if (value >= 1.0F) {
            return 0xFFFF;
        }

        return (int) (value * 65535.0F + 0.5F);
    }

    private static int scaleColor(int color, float factor) {
        int r = Math.min(255, (int) ((color & 0xFF) * factor + 0.5F));
        int g = Math.min(255, (int) (((color >>> 8) & 0xFF) * factor + 0.5F));
        int b = Math.min(255, (int) (((color >>> 16) & 0xFF) * factor + 0.5F));

        return (color & 0xFF000000) | r | (g << 8) | (b << 16);
    }

    private static CaptureBatch selectBatch() {
        CaptureState draw = DRAW;

        if (deferDepth > 0) {
            for (int i = 0; i < DEFERRED.size(); i++) {
                CaptureBatch batch = DEFERRED.get(i);

                if (batch.accepts(draw)) {
                    batch.key.absorb(draw);
                    return batch;
                }
            }

            CaptureBatch batch = obtainBatch();
            batch.reset(draw, CaptureMatrices.PROJECTION.top());
            DEFERRED.add(batch);

            return batch;
        }

        boolean opaque = draw.opaque;

        int scanned = 0;

        for (int i = BATCHES.size() - 1; i >= 0 && scanned < LOOKBACK; i--, scanned++) {
            CaptureBatch batch = BATCHES.get(i);

            if (batch.accepts(draw)) {
                batch.key.absorb(draw);
                return batch;
            }

            if (opaque && batch.opaque) {
                continue;
            }

            if (unbounded || batch.overlaps(boundsMinX, boundsMinY, boundsMaxX, boundsMaxY)) {
                break;
            }
        }

        CaptureBatch batch = obtainBatch();
        batch.reset(draw, CaptureMatrices.PROJECTION.top());
        BATCHES.add(batch);

        return batch;
    }

    private static void emit(int count, int mode) {
        int vertices = outputVertexCount(count, mode);

        if (vertices == 0) {
            return;
        }

        if (BATCHES.size() + DEFERRED.size() >= MAX_BATCHES || pendingVertices + vertices > MAX_VERTICES) {
            flush();
        }

        CaptureBatch batch = selectBatch();

        if (unbounded) {
            batch.include(Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, DRAW.opaque, !DRAW.forceOpaque);
        } else {
            batch.include(boundsMinX, boundsMinY, boundsMaxX, boundsMaxY, DRAW.opaque, !DRAW.forceOpaque);
        }

        long pointer = batch.reserve(vertices);
        pendingVertices += vertices;

        CaptureState draw = DRAW;
        boolean flat = draw.flatShading;
        int overlay = draw.overlay ? CaptureFixedFunction.overlayColor : 0;
        int slot = batch.slot(draw);
        int flags = flags(draw, slot);
        float alphaRef = draw.alphaRef;

        switch (mode) {
            case GL11.GL_QUADS -> {
                for (int i = 0; i + 3 < count; i += 4) {
                    pointer = quad(pointer, i, i + 1, i + 2, i + 3, flat, outColor[i + 3], overlay, flags, alphaRef);
                }
            }
            case GL11.GL_TRIANGLES -> {
                for (int i = 0; i + 2 < count; i += 3) {
                    pointer = quad(pointer, i, i + 1, i + 2, i + 2, flat, outColor[i + 2], overlay, flags, alphaRef);
                }
            }
            case GL11.GL_TRIANGLE_STRIP -> {
                for (int i = 0; i + 2 < count; i++) {
                    if ((i & 1) == 0) {
                        pointer = quad(pointer, i, i + 1, i + 2, i + 2, flat, outColor[i + 2], overlay, flags, alphaRef);
                    } else {
                        pointer = quad(pointer, i + 1, i, i + 2, i + 2, flat, outColor[i + 2], overlay, flags, alphaRef);
                    }
                }
            }
            case GL11.GL_TRIANGLE_FAN -> {
                for (int i = 1; i + 1 < count; i++) {
                    pointer = quad(pointer, 0, i, i + 1, i + 1, flat, outColor[i + 1], overlay, flags, alphaRef);
                }
            }
            case GL11.GL_POLYGON -> {
                for (int i = 1; i + 1 < count; i++) {
                    pointer = quad(pointer, 0, i, i + 1, i + 1, flat, outColor[0], overlay, flags, alphaRef);
                }
            }
            case GL11.GL_QUAD_STRIP -> {
                for (int i = 0; i + 3 < count; i += 2) {
                    pointer = quad(pointer, i, i + 1, i + 3, i + 2, flat, outColor[i + 3], overlay, flags, alphaRef);
                }
            }
            case GL11.GL_LINES -> {
                for (int i = 0; i + 1 < count; i += 2) {
                    pointer = line(pointer, i, i + 1, flat, outColor[i + 1], overlay, flags, alphaRef);
                }
            }
            case GL11.GL_LINE_STRIP -> {
                for (int i = 0; i + 1 < count; i++) {
                    pointer = line(pointer, i, i + 1, flat, outColor[i + 1], overlay, flags, alphaRef);
                }
            }
            case GL11.GL_LINE_LOOP -> {
                for (int i = 0; i + 1 < count; i++) {
                    pointer = line(pointer, i, i + 1, flat, outColor[i + 1], overlay, flags, alphaRef);
                }

                pointer = line(pointer, count - 1, 0, flat, outColor[0], overlay, flags, alphaRef);
            }
            default -> {
            }
        }
    }

    private static int outputVertexCount(int count, int mode) {
        return switch (mode) {
            case GL11.GL_QUADS -> (count / 4) * 4;
            case GL11.GL_TRIANGLES -> (count / 3) * 4;
            case GL11.GL_TRIANGLE_STRIP, GL11.GL_TRIANGLE_FAN, GL11.GL_POLYGON -> Math.max(0, count - 2) * 4;
            case GL11.GL_QUAD_STRIP -> Math.max(0, (count - 2) / 2) * 4;
            case GL11.GL_LINES -> (count / 2) * 2;
            case GL11.GL_LINE_STRIP -> Math.max(0, count - 1) * 2;
            case GL11.GL_LINE_LOOP -> count >= 2 ? count * 2 : 0;
            default -> 0;
        };
    }

    private static long quad(long pointer, int a, int b, int c, int d, boolean flat, int provoking, int overlay, int flags, float alphaRef) {
        pointer = vertex(pointer, a, flat, provoking, overlay, flags, alphaRef);
        pointer = vertex(pointer, b, flat, provoking, overlay, flags, alphaRef);
        pointer = vertex(pointer, c, flat, provoking, overlay, flags, alphaRef);
        return vertex(pointer, d, flat, provoking, overlay, flags, alphaRef);
    }

    private static long line(long pointer, int a, int b, boolean flat, int provoking, int overlay, int flags, float alphaRef) {
        pointer = vertex(pointer, a, flat, provoking, overlay, flags, alphaRef);
        return vertex(pointer, b, flat, provoking, overlay, flags, alphaRef);
    }

    private static long vertex(long pointer, int index, boolean flat, int provoking, int overlay, int flags, float alphaRef) {
        MemoryUtil.memPutFloat(pointer, outPosition[index * 3]);
        MemoryUtil.memPutFloat(pointer + 4, outPosition[index * 3 + 1]);
        MemoryUtil.memPutFloat(pointer + 8, outPosition[index * 3 + 2]);
        MemoryUtil.memPutFloat(pointer + 12, outTexture[index * 2]);
        MemoryUtil.memPutFloat(pointer + 16, outTexture[index * 2 + 1]);
        MemoryUtil.memPutInt(pointer + 20, flat ? provoking : outColor[index]);
        MemoryUtil.memPutInt(pointer + 24, overlay);
        MemoryUtil.memPutInt(pointer + 28, outLight[index]);
        MemoryUtil.memPutFloat(pointer + 32, alphaRef);
        MemoryUtil.memPutInt(pointer + 36, flags);

        return pointer + CaptureBatch.STRIDE;
    }
}
