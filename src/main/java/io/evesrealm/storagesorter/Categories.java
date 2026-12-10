package io.evesrealm.storagesorter;

import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ShulkerBoxBlock;

final class Categories {
    enum Group {
        WOOD("wood"),
        STONE("stone"),
        GROUND("ground"),
        COLOR("color", "colored_blocks"),
        DECOR("decor", "functional_blocks"),
        MINERALS("minerals"),
        REDSTONE("redstone", "redstone_blocks"),
        TRANSPORT("transport"),
        FARM("farm"),
        FOOD("food", "food_and_drinks"),
        MOB("mob"),
        EQUIPMENT("equipment", "tools_and_utilities", "combat"),
        MAGIC("magic"),
        SHULKER("shulker"),
        OTHER("other");

        final String key;
        final String[] tabs;

        Group(String key, String... tabs) {
            this.key = key;
            this.tabs = tabs;
        }
    }

    private static final String[] WOODS = {
        "dark_oak", "pale_oak", "oak", "spruce", "birch", "jungle", "acacia",
        "mangrove", "cherry", "poplar", "bamboo", "crimson", "warped"
    };
    private static final Set<String> FARM = Set.of(
        "wheat", "carrot", "potato", "beetroot", "melon", "pumpkin", "sugar_cane", "cactus", "bamboo",
        "cocoa_beans", "sweet_berries", "glow_berries", "kelp", "bone", "bone_meal", "egg",
        "blue_egg", "brown_egg", "nether_wart", "red_mushroom", "brown_mushroom", "hay_block"
    );
    private static final Set<String> MAGIC = Set.of(
        "enchanted_book", "brewing_stand", "enchanting_table", "glass_bottle", "lapis_lazuli",
        "lapis_block", "experience_bottle", "blaze_powder", "fermented_spider_eye", "glistering_melon_slice"
    );
    private static final Set<String> MOB = Set.of(
        "rotten_flesh", "spider_eye", "string", "leather", "rabbit_hide", "rabbit_foot", "feather",
        "gunpowder", "ender_pearl", "blaze_rod", "ghast_tear", "slime_ball", "magma_cream",
        "phantom_membrane", "ink_sac", "glow_ink_sac", "prismarine_shard", "prismarine_crystals",
        "nautilus_shell", "shulker_shell", "wither_skeleton_skull", "nether_star", "armadillo_scute", "turtle_scute"
    );
    private static final Set<String> MINERALS = Set.of(
        "diamond", "emerald", "coal", "charcoal", "quartz", "amethyst_shard", "ancient_debris",
        "netherite_scrap", "flint", "diamond_block", "emerald_block", "coal_block",
        "iron_block", "gold_block", "copper_block", "amethyst_block", "netherite_block"
    );

    static Group classify(ItemStack stack, Identifier id) {
        String path = id.getPath();
        if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock) {
            return Group.SHULKER;
        }
        if (stack.is(ItemTags.RAILS) || path.endsWith("_boat") || path.endsWith("_raft")
            || path.equals("minecart") || path.endsWith("_minecart") || path.equals("saddle")) {
            return Group.TRANSPORT;
        }
        if (MAGIC.contains(path) || stack.has(DataComponents.POTION_CONTENTS)) {
            return Group.MAGIC;
        }
        if (FARM.contains(path) || path.endsWith("_seeds") || stack.is(ItemTags.SAPLINGS)
            || stack.is(ItemTags.LEAVES) || path.endsWith("_propagule")) {
            return Group.FARM;
        }
        if (MOB.contains(path)) {
            return Group.MOB;
        }
        if (path.equals("redstone") || path.equals("redstone_block") || stack.is(ItemTags.REDSTONE_ORES)) {
            return Group.REDSTONE;
        }
        if (MINERALS.contains(path) || path.endsWith("_ore") || path.endsWith("_ingot")
            || path.endsWith("_nugget") || path.startsWith("raw_") && stack.getItem() instanceof BlockItem
            || path.equals("raw_iron") || path.equals("raw_gold") || path.equals("raw_copper")) {
            return Group.MINERALS;
        }
        if (stack.has(DataComponents.FOOD)) {
            return Group.FOOD;
        }
        if (path.equals("gravel") || stack.is(ItemTags.SAND) || stack.is(ItemTags.DIRT)
            || stack.is(ItemTags.MUD) || stack.is(ItemTags.MOSS_BLOCKS)) {
            return Group.GROUND;
        }
        if (stack.is(ItemTags.CANDLES) || stack.is(ItemTags.SIGNS) || stack.is(ItemTags.HANGING_SIGNS)
            || stack.is(ItemTags.BANNERS) || path.endsWith("lantern") || path.endsWith("torch")
            && !path.equals("redstone_torch")) {
            return Group.DECOR;
        }
        if (stack.is(ItemTags.LOGS) || stack.is(ItemTags.PLANKS) || stack.is(ItemTags.WOODEN_STAIRS)
            || stack.is(ItemTags.WOODEN_SLABS) || stack.is(ItemTags.WOODEN_FENCES)
            || stack.is(ItemTags.WOODEN_DOORS) || stack.is(ItemTags.WOODEN_TRAPDOORS)
            || stack.is(ItemTags.WOODEN_BUTTONS) || stack.is(ItemTags.WOODEN_PRESSURE_PLATES)
            || stack.is(ItemTags.FENCE_GATES) || stack.is(ItemTags.WOODEN_SHELVES)
            || stack.is(ItemTags.BAMBOO_BLOCKS)) {
            return Group.WOOD;
        }
        if (stack.is(ItemTags.WOOL) || stack.is(ItemTags.WOOL_CARPETS) || stack.is(ItemTags.TERRACOTTA)
            || stack.is(ItemTags.GLAZED_TERRACOTTA) || stack.is(ItemTags.CONCRETE)
            || stack.is(ItemTags.CONCRETE_POWDERS) || path.contains("glass") && stack.getItem() instanceof BlockItem) {
            return Group.COLOR;
        }
        // These tabs also cover new vanilla items that have no dedicated rule yet.
        ItemStack defaultStack = stack.getItem().getDefaultInstance();
        for (Group group : new Group[] {Group.REDSTONE, Group.COLOR, Group.FOOD, Group.DECOR, Group.EQUIPMENT}) {
            for (String tabId : group.tabs) {
                if (inTab(defaultStack, tabId)) {
                    return group;
                }
            }
        }
        if (stack.getItem() instanceof BlockItem && (inTab(defaultStack, "building_blocks")
            || inTab(defaultStack, "natural_blocks"))) {
            return Group.STONE;
        }
        return Group.OTHER;
    }

    private static boolean inTab(ItemStack stack, String tabId) {
        CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.withDefaultNamespace(tabId));
        return tab != null && tab.contains(stack);
    }

    static String woodFamily(Identifier id) {
        if (!id.getNamespace().equals("minecraft")) {
            return "";
        }
        String path = id.getPath();
        if (path.startsWith("stripped_")) {
            path = path.substring("stripped_".length());
        }
        for (String wood : WOODS) {
            if (path.startsWith(wood + "_")) {
                return wood;
            }
        }
        return "";
    }

    private Categories() {}
}
