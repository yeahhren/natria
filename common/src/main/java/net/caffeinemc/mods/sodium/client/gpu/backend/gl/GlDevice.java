package net.caffeinemc.mods.sodium.client.gpu.backend.gl;

import it.unimi.dsi.fastutil.objects.Reference2ReferenceOpenHashMap;
import net.caffeinemc.mods.sodium.client.gpu.api.buffers.GpuBuffer;
import net.caffeinemc.mods.sodium.client.gpu.api.commands.CommandEncoder;
import net.caffeinemc.mods.sodium.client.gpu.api.device.DeviceInfo;
import net.caffeinemc.mods.sodium.client.gpu.api.device.GpuBackend;
import net.caffeinemc.mods.sodium.client.gpu.api.device.GpuDevice;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.CompiledRenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.pipeline.RenderPipeline;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.SamplerCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

public class GlDevice implements GpuDevice {
    private static final Logger LOGGER = LoggerFactory.getLogger("Natria/Device");

    private final GlCaps caps;
    private final DeviceInfo info;
    private final GlCommandEncoder encoder;
    private final GlSamplerCache samplerCache;
    private final Map<RenderPipeline, GlRenderPipeline> pipelines = new Reference2ReferenceOpenHashMap<>();

    private GlDevice(GlCaps caps) {
        this.caps = caps;
        this.info = new DeviceInfo(caps.vendor, caps.renderer, caps.version, caps.major, caps.minor, caps.features, caps.limits);
        this.encoder = new GlCommandEncoder(this);
        this.samplerCache = new GlSamplerCache(this);
    }

    public static GlDevice create() {
        String property = System.getProperty("natria.backend");
        GpuBackend forced = null;

        if (property != null && !property.isBlank()) {
            forced = GpuBackend.valueOf(property.trim().toUpperCase(Locale.ROOT));
        }

        GlCaps caps = new GlCaps(forced);
        GlDevice device = new GlDevice(caps);

        LOGGER.info("Using the {} backend on {} ({}, {})", caps.backend.getDisplayName(), caps.renderer, caps.vendor, caps.version);
        LOGGER.info("Device features: {}", caps.features);

        return device;
    }

    public GlCaps caps() {
        return this.caps;
    }

    public boolean isModern() {
        return this.caps.backend == GpuBackend.GL33;
    }

    @Override
    public GpuBuffer createBuffer(Supplier<String> label, int usage, long size) {
        return new GlBuffer(this, label, usage, size, null);
    }

    @Override
    public GpuBuffer createBuffer(Supplier<String> label, int usage, ByteBuffer data) {
        return new GlBuffer(this, label, usage, data.remaining(), data);
    }

    @Override
    public CommandEncoder createCommandEncoder() {
        return this.encoder;
    }

    @Override
    public CompiledRenderPipeline precompilePipeline(RenderPipeline pipeline) {
        GlRenderPipeline compiled = this.pipelines.get(pipeline);

        if (compiled == null) {
            compiled = GlRenderPipeline.compile(this, pipeline);
            this.pipelines.put(pipeline, compiled);
        }

        return compiled;
    }

    @Override
    public void clearPipelineCache() {
        for (GlRenderPipeline pipeline : this.pipelines.values()) {
            pipeline.delete();
        }

        this.pipelines.clear();
    }

    @Override
    public SamplerCache getSamplerCache() {
        return this.samplerCache;
    }

    @Override
    public DeviceInfo getDeviceInfo() {
        return this.info;
    }

    @Override
    public GpuBackend getBackend() {
        return this.caps.backend;
    }

    @Override
    public String getBackendName() {
        return this.caps.backend.getDisplayName();
    }
}
