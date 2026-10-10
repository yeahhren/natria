package net.caffeinemc.mods.sodium.client.gui;

import net.caffeinemc.mods.sodium.client.gpu.RenderSystem;
import net.caffeinemc.mods.sodium.client.gpu.api.textures.FilterMode;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.api.config.option.OptionFlag;
import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.option.Range;
import net.caffeinemc.mods.sodium.api.config.structure.*;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.compatibility.workarounds.Workarounds;
import net.caffeinemc.mods.sodium.client.gui.options.Toggle;
import net.caffeinemc.mods.sodium.client.gui.options.control.ControlValueFormatterImpls;
import net.caffeinemc.mods.sodium.client.render.chunk.DeferMode;
import net.caffeinemc.mods.sodium.client.render.chunk.translucent_sorting.QuadSplittingMode;
import net.caffeinemc.mods.sodium.client.render.oit.OitSettings;
import net.caffeinemc.mods.sodium.client.render.texture.TextureFilteringMethod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.options.GameOptions;
import net.minecraft.client.render.Window;
import net.minecraft.client.render.platform.GLX;
import net.minecraft.text.TranslatableText;
import net.minecraft.resource.Identifier;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;

import java.io.IOException;
import java.util.Locale;

// TODO: get initialValue from the vanilla options (it's private)
public class SodiumConfigBuilder implements ConfigEntryPoint {
    private static final Identifier SODIUM_ICON = new Identifier("natria", "config-icon.png");
    private static final SodiumOptions DEFAULTS = SodiumOptions.defaults();

    private final GameOptions vanillaOpts;
    private final StorageEventHandler vanillaStorage;
    private final SodiumOptions sodiumOpts;
    private final StorageEventHandler sodiumStorage;


    public SodiumConfigBuilder() {
        var minecraft = Minecraft.getInstance();

        this.vanillaOpts = minecraft.options;
        this.vanillaStorage = this.vanillaOpts == null ? null : () -> {
            this.vanillaOpts.save();

            SodiumClientMod.logger().info("Flushed changes to Minecraft configuration");
        };

        this.sodiumOpts = SodiumClientMod.options();
        this.sodiumStorage = () -> {
            try {
                SodiumOptions.writeToDisk(this.sodiumOpts);
            } catch (IOException e) {
                throw new RuntimeException("Couldn't save configuration changes", e);
            }

            SodiumClientMod.logger().info("Flushed changes to Sodium configuration");
        };
    }

    private boolean supportsOrderIndependentTransparency() {
        var info = RenderSystem.getDevice().getDeviceInfo();

        return GLX.useFbo() && info.features().floatRenderTargets() && info.features().multipleRenderTargets() &&
                info.limits().maxDrawBuffers() >= OitSettings.transmittanceTargetCount();
    }

