package me.term4.termbridgev2.config;

import me.term4.termbridgev2.TermBridgeV2;
import static me.term4.termbridgev2.utils.LogUtil.*;
import me.term4.termbridgev2.slime.WorldManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.*;
import java.util.logging.Level;

/**
 * Manages all bridge map configurations.
 */
public class ConfigManager {
    private static ConfigManager instance;
    private TermBridgeV2 plugin;
    private File mapsFolder;
    private Map<String, BridgeMap> registeredMaps;
    private Random random;

    /**
     * Creates a new ConfigManager.
     *
     * @param plugin The plugin instance
     */
    public ConfigManager(TermBridgeV2 plugin) {
        if (instance != null) return;
        instance = this;

        this.plugin = plugin;
        this.registeredMaps = new HashMap<>();
        this.random = new Random();

        // Create maps folder if it doesn't exist
        mapsFolder = new File(plugin.getDataFolder(), "BridgeMaps");
        if (!mapsFolder.exists()) {
            mapsFolder.mkdirs();
            info("Created BridgeMaps directory at: " + mapsFolder.getAbsolutePath());
        }

        // Create default map if none exist
        File[] mapFiles = mapsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (mapFiles == null || mapFiles.length == 0) {
            BridgeMap defaultMap = BridgeMap.createEmpty(mapsFolder, "chronon");
            if (defaultMap != null) {
                info("Created default map: chronon");
            }
        }

        // Load all maps
        loadMaps();
    }

    /**
     * Gets the ConfigManager instance.
     *
     * @return The instance
     */
    public static ConfigManager getInstance() {
        return instance;
    }

    /**
     * Loads all map configurations from the maps folder.
     */
    public void loadMaps() {
        registeredMaps.clear();

        // Make sure the directory exists
        if (!mapsFolder.exists()) {
            mapsFolder.mkdirs();
            info("Created BridgeMaps directory at: " + mapsFolder.getAbsolutePath());
        }

        File[] mapFiles = mapsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (mapFiles == null || mapFiles.length == 0) {
            warn("No map configurations found in maps folder!");
            return;
        }

        for (File file : mapFiles) {
            String mapName = file.getName().replace(".yml", "");
            try {
                // Log the exact path being loaded
                info("Loading map from file: " + file.getAbsolutePath());

                // Check if the file exists and is readable
                if (!file.exists() || !file.canRead()) {
                    warn("Cannot read map file: " + file.getAbsolutePath());
                    continue;
                }

                // Load the config to check content
                YamlConfiguration testConfig = YamlConfiguration.loadConfiguration(file);
                if (testConfig.contains("team-one.spawn.x")) {
                    double x = testConfig.getDouble("team-one.spawn.x");
                    info("Map file contains team-one.spawn.x = " + x);
                } else {
                    warn("Map file does NOT contain team-one.spawn.x");
                }

                BridgeMap map = new BridgeMap(mapName, file);
                registeredMaps.put(mapName, map);
                info("Loaded map configuration: " + mapName);
            } catch (Exception e) {
                error("Failed to load map configuration: " + mapName, e);
            }
        }
    }

    /**
     * Gets a map by name.
     *
     * @param mapName The name of the map
     * @return The map, or null if not found
     */
    public BridgeMap loadBridgeMap(String mapName) {
        Bukkit.getLogger().info("Loading bridge map: " + mapName);
        File mapFile = new File(mapsFolder, mapName + ".yml");
        if (!mapFile.exists()) {
            Bukkit.getLogger().warning("Map file does not exist: " + mapFile.getAbsolutePath());
            return null;
        }
        Bukkit.getLogger().info("Found map file at: " + mapFile.getAbsolutePath());

        // Always reload the map from file
        try {
            BridgeMap map = new BridgeMap(mapName, mapFile);
            // Update the map in the registry
            registeredMaps.put(mapName, map);
            return map;
        } catch (Exception e) {
            Bukkit.getLogger().severe("Error loading map: " + e.getMessage());
            return registeredMaps.get(mapName); // Fall back to cached version
        }
    }
    /**
     * Gets a random map.
     *
     * @return A random map, or null if no maps are available
     */
    public BridgeMap getRandomMap() {
        if (registeredMaps.isEmpty()) {
            return null;
        }

        List<BridgeMap> maps = new ArrayList<>(registeredMaps.values());
        return maps.get(random.nextInt(maps.size()));
    }

    /**
     * Creates a new map configuration.
     *
     * @param mapName The name of the map
     * @return The created map, or null if creation failed
     */
    public BridgeMap createMap(String mapName) {
        // Check if map already exists
        if (registeredMaps.containsKey(mapName)) {
            warn("Map already exists: " + mapName);
            return null;
        }

        // Make sure the directory exists
        if (!mapsFolder.exists()) {
            mapsFolder.mkdirs();
            info("Created BridgeMaps directory at: " + mapsFolder.getAbsolutePath());
        }

        // Create the map
        BridgeMap map = BridgeMap.createEmpty(mapsFolder, mapName);
        if (map != null) {
            registeredMaps.put(mapName, map);
            info("Created new map configuration: " + mapName);

            // Log the file path for debugging
            File mapFile = new File(mapsFolder, mapName + ".yml");
            info("Map file created at: " + mapFile.getAbsolutePath());

            // Verify the file exists
            if (!mapFile.exists()) {
                error("Map file was not created properly: " + mapFile.getAbsolutePath());
            }
        }

        return map;
    }

    /**
     * Deletes a map configuration.
     *
     * @param mapName The name of the map
     * @return True if deleted successfully
     */
    public boolean deleteMap(String mapName) {
        // Remove from registered maps
        BridgeMap map = registeredMaps.remove(mapName);
        if (map == null) {
            warn("Cannot delete non-existent map: " + mapName);
            return false;
        }

        // Delete the config file
        File mapFile = new File(mapsFolder, mapName + ".yml");
        if (mapFile.exists() && mapFile.delete()) {
            info("Deleted map configuration: " + mapName);
            return true;
        } else {
            warn("Failed to delete map configuration file: " + mapName);
            return false;
        }
    }

    /**
     * Gets a list of all available map names.
     *
     * @return Array of map names
     */
    public String[] getAvailableMaps() {
        return registeredMaps.keySet().toArray(new String[0]);
    }

    /**
     * Checks if a map exists.
     *
     * @param mapName The name of the map
     * @return True if the map exists
     */
    public boolean mapExists(String mapName) {
        return registeredMaps.containsKey(mapName);
    }

    /**
     * Gets the default map name from config.
     *
     * @return The default map name
     */
    public String getDefaultMapName() {
        return plugin.getConfig().getString("worlds.default_map", "chronon");
    }

    /**
     * Gets the win score from config.
     *
     * @return The win score
     */
    public int getWinScore() {
        return plugin.getConfig().getInt("gameplay.win_score", 5);
    }
}