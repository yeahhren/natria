package net.caffeinemc.mods.sodium.client.gui.screen;

import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.caffeinemc.mods.sodium.client.gui.components.ComponentPath;
import net.caffeinemc.mods.sodium.client.gui.components.FocusNavigationEvent;
import net.caffeinemc.mods.sodium.client.gui.components.Renderable;
import net.caffeinemc.mods.sodium.client.gui.components.ScreenRectangle;
import net.caffeinemc.mods.sodium.client.gui.components.events.ContainerEventHandler;
import net.caffeinemc.mods.sodium.client.gui.components.events.GuiEventListener;
import net.caffeinemc.mods.sodium.client.gui.cursor.CursorManager;
import net.caffeinemc.mods.sodium.client.gui.input.CharacterEvent;
import net.caffeinemc.mods.sodium.client.gui.input.InputConstants;
import net.caffeinemc.mods.sodium.client.gui.input.InputType;
import net.caffeinemc.mods.sodium.client.gui.input.KeyEvent;
import net.caffeinemc.mods.sodium.client.gui.input.MouseButtonEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.TextRenderer;
import net.minecraft.text.Text;
import org.jspecify.annotations.Nullable;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.ArrayList;
import java.util.List;

public abstract class SodiumScreen extends Screen implements ContainerEventHandler {
    private static final long DOUBLE_CLICK_TIME = 250L;

    protected final Text title;
    protected TextRenderer font;

    private final List<GuiEventListener> children = new ArrayList<>();
    private final List<Renderable> renderables = new ArrayList<>();

    @Nullable
    private GuiEventListener focused;
    private boolean dragging;

    private int activeButton = -1;
    private double lastMouseX, lastMouseY;
    private int lastClickButton = -1;
    private long lastClickTime;

    protected SodiumScreen(Text title) {
        this.title = title;
    }

    public Text getTitle() {
        return this.title;
    }

    @Override
    public void init(Minecraft minecraft, int width, int height) {
        this.font = minecraft.textRenderer;
        this.clearWidgets();
        this.focused = null;
        super.init(minecraft, width, height);
    }

    protected <T extends GuiEventListener & Renderable> T addRenderableWidget(T widget) {
        this.renderables.add(widget);
        this.children.add(widget);
        return widget;
    }

    protected <T extends GuiEventListener> T addWidget(T widget) {
        this.children.add(widget);
        return widget;
    }

    protected void removeWidget(GuiEventListener widget) {
        if (widget instanceof Renderable renderable) {
            this.renderables.remove(renderable);
        }

        this.children.remove(widget);

        if (this.focused == widget) {
            this.focused = null;
        }
    }

    protected void clearWidgets() {
        this.renderables.clear();
        this.children.clear();
    }

    @Override
    public List<? extends GuiEventListener> children() {
        return this.children;
    }

    @Override
    public boolean isDragging() {
        return this.dragging;
    }

    @Override
    public void setDragging(boolean dragging) {
        this.dragging = dragging;
    }

    @Override
    public @Nullable GuiEventListener getFocused() {
        return this.focused;
    }

    @Override
    public void setFocused(@Nullable GuiEventListener focused) {
        if (this.focused != null) {
            this.focused.setFocused(false);
        }

        if (focused != null) {
            focused.setFocused(true);
        }

        this.focused = focused;
    }

    @Override
    public ScreenRectangle getRectangle() {
        return new ScreenRectangle(0, 0, this.width, this.height);
    }

    public boolean shouldCloseOnEsc() {
        return true;
    }

