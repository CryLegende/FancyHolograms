package de.oliver.fancyholograms.pages;

import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.api.hologram.HologramPages;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Click actions of a page, run in order:
 * <pre>
 *   next_page                 the next page (nothing on the last one)
 *   previous_page             the previous page (nothing on the first one)
 *   page &lt;n&gt;                  page n (1 = the hologram's own text)
 *   player_command &lt;command&gt;  a command run by the player, without /
 *   console_command &lt;command&gt; a command run by the console ({player} = the player's name)
 * </pre>
 */
public final class PageActions {

    private static final Map<UUID, Map<String, Long>> LAST_CLICK = new ConcurrentHashMap<>();

    private PageActions() {
    }

    /**
     * A player clicked a hologram's click box (hologram thread).
     */
    public static void click(@NotNull Player player, @NotNull Hologram hologram, boolean left) {
        if (!(hologram.getData() instanceof TextHologramData data) || !hologram.isViewer(player)) {
            return;
        }
        var config = FancyHolograms.get().getFhConfiguration();
        long now = System.currentTimeMillis();
        Map<String, Long> clicks = LAST_CLICK.computeIfAbsent(player.getUniqueId(), u -> new ConcurrentHashMap<>());
        Long before = clicks.put(hologram.getName(), now);
        if (before != null && now - before < config.getPagesClickCooldown()) {
            return;
        }

        int count = data.getPageCount();
        int page = Math.min(HologramPages.get(hologram.getName(), player.getUniqueId()), count - 1);
        List<String> actions = left ? data.getPageClickLeft(page) : data.getPageClickRight(page);
        int target = page;
        for (String action : actions) {
            String trimmed = action.trim();
            int space = trimmed.indexOf(' ');
            String type = (space < 0 ? trimmed : trimmed.substring(0, space)).toLowerCase(Locale.ROOT);
            String argument = space < 0 ? "" : trimmed.substring(space + 1).trim();
            switch (type) {
                case "next_page" -> {
                    if (target + 1 < count) {
                        target++;
                    }
                }
                case "previous_page" -> {
                    if (target > 0) {
                        target--;
                    }
                }
                case "page" -> {
                    try {
                        int n = Integer.parseInt(argument);
                        if (n >= 1 && n <= count) {
                            target = n - 1;
                        }
                    } catch (NumberFormatException ignored) {
                        FancyHolograms.get().getFancyLogger().warn("Hologram " + hologram.getName() + ": invalid page action '" + action + "'");
                    }
                }
                case "player_command" -> {
                    String command = withoutSlash(argument.replace("{player}", player.getName()));
                    player.getScheduler().run(FancyHolograms.get(), task -> player.chat("/" + command), null);
                }
                case "console_command" -> {
                    String command = withoutSlash(argument.replace("{player}", player.getName()));
                    Bukkit.getGlobalRegionScheduler().run(FancyHolograms.get(), task -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
                }
                default -> FancyHolograms.get().getFancyLogger().warn("Hologram " + hologram.getName() + ": unknown click action '" + action + "'");
            }
        }

        if (target != page) {
            HologramPages.set(hologram.getName(), player.getUniqueId(), target);
            hologram.refreshHologram(player);
            Sound sound = sound(config.getPagesSound());
            if (sound != null) {
                float volume = config.getPagesSoundVolume();
                float pitch = config.getPagesSoundPitch();
                player.getScheduler().run(FancyHolograms.get(), task -> player.playSound(player, sound, volume, pitch), null);
            }
        }
    }

    public static void forget(@NotNull UUID player) {
        LAST_CLICK.remove(player);
    }

    private static String withoutSlash(String command) {
        return command.startsWith("/") ? command.substring(1) : command;
    }

    private static Sound sound(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        NamespacedKey namespacedKey = NamespacedKey.fromString(key.trim().toLowerCase(Locale.ROOT));
        return namespacedKey == null ? null : Registry.SOUNDS.get(namespacedKey);
    }
}
