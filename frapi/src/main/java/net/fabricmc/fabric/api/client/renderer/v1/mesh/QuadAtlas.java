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

package net.fabricmc.fabric.api.client.renderer.v1.mesh;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.resource.Identifier;

/**
 * An atlas texture that a {@link QuadView} uses.
 */
public enum QuadAtlas {
	BLOCK(TextureAtlas.BLOCKS_LOCATION, new Identifier("blocks")),
	ITEM(TextureAtlas.BLOCKS_LOCATION, new Identifier("items"));

	private final Identifier textureLocation;
	private final Identifier id;

	QuadAtlas(Identifier textureLocation, Identifier id) {
		this.textureLocation = textureLocation;
		this.id = id;
	}

	/**
	 * {@return the quad atlas for the given atlas texture location or null if no corresponding quad atlas exists}
	 */
	@Nullable
	public static QuadAtlas ofLocation(Identifier atlasTextureLocation) {
		if (atlasTextureLocation.equals(TextureAtlas.BLOCKS_LOCATION)) {
			return BLOCK;
		} else {
			return null;
		}
	}

	/**
	 * {@return the quad atlas for the given atlas ID or null if no corresponding quad atlas exists}
	 */
	@Nullable
	public static QuadAtlas ofId(Identifier atlasId) {
		if (atlasId.equals(BLOCK.id)) {
			return BLOCK;
		} else if (atlasId.equals(ITEM.id)) {
			return ITEM;
		} else {
			return null;
		}
	}

	/**
	 * @return the atlas texture location (ends with {@code .png})
	 */
	public Identifier getTextureLocation() {
		return textureLocation;
	}

	/**
	 * @return the atlas ID
	 */
	public Identifier getId() {
		return id;
	}
}
