package net.caffeinemc.mods.sodium.mixin.features.world.data;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.data.SyncedData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@Mixin(SyncedData.class)
public class MixinSyncedData {
    @Unique
    private final SyncedData.Entry[] sodium$entries = new SyncedData.Entry[32];

    @WrapOperation(method = { "register", "add" }, at = @At(value = "INVOKE", target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object mirrorEntry(Map<Object, Object> entries, Object key, Object value, Operation<Object> original) {
        Object previous = original.call(entries, key, value);

        if (key instanceof Integer id && id >= 0 && id < 32) {
            this.sodium$entries[id] = (SyncedData.Entry) value;
        }

        return previous;
    }

    @Overwrite
    private SyncedData.Entry getEntry(int id) {
        return id >= 0 && id < 32 ? this.sodium$entries[id] : null;
    }
}