    public void onClose() {
        this.minecraft.openScreen(null);
    }

    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        for (Renderable renderable : this.renderables) {
            renderable.extractRenderState(graphics, mouseX, mouseY, delta);
        }
    }

    @Override
    public void render(int mouseX, int mouseY, float tickDelta) {
        this.renderBackground();

        GuiGraphicsExtractor graphics = new GuiGraphicsExtractor(this.minecraft);
        this.extractRenderState(graphics, mouseX, mouseY, tickDelta);
        graphics.end();

        CursorManager.apply(graphics.getRequestedCursor());
    }

    @Override
    public void removed() {
        CursorManager.reset();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape() && this.shouldCloseOnEsc()) {
            this.onClose();
            return true;
        }

        if (ContainerEventHandler.super.keyPressed(event)) {
            return true;
        }

        FocusNavigationEvent navigation = null;

        if (event.isCycleFocus()) {
            navigation = new FocusNavigationEvent.TabNavigation(!event.hasShiftDown());
            InputType.setLast(InputType.KEYBOARD_TAB);
        } else if (event.isUp()) {
            navigation = new FocusNavigationEvent.ArrowNavigation(FocusNavigationEvent.Direction.UP);
        } else if (event.isDown()) {
            navigation = new FocusNavigationEvent.ArrowNavigation(FocusNavigationEvent.Direction.DOWN);
        } else if (event.isLeft()) {
            navigation = new FocusNavigationEvent.ArrowNavigation(FocusNavigationEvent.Direction.LEFT);
        } else if (event.isRight()) {
            navigation = new FocusNavigationEvent.ArrowNavigation(FocusNavigationEvent.Direction.RIGHT);
        }

        if (navigation == null) {
            return false;
        }

        if (navigation instanceof FocusNavigationEvent.ArrowNavigation) {
            InputType.setLast(InputType.KEYBOARD_ARROW);
        }

        ComponentPath path = ContainerEventHandler.super.nextFocusPath(navigation);

        if (path == null && navigation instanceof FocusNavigationEvent.TabNavigation) {
            this.clearFocus();
            path = ContainerEventHandler.super.nextFocusPath(navigation);
        }

        if (path != null) {
            this.changeFocus(path);
        }

        return false;
    }

    protected void clearFocus() {
        ComponentPath current = this.getCurrentFocusPath();

        if (current != null) {
            current.applyFocus(false);
        }
    }

    protected void changeFocus(ComponentPath path) {
        this.clearFocus();
        path.applyFocus(true);
    }

    @Override
    public void handleMouse() {
        double mouseX = Mouse.getEventX() * (double) this.width / this.minecraft.width;
        double mouseY = this.height - Mouse.getEventY() * (double) this.height / this.minecraft.height - 1.0;
        int button = Mouse.getEventButton();
        int wheel = Mouse.getEventDWheel();
        int modifiers = InputConstants.currentModifiers();

        if (button != -1) {
            if (Mouse.getEventButtonState()) {
                long now = Minecraft.getTime();
                boolean doubleClick = button == this.lastClickButton && now - this.lastClickTime < DOUBLE_CLICK_TIME;

                this.lastClickButton = button;
                this.lastClickTime = now;
                this.activeButton = button;

                InputType.setLast(InputType.MOUSE);
                this.mouseClicked(new MouseButtonEvent(mouseX, mouseY, button, modifiers), doubleClick);
            } else {
                if (this.activeButton == button) {
                    this.activeButton = -1;
                }

                this.mouseReleased(new MouseButtonEvent(mouseX, mouseY, button, modifiers));
            }
        } else if (wheel != 0) {
            double amount = Math.abs(wheel) >= 120 ? wheel / 120.0 : Math.signum(wheel);
            this.mouseScrolled(mouseX, mouseY, 0.0, amount);
        } else {
            if (this.activeButton != -1) {
                this.mouseDragged(new MouseButtonEvent(mouseX, mouseY, this.activeButton, modifiers), mouseX - this.lastMouseX, mouseY - this.lastMouseY);
            }

            this.mouseMoved(mouseX, mouseY);
        }

        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        for (GuiEventListener child : this.children) {
            child.mouseMoved(mouseX, mouseY);
        }
    }

    @Override
    public void handleKeyboard() {
        int key = Keyboard.getEventKey();
        char character = Keyboard.getEventCharacter();
        int modifiers = InputConstants.currentModifiers();

        if (Keyboard.getEventKeyState()) {
            if (key != Keyboard.KEY_NONE) {
                this.keyPressed(new KeyEvent(key, 0, modifiers));
            }

            if (character >= ' ' && character != 127 && this.minecraft.screen == this) {
                this.charTyped(new CharacterEvent(character, modifiers));
            }
        } else if (key != Keyboard.KEY_NONE) {
            this.keyReleased(new KeyEvent(key, 0, modifiers));
        }

        this.minecraft.handleGuiKeyBindings();
    }
}
