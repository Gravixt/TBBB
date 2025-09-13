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
 * GUI for configuring team settings in a map - REFACTORED VERSION.
 */
public class TeamSettingsGUI {

    private static final int GUI_SIZE = 18;

    public static Inventory createTeamSettingsGUI(Player player, String mapName, String team) {
        // Create inventory with title
        String teamDisplayName = team.toUpperCase().replace("TEAM.", "");
        Inventory inv = Bukkit.createInventory(null, GUI_SIZE,
                ChatColor.DARK_AQUA + teamDisplayName + " Settings: " + mapName);

        // Load map config file
        File mapFile = new File(player.getServer().getPluginManager().getPlugin("TermBridge").getDataFolder(),
                "BridgeMaps/" + mapName + ".yml");
        YamlConfiguration config = YamlConfiguration.loadConfiguration(mapFile);

        // Determine team color and wool data
        ChatColor teamColor = team.contains("red") ? ChatColor.RED : ChatColor.BLUE;
        short woolData = team.contains("red") ? (short) 14 : (short) 11;

        // ==================== REFACTORED CODE ====================
        // TOP ROW: Main team settings

        // 0: Respawn Location
        inv.setItem(0, GUIBuilder.createMenuItem(
                Material.BED,
                teamColor + "Respawn Location",
                isLocationSet(config, team, "spawn") ? "Complete" : "Incomplete",
                "Select with selection tool"
        ));

        // 1: Cage Spawn Location
        inv.setItem(1, GUIBuilder.createMenuItem(
                Material.FENCE_GATE,
                teamColor + "Cage Spawn",
                isLocationSet(config, team, "cage") ? "Complete" : "Incomplete",
                "Select with selection tool"
        ));

        // 2: Goal Region
        inv.setItem(2, GUIBuilder.createMenuItem(
                Material.EMERALD_BLOCK,
                teamColor + "Goal Region",
                isGoalRegionSet(config, team) ? "Complete" : "Incomplete",
                "Select pos1 & pos2 with the selection tool"
        ));

        // 3: Team Color Display (with colored wool)
        inv.setItem(3, GUIBuilder.createMenuItem(
                Material.WOOL,
                woolData,
                teamColor + "Team " + teamDisplayName,
                "Shows team color",
                "This is the team's display color"
        ));

        // BOTTOM ROW: Action buttons

        // 9: Set Respawn Using Player Position
        inv.setItem(9, GUIBuilder.createActionItem(
                Material.COMPASS,
                teamColor + "Set Respawn at My Position",
                "Use your current position & direction",
                "For respawn location"
        ));

        // 10: Set Cage Using Player Position
        inv.setItem(10, GUIBuilder.createActionItem(
                Material.COMPASS,
                teamColor + "Set Cage at My Position",
                "Use your current position & direction",
                "For cage spawn"
        ));

        // 11: Selection Tool (if player doesn't have one)
        inv.setItem(11, GUIBuilder.createActionItem(
                Material.GOLD_SPADE,
                ChatColor.AQUA + "Get Selection Tool",
                "Click to receive the selection tool",
                "Use it to set regions"
        ));

        // 17: Back button
        inv.setItem(17, GUIBuilder.createBackButton());

        return inv;
    }

    // ==================== HELPER METHODS ====================

    /**
     * Checks if a team location is set in the config.
     */
    private static boolean isLocationSet(YamlConfiguration config, String team, String locationType) {
        String configTeam = team.equals("team.red") ? "team-one" : "team-two";
        return config.contains(configTeam + "." + locationType + ".x") &&
                config.contains(configTeam + "." + locationType + ".y") &&
                config.contains(configTeam + "." + locationType + ".z");
    }

    /**
     * Checks if a team's goal region is set in the config.
     */
    private static boolean isGoalRegionSet(YamlConfiguration config, String team) {
        String configTeam = team.equals("team.red") ? "team-one" : "team-two";
        return config.contains(configTeam + ".goal.cornerOne.x") &&
                config.contains(configTeam + ".goal.cornerOne.y") &&
                config.contains(configTeam + ".goal.cornerOne.z") &&
                config.contains(configTeam + ".goal.cornerTwo.x") &&
                config.contains(configTeam + ".goal.cornerTwo.y") &&
                config.contains(configTeam + ".goal.cornerTwo.z");
    }
}