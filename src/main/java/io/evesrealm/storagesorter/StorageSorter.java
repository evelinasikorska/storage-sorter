package io.evesrealm.storagesorter;

import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

public final class StorageSorter implements ClientModInitializer {
    static final Recording RECORDING = new Recording();
    private PlanHistory history;
    private Sources sources;

    @Override
    public void onInitializeClient() {
        history = new PlanHistory(FabricLoader.getInstance().getConfigDir().resolve("storage_sorter/history.json"));
        sources = new Sources(history);
        RECORDING.configure(history, sources);
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.level == level && client.player == player) {
                RECORDING.interact(client, hit.getBlockPos());
            }
            return InteractionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(RECORDING::tick);
        ClientTickEvents.END_CLIENT_TICK.register(sources::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            RECORDING.reset();
            sources.clear();
        });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            RECORDING.screenOpened(client, screen);
            if (screen instanceof PauseScreen pause && pause.showsPauseMenu() && client.level != null) {
                addPauseButtons(client, pause, width, height);
            }
        });
    }

    public static void onContainerSynchronized(Minecraft client, int menuId, int slotCount) {
        RECORDING.synchronizedMenu(client, menuId, slotCount);
    }

    public static void drawSelectedSlots(AbstractContainerScreen<?> screen, GuiGraphicsExtractor graphics, int left, int top) {
        RECORDING.visitHighlightedSlots(Minecraft.getInstance(), screen, slot -> {
            int x = left + slot.x;
            int y = top + slot.y;
            graphics.outline(x, y, 16, 16, 0xff102c28);
            graphics.outline(x - 1, y - 1, 18, 18, 0xff77f5d8);
        });
    }

    private void addPauseButtons(Minecraft client, PauseScreen screen, int width, int height) {
        List<AbstractWidget> widgets = Screens.getWidgets(screen);
        boolean recording = RECORDING.isActive();
        boolean hasResult = !history.scans().isEmpty() && !recording;
        boolean canClear = sources.isSelected() && !recording;
        int panelWidth = canClear ? 300 : hasResult ? 210 : 180;
        int centerX = (width - panelWidth) / 2;
        int x = centerX;
        int bottom = widgets.stream()
            .filter(widget -> widget.visible && widget.getX() < centerX + panelWidth
                && widget.getX() + widget.getWidth() > centerX && widget.getY() < height - 24)
            .mapToInt(widget -> widget.getY() + widget.getHeight())
            .max().orElse(height / 2);
        int y = Math.min(bottom + 6, height - 24);
        if (!available(widgets, x, y, panelWidth)) {
            // A different pause-menu mod may occupy the area below the vanilla buttons.
            for (int next = height - 24; next >= 32; next--) {
                if (available(widgets, x, next, panelWidth)) {
                    y = next;
                    break;
                }
            }
        }
        if (!available(widgets, x, y, panelWidth) && !hasResult && width >= 370) {
            x = width - 184;
            y = 6;
        }
        int actionWidth = hasResult ? 122 : panelWidth;
        Component label = recording
            ? message("stop", RECORDING.containerCount())
            : message("start");
        widgets.add(Button.builder(label, button -> {
            if (RECORDING.isActive()) {
                PlanHistory.Scan scan = RECORDING.finish(client);
                history.add(scan);
                client.gui.setScreen(new PlanScreen(scan, history, sources, null));
            } else {
                sources.clear();
                RECORDING.start();
                client.gui.setScreen(null);
            }
        }).bounds(x, y, actionWidth, 20).build());
        if (hasResult) {
            widgets.add(Button.builder(message("history"), button -> client.gui.setScreen(new HistoryScreen(history, sources)))
                .bounds(x + actionWidth + 4, y, 84, 20).build());
        }
        if (canClear) {
            widgets.add(Button.builder(message("sources.clear"), button -> {
                sources.clear();
                client.gui.setScreen(new PauseScreen(true));
            }).bounds(x + 214, y, 86, 20).build());
        }
    }

    private static boolean available(List<AbstractWidget> widgets, int x, int y, int width) {
        return widgets.stream().noneMatch(widget -> widget.visible && x < widget.getX() + widget.getWidth()
            && x + width > widget.getX() && y < widget.getY() + widget.getHeight() && y + 20 > widget.getY());
    }

    static Component message(String key, Object... args) {
        return Component.translatable("storage_sorter." + key, args);
    }
}
