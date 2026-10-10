package me.flashyreese.mods.reeses_sodium_options.client.gui.widget;


import net.caffeinemc.mods.sodium.client.gui.input.InputConstants;
import me.flashyreese.mods.reeses_sodium_options.client.gui.layout.LayoutBounds;
import net.caffeinemc.mods.sodium.client.gui.GuiGraphicsExtractor;
import net.caffeinemc.mods.sodium.client.gui.components.ScreenRectangle;
import net.caffeinemc.mods.sodium.client.gui.input.KeyEvent;
import net.caffeinemc.mods.sodium.client.gui.input.MouseButtonEvent;

import net.minecraft.util.math.MathHelper;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.function.Consumer;

public class ScrollBarWidget extends BaseWidget {

    public static final int SCROLL_STEP = 6;

    private final ScrollDirection mode;
    private final int contentLength;
    private final int visibleAreaLength;
    private final int maxContentOffset;
    private final Consumer<Integer> offsetChangeListener;
    private final LayoutBounds extraScrollArea;
    private int offset = 0;
    private double exactOffset;
    private boolean isDragging;
    private LayoutBounds scrollThumb = null;
    private int scrollThumbClickOffset;

    public ScrollBarWidget(LayoutBounds trackArea, ScrollDirection scrollDirection, int contentLength, int visibleAreaLength, Consumer<Integer> offsetChangeListener) {
        this(trackArea, scrollDirection, contentLength, visibleAreaLength, offsetChangeListener, null);
    }

    public ScrollBarWidget(LayoutBounds scrollBarArea, ScrollDirection scrollDirection, int contentLength, int visibleAreaLength, Consumer<Integer> offsetChangeListener, LayoutBounds extraScrollArea) {
        super(scrollBarArea);
        this.mode = scrollDirection;
        this.contentLength = contentLength;
        this.visibleAreaLength = visibleAreaLength;
        this.offsetChangeListener = offsetChangeListener;
        this.maxContentOffset = this.contentLength - this.visibleAreaLength;
        this.extraScrollArea = extraScrollArea;
        this.updateThumbLocation();
    }

    public void updateThumbLocation() {
        int trackSize = (this.mode == ScrollDirection.VERTICAL ? this.getHeight() : this.getWidth() - 6);
        int scrollThumbLength = (this.visibleAreaLength * trackSize) / this.contentLength;
        int maximumScrollThumbOffset = this.visibleAreaLength - scrollThumbLength;
        int scrollThumbOffset = (this.offset * maximumScrollThumbOffset) / this.maxContentOffset;
        this.scrollThumb = new LayoutBounds(
                this.getX() + 2 + (this.mode == ScrollDirection.HORIZONTAL ? scrollThumbOffset : 0),
                this.getY() + 2 + (this.mode == ScrollDirection.VERTICAL ? scrollThumbOffset : 0),
                (this.mode == ScrollDirection.VERTICAL ? this.getWidth() : scrollThumbLength) - 4,
                (this.mode == ScrollDirection.VERTICAL ? scrollThumbLength : this.getHeight()) - 4
        );
    }


