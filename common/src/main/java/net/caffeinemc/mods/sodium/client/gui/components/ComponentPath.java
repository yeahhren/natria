package net.caffeinemc.mods.sodium.client.gui.components;

import net.caffeinemc.mods.sodium.client.gui.components.events.ContainerEventHandler;
import net.caffeinemc.mods.sodium.client.gui.components.events.GuiEventListener;
import org.jspecify.annotations.Nullable;

public interface ComponentPath {
    static ComponentPath leaf(GuiEventListener component) {
        return new Leaf(component);
    }

    static @Nullable ComponentPath path(ContainerEventHandler container, @Nullable ComponentPath childPath) {
        return childPath == null ? null : new Path(container, childPath);
    }

    GuiEventListener component();

    default GuiEventListener leafComponent() {
        return this instanceof Path path ? path.childPath().leafComponent() : this.component();
    }

    void applyFocus(boolean focused);

    record Leaf(GuiEventListener component) implements ComponentPath {
        @Override
        public void applyFocus(boolean focused) {
            this.component.setFocused(focused);
        }
    }

    record Path(ContainerEventHandler component, ComponentPath childPath) implements ComponentPath {
        @Override
        public void applyFocus(boolean focused) {
            if (!focused) {
                this.component.setFocused(null);
            } else {
                this.component.setFocused(this.childPath.component());
            }

            this.childPath.applyFocus(focused);
        }
    }
}
