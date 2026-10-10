package me.flashyreese.mods.reeses_sodium_options.client.gui.frame.option.action;

import net.caffeinemc.mods.sodium.client.gui.input.InputConstants;
import me.flashyreese.mods.reeses_sodium_options.client.gui.layout.LayoutBounds;
import me.flashyreese.mods.reeses_sodium_options.client.gui.control.ControlGuide;
import me.flashyreese.mods.reeses_sodium_options.client.gui.control.ControlGuideProvider;
import net.caffeinemc.mods.sodium.client.config.structure.StatefulOption;
import net.caffeinemc.mods.sodium.client.gui.components.ComponentPath;
import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.caffeinemc.mods.sodium.client.gui.components.events.GuiEventListener;
import net.caffeinemc.mods.sodium.client.gui.components.FocusNavigationEvent;
import net.caffeinemc.mods.sodium.client.gui.components.ScreenRectangle;
import net.caffeinemc.mods.sodium.client.gui.input.KeyEvent;
import net.caffeinemc.mods.sodium.client.gui.input.MouseButtonEvent;
import net.minecraft.text.Text;
import net.minecraft.resource.Identifier;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.List;

final class OptionActionButtonElement implements GuiEventListener, ControlGuideProvider {
    private final Supplier<LayoutBounds> rowBoundsSupplier;
    private final Supplier<@Nullable StatefulOption<?>> optionSupplier;
    private final IntSupplier buttonsFromRight;
    private final Identifier icon;
    private final Text guideLabel;
    private final Function<StatefulOption<?>, Text> narrationLabelProvider;
    private final Predicate<StatefulOption<?>> visiblePredicate;
    private final Predicate<StatefulOption<?>> activePredicate;
    private final Consumer<StatefulOption<?>> action;
    private final Runnable clickSound;
    private final Runnable afterAction;
    private boolean focused;
    private boolean hovered;

    OptionActionButtonElement(Supplier<LayoutBounds> rowBoundsSupplier, Supplier<@Nullable StatefulOption<?>> optionSupplier,
                              IntSupplier buttonsFromRight, Identifier icon, Text guideLabel, Function<StatefulOption<?>, Text> narrationLabelProvider, Predicate<StatefulOption<?>> visiblePredicate, Predicate<StatefulOption<?>> activePredicate,
                              Consumer<StatefulOption<?>> action, Runnable clickSound, Runnable afterAction) {
        this.rowBoundsSupplier = rowBoundsSupplier;
        this.optionSupplier = optionSupplier;
        this.buttonsFromRight = buttonsFromRight;
        this.icon = icon;
        this.guideLabel = guideLabel;
        this.narrationLabelProvider = narrationLabelProvider;
        this.visiblePredicate = visiblePredicate;
        this.activePredicate = activePredicate;
        this.action = action;
        this.clickSound = clickSound;
        this.afterAction = afterAction;
    }

    public boolean isActive() {
        StatefulOption<?> option = this.optionSupplier.get();

        return option != null && this.visiblePredicate.test(option) && this.activePredicate.test(option);
    }

    public boolean isVisible() {
        StatefulOption<?> option = this.optionSupplier.get();

        return option != null && this.visiblePredicate.test(option);
    }

    @Override
    public List<ControlGuide> controlGuides() {
        return this.isFocused() && this.isActive() ? List.of(new ControlGuide(ControlGuide.Input.PRESS, this.guideLabel)) : List.of();
    }

    public LayoutBounds getDimensions() {
        return this.getButtonDim(this.rowBoundsSupplier.get());
    }

    public void render(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, boolean focused) {
        StatefulOption<?> option = this.optionSupplier.get();

        if (option == null || !this.visiblePredicate.test(option)) {
            return;
        }

        boolean active = this.activePredicate.test(option);
        this.hovered = active && this.isMouseOver(mouseX, mouseY);
        OptionActionButtonRenderer.render(guiGraphics, this.icon, this.getButtonDim(this.rowBoundsSupplier.get()), mouseX, mouseY, focused, active);
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !this.isMouseOver(event.x(), event.y())) {
            return false;
        }

        return this.performAction();
    }

    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {
        if (!this.focused || !event.isSelection()) {
            return false;
        }

        return this.performAction();
    }

    public boolean performAction() {
        StatefulOption<?> option = this.optionSupplier.get();

        if (option == null || !this.visiblePredicate.test(option) || !this.activePredicate.test(option)) {
            return false;
        }

        this.action.accept(option);
        this.clickSound.run();
        this.afterAction.run();

        return true;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(@NonNull FocusNavigationEvent navigation) {
        return this.isActive() && !this.focused ? ComponentPath.leaf(this) : null;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        StatefulOption<?> option = this.optionSupplier.get();

        return option != null && this.visiblePredicate.test(option) && this.activePredicate.test(option)
                && this.getButtonDim(this.rowBoundsSupplier.get()).contains(mouseX, mouseY);
    }

    @Override
    public @NonNull ScreenRectangle getRectangle() {
        if (!this.isActive()) {
            return ScreenRectangle.empty();
        }

        LayoutBounds dim = this.getDimensions();

        return new ScreenRectangle(dim.x(), dim.y(), dim.width(), dim.height());
    }

    @Override
    public void setFocused(boolean focused) {
        this.focused = focused && this.isActive();
    }

    @Override
    public boolean isFocused() {
        return this.focused;
    }

    private LayoutBounds getButtonDim(LayoutBounds rowBounds) {
        return OptionActionButtonRenderer.buttonBounds(rowBounds, this.buttonsFromRight.getAsInt());
    }
}
