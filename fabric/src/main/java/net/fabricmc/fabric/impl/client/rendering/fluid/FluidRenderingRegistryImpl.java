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

package net.fabricmc.fabric.impl.client.rendering.fluid;

import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidModel;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidTintSource;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.client.render.texture.TextureAtlasSprite;
import net.minecraft.client.world.color.BiomeColors;
import net.minecraft.resource.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;

public class FluidRenderingRegistryImpl {
	private static final Map<Block, FluidRenderHandler> HANDLERS = new IdentityHashMap<>();
	private static final Map<Block, FluidModel> MODELS = new IdentityHashMap<>();
	private static final Object2BooleanMap<Block> TRANSPARENCY_FOR_OVERLAY = new Object2BooleanOpenHashMap<>();
	private static final FluidRenderHandler DEFAULT_RENDER_HANDLER = new FluidRenderHandler() { };

	private static volatile Map<Block, TextureAtlasSprite[]> bakedSprites = Collections.emptyMap();

	public static final FluidTintSource WATER_TINT = (state, level, pos) -> level != null && pos != null ? BiomeColors.getWaterFogColor(level, pos) : 0xFFFFFF;

	static {
		FluidModel water = new FluidModel(new Identifier("minecraft", "blocks/water_still"), new Identifier("minecraft", "blocks/water_flow"), WATER_TINT);
		FluidModel lava = new FluidModel(new Identifier("minecraft", "blocks/lava_still"), new Identifier("minecraft", "blocks/lava_flow"));

		MODELS.put(Blocks.WATER, water);
		MODELS.put(Blocks.FLOWING_WATER, water);
		MODELS.put(Blocks.LAVA, lava);
		MODELS.put(Blocks.FLOWING_LAVA, lava);
	}

	private FluidRenderingRegistryImpl() {
	}

	public static FluidRenderHandler get(Block fluid) {
		return HANDLERS.getOrDefault(fluid, DEFAULT_RENDER_HANDLER);
	}

	@Nullable
	public static FluidRenderHandler getOverride(Block fluid) {
		return HANDLERS.get(fluid);
	}

	@Nullable
	public static FluidModel getModel(Block fluid) {
		return MODELS.get(fluid);
	}

	public static void register(Block fluid, FluidModel model, FluidRenderHandler renderer) {
		Objects.requireNonNull(fluid, "fluid cannot be null");
		Objects.requireNonNull(model, "model cannot be null");
		Objects.requireNonNull(renderer, "renderer cannot be null");

		HANDLERS.put(fluid, renderer);
		MODELS.put(fluid, model);
	}

	public static void register(Block fluid, FluidModel model) {
		Objects.requireNonNull(fluid, "fluid cannot be null");
		Objects.requireNonNull(model, "model cannot be null");

		MODELS.put(fluid, model);
	}

	public static void setBlockTransparency(Block block, boolean transparent) {
		TRANSPARENCY_FOR_OVERLAY.put(block, transparent);
	}

	public static boolean isBlockTransparent(Block block) {
		return TRANSPARENCY_FOR_OVERLAY.getOrDefault(block, false);
	}

	public static Map<Block, FluidModel> getModels() {
		return Collections.unmodifiableMap(MODELS);
	}

	public static TextureAtlasSprite @Nullable [] getSprites(Block fluid) {
		return bakedSprites.get(fluid);
	}

	public static void bakeSprites(TextureAtlas atlas) {
		Map<Block, TextureAtlasSprite[]> sprites = new IdentityHashMap<>();
		Map<FluidModel, TextureAtlasSprite[]> byModel = new IdentityHashMap<>();

		for (Map.Entry<Block, FluidModel> entry : MODELS.entrySet()) {
			TextureAtlasSprite[] baked = byModel.computeIfAbsent(entry.getValue(), model -> new TextureAtlasSprite[] {
					atlas.getSprite(model.stillTexture().toString()),
					atlas.getSprite(model.flowingTexture().toString()),
					model.overlayTexture() != null ? atlas.getSprite(model.overlayTexture().toString()) : null
			});

			sprites.put(entry.getKey(), baked);
		}

		bakedSprites = sprites;
	}

	public static void registerTextures(TextureAtlas atlas) {
		for (FluidModel model : MODELS.values()) {
			atlas.registerSprite(model.stillTexture());
			atlas.registerSprite(model.flowingTexture());

			if (model.overlayTexture() != null) {
				atlas.registerSprite(model.overlayTexture());
			}
		}
	}

	public static TextureAtlas getBlockAtlas() {
		return Minecraft.getInstance().getBlocksAtlas();
	}
}
