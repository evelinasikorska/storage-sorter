package io.evesrealm.storagesorter;

import static io.evesrealm.storagesorter.StorageSorter.message;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

final class SourcesScreen extends Screen {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM  HH:mm")
        .withZone(ZoneId.systemDefault());
    private final PlanScreen parent;
    private final PlanHistory.Scan scan;
    private final Sources sources;
    private final SortingPlan.Entry item;
    private List<Sources.Location> locations = List.of();
    private int left;
    private int top;
    private int right;
    private int bottom;
    private int offset;
    private int visibleRows;

    SourcesScreen(PlanScreen parent, PlanHistory.Scan scan, Sources sources, SortingPlan.Entry item) {
        super(message("sources.title"));
        this.parent = parent;
        this.scan = scan;
        this.sources = sources;
        this.item = item;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(520, width - 16);
        int panelHeight = Math.min(360, height - 16);
        left = (width - panelWidth) / 2;
        right = left + panelWidth;
        top = (height - panelHeight) / 2;
        bottom = top + panelHeight;
        locations = sources.forItem(scan, item.id().toString()).stream()
            .sorted(Comparator.comparing(Sources.Location::dimension).thenComparingLong(Sources.Location::first))
            .toList();
        visibleRows = Math.max(1, (panelHeight - 106) / 29);
        offset = Math.min(offset, maxOffset());
        Button mark = addRenderableWidget(Button.builder(message("sources.mark"), button -> {
            sources.select(scan, item.id().toString());
            minecraft.gui.setScreen(null);
        }).bounds(left + 12, bottom - 29, 134, 20).build());
        mark.active = !locations.isEmpty();
        addRenderableWidget(Button.builder(message("done"), button -> onClose())
            .bounds(right - 84, bottom - 29, 72, 20).build());
        if (maxOffset() > 0) {
            Button up = addRenderableWidget(Button.builder(Component.literal("↑"), button -> scroll(-visibleRows))
                .bounds(left + 152, bottom - 29, 22, 20).build());
            Button down = addRenderableWidget(Button.builder(Component.literal("↓"), button -> scroll(visibleRows))
                .bounds(left + 177, bottom - 29, 22, 20).build());
            up.active = offset > 0;
            down.active = offset < maxOffset();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(left, top, right, bottom, 0xff171e26);
        graphics.outline(left, top, right - left, bottom - top, 0xff344453);
        text(graphics, getTitle(), left + 12, top + 10, 0xfff3f8ff);
        text(graphics, item.name(), left + 12, top + 26, 0xff8ee9cf);
        text(graphics, message(locations.isEmpty() ? "sources.empty" : "sources.snapshot"), left + 12, top + 42, 0xffb1bfcb);
        int y = top + 59;
        for (int i = offset; i < locations.size() && i < offset + visibleRows; i++) {
            Sources.Location location = locations.get(i);
            BlockPos pos = BlockPos.of(location.first());
            graphics.fill(left + 10, y, right - 10, y + 26, 0xff202a34);
            text(graphics, Component.literal(pos.getX() + " " + pos.getY() + " " + pos.getZ()
                + "  ·  ×" + location.count(item.id().toString())), left + 16, y + 4, 0xfff3f8ff);
            text(graphics, Component.literal(location.dimension() + "  ·  "
                + TIME.format(Instant.ofEpochMilli(location.checkedAt()))), left + 16, y + 15, 0xffb1bfcb);
            y += 29;
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    private void text(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        graphics.text(font, font.plainSubstrByWidth(text.getString(), right - x - 12), x, y, color, false);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical == 0 || maxOffset() == 0) {
            return super.mouseScrolled(x, y, horizontal, vertical);
        }
        scroll(vertical < 0 ? 1 : -1);
        return true;
    }

    private void scroll(int amount) {
        offset = Math.max(0, Math.min(maxOffset(), offset + amount));
        rebuildWidgets();
    }

    private int maxOffset() {
        return Math.max(0, locations.size() - visibleRows);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
