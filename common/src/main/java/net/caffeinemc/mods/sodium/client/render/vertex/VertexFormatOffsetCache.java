package net.caffeinemc.mods.sodium.client.render.vertex;

import net.minecraft.client.render.vertex.DefaultVertexFormat;
import net.minecraft.client.render.vertex.VertexFormat;
import net.minecraft.client.render.vertex.VertexFormatElement;
import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;

import java.util.Map;

public class VertexFormatOffsetCache {
    private static final VertexFormatOffsetCache INSTANCE = new VertexFormatOffsetCache();

    public static VertexFormatOffsetCache getInstance() {
        return INSTANCE;
    }

    private static int getCacheSize() {
        return 6;
    }

    public static final int POSITION = 0;
    public static final int COLOR = 1;
    public static final int UV = 2;
    public static final int OVERLAY = 3;
    public static final int LIGHT = 4;
    public static final int NORMAL = 5;

    private static final VertexFormatElement[] KEYS = {
            DefaultVertexFormat.POSITION_ELEMENT,
            DefaultVertexFormat.COLOR_ELEMENT,
            DefaultVertexFormat.UV0_ELEMENT,
            null,
            DefaultVertexFormat.UV1_ELEMENT,
            DefaultVertexFormat.NORMAL_ELEMENT
    };

    private final Map<VertexFormat, int[]> offsetCache = new Reference2ReferenceOpenHashMap<>();

    public int[] getCachedOffsets(VertexFormat format) {
        return this.offsetCache.computeIfAbsent(format, f -> {
            int[] offsets = new int[6];

            for (int i = 0; i < 6; i++) {
                var key = KEYS[i];
                int index = key != null ? f.getElements().indexOf(key) : -1;

                if (index >= 0) {
                    offsets[i] = f.getOffset(index);
                } else {
                    offsets[i] = -1;
                }
            }

            return offsets;
        });
    }
}
