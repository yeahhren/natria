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

import net.minecraft.resource.Identifier;
import org.jspecify.annotations.Nullable;

public record FluidModel(Identifier stillTexture, Identifier flowingTexture, @Nullable Identifier overlayTexture, @Nullable FluidTintSource tintSource) {
	public FluidModel(Identifier stillTexture, Identifier flowingTexture) {
		this(stillTexture, flowingTexture, null, null);
	}

	public FluidModel(Identifier stillTexture, Identifier flowingTexture, @Nullable FluidTintSource tintSource) {
		this(stillTexture, flowingTexture, null, tintSource);
	}
}
