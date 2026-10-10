package net.caffeinemc.mods.sodium.client.gui.components.events;

import net.caffeinemc.mods.sodium.client.gui.components.ComponentPath;
import net.caffeinemc.mods.sodium.client.gui.components.FocusNavigationEvent;
import net.caffeinemc.mods.sodium.client.gui.input.CharacterEvent;
import net.caffeinemc.mods.sodium.client.gui.input.InputConstants;
import net.caffeinemc.mods.sodium.client.gui.input.KeyEvent;
import net.caffeinemc.mods.sodium.client.gui.input.MouseButtonEvent;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public interface ContainerEventHandler extends GuiEventListener {
    List<? extends GuiEventListener> children();

    default Optional<GuiEventListener> getChildAt(double mouseX, double mouseY) {
        for (GuiEventListener child : this.children()) {
            if (child.isMouseOver(mouseX, mouseY)) {
                return Optional.of(child);
            }
        }

        return Optional.empty();
    }

    @Override
    default boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (GuiEventListener child : this.children()) {
            if (child.mouseClicked(event, doubleClick)) {
                this.setFocused(child);

                if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
                    this.setDragging(true);
                }

                return true;
            }
        }

        return false;
    }

    @Override
    default boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.isDragging()) {
            this.setDragging(false);

            if (this.getFocused() != null) {
                return this.getFocused().mouseReleased(event);
            }
        }

        return false;
    }

    @Override
    default boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return this.getFocused() != null && this.isDragging() && event.button() == InputConstants.MOUSE_BUTTON_LEFT &&
                this.getFocused().mouseDragged(event, dragX, dragY);
    }

    @Override
    default boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        for (GuiEventListener child : this.children()) {
            if (child.isMouseOver(mouseX, mouseY) && child.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
                return true;
            }
        }

        return false;
    }

    @Override
    default boolean keyPressed(KeyEvent event) {
        return this.getFocused() != null && this.getFocused().keyPressed(event);
    }

    @Override
    default boolean keyReleased(KeyEvent event) {
        return this.getFocused() != null && this.getFocused().keyReleased(event);
    }

    @Override
    default boolean charTyped(CharacterEvent event) {
        return this.getFocused() != null && this.getFocused().charTyped(event);
    }

    boolean isDragging();

    void setDragging(boolean dragging);

    @Nullable GuiEventListener getFocused();

    void setFocused(@Nullable GuiEventListener focused);

    @Override
    default void setFocused(boolean focused) {
    }

    @Override
    default boolean isFocused() {
        return this.getFocused() != null;
    }

    @Override
    default @Nullable ComponentPath getCurrentFocusPath() {
        GuiEventListener focused = this.getFocused();

        return focused != null ? ComponentPath.path(this, focused.getCurrentFocusPath()) : null;
    }

    @Override
    default @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
        GuiEventListener focused = this.getFocused();

        if (focused != null) {
            ComponentPath path = focused.nextFocusPath(event);

            if (path != null) {
                return ComponentPath.path(this, path);
            }
        }

        List<? extends GuiEventListener> children = this.children();
        int count = children.size();

        if (count == 0) {
            return null;
        }

        int start = focused != null ? children.indexOf(focused) : -1;
        boolean forward = event.forward();

        for (int step = 1; step <= count; step++) {
            int index;

            if (start < 0) {
                index = forward ? step - 1 : count - step;
            } else {
                index = forward ? start + step : start - step;

                if (index < 0 || index >= count) {
                    break;
                }
            }

            ComponentPath path = children.get(index).nextFocusPath(event);

            if (path != null) {
                return ComponentPath.path(this, path);
            }
        }

        return null;
    }
}
