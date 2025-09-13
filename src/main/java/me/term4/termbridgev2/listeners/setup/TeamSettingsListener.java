package me.term4.termbridgev2.listeners.setup;

import me.term4.termbridgev2.gui.setup.MapEditorGUI;
import static me.term4.termbridgev2.utils.LogUtil.*;
import me.term4.termbridgev2.setup.EditSessionManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;

/**
 * Handles interactions with the team settings GUI.
 */
public class TeamSettingsListener implements Listener {

    private final EditSessionManager editSessionManager;
    private final JavaPlugin plugin;

    public TeamSettingsListener(EditSessionManager editSessionManager, JavaPlugin plugin) {
        this.editSessionManager = editSessionManager;
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        // Only handle clicks from players
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();

        // Check if this is our team settings GUI
        String title = event.getInventory().getTitle();
        if (title == null || (!title.contains(" Settings: "))) {
            return;
        }

        // Cancel the click to prevent taking items
        event.setCancelled(true);

        // Determine which team we're editing
        String team;
        if (title.contains("RED")) {
            team = "team.red";
        } else if (title.contains("BLUE")) {
            team = "team.blue";
        } else {
            return; // Not a team settings GUI
        }

        // Extract the map name from the title (format: "TEAM.X Settings: mapName")
        String[] parts = title.split("Settings: ");
        if (parts.length < 2) {
            return;
        }

        String mapName = parts[1].trim();
        File mapFile = new File(plugin.getDataFolder(), "BridgeMaps/" + mapName + ".yml");

        if (!mapFile.exists()) {
            player.sendMessage(ChatColor.RED + "Map file not found!");
            player.closeInventory();
            return;
        }

        // Handle the click based on the slot
        int slot = event.getRawSlot();
        switch (slot) {
            case 0: // Respawn Location - Start selection with tool
                player.closeInventory();
                editSessionManager.startSession(player, mapName, team + ".respawn.location", false);
                player.sendMessage(ChatColor.YELLOW + "[" + team.toUpperCase() + " Respawn] Select location with the selection tool!");
                break;

            case 1: // Cage Spawn Location - Start selection with tool
                player.closeInventory();
                editSessionManager.startSession(player, mapName, team + ".cage.spawn", false);
                player.sendMessage(ChatColor.YELLOW + "[" + team.toUpperCase() + " Cage Spawn] Select location with the selection tool!");
                break;

            case 2: // Goal Region - Start selection with tool
                player.closeInventory();
                editSessionManager.startSession(player, mapName, team + ".goal.region", true);
                player.sendMessage(ChatColor.YELLOW + "[" + team.toUpperCase() + " Goal Region] Select pos1 & pos2 with the selection tool!");
                break;

            case 9: // Set Respawn at Player Position
                player.closeInventory();
                // Use the player's current position directly
                saveLocationToConfig(player, mapName, team + ".respawn.location", player.getLocation(), "respawn");
                break;

            case 10: // Set Cage at Player Position
                player.closeInventory();
                // Use the player's current position directly
                saveLocationToConfig(player, mapName, team + ".cage.spawn", player.getLocation(), "cage spawn");
                break;

            case 17: // Back to Map Editor
                player.closeInventory();
                player.openInventory(MapEditorGUI.createEditorGUI(player, mapName, mapFile));
                break;

            default:
                break;
        }
    }

    /**
     * Saves a location to the map configuration
     *
     * @param player The player
     * @param mapName The map name
     * @param path The configuration path to save at
     * @param location The location to save
     * @param locationType A human-readable location type (e.g., "respawn", "cage spawn")
     */
    private void saveLocationToConfig(Player player, String mapName, String path, Location location, String locationType) {
        File mapFile = new File(plugin.getDataFolder(), "BridgeMaps/" + mapName + ".yml");
        if (!mapFile.exists()) {
            player.sendMessage(ChatColor.RED + "Map file not found for '" + mapName + "'!");
            return;
        }

        // Load the config
        YamlConfiguration config = YamlConfiguration.loadConfiguration(mapFile);

        // Convert path from GUI format to config format
        String configPath = convertGuiPathToConfigPath(path);

        info("Converting path: " + path + " to " + configPath);

        // Save the location directly as coordinates
        config.set(configPath + ".x", location.getX());
        config.set(configPath + ".y", location.getY());
        config.set(configPath + ".z", location.getZ());
        config.set(configPath + ".yaw", location.getYaw());
        config.set(configPath + ".pitch", location.getPitch());

        try {
            config.save(mapFile);
            // Success messages
            player.sendMessage(ChatColor.GREEN + "Set " + locationType + " location at " + formatLocation(location));

            // Use a reference to the existing mapFile
            final File finalMapFile = mapFile;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (path.startsWith("team.")) {
                    String teamVar = path.startsWith("team.red") ? "team.red" : "team.blue";
                    player.openInventory(me.term4.termbridgev2.gui.setup.TeamSettingsGUI.createTeamSettingsGUI(player, mapName, teamVar));
                } else {
                    player.openInventory(MapEditorGUI.createEditorGUI(player, mapName, finalMapFile));
                }
            }, 2L);
        } catch (IOException e) {
            e.printStackTrace();
            player.sendMessage(ChatColor.RED + "Error saving location to config!");
        }
    }

    /**
     * Converts GUI paths to the appropriate config paths.
     * This ensures consistency between what the GUI expects and what's in the config.
     *
     * @param guiPath The path used in the GUI/edit session
     * @return The corresponding path to use in the config file
     */
    private String convertGuiPathToConfigPath(String guiPath) {
        // Map team.red paths to team-one
        if (guiPath.startsWith("team.red")) {
            if (guiPath.contains("respawn.location")) {
                return "team-one.spawn";
            } else if (guiPath.contains("cage.spawn")) {
                return "team-one.cage";
            } else if (guiPath.contains("goal.region")) {
                return "team-one.goal";
            }
            // General fallback for any other team.red paths
            return guiPath.replace("team.red", "team-one");
        }

        // Map team.blue paths to team-two
        else if (guiPath.startsWith("team.blue")) {
            if (guiPath.contains("respawn.location")) {
                return "team-two.spawn";
            } else if (guiPath.contains("cage.spawn")) {
                return "team-two.cage";
            } else if (guiPath.contains("goal.region")) {
                return "team-two.goal";
            }
            // General fallback for any other team.blue paths
            return guiPath.replace("team.blue", "team-two");
        }

        // If no specific conversion rule, use the original path
        return guiPath;
    }

    /**
     * Formats a location for display.
     *
     * @param loc The location
     * @return A string representation of the location
     */
    private String formatLocation(Location loc) {
        return String.format("(%.1f, %.1f, %.1f)", loc.getX(), loc.getY(), loc.getZ());
    }
}