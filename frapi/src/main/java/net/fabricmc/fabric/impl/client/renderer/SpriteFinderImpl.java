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

package net.fabricmc.fabric.impl.client.renderer;

import net.minecraft.client.render.texture.TextureAtlas;
import net.minecraft.client.render.texture.TextureAtlasSprite;

import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadView;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;

import net.caffeinemc.mods.sodium.client.render.texture.ExtendedTextureAtlas;
import net.caffeinemc.mods.sodium.client.render.texture.SodiumSpriteFinder;

public class SpriteFinderImpl implements SpriteFinder {
	private final SodiumSpriteFinder delegate;

	private SpriteFinderImpl(SodiumSpriteFinder delegate) {
		this.delegate = delegate;
	}

	public static SpriteFinder get(TextureAtlas atlas) {
		return new SpriteFinderImpl(((ExtendedTextureAtlas) atlas).sodium$getSpriteFinder());
	}

	@Override
	public TextureAtlasSprite find(QuadView quad) {
		float u = 0;
		float v = 0;

		for (int i = 0; i < 4; i++) {
			u += quad.u(i);
			v += quad.v(i);
		}

		return this.find(u * 0.25f, v * 0.25f);
	}

	@Override
	public TextureAtlasSprite find(float u, float v) {
		return this.delegate.find(u, v);
	}
}
