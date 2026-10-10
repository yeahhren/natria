package net.caffeinemc.mods.sodium.client.gui.widgets;

import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.caffeinemc.mods.sodium.client.gui.components.Renderable;
import net.caffeinemc.mods.sodium.client.gui.components.ScreenRectangle;
import net.caffeinemc.mods.sodium.client.gui.components.events.GuiEventListener;
import net.caffeinemc.mods.sodium.client.gui.input.CharacterEvent;
import net.caffeinemc.mods.sodium.client.gui.input.KeyEvent;
import net.caffeinemc.mods.sodium.client.gui.input.MouseButtonEvent;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.render.TextRenderer;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

public class EditBox implements Renderable, GuiEventListener {
    private static final long TICK_INTERVAL = 50L;

    private final TextFieldWidget field;
    private final TextRenderer font;
    private final int x, y, width, height;

    @Nullable
    private Consumer<String> responder;
    @Nullable
    private Text hint;
    private boolean bordered = true;
    private long lastTickTime;

    public EditBox(TextRenderer font, int x, int y, int width, int height, Text message) {
        this.font = font;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.field = new TextFieldWidget(0, font, x, y, width, height);
    }

    public void setMaxLength(int length) {
        this.field.setMaxLength(length);
    }

    public void setBordered(boolean bordered) {
        this.bordered = bordered;
        this.field.setHasBorder(bordered);
    }

    public void setResponder(Consumer<String> responder) {
        this.responder = responder;
    }

    public void setHint(Text hint) {
        this.hint = hint;
    }

    public void setValue(String value) {
        String previous = this.field.getText();
        this.field.setText(value);
        this.notifyIfChanged(previous);
    }

    public String getValue() {
        return this.field.getText();
    }

    private void notifyIfChanged(String previous) {
        if (this.responder != null && !previous.equals(this.field.getText())) {
            this.responder.accept(this.field.getText());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();

        if (now - this.lastTickTime >= TICK_INTERVAL) {
            this.lastTickTime = now;
            this.field.tick();
        }

        graphics.flush();
        this.field.render();

        if (this.hint != null && this.field.getText().isEmpty() && !this.field.isFocused()) {
            int offset = this.bordered ? 4 : 0;
            graphics.text(this.font, this.hint, this.x + offset, this.y + (this.bordered ? (this.height - 8) / 2 : 0), 0xFF808080);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!this.isMouseOver(event.x(), event.y())) {
            return false;
        }

        this.field.setFocused(true);
        this.field.mouseClicked((int) event.x(), (int) event.y(), event.button());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!this.field.isFocused()) {
            return false;
        }

        String previous = this.field.getText();
        boolean handled = this.field.keyPressed('\0', event.key());
        this.notifyIfChanged(previous);

        return handled;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!this.field.isFocused()) {
            return false;
        }

        String previous = this.field.getText();
        boolean handled = this.field.keyPressed((char) event.codepoint(), 0);
        this.notifyIfChanged(previous);

        return handled;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.height;
    }

    @Override
    public void setFocused(boolean focused) {
        this.field.setFocused(focused);
    }

    @Override
    public boolean isFocused() {
        return this.field.isFocused();
    }

    @Override
    public ScreenRectangle getRectangle() {
        return new ScreenRectangle(this.x, this.y, this.width, this.height);
    }
}
