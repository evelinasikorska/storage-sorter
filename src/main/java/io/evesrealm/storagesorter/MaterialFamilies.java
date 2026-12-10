package io.evesrealm.storagesorter;

import java.util.List;
import net.minecraft.world.item.BlockItem;

final class MaterialFamilies {
    private record Family(String icon, List<String> roots) {
        Family(String icon, String... roots) {
            this(icon, List.of(roots));
        }

        boolean matches(String path) {
            return roots.stream().anyMatch(root -> path.equals(root) || path.startsWith(root + "_"));
        }
    }

    private static final List<Family> FAMILIES = List.of(
        new Family("deepslate", "deepslate", "cobbled_deepslate", "polished_deepslate", "chiseled_deepslate",
            "cracked_deepslate", "reinforced_deepslate"),
        new Family("red_sandstone", "red_sandstone", "smooth_red_sandstone", "cut_red_sandstone", "chiseled_red_sandstone"),
        new Family("sandstone", "sandstone", "smooth_sandstone", "cut_sandstone", "chiseled_sandstone"),
        new Family("blackstone", "blackstone", "polished_blackstone", "gilded_blackstone", "cracked_polished_blackstone",
            "chiseled_polished_blackstone"),
        new Family("andesite", "andesite", "polished_andesite"),
        new Family("diorite", "diorite", "polished_diorite"),
        new Family("granite", "granite", "polished_granite"),
        new Family("tuff", "tuff", "polished_tuff", "chiseled_tuff"),
        new Family("basalt", "basalt", "smooth_basalt", "polished_basalt"),
        new Family("end_stone", "end_stone"),
        new Family("purpur_block", "purpur"),
        new Family("prismarine", "prismarine", "dark_prismarine"),
        new Family("quartz_block", "quartz", "smooth_quartz", "chiseled_quartz"),
        new Family("nether_bricks", "nether_brick", "nether_bricks", "red_nether_brick", "red_nether_bricks",
            "cracked_nether_bricks", "chiseled_nether_bricks"),
        new Family("stone", "stone", "smooth_stone", "cobblestone", "mossy_cobblestone", "mossy_stone_brick",
            "mossy_stone_bricks", "cracked_stone_bricks", "chiseled_stone_bricks")
    );

    static String nameId(SortingPlan.Entry entry, Categories.Group category) {
        if (!(entry.icon().getItem() instanceof BlockItem) || !entry.id().getNamespace().equals("minecraft")) {
            return "";
        }
        String path = entry.id().getPath();
        if (path.endsWith("_ore")) {
            return "";
        }
        if (category == Categories.Group.WOOD) {
            String wood = Categories.woodFamily(entry.id());
            return wood.isEmpty() ? "" : wood + "_planks";
        }
        return FAMILIES.stream().filter(family -> family.matches(path)).findFirst().map(Family::icon).orElse("");
    }

    private MaterialFamilies() {}
}
