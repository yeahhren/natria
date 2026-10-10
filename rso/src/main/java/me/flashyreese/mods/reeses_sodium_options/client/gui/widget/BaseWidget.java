package me.flashyreese.mods.reeses_sodium_options.client.gui.widget;

import me.flashyreese.mods.reeses_sodium_options.compat.Fonts;
import me.flashyreese.mods.reeses_sodium_options.client.config.ReeseSodiumOptionsConfig;
import me.flashyreese.mods.reeses_sodium_options.client.gui.layout.LayoutBounds;
import net.minecraft.client.Minecraft;
import net.caffeinemc.mods.sodium.client.gui.components.ComponentPath;
import net.minecraft.client.render.TextRenderer;
import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.caffeinemc.mods.sodium.client.gui.components.Renderable;
import net.caffeinemc.mods.sodium.client.gui.components.events.GuiEventListener;
import net.caffeinemc.mods.sodium.client.gui.components.FocusNavigationEvent;
import net.caffeinemc.mods.sodium.client.gui.components.ScreenRectangle;
import net.caffeinemc.mods.sodium.client.gui.input.InputType;
import net.minecraft.client.sound.instance.SimpleSoundInstance;
import net.minecraft.resource.Identifier;
import net.minecraft.text.Text;
import org.jspecify.annotations.NonNull;

public abstract class BaseWidget implements Renderable, GuiEventListener {
    protected final TextRenderer font;
    protected boolean focused;
    protected boolean hovered;
    private static boolean keyboardFocusVisible = InputType.getLast().isKeyboard();
    private LayoutBounds dim;

    protected BaseWidget(LayoutBounds dim) {
        this.font = Minecraft.getInstance().textRenderer;
        this.dim = dim;
    }

    public void setDim(LayoutBounds dim) {
        this.dim = dim;
    }

    public LayoutBounds getDimensions() {
        return this.dim;
    }

    public int getX() {
        return this.dim.x();
    }

    public int getY() {
        return this.dim.y();
    }

    public int getWidth() {
        return this.dim.width();
    }

    public int getHeight() {
        return this.dim.height();
    }

    public int getLimitX() {
        return this.dim.getLimitX();
    }

    public int getLimitY() {
        return this.dim.getLimitY();
    }

    public int getCenterX() {
        return this.dim.getCenterX();
    }

    public int getCenterY() {
        return this.dim.getCenterY();
    }

    public boolean isActive() {
        return true;
    }

    public boolean isHovered() {
        return this.hovered;
    }

    public static boolean isKeyboardFocusVisible() {
        return keyboardFocusVisible;
    }

    public static void setKeyboardFocusVisible(boolean keyboardFocusVisible) {
        BaseWidget.keyboardFocusVisible = keyboardFocusVisible;
    }

    protected boolean shouldRenderFocusBorder() {
        return this.shouldRenderFocusBorder(this.isFocused());
    }

    protected boolean shouldRenderFocusBorder(boolean focused) {
        if (!focused) {
            return false;
        }

        return switch (ReeseSodiumOptionsConfig.config().getFocusBorderMode()) {
            case ALWAYS -> true;
            case KEYBOARD -> isKeyboardFocusVisible();
            case NEVER -> false;
        };
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return this.dim.contains(mouseX, mouseY);
    }

    @Override
    public @NonNull ScreenRectangle getRectangle() {
        return new ScreenRectangle(this.getX(), this.getY(), this.getWidth(), this.getHeight());
    }

    @Override
    public ComponentPath nextFocusPath(@NonNull FocusNavigationEvent navigation) {
        return this.isFocused() ? null : ComponentPath.leaf(this);
    }

    @Override
    public boolean isFocused() {
        return this.focused;
    }

    @Override
    public void setFocused(boolean focused) {
        this.focused = focused;
    }

    protected void drawString(GuiGraphicsExtractor guiGraphics, String text, int x, int y, int color) {
        guiGraphics.text(this.font, text, x, y, color);
    }

    protected void drawString(GuiGraphicsExtractor guiGraphics, Text text, int x, int y, int color) {
        guiGraphics.text(this.font, text, x, y, color);
    }

    protected void drawCenteredString(GuiGraphicsExtractor guiGraphics, Text text, int x, int y, int color) {
        guiGraphics.centeredText(this.font, text, x, y, color);
    }

    protected int getStringWidth(Text text) {
        return Fonts.width(this.font, text);
    }

    protected int getStringWidth(String text) {
        return Fonts.width(this.font, text);
    }

    protected void drawRect(GuiGraphicsExtractor guiGraphics, int x1, int y1, int x2, int y2, int color) {
        guiGraphics.fill(x1, y1, x2, y2, color);
    }

    protected void drawBorder(GuiGraphicsExtractor guiGraphics, int x1, int y1, int x2, int y2, int color) {
        border(guiGraphics, x1, y1, x2, y2, color);
    }

    public static void border(GuiGraphicsExtractor guiGraphics, int x1, int y1, int x2, int y2, int color) {
        guiGraphics.fill(x1, y1, x2, y1 + 1, color);
        guiGraphics.fill(x1, y2 - 1, x2, y2, color);
        guiGraphics.fill(x1, y1, x1 + 1, y2, color);
        guiGraphics.fill(x2 - 1, y1, x2, y2, color);
    }

    protected void playClickSound() {
        Minecraft.getInstance()
                .getSoundManager()
                .play(SimpleSoundInstance.of(new Identifier("gui.button.press"), 1.0F));
    }

    protected String truncateTextToFit(String text, int maxWidth) {
        String ellipsis = "...";
        int ellipsisWidth = Fonts.width(this.font, ellipsis);
        if (Fonts.width(this.font, text) <= maxWidth) {
            return text;
        }

        maxWidth -= ellipsisWidth;
        int high = text.length() - ellipsis.length();
        int low = 1;
        while (high - low > 1) {
            int mid = (high + low) / 2;
            if (Fonts.width(this.font, text.substring(0, mid)) > maxWidth) {
                high = mid;
            } else {
                low = mid;
            }
        }

        return text.substring(0, low).trim() + ellipsis;
    }
}
