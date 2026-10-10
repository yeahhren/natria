package net.caffeinemc.mods.sodium.client.gui.widgets;

import net.caffeinemc.mods.sodium.client.gui.Texts;
import net.caffeinemc.mods.sodium.client.gui.input.InputConstants;
import org.lwjgl.input.Keyboard;
import net.caffeinemc.mods.sodium.client.util.Dim2i;
import net.minecraft.text.Formatting;
import net.minecraft.client.Minecraft;
import net.caffeinemc.mods.sodium.client.gui.input.KeyEvent;
import net.minecraft.text.Text;
import net.minecraft.text.LiteralText;

/**
 * Activates when its bound key is pressed with ALT held. While ALT is held, underlines the first occurrence of the shortcut key in the label; if the label doesn't contain the key (e.g. due to translation), appends the key in square brackets so the binding stays discoverable.
 */
public class KeyBoundButtonWidget extends FlatButtonWidget {
    private final int shortcutKey;
    private final Text underlinedLabel;

    public KeyBoundButtonWidget(Dim2i dim, Text label, Runnable action, boolean drawBackground, boolean leftAlign, int shortcutKey) {
        super(dim, label, action, drawBackground, leftAlign);
        this.shortcutKey = shortcutKey;
        this.underlinedLabel = buildUnderlinedLabel(label, shortcutKey);
    }

    private static Text buildUnderlinedLabel(Text label, int shortcutKey) {
        var text = label.getString();
        var keyChar = Keyboard.getKeyName(shortcutKey).charAt(0); // LWJGL letter key names are their uppercase ASCII char
        var index = indexOfIgnoreCase(text, keyChar);

        if (index >= 0) {
            return new LiteralText("")
                    .append(new LiteralText(text.substring(0, index)))
                    .append(Texts.withStyle(new LiteralText(text.substring(index, index + 1)), Formatting.UNDERLINE))
                    .append(new LiteralText(text.substring(index + 1)));
        }

        return new LiteralText("")
                .append(label)
                .append(new LiteralText(" ["))
                .append(Texts.withStyle(new LiteralText(String.valueOf(keyChar)), Formatting.UNDERLINE))
                .append(new LiteralText("]"));
    }

    private static int indexOfIgnoreCase(String text, char target) {
        var lowerTarget = Character.toLowerCase(target);
        for (int i = 0; i < text.length(); i++) {
            if (Character.toLowerCase(text.charAt(i)) == lowerTarget) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected Text getRenderedLabel() {
        return this.isEnabled() && InputConstants.hasAltDown() ? this.underlinedLabel : super.getRenderedLabel();
    }

    public boolean tryActivateShortcut(KeyEvent event) {
        if (this.isEnabled() && this.isVisible() && event.hasAltDown() && event.key() == this.shortcutKey) {
            this.doAction();
            return true;
        }
        return false;
    }
}
