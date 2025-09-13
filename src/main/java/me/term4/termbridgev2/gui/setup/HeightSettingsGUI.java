package me.term4.termbridgev2.gui.setup;

import me.term4.termbridgev2.utils.GUIBuilder;
import me.term4.termbridgev2.utils.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

import java.io.File;
import java.io.IOException;

/**
 * GUI for configuring bridge height settings - REFACTORED VERSION.
 */
public class HeightSettingsGUI {

    private static final int GUI_SIZE = 9;
    private static final int[] PRESET_HEIGHTS = {4, 5, 6, 7, 8, 9, 10};

    public static Inventory createHeightSettingsGUI(Player player, String mapName) {
        // Create inventory with title
        Inventory inv = Bukkit.createInventory(null, GUI_SIZE,
                ChatColor.DARK_AQUA + "Build Height: " + mapName);

        // Load map config file
        File mapFile = new File(player.getServer().getPluginManager().getPlugin("TermBridge").getDataFolder(),
                "BridgeMaps/" + mapName + ".yml");
        YamlConfiguration config = YamlConfiguration.loadConfiguration(mapFile);
        int currentHeight = config.getInt("arena.allowedBuildHeight", 7);

        // ==================== REFACTORED CODE ====================

        // 0: Add explanation item
        inv.setItem(0, GUIBuilder.createInfoItem(
                ChatColor.YELLOW + "Build Height Settings",
                "Sets how many blocks players can",
                "build above the bridge level.",
                "",
                "Current: " + currentHeight + " blocks"
        ));

        // 1-7: Add height options
        for (int i = 0; i < PRESET_HEIGHTS.length; i++) {
            int height = PRESET_HEIGHTS[i];
            boolean isSelected = (height == currentHeight);

            // Using the specialized height item creator
            inv.setItem(i + 1, GUIBuilder.createHeightItem(height, isSelected));
        }

        // 8: Back button
        inv.setItem(8, GUIBuilder.createBackButton());

        return inv;
    }

    /**
     * Applies a height setting to a map.
     * Now also uses MessageUtils for feedback.
     */
    public static boolean applyHeightSetting(Player player, String mapName, int height) {
        // Validate height
        if (height < 1 || height > 20) {
            MessageUtils.sendError(player, "Invalid height setting: " + height);
            return false;
        }

        // Load map config file
        File mapFile = new File(player.getServer().getPluginManager().getPlugin("TermBridge").getDataFolder(),
                "BridgeMaps/" + mapName + ".yml");

        if (!mapFile.exists()) {
            MessageUtils.sendError(player, "Map file not found for '" + mapName + "'!");
            return false;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(mapFile);

        // Get the bridge Y level for reference
        int bridgeYLevel = config.getInt("arena.bridgeYLevel", 93);

        // Set the allowed build height
        config.set("arena.allowedBuildHeight", height);
        config.set("arena.maxBuildHeight", bridgeYLevel + height);

        try {
            config.save(mapFile);
            MessageUtils.sendSuccess(player, "Build height set to " + height + " blocks above bridge level.");
            return true;
        } catch (IOException e) {
            e.printStackTrace();
            MessageUtils.sendError(player, "Error saving height settings!");
            return false;
        }
    }
}