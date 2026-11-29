package de.oliver.fancyholograms;

import com.fancyinnovations.config.ConfigHelper;
import de.oliver.fancyholograms.api.FancyHologramsPlugin;
import de.oliver.fancyholograms.api.HologramConfiguration;
import org.bukkit.configuration.file.FileConfiguration;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * The FancyHologramsConfig class is responsible for managing the configuration of the FancyHolograms plugin.
 * It handles loading and saving hologram data, as well as providing access to various configuration settings.
 */
public final class FancyHologramsConfiguration implements HologramConfiguration {

    private static final String CONFIG_AUTOSAVE_ENABLED = "saving.autosave.enabled";
    private static final String CONFIG_AUTOSAVE_INTERVAL = "saving.autosave.interval";
    private static final String CONFIG_SAVE_ON_CHANGED = "saving.save_on_changed";
    private static final String CONFIG_LOG_LEVEL = "logging.log_level";
    private static final String CONFIG_LOG_ON_WORLD_LOAD = "logging.log_on_world_load";
    private static final String CONFIG_VERSION_NOTIFICATIONS = "logging.version_notifications";
    private static final String CONFIG_VISIBILITY_DISTANCE = "visibility_distance";
    private static final String CONFIG_REGISTER_COMMANDS = "register_commands";
    private static final String CONFIG_UPDATE_VISIBILITY_INTERVAL = "update_visibility_interval";
    private static final String CONFIG_HOLOGRAM_UPDATE_INTERVAL = "performance.hologram_update_interval_ms";
    private static final String CONFIG_CACHE_HOLOGRAM_TEXT = "performance.cache_hologram_text";
    private static final String CONFIG_REFRESH_HOLOGRAMS_ON_LOCALE_CHANGE = "refresh_holograms_on_locale_change";
    private static final String CONFIG_REPORT_ERRORS_TO_SENTRY = "report_errors_to_sentry";
    private static final String CONFIG_VERSION = "config_version";
    // SkyHand
    private static final String CONFIG_NEW_BACKGROUND = "new_holograms.background";
    private static final String CONFIG_NEW_TEXT_SHADOW = "new_holograms.text_shadow";
    private static final String CONFIG_NEW_SEE_THROUGH = "new_holograms.see_through";
    private static final String CONFIG_NEW_BILLBOARD = "new_holograms.billboard";
    private static final String CONFIG_PAGES_CLICK_COOLDOWN = "pages.click_cooldown_ms";
    private static final String CONFIG_PAGES_BOX_MIN = "pages.click_box_min_width";
    private static final String CONFIG_PAGES_BOX_MAX = "pages.click_box_max_width";
    private static final String CONFIG_PAGES_ICON_HEIGHT = "pages.icon_height";
    private static final String CONFIG_PAGES_SOUND = "pages.page_sound";
    private static final String CONFIG_PAGES_SOUND_VOLUME = "pages.page_sound_volume";
    private static final String CONFIG_PAGES_SOUND_PITCH = "pages.page_sound_pitch";
    private static final Map<String, List<String>> CONFIG_COMMENTS = Map.ofEntries(
            Map.entry(CONFIG_VERSION, List.of("Config version, do not modify.")),
            Map.entry(CONFIG_AUTOSAVE_ENABLED, List.of("Whether autosave is enabled.")),
            Map.entry(CONFIG_AUTOSAVE_INTERVAL, List.of("The interval at which autosave is performed in minutes.")),
            Map.entry(CONFIG_SAVE_ON_CHANGED, List.of("Whether the plugin should save holograms when they are changed.")),
            Map.entry(CONFIG_LOG_LEVEL, List.of("The log level for the plugin (DEBUG, INFO, WARN, ERROR).")),
            Map.entry(CONFIG_LOG_ON_WORLD_LOAD, List.of("Whether hologram loading should be logged on world loading. Disable this if you load worlds dynamically to prevent console spam.")),
            Map.entry(CONFIG_VERSION_NOTIFICATIONS, List.of("Whether the plugin should send notifications for new updates.")),
            Map.entry(CONFIG_VISIBILITY_DISTANCE, List.of("The default visibility distance for holograms.")),
            Map.entry(CONFIG_REGISTER_COMMANDS, List.of("Whether the plugin should register its commands.")),
            Map.entry(CONFIG_UPDATE_VISIBILITY_INTERVAL, List.of("The interval at which hologram visibility is updated in ticks.")),
            Map.entry(CONFIG_HOLOGRAM_UPDATE_INTERVAL, List.of("The interval at which text holograms refresh placeholder updates in milliseconds. Lower values are more responsive but use more CPU.")),
            Map.entry(CONFIG_CACHE_HOLOGRAM_TEXT, List.of("Whether processed hologram text should be cached for one second. Disable this to allow text update intervals shorter than one second, at the cost of increased CPU usage.")),
            Map.entry(CONFIG_REFRESH_HOLOGRAMS_ON_LOCALE_CHANGE, List.of("Whether the holograms will be refreshed for a player when they change their locale.")),
            Map.entry(CONFIG_NEW_BACKGROUND, List.of("Background of text holograms made by /hologram create and by conversions: transparent, default or #AARRGGBB.")),
            Map.entry(CONFIG_NEW_TEXT_SHADOW, List.of("Text shadow of new text holograms.")),
            Map.entry(CONFIG_NEW_SEE_THROUGH, List.of("Whether new text holograms are seen through blocks.")),
            Map.entry(CONFIG_NEW_BILLBOARD, List.of("Billboard of new text holograms: vertical (stands and turns towards the player), center, horizontal or fixed.")),
            Map.entry(CONFIG_PAGES_CLICK_COOLDOWN, List.of("Paged holograms: minimum time between two clicks of a player on the same hologram, in milliseconds.")),
            Map.entry(CONFIG_PAGES_BOX_MIN, List.of("Paged holograms: the click box is as wide as the text, kept between these two widths in blocks.")),
            Map.entry(CONFIG_PAGES_BOX_MAX, List.of("A wider box would catch the clicks of a player standing close to it.")),
            Map.entry(CONFIG_PAGES_ICON_HEIGHT, List.of("Paged holograms: room taken above the text by a page icon, in blocks.")),
            Map.entry(CONFIG_PAGES_SOUND, List.of("Paged holograms: sound played to the player alone when a page turns (a game sound key, the navigation sound of the SkyHand sound charter by default), empty for none.")),
            Map.entry(CONFIG_PAGES_SOUND_VOLUME, List.of("Volume of the page sound.")),
            Map.entry(CONFIG_PAGES_SOUND_PITCH, List.of("Pitch of the page sound."))
    );
    /**
     * Indicates whether autosave is enabled.
     */
    private boolean autosaveEnabled;
    /**
     * The interval at which autosave is performed.
     */
    private int autosaveInterval;
    /**
     * Indicates whether the plugin should save holograms when they are changed.
     */
    private boolean saveOnChangedEnabled;
    /**
     * The log level for the plugin.
     */
    private String logLevel;
    /**
     * Indicates whether hologram loading should be logged on world loading.
     */
    private boolean hologramLoadLogging;
    /**
     * Indicates whether version notifications are enabled or disabled.
     */
    private boolean versionNotifs;
    /**
     * The default visibility distance for holograms.
     */
    private int defaultVisibilityDistance;
    /**
     * Indicates whether commands should be registered.
     * <p>
     * This is useful for users who want to use the plugin's API only.
     */
    private boolean registerCommands;
    /**
     * The interval at which hologram visibility is updated.
     */
    private int updateVisibilityInterval;
    /**
     * The interval at which text holograms refresh dynamic text updates.
     */
    private int hologramUpdateInterval;
    /**
     * Indicates whether processed hologram text should be cached.
     */
    private boolean textCacheEnabled;
    /**
     * Whether holograms should be refreshed on player locale change.
     */
    private boolean refreshHologramsOnLocaleChange;
    private String newBackground;
    private boolean newTextShadow;
    private boolean newSeeThrough;
    private String newBillboard;
    private int pagesClickCooldown;
    private double pagesBoxMinWidth;
    private double pagesBoxMaxWidth;
    private double pagesIconHeight;
    private String pagesSound;
    private float pagesSoundVolume;
    private float pagesSoundPitch;

