package net.caffeinemc.mods.sodium.client.gui;

import net.caffeinemc.mods.sodium.api.config.option.OptionImpact;
import net.caffeinemc.mods.sodium.api.config.option.SteppedValidator;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.config.ConfigManager;
import net.caffeinemc.mods.sodium.client.config.search.SearchQuerySession;
import net.caffeinemc.mods.sodium.client.config.search.TextSource;
import net.caffeinemc.mods.sodium.client.config.structure.BooleanOption;
import net.caffeinemc.mods.sodium.client.config.structure.EnumOption;
import net.caffeinemc.mods.sodium.client.config.structure.ExternalButtonOption;
import net.caffeinemc.mods.sodium.client.config.structure.ExternalPage;
import net.caffeinemc.mods.sodium.client.config.structure.IntegerOption;
import net.caffeinemc.mods.sodium.client.config.structure.ModOptions;
import net.caffeinemc.mods.sodium.client.config.structure.Option;
import net.caffeinemc.mods.sodium.client.config.structure.OptionGroup;
import net.caffeinemc.mods.sodium.client.config.structure.Page;
import net.caffeinemc.mods.sodium.client.config.structure.StatefulOption;
import net.caffeinemc.mods.sodium.client.gui.input.CharacterEvent;
import net.caffeinemc.mods.sodium.client.gui.input.InputConstants;
import net.caffeinemc.mods.sodium.client.gui.input.KeyEvent;
import net.caffeinemc.mods.sodium.client.gui.input.MouseButtonEvent;
import net.caffeinemc.mods.sodium.client.gui.options.control.ExternalButtonControl;
import net.caffeinemc.mods.sodium.client.gui.screen.SodiumScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.menu.options.VideoOptionsScreen;
import net.minecraft.client.sound.instance.SimpleSoundInstance;
import net.minecraft.resource.Identifier;
import net.minecraft.text.Formatting;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableText;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.Sys;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SodiumOptionsScreen extends SodiumScreen {
    private static final double MAX_ASPECT = 16.0 / 9.0;
    private static final int BAR_HEIGHT = 20;
    private static final int TOP_BAR_GAP = 26;
    private static final int BOTTOM_BAR_GAP = 5;
    private static final int TOOLBAR_BUTTON_WIDTH = 65;
    private static final int TOOLBAR_BUTTON_GAP = 4;

    private static final int TAB_HEIGHT = 18;
    private static final int HEADER_HEIGHT = 22;
    private static final int HEADER_GAP = 4;
    private static final int RAIL_MIN_WIDTH = 120;
    private static final int RAIL_MAX_WIDTH = 220;
    private static final double RAIL_MAX_RATIO = 0.35;
    private static final int RAIL_PADDING = 24;
    private static final int RAIL_SCROLL_PADDING = 32;

    private static final int ROW_HEIGHT = 18;
    private static final int GROUP_GAP = 4;
    private static final int CONTROL_PADDING = 6;
    private static final int LABEL_PADDING = 5;
    private static final int CHEVRON_GAP = 4;
    private static final int CHECKBOX_SIZE = 10;
    private static final int SLIDER_WIDTH = 90;
    private static final int SLIDER_HEIGHT = 10;
    private static final int THUMB_WIDTH = 4;
    private static final int VALUE_GAP = 6;
    private static final int ICON_SIZE = 10;

    private static final int SCROLLBAR_SIZE = 10;
    private static final int SCROLLBAR_GAP = 1;
    private static final int SCROLL_STEP = 6;

    private static final int TOOLTIP_DELAY_MS = 500;
    private static final int TOOLTIP_PADDING = 3;
    private static final int TOOLTIP_LINE_HEIGHT = 12;

    private static final int CLEAR_SIZE = 12;
    private static final int CLEAR_PADDING = 4;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GREY = 0xFFAAAAAA;
    private static final int BG_DEFAULT = 0x90000000;
    private static final int BG_HOVER = 0xE0000000;
    private static final int BG_DISABLED = 0x40000000;
    private static final int ROW_BG = 0x40000000;
    private static final int HEADER_BG = 0xBE000000;
    private static final int ACTION_BG = 0x66000000;
    private static final int ACTION_BG_HOVER = 0xA0000000;
    private static final int ACTION_BG_DISABLED = 0x33000000;
    private static final int TOOLTIP_BG = 0xE0000000;
    private static final int CURSOR_COLOR = 0x00D0D0D0;

    private static final String[] RESET_ICON = {
            "..####.#..",
            ".#....##..",
            "#....###..",
            "#.........",
            "#.........",
            "#........#",
            "#........#",
            ".#......#.",
            "..######..",
            ".........."
    };

    private static final String[] UNDO_ICON = {
            "..#.......",
            ".##.......",
            "#######...",
            ".##....#..",
            "..#.....#.",
            ".........#",
            ".........#",
            "........#.",
            "....####..",
            ".........."
    };

    private record RailEntry(ModOptions mod, @Nullable Page page, int y, int height) {
    }

    private record PageRow(OptionGroup group, @Nullable Option option, int y) {
    }

    private final Screen prevScreen;
    private final List<ModOptions> mods;
    private final Set<ModOptions> collapsedMods = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<OptionGroup> collapsedGroups = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<Option, Integer> matches = new IdentityHashMap<>();
    private final SearchQuerySession searchSession;

    private final List<RailEntry> railEntries = new ArrayList<>();
    private final List<PageRow> pageRows = new ArrayList<>();

    private ModOptions selectedMod;
    private Page selectedPage;

    private int railScroll;
    private int pageScroll;

    private String query = "";
    private int cursor;
    private int textScroll;
    private boolean searchFocused;
    private long cursorEpoch;

    private @Nullable Option tooltipOption;
    private long tooltipStart;

    private @Nullable IntegerOption draggedSlider;
    private boolean draggingRailBar;
    private boolean draggingPageBar;
    private double dragAnchor;
    private int dragStartScroll;

    private int areaX, areaY, areaW, areaH;
    private int railW;
    private boolean railScrollable;
    private int railContentHeight;
    private int pageX, pageViewportW;
    private boolean pageScrollable;
    private int pageContentHeight;

    private int searchX, searchY, searchW;
    private int donateX, donateW, hideX;
    private boolean donateVisible;
    private int toolbarY;

    private boolean hasChanges;

    public SodiumOptionsScreen(Screen prevScreen, @Nullable Page initialPage) {
        super(new LiteralText("Natria Renderer Settings"));

        this.prevScreen = prevScreen;
        this.mods = ConfigManager.CONFIG.getModOptions();
        this.searchSession = ConfigManager.CONFIG.startSearchQuery();

        ConfigManager.CONFIG.resetAllOptionsFromBindings();

        if (initialPage != null) {
            for (ModOptions mod : this.mods) {
                if (mod.pages().contains(initialPage)) {
                    this.selectedMod = mod;
                    this.selectedPage = initialPage;
                }
            }
        }
    }

    @Override
    public void init() {
        super.init();
        ConfigManager.CONFIG.invalidateGlobalRebuildDependents();
        this.layout();
    }

    private void layout() {
        int contentWidth = this.width;

        if ((double) this.width / this.height > MAX_ASPECT) {
            contentWidth = (int) (this.height * MAX_ASPECT);
        }

        int frameX = (this.width - contentWidth) / 2;
        this.areaX = frameX + contentWidth / 20 / 2;
        this.areaY = this.height / 4 / 2;
        this.areaW = contentWidth - contentWidth / 20;
        this.areaH = this.height / 4 * 3;

        this.toolbarY = this.areaY + this.areaH + BOTTOM_BAR_GAP;
        this.searchY = this.areaY - TOP_BAR_GAP;
        this.searchX = this.areaX;

        this.donateVisible = !SodiumClientMod.options().notifications.hasClearedDonationButton;
        int donateTextWidth = this.font.getWidth(this.donateLabel());
        this.donateW = 10 + donateTextWidth;
        this.donateX = this.areaX + this.areaW - 32 - donateTextWidth;
        this.hideX = this.areaX + this.areaW - BAR_HEIGHT;
        this.searchW = this.donateVisible ? this.areaW - (this.areaX + this.areaW - this.donateX) - 2 : this.areaW;

        this.ensureSelection();
        this.buildRail();
        this.buildPage();
    }

    private String donateLabel() {
        return new TranslatableText("sodium.options.buttons.donate").getString();
    }

    private boolean isSearching() {
        return !this.query.isBlank();
    }

    private boolean pageVisible(ModOptions mod, Page page) {
        if (!this.isSearching()) {
            return true;
        }

        for (OptionGroup group : page.groups()) {
            for (Option option : group.options()) {
                if (this.matches.containsKey(option)) {
                    return true;
                }
            }
        }

        return false;
    }

    private void ensureSelection() {
        if (this.selectedMod != null && this.selectedPage != null && this.pageVisible(this.selectedMod, this.selectedPage)
                && !(this.selectedPage instanceof ExternalPage)) {
            return;
        }

        for (ModOptions mod : this.mods) {
            for (Page page : mod.pages()) {
                if (!(page instanceof ExternalPage) && this.pageVisible(mod, page)) {
                    this.selectedMod = mod;
                    this.selectedPage = page;
                    return;
                }
            }
        }
    }

    private void buildRail() {
        this.railEntries.clear();

        int y = 0;
        int widest = 0;
        boolean first = true;

        for (ModOptions mod : this.mods) {
            boolean anyVisible = false;

            for (Page page : mod.pages()) {
                if (this.pageVisible(mod, page)) {
                    anyVisible = true;
                    break;
                }
            }

            if (!anyVisible) {
                continue;
            }

            int headerY = y + (first ? 0 : HEADER_GAP);
            this.railEntries.add(new RailEntry(mod, null, headerY, HEADER_HEIGHT));
            y = headerY + HEADER_HEIGHT;
            first = false;

            widest = Math.max(widest, this.font.getWidth(mod.name()) + this.headerTextOffset(mod) - LABEL_PADDING);
            widest = Math.max(widest, this.font.getWidth(mod.version()) + this.headerTextOffset(mod) - LABEL_PADDING);

            if (this.collapsedMods.contains(mod) && !this.isSearching()) {
                continue;
            }

            for (Page page : mod.pages()) {
                if (!this.pageVisible(mod, page)) {
                    continue;
                }

                this.railEntries.add(new RailEntry(mod, page, y, TAB_HEIGHT));
                y += TAB_HEIGHT;
                widest = Math.max(widest, this.font.getWidth(page.name().getString()));
            }
        }

        this.railContentHeight = y;
        this.railScrollable = y > this.areaH;

        int maximum = clamp((int) (this.areaW * RAIL_MAX_RATIO), RAIL_MIN_WIDTH, RAIL_MAX_WIDTH);
        this.railW = clamp(widest + (this.railScrollable ? RAIL_SCROLL_PADDING : RAIL_PADDING), RAIL_MIN_WIDTH, maximum);
        this.railScroll = clamp(this.railScroll, 0, Math.max(0, this.railContentHeight - this.areaH));
    }

    private int headerTextOffset(ModOptions mod) {
        return mod.icon() != null ? 3 + 16 + 4 : LABEL_PADDING;
    }

    private void buildPage() {
        this.pageRows.clear();

        int y = 0;

        if (this.selectedPage != null) {
            if (this.isSearching()) {
                List<PageRow> found = new ArrayList<>();

                for (OptionGroup group : this.selectedPage.groups()) {
                    for (Option option : group.options()) {
                        if (this.matches.containsKey(option)) {
                            found.add(new PageRow(group, option, 0));
                        }
                    }
                }

                found.sort((a, b) -> Integer.compare(this.matches.get(a.option()), this.matches.get(b.option())));

                OptionGroup last = null;

                for (PageRow row : found) {
                    if (row.group() != last) {
                        if (last != null) {
                            y += GROUP_GAP;
                        }

                        if (hasLabel(row.group())) {
                            int labelY = y + GROUP_GAP;
                            this.pageRows.add(new PageRow(row.group(), null, labelY));
                            y = labelY + ROW_HEIGHT;
                        }

                        last = row.group();
                    }

                    this.pageRows.add(new PageRow(row.group(), row.option(), y));
                    y += ROW_HEIGHT;
                }
            } else {
                List<OptionGroup> groups = this.selectedPage.groups();

                for (int i = 0; i < groups.size(); i++) {
                    OptionGroup group = groups.get(i);
                    boolean collapsed = this.collapsedGroups.contains(group);

                    if (hasLabel(group)) {
                        int labelY = y + (i == 0 ? 0 : GROUP_GAP);
                        this.pageRows.add(new PageRow(group, null, labelY));
                        y = labelY + ROW_HEIGHT;
                    }

                    if (!collapsed) {
                        for (Option option : group.options()) {
                            this.pageRows.add(new PageRow(group, option, y));
                            y += ROW_HEIGHT;
                        }
                    }

                    if (i < groups.size() - 1) {
                        y += GROUP_GAP;
                    }
                }
            }
        }

        this.pageContentHeight = y;
        this.pageX = this.areaX + this.railW;

        int pageWidth = this.areaW - this.railW;
        this.pageScrollable = y > this.areaH;
        this.pageViewportW = pageWidth - (this.pageScrollable ? SCROLLBAR_SIZE + SCROLLBAR_GAP : 0);
        this.pageScroll = clamp(this.pageScroll, 0, Math.max(0, this.pageContentHeight - this.areaH));
    }

    private static boolean hasLabel(OptionGroup group) {
        return group.name() != null && !Formatting.strip(group.name().getString()).isBlank();
    }

    private ColorTheme theme(ModOptions mod) {
        ColorTheme theme = mod != null ? mod.theme() : null;
        return theme != null ? theme : ColorTheme.PRESETS[0];
    }

    private static int opaque(int color) {
        return color | 0xFF000000;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        this.hasChanges = ConfigManager.CONFIG.anyOptionChanged();

        this.renderSearch(graphics, mouseX, mouseY);

        if (this.donateVisible) {
            this.renderButton(graphics, this.donateX, this.searchY, this.donateW, BAR_HEIGHT, this.donateLabel(), true, mouseX, mouseY);
            this.renderButton(graphics, this.hideX, this.searchY, BAR_HEIGHT, BAR_HEIGHT, "x", true, mouseX, mouseY);
        }

        this.renderRail(graphics, mouseX, mouseY);
        Option hovered = this.renderPage(graphics, mouseX, mouseY);
        this.renderToolbar(graphics, mouseX, mouseY);

        if (hovered != this.tooltipOption) {
            this.tooltipOption = hovered;
            this.tooltipStart = System.currentTimeMillis();
        }

        if (hovered != null && System.currentTimeMillis() - this.tooltipStart >= TOOLTIP_DELAY_MS) {
            this.renderTooltip(graphics, hovered);
        }
    }

    private void renderSearch(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = this.searchX;
        int y = this.searchY;
        int w = this.searchW;

        if (!this.searchFocused && this.query.isEmpty()) {
            graphics.text(this.font, new TranslatableText("sodium.options.search.hint").getString(), x + 6, y + 6, GREY);
        }

        graphics.fill(x, y, x + w, y + BAR_HEIGHT, this.searchFocused ? BG_HOVER : BG_DEFAULT);

        int innerWidth = this.searchInnerWidth();
        this.updateTextScroll(innerWidth);

        String visible = this.font.trim(this.query.substring(this.textScroll), innerWidth);
        int textX = x + 6;
        int textY = y + 6;

        if (!visible.isEmpty()) {
            graphics.text(this.font, visible, textX, textY, WHITE);
        }

        if (this.searchFocused) {
            int cursorOffset = Math.min(this.cursor - this.textScroll, visible.length());
            int cursorX = textX + this.font.getWidth(visible.substring(0, Math.max(0, cursorOffset)));

            if (this.cursor >= this.query.length()) {
                cursorX--;
            }

            double phase = ((System.currentTimeMillis() - this.cursorEpoch) % 1000L) / 1000.0;
            float alpha = (float) (0.5 + 0.5 * Math.cos(phase * Math.PI * 2.0));
            int color = ((int) (alpha * 255.0F) << 24) | CURSOR_COLOR;

            graphics.fill(cursorX, textY - 1, cursorX + 1, textY + 1 + 9, color);
        }

        if (!this.query.isEmpty()) {
            int clearX = x + w - CLEAR_PADDING - CLEAR_SIZE;
            int clearY = y + (BAR_HEIGHT - CLEAR_SIZE) / 2;
            boolean hover = inside(mouseX, mouseY, clearX, clearY, CLEAR_SIZE, CLEAR_SIZE);

            if (hover) {
                graphics.fill(clearX, clearY, clearX + CLEAR_SIZE, clearY + CLEAR_SIZE, BG_HOVER);
            }

            graphics.text(this.font, "x", clearX + CLEAR_SIZE / 2 - this.font.getWidth("x") / 2, clearY + CLEAR_SIZE / 2 - 4, hover ? WHITE : GREY);
        }
    }

    private int searchInnerWidth() {
        int width = this.searchW - 12;

        if (!this.query.isEmpty()) {
            width -= CLEAR_SIZE + CLEAR_PADDING;
        }

        return Math.max(0, width);
    }

    private void updateTextScroll(int innerWidth) {
        if (this.cursor < this.textScroll) {
            this.textScroll = this.cursor;
        }

        while (this.textScroll < this.cursor && this.font.getWidth(this.query.substring(this.textScroll, this.cursor)) > innerWidth) {
            this.textScroll++;
        }

        this.textScroll = clamp(this.textScroll, 0, this.query.length());
    }

    private void renderButton(GuiGraphicsExtractor graphics, int x, int y, int w, int h, String label, boolean enabled, int mouseX, int mouseY) {
        boolean hover = enabled && inside(mouseX, mouseY, x, y, w, h);
        graphics.fill(x, y, x + w, y + h, !enabled ? BG_DISABLED : hover ? BG_HOVER : BG_DEFAULT);
        graphics.text(this.font, label, x + w / 2 - this.font.getWidth(label) / 2, y + h / 2 - 4, enabled ? WHITE : GREY);
    }

    private void renderRail(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int width = this.railTabWidth();

        graphics.enableScissor(this.areaX, this.areaY, this.areaX + this.railW, this.areaY + this.areaH);

        boolean railHovered = inside(mouseX, mouseY, this.areaX, this.areaY, width, this.areaH);

        for (RailEntry entry : this.railEntries) {
            int y = this.areaY + entry.y() - this.railScroll;

            if (y + entry.height() < this.areaY || y > this.areaY + this.areaH) {
                continue;
            }

            ColorTheme theme = this.theme(entry.mod());
            boolean hover = railHovered && inside(mouseX, mouseY, this.areaX, y, width, entry.height());

            if (entry.page() == null) {
                graphics.fill(this.areaX, y, this.areaX + width, y + entry.height(), hover ? BG_HOVER : HEADER_BG);

                if (entry.mod() == this.selectedMod) {
                    graphics.fill(this.areaX, y, this.areaX + 2, y + entry.height(), opaque(theme.theme));
                }

                int textX = this.areaX + LABEL_PADDING;

                if (entry.mod().icon() != null) {
                    int iconColor = entry.mod().iconMonochrome() ? opaque(theme.themeLighter) : WHITE;
                    graphics.blit(entry.mod().icon(), this.areaX + 3, y + (entry.height() - 16) / 2, 0.0F, 0.0F, 16, 16, 16, 16, iconColor);
                    textX = this.areaX + this.headerTextOffset(entry.mod());
                }

                int available = this.areaX + width - textX - 2;
                graphics.text(this.font, this.font.trim(entry.mod().name(), available), textX, y + 2, opaque(theme.themeLighter));
                graphics.text(this.font, this.font.trim(entry.mod().version(), available), textX, y + 12, GREY);
            } else {
                boolean selected = entry.page() == this.selectedPage;

                graphics.fill(this.areaX, y, this.areaX + width, y + entry.height(), hover ? BG_HOVER : BG_DEFAULT);

                String title = this.font.trim(entry.page().name().getString(), width - 12);
                graphics.text(this.font, title, this.areaX + 10, y + entry.height() / 2 - 4, selected ? opaque(theme.themeLighter) : WHITE);

                if (selected) {
                    graphics.fill(this.areaX, y, this.areaX + 2, y + entry.height(), opaque(theme.theme));
                }
            }
        }

        graphics.disableScissor();

        if (this.railScrollable) {
            this.renderScrollbar(graphics, this.areaX + width + SCROLLBAR_GAP, this.areaY, this.areaH, this.railScroll, this.railContentHeight);
        }
    }

    private int railTabWidth() {
        return this.railScrollable ? this.railW - SCROLLBAR_SIZE - SCROLLBAR_GAP * 2 : this.railW;
    }

    private void renderScrollbar(GuiGraphicsExtractor graphics, int x, int y, int height, int offset, int content) {
        graphics.fill(x, y, x + SCROLLBAR_SIZE, y + 1, GREY);
        graphics.fill(x, y + height - 1, x + SCROLLBAR_SIZE, y + height, GREY);
        graphics.fill(x, y, x + 1, y + height, GREY);
        graphics.fill(x + SCROLLBAR_SIZE - 1, y, x + SCROLLBAR_SIZE, y + height, GREY);

        int track = height - 4;
        int thumb = Math.max(4, track * height / Math.max(1, content));
        int maxOffset = Math.max(1, content - height);
        int thumbY = y + 2 + (int) ((long) offset * (track - thumb) / maxOffset);

        graphics.fill(x + 2, thumbY, x + SCROLLBAR_SIZE - 2, thumbY + thumb, GREY);
    }

    private @Nullable Option renderPage(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        ColorTheme theme = this.theme(this.selectedMod);
        boolean pageHovered = inside(mouseX, mouseY, this.pageX, this.areaY, this.pageViewportW, this.areaH);
        Option hovered = null;

        graphics.enableScissor(this.pageX, this.areaY, this.pageX + this.pageViewportW, this.areaY + this.areaH);

        for (PageRow row : this.pageRows) {
            int y = this.areaY + row.y() - this.pageScroll;

            if (y + ROW_HEIGHT < this.areaY || y > this.areaY + this.areaH) {
                continue;
            }

            boolean rowHovered = pageHovered && inside(mouseX, mouseY, this.pageX, y, this.pageViewportW, ROW_HEIGHT);

            if (row.option() == null) {
                this.renderLabel(graphics, row.group(), y, rowHovered, theme);
                continue;
            }

            if (rowHovered) {
                hovered = row.option();
            }

            this.renderOption(graphics, row.option(), y, rowHovered, mouseX, mouseY, theme);
        }

        graphics.disableScissor();

        if (this.pageScrollable) {
            this.renderScrollbar(graphics, this.pageX + this.pageViewportW + SCROLLBAR_GAP, this.areaY, this.areaH, this.pageScroll, this.pageContentHeight);
        }

        if (this.draggedSlider != null) {
            hovered = this.draggedSlider;
        }

        return hovered;
    }

    private void renderLabel(GuiGraphicsExtractor graphics, OptionGroup group, int y, boolean hovered, ColorTheme theme) {
        int color = opaque(theme.themeLighter);
        String name = group.name().getString();
        int textY = y + (ROW_HEIGHT - 9 + 1) / 2;

        if (this.isSearching()) {
            graphics.text(this.font, name, this.pageX + this.pageViewportW / 2 - this.font.getWidth(name) / 2, y, color);
            return;
        }

        graphics.fill(this.pageX, y, this.pageX + this.pageViewportW, y + ROW_HEIGHT, hovered ? BG_HOVER : BG_DEFAULT);

        int chevronX = this.pageX + LABEL_PADDING;
        boolean collapsed = this.collapsedGroups.contains(group);

        if (collapsed) {
            for (int i = 0; i < 4; i++) {
                graphics.fill(chevronX + i, textY + i, chevronX + i + 1, textY + 7 - i, color);
            }
        } else {
            for (int i = 0; i < 4; i++) {
                graphics.fill(chevronX + i, textY + 1 + i, chevronX + 7 - i, textY + 2 + i, color);
            }
        }

        int chevronWidth = collapsed ? 4 : 7;
        graphics.text(this.font, name, chevronX + chevronWidth + CHEVRON_GAP, textY, color);
    }

    private int actionCount(Option option) {
        if (!(option instanceof StatefulOption<?> stateful)) {
            return 0;
        }

        return (canReset(stateful) ? 1 : 0) + (stateful.hasChanged() ? 1 : 0);
    }

    private static <V> boolean canReset(StatefulOption<V> option) {
        if (!option.isEnabled()) {
            return false;
        }

        V defaultValue = option.getDefaultValue().get(ConfigManager.CONFIG);
        return defaultValue != null && !defaultValue.equals(option.getValidatedValue());
    }

    private int controlLimitX(Option option) {
        return this.pageX + this.pageViewportW - this.actionCount(option) * ROW_HEIGHT;
    }

    private void renderOption(GuiGraphicsExtractor graphics, Option option, int y, boolean hovered, int mouseX, int mouseY, ColorTheme theme) {
        int limit = this.controlLimitX(option);
        int textY = y + (ROW_HEIGHT - 9 + 1) / 2;

        graphics.fill(this.pageX, y, limit, y + ROW_HEIGHT, hovered ? BG_HOVER : ROW_BG);

        int contentWidth = this.controlWidth(option, hovered);
        String name = this.font.trim(option.getName().getString(), this.pageViewportW - contentWidth - 20);
        String label;

        if (!option.isEnabled()) {
            label = Formatting.GRAY + name;
        } else if (option.hasChanged()) {
            label = Formatting.ITALIC + name;
        } else {
            label = name;
        }

        graphics.text(this.font, label, this.pageX + CONTROL_PADDING, textY, WHITE);

        this.renderControl(graphics, option, y, limit, hovered, theme);
        this.renderActions(graphics, option, y, mouseX, mouseY);
    }

    private boolean controlHidden(Option option) {
        return option instanceof StatefulOption<?> stateful && stateful.shouldHideControl();
    }

    private int controlWidth(Option option, boolean hovered) {
        if (this.controlHidden(option)) {
            return 0;
        }

        if (option instanceof BooleanOption) {
            return 30;
        } else if (option instanceof EnumOption<?> enumOption) {
            return Math.min(70, this.font.getWidth(enumValueText(enumOption)));
        } else if (option instanceof IntegerOption integer) {
            int valueWidth = this.font.getWidth(integer.formatValue(integer.getValidatedValue()).getString());
            return this.sliderShown(integer, hovered) ? SLIDER_WIDTH + VALUE_GAP + valueWidth : valueWidth;
        } else if (option instanceof ExternalButtonOption) {
            return 65;
        }

        return 0;
    }

    private boolean sliderShown(IntegerOption option, boolean hovered) {
        return option.isEnabled() && !option.shouldHideControl() && (hovered || this.draggedSlider == option);
    }

    private static <E extends Enum<E>> String enumValueText(EnumOption<E> option) {
        return option.getElementName(option.getValidatedValue()).getString();
    }

    private void renderControl(GuiGraphicsExtractor graphics, Option option, int y, int limit, boolean hovered, ColorTheme theme) {
        if (this.controlHidden(option)) {
            return;
        }

        int textY = y + (ROW_HEIGHT - 9 + 1) / 2;

        if (option instanceof BooleanOption bool) {
            int x = limit - CONTROL_PADDING - CHECKBOX_SIZE;
            int boxY = y + ROW_HEIGHT / 2 - CHECKBOX_SIZE / 2;
            boolean enabled = bool.isEnabled();
            boolean checked = bool.getValidatedValue();
            int color = !enabled ? GREY : checked ? opaque(theme.theme) : WHITE;

            if (checked) {
                graphics.fill(x + 2, boxY + 2, x + CHECKBOX_SIZE - 2, boxY + CHECKBOX_SIZE - 2, color);
            }

            if (enabled) {
                border(graphics, x, boxY, x + CHECKBOX_SIZE, boxY + CHECKBOX_SIZE, color);
            } else {
                int r = x + CHECKBOX_SIZE;
                int b = boxY + CHECKBOX_SIZE;
                graphics.fill(x, boxY, x + 3, boxY + 1, color);
                graphics.fill(x, boxY, x + 1, boxY + 3, color);
                graphics.fill(r - 3, boxY, r, boxY + 1, color);
                graphics.fill(r - 1, boxY, r, boxY + 3, color);
                graphics.fill(x, b - 1, x + 3, b, color);
                graphics.fill(x, b - 3, x + 1, b, color);
                graphics.fill(r - 3, b - 1, r, b, color);
                graphics.fill(r - 1, b - 3, r, b, color);
            }
        } else if (option instanceof EnumOption<?> enumOption) {
            String value = this.font.trim(enumValueText(enumOption), 70);
            graphics.text(this.font, value, limit - CONTROL_PADDING - this.font.getWidth(value), textY, WHITE);
        } else if (option instanceof IntegerOption integer) {
            int value = integer.getValidatedValue();
            String text = integer.formatValue(value).getString();
            int valueWidth = this.font.getWidth(text);
            int sliderX = limit - CONTROL_PADDING - SLIDER_WIDTH;
            int sliderY = y + ROW_HEIGHT / 2 - SLIDER_HEIGHT / 2;

            if (this.sliderShown(integer, hovered)) {
                SteppedValidator validator = integer.getSteppedValidator();
                double range = Math.max(1, validator.max() - validator.min());
                double position = clampUnit((value - validator.min()) / range);
                int thumbX = sliderX + (int) (position * SLIDER_WIDTH) - THUMB_WIDTH / 2;
                int trackY = (int) (sliderY + SLIDER_HEIGHT / 2.0F - 0.5);

                graphics.fill(sliderX, trackY, sliderX + SLIDER_WIDTH, trackY + 1, opaque(theme.themeLighter));
                graphics.fill(thumbX, sliderY, thumbX + THUMB_WIDTH, sliderY + SLIDER_HEIGHT, WHITE);
                graphics.text(this.font, text, sliderX - valueWidth - VALUE_GAP, sliderY + SLIDER_HEIGHT / 2 - 4, WHITE);
            } else {
                graphics.text(this.font, text, sliderX + SLIDER_WIDTH - valueWidth, sliderY + SLIDER_HEIGHT / 2 - 4, WHITE);
            }
        } else if (option instanceof ExternalButtonOption external) {
            Text text = ExternalButtonControl.formatExternalButtonText(external.isEnabled(), theme);
            String value = text.getFormattedString();
            graphics.text(this.font, value, limit - CONTROL_PADDING - this.font.getWidth(value), textY, WHITE);
        }
    }

    private static double clampUnit(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private void renderActions(GuiGraphicsExtractor graphics, Option option, int y, int mouseX, int mouseY) {
        if (!(option instanceof StatefulOption<?> stateful)) {
            return;
        }

        int x = this.pageX + this.pageViewportW;

        if (stateful.hasChanged()) {
            x -= ROW_HEIGHT;
            this.renderAction(graphics, x, y, UNDO_ICON, mouseX, mouseY);
        }

        if (canReset(stateful)) {
            x -= ROW_HEIGHT;
            this.renderAction(graphics, x, y, RESET_ICON, mouseX, mouseY);
        }
    }

    private void renderAction(GuiGraphicsExtractor graphics, int x, int y, String[] icon, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, ROW_HEIGHT, ROW_HEIGHT);
        graphics.fill(x, y, x + ROW_HEIGHT, y + ROW_HEIGHT, hover ? ACTION_BG_HOVER : ACTION_BG);

        int iconX = x + ROW_HEIGHT / 2 - ICON_SIZE / 2;
        int iconY = y + ROW_HEIGHT / 2 - ICON_SIZE / 2;

        for (int row = 0; row < icon.length; row++) {
            String line = icon[row];

            for (int column = 0; column < line.length(); column++) {
                if (line.charAt(column) == '#') {
                    graphics.fill(iconX + column, iconY + row, iconX + column + 1, iconY + row + 1, WHITE);
                }
            }
        }
    }

    private static void border(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2, int color) {
        graphics.fill(x1, y1, x2, y1 + 1, color);
        graphics.fill(x1, y2 - 1, x2, y2, color);
        graphics.fill(x1, y1, x1 + 1, y2, color);
        graphics.fill(x2 - 1, y1, x2, y2, color);
    }

    private int toolbarX(int slotFromRight) {
        return this.areaX + this.areaW - (slotFromRight + 1) * TOOLBAR_BUTTON_WIDTH - slotFromRight * TOOLBAR_BUTTON_GAP;
    }

    private void renderToolbar(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        this.renderButton(graphics, this.toolbarX(0), this.toolbarY, TOOLBAR_BUTTON_WIDTH, BAR_HEIGHT, new TranslatableText("gui.done").getString(), !this.hasChanges, mouseX, mouseY);
        this.renderButton(graphics, this.toolbarX(1), this.toolbarY, TOOLBAR_BUTTON_WIDTH, BAR_HEIGHT, new TranslatableText("sodium.options.buttons.apply").getString(), this.hasChanges, mouseX, mouseY);

        if (this.hasChanges) {
            this.renderButton(graphics, this.toolbarX(2), this.toolbarY, TOOLBAR_BUTTON_WIDTH, BAR_HEIGHT, new TranslatableText("sodium.options.buttons.undo").getString(), true, mouseX, mouseY);
        }
    }

    private void renderTooltip(GuiGraphicsExtractor graphics, Option option) {
        PageRow row = null;

        for (PageRow candidate : this.pageRows) {
            if (candidate.option() == option) {
                row = candidate;
                break;
            }
        }

        if (row == null) {
            return;
        }

        int rowY = this.areaY + row.y() - this.pageScroll;
        int width = this.pageViewportW;
        List<String> lines = new ArrayList<>();
        Text tooltip = option.getTooltip();

        if (tooltip != null) {
            lines.addAll(this.font.split(tooltip.getFormattedString(), width - TOOLTIP_PADDING * 2));
        }

        OptionImpact impact = option.getImpact();

        if (impact != null) {
            lines.add(Formatting.GRAY + new TranslatableText("sodium.options.performance_impact_string", impact.getName().getString()).getString());
        }

        if (lines.isEmpty()) {
            return;
        }

        int height = lines.size() * TOOLTIP_LINE_HEIGHT + TOOLTIP_PADDING;
        int x = this.pageX;
        int y = rowY + ROW_HEIGHT;

        if (y + height > this.areaY + this.areaH) {
            y -= height + ROW_HEIGHT;
        }

        if (y < 0) {
            y = rowY + ROW_HEIGHT;
        }

        graphics.fill(x, y, x + width, y + height, TOOLTIP_BG);
        border(graphics, x, y, x + width, y + height, opaque(this.theme(this.selectedMod).theme));

        for (int i = 0; i < lines.size(); i++) {
            graphics.text(this.font, lines.get(i), x + TOOLTIP_PADDING, y + TOOLTIP_PADDING + i * TOOLTIP_LINE_HEIGHT, WHITE);
        }
    }

    private static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.of(new Identifier("gui.button.press"), 1.0F));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int button = event.button();

        boolean inSearch = inside(mx, my, this.searchX, this.searchY, this.searchW, BAR_HEIGHT);

        if (button == 0 && inSearch) {
            int clearX = this.searchX + this.searchW - CLEAR_PADDING - CLEAR_SIZE;
            int clearY = this.searchY + (BAR_HEIGHT - CLEAR_SIZE) / 2;

            this.focusSearch(true);

            if (!this.query.isEmpty() && inside(mx, my, clearX, clearY, CLEAR_SIZE, CLEAR_SIZE)) {
                this.setQuery("");
                this.click();
            } else {
                this.placeCursor(mx);
            }

            return true;
        }

        this.focusSearch(false);

        if (button != 0 && button != 1) {
            return false;
        }

        if (button == 0 && this.donateVisible) {
            if (inside(mx, my, this.donateX, this.searchY, this.donateW, BAR_HEIGHT)) {
                this.click();
                Sys.openURL(URI.create("https://caffeinemc.net/donate").toString());
                return true;
            }

            if (inside(mx, my, this.hideX, this.searchY, BAR_HEIGHT, BAR_HEIGHT)) {
                this.click();
                this.hideDonation();
                return true;
            }
        }

        if (button == 0 && this.clickToolbar(mx, my)) {
            return true;
        }

        if (inside(mx, my, this.areaX, this.areaY, this.railW, this.areaH)) {
            return button == 0 && this.clickRail(mx, my);
        }

        if (inside(mx, my, this.pageX, this.areaY, this.areaW - this.railW, this.areaH)) {
            return this.clickPage(mx, my, button, event.modifiers());
        }

        return false;
    }

    private boolean clickToolbar(double mx, double my) {
        if (!inside(mx, my, this.toolbarX(2), this.toolbarY, this.areaX + this.areaW - this.toolbarX(2), BAR_HEIGHT)) {
            return false;
        }

        if (inside(mx, my, this.toolbarX(0), this.toolbarY, TOOLBAR_BUTTON_WIDTH, BAR_HEIGHT)) {
            if (!this.hasChanges) {
                this.click();
                this.onClose();
            }

            return true;
        }

        if (inside(mx, my, this.toolbarX(1), this.toolbarY, TOOLBAR_BUTTON_WIDTH, BAR_HEIGHT)) {
            if (this.hasChanges) {
                this.click();
                ConfigManager.CONFIG.applyAllOptions();
                this.layout();
            }

            return true;
        }

        if (this.hasChanges && inside(mx, my, this.toolbarX(2), this.toolbarY, TOOLBAR_BUTTON_WIDTH, BAR_HEIGHT)) {
            this.click();
            ConfigManager.CONFIG.resetAllOptionsFromBindings();
            this.layout();
            return true;
        }

        return false;
    }

    private boolean clickRail(double mx, double my) {
        int width = this.railTabWidth();

        if (this.railScrollable && mx >= this.areaX + width) {
            this.draggingRailBar = true;
            this.dragAnchor = my;
            this.dragStartScroll = this.railScroll;
            return true;
        }

        for (RailEntry entry : this.railEntries) {
            int y = this.areaY + entry.y() - this.railScroll;

            if (!inside(mx, my, this.areaX, y, width, entry.height())) {
                continue;
            }

            this.click();

            if (entry.page() == null) {
                if (!this.collapsedMods.remove(entry.mod())) {
                    this.collapsedMods.add(entry.mod());
                }

                this.layout();
            } else if (entry.page() instanceof ExternalPage external) {
                external.currentScreenConsumer().accept(this);
            } else if (entry.page() != this.selectedPage) {
                this.selectedMod = entry.mod();
                this.selectedPage = entry.page();
                this.pageScroll = 0;
                this.layout();
            }

            return true;
        }

        return false;
    }

    private boolean clickPage(double mx, double my, int button, int modifiers) {
        if (this.pageScrollable && mx >= this.pageX + this.pageViewportW) {
            if (button == 0) {
                this.draggingPageBar = true;
                this.dragAnchor = my;
                this.dragStartScroll = this.pageScroll;
            }

            return true;
        }

        for (PageRow row : this.pageRows) {
            int y = this.areaY + row.y() - this.pageScroll;

            if (!inside(mx, my, this.pageX, y, this.pageViewportW, ROW_HEIGHT)) {
                continue;
            }

            if (row.option() == null) {
                if (button == 0 && !this.isSearching()) {
                    this.click();

                    if (!this.collapsedGroups.remove(row.group())) {
                        this.collapsedGroups.add(row.group());
                    }

                    this.layout();
                }

                return true;
            }

            return this.clickOption(row.option(), mx, y, button, modifiers);
        }

        return false;
    }

    private boolean clickOption(Option option, double mx, int y, int button, int modifiers) {
        if (button == 0 && option instanceof StatefulOption<?> stateful) {
            int x = this.pageX + this.pageViewportW;

            if (stateful.hasChanged()) {
                x -= ROW_HEIGHT;

                if (mx >= x) {
                    this.click();
                    undo(stateful);
                    this.layout();
                    return true;
                }
            }

            if (canReset(stateful)) {
                x -= ROW_HEIGHT;

                if (mx >= x) {
                    this.click();
                    stateful.resetToDefault();
                    this.layout();
                    return true;
                }
            }
        }

        if (!option.isEnabled() || this.controlHidden(option) || mx >= this.controlLimitX(option)) {
            return true;
        }

        boolean reverse = button == 1 || (modifiers & InputConstants.MOD_SHIFT) != 0;

        if (option instanceof BooleanOption bool && button == 0) {
            this.click();
            bool.modifyValue(!bool.getValidatedValue());
        } else if (option instanceof EnumOption<?> enumOption) {
            this.click();
            cycle(enumOption, reverse);
        } else if (option instanceof IntegerOption integer && button == 0) {
            int sliderX = this.controlLimitX(option) - CONTROL_PADDING - SLIDER_WIDTH;

            if (mx >= sliderX - THUMB_WIDTH && mx <= sliderX + SLIDER_WIDTH + THUMB_WIDTH) {
                this.draggedSlider = integer;
                this.dragAnchor = sliderX;
                this.setSlider(integer, mx);
            }
        } else if (option instanceof ExternalButtonOption external && button == 0) {
            this.click();
            external.getCurrentScreenConsumer().accept(this);
        }

        return true;
    }

    private static <V> void undo(StatefulOption<V> option) {
        option.modifyValue(option.getAppliedValue());
    }

    private static <E extends Enum<E>> void cycle(EnumOption<E> option, boolean reverse) {
        E[] values = option.getEnumClass().getEnumConstants();
        int index = option.getValidatedValue().ordinal();

        for (int i = 1; i <= values.length; i++) {
            int next = Math.floorMod(index + (reverse ? -i : i), values.length);

            if (option.isValueAllowed(values[next])) {
                option.modifyValue(values[next]);
                return;
            }
        }
    }

    private void setSlider(IntegerOption option, double mx) {
        SteppedValidator validator = option.getSteppedValidator();
        double position = clampUnit((mx - this.dragAnchor) / SLIDER_WIDTH);
        int steps = (int) Math.round(position * (validator.max() - validator.min()) / Math.max(1, validator.step()));
        int value = clamp(validator.min() + steps * validator.step(), validator.min(), validator.max());

        if (value != option.getValidatedValue()) {
            option.modifyValue(value);
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (this.draggedSlider != null) {
            this.setSlider(this.draggedSlider, event.x());
            return true;
        }

        if (this.draggingPageBar) {
            this.pageScroll = this.scrollFromDrag(event.y(), this.pageContentHeight);
            this.pageScroll = clamp(this.pageScroll, 0, Math.max(0, this.pageContentHeight - this.areaH));
            return true;
        }

        if (this.draggingRailBar) {
            this.railScroll = this.scrollFromDrag(event.y(), this.railContentHeight);
            this.railScroll = clamp(this.railScroll, 0, Math.max(0, this.railContentHeight - this.areaH));
            return true;
        }

        return false;
    }

    private int scrollFromDrag(double mouseY, int content) {
        int track = this.areaH - 4;
        int thumb = Math.max(4, track * this.areaH / Math.max(1, content));
        int movable = Math.max(1, track - thumb);

        return this.dragStartScroll + (int) ((mouseY - this.dragAnchor) * (content - this.areaH) / movable);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        boolean handled = this.draggedSlider != null || this.draggingPageBar || this.draggingRailBar;

        if (this.draggedSlider != null) {
            this.click();
        }

        this.draggedSlider = null;
        this.draggingPageBar = false;
        this.draggingRailBar = false;

        return handled;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int amount = (int) Math.round(scrollY * SCROLL_STEP * 3);

        if (inside(mouseX, mouseY, this.areaX, this.areaY, this.railW, this.areaH)) {
            this.railScroll = clamp(this.railScroll - amount, 0, Math.max(0, this.railContentHeight - this.areaH));
            return true;
        }

        if (inside(mouseX, mouseY, this.pageX, this.areaY, this.areaW - this.railW, this.areaH)) {
            this.pageScroll = clamp(this.pageScroll - amount, 0, Math.max(0, this.pageContentHeight - this.areaH));
            return true;
        }

        return false;
    }

    private void focusSearch(boolean focused) {
        if (focused && !this.searchFocused) {
            this.cursorEpoch = System.currentTimeMillis();
        }

        this.searchFocused = focused;
    }

    private void placeCursor(double mx) {
        int relative = (int) mx - this.searchX - 6;
        String visible = this.font.trim(this.query.substring(this.textScroll), this.searchInnerWidth());
        this.cursor = this.textScroll + this.font.trim(visible, Math.max(0, relative)).length();
        this.cursorEpoch = System.currentTimeMillis();
    }

    private void setQuery(String query) {
        this.query = query;
        this.cursor = clamp(this.cursor, 0, query.length());
        this.matches.clear();

        if (!query.isBlank()) {
            List<? extends TextSource> results = this.searchSession.getSearchResults(query.strip());

            for (int i = 0; i < results.size(); i++) {
                TextSource source = results.get(i);
                source.setResultIndex(i);

                if (source instanceof Option.OptionNameSource name) {
                    this.matches.putIfAbsent(name.getOption(), i);
                }
            }
        }

        this.pageScroll = 0;
        this.railScroll = 0;
        this.layout();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.searchFocused) {
            return this.searchKey(event);
        }

        if (event.isEscape()) {
            if (!this.hasChanges) {
                this.onClose();
            }

            return true;
        }

        if (event.key() == InputConstants.KEY_P && event.hasShiftDown()) {
            Minecraft.getInstance().openScreen(new VideoOptionsScreen(this.prevScreen, Minecraft.getInstance().options));
            return true;
        }

        if (event.key() == InputConstants.KEY_T || (event.key() == InputConstants.KEY_F && event.hasControlDown())) {
            this.focusSearch(true);
            this.cursor = this.query.length();
            return true;
        }

        return false;
    }

    private boolean searchKey(KeyEvent event) {
        int key = event.key();
        this.cursorEpoch = System.currentTimeMillis();

        if (event.isEscape() || event.isConfirmation()) {
            this.focusSearch(false);
            return true;
        }

        if (key == InputConstants.KEY_BACKSPACE) {
            if (this.cursor > 0) {
                int start = event.hasControlDown() ? this.wordStart(this.cursor) : this.cursor - 1;
                String next = this.query.substring(0, start) + this.query.substring(this.cursor);
                this.cursor = start;
                this.setQuery(next);
            }

            return true;
        }

        if (key == InputConstants.KEY_DELETE) {
            if (this.cursor < this.query.length()) {
                this.setQuery(this.query.substring(0, this.cursor) + this.query.substring(this.cursor + 1));
            }

            return true;
        }

        if (event.isLeft()) {
            this.cursor = event.hasControlDown() ? this.wordStart(this.cursor) : Math.max(0, this.cursor - 1);
            return true;
        }

        if (event.isRight()) {
            this.cursor = event.hasControlDown() ? this.wordEnd(this.cursor) : Math.min(this.query.length(), this.cursor + 1);
            return true;
        }

        if (key == InputConstants.KEY_HOME) {
            this.cursor = 0;
            return true;
        }

        if (key == InputConstants.KEY_END) {
            this.cursor = this.query.length();
            return true;
        }

        if (key == InputConstants.KEY_A && event.hasControlDown()) {
            this.cursor = this.query.length();
            return true;
        }

        return true;
    }

    private int wordStart(int from) {
        int index = from;

        while (index > 0 && this.query.charAt(index - 1) == ' ') {
            index--;
        }

        while (index > 0 && this.query.charAt(index - 1) != ' ') {
            index--;
        }

        return index;
    }

    private int wordEnd(int from) {
        int index = from;
        int length = this.query.length();

        while (index < length && this.query.charAt(index) == ' ') {
            index++;
        }

        while (index < length && this.query.charAt(index) != ' ') {
            index++;
        }

        return index;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (!this.searchFocused || !event.isAllowedChatCharacter() || this.query.length() >= 200) {
            return false;
        }

        String text = event.codepointAsString();
        String next = this.query.substring(0, this.cursor) + text + this.query.substring(this.cursor);
        this.cursor += text.length();
        this.cursorEpoch = System.currentTimeMillis();
        this.setQuery(next);

        return true;
    }

    private void hideDonation() {
        SodiumOptions options = SodiumClientMod.options();
        options.notifications.hasClearedDonationButton = true;

        try {
            SodiumOptions.writeToDisk(options);
        } catch (IOException e) {
            SodiumClientMod.logger().error("Failed to save configuration", e);
        }

        this.layout();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return !this.hasChanges;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().openScreen(this.prevScreen);
    }
}
