package net.caffeinemc.mods.sodium.client.gui.options.control;

import net.caffeinemc.mods.sodium.client.gui.input.InputConstants;
import net.caffeinemc.mods.sodium.client.gui.cursor.CursorTypes;
import net.caffeinemc.mods.sodium.client.config.structure.ExternalButtonOption;
import net.caffeinemc.mods.sodium.client.config.structure.Option;
import net.caffeinemc.mods.sodium.client.gui.ColorTheme;
import net.caffeinemc.mods.sodium.client.gui.Colors;
import net.caffeinemc.mods.sodium.client.gui.Layout;
import net.caffeinemc.mods.sodium.client.util.Dim2i;
import net.caffeinemc.mods.sodium.client.gui.Texts;
import net.minecraft.text.Formatting;
import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screen.Screen;
import net.caffeinemc.mods.sodium.client.gui.input.KeyEvent;
import net.caffeinemc.mods.sodium.client.gui.input.MouseButtonEvent;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableText;
import net.minecraft.text.LiteralText;

import java.util.function.Consumer;

public class ExternalButtonControl implements Control {
    public static final Text BASE_BUTTON_TEXT = new TranslatableText("sodium.options.open_external_page_button");
    public static final String EXTERNAL_PAGE_PREFIX = "▶ ";

    private final ExternalButtonOption option;
    private final Consumer<Screen> currentScreenConsumer;

    public ExternalButtonControl(ExternalButtonOption option, Consumer<Screen> currentScreenConsumer) {
        this.option = option;
        this.currentScreenConsumer = currentScreenConsumer;
    }

    @Override
    public Option getOption() {
        return this.option;
    }

    @Override
    public ControlElement createElement(Screen screen, AbstractOptionList list, Dim2i dim, ColorTheme theme) {
        return new ExternalButtonControlElement(screen, list, dim, this.option, this.currentScreenConsumer, theme);
    }

    @Override
    public int getMaxWidth() {
        return Layout.BUTTON_LONG;
    }

    public static Text formatExternalButtonText(boolean enabled, ColorTheme theme) {
        if (enabled) {
            var enabledText = new LiteralText("");
            enabledText.append(Texts.withStyle(BASE_BUTTON_TEXT.copy(), Formatting.UNDERLINE));
            enabledText.append(Texts.withColor(new LiteralText(" >"), theme.theme));
            return enabledText;
        } else {
            return Texts.withStyle(BASE_BUTTON_TEXT.copy(), Formatting.STRIKETHROUGH, Formatting.GRAY);
        }
    }

    private static class ExternalButtonControlElement extends ControlElement {
        private final Screen screen;
        private final ExternalButtonOption option;
        private final Consumer<Screen> currentScreenConsumer;

        public ExternalButtonControlElement(Screen screen, AbstractOptionList list, Dim2i dim, ExternalButtonOption option, Consumer<Screen> currentScreenConsumer, ColorTheme theme) {
            super(list, dim, theme);

            this.screen = screen;
            this.option = option;
            this.currentScreenConsumer = currentScreenConsumer;
        }

        @Override
        public Option getOption() {
            return this.option;
        }

        @Override
        public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            super.extractRenderState(graphics, mouseX, mouseY, delta);

            Text buttonText = formatExternalButtonText(this.option.isEnabled(), this.theme);

            this.drawString(graphics, buttonText,
                    this.getLimitX() - Layout.OPTION_TEXT_SIDE_PADDING - Texts.width(this.font, buttonText),
                    this.getCenterY() + Layout.REGULAR_TEXT_BASELINE_OFFSET,
                    Colors.FOREGROUND);

            if (this.isHovered()) {
                graphics.requestCursor(CursorTypes.POINTING_HAND);
            }
        }

        private void openScreen(Screen screen) {
            this.currentScreenConsumer.accept(screen);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (this.option.isEnabled() && event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.isMouseOver(event.x(), event.y())) {
                this.openScreen(this.screen);
                this.playClickSound();

                return true;
            }

            return false;
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (!this.isFocused()) return false;

            if (event.isSelection()) {
                this.openScreen(this.screen);
                this.playClickSound();

                return true;
            }

            return false;
        }
    }
}