    private void updateChecker(@NotNull FancyHolograms plugin, @NotNull FileConfiguration config) {
        final int latestVersion = 1;
        int configVersion = (int) ConfigHelper.getOrDefault(config, CONFIG_VERSION, 0);

        if (configVersion >= latestVersion) {
            setOptions(config);
            return;
        }
        plugin.getFancyLogger().warn("Outdated config detected! Attempting to migrate previous settings to new config...");

        var oldConfig = plugin.getConfig();
        try {
            File backupFile = new File(plugin.getDataFolder(), "config_old.yml");
            oldConfig.save(backupFile);
        } catch (IOException e) {
            plugin.getFancyLogger().warn("Unable to backup config to config_old.yml:" + e);
        }


        var newConfig = plugin.getConfig();

        Map<String, Object> oldConfigValues = oldConfig.getValues(true);
        Map<String, String> keyMap = Map.of(
                "enable_autosave", CONFIG_AUTOSAVE_ENABLED,
                "autosave_interval", CONFIG_AUTOSAVE_INTERVAL,
                "save_on_changed", CONFIG_SAVE_ON_CHANGED,
                "log_level", CONFIG_LOG_LEVEL,
                "mute_version_notifications", CONFIG_VERSION_NOTIFICATIONS
        );

        oldConfigValues.forEach((key, value) -> {

            String newKey = keyMap.getOrDefault(key, null);
            if (newKey != null) {
                if (newKey.equals(CONFIG_VERSION_NOTIFICATIONS)) {
                    newConfig.set(newKey, !(Boolean) value);
                } else {
                    newConfig.set(newKey, value);
                }
                plugin.getFancyLogger().info("> CONFIG: Set option '" + key + "' to '" + value + "' from old config.");
            } else {
                plugin.getFancyLogger().warn("> CONFIG: Option '" + key + "' is deprecated/invalid! Please migrate this manually from config_old.yml");
            }
        });

        newConfig.set(CONFIG_VERSION, latestVersion);
        setOptions(newConfig);
        CONFIG_COMMENTS.forEach(config::setInlineComments);

        plugin.getFancyLogger().info("Configuration has finished migrating. Please double check your settings in config.yml.");
    }

