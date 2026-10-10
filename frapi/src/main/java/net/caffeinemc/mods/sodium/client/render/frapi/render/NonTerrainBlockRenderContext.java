/*
 * Copyright (c) 2016, 2017, 2018, 2019 FabricMC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package net.caffeinemc.mods.sodium.client.render.frapi.render;

import net.caffeinemc.mods.sodium.api.texture.SpriteUtil;
import net.caffeinemc.mods.sodium.api.util.ColorARGB;
import net.caffeinemc.mods.sodium.api.util.ColorMixer;
import net.caffeinemc.mods.sodium.client.model.light.LightMode;
import net.caffeinemc.mods.sodium.client.model.light.LightPipelineProvider;
import net.caffeinemc.mods.sodium.client.model.light.data.SingleBlockLightDataCache;
import net.caffeinemc.mods.sodium.client.render.frapi.wrapper.MutableQuadViewWrapper;
import net.caffeinemc.mods.sodium.client.render.model.AbstractBlockRenderContext;
import net.caffeinemc.mods.sodium.client.render.model.MutableQuadViewImpl;
import net.caffeinemc.mods.sodium.client.render.model.SodiumShadeMode;
import net.caffeinemc.mods.sodium.client.render.texture.SpriteFinderCache;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.render.AltModelBlockRenderer;
import net.minecraft.block.Block;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.WorldView;
import org.joml.Vector3f;
import org.jspecify.annotations.NonNull;

import java.util.Random;

public class NonTerrainBlockRenderContext extends AbstractBlockRenderContext implements AltModelBlockRenderer, QuadTransform {
    private final boolean allowAO;
    private final SingleBlockLightDataCache lightDataCache = new SingleBlockLightDataCache();

    private boolean defaultAo;
    private final Vector3f offset = new Vector3f();
    private int tintCacheIndex = -1;
    private int tintCacheValue;

    public NonTerrainBlockRenderContext(boolean ambientOcclusion, boolean cull) {
        this.allowAO = ambientOcclusion;
        this.enableCulling = cull;
        this.lighters = new LightPipelineProvider(this.lightDataCache);
        this.random = new Random(42L);
    }

    private int getTintColor(final WorldView level, final BlockState state, final BlockPos pos, final int tintIndex) {
        if (this.tintCacheIndex == tintIndex) {
            return this.tintCacheValue;
        } else {
            int tintColor = 0xFF000000 | state.getBlock().getColorTint(level, pos, tintIndex);
            this.tintCacheIndex = tintIndex;
            this.tintCacheValue = tintColor;
            return tintColor;
        }
    }

    private void resetTintCache() {
        this.tintCacheIndex = -1;
    }

    @Override
    public void tesselateBlock(@NonNull QuadEmitter output, float x, float y, float z, @NonNull WorldView level, @NonNull BlockPos pos, BlockState blockState, @NonNull BakedModel model, long seed) {
        this.level = level;
        this.state = blockState;
        this.pos = pos;

        Block block = blockState.getBlock();
        Block.OffsetType offsetType = block.getOffsetType();
        float offsetX = 0.0f, offsetY = 0.0f, offsetZ = 0.0f;

        if (offsetType != Block.OffsetType.NONE) {
            long hash = MathHelper.hashCode(pos.getX(), pos.getY(), pos.getZ());
            offsetX = (float) ((((hash >> 16) & 15L) / 15.0F - 0.5D) * 0.5D);
            offsetZ = (float) ((((hash >> 24) & 15L) / 15.0F - 0.5D) * 0.5D);

            if (offsetType == Block.OffsetType.XYZ) {
                offsetY = (float) ((((hash >> 20) & 15L) / 15.0F - 1.0D) * 0.2D);
            }
        }

        this.offset.set(x + offsetX, y + offsetY, z + offsetZ);
        this.defaultAo = this.allowAO && block.getLight() == 0 && model.useAmbientOcclusion();

        this.lightDataCache.reset(pos, level);
        this.prepareCulling(this.enableCulling);

        this.random.setSeed(seed);

        output.clear();
        output.pushTransform(this);

        ((FabricBlockStateModel) model).emitQuads(output, level, pos, this.state, this.random, this::isFaceCulled);

        this.level = null;
        output.popTransform();
        this.lightDataCache.release();
        this.resetTintCache();
    }
    @Override
    protected void processQuad(MutableQuadViewImpl quad) {
        // The quad's ambientOcclusion TriState overrides the model default and TRUE only has an effect if AO is enabled globally, per the FRAPI MutableQuadView#ambientOcclusion contract.
        final boolean useAo = this.allowAO && quad.ambientOcclusion().toBoolean(this.defaultAo);
        final LightMode lightMode = useAo ? LightMode.SMOOTH : LightMode.FLAT;
        final SodiumShadeMode shadeMode = quad.getShadeMode();
        final boolean emissive = quad.emissive();

        this.tintQuad(quad);
        this.shadeQuad(quad, lightMode, emissive, shadeMode);
        quad.translate(this.offset.x, this.offset.y, this.offset.z);
        var sprite = quad.sprite(SpriteFinderCache.forBlockAtlas());
        if (sprite != null) {
            SpriteUtil.INSTANCE.markSpriteActive(sprite);
        }
    }

    private void tintQuad(MutableQuadViewImpl quad) {
        int tintIndex = quad.getTintIndex();

        if (tintIndex != -1) {
            int tint = this.getTintColor(this.level, this.state, this.pos, tintIndex);

            for (int i = 0; i < 4; i++) {
                quad.setColor(i, ColorMixer.mulComponentWise(tint, quad.baseColor(i)));
            }
        }
    }

    @Override
    protected void shadeQuad(MutableQuadViewImpl quad, LightMode lightMode, boolean emissive, SodiumShadeMode shadeMode) {
        super.shadeQuad(quad, lightMode, emissive, shadeMode);

        float[] brightnesses = this.quadLightData.br;

        for (int i = 0; i < 4; i++) {
            quad.setColor(i, ColorARGB.mulRGB(quad.baseColor(i), brightnesses[i]));
        }
    }

    @Override
    public boolean transform(MutableQuadView mutableQuadView) {
        this.renderQuad(((MutableQuadViewWrapper) mutableQuadView).getOriginal());
        return true;
    }
}
