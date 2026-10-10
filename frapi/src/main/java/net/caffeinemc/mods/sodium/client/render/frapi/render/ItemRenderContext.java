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
import net.caffeinemc.mods.sodium.client.render.frapi.SodiumRenderer;
import net.caffeinemc.mods.sodium.client.render.texture.SpriteFinderCache;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.model.FabricBlockStateModel;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.model.block.BakedModel;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.render.texture.TextureUtil;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.client.render.vertex.Tesselator;
import net.minecraft.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Random;

public class ItemRenderContext {
    private static final ThreadLocal<ItemRenderContext> CONTEXTS = ThreadLocal.withInitial(ItemRenderContext::new);

    private final QuadEmitter emitter = SodiumRenderer.INSTANCE.quadEmitter(this::bufferQuad);
    private final Random random = new Random();

    private @Nullable BufferBuilder bufferBuilder;
    private @Nullable ItemStack stack;
    private int color;

    public static void render(BakedModel model, int color, @Nullable ItemStack stack) {
        CONTEXTS.get().renderModel(model, color, stack);
    }

    private void renderModel(BakedModel model, int color, @Nullable ItemStack stack) {
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder bufferBuilder = tesselator.getBuffer();
        bufferBuilder.begin(7, DefaultVertexFormat.BLOCK_NORMALS);

        this.bufferBuilder = bufferBuilder;
        this.stack = stack;
        this.color = color;
        this.random.setSeed(42L);

        this.emitter.clear();
        ((FabricBlockStateModel) model).emitItemQuads(this.emitter, stack, this.random);

        this.bufferBuilder = null;
        this.stack = null;

        tesselator.end();
    }

    private void bufferQuad(MutableQuadView quad) {
        int color = this.color;

        if (color == -1 && this.stack != null && quad.tintIndex() != -1) {
            color = this.stack.getItem().getColorTint(this.stack, quad.tintIndex());

            if (GameRenderer.anaglyphEnabled) {
                color = TextureUtil.getAnaglyphColor(color);
            }

            color |= 0xFF000000;
        }

        if (color != -1) {
            quad.multiplyColor(color);
        }

        if (quad.animated()) {
            TextureAtlasSprite sprite = SpriteFinderCache.forBlockAtlas().find(quad.u(0) * 0.5f + quad.u(2) * 0.5f, quad.v(0) * 0.5f + quad.v(2) * 0.5f);

            if (sprite != null) {
                SpriteUtil.INSTANCE.markSpriteActive(sprite);
            }
        }

        quad.buffer(this.bufferBuilder);
    }
}
