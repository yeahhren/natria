package net.caffeinemc.mods.sodium.client.util.profiling;

import net.minecraft.util.profiler.Profiler;
import org.jspecify.annotations.Nullable;

public class ProfilerFiller {
    static final ProfilerFiller NOOP = new ProfilerFiller(null);

    @Nullable
    private final Profiler profiler;

    ProfilerFiller(@Nullable Profiler profiler) {
        this.profiler = profiler;
    }

    public void push(String name) {
        if (this.profiler != null) {
            this.profiler.push(name);
        }
    }

    public void pop() {
        if (this.profiler != null) {
            this.profiler.pop();
        }
    }

    public void popPush(String name) {
        if (this.profiler != null) {
            this.profiler.swap(name);
        }
    }
}
