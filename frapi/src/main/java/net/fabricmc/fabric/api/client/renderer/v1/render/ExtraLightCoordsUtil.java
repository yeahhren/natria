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

package net.fabricmc.fabric.api.client.renderer.v1.render;

/**
 * Covers some light-related utilities that vanilla does not.
 */
public final class ExtraLightCoordsUtil {
	private ExtraLightCoordsUtil() {
	}

	/**
	 * @param coords1 Packed block- and skylight 1
	 * @param coords2 Packed block- and skylight 2
	 * @return The maximum block- and skylight of the two inputs, packed "smoothly".
	 */
	public static int smoothMax(final int coords1, final int coords2) {
		int block1 = coords1 & 0xFFFF;
		int block2 = coords2 & 0xFFFF;
		int sky1 = coords1 >>> 16;
		int sky2 = coords2 >>> 16;
		return Math.max(block1, block2) | (Math.max(sky1, sky2) << 16);
	}
}
