package net.caffeinemc.mods.sodium.client.gui.components;

import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;

public interface Renderable {
    void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta);
}
