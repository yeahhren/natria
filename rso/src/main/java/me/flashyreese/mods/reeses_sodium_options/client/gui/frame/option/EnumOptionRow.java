package me.flashyreese.mods.reeses_sodium_options.client.gui.frame.option;

import me.flashyreese.mods.reeses_sodium_options.compat.Fonts;
import net.caffeinemc.mods.sodium.client.gui.input.InputConstants;
import me.flashyreese.mods.reeses_sodium_options.client.config.ReeseSodiumOptionsConfig;
import me.flashyreese.mods.reeses_sodium_options.client.gui.control.ControlGuide;
import me.flashyreese.mods.reeses_sodium_options.client.gui.layout.LayoutBounds;
import me.flashyreese.mods.reeses_sodium_options.client.gui.state.OptionStateStore;
import me.flashyreese.mods.reeses_sodium_options.client.gui.theme.GuiTheme;
import net.caffeinemc.mods.sodium.client.config.structure.EnumOption;
import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.caffeinemc.mods.sodium.client.gui.input.KeyEvent;
import net.caffeinemc.mods.sodium.client.gui.input.MouseButtonEvent;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableText;

import java.util.List;

final class EnumOptionRow<E extends Enum<E>> extends AbstractOptionRow {
    private static final int MAX_CONTENT_WIDTH = 70;

    private final EnumOption<E> option;

    EnumOptionRow(LayoutBounds dim, GuiTheme theme, OptionStateStore optionStateStore, EnumOption<E> option) {
        super(dim, theme, optionStateStore, option);
        this.option = option;
    }

    @Override
    public EnumOption<E> getOption() {
        return this.option;
    }

    @Override
    protected int controlContentWidth() {
        return Math.min(MAX_CONTENT_WIDTH, Fonts.width(this.font, this.displayValue()));
    }

    @Override
    public List<ControlGuide> controlGuides() {
        return this.canShowControlGuide() ? List.of(ControlGuide.press(new TranslatableText("rso.controller.guide.next_value"))) : List.of();
    }

    @Override
    protected void renderControl(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float delta) {
        if (this.option.shouldHideControl()) {
            return;
        }

        Text value = this.displayValue();
        int valueWidth = Fonts.width(this.font, value);
        int x = this.rightAlignedControlX(valueWidth);
        int y = this.centeredTextY();

        this.drawString(guiGraphics, value, x, y, 0xFFFFFFFF);

        if (this.option.isEnabled()) {
            this.requestPointerCursorIfHovered(guiGraphics);
        }
    }

    @Override
    protected boolean controlMouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean reverse = InputConstants.hasShiftDown();
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (!ReeseSodiumOptionsConfig.config().isReverseCyclingControls()) {
                return false;
            }

            reverse = true;
        } else if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }

        if (!this.option.isEnabled()
                || this.option.shouldHideControl()
                || !this.isMouseOverRow(event.x(), event.y())) {
            return false;
        }

        this.cycleControl(reverse);

        return true;
    }

    @Override
    protected boolean controlKeyPressed(KeyEvent event) {
        if (!this.isRowFocused() || !event.isSelection()) {
            return false;
        }

        this.cycleControl(InputConstants.hasShiftDown());

        return true;
    }

    @Override
    protected boolean activateControl() {
        this.cycleControl(InputConstants.hasShiftDown());

        return true;
    }

    private Text displayValue() {
        Text value = this.option.getElementName(this.option.getValidatedValue());

        return this.option.isEnabled() ? value : this.formatDisabledControlValue(value);
    }

    private void cycleControl(boolean reverse) {
        E nextValue = this.nextValue(reverse);
        if (nextValue == this.option.getValidatedValue()) {
            return;
        }

        this.option.modifyValue(nextValue);
        this.playClickSound();
    }

    private E nextValue(boolean reverse) {
        E[] values = this.option.getEnumClass().getEnumConstants();
        E currentValue = this.option.getValidatedValue();
        int valueIndex = 0;

        for (int i = 0; i < values.length; i++) {
            if (values[i] == currentValue) {
                valueIndex = i;
                break;
            }
        }

        for (int i = 0; i < values.length; i++) {
            valueIndex = reverse
                    ? (valueIndex + values.length - 1) % values.length
                    : (valueIndex + 1) % values.length;
            E nextValue = values[valueIndex];

            if (this.option.isValueAllowed(nextValue)) {
                return nextValue;
            }
        }

        return currentValue;
    }
}
