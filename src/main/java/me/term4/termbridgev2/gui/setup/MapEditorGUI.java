package me.term4.termbridgev2.gui.setup;

import me.term4.termbridgev2.utils.GUIBuilder;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.io.File;

/**
 * GUI for editing bridge maps - FULLY COMPATIBLE VERSION.
 * Uses GUIBuilder for all item creation while maintaining exact same functionality.
 */
public class MapEditorGUI {

    private static final int GUI_SIZE = 27; // 3 rows

    /**
     * Creates the main map editor GUI.
     * Exact same method signature - fully compatible.
     *
     * @param player The player who will see the GUI
     * @param mapName The name of the map being edited
     * @param mapFile The map configuration file
     * @return The created inventory
     */
    public static Inventory createEditorGUI(Player player, String mapName, File mapFile) {
        // Create inventory with title
        Inventory inv = Bukkit.createInventory(null, GUI_SIZE, ChatColor.DARK_AQUA + "Editing: " + mapName);

        // Load existing map config
        YamlConfiguration config = YamlConfiguration.loadConfiguration(mapFile);

        // ==================== TOP ROW - Map Components ====================

        // 0: Arena Region
        inv.setItem(0, GUIBuilder.createMenuItem(
                Material.GRASS,
                ChatColor.YELLOW + "Arena Region",
                isRegionSet(config, "arena.region") ? "Complete" : "Incomplete",
                "Select pos1 & pos2 with the selection tool"
        ));

        // 1: Bridge Region
        inv.setItem(1, GUIBuilder.createMenuItem(
                Material.WOOD,
                ChatColor.YELLOW + "Bridge Region",
                isRegionSet(config, "bridge.region") ? "Complete" : "Incomplete",
                "Select pos1 & pos2 with the selection tool"
        ));

        // 2: Build Region
        inv.setItem(2, GUIBuilder.createMenuItem(
                Material.GOLD_BLOCK,
                ChatColor.YELLOW + "Build Region",
                isRegionSet(config, "build.region") ? "Complete" : "Incomplete",
                "Set where players can place blocks"
        ));

        // 3: Mid Location
        inv.setItem(3, GUIBuilder.createMenuItem(
                Material.BEACON,
                ChatColor.YELLOW + "Mid Location",
                config.contains("mid") ? "Complete" : "Incomplete",
                "Set mid to a single block location"
        ));

        // 4: Team Red Settings - with colored wool
        inv.setItem(4, GUIBuilder.createMenuItem(
                Material.WOOL,
                (short) 14, // Red wool
                ChatColor.RED + "Team Red Settings",
                isTeamSettingsComplete(config, "team.red") ? "Complete" : "Incomplete",
                "Configure red team settings"
        ));

        // 5: Team Blue Settings - with colored wool
        inv.setItem(5, GUIBuilder.createMenuItem(
                Material.WOOL,
                (short) 11, // Blue wool
                ChatColor.BLUE + "Team Blue Settings",
                isTeamSettingsComplete(config, "team.blue") ? "Complete" : "Incomplete",
                "Configure blue team settings"
        ));

        // 6: Build Height Settings
        int currentHeight = config.getInt("arena.allowedBuildHeight", 7);
        inv.setItem(6, GUIBuilder.createMenuItem(
                Material.LADDER,
                ChatColor.YELLOW + "Build Height",
                currentHeight + " blocks",
                "Set maximum build height"
        ));

        // 7: Cage Template Settings
        inv.setItem(7, GUIBuilder.createMenuItem(
                Material.IRON_FENCE,
                ChatColor.YELLOW + "Cage Template",
                config.getString("cage_template.mode", "any"),
                "Configure cage template settings"
        ));

        // 8: Ready Check
        boolean isReady = isMapReadyToPublish(config);
        inv.setItem(8, GUIBuilder.createMenuItem(
                isReady ? Material.EMERALD_BLOCK : Material.REDSTONE_BLOCK,
                isReady ? ChatColor.GREEN + "Map Ready!" : ChatColor.RED + "Map Incomplete",
                isReady ? "Ready to publish" : "Not ready",
                isReady ? "All settings configured" : "Complete all settings first"
        ));

        // ==================== ROW 2 - Actions and Settings ====================

        // 9: Respawn Protection Toggle
        boolean protectRespawn = config.getBoolean("arena.protectRespawnLocation", true);
        inv.setItem(9, GUIBuilder.createToggleItem(
                protectRespawn,
                ChatColor.GREEN + "Respawn Protection: ON",
                ChatColor.RED + "Respawn Protection: OFF",
                "Toggle whether players can build on respawn locations"
        ));

        // 10: Preview Map
        inv.setItem(10, GUIBuilder.createActionItem(
                Material.EYE_OF_ENDER,
                ChatColor.AQUA + "Preview Map",
                "Teleport to the map's world"
        ));

        // 11: Save Map Changes
        inv.setItem(11, GUIBuilder.createSaveButton());

        // 12: Map Visibility Settings
        String visibility = config.getString("visibility", "unpublished");
        Material visMaterial = visibility.equals("public") ? Material.REDSTONE_TORCH_ON : Material.REDSTONE_TORCH_OFF;
        String visColor = visibility.equals("public") ? ChatColor.GREEN + "Public" :
                visibility.equals("private") ? ChatColor.GOLD + "Private" :
                        ChatColor.RED + "Unpublished";

        inv.setItem(12, GUIBuilder.createMenuItem(
                visMaterial,
                ChatColor.YELLOW + "Visibility: " + visColor,
                "Currently " + visibility,
                "Click to change visibility"
        ));

        // ==================== ROW 3 - Bottom Row ====================

        // 26: Back button in corner
        inv.setItem(26, GUIBuilder.createBackButton());

        return inv;
    }

