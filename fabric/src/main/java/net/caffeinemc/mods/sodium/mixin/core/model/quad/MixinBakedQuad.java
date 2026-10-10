package net.caffeinemc.mods.sodium.mixin.core.model.quad;

import net.caffeinemc.mods.sodium.client.model.quad.BakedQuadView;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFlags;
import net.caffeinemc.mods.sodium.client.render.texture.SpriteFinderCache;
import net.minecraft.client.render.model.block.BakedQuad;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BakedQuad.class)
public abstract class MixinBakedQuad implements BakedQuadView {
    @Unique
    private static final int STRIDE = 7;

    @Shadow
    @Final
    protected int[] vertices;

    @Shadow
    @Final
    protected int tintIndex;

    @Shadow
    @Final
    protected Direction face;

    @Unique
    private int flags;

    @Unique
    private int normal;

    @Unique
    private ModelQuadFacing normalFace = null;

    @Unique
    private boolean shade;

    @Unique
    private TextureAtlasSprite sprite;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void init(int[] vertices, int tintIndex, Direction face, CallbackInfo ci) {
        this.normal = this.calculateNormal();
        this.normalFace = ModelQuadFacing.fromPackedNormal(this.normal);

        this.flags = ModelQuadFlags.getQuadFlags(this, face);
        this.shade = face == null || this.vertices[3] == getShadeColor(face);
    }

    @Unique
    private static int getShadeColor(Direction face) {
        float shade = switch (face) {
            case DOWN -> 0.5F;
            case NORTH, SOUTH -> 0.8F;
            case WEST, EAST -> 0.6F;
            default -> 1.0F;
        };

        int value = Math.clamp((int) (shade * 255.0F), 0, 255);
        return 0xFF000000 | value << 16 | value << 8 | value;
    }

    @Override
    public float getX(int idx) {
        return Float.intBitsToFloat(this.vertices[idx * STRIDE]);
    }

    @Override
    public float getY(int idx) {
        return Float.intBitsToFloat(this.vertices[idx * STRIDE + 1]);
    }

    @Override
    public float getZ(int idx) {
        return Float.intBitsToFloat(this.vertices[idx * STRIDE + 2]);
    }

    @Override
    public int getColor(int idx) {
        return this.shade ? 0xFFFFFFFF : this.vertices[idx * STRIDE + 3];
    }

    @Override
    public int getVertexNormal(int idx) {
        return this.normal;
    }

    @Override
    public int getLight(int idx) {
        return 0;
    }

    @Override
    public TextureAtlasSprite getSprite() {
        TextureAtlasSprite sprite = this.sprite;

        if (sprite == null) {
            this.sprite = sprite = SpriteFinderCache.forBlockAtlas().find(this);
        }

        return sprite;
    }

    @Override
    public float getTexU(int idx) {
        return Float.intBitsToFloat(this.vertices[idx * STRIDE + 4]);
    }

    @Override
    public float getTexV(int idx) {
        return Float.intBitsToFloat(this.vertices[idx * STRIDE + 5]);
    }

    @Override
    public int getFlags() {
        return this.flags;
    }

    @Override
    public ModelQuadFacing getNormalFace() {
        return this.normalFace;
    }

    @Override
    public int getFaceNormal() {
        return this.normal;
    }

    @Override
    public Direction getLightFace() {
        return this.face;
    }

    @Override
    public int getMaxLightQuad(int idx) {
        return this.getLight(idx);
    }

    @Override
    public int getLightEmission() {
        return 0;
    }

    @Override
    public boolean hasShade() {
        return this.shade;
    }

    @Override
    public boolean hasAO() {
        return true;
    }
}
