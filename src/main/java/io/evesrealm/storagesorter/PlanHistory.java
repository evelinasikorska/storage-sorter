package io.evesrealm.storagesorter;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class PlanHistory {
    private static final Logger LOGGER = LoggerFactory.getLogger("Storage Sorter");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int LIMIT = 3;

    record Scan(long timestamp, int containers, List<SortingPlan.Stock> stocks, String world, List<Sources.Location> sources) {
        Scan {
            sources = sources == null ? List.of() : sources.stream().filter(source -> source != null && source.valid()).toList();
        }

        Scan(long timestamp, int containers, List<SortingPlan.Stock> stocks) {
            this(timestamp, containers, stocks, null, List.of());
        }
    }
    private record Saved(boolean combineFamilies, List<Scan> scans) {}

    private final Path file;
    private List<Scan> scans = List.of();
    private boolean combineFamilies;

    PlanHistory(Path file) {
        this.file = file;
        try {
            if (Files.isRegularFile(file)) {
                try (var reader = Files.newBufferedReader(file)) {
                    Saved saved = GSON.fromJson(reader, Saved.class);
                    if (saved != null) {
                        combineFamilies = saved.combineFamilies;
                        if (saved.scans != null) {
                            scans = saved.scans.stream().filter(PlanHistory::valid).limit(LIMIT).toList();
                        }
                    }
                }
            }
        } catch (IOException | RuntimeException failure) {
            LOGGER.warn("Could not read storage sorting history", failure);
        }
    }

    List<Scan> scans() {
        return scans;
    }

    boolean combineFamilies() {
        return combineFamilies;
    }

    void toggleFamilies() {
        combineFamilies = !combineFamilies;
        save();
    }

    void add(Scan scan) {
        if (scan.containers() == 0) {
            return;
        }
        List<Scan> next = new ArrayList<>(LIMIT);
        next.add(scan);
        next.addAll(scans.subList(0, Math.min(LIMIT - 1, scans.size())));
        scans = List.copyOf(next);
        save();
    }

    Scan current(Scan reference) {
        return scans.stream().filter(scan -> scan.timestamp == reference.timestamp).findFirst().orElse(reference);
    }

    boolean knows(String world, String dimension, long position) {
        return world != null && scans.stream().filter(scan -> world.equals(scan.world))
            .flatMap(scan -> scan.sources.stream()).anyMatch(source -> source.contains(dimension, position));
    }

    void refresh(String world, Sources.Location location) {
        if (world == null || scans.stream().noneMatch(scan -> world.equals(scan.world)
            && scan.sources.stream().anyMatch(location::overlaps))) {
            return;
        }
        scans = scans.stream().map(scan -> {
            if (!world.equals(scan.world) || scan.sources.stream().noneMatch(location::overlaps)) {
                return scan;
            }
            List<Sources.Location> updated = new ArrayList<>(scan.sources.stream()
                .filter(source -> !location.overlaps(source)).toList());
            updated.add(location);
            return new Scan(scan.timestamp, scan.containers, scan.stocks, scan.world, updated);
        }).toList();
        save();
    }

    private void save() {
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.createDirectories(file.getParent());
            try (var writer = Files.newBufferedWriter(temporary)) {
                GSON.toJson(new Saved(combineFamilies, scans), writer);
            }
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException failure) {
            LOGGER.warn("Could not save storage sorting history", failure);
        }
    }

    private static boolean valid(Scan scan) {
        return scan != null && scan.timestamp > 0 && scan.containers > 0 && scan.stocks != null
            && scan.stocks.stream().allMatch(stock -> stock != null && stock.id() != null
                && Identifier.tryParse(stock.id()) != null && stock.category() != null
                && stock.count() > 0 && stock.slots() > 0 && stock.slots() <= stock.count());
    }
}
