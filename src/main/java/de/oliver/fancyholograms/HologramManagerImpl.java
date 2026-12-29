package de.oliver.fancyholograms;

import com.google.common.cache.CacheBuilder;
import com.google.common.collect.ImmutableList;
import de.oliver.fancyholograms.api.HologramManager;
import de.oliver.fancyholograms.api.data.DisplayHologramData;
import de.oliver.fancyholograms.api.data.HologramData;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.events.HologramsLoadedEvent;
import de.oliver.fancyholograms.api.events.HologramsUnloadedEvent;
import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancynpcs.api.FancyNpcsPlugin;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnmodifiableView;
import org.joml.Vector3f;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * The FancyHologramsManager class is responsible for managing holograms in the FancyHolograms plugin.
 * It provides methods for adding, removing, and retrieving holograms, as well as other related operations.
 */
public final class HologramManagerImpl implements HologramManager {

    private final @NotNull FancyHolograms plugin;
    /**
     * The adapter function used to create holograms from hologram data.
     */
    private final @NotNull Function<HologramData, Hologram> adapter;
    /**
     * A map of hologram names to their corresponding hologram instances.
     */
    private final Map<String, Hologram> holograms = new ConcurrentHashMap<>();
    /**
     * Whether holograms are loaded or not
     */
    private boolean isLoaded = false;

    HologramManagerImpl(@NotNull final FancyHolograms plugin, @NotNull final Function<HologramData, Hologram> adapter) {
        this.plugin = plugin;
        this.adapter = adapter;
        this.hologramLoadLogging = plugin.getHologramConfiguration().isHologramLoadLogging();
    }

    /**
     * Whether hologram loading should be logged on world loading.
     */
    private final boolean hologramLoadLogging;


    /**
     * @return A read-only collection of loaded holograms.
     */
    @Override
    public @NotNull
    @UnmodifiableView Collection<Hologram> getHolograms() {
        return Collections.unmodifiableCollection(this.holograms.values());
    }

    /**
     * Returns a read-only view of the currently loaded persistent holograms.
     *
     * @return A read-only collection of holograms.
     */
    @Override
    public @NotNull
    @UnmodifiableView Collection<Hologram> getPersistentHolograms() {
        return this.holograms.values().stream().filter(hologram -> hologram.getData().isPersistent()).toList();
    }


    /**
     * Finds a hologram by name.
     *
     * @param name The name of the hologram to lookup.
     * @return An optional containing the found hologram, or empty if not found.
     */
    @Override
    public @NotNull Optional<Hologram> getHologram(@NotNull final String name) {
        return Optional.ofNullable(this.holograms.get(name.toLowerCase(Locale.ROOT)));
    }

    /**
     * Adds a hologram to this manager.
     *
     * @param hologram The hologram to add.
     */
    @Override
    public void addHologram(@NotNull final Hologram hologram) {
        this.holograms.put(hologram.getData().getName().toLowerCase(Locale.ROOT), hologram);
    }

    /**
     * Removes a hologram from this manager.
     *
     * @param hologram The hologram to remove.
     */
    @Override
    public void removeHologram(@NotNull final Hologram hologram) {
        this.removeHologram(hologram.getData().getName());
    }

    /**
     * Removes a hologram from this manager by name.
     *
     * @param name The name of the hologram to remove.
     * @return An optional containing the removed hologram, or empty if not found.
     */
    public @NotNull Optional<Hologram> removeHologram(@NotNull final String name) {
        de.oliver.fancyholograms.api.hologram.HologramPages.forgetHologram(name);
        Optional<Hologram> optionalHologram = Optional.ofNullable(this.holograms.remove(name.toLowerCase(Locale.ROOT)));

        optionalHologram.ifPresent(hologram -> {
                    for (UUID viewer : hologram.getViewers()) {
                        Player player = Bukkit.getPlayer(viewer);
                        if (player != null) {
                            plugin.getHologramThread().submit(() -> hologram.forceHideHologram(player));
                        }
                    }

                    plugin.getHologramStorage().delete(hologram);
                    plugin.getWalls().forget(hologram.getWallId()); // SkyHand
                }
        );

        return optionalHologram;
    }

    /**
     * Creates a new hologram with the specified hologram data.
     *
     * @param data The hologram data for the new hologram.
     * @return The created hologram.
     */
    @Override
    public @NotNull Hologram create(@NotNull final HologramData data) {
        Hologram hologram = this.adapter.apply(data);
        hologram.createHologram();
        return hologram;
    }

    @Override
    public void saveHolograms() {
        if (!isLoaded) {
            return;
        }

        plugin.getHologramStorage().saveBatch(getPersistentHolograms(), false);
    }

