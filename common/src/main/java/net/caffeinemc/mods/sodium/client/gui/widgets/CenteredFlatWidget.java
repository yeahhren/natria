package net.caffeinemc.mods.sodium.client.gui.widgets;

import net.caffeinemc.mods.sodium.client.gui.input.InputConstants;
import net.caffeinemc.mods.sodium.client.gui.ButtonTheme;
import net.caffeinemc.mods.sodium.client.gui.ColorTheme;
import net.caffeinemc.mods.sodium.client.gui.Colors;
import net.caffeinemc.mods.sodium.client.gui.Layout;
import net.caffeinemc.mods.sodium.client.util.Dim2i;
import net.caffeinemc.mods.sodium.client.gui.components.ComponentPath;
import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.caffeinemc.mods.sodium.client.gui.components.FocusNavigationEvent;
import net.caffeinemc.mods.sodium.client.gui.input.KeyEvent;
import net.caffeinemc.mods.sodium.client.gui.input.MouseButtonEvent;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;

public abstract class CenteredFlatWidget extends AbstractWidget {
    private final boolean isSelectable;
    private final ButtonTheme theme;

    private boolean selected;
    private boolean enabled = true;
    private boolean visible = true;

    private final Text label;
    private final Text subtitle;

    public CenteredFlatWidget(Dim2i dim, Text label, Text subtitle, boolean isSelectable, ColorTheme theme) {
        super(dim);
        this.label = label;
        this.subtitle = subtitle;
        this.isSelectable = isSelectable;
        this.theme = new ButtonTheme(theme, Colors.BACKGROUND_HIGHLIGHT, Colors.BACKGROUND_DEFAULT, Colors.BACKGROUND_LIGHT);
    }

    public CenteredFlatWidget(Dim2i dim, Text label, boolean isSelectable, ColorTheme theme) {
        this(dim, label, null, isSelectable, theme);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if (!this.visible) {
            return;
        }

        this.hovered = this.isMouseOver(mouseX, mouseY);

        int backgroundColor = this.hovered ? this.theme.bgHighlight : (this.selected ? this.theme.bgDefault : this.theme.bgInactive);
        int textColor = this.selected || !this.isSelectable ? this.theme.themeLighter : (this.hovered ? this.theme.theme : this.theme.themeDarker);

        int x1 = this.getX();
        int y1 = this.getY();
        int x2 = this.getLimitX();
        int y2 = this.getLimitY();

        if (this.isSelectable) {
            this.drawRect(graphics, x1, y1, x2, y2, backgroundColor);
        }

        if (this.selected) {
            this.drawRect(graphics, x2 - Layout.PAGE_ENTRY_SELECTION_BAR_WIDTH, y1, x2, y2, this.theme.themeLighter);
        }

        // render icon and get offset for text
        int textOffset = this.renderIcon(graphics, textColor);

        if (this.subtitle == null) {
            this.drawString(graphics, this.truncateToFitWidth(this.label, textOffset), x1 + textOffset, (int) Math.ceil(((y1 + (this.getTextBoxHeight() - this.font.fontHeight) * 0.5f))), textColor);
        } else {
            var center = y1 + this.getTextBoxHeight() * 0.5f;
            this.drawString(graphics, this.truncateToFitWidth(this.label, textOffset), x1 + textOffset, (int) Math.ceil(center - (this.font.fontHeight + Layout.TEXT_LINE_SPACING * 0.5f)), textColor);
            this.drawString(graphics, this.truncateToFitWidth(this.subtitle, textOffset), x1 + textOffset, (int) Math.ceil(center + Layout.TEXT_LINE_SPACING * 0.5f), textColor);
        }

        if (this.enabled && this.isFocused()) {
            this.drawBorder(graphics, x1, y1, x2, y2, Colors.BUTTON_BORDER);
        }
    }

    protected int getTextBoxHeight() {
        return this.getHeight();
    }

    protected int renderIcon(GuiGraphicsExtractor graphics, int textColor) {
        return Layout.TEXT_LEFT_PADDING;
    }

    private String truncateToFitWidth(Text text, int iconOffset) {
        return this.truncateTextToFit(text.getString(), this.getWidth() - Layout.PAGE_ENTRY_LABEL_END_PADDING - iconOffset);
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!this.enabled || !this.visible) {
            return false;
        }

        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.isMouseOver(event.x(), event.y())) {
            this.doAction();

            return true;
        }

        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!this.isFocused())
            return false;

        if (event.isSelection()) {
            this.doAction();
            return true;
        }

        return false;
    }

    abstract void onAction();

    private void doAction() {
        this.onAction();
        this.playClickSound();
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
        if (!this.enabled || !this.visible)
            return null;
        return super.nextFocusPath(event);
    }
}
