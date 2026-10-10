package net.caffeinemc.mods.sodium.client.world.cloned;

import net.caffeinemc.mods.sodium.client.util.BoundingBox;
import net.caffeinemc.mods.sodium.client.util.SectionPos;

import java.util.List;

public class ChunkRenderContext {
    private final SectionPos origin;
    private final ClonedChunkSection[] sections;
    private final BoundingBox volume;
    private final List<?> renderers;

    public ChunkRenderContext(SectionPos origin, ClonedChunkSection[] sections, BoundingBox volume, List<?> renderers) {
        this.origin = origin;
        this.sections = sections;
        this.volume = volume;
        this.renderers = renderers;
    }

    public ClonedChunkSection[] getSections() {
        return this.sections;
    }

    public SectionPos getOrigin() {
        return this.origin;
    }

    public BoundingBox getVolume() {
        return this.volume;
    }

    public List<?> getRenderers() {
        return this.renderers;
    }
}
