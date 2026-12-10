package io.evesrealm.storagesorter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CopperChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

final class Recording {
    private static final int OPEN_TIMEOUT_TICKS = 20;

    private record Key(ResourceKey<Level> dimension, BlockPos first, BlockPos second) {
        boolean overlaps(Key other) {
            return dimension.equals(other.dimension) && (first.equals(other.first) || first.equals(other.second)
                || second != null && (second.equals(other.first) || second.equals(other.second)));
        }
    }

    private record Target(ClientLevel level, Key key, Block block, BlockPos clicked, int slots, String title) {}

    private static final class OpenContainer {
        final AbstractContainerScreen<?> screen;
        final Target target;
        boolean synchronizedSlots;

        OpenContainer(AbstractContainerScreen<?> screen, Target target) {
            this.screen = screen;
            this.target = target;
        }
    }

    private final Map<Key, List<ItemStack>> snapshots = new LinkedHashMap<>();
    private final Map<Key, Sources.Location> locations = new LinkedHashMap<>();
    private PlanHistory history;
    private Sources sources;
    private boolean active;
    private int remainingTicks;
    private Target pending;
    private OpenContainer open;

    void start() {
        reset();
        active = true;
    }

    void configure(PlanHistory history, Sources sources) {
        this.history = history;
        this.sources = sources;
    }

    void reset() {
        active = false;
        snapshots.clear();
        locations.clear();
        pending = null;
        open = null;
        remainingTicks = 0;
    }

    boolean isActive() {
        return active;
    }

    int containerCount() {
        return snapshots.size();
    }

    PlanHistory.Scan finish(Minecraft client) {
        PlanHistory.Scan result = new PlanHistory.Scan(System.currentTimeMillis(), snapshots.size(),
            SortingPlan.summarize(snapshots.values(), client.level), Sources.world(client), List.copyOf(locations.values()));
        reset();
        return result;
    }

    void interact(Minecraft client, BlockPos position) {
        pending = null;
        if (client.gui.screen() != null || client.player.isSpectator() || client.level == null) {
            return;
        }
        if (!active && !history.knows(Sources.world(client), client.level.dimension().identifier().toString(), position.asLong())) {
            return;
        }
        pending = identify(client.level, position);
        remainingTicks = OPEN_TIMEOUT_TICKS;
    }

    void tick(Minecraft client) {
        if (pending != null && (--remainingTicks <= 0 || pending.level != client.level)) {
            pending = null;
        }
        if (open != null && open.screen != client.gui.screen()) {
            screenClosed(open.screen);
        }
    }

    void screenOpened(Minecraft client, Screen screen) {
        if (open != null && open.screen == screen) {
            return;
        }
        Target target = pending;
        pending = null;
        if (!(screen instanceof AbstractContainerScreen<?> container) || target == null
            || target.level != client.level || !target.equals(identify(target.level, target.clicked))
            || !matches(container, target)) {
            return;
        }
        open = new OpenContainer(container, target);
        ScreenEvents.remove(screen).register(this::screenClosed);
    }

    void synchronizedMenu(Minecraft client, int menuId, int slotCount) {
        if (open != null && client.gui.screen() == open.screen && client.level == open.target.level) {
            AbstractContainerMenu menu = open.screen.getMenu();
            if (menu.containerId == menuId && menu.slots.size() == slotCount) {
                open.synchronizedSlots = true;
            }
        }
    }

    void visitHighlightedSlots(Minecraft client, AbstractContainerScreen<?> screen, Consumer<Slot> visit) {
        if (open == null || open.screen != screen || !open.synchronizedSlots || open.target.level != client.level) {
            return;
        }
        Target target = open.target;
        Set<String> items = sources.itemsForOpenContainer(client, target.key.dimension.identifier().toString(),
            target.clicked.asLong());
        if (items.isEmpty()) {
            return;
        }
        AbstractContainerMenu menu = screen.getMenu();
        for (int index = 0; index < target.slots; index++) {
            var slot = menu.getSlot(index);
            if (slot.isActive() && slot.hasItem()
                && items.contains(BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()).toString())) {
                visit.accept(slot);
            }
        }
    }

    private void screenClosed(Screen screen) {
        if (open == null || open.screen != screen) {
            return;
        }
        OpenContainer previous = open;
        open = null;
        Minecraft client = Minecraft.getInstance();
        if (!previous.synchronizedSlots || client.level != previous.target.level) {
            return;
        }
        List<ItemStack> stacks = new ArrayList<>();
        Map<String, Long> items = new LinkedHashMap<>();
        AbstractContainerMenu menu = previous.screen.getMenu();
        for (int slot = 0; slot < previous.target.slots; slot++) {
            ItemStack stack = menu.getSlot(slot).getItem();
            if (!stack.isEmpty()) {
                items.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), (long) stack.getCount(), Long::sum);
                if (active) {
                    stacks.add(stack.copy());
                }
            }
        }
        Key key = previous.target.key;
        Sources.Location location = new Sources.Location(key.dimension.identifier().toString(), key.first.asLong(),
            key.second == null ? null : key.second.asLong(),
            BuiltInRegistries.BLOCK.getKey(previous.target.block).toString(), System.currentTimeMillis(), Map.copyOf(items));
        if (active) {
            snapshots.keySet().removeIf(existing -> !existing.equals(key) && existing.overlaps(key));
            locations.keySet().removeIf(existing -> !existing.equals(key) && existing.overlaps(key));
            snapshots.put(key, List.copyOf(stacks));
            locations.put(key, location);
        }
        history.refresh(Sources.world(client), location);
    }

    private static boolean matches(AbstractContainerScreen<?> screen, Target target) {
        if (!(screen.getTitle().getContents() instanceof TranslatableContents title)
            || !title.getKey().equals(target.title)) {
            return false;
        }
        AbstractContainerMenu menu = screen.getMenu();
        if (menu.slots.size() != target.slots + 36) {
            return false;
        }
        return target.block instanceof ShulkerBoxBlock
            ? screen instanceof ShulkerBoxScreen && menu instanceof ShulkerBoxMenu
            : screen instanceof ContainerScreen && menu instanceof ChestMenu chest
                && chest.getRowCount() * 9 == target.slots;
    }

    private static Target identify(ClientLevel level, BlockPos clicked) {
        BlockState state = level.getBlockState(clicked);
        Block block = state.getBlock();
        BlockPos first = clicked.immutable();
        BlockPos second = null;
        int slots = 27;
        String title;
        if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST || block instanceof CopperChestBlock) {
            title = "container.chest";
            ChestType type = state.getValue(ChestBlock.TYPE);
            if (type != ChestType.SINGLE) {
                BlockPos partner = ChestBlock.getConnectedBlockPos(clicked, state);
                BlockState other = level.getBlockState(partner);
                if (other.getBlock() != block || other.getValue(ChestBlock.TYPE) == ChestType.SINGLE
                    || other.getValue(ChestBlock.TYPE) == type
                    || other.getValue(ChestBlock.FACING) != state.getValue(ChestBlock.FACING)
                    || !ChestBlock.getConnectedBlockPos(partner, other).equals(clicked)) {
                    return null;
                }
                if (first.compareTo(partner) > 0) {
                    second = first;
                    first = partner;
                } else {
                    second = partner;
                }
                title = "container.chestDouble";
                slots = 54;
            }
        } else if (block == Blocks.BARREL) {
            title = "container.barrel";
        } else if (block instanceof ShulkerBoxBlock) {
            title = "container.shulkerBox";
        } else {
            return null;
        }
        return new Target(level, new Key(level.dimension(), first, second), block, clicked.immutable(), slots, title);
    }
}
