package net.caffeinemc.mods.sodium.client.render.frapi.wrapper;

import net.caffeinemc.mods.sodium.api.util.ColorARGB;
import net.caffeinemc.mods.sodium.api.util.NormI8;
import net.caffeinemc.mods.sodium.api.vertex.attributes.common.ColorAttribute;
import net.caffeinemc.mods.sodium.api.vertex.attributes.common.LightAttribute;
import net.caffeinemc.mods.sodium.api.vertex.attributes.common.NormalAttribute;
import net.caffeinemc.mods.sodium.api.vertex.attributes.common.PositionAttribute;
import net.caffeinemc.mods.sodium.api.vertex.attributes.common.TextureAttribute;
import net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter;
import net.caffeinemc.mods.sodium.client.render.model.QuadViewImpl;
import net.caffeinemc.mods.sodium.client.render.model.SodiumQuadAtlas;
import net.caffeinemc.mods.sodium.client.render.model.SodiumShadeMode;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadAtlas;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.ShadeMode;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.render.block.BlockLayer;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.client.render.vertex.VertexFormat;
import net.minecraft.util.math.Direction;
import org.joml.*;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

public class QuadViewWrapper implements QuadView {
    private static final TriState[] TO_FABRIC = new TriState[] {
        TriState.FALSE, TriState.DEFAULT, TriState.TRUE
    };

    private static final VertexFormat BUFFER_FORMAT = new VertexFormat()
            .addElement(DefaultVertexFormat.POSITION_ELEMENT)
            .addElement(DefaultVertexFormat.COLOR_ELEMENT)
            .addElement(DefaultVertexFormat.UV0_ELEMENT)
            .addElement(DefaultVertexFormat.UV1_ELEMENT)
            .addElement(DefaultVertexFormat.NORMAL_ELEMENT)
            .addElement(DefaultVertexFormat.PADDING_ELEMENT);
    private static final int BUFFER_STRIDE = 32;

    private QuadViewImpl quad;
    private final Vector4f posVec = new Vector4f();
    private final Vector3f normalVec = new Vector3f();
    private final Vector3f normalVec1 = new Vector3f();

    public QuadViewWrapper(QuadViewImpl quad) {
        this.quad = quad;
    }

    @Override
    public float x(int vertexIndex) {
        return this.quad.getX(vertexIndex);
    }

    @Override
    public float y(int vertexIndex) {
        return this.quad.getY(vertexIndex);
    }

    @Override
    public float z(int vertexIndex) {
        return this.quad.getZ(vertexIndex);
    }

    @Override
    public float posByIndex(int vertexIndex, int coordinateIndex) {
        return this.quad.posByIndex(vertexIndex, coordinateIndex);
    }

    @Override
    public Vector3f copyPos(int vertexIndex, @Nullable Vector3f target) {
        return this.quad.copyPos(vertexIndex, target);
    }

    @Override
    public int color(int vertexIndex) {
        return this.quad.getColor(vertexIndex);
    }

    @Override
    public float u(int vertexIndex) {
        return this.quad.getTexU(vertexIndex);
    }

    @Override
    public float v(int vertexIndex) {
        return this.quad.getTexV(vertexIndex);
    }

    @Override
    public Vector2f copyUv(int vertexIndex, @Nullable Vector2f target) {
        return this.quad.copyUv(vertexIndex, target);
    }

    @Override
    public int lightmap(int vertexIndex) {
        return this.quad.getLight(vertexIndex);
    }

    @Override
    public boolean hasNormal(int vertexIndex) {
        return this.quad.hasNormal(vertexIndex);
    }

    @Override
    public float normalX(int vertexIndex) {
        return this.quad.normalX(vertexIndex);
    }

    @Override
    public float normalY(int vertexIndex) {
        return this.quad.normalY(vertexIndex);
    }

    @Override
    public float normalZ(int vertexIndex) {
        return this.quad.normalZ(vertexIndex);
    }

    @Override
    public @Nullable Vector3f copyNormal(int vertexIndex, @Nullable Vector3f target) {
        return this.quad.copyNormal(vertexIndex, target);
    }

    @Override
    public Vector3fc faceNormal() {
        return this.quad.faceNormal();
    }

    @Override
    public @NonNull Direction lightFace() {
        return this.quad.getLightFace();
    }

    @Override
    public @Nullable Direction nominalFace() {
        return this.quad.getNominalFace();
    }

    @Override
    public @Nullable Direction cullFace() {
        return this.quad.getCullFace();
    }

    @Override
    public @Nullable BlockLayer chunkLayer() {
        return this.quad.getRenderType();
    }

    @Override
    public boolean emissive() {
        return this.quad.emissive();
    }

    @Override
    public @Nullable Direction shadeDirectionOverride() {
        return this.quad.shadeDirectionOverride();
    }

    @Override
    public TriState ambientOcclusion() {
        return TO_FABRIC[this.quad.ambientOcclusion().ordinal()];
    }

    @Override
    public ShadeMode shadeMode() {
        return this.quad.getShadeMode() == SodiumShadeMode.ENHANCED ? ShadeMode.ENHANCED : ShadeMode.VANILLA;
    }

    @Override
    public boolean animated() {
        return this.quad.animated();
    }

    public QuadAtlas atlas() {
        return this.quad.getQuadAtlas() == SodiumQuadAtlas.BLOCK ? QuadAtlas.BLOCK : QuadAtlas.ITEM;
    }

    @Override
    public int tintIndex() {
        return this.quad.getTintIndex();
    }

    @Override
    public int tag() {
        return this.quad.getTag();
    }

    @Override
    public final void buffer(BufferBuilder bufferBuilder) {
        final Vector3f normalVec = this.normalVec;
        final Vector3fc faceNormal = this.faceNormal();

        try (MemoryStack stack = MemoryStack.stackPush()) {
            long buffer = stack.nmalloc(4 * BUFFER_STRIDE);
            long ptr = buffer;

            for (int i = 0; i < 4; i++) {
                if (this.hasNormal(i)) {
                    this.copyNormal(i, normalVec);
                } else {
                    normalVec.set(faceNormal);
                }

                PositionAttribute.put(ptr, this.x(i), this.y(i), this.z(i));
                ColorAttribute.set(ptr + 12L, ColorARGB.toABGR(this.color(i)));
                TextureAttribute.put(ptr + 16L, this.u(i), this.v(i));
                LightAttribute.set(ptr + 24L, this.lightmap(i));
                NormalAttribute.set(ptr + 28L, NormI8.pack(normalVec));
                ptr += BUFFER_STRIDE;
            }

            VertexBufferWriter.of(bufferBuilder).push(stack, buffer, 4, BUFFER_FORMAT);
        }
    }

    public QuadViewImpl getOriginal() {
        return this.quad;
    }

    protected void setDelegate(QuadViewImpl impl) {
        this.quad = impl;
    }
}
