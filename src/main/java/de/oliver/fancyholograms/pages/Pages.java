package de.oliver.fancyholograms.pages;

import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

/**
 * Holds the page layer in use: click boxes and icons by packets when packetevents is there, nothing otherwise.
 */
public final class Pages {

    private static volatile PageLayer layer = PageLayer.NONE;

    private Pages() {
    }

    public static @NotNull PageLayer layer() {
        return layer;
    }

    /**
     * @return false if packetevents is missing: paged holograms show their pages but cannot be clicked
     */
    public static boolean install() {
        if (!Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            return false;
        }
        layer = new PacketPageLayer();
        return true;
    }

    public static void close() {
        PageLayer current = layer;
        layer = PageLayer.NONE;
        current.close();
    }
}
