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

import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRendering;
import net.caffeinemc.mods.sodium.mixin.fabric.MixinBlockRenderDispatcher;
import net.minecraft.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.vertex.BufferBuilder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldView;

public class FluidRenderingImpl {
	private static final ThreadLocal<FluidRendering.DefaultRenderer> CURRENT_DEFAULT_RENDERER = new ThreadLocal<>();
	private static final FluidRendering.DefaultRenderer VANILLA_RENDERER = new FluidRendering.DefaultRenderer() { };

	private FluidRenderingImpl() {
	}

	public static void render(FluidRenderHandler handler, WorldView level, BlockPos pos, BufferBuilder output, BlockState blockState, FluidRendering.DefaultRenderer defaultRenderer) {
		FluidRendering.DefaultRenderer previous = CURRENT_DEFAULT_RENDERER.get();
		CURRENT_DEFAULT_RENDERER.set(defaultRenderer);

		try {
			handler.renderFluid(pos, level, output, blockState);
		} finally {
			CURRENT_DEFAULT_RENDERER.set(previous);
		}
	}

	public static void renderDefault(FluidRenderHandler handler, WorldView level, BlockPos pos, BufferBuilder output, BlockState blockState) {
		FluidRendering.DefaultRenderer renderer = CURRENT_DEFAULT_RENDERER.get();

		if (renderer == null) {
			renderer = VANILLA_RENDERER;
		}

		renderer.render(handler, level, pos, output, blockState);
	}

	public static void renderVanillaDefault(WorldView level, BlockPos pos, BufferBuilder output, BlockState blockState) {
		((MixinBlockRenderDispatcher) Minecraft.getInstance().getBlockRenderDispatcher()).sodium$getLiquidRenderer().render(level, blockState, pos, output);
	}
}
