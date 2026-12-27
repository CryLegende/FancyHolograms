package de.oliver.fancyholograms.storage;

import de.oliver.fancyanalytics.logger.ExtendedFancyLogger;
import de.oliver.fancyholograms.FancyHolograms;
import de.oliver.fancyholograms.api.HologramStorage;
import de.oliver.fancyholograms.api.data.BlockHologramData;
import de.oliver.fancyholograms.api.data.DisplayHologramData;
import de.oliver.fancyholograms.api.data.ItemHologramData;
import de.oliver.fancyholograms.api.data.TextHologramData;
import de.oliver.fancyholograms.api.hologram.Hologram;
import de.oliver.fancyholograms.api.hologram.HologramType;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Consumer;

public class FlatFileHologramStorage implements HologramStorage {

    private static final ReadWriteLock lock = new ReentrantReadWriteLock();
    private static final File HOLOGRAMS_CONFIG_FILE = new File("plugins/FancyHolograms/holograms.yml");
    private final ExtendedFancyLogger logger;

    public FlatFileHologramStorage(ExtendedFancyLogger logger) {
        this.logger = logger;
    }

    // SkyHand: the calling thread only takes down what the hologram writes; the file is read, changed and saved on the
    // storage thread, one change after the other. Parsing it on the server thread froze the server for a tick.

    @Override
    public void saveBatch(Collection<Hologram> holograms, boolean override) {
        List<Written> written = holograms.stream().map(this::record).toList();
        update(config -> {
            if (override) {
                config.set("holograms", null);
            }
            written.forEach(hologram -> writeHologram(config, hologram));
        });

        logger.debug("Saving " + written.size() + " holograms to file (override=" + override + ")");
    }

    @Override
    public void save(Hologram hologram) {
        Written written = record(hologram);
        update(config -> writeHologram(config, written));

        logger.debug("Saving hologram " + written.name() + " to file");
    }

    @Override
    public void delete(Hologram hologram) {
        String name = hologram.getData().getName();
        update(config -> config.set("holograms." + name, null));

        logger.debug("Deleting hologram " + name + " from file");
    }

    @Override
    public Collection<Hologram> loadAll() {
        awaitWrites();
        List<Hologram> holograms = readHolograms(FlatFileHologramStorage.HOLOGRAMS_CONFIG_FILE, null);
        logger.debug("Loaded " + holograms.size() + " holograms from file");
        return holograms;
    }

    @Override
    public Collection<Hologram> loadAll(String world) {
        awaitWrites();
        List<Hologram> holograms = readHolograms(FlatFileHologramStorage.HOLOGRAMS_CONFIG_FILE, world);
        logger.debug("Loaded " + holograms.size() + " holograms from file (world=" + world + ")");
        return holograms;
    }

    /**
     * @param world The world to load the holograms from. (null for all worlds)
     */
    private List<Hologram> readHolograms(@NotNull File configFile, @Nullable String world) {
        lock.readLock().lock();
        try {
            YamlConfiguration config = YamlConfiguration.loadConfiguration(configFile);

            if (!config.isConfigurationSection("holograms")) {
                logger.warn("No holograms section found in config");
                return new ArrayList<>(0);
            }

            int configVersion = config.getInt("version", 1);
            if (configVersion != 2) {
                logger.warn("Config version is not 2, skipping loading holograms");
                logger.warn("Old config version detected, skipping loading holograms");
                return new ArrayList<>(0);
            }

            List<Hologram> holograms = new ArrayList<>();

            ConfigurationSection hologramsSection = config.getConfigurationSection("holograms");
            for (String name : hologramsSection.getKeys(false)) {
                ConfigurationSection holoSection = hologramsSection.getConfigurationSection(name);
                if (holoSection == null) {
                    logger.warn("Could not load hologram section in config");
                    continue;
                }

                if (world != null && !holoSection.getString("location.world").equals(world)) {
                    continue;
                }

                String typeName = holoSection.getString("type");
                if (typeName == null) {
                    logger.warn("HologramType was not saved");
                    continue;
                }

                HologramType type = HologramType.getByName(typeName);
                if (type == null) {
                    logger.warn("Could not parse HologramType");
                    continue;
                }

                DisplayHologramData displayData = null;
                switch (type) {
                    case TEXT -> displayData = new TextHologramData(name, new Location(null, 0, 0, 0));
                    case ITEM -> displayData = new ItemHologramData(name, new Location(null, 0, 0, 0));
                    case BLOCK -> displayData = new BlockHologramData(name, new Location(null, 0, 0, 0));
                }

                if (!displayData.read(holoSection, name)) {
                    logger.warn("Could not read hologram data - skipping hologram");
                    continue;
                }

                Hologram hologram = FancyHolograms.get().getHologramManager().create(displayData);
                holograms.add(hologram);
            }

            logger.debug("Loaded " + holograms.size() + " holograms from file");
            return holograms;
        } finally {
            lock.readLock().unlock();
        }
    }

    private Written record(Hologram hologram) {
        String name = hologram.getData().getName();
        Recorder recorder = new Recorder();
        hologram.getData().write(recorder, name);
        return new Written(name, recorder.values);
    }

    private void writeHologram(YamlConfiguration config, Written hologram) {
        @NotNull ConfigurationSection section;
        if (!config.isConfigurationSection("holograms")) {
            section = config.createSection("holograms");
        } else {
            section = Objects.requireNonNull(config.getConfigurationSection("holograms"));
        }

        ConfigurationSection holoSection = section.getConfigurationSection(hologram.name());
        if (holoSection == null) {
            holoSection = section.createSection(hologram.name());
        }

        for (Map.Entry<String, Object> value : hologram.values()) {
            holoSection.set(value.getKey(), value.getValue());
        }
        logger.debug("Wrote hologram " + hologram.name() + " to config");
    }

    private void update(Consumer<YamlConfiguration> change) {
        FancyHolograms.get().getFileStorageExecutor().execute(() -> {
            lock.writeLock().lock();
            try {
                YamlConfiguration config = new YamlConfiguration();
                if (HOLOGRAMS_CONFIG_FILE.exists()) {
                    config.load(HOLOGRAMS_CONFIG_FILE);
                }
                change.accept(config);
                config.set("version", 2);
                config.setInlineComments("version", List.of("DO NOT CHANGE"));
                config.save(HOLOGRAMS_CONFIG_FILE);
                logger.debug("Saved config to file");
            } catch (IOException | InvalidConfigurationException | RuntimeException e) {
                // An unreadable file is left as it is rather than written again without its holograms
                logger.error("Could not save " + HOLOGRAMS_CONFIG_FILE + ": " + e.getMessage());
                e.printStackTrace();
            } finally {
                lock.writeLock().unlock();
            }
        });
    }

    /** Waits for the changes asked before reading the file. */
    private void awaitWrites() {
        try {
            FancyHolograms.get().getFileStorageExecutor().submit(() -> {
            }).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException | RejectedExecutionException e) {
            logger.warn("Reading holograms without waiting for the pending saves: " + e);
        }
    }

    private record Written(String name, List<Map.Entry<String, Object>> values) {
    }

    /** Keeps what a hologram writes, nulls included, with copies of what may change afterwards. */
    private static final class Recorder extends MemoryConfiguration {
        private final List<Map.Entry<String, Object>> values = new ArrayList<>();

        @Override
        public void set(@NotNull String path, @Nullable Object value) {
            Object kept = value instanceof List<?> list ? new ArrayList<>(list) : value instanceof ItemStack item ? item.clone() : value;
            values.add(new AbstractMap.SimpleImmutableEntry<>(path, kept));
        }
    }
}
