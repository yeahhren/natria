package me.flashyreese.mods.reeses_sodium_options.client.gui.frame.option;

import net.caffeinemc.mods.sodium.client.gui.Texts;
import me.flashyreese.mods.reeses_sodium_options.compat.Fonts;
import me.flashyreese.mods.reeses_sodium_options.client.gui.layout.LayoutBounds;
import me.flashyreese.mods.reeses_sodium_options.client.gui.state.OptionStateStore;
import me.flashyreese.mods.reeses_sodium_options.client.gui.theme.GuiTheme;
import net.caffeinemc.mods.sodium.client.config.structure.ExternalButtonOption;
import net.minecraft.text.Formatting;
import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.text.LiteralText;
import net.minecraft.text.TranslatableText;

final class ExternalButtonOptionRow extends AbstractOptionRow {
    private static final int CONTENT_WIDTH = 65;
    private static final Text BASE_BUTTON_TEXT = new TranslatableText("sodium.options.open_external_page_button");

    private final Screen screen;
    private final ExternalButtonOption option;

    ExternalButtonOptionRow(Screen screen, LayoutBounds dim, GuiTheme theme, OptionStateStore optionStateStore, ExternalButtonOption option) {
        super(dim, theme, optionStateStore, option);
        this.screen = screen;
        this.option = option;
    }

    @Override
    public ExternalButtonOption getOption() {
        return this.option;
    }

    @Override
    protected int controlContentWidth() {
        return CONTENT_WIDTH;
    }

    @Override
    protected void renderControl(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float delta) {
        Text text = this.buttonText();
        int x = this.rightAlignedControlX(Fonts.width(this.font, text));
        int y = this.centeredTextY();

        this.drawString(guiGraphics, text, x, y, 0xFFFFFFFF);

        if (this.option.isEnabled()) {
            this.requestPointerCursorIfHovered(guiGraphics);
        }
    }

    @Override
    protected boolean activateControl() {
        if (!this.option.isEnabled()) {
            return false;
        }

        this.option.getCurrentScreenConsumer().accept(this.screen);
        this.playClickSound();

        return true;
    }

    private Text buttonText() {
        if (!this.option.isEnabled()) {
            return Texts.withStyle(BASE_BUTTON_TEXT.copy(), Formatting.STRIKETHROUGH, Formatting.GRAY);
        }

        return new LiteralText("")
                .append(Texts.withStyle(BASE_BUTTON_TEXT.copy(), Formatting.UNDERLINE))
                .append(Texts.withColor(new LiteralText(" >"), this.theme.theme));
    }

}
