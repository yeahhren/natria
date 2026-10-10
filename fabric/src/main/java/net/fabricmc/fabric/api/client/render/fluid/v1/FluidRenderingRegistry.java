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

package net.fabricmc.fabric.api.client.render.fluid.v1;

import net.fabricmc.fabric.impl.client.rendering.fluid.FluidRenderingRegistryImpl;
import net.minecraft.block.Block;
import org.jspecify.annotations.Nullable;

public class FluidRenderingRegistry {
	private FluidRenderingRegistry() {
	}

	public static FluidRenderHandler get(Block fluid) {
		return FluidRenderingRegistryImpl.get(fluid);
	}

	@Nullable
	public static FluidRenderHandler getOverride(Block fluid) {
		return FluidRenderingRegistryImpl.getOverride(fluid);
	}

	@Nullable
	public static FluidModel getModel(Block fluid) {
		return FluidRenderingRegistryImpl.getModel(fluid);
	}

	public static void register(Block fluid, FluidModel model, FluidRenderHandler renderer) {
		FluidRenderingRegistryImpl.register(fluid, model, renderer);
	}

	public static void register(Block fluid, FluidModel model) {
		FluidRenderingRegistryImpl.register(fluid, model);
	}

	public static void register(Block still, Block flow, FluidModel model, FluidRenderHandler renderer) {
		register(still, model, renderer);
		register(flow, model, renderer);
	}

	public static void register(Block still, Block flow, FluidModel model) {
		register(still, model);
		register(flow, model);
	}

	public static void setBlockTransparency(Block block, boolean transparent) {
		FluidRenderingRegistryImpl.setBlockTransparency(block, transparent);
	}

	public static boolean isBlockTransparent(Block block) {
		return FluidRenderingRegistryImpl.isBlockTransparent(block);
	}
}