    private void setOptions(@NotNull FileConfiguration config) {

        // saving
        autosaveEnabled = (boolean) ConfigHelper.getOrDefault(config, CONFIG_AUTOSAVE_ENABLED, true);
        autosaveInterval = (int) ConfigHelper.getOrDefault(config, CONFIG_AUTOSAVE_INTERVAL, 15);
        saveOnChangedEnabled = (boolean) ConfigHelper.getOrDefault(config, CONFIG_SAVE_ON_CHANGED, true);
        // logging
        logLevel = (String) ConfigHelper.getOrDefault(config, CONFIG_LOG_LEVEL, "INFO");
        hologramLoadLogging = (boolean) ConfigHelper.getOrDefault(config, CONFIG_LOG_ON_WORLD_LOAD, true);
        versionNotifs = (boolean) ConfigHelper.getOrDefault(config, CONFIG_VERSION_NOTIFICATIONS, true);
        // options
        defaultVisibilityDistance = (int) ConfigHelper.getOrDefault(config, CONFIG_VISIBILITY_DISTANCE, 20);
        registerCommands = (boolean) ConfigHelper.getOrDefault(config, CONFIG_REGISTER_COMMANDS, true);
        updateVisibilityInterval = (int) ConfigHelper.getOrDefault(config, CONFIG_UPDATE_VISIBILITY_INTERVAL, 20);
        hologramUpdateInterval = Math.max(10, (int) ConfigHelper.getOrDefault(config, CONFIG_HOLOGRAM_UPDATE_INTERVAL, 200));
        textCacheEnabled = (boolean) ConfigHelper.getOrDefault(config, CONFIG_CACHE_HOLOGRAM_TEXT, true);
        refreshHologramsOnLocaleChange = (boolean) ConfigHelper.getOrDefault(config, CONFIG_REFRESH_HOLOGRAMS_ON_LOCALE_CHANGE, false);

        newBackground = String.valueOf(ConfigHelper.getOrDefault(config, CONFIG_NEW_BACKGROUND, "transparent"));
        newTextShadow = (boolean) ConfigHelper.getOrDefault(config, CONFIG_NEW_TEXT_SHADOW, true);
        newSeeThrough = (boolean) ConfigHelper.getOrDefault(config, CONFIG_NEW_SEE_THROUGH, false);
        newBillboard = String.valueOf(ConfigHelper.getOrDefault(config, CONFIG_NEW_BILLBOARD, "vertical"));
        pagesClickCooldown = ((Number) ConfigHelper.getOrDefault(config, CONFIG_PAGES_CLICK_COOLDOWN, 250)).intValue();
        pagesBoxMinWidth = ((Number) ConfigHelper.getOrDefault(config, CONFIG_PAGES_BOX_MIN, 0.6)).doubleValue();
        pagesBoxMaxWidth = Math.max(pagesBoxMinWidth, ((Number) ConfigHelper.getOrDefault(config, CONFIG_PAGES_BOX_MAX, 2.0)).doubleValue());
        pagesIconHeight = ((Number) ConfigHelper.getOrDefault(config, CONFIG_PAGES_ICON_HEIGHT, 0.6)).doubleValue();
        pagesSound = String.valueOf(ConfigHelper.getOrDefault(config, CONFIG_PAGES_SOUND, "item.book.page_turn"));
        pagesSoundVolume = ((Number) ConfigHelper.getOrDefault(config, CONFIG_PAGES_SOUND_VOLUME, 0.8)).floatValue();
        pagesSoundPitch = ((Number) ConfigHelper.getOrDefault(config, CONFIG_PAGES_SOUND_PITCH, 1.0)).floatValue();
        CONFIG_COMMENTS.forEach(config::setInlineComments);

        config.set(CONFIG_REPORT_ERRORS_TO_SENTRY, null);
    }