    public float getVisualShift() {
        return (float) (this.offset - this.exactOffset);
    }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float delta) {
        this.drawBorder(guiGraphics, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), 0xFFAAAAAA);

        int trackSize = this.mode == ScrollDirection.VERTICAL ? this.getHeight() : this.getWidth() - 6;
        int maximumScrollThumbOffset = this.visibleAreaLength - (this.visibleAreaLength * trackSize) / this.contentLength;
        float thumbShift = this.maxContentOffset > 0 ? (float) (this.exactOffset * maximumScrollThumbOffset / this.maxContentOffset) - (this.offset * maximumScrollThumbOffset) / this.maxContentOffset : 0.0F;

        guiGraphics.pushTranslation(this.mode == ScrollDirection.HORIZONTAL ? thumbShift : 0.0F, this.mode == ScrollDirection.VERTICAL ? thumbShift : 0.0F);
        this.drawRect(guiGraphics, this.scrollThumb.x(), this.scrollThumb.y(), this.scrollThumb.getLimitX(), this.scrollThumb.getLimitY(), 0xFFAAAAAA);
        guiGraphics.popTranslation();

        if (this.shouldRenderFocusBorder()) {
            this.drawBorder(guiGraphics, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), -1);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean bl) {
        if (this.isMouseOver(event.x(), event.y())) {
            if (this.scrollThumb.contains(event.x(), event.y())) {
                this.scrollThumbClickOffset = (int) (this.mode == ScrollDirection.VERTICAL ? event.y() - this.scrollThumb.getCenterY() : event.x() - this.scrollThumb.getCenterX());
                this.isDragging = true;
            } else {
                int thumbLength = this.mode == ScrollDirection.VERTICAL ? this.scrollThumb.height() : this.scrollThumb.width();
                int trackLength = this.mode == ScrollDirection.VERTICAL ? this.getHeight() : this.getWidth();
                double value = ((this.mode == ScrollDirection.VERTICAL ? event.y() - this.getY() : event.x() - this.getX()) - thumbLength / 2.0) * this.maxContentOffset / (trackLength - thumbLength);
                this.setExactOffset(value);
                this.isDragging = false;
            }
            return true;
        }
        this.isDragging = false;
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            this.isDragging = false;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(@NonNull MouseButtonEvent event, double deltaX, double deltaY) {
        if (this.isDragging) {
            int thumbLength = this.mode == ScrollDirection.VERTICAL ? this.scrollThumb.height() : this.scrollThumb.width();
            int trackLength = this.mode == ScrollDirection.VERTICAL ? this.getHeight() : this.getWidth();
            double value = ((this.mode == ScrollDirection.VERTICAL ? event.y() : event.x()) - this.scrollThumbClickOffset - (this.mode == ScrollDirection.VERTICAL ? this.getY() : this.getX()) - thumbLength / 2.0) * this.maxContentOffset / (trackLength - thumbLength);
            this.setExactOffset(value);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.isMouseOver(mouseX, mouseY) || this.extraScrollArea != null && this.extraScrollArea.contains(mouseX, mouseY)) {
            this.setExactOffset(this.exactOffset - verticalAmount * SCROLL_STEP);
            return true;
        }
        return false;
    }

    public int getOffset() {
        return this.offset;
    }

    public void setOffset(int value) {
        this.setExactOffset(value);
    }

    public void setExactOffset(double value) {
        this.exactOffset = MathHelper.clamp(value, 0.0, Math.max(0, this.maxContentOffset));
        this.offset = (int) Math.floor(this.exactOffset);
        this.updateThumbLocation();
        this.offsetChangeListener.accept(this.offset);
    }

    @Override
    public @NotNull ScreenRectangle getRectangle() {
        return new ScreenRectangle(this.getX(), this.getY(), this.getWidth(), this.getHeight());
    }

    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {
        if (!this.isFocused()) {
            return false;
        }

        int key = event.key();
        int newOffset;

        if (key == InputConstants.KEY_UP) {
            newOffset = this.getOffset() - SCROLL_STEP;
        } else if (key == InputConstants.KEY_DOWN) {
            newOffset = this.getOffset() + SCROLL_STEP;
        } else if (key == InputConstants.KEY_LEFT) {
            newOffset = this.mode == ScrollDirection.HORIZONTAL ? this.getOffset() - SCROLL_STEP : this.getOffset();
        } else if (key == InputConstants.KEY_RIGHT) {
            newOffset = this.mode == ScrollDirection.HORIZONTAL ? this.getOffset() + SCROLL_STEP : this.getOffset();
        } else {
            newOffset = this.getOffset();
        }

        if (newOffset != this.getOffset()) {
            this.setOffset(newOffset);
            return true;
        }

        return false;
    }

    @Override
    public boolean isActive() {
        return this.maxContentOffset > 0;
    }

    public enum ScrollDirection {
        HORIZONTAL,
        VERTICAL
    }
}
