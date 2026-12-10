package io.evesrealm.storagesorter;

import static io.evesrealm.storagesorter.StorageSorter.message;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;

final class HistoryScreen extends Screen {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy  HH:mm:ss")
        .withZone(ZoneId.systemDefault());
    private final PlanHistory history;
    private final Sources sources;
    private int left;
    private int top;
    private int panelWidth;

    HistoryScreen(PlanHistory history, Sources sources) {
        super(message("history.title"));
        this.history = history;
        this.sources = sources;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(width - 24, 360);
        left = (width - panelWidth) / 2;
        top = (height - 160) / 2;
        int y = top + 38;
        for (PlanHistory.Scan scan : history.scans()) {
            var row = message("history.row", DATE.format(Instant.ofEpochMilli(scan.timestamp())), scan.containers());
            addRenderableWidget(Button.builder(row, button -> minecraft.gui.setScreen(new PlanScreen(scan, history, sources, this)))
                .bounds(left + 12, y, panelWidth - 24, 22).build());
            y += 28;
        }
        addRenderableWidget(Button.builder(message("done"), button -> onClose())
            .bounds(left + panelWidth - 94, top + 127, 82, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(left, top, left + panelWidth, top + 160, 0xff171e26);
        graphics.outline(left, top, panelWidth, 160, 0xff344453);
        graphics.text(font, getTitle(), left + 12, top + 14, 0xfff3f8ff, false);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(new PauseScreen(true));
    }
}
