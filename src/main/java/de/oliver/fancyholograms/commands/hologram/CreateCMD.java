package de.oliver.fancyholograms.commands.hologram;

import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.api.hologram.HologramType;
import de.oliver.fancyholograms.api.data.*;
import de.oliver.fancyholograms.api.events.HologramCreateEvent;
import de.oliver.fancyholograms.commands.Subcommand;
import de.oliver.fancylib.MessageHelper;
import com.google.common.primitives.Doubles;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class CreateCMD implements Subcommand {

    @Override
    public List<String> tabcompletion(@NotNull CommandSender player, @Nullable Hologram hologram, @NotNull String[] args) {
        return null;
    }

    @Override
    public boolean run(@NotNull CommandSender sender, @Nullable Hologram hologram, @NotNull String[] args) {

        if (!(sender.hasPermission("fancyholograms.hologram.create"))) {
            MessageHelper.error(sender, "You don't have the required permission to create a hologram");
            return false;
        }

        // SkyHand: from the console the position is given: create <type> <name> <world> <x> <y> <z> [yaw]
        final Location location;
        if (args.length >= 7) {
            final World world = Bukkit.getWorld(args[3]);
            final Double x = Doubles.tryParse(args[4]);
            final Double y = Doubles.tryParse(args[5]);
            final Double z = Doubles.tryParse(args[6]);
            if (world == null || x == null || y == null || z == null) {
                MessageHelper.error(sender, "Could not parse world and position");
                return false;
            }
            final Double yaw = args.length >= 8 ? Doubles.tryParse(args[7]) : Double.valueOf(0);
            location = new Location(world, x, y, z, yaw == null ? 0f : yaw.floatValue(), 0f);
        } else if (sender instanceof Player p) {
            location = p.getLocation();
        } else {
            MessageHelper.error(sender, "From the console: /hologram create <type> <name> <world> <x> <y> <z> [yaw]");
            return false;
        }
        final CommandSender player = sender;
        if (args.length < 3) {
            MessageHelper.error(player, "Wrong usage: /hologram help");
            return false;
        }

        HologramType type = HologramType.getByName(args[1]);
        if (type == null) {
            MessageHelper.error(player, "Could not find type: " + args[1]);
            return false;
        }

        String name = args[2];

        if (FancyHolograms.get().getHologramsManager().getHologram(name).isPresent()) {
            MessageHelper.error(player, "There already exists a hologram with this name");
            return false;
        }

        if (name.contains(".")) {
            MessageHelper.error(player, "The name of the hologram cannot contain a dot");
            return false;
        }

        DisplayHologramData displayData = getDisplayHologramData(location, type, name);

        final var holo = FancyHolograms.get().getHologramsManager().create(displayData);
        if (sender instanceof Player creator && !new HologramCreateEvent(holo, creator).callEvent()) {
            MessageHelper.error(player, "Creating the hologram was cancelled");
            return false;
        }

        holo.createHologram();
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            holo.updateShownStateFor(onlinePlayer);
        }

        FancyHolograms.get().getHologramsManager().addHologram(holo);

        MessageHelper.success(player, "Created the hologram");
        return true;
    }

    private static @Nullable DisplayHologramData getDisplayHologramData(Location location, HologramType type, String name) {
        DisplayHologramData displayData = null;
        switch (type) {
            case TEXT -> {
                TextHologramData textData = new TextHologramData(name, location);
                applyNewHologramStyle(textData);
                displayData = textData;
            }
            case ITEM -> {
                displayData = new ItemHologramData(name, location);
                displayData.setBillboard(Display.Billboard.FIXED);
            }
            case BLOCK -> {
                displayData = new BlockHologramData(name, location);
                displayData.setBillboard(Display.Billboard.FIXED);
            }
        }
        return displayData;
    }

    /**
     * SkyHand: the look of new text holograms comes from config.yml (new_holograms).
     */
    public static void applyNewHologramStyle(TextHologramData data) {
        var config = FancyHolograms.get().getFhConfiguration();
        String background = config.getNewHologramBackground();
        if (background.equalsIgnoreCase("transparent")) {
            data.setBackground(Hologram.TRANSPARENT);
        } else if (background.startsWith("#")) {
            Color color = Color.fromARGB((int) Long.parseLong(background.substring(1), 16));
            data.setBackground(background.length() == 7 ? color.setAlpha(255) : color);
        } else {
            data.setBackground(null);
        }
        data.setTextShadow(config.getNewHologramTextShadow());
        data.setSeeThrough(config.getNewHologramSeeThrough());
        try {
            data.setBillboard(Display.Billboard.valueOf(config.getNewHologramBillboard().toUpperCase(java.util.Locale.ROOT)));
        } catch (IllegalArgumentException ignored) {
            data.setBillboard(Display.Billboard.VERTICAL);
        }
    }

}
