package net.caffeinemc.mods.sodium.client.gpu.api.pipeline;

import net.caffeinemc.mods.sodium.client.gpu.api.GpuFormat;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class BindGroupLayout {
    private final List<Entry> entries;

    private BindGroupLayout(List<Entry> entries) {
        this.entries = Collections.unmodifiableList(entries);
    }

    public static Builder builder() {
        return new Builder();
    }

    public List<Entry> entries() {
        return this.entries;
    }

    public record Entry(String name, UniformType type, @Nullable GpuFormat texelFormat) {
    }

    public static class Builder {
        private final List<Entry> entries = new ArrayList<>();

        public Builder withUniform(String name, UniformType type) {
            this.entries.add(new Entry(name, type, null));
            return this;
        }

        public Builder withUniform(String name, UniformType type, GpuFormat texelFormat) {
            this.entries.add(new Entry(name, type, texelFormat));
            return this;
        }

        public BindGroupLayout build() {
            return new BindGroupLayout(new ArrayList<>(this.entries));
        }
    }
}