    @Override
    public synchronized void reload(@NotNull FancyHologramsPlugin plugin) {
        FancyHolograms pluginImpl = (FancyHolograms) plugin;
        pluginImpl.reloadConfig();

        var config = pluginImpl.getConfig();
        updateChecker(pluginImpl, config);

        if (pluginImpl.isEnabled() && !plugin.getHologramThread().isShutdown()) {
            plugin.getHologramThread().submit(pluginImpl::saveConfig);
        } else {
            // Can't dispatch task if plugin is disabled
            pluginImpl.saveConfig();
        }
    }

    @Override
    public boolean isAutosaveEnabled() {
        return autosaveEnabled;
    }

    @Override
    public int getAutosaveInterval() {
        return autosaveInterval;
    }

    @Override
    public boolean isSaveOnChangedEnabled() {
        return saveOnChangedEnabled;
    }

    @Override
    public String getLogLevel() {
        return logLevel;
    }

    @Override
    public boolean isHologramLoadLogging() {
        return hologramLoadLogging;
    }

    @Override
    public boolean areVersionNotificationsEnabled() {
        return versionNotifs;
    }

    @Override
    public int getDefaultVisibilityDistance() {
        return defaultVisibilityDistance;
    }

    @Override
    public boolean isRegisterCommands() {
        return registerCommands;
    }

    @Override
    public int getUpdateVisibilityInterval() {
        return updateVisibilityInterval;
    }

    @Override
    public int getHologramUpdateInterval() {
        return hologramUpdateInterval;
    }

    @Override
    public boolean isTextCacheEnabled() {
        return textCacheEnabled;
    }

    @Override
    public boolean isRefreshHologramsOnLocaleChangeEnabled() {
        return refreshHologramsOnLocaleChange;
    }

    public String getNewHologramBackground() {
        return newBackground;
    }

    public boolean getNewHologramTextShadow() {
        return newTextShadow;
    }

    public boolean getNewHologramSeeThrough() {
        return newSeeThrough;
    }

    public String getNewHologramBillboard() {
        return newBillboard;
    }

    public int getPagesClickCooldown() {
        return pagesClickCooldown;
    }

    public double getPagesBoxMinWidth() {
        return pagesBoxMinWidth;
    }

    public double getPagesBoxMaxWidth() {
        return pagesBoxMaxWidth;
    }

    public double getPagesIconHeight() {
        return pagesIconHeight;
    }

    public String getPagesSound() {
        return pagesSound;
    }

    public float getPagesSoundVolume() {
        return pagesSoundVolume;
    }

    public float getPagesSoundPitch() {
        return pagesSoundPitch;
    }
}
