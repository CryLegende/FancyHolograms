package de.oliver.fancyholograms.commands.hologram;

import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.commands.Subcommand;
import de.oliver.fancylib.MessageHelper;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class MoveToCMD implements Subcommand {

    @Override
    public List<String> tabcompletion(@NotNull CommandSender player, @Nullable Hologram hologram, @NotNull String[] args) {
        return null;
    }

    @Override
    public boolean run(@NotNull CommandSender sender, @Nullable Hologram hologram, @NotNull String[] args) {

        if (!(sender.hasPermission("fancyholograms.hologram.edit.move_to"))) {
            MessageHelper.error(sender, "You don't have the required permission to move a hologram");
            return false;
        }
        // SkyHand: also from the console, "~~" then means the hologram's own position; a 9th argument names the world
        final Player player = sender instanceof Player p ? p : null;
        final Location caller = player != null ? player.getLocation() : hologram.getData().getLocation();

        if (args.length < 6) {
            MessageHelper.error(sender, "Wrong usage: /hologram help");
            return false;
        }

        final var x = MoveHereCMD.calculateCoordinate(args[3], hologram.getData().getLocation(), caller, Location::x);
        final var y = MoveHereCMD.calculateCoordinate(args[4], hologram.getData().getLocation(), caller, Location::y);
        final var z = MoveHereCMD.calculateCoordinate(args[5], hologram.getData().getLocation(), caller, Location::z);

        if (x == null || y == null || z == null) {
            MessageHelper.error(sender, "Could not parse position");
            return false;
        }

        final World world = args.length > 8 ? Bukkit.getWorld(args[8]) : player != null ? player.getWorld() : hologram.getData().getLocation().getWorld();
        if (world == null) {
            MessageHelper.error(sender, "Could not find world: " + args[8]);
            return false;
        }

        final var location = new Location(world, x, y, z, hologram.getData().getLocation().getYaw(), hologram.getData().getLocation().getPitch());

        if (args.length > 6) {
            final var yaw = MoveHereCMD.calculateCoordinate(args[6], hologram.getData().getLocation(), caller, loc -> loc.getYaw() + 180f);

            if (yaw == null) {
                MessageHelper.error(sender, "Could not parse yaw");
                return false;
            }

            location.setYaw(yaw.floatValue() - 180f);
        }

        if (args.length > 7) {
            final var pitch = MoveHereCMD.calculateCoordinate(args[7], hologram.getData().getLocation(), caller, Location::getPitch);

            if (pitch == null) {
                MessageHelper.error(sender, "Could not parse pitch");
                return false;
            }

            location.setPitch(pitch.floatValue());
        }

        return MoveHereCMD.setLocation(sender, hologram, location, true);
    }
}
