package io.evesrealm.storagesorter;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

final class Sources {
    record Location(String dimension, long first, Long second, String block, long checkedAt, Map<String, Long> items) {
        boolean contains(String dimension, long position) {
            return this.dimension.equals(dimension) && (first == position || second != null && second == position);
        }

        boolean overlaps(Location other) {
            return contains(other.dimension, other.first)
                || other.second != null && contains(other.dimension, other.second);
        }

        long count(String item) {
            return items.getOrDefault(item, 0L);
        }

        boolean valid() {
            return dimension != null && Identifier.tryParse(dimension) != null
                && block != null && Identifier.tryParse(block) != null && checkedAt > 0 && items != null
                && items.entrySet().stream().allMatch(e -> e.getKey() != null && Identifier.tryParse(e.getKey()) != null
                    && e.getValue() != null && e.getValue() > 0);
        }
    }

    private record Selection(PlanHistory.Scan scan, Set<String> items) {}
    private static final GizmoStyle OUTLINE = GizmoStyle.stroke(0xff77f5d8, 3f);
    private final PlanHistory history;
    private Selection selection;

    Sources(PlanHistory history) {
        this.history = history;
    }

    static String world(Minecraft client) {
        if (client.getSingleplayerServer() != null) {
            return "local:" + client.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        }
        var server = client.getCurrentServer();
        return server == null ? null : "server:" + server.ip.trim().toLowerCase(Locale.ROOT);
    }

    boolean available(Minecraft client, PlanHistory.Scan scan) {
        return scan.world() != null && Objects.equals(scan.world(), world(client)) && !scan.sources().isEmpty();
    }

    List<Location> forItem(PlanHistory.Scan scan, String item) {
        return forItems(scan, Set.of(item));
    }

    List<Location> forItems(PlanHistory.Scan scan, Set<String> items) {
        return history.current(scan).sources().stream()
            .filter(source -> items.stream().anyMatch(item -> source.count(item) > 0))
            .toList();
    }

    void select(PlanHistory.Scan scan, String item) {
        select(scan, Set.of(item));
    }

    void select(PlanHistory.Scan scan, Set<String> items) {
        selection = new Selection(scan, Set.copyOf(items));
    }

    Set<String> itemsForOpenContainer(Minecraft client, String dimension, long position) {
        if (selection == null || !available(client, selection.scan)) {
            return Set.of();
        }
        boolean recorded = history.current(selection.scan).sources().stream()
            .anyMatch(source -> source.contains(dimension, position));
        return recorded ? selection.items : Set.of();
    }

    boolean isSelected() {
        return selection != null;
    }

    void clear() {
        selection = null;
    }

    void tick(Minecraft client) {
        if (selection == null || client.level == null || client.player == null || client.gui.screen() != null
            || !available(client, selection.scan)) {
            return;
        }
        String dimension = client.level.dimension().identifier().toString();
        try (var ignored = client.collectPerTickGizmos()) {
            for (Location source : forItems(selection.scan, selection.items)) {
                if (!source.dimension.equals(dimension)) {
                    continue;
                }
                BlockPos first = BlockPos.of(source.first);
                if (!matchesBlock(client, first, source.block) || first.distSqr(client.player.blockPosition()) > 64 * 64) {
                    continue;
                }
                AABB box = new AABB(first);
                if (source.second != null) {
                    BlockPos second = BlockPos.of(source.second);
                    if (!matchesBlock(client, second, source.block)) {
                        continue;
                    }
                    box = box.minmax(new AABB(second));
                }
                Gizmos.cuboid(box.inflate(0.012), OUTLINE);
            }
        }
    }

    private static boolean matchesBlock(Minecraft client, BlockPos position, String block) {
        return client.level.hasChunk(position.getX() >> 4, position.getZ() >> 4)
            && BuiltInRegistries.BLOCK.getKey(client.level.getBlockState(position).getBlock()).toString().equals(block);
    }
}