    @Override
    public void loadHolograms() {
        List<Hologram> allLoaded = new ArrayList<>();

        for (World world : Bukkit.getWorlds()) {
            Collection<Hologram> loaded = plugin.getHologramStorage().loadAll(world.getName());
            loaded.forEach(this::addHologram);

            allLoaded.addAll(loaded);
        }
        this.isLoaded = true;

        plugin.getHologramThread().submit(() -> {
            Bukkit.getPluginManager().callEvent(new HologramsLoadedEvent(ImmutableList.copyOf(allLoaded)));
            for (Hologram hologram : allLoaded) {
                if (hologram.getData().getLinkedNpcName() != null) {
                    syncHologramWithNpc(hologram);
                }
            }
        });

        if (hologramLoadLogging) plugin.getFancyLogger().info(String.format("Loaded %d holograms for all loaded worlds", allLoaded.size()));
    }

    @Override
    public boolean isLoaded() {
        return this.isLoaded;
    }

    public void loadHolograms(String world) {
        ImmutableList<Hologram> loaded = ImmutableList.copyOf(this.plugin.getHologramStorage().loadAll(world));
        loaded.forEach(this::addHologram);

        this.isLoaded = true;

        plugin.getHologramThread().submit(() -> {
            Bukkit.getPluginManager().callEvent(new HologramsLoadedEvent(ImmutableList.copyOf(loaded)));
            for (Hologram hologram : loaded) {
                if (hologram.getData().getLinkedNpcName() != null) {
                    syncHologramWithNpc(hologram);
                }
            }
        });

        if (this.hologramLoadLogging)
            plugin.getFancyLogger().info(String.format("Loaded %d holograms for world %s", loaded.size(), world));
    }

    /**
     * Initializes tasks for managing holograms, such as loading and refreshing them.
     * <p>
     * This method is intended to be called internally by the plugin.
     */
    void initializeTasks() {
        ScheduledExecutorService hologramThread = this.plugin.getHologramThread();
        hologramThread.submit(() -> {
            this.loadHolograms();

            hologramThread.scheduleAtFixedRate(() -> safely(this::updateVisibility), 0,
                    this.plugin.getHologramConfiguration().getUpdateVisibilityInterval() * 50L, TimeUnit.MILLISECONDS);
            hologramThread.scheduleAtFixedRate(() -> safely(this::updateWalls), 0, 50L, TimeUnit.MILLISECONDS);
        });

        final var updateTimes = CacheBuilder.newBuilder()
                .expireAfterAccess(Duration.ofMinutes(5))
                .<String, Long>build();

        hologramThread.scheduleAtFixedRate(() -> {
            final var time = System.currentTimeMillis();

            for (final var hologram : this.getHolograms()) {
                HologramData data = hologram.getData();
                if (data.hasChanges()) {
                    if (data instanceof TextHologramData) {
                        hologram.clearTextCache();
                    }

                    hologram.forceUpdate();
                    hologram.refreshForViewersInWorld();
                    data.setHasChanges(false);
                    this.plugin.getWalls().forget(hologram.getWallId()); // it may be elsewhere, or larger

                    if (data instanceof TextHologramData) {
                        updateTimes.put(hologram.getData().getName(), time);
                    }
                }
            }
        }, 50, 1000, TimeUnit.MILLISECONDS);

        hologramThread.scheduleWithFixedDelay(() -> {
            final var time = System.currentTimeMillis();

            for (final var hologram : this.getHolograms()) {
                if (hologram.getData() instanceof TextHologramData textData) {
                    final var interval = textData.getTextUpdateInterval();
                    if (interval < 1) {
                        continue; // doesn't update
                    }

                    final var lastUpdate = updateTimes.asMap().get(textData.getName());
                    if (lastUpdate != null && time < (lastUpdate + interval)) {
                        continue;
                    }

                    if (lastUpdate == null || time > (lastUpdate + interval)) {
                        // SkyHand: only the text, and only to the viewers whose text changed
                        hologram.refreshTextForViewersInWorld();
                        updateTimes.put(textData.getName(), time);
                    }
                }
            }
        }, 50, this.plugin.getHologramConfiguration().getHologramUpdateInterval(), TimeUnit.MILLISECONDS);
    }

    /**
     * SkyHand: one pass of the visibility check. Each player's position is read once per pass (not once per hologram),
     * and a hologram is only looked at closely when something may change for this player: in his world and in range,
     * or already shown to him. Same rules as {@link Hologram#forceUpdateShownStateFor(Player)}, which still does the
     * showing and hiding.
     */
    private void updateVisibility() {
        final var players = List.copyOf(Bukkit.getOnlinePlayers());
        if (players.isEmpty()) {
            return;
        }
        final int count = players.size();
        final org.bukkit.World[] worlds = new org.bukkit.World[count];
        final double[] xs = new double[count];
        final double[] ys = new double[count];
        final double[] zs = new double[count];
        for (int i = 0; i < count; i++) {
            final var location = players.get(i).getLocation();
            worlds[i] = location.getWorld();
            xs[i] = location.getX();
            ys[i] = location.getY();
            zs[i] = location.getZ();
        }

        for (final Hologram hologram : this.getHolograms()) {
            final var location = hologram.getData().getLocation();
            final var world = location.getWorld();
            final double hx = location.getX();
            final double hy = location.getY();
            final double hz = location.getZ();
            final double range = hologram.getData().getVisibilityDistance();
            final double rangeSquared = range * range;
            for (int i = 0; i < count; i++) {
                final Player player = players.get(i);
                final boolean shown = hologram.isViewer(player);
                boolean inRange = false;
                if (world != null && world == worlds[i]) {
                    final double dx = xs[i] - hx;
                    final double dy = ys[i] - hy;
                    final double dz = zs[i] - hz;
                    inRange = dx * dx + dy * dy + dz * dz <= rangeSquared;
                }
                if (!inRange) {
                    this.plugin.getWalls().forget(player.getUniqueId(), hologram.getWallId());
                }
                if (!shown && !inRange) {
                    continue; // nothing to show or hide
                }
                if (shown && inRange && hologram.meetsVisibilityConditions(player) && hologram.isWithinVisibilityDistance(player)) {
                    continue; // stays shown
                }
                hologram.forceUpdateShownStateFor(player);
            }
        }
    }

