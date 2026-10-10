package net.caffeinemc.mods.sodium.mixin.core.render.world;

import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.caffeinemc.mods.sodium.client.util.FogParameters;
import net.caffeinemc.mods.sodium.client.util.GameRendererStorage;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.texture.DynamicTexture;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class MixinGameRenderer implements GameRendererStorage {
    @Shadow
    @Final
    private DynamicTexture lightmapTexture;

    @Shadow
    private float fogRed;

    @Shadow
    private float fogGreen;

    @Shadow
    private float fogBlue;

    @Override
    public int sodium$getLightmapTextureId() {
        return this.lightmapTexture.getGlId();
    }

    @Override
    public FogParameters sodium$getFogParameters() {
        var fog = GlStateManager.FOG;

        if (!fog.state.enabled) {
            return FogParameters.NONE;
        }

        return switch (fog.mode) {
            case GL11.GL_EXP -> FogParameters.exponential(this.fogRed, this.fogGreen, this.fogBlue, FogParameters.MODE_EXP, fog.density);
            case GL11.GL_EXP2 -> FogParameters.exponential(this.fogRed, this.fogGreen, this.fogBlue, FogParameters.MODE_EXP2, fog.density);
            default -> FogParameters.linear(this.fogRed, this.fogGreen, this.fogBlue, fog.start, fog.end);
        };
    }

    @Inject(method = "renderWorld", at = @At("RETURN"))
    private void onRenderWorldFinished(float tickDelta, long renderTimeLimit, CallbackInfo ci) {
        var renderer = SodiumWorldRenderer.instanceNullable();

        if (renderer != null) {
            renderer.endFrame();
        }
    }
}
