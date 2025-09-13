package me.term4.termbridgev2.config;

import org.bukkit.configuration.file.YamlConfiguration;
import static me.term4.termbridgev2.utils.LogUtil.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Manages persistence of player cage template selections.
 */
public class CageSelectionConfig {
    private static JavaPlugin plugin;
    private static File configFile;
    private static YamlConfiguration config;

    // Cache for player selections to avoid frequent file operations
    private static final Map<UUID, String> cageSelections = new ConcurrentHashMap<>();

    // Default template if no selection is made
    private static final String DEFAULT_TEMPLATE = "default";

    /**
     * Initializes the cage selection config system.
     *
     * @param plugin The JavaPlugin instance
     */
    public static void initialize(JavaPlugin plugin) {
        CageSelectionConfig.plugin = plugin;
        configFile = new File(plugin.getDataFolder(), "cage_selections.yml");

        // Create config file if it doesn't exist
        if (!configFile.exists()) {
            try {
                configFile.createNewFile();
            } catch (IOException e) {
                error("Failed to create cage selections config file", e);
            }
        }

        // Load the configuration
        config = YamlConfiguration.loadConfiguration(configFile);

        // Load selections from file to cache
        loadAllSelections();
    }

    /**
     * Loads all selections from file to cache.
     */
    private static void loadAllSelections() {
        if (config == null) return;

        for (String key : config.getKeys(false)) {
            try {
                UUID playerId = UUID.fromString(key);
                String template = config.getString(key);
                if (template != null) {
                    cageSelections.put(playerId, template);
                }
            } catch (IllegalArgumentException e) {
                warn("Invalid UUID in cage selections config: " + key);
            }
        }

        info("Loaded " + cageSelections.size() + " player cage selections");
    }

    /**
     * Gets a player's selected cage template.
     *
     * @param playerId The player's UUID
     * @return The selected template name, or the default if none is selected
     */
    public static String getPlayerTemplate(UUID playerId) {
        return cageSelections.getOrDefault(playerId, DEFAULT_TEMPLATE);
    }

    /**
     * Sets a player's selected cage template.
     *
     * @param playerId The player's UUID
     * @param template The template name
     */
    public static void setPlayerTemplate(UUID playerId, String template) {
        cageSelections.put(playerId, template);

        // Save to file immediately for better reliability
        if (config != null) {
            config.set(playerId.toString(), template);
            try {
                config.save(configFile);
            } catch (IOException e) {
                warn("Failed to save cage selection for player " + playerId, e);
            }
        }
    }

    /**
     * Removes a player's data from memory when they disconnect.
     *
     * @param playerId The UUID of the player to clean up
     */
    public static void cleanupPlayer(UUID playerId) {
        // Remove from cache but don't save - their selection is already in the file
        cageSelections.remove(playerId);
    }

    /**
     * Call this on plugin disable to save any cached changes
     */
    public static void saveAllSelections() {
        if (config == null || configFile == null) return;

        // Save all cached selections to config
        for (Map.Entry<UUID, String> entry : cageSelections.entrySet()) {
            config.set(entry.getKey().toString(), entry.getValue());
        }

        // Save to file
        try {
            config.save(configFile);
            info("Saved " + cageSelections.size() + " cage selections");
        } catch (IOException e) {
            error("Failed to save cage selections", e);
        }
    }
}