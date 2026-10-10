package net.caffeinemc.mods.sodium.client.gui.screen;

import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.console.Console;
import net.caffeinemc.mods.sodium.client.console.message.MessageLevel;
import net.caffeinemc.mods.sodium.client.gui.Colors;
import net.minecraft.client.Minecraft;
import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.caffeinemc.mods.sodium.client.gui.widgets.FlatButtonWidget;
import net.caffeinemc.mods.sodium.client.util.Dim2i;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableText;
import net.minecraft.text.LiteralText;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Iterator;
import java.util.function.Function;

public class ConfigCorruptedScreen extends SodiumScreen {

    private static final int BUTTON_WIDTH = 140;
    private static final int BUTTON_HEIGHT = 20;

    private static final int SCREEN_PADDING = 32;

    private final @Nullable Screen prevScreen;
    private final Function<Screen, Screen> nextScreen;

    public ConfigCorruptedScreen(@Nullable Screen prevScreen, @Nullable Function<Screen, Screen> nextScreen) {
        super(new TranslatableText("sodium.console.corrupt_config.console.title"));

        this.prevScreen = prevScreen;
        this.nextScreen = nextScreen;
    }

    @Override
    public void init() {
        super.init();

        int buttonY = this.height - SCREEN_PADDING - BUTTON_HEIGHT;

        this.addRenderableWidget(new FlatButtonWidget(new Dim2i(this.width - SCREEN_PADDING - BUTTON_WIDTH, buttonY, BUTTON_WIDTH, BUTTON_HEIGHT), new TranslatableText("gui.continue"), () -> {
            Console.instance().logMessage(MessageLevel.INFO, "sodium.console.corrupt_config.console.config_file_was_reset", true, 3.0);

            SodiumClientMod.restoreDefaultOptions();
            Minecraft.getInstance().openScreen(this.nextScreen.apply(this.prevScreen));
        }, true, false));

        this.addRenderableWidget(new FlatButtonWidget(new Dim2i(SCREEN_PADDING, buttonY, BUTTON_WIDTH, BUTTON_HEIGHT), new LiteralText("Go back"), () -> {
            Minecraft.getInstance().openScreen(this.prevScreen);
        }, true, false));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        graphics.text(this.font, new LiteralText("Natria Renderer"), 32, 32, Colors.FOREGROUND);
        graphics.text(this.font, new TranslatableText("sodium.console.corrupt_config.message.title"), 32, 48, 0xFFFF0000);

        var lines = Arrays.stream(new TranslatableText("sodium.console.corrupt_config.message.body").getString().split("\n"))
                .map(line -> (Text) new LiteralText(line));

        var i = 0;
        for (Iterator<Text> it = lines.iterator(); it.hasNext(); ) {
            var line = it.next();
            i++;

            if (line.getString().isEmpty()) {
                continue;
            }

            graphics.text(this.font, line, 32, 68 + (i * 12), Colors.FOREGROUND);
        }
    }
}
