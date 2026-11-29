package de.oliver.fancyholograms.api.hologram;

import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The page each player is reading on each paged hologram (0 = the hologram's own text). Kept while the player stays
 * online, also when he walks away from the hologram.
 */
public final class HologramPages {

    private static final Map<String, Map<UUID, Integer>> PAGES = new ConcurrentHashMap<>();

    private HologramPages() {
    }

    public static int get(@NotNull String hologram, @NotNull UUID player) {
        Map<UUID, Integer> pages = PAGES.get(hologram);
        Integer page = pages == null ? null : pages.get(player);
        return page == null ? 0 : page;
    }

    public static void set(@NotNull String hologram, @NotNull UUID player, int page) {
        if (page <= 0) {
            Map<UUID, Integer> pages = PAGES.get(hologram);
            if (pages != null) {
                pages.remove(player);
            }
            return;
        }
        PAGES.computeIfAbsent(hologram, h -> new ConcurrentHashMap<>()).put(player, page);
    }

    public static void forgetPlayer(@NotNull UUID player) {
        for (Map<UUID, Integer> pages : PAGES.values()) {
            pages.remove(player);
        }
    }

    public static void forgetHologram(@NotNull String hologram) {
        PAGES.remove(hologram);
    }
}
