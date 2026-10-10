package net.caffeinemc.mods.sodium.client.render.chunk;

import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;
import net.caffeinemc.mods.sodium.api.blockentity.BlockEntityRenderPredicate;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldView;
import org.apache.commons.lang3.ArrayUtils;

@SuppressWarnings("unchecked")
public class ExtendedBlockEntityType {
    private static final BlockEntityRenderPredicate<?>[] EMPTY = new BlockEntityRenderPredicate<?>[0];

    private static volatile Reference2ReferenceOpenHashMap<Class<?>, BlockEntityRenderPredicate<?>[]> predicates = new Reference2ReferenceOpenHashMap<>();

    public static <T extends BlockEntity> boolean shouldRender(T entity, WorldView blockGetter, BlockPos blockPos) {
        BlockEntityRenderPredicate<?>[] list = predicates.get(entity.getClass());

        if (list == null) {
            return true;
        }

        for (int i = 0; i < list.length; i++) {
            if (!((BlockEntityRenderPredicate<T>) list[i]).shouldRender(blockGetter, blockPos, entity)) {
                return false;
            }
        }

        return true;
    }

    public static synchronized <T extends BlockEntity> void addRenderPredicate(Class<T> type, BlockEntityRenderPredicate<T> predicate) {
        var copy = new Reference2ReferenceOpenHashMap<>(predicates);
        copy.put(type, ArrayUtils.add(copy.getOrDefault(type, EMPTY), predicate));
        predicates = copy;
    }

    public static synchronized <T extends BlockEntity> boolean removeRenderPredicate(Class<T> type, BlockEntityRenderPredicate<T> predicate) {
        BlockEntityRenderPredicate<?>[] list = predicates.get(type);

        if (list == null) {
            return false;
        }

        int index = ArrayUtils.indexOf(list, predicate);

        if (index == ArrayUtils.INDEX_NOT_FOUND) {
            return false;
        }

        var copy = new Reference2ReferenceOpenHashMap<>(predicates);
        BlockEntityRenderPredicate<?>[] updated = ArrayUtils.remove(list, index);

        if (updated.length == 0) {
            copy.remove(type);
        } else {
            copy.put(type, updated);
        }

        predicates = copy;

        return true;
    }
}
