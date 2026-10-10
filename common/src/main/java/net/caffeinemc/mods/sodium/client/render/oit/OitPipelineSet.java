package net.caffeinemc.mods.sodium.client.render.oit;

import net.caffeinemc.mods.sodium.client.gpu.api.GpuFormat;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.BindGroupLayout;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.BlendFunction;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.ColorTargetState;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.DepthStencilState;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.RenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.UniformType;
import net.minecraft.resource.Identifier;
import org.lwjgl.opengl.GL11C;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public record OitPipelineSet(RenderPipeline depthBoundsPipeline, RenderPipeline transmittancePipeline, RenderPipeline accumulatePipeline) {
    public static final BindGroupLayout DEPTH_BOUNDS_SAMPLER = BindGroupLayout.builder()
            .withUniform("DepthBoundsSampler", UniformType.COMBINED_IMAGE_SAMPLER)
            .build();

    public static final BindGroupLayout COEFFS_DEPTH_BOUNDS_SAMPLER = createCoefficientLayout();

    private static final DepthStencilState TEST_NO_WRITE = new DepthStencilState(GL11C.GL_LEQUAL, false, 0.0f, 0.0f);

    private static BindGroupLayout createCoefficientLayout() {
        BindGroupLayout.Builder builder = BindGroupLayout.builder();

        for (int i = 0; i < OitSettings.MAX_TRANSMITTANCE_TARGETS; i++) {
            builder.withUniform("Coeff" + i, UniformType.COMBINED_IMAGE_SAMPLER);
        }

        builder.withUniform("DepthBoundsSampler", UniformType.COMBINED_IMAGE_SAMPLER);

        return builder.build();
    }

    public RenderPipeline getPipeline(OitStage stage) {
        return switch (stage) {
            case DEPTH_BOUNDS -> this.depthBoundsPipeline;
            case TRANSMITTANCE -> this.transmittancePipeline;
            case ACCUMULATE -> this.accumulatePipeline;
        };
    }

    public static Builder builder(String locationSuffix, RenderPipeline.Builder builder) {
        return new Builder(builder.build(), locationSuffix);
    }

    public static class Builder {
        private final RenderPipeline base;
        private final String locationSuffix;
        private Optional<Consumer<RenderPipeline.Builder>> depthBoundsModifier = Optional.empty();
        private Optional<Consumer<RenderPipeline.Builder>> transmittanceModifier = Optional.empty();
        private Optional<Consumer<RenderPipeline.Builder>> accumulateModifier = Optional.empty();

        public Builder(RenderPipeline base, String locationSuffix) {
            this.base = base;
            this.locationSuffix = locationSuffix;
        }

        public Builder withDepthBoundsModifier(Consumer<RenderPipeline.Builder> modifier) {
            this.depthBoundsModifier = composeModifiers(this.depthBoundsModifier, modifier);
            return this;
        }

        public Builder withTransmittanceModifier(Consumer<RenderPipeline.Builder> modifier) {
            this.transmittanceModifier = composeModifiers(this.transmittanceModifier, modifier);
            return this;
        }

        public Builder withAccumulateModifier(Consumer<RenderPipeline.Builder> modifier) {
            this.accumulateModifier = composeModifiers(this.accumulateModifier, modifier);
            return this;
        }

        private static Optional<Consumer<RenderPipeline.Builder>> composeModifiers(Optional<Consumer<RenderPipeline.Builder>> current, Consumer<RenderPipeline.Builder> next) {
            return current.isPresent() ? Optional.of(builder -> {
                current.get().accept(builder);
                next.accept(builder);
            }) : Optional.of(next);
        }

        private RenderPipeline.Builder stage(String name) {
            RenderPipeline.Builder builder = this.base.toBuilder()
                    .withLocation(new Identifier("sodium", "pipeline/oit_" + name + "_" + this.locationSuffix))
                    .withShaderDefine("OIT")
                    .withShaderDefine("OIT_COEFF_COUNT", OitSettings.coefficientCount())
                    .withShaderDefine("OIT_COEFF_ATTACHMENT_COUNT", OitSettings.transmittanceTargetCount())
                    .withShaderDefine("OIT_WAVELET_RANK", OitSettings.waveletRank())
                    .withDepthStencilState(TEST_NO_WRITE);

            return builder;
        }

        public OitPipelineSet build() {
            RenderPipeline.Builder depthBounds = this.stage("depth_bounds")
                    .withShaderDefine("OIT_ALPHA_ONLY")
                    .withShaderDefine("OIT_DEPTH_BOUNDS")
                    .withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.MAX), GpuFormat.RGBA32_FLOAT, 15));
            this.depthBoundsModifier.ifPresent(modifier -> modifier.accept(depthBounds));

            List<ColorTargetState> transmittanceTargets = new ArrayList<>();

            for (int i = 0; i < OitSettings.transmittanceTargetCount(); i++) {
                transmittanceTargets.add(new ColorTargetState(Optional.of(BlendFunction.ADDITIVE), GpuFormat.RGBA16_FLOAT, 15));
            }

            RenderPipeline.Builder transmittance = this.stage("transmittance")
                    .withBindGroupLayout(DEPTH_BOUNDS_SAMPLER)
                    .withShaderDefine("OIT_ALPHA_ONLY")
                    .withShaderDefine("OIT_TRANSMITTANCE")
                    .withColorTargetStates(transmittanceTargets);
            this.transmittanceModifier.ifPresent(modifier -> modifier.accept(transmittance));

            RenderPipeline.Builder accumulate = this.stage("accumulate")
                    .withBindGroupLayout(COEFFS_DEPTH_BOUNDS_SAMPLER)
                    .withShaderDefine("OIT_ACCUMULATE")
                    .withColorTargetState(new ColorTargetState(Optional.of(BlendFunction.ADDITIVE), GpuFormat.RGBA16_FLOAT, 15));
            this.accumulateModifier.ifPresent(modifier -> modifier.accept(accumulate));

            return new OitPipelineSet(depthBounds.build(), transmittance.build(), accumulate.build());
        }
    }
}
