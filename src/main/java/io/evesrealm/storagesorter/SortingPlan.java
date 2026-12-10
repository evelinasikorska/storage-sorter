package io.evesrealm.storagesorter;

import static io.evesrealm.storagesorter.StorageSorter.message;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;

record SortingPlan(int containers, List<Group> groups) {
    private static final int BULK_SLOTS = 27;

    record Stock(String id, long count, long slots, Categories.Group category) {}

    record Entry(Identifier id, ItemStack icon, long count, long slots) {
        Component name() {
            return icon.isEmpty() ? Component.literal(id.toString()) : icon.getHoverName();
        }
    }

    record Group(Component name, List<Entry> entries, long slots, boolean bulk) {}

    ChestSpace chestSpace() {
        long doubles = 0;
        long singles = 0;
        for (Group group : groups) {
            ChestSpace space = ChestSpace.forSlots(group.slots());
            doubles += space.doubles();
            singles += space.singles();
        }
        return new ChestSpace(doubles, singles);
    }

    private record StackKey(ItemStack stack, int hash) {
        StackKey(ItemStack stack) {
            this(stack, ItemStack.hashItemAndComponents(stack));
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof StackKey key && ItemStack.isSameItemSameComponents(stack, key.stack);
        }
    }

    private static final class Count {
        final ItemStack icon;
        final Map<StackKey, Long> stackable = new HashMap<>();
        long total;
        long singleSlots;

        Count(ItemStack initial) {
            icon = initial.getItem().getDefaultInstance();
        }

        void add(ItemStack stack) {
            total += stack.getCount();
            if (stack.getMaxStackSize() <= 1) {
                singleSlots += stack.getCount();
            } else {
                stackable.merge(new StackKey(stack), (long) stack.getCount(), Long::sum);
            }
        }

        long slots() {
            long slots = singleSlots;
            for (Map.Entry<StackKey, Long> variant : stackable.entrySet()) {
                int limit = variant.getKey().stack.getMaxStackSize();
                slots += (variant.getValue() + limit - 1) / limit;
            }
            return slots;
        }
    }

    static List<Stock> summarize(Collection<List<ItemStack>> snapshots, ClientLevel level) {
        if (level != null && snapshots.stream().anyMatch(snapshot -> !snapshot.isEmpty())) {
            CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), false, level.registryAccess());
        }
        Map<Identifier, Count> counts = new LinkedHashMap<>();
        for (List<ItemStack> snapshot : snapshots) {
            for (ItemStack stack : snapshot) {
                Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                counts.computeIfAbsent(id, ignored -> new Count(stack)).add(stack);
            }
        }
        return counts.entrySet().stream().map(pair -> {
            Identifier id = pair.getKey();
            Count count = pair.getValue();
            return new Stock(id.toString(), count.total, count.slots(), Categories.classify(count.icon, id));
        }).toList();
    }

    static SortingPlan build(PlanHistory.Scan scan, boolean combineFamilies) {
        Map<Categories.Group, List<Entry>> standardGroups = new EnumMap<>(Categories.Group.class);
        Map<String, List<Entry>> families = new java.util.TreeMap<>();
        List<Group> bulkGroups = new ArrayList<>();
        for (Stock stock : scan.stocks()) {
            Identifier id = Identifier.parse(stock.id());
            Entry entry = new Entry(id, BuiltInRegistries.ITEM.getValue(id).getDefaultInstance(), stock.count(), stock.slots());
            Categories.Group category = stock.category();
            String family = combineFamilies ? MaterialFamilies.nameId(entry, category) : "";
            if (!family.isEmpty()) {
                families.computeIfAbsent(family, ignored -> new ArrayList<>()).add(entry);
            } else if (entry.slots >= BULK_SLOTS && entry.icon.getItem() instanceof BlockItem
                && category != Categories.Group.SHULKER) {
                bulkGroups.add(new Group(entry.name(), List.of(entry), entry.slots, true));
            } else {
                standardGroups.computeIfAbsent(category, ignored -> new ArrayList<>()).add(entry);
            }
        }
        bulkGroups.sort(Comparator.comparingLong(Group::slots).reversed()
            .thenComparing(group -> group.entries.getFirst().id));
        List<Group> groups = new ArrayList<>(bulkGroups);
        families.forEach((family, entries) -> {
            Component name = family.endsWith("_planks")
                ? message("wood." + family.substring(0, family.length() - "_planks".length()))
                : BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(family)).getDefaultInstance().getHoverName();
            groups.add(group(name, entries));
        });
        standardGroups.forEach((category, entries) -> {
            if (category == Categories.Group.WOOD) {
                addWoodGroups(groups, entries);
            } else {
                groups.add(group(message("group." + category.key), entries));
            }
        });
        return new SortingPlan(scan.containers(), List.copyOf(groups));
    }

    private static void addWoodGroups(List<Group> groups, List<Entry> entries) {
        Map<String, List<Entry>> families = new java.util.TreeMap<>();
        for (Entry entry : entries) {
            families.computeIfAbsent(Categories.woodFamily(entry.id), ignored -> new ArrayList<>()).add(entry);
        }
        List<Entry> remaining = new ArrayList<>();
        families.forEach((family, variants) -> {
            long slots = variants.stream().mapToLong(Entry::slots).sum();
            if (!family.isEmpty() && variants.size() >= 2 && slots >= 9) {
                groups.add(group(message("wood." + family), variants));
            } else {
                remaining.addAll(variants);
            }
        });
        if (!remaining.isEmpty()) {
            groups.add(group(message("group.wood"), remaining));
        }
    }

    private static Group group(Component name, List<Entry> entries) {
        entries.sort(Comparator.comparingLong(Entry::slots).reversed().thenComparing(Entry::id));
        return new Group(name, List.copyOf(entries), entries.stream().mapToLong(Entry::slots).sum(), false);
    }
}
