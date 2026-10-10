package net.caffeinemc.mods.sodium.client.model.light.flat;

import net.caffeinemc.mods.sodium.client.model.light.LightPipeline;
import net.caffeinemc.mods.sodium.client.model.light.data.LightDataAccess;
import net.caffeinemc.mods.sodium.client.model.light.data.QuadLightData;
import net.caffeinemc.mods.sodium.client.model.quad.ModelQuadView;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFlags;
import net.caffeinemc.mods.sodium.client.services.PlatformBlockAccess;
import net.caffeinemc.mods.sodium.client.model.light.CardinalLighting;
import net.minecraft.world.WorldView;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.caffeinemc.mods.sodium.client.util.LightCoordsUtil;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

import static net.caffeinemc.mods.sodium.client.model.light.data.LightDataAccess.*;

/**
 * A light pipeline which implements "classic-style" lighting through simply using the light value of the adjacent
 * block to a face.
 */
public class FlatLightPipeline implements LightPipeline {
    /**
     * The cache which light data will be accessed from.
     */
    protected final LightDataAccess lightCache;

    protected boolean shade;

    public FlatLightPipeline(LightDataAccess lightCache) {
        this.lightCache = lightCache;
    }

    @Override
    public void calculate(ModelQuadView quad, BlockPos pos, QuadLightData out, Direction cullFace, Direction lightFace, @Nullable Direction shadeDirectionOverride, boolean shade, boolean enhanced) {
        int lightmap;
        this.shade = shade;

        // To match vanilla behavior, use the cull face if it exists/is available
        if (cullFace != null) {
            lightmap = this.getOffsetLightmap(pos, cullFace);
            Arrays.fill(out.br, this.getShade(this.lightCache.getLevel(), lightFace, shadeDirectionOverride));
        } else {
            int flags = quad.getFlags();
            // If the face is aligned, use the light data above it
            // To match vanilla behavior, also treat the face as aligned if it is parallel and the block state is a full cube
            if ((flags & ModelQuadFlags.IS_ALIGNED) != 0 || ((flags & ModelQuadFlags.IS_PARALLEL) != 0 && unpackFC(this.lightCache.get(pos)))) {
                lightmap = this.getOffsetLightmap(pos, lightFace);
                Arrays.fill(out.br, this.getShade(this.lightCache.getLevel(), lightFace, shadeDirectionOverride));
            } else {
                lightmap = getEmissiveLightmap(this.lightCache.get(pos));
                Arrays.fill(out.br, shadeDirectionOverride == null && enhanced ? PlatformBlockAccess.getInstance().getNormalVectorShade(quad, this.lightCache.getLevel(), this.shade) : this.getShade(this.lightCache.getLevel(), lightFace, shadeDirectionOverride));
            }
        }

        Arrays.fill(out.lm, lightmap);
    }

    float getShade(WorldView level, Direction lightFace, @Nullable Direction shadeDirectionOverride) {
        if (!this.shade) {
            return 1.0f;
        }

        return CardinalLighting.byFace(shadeDirectionOverride != null ? shadeDirectionOverride : lightFace);
    }

    /**
     * When vanilla computes an offset lightmap with flat lighting, it passes the offset BlockPos to
     * {@code Block#getLightColor(WorldView, BlockPos)}, which uses the light values and luminance of the offset block.
     */
    private int getOffsetLightmap(BlockPos pos, Direction face) {
        int word = this.lightCache.get(pos);

        // Check emissivity of the origin state
        if (unpackEM(word)) {
            return LightCoordsUtil.FULL_BRIGHT;
        }

        // Use light values and luminance from the offset pos
        int adjWord = this.lightCache.get(pos, face);
        return getLightmap(adjWord);
    }
}