    /**
     * Improved method to check if a region is fully set (both cornerOne and cornerTwo).
     * EXACT SAME LOGIC - fully compatible.
     */
    private static boolean isRegionSet(YamlConfiguration config, String guiPath) {
        // Convert GUI path to config path format
        String configPath = convertGuiPathToConfigPath(guiPath);

        // Check if both corner coordinates exist AND have values
        if (!config.contains(configPath + ".cornerOne.x") ||
                !config.contains(configPath + ".cornerOne.y") ||
                !config.contains(configPath + ".cornerOne.z") ||
                !config.contains(configPath + ".cornerTwo.x") ||
                !config.contains(configPath + ".cornerTwo.y") ||
                !config.contains(configPath + ".cornerTwo.z")) {
            return false;
        }

        // Additional check to make sure none of the coordinates are using default values of 0
        // This helps identify if the coordinates were actually set by the user
        // Only apply this check to regions that should never be at 0,0,0
        if (guiPath.equals("arena.region") ||
                guiPath.equals("bridge.region") ||
                guiPath.equals("build.region") ||
                guiPath.contains("goal.region")) {

            // Check if any of the corner coordinates are suspiciously at 0
            // This might indicate a default value rather than a set value
            double x1 = config.getDouble(configPath + ".cornerOne.x");
            double y1 = config.getDouble(configPath + ".cornerOne.y");
            double z1 = config.getDouble(configPath + ".cornerOne.z");
            double x2 = config.getDouble(configPath + ".cornerTwo.x");
            double y2 = config.getDouble(configPath + ".cornerTwo.y");
            double z2 = config.getDouble(configPath + ".cornerTwo.z");

            // If all values are 0, it looks suspicious and likely wasn't set by the user
            if (x1 == 0 && y1 == 0 && z1 == 0 && x2 == 0 && y2 == 0 && z2 == 0) {
                return false;
            }
        }

        return true;
    }

    /**
     * Converts GUI paths to the appropriate config paths.
     * EXACT SAME LOGIC - fully compatible.
     */
    private static String convertGuiPathToConfigPath(String guiPath) {
        // Map team.red paths to team-one
        if (guiPath.startsWith("team.red")) {
            if (guiPath.contains("goal.region")) {
                return "team-one.goal";
            }
            return guiPath.replace("team.red", "team-one");
        }

        // Map team.blue paths to team-two
        else if (guiPath.startsWith("team.blue")) {
            if (guiPath.contains("goal.region")) {
                return "team-two.goal";
            }
            return guiPath.replace("team.blue", "team-two");
        }

        // Map specific paths
        else if (guiPath.equals("arena.region")) {
            return "arena";
        }
        else if (guiPath.equals("bridge.region")) {
            return "constraints.bridge";
        }
        else if (guiPath.equals("build.region")) {
            return "constraints.build-area";
        }

        // If no specific conversion rule, use the original path
        return guiPath;
    }

