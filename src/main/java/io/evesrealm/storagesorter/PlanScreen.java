package io.evesrealm.storagesorter;

import static io.evesrealm.storagesorter.StorageSorter.message;

import com.mojang.blaze3d.platform.InputConstants;
import java.text.NumberFormat;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class PlanScreen extends Screen {
    private static final int PANEL = 0xff171e26;
    private static final int SURFACE = 0xff202a34;
    private static final int BORDER = 0xff344453;
    private static final int TEXT = 0xfff3f8ff;
    private static final int MUTED = 0xffb1bfcb;
    private static final int ACCENT = 0xff8ee9cf;
    private static final int ROW_HEIGHT = 25;
    private static final int CATEGORY_HEIGHT = 22;
    private static final int HEADER_HEIGHT = 79;
    private static final int CATEGORY_TOP = HEADER_HEIGHT + 10;
    private static final int FOOTER_HEIGHT = 31;
    private final PlanHistory.Scan scan;
    private final PlanHistory history;
    private final Sources sources;
    private final Screen parent;
    private SortingPlan plan;
    private ChestSpace totalSpace;
    private final NumberFormat numbers = NumberFormat.getIntegerInstance();
    private int selected;
    private int groupOffset;
    private int itemOffset;
    private int left;
    private int right;
    private int top;
    private int bottom;
    private int divider;
    private int visibleGroups;
    private int visibleItems;
    private boolean compact;
    private Button itemsUp;
    private Button itemsDown;

    PlanScreen(PlanHistory.Scan scan, PlanHistory history, Sources sources, Screen parent) {
        super(message("title"));
        this.scan = scan;
        this.history = history;
        this.sources = sources;
        this.parent = parent;
        updatePlan();
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(width - 16, 780);
        int panelHeight = Math.min(height - 16, 470);
        left = (width - panelWidth) / 2;
        right = left + panelWidth;
        top = (height - panelHeight) / 2;
        bottom = top + panelHeight;
        compact = panelWidth < 440;
        divider = left + Math.min(216, panelWidth / 3);
        visibleGroups = Math.max(1, (bottom - top - CATEGORY_TOP - FOOTER_HEIGHT) / CATEGORY_HEIGHT);
        visibleItems = Math.max(1, (bottom - top - itemTop() - FOOTER_HEIGHT + 3) / ROW_HEIGHT);
        groupOffset = clamp(groupOffset, maxGroupOffset());
        itemOffset = clamp(itemOffset, maxItemOffset());
        addRenderableWidget(Button.builder(message("done"), button -> onClose())
            .bounds(right - 94, top + 10, 82, 20).build());
        if (plan.groups().isEmpty()) {
            return;
        }
        int toggleWidth = 120;
        addRenderableWidget(Button.builder(message(history.combineFamilies() ? "families.on" : "families.off"), button -> {
            history.toggleFamilies();
            updatePlan();
            selected = 0;
            groupOffset = 0;
            itemOffset = 0;
            rebuildWidgets();
        }).bounds(right - toggleWidth - 12, top + 54, toggleWidth, 20)
            .tooltip(Tooltip.create(message("families.tooltip"))).build());
        if (history.combineFamilies() && sources.available(minecraft, scan)) {
            Set<String> items = plan.groups().get(selected).entries().stream()
                .map(entry -> entry.id().toString()).collect(Collectors.toUnmodifiableSet());
            Button highlight = addRenderableWidget(Button.builder(message("sources.mark_group"), button -> {
                sources.select(scan, items);
                minecraft.gui.setScreen(null);
            }).bounds(left + 12, top + 54, 122, 20)
                .tooltip(Tooltip.create(message("sources.mark_group.tooltip"))).build());
            highlight.active = !sources.forItems(scan, items).isEmpty();
        }
        if (compact) {
            Button previous = addRenderableWidget(Button.builder(Component.literal("‹"), button -> select(selected - 1))
                .bounds(left + 10, top + CATEGORY_TOP - 3, 24, 20).tooltip(Tooltip.create(message("group.previous"))).build());
            Button next = addRenderableWidget(Button.builder(Component.literal("›"), button -> select(selected + 1))
                .bounds(right - 34, top + CATEGORY_TOP - 3, 24, 20).tooltip(Tooltip.create(message("group.next"))).build());
            previous.active = selected > 0;
            next.active = selected + 1 < plan.groups().size();
        } else {
            addCategoryButtons();
        }
        int detailLeft = detailLeft();
        itemsUp = null;
        itemsDown = null;
        if (maxItemOffset() > 0) {
            itemsUp = addRenderableWidget(Button.builder(Component.literal("↑"), button -> scrollItems(-visibleItems))
                .bounds(detailLeft + 10, bottom - 27, 25, 18).tooltip(Tooltip.create(message("items.up"))).build());
            itemsDown = addRenderableWidget(Button.builder(Component.literal("↓"), button -> scrollItems(visibleItems))
                .bounds(detailLeft + 39, bottom - 27, 25, 18).tooltip(Tooltip.create(message("items.down"))).build());
            refreshItemButtons();
        }
    }

    private void addCategoryButtons() {
        int groupWidth = divider - left - 14;
        for (int row = 0; row < visibleGroups && row + groupOffset < plan.groups().size(); row++) {
            int index = row + groupOffset;
            SortingPlan.Group group = plan.groups().get(index);
            Component fullName = group.name();
            Button button = Button.builder(shorten(fullName, groupWidth - 12), ignored -> select(index))
                .bounds(left + 7, top + CATEGORY_TOP + row * CATEGORY_HEIGHT, groupWidth, 20).build();
            button.setTooltip(Tooltip.create(message("group.tooltip", fullName, number(group.slots()))));
            button.active = index != selected;
            addRenderableWidget(button);
        }
        if (maxGroupOffset() > 0) {
            Button up = addRenderableWidget(Button.builder(Component.literal("↑"), button -> scrollGroups(-visibleGroups))
                .bounds(left + 7, bottom - 27, 25, 18).tooltip(Tooltip.create(message("group.previous"))).build());
            Button down = addRenderableWidget(Button.builder(Component.literal("↓"), button -> scrollGroups(visibleGroups))
                .bounds(left + 36, bottom - 27, 25, 18).tooltip(Tooltip.create(message("group.next"))).build());
            up.active = groupOffset > 0;
            down.active = groupOffset < maxGroupOffset();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(left, top, right, bottom, PANEL);
        graphics.outline(left, top, right - left, bottom - top, BORDER);
        graphics.text(font, shorten(getTitle(), right - left - 124), left + 12, top + 11, TEXT, false);
        graphics.text(font, shorten(message("summary", plan.containers(), plan.groups().size()), right - left - 124),
            left + 12, top + 26, MUTED, false);
        graphics.fill(left + 1, top + HEADER_HEIGHT - 1, right - 1, top + HEADER_HEIGHT, BORDER);
        if (plan.groups().isEmpty()) {
            Component empty = message(plan.containers() == 0 ? "empty.recording" : "empty.contents");
            graphics.textWithWordWrap(font, empty, left + 16, top + CATEGORY_TOP, right - left - 32, MUTED);
        } else {
            graphics.text(font, shorten(chestCount("chests.total", totalSpace), right - left - 24),
                left + 12, top + 41, ACCENT, false);
            drawPlan(graphics, mouseX, mouseY);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private void drawPlan(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        SortingPlan.Group group = plan.groups().get(selected);
        int start = detailLeft();
        int titleY = top + CATEGORY_TOP + 2;
        if (compact) {
            Component heading = shorten(group.name(), right - left - 88);
            graphics.centeredText(font, heading, (left + right) / 2, titleY, group.bulk() ? ACCENT : TEXT);
        } else {
            graphics.fill(divider, top + HEADER_HEIGHT, divider + 1, bottom - 1, BORDER);
            graphics.text(font, shorten(group.name(), right - start - 20), start + 10, titleY,
                group.bulk() ? ACCENT : TEXT, false);
            if (selected >= groupOffset && selected < groupOffset + visibleGroups) {
                int y = top + CATEGORY_TOP + (selected - groupOffset) * CATEGORY_HEIGHT;
                graphics.fill(left + 3, y + 2, left + 5, y + 18, ACCENT);
            }
        }
        int chestsY = top + HEADER_HEIGHT + (compact ? 31 : 27);
        Component chests = chestCount("chests.group", ChestSpace.forSlots(group.slots()));
        graphics.text(font, shorten(chests, right - start - 20), start + 10, chestsY, ACCENT, false);
        int countY = chestsY + 12;
        Component counts = message("slots", number(group.slots()), group.entries().size());
        graphics.text(font, shorten(counts, right - start - 20), start + 10, countY, MUTED, false);
        List<SortingPlan.Entry> entries = group.entries();
        boolean hasSources = sources.available(minecraft, scan);
        int y = top + itemTop();
        graphics.enableScissor(start + 4, y, right - 5, Math.max(y, bottom - FOOTER_HEIGHT));
        for (int index = itemOffset; index < entries.size() && index < itemOffset + visibleItems; index++) {
            SortingPlan.Entry entry = entries.get(index);
            boolean hovered = mouseX >= start + 7 && mouseX < right - 8 && mouseY >= y && mouseY < y + 22;
            graphics.fill(start + 7, y, right - 8, y + 22, hovered ? BORDER : SURFACE);
            graphics.item(entry.icon(), start + 11, y + 3);
            String count = "×" + number(entry.count());
            int countX = right - 15 - font.width(count);
            graphics.text(font, count, countX, y + 7, ACCENT, false);
            graphics.text(font, shorten(entry.name(), countX - start - 37), start + 32, y + 7,
                hovered && hasSources ? ACCENT : TEXT, false);
            if (hovered) {
                Component slots = message("entry.slots", number(entry.slots()));
                List<Component> tooltip = hasSources
                    ? List.of(entry.name(), slots, message("sources.pick"))
                    : List.of(entry.name(), slots);
                graphics.setTooltipForNextFrame(font, tooltip, java.util.Optional.empty(), mouseX, mouseY);
            }
            y += ROW_HEIGHT;
        }
        graphics.disableScissor();
        if (maxItemOffset() > 0) {
            String range = number(itemOffset + 1) + "–" + number(Math.min(entries.size(), itemOffset + visibleItems))
                + " / " + number(entries.size());
            graphics.text(font, range, right - 12 - font.width(range), bottom - 21, MUTED, false);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double y = event.y() - top - itemTop();
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && !plan.groups().isEmpty()
            && sources.available(minecraft, scan) && event.x() >= detailLeft() + 7 && event.x() < right - 8
            && y >= 0 && event.y() < bottom - FOOTER_HEIGHT && y % ROW_HEIGHT < 22) {
            int row = (int) y / ROW_HEIGHT;
            List<SortingPlan.Entry> entries = plan.groups().get(selected).entries();
            if (row < visibleItems && itemOffset + row < entries.size()) {
                minecraft.gui.setScreen(new SourcesScreen(this, scan, sources, entries.get(itemOffset + row)));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (plan.groups().isEmpty() || vertical == 0 || x < left || x >= right || y < top + HEADER_HEIGHT || y >= bottom) {
            return super.mouseScrolled(x, y, horizontal, vertical);
        }
        int step = vertical > 0 ? -1 : 1;
        if (!compact && x < divider) {
            scrollGroups(step);
        } else {
            scrollItems(step * 2);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!plan.groups().isEmpty()) {
            switch (event.key()) {
                case InputConstants.KEY_LEFT -> { select(selected - 1); return true; }
                case InputConstants.KEY_RIGHT -> { select(selected + 1); return true; }
                case InputConstants.KEY_PAGEUP -> { scrollItems(-visibleItems); return true; }
                case InputConstants.KEY_PAGEDOWN -> { scrollItems(visibleItems); return true; }
                default -> { }
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent == null ? new PauseScreen(true) : parent);
    }

    private void updatePlan() {
        plan = SortingPlan.build(scan, history.combineFamilies());
        totalSpace = plan.chestSpace();
    }

    private void select(int index) {
        if (index >= 0 && index < plan.groups().size() && selected != index) {
            selected = index;
            itemOffset = 0;
            groupOffset = Math.min(index, Math.max(groupOffset, index - visibleGroups + 1));
            rebuildWidgets();
        }
    }

    private void scrollGroups(int amount) {
        int next = clamp(groupOffset + amount, maxGroupOffset());
        if (next != groupOffset) {
            groupOffset = next;
            rebuildWidgets();
        }
    }

    private void scrollItems(int amount) {
        itemOffset = clamp(itemOffset + amount, maxItemOffset());
        refreshItemButtons();
    }

    private void refreshItemButtons() {
        if (itemsUp != null) {
            itemsUp.active = itemOffset > 0;
            itemsDown.active = itemOffset < maxItemOffset();
        }
    }

    private int detailLeft() {
        return compact ? left : divider;
    }

    private int itemTop() {
        return HEADER_HEIGHT + (compact ? 56 : 52);
    }

    private Component chestCount(String key, ChestSpace space) {
        return message(key, number(space.doubles() + space.singles()), number(space.doubles()), number(space.singles()));
    }

    private int maxGroupOffset() {
        return Math.max(0, plan.groups().size() - visibleGroups);
    }

    private int maxItemOffset() {
        return plan.groups().isEmpty() ? 0 : Math.max(0, plan.groups().get(selected).entries().size() - visibleItems);
    }

    private static int clamp(int value, int max) {
        return Math.max(0, Math.min(value, max));
    }

    private Component shorten(Component text, int available) {
        if (font.width(text) <= available) {
            return text;
        }
        return Component.literal(font.plainSubstrByWidth(text.getString(), Math.max(0, available - font.width("…"))) + "…");
    }

    private String number(long value) {
        return numbers.format(value);
    }
}
