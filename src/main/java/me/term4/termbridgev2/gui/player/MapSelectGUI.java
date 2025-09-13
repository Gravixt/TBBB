package me.term4.termbridgev2.gui.player;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.utils.GUIBuilder;
import me.term4.termbridgev2.config.BridgeMap;
import me.term4.termbridgev2.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * GUI for selecting a map when challenging a player to a duel.
 * COMPLETE VERSION with all required methods for DuelCommand and MapSelectListener.
 */
public class MapSelectGUI {

    private static final String INVENTORY_TITLE = ChatColor.DARK_AQUA + "Select a Map";
    private static final int GUI_SIZE = 36; // Multiple of 9

    // Store target player information to use when map is selected
    private static final Map<UUID, String> targetPlayers = new HashMap<>();

    // Store selected map for each target player
    private static final Map<UUID, String> selectedMaps = new HashMap<>();

    /**
     * Shows the map selection GUI to a player.
     * REQUIRED BY: DuelCommand
     *
     * @param player The player who will see the GUI
     * @param targetName The name of the player being challenged
     * @param mapNames Array of available map names
     * @param plugin The plugin instance
     */
    public static void openMapSelectGUI(Player player, String targetName, String[] mapNames, JavaPlugin plugin) {
        // Create inventory
        Inventory inv = Bukkit.createInventory(null, GUI_SIZE, INVENTORY_TITLE);

        // Store the target player name for this player
        targetPlayers.put(player.getUniqueId(), targetName);

        // Add header item using GUIBuilder
        inv.setItem(4, GUIBuilder.createInfoItem(
                ChatColor.GOLD + "Map Selection",
                "Select a map to duel " + ChatColor.AQUA + targetName,
                "Click on a map to challenge player"
        ));

        // Add map items
        int slot = 9; // Start after the header row
        for (String mapName : mapNames) {
            if (slot >= GUI_SIZE) break; // Safety check

            // Check if this map is visible (public or user has admin permission)
            if (!isMapVisible(mapName, player, plugin)) {
                continue;
            }

            // Create map item - MUST use Material.MAP for MapSelectListener compatibility
            ItemStack mapItem = createMapItem(mapName);
            inv.setItem(slot++, mapItem);
        }

        // Open the inventory for the player
        player.openInventory(inv);
    }

    /**
     * Gets the stored target player name for the sender.
     * REQUIRED BY: MapSelectListener
     *
     * @param uuid UUID of the player who opened the GUI
     * @return The target player name, or null if not found
     */
    public static String getTargetPlayer(UUID uuid) {
        return targetPlayers.get(uuid);
    }

    /**
     * Removes the stored target player information.
     * REQUIRED BY: MapSelectListener
     *
     * @param uuid UUID of the player
     */
    public static void removeTargetPlayer(UUID uuid) {
        targetPlayers.remove(uuid);
    }

    /**
     * Stores the selected map for a target player.
     * REQUIRED BY: DuelCommand, MapSelectListener
     *
     * @param targetId UUID of the target player
     * @param mapName The selected map name
     */
    public static void setSelectedMap(UUID targetId, String mapName) {
        selectedMaps.put(targetId, mapName);
    }

    /**
     * Gets the selected map for a target player.
     * REQUIRED BY: DuelCommand
     *
     * @param targetId UUID of the target player
     * @return The selected map name, or null if not found
     */
    public static String getSelectedMap(UUID targetId) {
        return selectedMaps.get(targetId);
    }

    /**
     * Clears the selected map for a target player.
     * Optional utility method.
     *
     * @param targetId UUID of the target player
     */
    public static void clearSelectedMap(UUID targetId) {
        selectedMaps.remove(targetId);
    }

    /**
     * Checks if a map should be visible to a player.
     *
     * @param mapName The map name
     * @param player The player
     * @param plugin The plugin instance
     * @return true if the map should be visible
     */
    private static boolean isMapVisible(String mapName, Player player, JavaPlugin plugin) {
        // Admin can see all maps
        if (player.hasPermission("termbridge.admin")) {
            return true;
        }

        File mapFile = new File(plugin.getDataFolder(), "BridgeMaps/" + mapName + ".yml");
        if (!mapFile.exists()) {
            return false;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(mapFile);
        String visibility = config.getString("visibility", "unpublished");

        // Only public maps are visible to regular players
        return visibility.equalsIgnoreCase("public");
    }

    /**
     * Creates a map selection item.
     * IMPORTANT: Must use Material.MAP for MapSelectListener to recognize it!
     *
     * @param mapName The name of the map
     * @return The created ItemStack
     */
    private static ItemStack createMapItem(String mapName) {
        // Load map to get display name
        BridgeMap map = ConfigManager.getInstance().loadBridgeMap(mapName);
        String displayName = map != null ? map.getDisplayName() : mapName;

        // MUST use Material.MAP for backward compatibility with MapSelectListener
        return GUIBuilder.createActionItem(
                Material.MAP,
                ChatColor.GREEN + displayName,
                ChatColor.YELLOW + "Click to select this map"
        );
    }

    /**
     * Creates the map selection GUI - alternative method without target.
     * Can be used for general map browsing.
     *
     * @param player The player
     * @return The created inventory
     */
    public static Inventory createMapSelectionGUI(Player player) {
        ConfigManager configManager = ConfigManager.getInstance();
        String[] mapNames = configManager.getAvailableMaps();
        JavaPlugin plugin = TermBridgeV2.getInstance();
        // Create inventory
        Inventory inv = Bukkit.createInventory(null, GUI_SIZE, INVENTORY_TITLE);

        // Check if we have a target player stored
        String targetName = targetPlayers.get(player.getUniqueId());

        // Add header info
        if (targetName != null) {
            inv.setItem(4, GUIBuilder.createInfoItem(
                    ChatColor.GOLD + "Map Selection",
                    "Choose a map to duel " + ChatColor.AQUA + targetName,
                    "Click to select a map",
                    "",
                    "Available maps: " + mapNames.length
            ));
        } else {
            inv.setItem(4, GUIBuilder.createInfoItem(
                    ChatColor.GOLD + "Map Selection",
                    "Choose a map for your duel",
                    "Click to select a map",
                    "",
                    "Available maps: " + mapNames.length
            ));
        }

        // Add map items
        int slot = 9;
        for (String mapName : mapNames) {
            if (slot >= GUI_SIZE) break;

            // Check if map is visible
            if (!isMapVisible(mapName, player, plugin)) {
                continue;
            }

            // Create map item
            ItemStack mapItem = createMapItem(mapName);
            inv.setItem(slot++, mapItem);
        }

        return inv;
    }
}