    private volatile long failedAt;

    /** SkyHand: a task that throws is never run again, and what walls hide would stay so. Said once a minute at most. */
    private void safely(final Runnable task) {
        try {
            task.run();
        } catch (final RuntimeException e) {
            final long now = System.currentTimeMillis();
            if (now - failedAt > 60_000L) {
                failedAt = now;
                plugin.getPlugin().getLogger().log(java.util.logging.Level.WARNING, "Could not update who sees the holograms", e);
            }
        }
    }

    /**
     * SkyHand: what walls just hid from a player, or are about to let him see. Twenty times a second: a hologram is there before he turns the
     * corner.
     */
    private void updateWalls() {
        for (final Player player : Bukkit.getOnlinePlayers()) {
            final int[] changes = this.plugin.getWalls().changes(player);
            if (changes.length == 0) {
                continue;
            }
            for (final Hologram hologram : this.getHolograms()) {
                for (final int id : changes) {
                    if (id == hologram.getWallId()) {
                        hologram.forceUpdateShownStateFor(player);
                    }
                }
            }
        }
    }

    /**
     * Reloads holograms by clearing the existing holograms and loading them again from the plugin's configuration.
     */
    @Override
    public void reloadHolograms() {
        this.unloadHolograms();
        this.loadHolograms();
    }

    public void unloadHolograms() {
        plugin.getHologramThread().submit(() -> {
            List<Hologram> unloaded = new ArrayList<>();

            for (final var hologram : this.getPersistentHolograms()) {
                this.holograms.remove(hologram.getName());
                unloaded.add(hologram);

                for (UUID viewer : hologram.getViewers()) {
                    Player player = Bukkit.getPlayer(viewer);
                    if (player != null) {
                        hologram.forceHideHologram(player);
                    }
                }
            }

            Bukkit.getPluginManager().callEvent(new HologramsUnloadedEvent(ImmutableList.copyOf(unloaded)));
        });
    }

    public void unloadHolograms(String world) {
        final var online = List.copyOf(Bukkit.getOnlinePlayers());

        plugin.getHologramThread().submit(() -> {
            List<Hologram> h = this.getPersistentHolograms().stream()
                    .filter(hologram -> hologram.getData().getLocation().getWorld().getName().equals(world))
                    .toList();

            plugin.getHologramStorage().saveBatch(h, false);

            for (final Hologram hologram : h) {
                this.holograms.remove(hologram.getName());
                online.forEach(hologram::forceHideHologram);
            }

            Bukkit.getPluginManager().callEvent(new HologramsUnloadedEvent(ImmutableList.copyOf(h)));
        });
    }

    /**
     * Syncs a hologram with its linked NPC, if any.
     *
     * @param hologram The hologram to sync.
     */
    public void syncHologramWithNpc(@NotNull final Hologram hologram) {
        final var linkedNpcName = hologram.getData().getLinkedNpcName();
        if (linkedNpcName == null) {
            return;
        }

        final var npc = FancyNpcsPlugin.get().getNpcManager().getNpc(linkedNpcName);
        if (npc == null) {
            return;
        }

        npc.getData().setDisplayName("<empty>");
        npc.getData().setShowInTab(false);
        npc.updateForAll();

        final var npcScale = npc.getData().getScale();

        if (hologram.getData() instanceof DisplayHologramData displayData) {
            displayData.setScale(new Vector3f(npcScale));
        }

        final var location = npc.getData().getLocation().clone().add(0, (npc.getEyeHeight() * npcScale) + (0.5 * npcScale), 0);

        if (npc.getData().getType() == EntityType.PLAYER) {
            final var poseAttr = FancyNpcsPlugin.get().getAttributeManager().getAttributeByName(npc.getData().getType(), "pose");
            if (poseAttr != null) {
                final var pose = npc.getData().getAttributes().get(poseAttr);
                if (pose != null) {
                    switch (pose.toLowerCase(Locale.ROOT)) {
                        case "sitting" -> location.subtract(0, 0.7 * npcScale, 0);
                        case "sleeping" -> location.subtract(0, 0.4 * npcScale, 0);
                        case "crouching" -> location.subtract(0, 0.1 * npcScale, 0);
                    }
                }
            }
        }

        hologram.getData().setLocation(location);
    }
}
