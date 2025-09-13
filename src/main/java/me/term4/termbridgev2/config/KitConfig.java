package me.term4.termbridgev2.config;

import me.term4.termbridgev2.game.KitManager.ItemData;
import static me.term4.termbridgev2.utils.LogUtil.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages player kit layout preferences with simplified storage.
 */
public class KitConfig {

    private static JavaPlugin plugin;
    private static File playerDataFolder;

    // Cache of player layouts to avoid frequent file operations
    private static final Map<UUID, Map<Integer, ItemData>> playerLayouts = new ConcurrentHashMap<>();

    // Default layout to use if a player has no saved layout
    private static final Map<Integer, ItemData> DEFAULT_LAYOUT = new HashMap<>();

    static {
        DEFAULT_LAYOUT.put(0, new ItemData("SWORD", 1));
        DEFAULT_LAYOUT.put(1, new ItemData("BOW", 1));
        DEFAULT_LAYOUT.put(2, new ItemData("PICKAXE", 1));
        DEFAULT_LAYOUT.put(3, new ItemData("BLOCKS", 64));
        DEFAULT_LAYOUT.put(4, new ItemData("BLOCKS", 64));
        DEFAULT_LAYOUT.put(5, new ItemData("GOLDEN_APPLE", 8));
        DEFAULT_LAYOUT.put(8, new ItemData("ARROW", 1));
    }

    /**
     * Initializes the KitConfig with the plugin instance.
     *
     * @param plugin The JavaPlugin instance
     */
    public static void initialize(JavaPlugin plugin) {
        KitConfig.plugin = plugin;
        playerDataFolder = new File(plugin.getDataFolder(), "PlayerData");

        if (!playerDataFolder.exists()) {
            playerDataFolder.mkdirs();
        }
    }

    /**
     * Gets a player's kit layout.
     *
     * @param player The player
     * @return The kit layout
     */
    public static Map<Integer, ItemData> getPlayerKitLayout(Player player) {
        UUID playerId = player.getUniqueId();

        // Return cached layout if available
        if (playerLayouts.containsKey(playerId)) {
            return copyLayout(playerLayouts.get(playerId));
        }

        // Load from file
        Map<Integer, ItemData> layout = loadPlayerLayout(playerId);

        // If empty, use default
        if (layout.isEmpty()) {
            layout = copyLayout(DEFAULT_LAYOUT);
        }

        // Cache for future use
        playerLayouts.put(playerId, layout);

        return copyLayout(layout);
    }

    /**
     * Saves a player's kit layout.
     *
     * @param player The player
     * @param layout The layout to save
     * @return true if successful
     */
    public static boolean savePlayerKitLayout(Player player, Map<Integer, ItemData> layout) {
        UUID playerId = player.getUniqueId();

        // Update cache
        playerLayouts.put(playerId, copyLayout(layout));

        // Save to file
        return savePlayerLayout(playerId, layout);
    }

    /**
     * Resets a player's kit layout to the default.
     *
     * @param player The player
     * @return true if successful
     */
    public static boolean resetPlayerLayout(Player player) {
        UUID playerId = player.getUniqueId();

        // Update cache with default
        Map<Integer, ItemData> defaultLayout = copyLayout(DEFAULT_LAYOUT);
        playerLayouts.put(playerId, defaultLayout);

        // Save to file
        return savePlayerLayout(playerId, defaultLayout);
    }

    /**
     * Removes a player's data from memory when they disconnect.
     *
     * @param playerId The UUID of the player to clean up
     */
    public static void cleanupPlayer(UUID playerId) {
        // Save their layout first if it's in cache
        if (playerLayouts.containsKey(playerId)) {
            Map<Integer, ItemData> layout = playerLayouts.get(playerId);
            savePlayerLayout(playerId, layout);
        }

        // Remove from cache
        playerLayouts.remove(playerId);
    }

    /**
     * Saves all cached layouts on plugin disable
     */
    public static void saveAllLayouts() {
        for (Map.Entry<UUID, Map<Integer, ItemData>> entry : playerLayouts.entrySet()) {
            savePlayerLayout(entry.getKey(), entry.getValue());
        }
        info("Saved " + playerLayouts.size() + " kit layouts");
    }

    /**
     * Creates a deep copy of a layout.
     *
     * @param original The original layout
     * @return A copy of the layout
     */
    private static Map<Integer, ItemData> copyLayout(Map<Integer, ItemData> original) {
        Map<Integer, ItemData> copy = new HashMap<>();

        for (Map.Entry<Integer, ItemData> entry : original.entrySet()) {
            copy.put(entry.getKey(), new ItemData(entry.getValue().getType(), entry.getValue().getAmount()));
        }

        return copy;
    }

    /**
     * Loads a player's layout from file.
     *
     * @param playerId The player's UUID
     * @return The loaded layout
     */
    private static Map<Integer, ItemData> loadPlayerLayout(UUID playerId) {
        Map<Integer, ItemData> layout = new HashMap<>();

        File playerFile = getPlayerFile(playerId);
        if (!playerFile.exists()) {
            return layout;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(playerFile);
        ConfigurationSection kitSection = config.getConfigurationSection("kit_layout");

        if (kitSection == null) {
            return layout;
        }

        Set<String> keys = kitSection.getKeys(false);
        for (String key : keys) {
            try {
                int slot = Integer.parseInt(key);

                ConfigurationSection itemSection = kitSection.getConfigurationSection(key);
                if (itemSection != null) {
                    String type = itemSection.getString("type");
                    int amount = itemSection.getInt("amount", 1);

                    if (type != null) {
                        layout.put(slot, new ItemData(type, amount));
                    }
                }
            } catch (NumberFormatException e) {
                // Skip invalid keys
                warn("Invalid slot key in kit layout for player " + playerId + ": " + key);
            }
        }

        return layout;
    }

    /**
     * Saves a player's layout to file.
     *
     * @param playerId The player's UUID
     * @param layout The layout to save
     * @return true if successful
     */
    private static boolean savePlayerLayout(UUID playerId, Map<Integer, ItemData> layout) {
        File playerFile = getPlayerFile(playerId);
        YamlConfiguration config;

        if (playerFile.exists()) {
            config = YamlConfiguration.loadConfiguration(playerFile);
        } else {
            config = new YamlConfiguration();
        }

        // Clear existing layout
        config.set("kit_layout", null);

        // Create new section
        ConfigurationSection kitSection = config.createSection("kit_layout");

        // Save each item
        for (Map.Entry<Integer, ItemData> entry : layout.entrySet()) {
            int slot = entry.getKey();
            ItemData data = entry.getValue();

            ConfigurationSection itemSection = kitSection.createSection(String.valueOf(slot));
            itemSection.set("type", data.getType());
            itemSection.set("amount", data.getAmount());
        }

        try {
            config.save(playerFile);
            return true;
        } catch (IOException e) {
            error("Failed to save kit layout for player " + playerId);
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Gets the player's data file.
     *
     * @param playerId The player's UUID
     * @return The player file
     */
    private static File getPlayerFile(UUID playerId) {
        return new File(playerDataFolder, playerId.toString() + ".yml");
    }
}