    @Override
    public void registerConfigEarly(ConfigBuilder builder) {
        new SodiumConfigBuilder().buildEarlyConfig(builder);
    }

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        new SodiumConfigBuilder().buildFullConfig(builder);
    }

    private static ModOptionsBuilder createModOptionsBuilder(ConfigBuilder builder) {
        return builder.registerOwnModOptions()
                .setName("Natria")
                .setIcon(SODIUM_ICON)
                .formatVersion(version -> {
                    var result = version.splitWithDelimiters("\\+", 2);
                    return result[0];
                });
    }

    private void buildEarlyConfig(ConfigBuilder builder) {
        createModOptionsBuilder(builder).addPage(
                builder.createOptionPage()
                        .setName(new TranslatableText("sodium.options.pages.performance"))
                        .addOptionGroup(
                                builder.createOptionGroup()
                                        .addOption(this.buildNoErrorContextOption(builder))));
    }

    private void buildFullConfig(ConfigBuilder builder) {
        createModOptionsBuilder(builder)
                .setColorTheme(builder.createColorTheme().setFullThemeRGB(
                        Colors.THEME, Colors.THEME_LIGHTER, Colors.THEME_DARKER))
                .addPage(this.buildGeneralPage(builder))
                .addPage(this.buildQualityPage(builder))
                .addPage(this.buildPerformancePage(builder));
    }

    private OptionPageBuilder buildGeneralPage(ConfigBuilder builder) {
        var generalPage = builder.createOptionPage().setName(new TranslatableText("sodium.options.pages.general"));
        generalPage.addOptionGroup(builder.createOptionGroup()
                .addOption(
                        builder.createIntegerOption(new Identifier("sodium:general.render_distance"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.renderDistance"))
                                .setTooltip(new TranslatableText("sodium.options.view_distance.tooltip"))
                                .setValueFormatter(ControlValueFormatterImpls.translateVariable("options.chunks"))
                                .setRange(2, (int) GameOptions.Option.RENDER_DISTANCE.getMax(), 1)
                                .setDefaultValue(12)
                                .setBinding(value -> this.vanillaOpts.viewDistance = value, () -> this.vanillaOpts.viewDistance)
                                .setImpact(OptionImpact.HIGH)
                                .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                )
                .addOption(
                        builder.createIntegerOption(new Identifier("sodium:general.gamma"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.gamma"))
                                .setTooltip(new TranslatableText("sodium.options.brightness.tooltip"))
                                .setValueFormatter(ControlValueFormatterImpls.brightness())
                                .setRange(0, 100, 1)
                                .setDefaultValue(50)
                                .setBinding(value -> this.vanillaOpts.gamma = value * 0.01F, () -> (int) (this.vanillaOpts.gamma / 0.01F))
                )
        );
        generalPage.addOptionGroup(builder.createOptionGroup()
                .addOption(
                        builder.createIntegerOption(new Identifier("sodium:general.gui_scale"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.guiScale"))
                                .setTooltip(new TranslatableText("sodium.options.gui_scale.tooltip"))
                                .setValueFormatter(ControlValueFormatterImpls.guiScale())
                                .setRange(0, 3, 1)
                                .setDefaultValue(0)
                                .setBinding(value -> {
                                    this.vanillaOpts.guiScale = value;

                                    var minecraft = Minecraft.getInstance();
                                    var window = new Window(minecraft);
                                    minecraft.screen.resize(minecraft, window.getWidth(), window.getHeight());
                                }, () -> this.vanillaOpts.guiScale)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:general.fullscreen"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.fullscreen"))
                                .setTooltip(new TranslatableText("sodium.options.fullscreen.tooltip"))
                                .setDefaultValue(false)
                                .setBinding(value -> this.vanillaOpts.fullscreen = value, () -> this.vanillaOpts.fullscreen)
                                .setFlags(OptionFlag.REQUIRES_VIDEOMODE_RELOAD)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:general.vsync"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.vsync"))
                                .setTooltip(new TranslatableText("sodium.options.v_sync.tooltip"))
                                .setDefaultValue(true)
                                .setBinding(value -> {
                                    this.vanillaOpts.vsync = value;
                                    Display.setVSyncEnabled(value);
                                }, () -> this.vanillaOpts.vsync)
                )
                .addOption(
                        builder.createIntegerOption(new Identifier("sodium:general.framerate_limit"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.framerateLimit"))
                                .setTooltip(new TranslatableText("sodium.options.fps_limit.tooltip"))
                                .setValueFormatter(ControlValueFormatterImpls.fpsLimit())
                                .setRange(10, 260, 10)
                                .setDefaultValue(120)
                                .setBinding(value -> this.vanillaOpts.fpsLimit = value, () -> this.vanillaOpts.fpsLimit)
                )
        );
        generalPage.addOptionGroup(builder.createOptionGroup()
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:general.view_bobbing"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.viewBobbing"))
                                .setTooltip(new TranslatableText("sodium.options.view_bobbing.tooltip"))
                                .setDefaultValue(true)
                                .setBinding(value -> this.vanillaOpts.viewBobbing = value, () -> this.vanillaOpts.viewBobbing)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:general.fps_overlay"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.fps_overlay.name"))
                                .setTooltip(new TranslatableText("sodium.options.fps_overlay.tooltip"))
                                .setDefaultValue(DEFAULTS.advanced.fpsOverlay)
                                .setBinding(value -> this.sodiumOpts.advanced.fpsOverlay = value, () -> this.sodiumOpts.advanced.fpsOverlay)
                )
        );

        return generalPage;
    }

    private OptionPageBuilder buildQualityPage(ConfigBuilder builder) {
        var qualityPage = builder.createOptionPage().setName(new TranslatableText("sodium.options.pages.quality"));

        qualityPage.addOptionGroup(builder.createOptionGroup()
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:quality.graphics"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.graphics"))
                                .setTooltip(new TranslatableText("sodium.options.graphics_quality.tooltip"))
                                .setDefaultValue(true)
                                .setBinding(value -> this.vanillaOpts.fancyGraphics = value, () -> this.vanillaOpts.fancyGraphics)
                                .setImpact(OptionImpact.HIGH)
                                .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:quality.improved_transparency"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("options.improvedTransparency"))
                                .setTooltip(new TranslatableText("options.improvedTransparency.oit.tooltip"))
                                .setDefaultValue(DEFAULTS.quality.improvedTransparency)
                                .setBinding(value -> this.sodiumOpts.quality.improvedTransparency = value, () -> this.sodiumOpts.quality.improvedTransparency)
                                .setEnabledProvider(state -> this.supportsOrderIndependentTransparency())
                                .setImpact(OptionImpact.HIGH)
                )
        );

        qualityPage.addOptionGroup(builder.createOptionGroup()
                .addOption(
                        builder.createIntegerOption(new Identifier("sodium:quality.clouds"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.renderClouds"))
                                .setTooltip(new TranslatableText("sodium.options.clouds_quality.tooltip"))
                                .setValueFormatter(ControlValueFormatterImpls.translatedValues(
                                        "options.off", "options.graphics.fast", "options.graphics.fancy"))
                                .setRange(0, 2, 1)
                                .setDefaultValue(2)
                                .setBinding(value -> this.vanillaOpts.cloudRenderMode = value, () -> this.vanillaOpts.cloudRenderMode)
                                .setImpact(OptionImpact.LOW)
                )
                .addOption(
                        builder.createIntegerOption(new Identifier("sodium:quality.particles"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.particles"))
                                .setTooltip(new TranslatableText("sodium.options.particle_quality.tooltip"))
                                .setValueFormatter(ControlValueFormatterImpls.translatedValues(
                                        "options.particles.all", "options.particles.decreased", "options.particles.minimal"))
                                .setRange(0, 2, 1)
                                .setDefaultValue(0)
                                .setBinding(value -> this.vanillaOpts.particles = value, () -> this.vanillaOpts.particles)
                                .setImpact(OptionImpact.MEDIUM)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:quality.ao"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.ao"))
                                .setTooltip(new TranslatableText("sodium.options.smooth_lighting.tooltip"))
                                .setDefaultValue(true)
                                .setBinding(value -> this.vanillaOpts.ambientOcclusion = value ? 2 : 0, () -> this.vanillaOpts.ambientOcclusion != 0)
                                .setImpact(OptionImpact.LOW)
                                .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:quality.entity_shadows"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.entityShadows"))
                                .setTooltip(new TranslatableText("sodium.options.entity_shadows.tooltip"))
                                .setDefaultValue(true)
                                .setBinding(value -> this.vanillaOpts.entityShadows = value, () -> this.vanillaOpts.entityShadows)
                                .setImpact(OptionImpact.MEDIUM)
                )
                .addOption(
                        builder.createIntegerOption(new Identifier("sodium:quality.fade_time"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("options.chunkFade"))
                                .setTooltip(new TranslatableText("options.chunkFade.tooltip"))
                                .setDefaultValue((int) (DEFAULTS.quality.chunkFadeInDuration * 1000.0))
                                .setValueFormatter(ControlValueFormatterImpls.chunkFade())
                                .setRange(new Range(0, 2000, 50))
                                .setBinding(fade -> this.sodiumOpts.quality.chunkFadeInDuration = (double) fade / 1000.0, () -> (int) (this.sodiumOpts.quality.chunkFadeInDuration * 1000.0))
                                .setEnabledProvider(state -> RenderSystem.getDevice().getDeviceInfo().features().texelBuffers())
                )
        );

        qualityPage.addOptionGroup(builder.createOptionGroup()
                .addOption(
                        builder.createIntegerOption(new Identifier("sodium:quality.mipmap_levels"))
                                .setStorageHandler(this.vanillaStorage)
                                .setName(new TranslatableText("options.mipmapLevels"))
                                .setValueFormatter(ControlValueFormatterImpls.multiplier())
                                .setTooltip(new TranslatableText("sodium.options.mipmap_levels.tooltip"))
                                .setRange(0, 4, 1)
                                .setDefaultValue(4)
                                .setBinding(value -> this.vanillaOpts.mipmapLevels = value, () -> this.vanillaOpts.mipmapLevels)
                                .setImpact(OptionImpact.MEDIUM)
                                .setFlags(OptionFlag.REQUIRES_ASSET_RELOAD)
                )
        );

        qualityPage.addOptionGroup(builder.createOptionGroup()
                .addOption(
                        builder.createEnumOption(new Identifier("sodium:quality.filtering_mode"), TextureFilteringMethod.class)
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("options.textureFiltering"))
                                .setTooltip(i -> new TranslatableText("options.textureFiltering." + i.name().toLowerCase(Locale.ROOT) + ".tooltip"))
                                .setElementNameProvider(name -> {
                                    return new TranslatableText("options.textureFiltering." + name.name().toLowerCase(Locale.ROOT));
                                })
                                .setDefaultValue(DEFAULTS.quality.textureFiltering)
                                .setBinding(value -> this.sodiumOpts.quality.textureFiltering = value, () -> this.sodiumOpts.quality.textureFiltering)
                                .setEnabledProvider(state -> RenderSystem.getDevice().getDeviceInfo().features().shaderTextureLod())
                                .setImpact(OptionImpact.MEDIUM)
                )
                .addOption(
                        builder.createEnumOption(new Identifier("sodium:quality.pixel_filtering_mode"), FilterMode.class)
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.pixel_filtering_mode.name"))
                                .setTooltip(new TranslatableText("sodium.options.pixel_filtering_mode.tooltip"))
                                .setElementNameProvider(filterMode ->
                                        new TranslatableText("sodium.options.pixel_filtering_mode." + filterMode.name().toLowerCase(Locale.ROOT))
                                )
                                .setDefaultValue(FilterMode.NEAREST)
                                .setBinding(filterMode -> this.sodiumOpts.quality.pixelFilteringMode = filterMode, () -> this.sodiumOpts.quality.pixelFilteringMode)
                                .setImpact(OptionImpact.MEDIUM)
                )
        );

        qualityPage.addOptionGroup(builder.createOptionGroup()
                .addOption(
                        builder.createEnumOption(new Identifier("sodium:quality.hidden_fluid_culling"), Toggle.class)
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.hidden_fluid_culling.name"))
                                .setTooltip(new TranslatableText("sodium.options.hidden_fluid_culling.tooltip"))
                                .setElementNameProvider(EnumOptionBuilder.nameProviderFrom(
                                        new TranslatableText("sodium.options.hidden_fluid_culling.default"),
                                        new TranslatableText("sodium.options.hidden_fluid_culling.optimized")))
                                .setImpact(OptionImpact.MEDIUM)
                                .setDefaultValue(Toggle.fromBoolean(DEFAULTS.quality.hiddenFluidCulling))
                                .setBinding(value -> this.sodiumOpts.quality.hiddenFluidCulling = value.toBoolean(), () -> Toggle.fromBoolean(this.sodiumOpts.quality.hiddenFluidCulling))
                                .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                )
                .addOption(
                        builder.createEnumOption(new Identifier("sodium:quality.improved_fluid_shaping"), Toggle.class)
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.improved_fluid_shaping.name"))
                                .setTooltip(new TranslatableText("sodium.options.improved_fluid_shaping.tooltip"))
                                .setElementNameProvider(EnumOptionBuilder.nameProviderFrom(
                                        new TranslatableText("sodium.options.improved_fluid_shaping.default"),
                                        new TranslatableText("sodium.options.improved_fluid_shaping.alternative")))
                                .setDefaultValue(Toggle.fromBoolean(DEFAULTS.quality.improvedFluidShaping))
                                .setBinding(value -> this.sodiumOpts.quality.improvedFluidShaping = value.toBoolean(), () -> Toggle.fromBoolean(this.sodiumOpts.quality.improvedFluidShaping))
                                .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                )
                .addOption(
                        builder.createEnumOption(new Identifier("sodium:quality.closest_point_entity_sort"), Toggle.class)
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.closest_point_entity_sort.name"))
                                .setTooltip(new TranslatableText("sodium.options.closest_point_entity_sort.tooltip"))
                                .setElementNameProvider(EnumOptionBuilder.nameProviderFrom(
                                        new TranslatableText("sodium.options.closest_point_entity_sort.default"),
                                        new TranslatableText("sodium.options.closest_point_entity_sort.enhanced")))
                                .setImpact(OptionImpact.MEDIUM)
                                .setDefaultValue(Toggle.fromBoolean(DEFAULTS.quality.useClosestPointEntitySort))
                                .setBinding(value -> this.sodiumOpts.quality.useClosestPointEntitySort = value.toBoolean(), () -> Toggle.fromBoolean(this.sodiumOpts.quality.useClosestPointEntitySort))
                )
        );
        return qualityPage;
    }

    private OptionPageBuilder buildPerformancePage(ConfigBuilder builder) {
        var performancePage = builder.createOptionPage().setName(new TranslatableText("sodium.options.pages.performance"));

        performancePage.addOptionGroup(builder.createOptionGroup()
                .addOption(
                        builder.createIntegerOption(new Identifier("sodium:performance.chunk_update_threads"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.chunk_update_threads.name"))
                                .setValueFormatter(ControlValueFormatterImpls.quantityOrDisabled(
                                        (v) -> new TranslatableText("sodium.options.chunk_update_threads.value", v),
                                        new TranslatableText("sodium.options.default")
                                ))
                                .setTooltip(new TranslatableText("sodium.options.chunk_update_threads.tooltip"))
                                .setRange(0, Runtime.getRuntime().availableProcessors(), 1)
                                .setDefaultValue(DEFAULTS.performance.chunkBuilderThreads)
                                .setBinding(value -> this.sodiumOpts.performance.chunkBuilderThreads = value, () -> this.sodiumOpts.performance.chunkBuilderThreads)
                                .setImpact(OptionImpact.HIGH)
                                .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                )
                .addOption(
                        builder.createEnumOption(new Identifier("sodium:performance.always_defer_chunk_updates"), DeferMode.class)
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.defer_chunk_updates.name"))
                                .setTooltip(new TranslatableText("sodium.options.defer_chunk_updates.tooltip"))
                                .setDefaultValue(DEFAULTS.performance.chunkBuildDeferMode)
                                .setBinding(value -> this.sodiumOpts.performance.chunkBuildDeferMode = value, () -> this.sodiumOpts.performance.chunkBuildDeferMode)
                                .setImpact(OptionImpact.HIGH)
                                .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                )
        );

        performancePage.addOptionGroup(builder.createOptionGroup()
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:performance.use_block_face_culling"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.use_block_face_culling.name"))
                                .setTooltip(new TranslatableText("sodium.options.use_block_face_culling.tooltip"))
                                .setDefaultValue(DEFAULTS.performance.useBlockFaceCulling)
                                .setBinding(value -> this.sodiumOpts.performance.useBlockFaceCulling = value, () -> this.sodiumOpts.performance.useBlockFaceCulling)
                                .setImpact(OptionImpact.MEDIUM)
                                .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:performance.use_fog_occlusion"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.use_fog_occlusion.name"))
                                .setTooltip(new TranslatableText("sodium.options.use_fog_occlusion.tooltip"))
                                .setDefaultValue(DEFAULTS.performance.useFogOcclusion)
                                .setBinding(value -> this.sodiumOpts.performance.useFogOcclusion = value, () -> this.sodiumOpts.performance.useFogOcclusion)
                                .setImpact(OptionImpact.MEDIUM)
                                .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:performance.use_entity_culling"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.use_entity_culling.name"))
                                .setTooltip(new TranslatableText("sodium.options.use_entity_culling.tooltip"))
                                .setDefaultValue(DEFAULTS.performance.useEntityCulling)
                                .setBinding(value -> this.sodiumOpts.performance.useEntityCulling = value, () -> this.sodiumOpts.performance.useEntityCulling)
                                .setImpact(OptionImpact.MEDIUM)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:performance.entity_occlusion_culling"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.entity_occlusion_culling.name"))
                                .setTooltip(new TranslatableText("sodium.options.entity_occlusion_culling.tooltip"))
                                .setDefaultValue(DEFAULTS.performance.entityOcclusionCulling)
                                .setBinding(value -> this.sodiumOpts.performance.entityOcclusionCulling = value, () -> this.sodiumOpts.performance.entityOcclusionCulling)
                                .setImpact(OptionImpact.MEDIUM)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:performance.batch_gui_rendering"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.batch_gui_rendering.name"))
                                .setTooltip(new TranslatableText("sodium.options.batch_gui_rendering.tooltip"))
                                .setDefaultValue(DEFAULTS.performance.batchGuiRendering)
                                .setBinding(value -> this.sodiumOpts.performance.batchGuiRendering = value, () -> this.sodiumOpts.performance.batchGuiRendering)
                                .setImpact(OptionImpact.HIGH)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:performance.retained_hud"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.retained_hud.name"))
                                .setTooltip(new TranslatableText("sodium.options.retained_hud.tooltip"))
                                .setDefaultValue(DEFAULTS.performance.retainedHud)
                                .setBinding(value -> this.sodiumOpts.performance.retainedHud = value, () -> this.sodiumOpts.performance.retainedHud)
                                .setImpact(OptionImpact.HIGH)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:performance.batch_entity_rendering"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.batch_entity_rendering.name"))
                                .setTooltip(new TranslatableText("sodium.options.batch_entity_rendering.tooltip"))
                                .setDefaultValue(DEFAULTS.performance.batchEntityRendering)
                                .setBinding(value -> this.sodiumOpts.performance.batchEntityRendering = value, () -> this.sodiumOpts.performance.batchEntityRendering)
                                .setImpact(OptionImpact.HIGH)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:performance.metal_presentation"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.metal_presentation.name"))
                                .setTooltip(new TranslatableText("sodium.options.metal_presentation.tooltip"))
                                .setDefaultValue(DEFAULTS.advanced.useMetalPresentation)
                                .setBinding(value -> this.sodiumOpts.advanced.useMetalPresentation = value, () -> this.sodiumOpts.advanced.useMetalPresentation)
                                .setEnabledProvider((state) -> org.lwjgl.system.Platform.get() == org.lwjgl.system.Platform.MACOSX)
                                .setImpact(OptionImpact.HIGH)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:performance.direct_framebuffer_rendering"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.direct_framebuffer_rendering.name"))
                                .setTooltip(new TranslatableText("sodium.options.direct_framebuffer_rendering.tooltip"))
                                .setDefaultValue(DEFAULTS.performance.directFramebufferRendering)
                                .setBinding(value -> this.sodiumOpts.performance.directFramebufferRendering = value, () -> this.sodiumOpts.performance.directFramebufferRendering)
                                .setImpact(OptionImpact.HIGH)
                )
                .addOption(
                        builder.createBooleanOption(new Identifier("sodium:performance.animate_only_visible_textures"))
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.animate_only_visible_textures.name"))
                                .setTooltip(new TranslatableText("sodium.options.animate_only_visible_textures.tooltip"))
                                .setDefaultValue(DEFAULTS.performance.animateOnlyVisibleTextures)
                                .setBinding(value -> this.sodiumOpts.performance.animateOnlyVisibleTextures = value, () -> this.sodiumOpts.performance.animateOnlyVisibleTextures)
                                .setImpact(OptionImpact.HIGH)
                                .setFlags(OptionFlag.REQUIRES_RENDERER_UPDATE)
                )
                .addOption(
                        this.buildNoErrorContextOption(builder)
                )

        );

        performancePage.addOptionGroup(builder.createOptionGroup()
                .addOption(
                        builder.createEnumOption(new Identifier("sodium:performance.quad_splitting"), QuadSplittingMode.class)
                                .setStorageHandler(this.sodiumStorage)
                                .setName(new TranslatableText("sodium.options.quad_splitting.name"))
                                .setTooltip(new TranslatableText("sodium.options.quad_splitting.tooltip"))
                                .setImpact(OptionImpact.MEDIUM)
                                .setDefaultValue(DEFAULTS.performance.quadSplittingMode)
                                .setBinding(value -> this.sodiumOpts.performance.quadSplittingMode = value, () -> this.sodiumOpts.performance.quadSplittingMode)
                                .setEnabled(SodiumClientMod.options().debug.terrainSortingEnabled)
                                .setFlags(OptionFlag.REQUIRES_RENDERER_RELOAD)
                )
        );

        return performancePage;
    }

    private OptionBuilder buildNoErrorContextOption(ConfigBuilder builder) {
        return builder.createBooleanOption(new Identifier("sodium:performance.use_no_error_context"))
                .setStorageHandler(this.sodiumStorage)
                .setName(new TranslatableText("sodium.options.use_no_error_context.name"))
                .setTooltip(new TranslatableText("sodium.options.use_no_error_context.tooltip"))
                .setDefaultValue(DEFAULTS.performance.useNoErrorGLContext)
                .setBinding(value -> this.sodiumOpts.performance.useNoErrorGLContext = value, () -> this.sodiumOpts.performance.useNoErrorGLContext)
                .setEnabledProvider((state) -> {
                                        GLCapabilities capabilities = GL.getCapabilities();
                    return (capabilities.OpenGL46 || capabilities.GL_KHR_no_error)
                            && !Workarounds.isWorkaroundEnabled(Workarounds.Reference.NO_ERROR_CONTEXT_UNSUPPORTED);
                })
                .setImpact(OptionImpact.LOW)
                .setFlags(OptionFlag.REQUIRES_GAME_RESTART);
    }

}