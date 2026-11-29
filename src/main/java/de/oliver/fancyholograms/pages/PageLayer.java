package de.oliver.fancyholograms.pages;

import de.oliver.fancyholograms.api.hologram.Hologram;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * What a paged hologram adds to its text for one player: a click box on the text and the icon of the page he reads.
 * Both are entities sent by packets (packetevents); without packetevents, paged holograms still show their pages but
 * cannot be clicked.
 */
public interface PageLayer {

    PageLayer NONE = new PageLayer() {
        @Override
        public void show(@NotNull Player player, @NotNull Hologram hologram) {
        }

        @Override
        public void hide(@NotNull Player player, @NotNull Hologram hologram) {
        }

        @Override
        public void close() {
        }
    };

    /**
     * Sends (or replaces) the click box and icon of the page the player reads.
     */
    void show(@NotNull Player player, @NotNull Hologram hologram);

    void hide(@NotNull Player player, @NotNull Hologram hologram);

    void close();
}
