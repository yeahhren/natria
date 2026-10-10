package net.caffeinemc.mods.sodium.client.gpu.api.pipeline;

import net.caffeinemc.mods.sodium.client.gpu.api.vertex.VertexFormat;
import net.minecraft.resource.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RenderPipeline {
    private final Identifier location;
    private final Identifier vertexShader;
    private final Identifier fragmentShader;
    private final List<BindGroupLayout> bindGroupLayouts;
    private final int pushConstantSize;
    private final boolean cull;
    private final DepthStencilState depthStencilState;
    private final PrimitiveTopology primitiveTopology;
    private final Map<Integer, VertexFormat> vertexBindings;
    private final List<ColorTargetState> colorTargetStates;
    private final List<String> shaderDefines;

    private RenderPipeline(Builder builder) {
        this.location = builder.location;
        this.vertexShader = builder.vertexShader;
        this.fragmentShader = builder.fragmentShader;
        this.bindGroupLayouts = Collections.unmodifiableList(new ArrayList<>(builder.bindGroupLayouts));
        this.pushConstantSize = builder.pushConstantSize;
        this.cull = builder.cull;
        this.depthStencilState = builder.depthStencilState;
        this.primitiveTopology = builder.primitiveTopology;
        this.vertexBindings = Collections.unmodifiableMap(new LinkedHashMap<>(builder.vertexBindings));
        this.colorTargetStates = Collections.unmodifiableList(new ArrayList<>(builder.colorTargetStates));
        this.shaderDefines = Collections.unmodifiableList(new ArrayList<>(builder.shaderDefines));
    }

    public static Builder builder() {
        return new Builder();
    }

    public Builder toBuilder() {
        Builder builder = new Builder();
        builder.location = this.location;
        builder.vertexShader = this.vertexShader;
        builder.fragmentShader = this.fragmentShader;
        builder.bindGroupLayouts.addAll(this.bindGroupLayouts);
        builder.pushConstantSize = this.pushConstantSize;
        builder.cull = this.cull;
        builder.depthStencilState = this.depthStencilState;
        builder.primitiveTopology = this.primitiveTopology;
        builder.vertexBindings.putAll(this.vertexBindings);
        builder.colorTargetStates.addAll(this.colorTargetStates);
        builder.shaderDefines.addAll(this.shaderDefines);
        return builder;
    }

    public Identifier getLocation() {
        return this.location;
    }

    public Identifier getVertexShader() {
        return this.vertexShader;
    }

    public Identifier getFragmentShader() {
        return this.fragmentShader;
    }

    public List<BindGroupLayout> getBindGroupLayouts() {
        return this.bindGroupLayouts;
    }

    public int getPushConstantSize() {
        return this.pushConstantSize;
    }

    public boolean isCull() {
        return this.cull;
    }

    public DepthStencilState getDepthStencilState() {
        return this.depthStencilState;
    }

    public PrimitiveTopology getPrimitiveTopology() {
        return this.primitiveTopology;
    }

    public Map<Integer, VertexFormat> getVertexBindings() {
        return this.vertexBindings;
    }

    public List<ColorTargetState> getColorTargetStates() {
        return this.colorTargetStates;
    }

    public List<String> getShaderDefines() {
        return this.shaderDefines;
    }

    @Override
    public String toString() {
        return String.valueOf(this.location);
    }

    public static class Builder {
        private Identifier location;
        private Identifier vertexShader;
        private Identifier fragmentShader;
        private final List<BindGroupLayout> bindGroupLayouts = new ArrayList<>();
        private int pushConstantSize;
        private boolean cull = true;
        private DepthStencilState depthStencilState = DepthStencilState.DEFAULT;
        private PrimitiveTopology primitiveTopology = PrimitiveTopology.TRIANGLES;
        private final Map<Integer, VertexFormat> vertexBindings = new LinkedHashMap<>();
        private final List<ColorTargetState> colorTargetStates = new ArrayList<>();
        private final List<String> shaderDefines = new ArrayList<>();

        public Builder withLocation(Identifier location) {
            this.location = location;
            return this;
        }

        public Builder withVertexShader(Identifier shader) {
            this.vertexShader = shader;
            return this;
        }

        public Builder withFragmentShader(Identifier shader) {
            this.fragmentShader = shader;
            return this;
        }

        public Builder withBindGroupLayout(BindGroupLayout layout) {
            this.bindGroupLayouts.add(layout);
            return this;
        }

        public Builder withPushConstantSize(int size) {
            this.pushConstantSize = size;
            return this;
        }

        public Builder withCull(boolean cull) {
            this.cull = cull;
            return this;
        }

        public Builder withDepthStencilState(@Nullable DepthStencilState state) {
            this.depthStencilState = state;
            return this;
        }

        public Builder withPrimitiveTopology(PrimitiveTopology topology) {
            this.primitiveTopology = topology;
            return this;
        }

        public Builder withVertexBinding(int slot, VertexFormat format) {
            this.vertexBindings.put(slot, format);
            return this;
        }

        public Builder withColorTargetState(ColorTargetState state) {
            this.colorTargetStates.clear();
            this.colorTargetStates.add(state);
            return this;
        }

        public Builder withColorTargetStates(List<ColorTargetState> states) {
            this.colorTargetStates.clear();
            this.colorTargetStates.addAll(states);
            return this;
        }

        public Builder withShaderDefine(String name) {
            this.shaderDefines.add(name);
            return this;
        }

        public Builder withShaderDefine(String name, float value) {
            this.shaderDefines.add(name + " " + Float.toString(value));
            return this;
        }

        public Builder withShaderDefine(String name, int value) {
            this.shaderDefines.add(name + " " + value);
            return this;
        }

        public RenderPipeline build() {
            if (this.colorTargetStates.isEmpty()) {
                this.colorTargetStates.add(ColorTargetState.DEFAULT);
            }

            return new RenderPipeline(this);
        }
    }
}