    /**
     * Gets the currently allowed build height from config.
     * EXACT SAME METHOD - fully compatible.
     */
    private static int getAllowedBuildHeight(YamlConfiguration config) {
        return config.getInt("arena.allowedBuildHeight", 7);
    }

    /**
     * Improved method to check if team settings are complete.
     * EXACT SAME LOGIC - fully compatible.
     */
    private static boolean isTeamSettingsComplete(YamlConfiguration config, String team) {
        String configTeam = team.equals("team.red") ? "team-one" : "team-two";

        // Check if spawn location exists and has coordinates
        if (!config.contains(configTeam + ".spawn.x") ||
                !config.contains(configTeam + ".spawn.y") ||
                !config.contains(configTeam + ".spawn.z")) {
            return false;
        }

        // Check if cage location exists and has coordinates
        if (!config.contains(configTeam + ".cage.x") ||
                !config.contains(configTeam + ".cage.y") ||
                !config.contains(configTeam + ".cage.z")) {
            return false;
        }

        // Check if goal region is defined
        if (!config.contains(configTeam + ".goal.cornerOne.x") ||
                !config.contains(configTeam + ".goal.cornerOne.y") ||
                !config.contains(configTeam + ".goal.cornerOne.z") ||
                !config.contains(configTeam + ".goal.cornerTwo.x") ||
                !config.contains(configTeam + ".goal.cornerTwo.y") ||
                !config.contains(configTeam + ".goal.cornerTwo.z")) {
            return false;
        }

        return true;
    }

    /**
     * Checks if the map has all required settings and is ready to be published.
     * EXACT SAME METHOD - fully compatible.
     */
    public static boolean isMapReadyToPublish(YamlConfiguration config) {
        // Check arena region
        if (!isRegionComplete(config, "arena")) {
            return false;
        }

        // Check bridge region
        if (!isRegionComplete(config, "constraints.bridge")) {
            return false;
        }

        // Check build area
        if (!isRegionComplete(config, "constraints.build-area")) {
            return false;
        }

        // Check mid location
        if (!config.contains("mid.x") ||
                !config.contains("mid.y") ||
                !config.contains("mid.z")) {
            return false;
        }

        // Check team one settings
        if (!config.contains("team-one.spawn.x") ||
                !config.contains("team-one.spawn.y") ||
                !config.contains("team-one.spawn.z") ||
                !config.contains("team-one.cage.x") ||
                !config.contains("team-one.cage.y") ||
                !config.contains("team-one.cage.z") ||
                !isRegionComplete(config, "team-one.goal")) {
            return false;
        }

        // Check team two settings
        if (!config.contains("team-two.spawn.x") ||
                !config.contains("team-two.spawn.y") ||
                !config.contains("team-two.spawn.z") ||
                !config.contains("team-two.cage.x") ||
                !config.contains("team-two.cage.y") ||
                !config.contains("team-two.cage.z") ||
                !isRegionComplete(config, "team-two.goal")) {
            return false;
        }

        return true;
    }

    /**
     * Updates the visibility status of a map.
     * EXACT SAME METHOD - fully compatible.
     *
     * @param config The map configuration
     * @param newStatus The new visibility status (public, private, unpublished)
     */
    public static void updateMapVisibility(YamlConfiguration config, String newStatus) {
        config.set("visibility", newStatus.toLowerCase());
    }

    /**
     * Helper method to check if a specific region is completely configured.
     * EXACT SAME METHOD - fully compatible.
     */
    private static boolean isRegionComplete(YamlConfiguration config, String configPath) {
        if (!config.contains(configPath + ".cornerOne.x") ||
                !config.contains(configPath + ".cornerOne.y") ||
                !config.contains(configPath + ".cornerOne.z") ||
                !config.contains(configPath + ".cornerTwo.x") ||
                !config.contains(configPath + ".cornerTwo.y") ||
                !config.contains(configPath + ".cornerTwo.z")) {
            return false;
        }
        return true;
    }
}