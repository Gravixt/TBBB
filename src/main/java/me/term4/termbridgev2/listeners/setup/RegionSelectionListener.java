package me.term4.termbridgev2.listeners.setup;

import me.term4.termbridgev2.gui.setup.MapEditorGUI;
import static me.term4.termbridgev2.utils.LogUtil.*;
import me.term4.termbridgev2.setup.EditSessionManager;
import me.term4.termbridgev2.setup.RegionSelectionManager;
import me.term4.termbridgev2.setup.RegionSelectionManager.Selection;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Handles region selection for map editing and cage templates.
 * Works with both bridge map editing and cage template creation.
 */
public class RegionSelectionListener implements Listener {

    private final RegionSelectionManager selectionManager;
    private final EditSessionManager editSessionManager;
    private final JavaPlugin plugin;

    // Track pending cage template creators
    private final Map<UUID, Boolean> cageCreators = new HashMap<>();
    // Track selection notification status
    private final Map<UUID, Boolean> selectionStatus = new HashMap<>();

    public RegionSelectionListener(RegionSelectionManager selectionManager,
                                   EditSessionManager editSessionManager,
                                   JavaPlugin plugin) {
        this.selectionManager = selectionManager;
        this.editSessionManager = editSessionManager;
        this.plugin = plugin;
    }

    /**
     * Register a player as being in cage template creation mode.
     *
     * @param playerUUID The player's UUID
     */
    public void registerCageCreator(UUID playerUUID) {
        cageCreators.put(playerUUID, true);
    }

    /**
     * Unregister a player from cage template creation mode.
     *
     * @param playerUUID The player's UUID
     */
    public void unregisterCageCreator(UUID playerUUID) {
        cageCreators.remove(playerUUID);
    }

    /**
     * Check if a player is in cage template creation mode.
     *
     * @param playerUUID The player's UUID
     * @return true if the player is creating a cage template
     */
    public boolean isCreatingCageTemplate(UUID playerUUID) {
        return cageCreators.containsKey(playerUUID);
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        // Check if the player is holding the selection tool
        if (item == null || item.getType() != Material.GOLD_HOE) {
            return;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasDisplayName() ||
                !meta.getDisplayName().equals(ChatColor.AQUA + "Bridge Selection Tool")) {
            return;
        }

        // If no clicked block, just return silently without error messages
        if (event.getClickedBlock() == null) {
            return;
        }

        // If player is in cage template creation mode, handle it separately
        if (isCreatingCageTemplate(player.getUniqueId())) {
            handleCageTemplateSelection(player, event);
            return;
        }

        // Check for active edit session - explicitly using EditSessionManager.EditSession
        EditSessionManager.EditSession session = editSessionManager.getSession(player);
        if (session == null) {
            player.sendMessage(ChatColor.RED + "You don't have an active edit session.");
            player.sendMessage(ChatColor.YELLOW + "Use /bridge edit to edit map settings.");
            return;
        }

        // Handle based on whether we're editing a region or single location
        if (session.isRegion()) {
            handleRegionSelection(player, event, session);
        } else {
            handleSingleLocationSelection(player, event, session);
        }
    }

    /**
     * Handles selection for cage template creation.
     */
    private void handleCageTemplateSelection(Player player, PlayerInteractEvent event) {
        // Make sure we're clicking a block
        if (event.getClickedBlock() == null) {
            return;
        }

        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            // Set pos1
            selectionManager.setPos1(player, event.getClickedBlock().getLocation());
            player.sendMessage(ChatColor.GREEN + "Position 1 set to " + formatLocation(event.getClickedBlock().getLocation()));
            event.setCancelled(true);
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            // Set pos2
            selectionManager.setPos2(player, event.getClickedBlock().getLocation());
            player.sendMessage(ChatColor.GREEN + "Position 2 set to " + formatLocation(event.getClickedBlock().getLocation()));
            event.setCancelled(true);

            // Check if both positions are set and notify player
            Selection sel = selectionManager.getSelection(player);
            if (sel != null && sel.isComplete()) {
                UUID playerId = player.getUniqueId();
                if (!selectionStatus.getOrDefault(playerId, false)) {
                    player.sendMessage(ChatColor.GREEN + "Selection complete! Stand where you want the cage center and type:");
                    player.sendMessage(ChatColor.AQUA + "/cagetemplate finalize");
                    selectionStatus.put(playerId, true);
                }
            }
        }
    }

    /**
     * Handles selection for a region (requires pos1 and pos2).
     */
    private void handleRegionSelection(Player player, PlayerInteractEvent event, EditSessionManager.EditSession session) {
        // Make sure we're clicking a block
        if (event.getClickedBlock() == null) {
            return;
        }

        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            // Set pos1
            selectionManager.setPos1(player, event.getClickedBlock().getLocation());
            player.sendMessage(ChatColor.GREEN + "Position 1 set to " + formatLocation(event.getClickedBlock().getLocation()));
            event.setCancelled(true);
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            // Set pos2
            selectionManager.setPos2(player, event.getClickedBlock().getLocation());
            player.sendMessage(ChatColor.GREEN + "Position 2 set to " + formatLocation(event.getClickedBlock().getLocation()));
            event.setCancelled(true);

            // Check if both positions are set
            Selection sel = selectionManager.getSelection(player);
            if (sel != null && sel.isComplete()) {
                // Save the region
                saveRegionToConfig(session.getMapName(), session.getPath(), sel.getPos1(), sel.getPos2(), player);

                // End the session and clear selection
                editSessionManager.endSession(player);
                selectionManager.clearSelection(player);
            }
        }
    }

    /**
     * Handles selection for a single location.
     */
    private void handleSingleLocationSelection(Player player, PlayerInteractEvent event, EditSessionManager.EditSession session) {
        // Make sure we're clicking a block
        if (event.getClickedBlock() == null) {
            return;
        }

        // Create a location with proper yaw and pitch from player
        Location loc = event.getClickedBlock().getLocation().clone();

        // Add 0.5 to X and Z to center the player on the block
        loc.add(0.5, 1.0, 0.5);  // Add 1.0 to Y to place player on top of the block

        // Set orientation from player's view
        loc.setYaw(player.getLocation().getYaw());
        loc.setPitch(player.getLocation().getPitch());

        // Save the location with player's orientation
        saveSingleLocationToConfig(session.getMapName(), session.getPath(), loc, player);

        // End the session
        editSessionManager.endSession(player);
        event.setCancelled(true);
    }

    /**
     * Improved method to save a region to the map configuration.
     * Now more clearly shows the status and ensures the config doesn't show as "complete" prematurely.
     */
    private void saveRegionToConfig(String mapName, String path, Location pos1, Location pos2, Player player) {
        // Make sure the BridgeMaps directory exists
        File mapsDir = new File(plugin.getDataFolder(), "BridgeMaps");
        if (!mapsDir.exists()) {
            mapsDir.mkdirs();
        }

        File mapFile = new File(plugin.getDataFolder(), "BridgeMaps/" + mapName + ".yml");

        if (!mapFile.exists()) {
            player.sendMessage(ChatColor.RED + "Map file not found for '" + mapName + "'!");
            player.sendMessage(ChatColor.YELLOW + "Try running /bridge edit " + mapName + " to recreate it.");
            return;
        }

        // Load the config
        YamlConfiguration config = YamlConfiguration.loadConfiguration(mapFile);

        // Convert path from GUI format to config format
        String configPath = convertGuiPathToConfigPath(path);

        // Log which paths are being used (helpful for debugging)
        info("Converting GUI path: " + path + " to config path: " + configPath);

        // Create a clean copy of the locations to avoid reference issues
        Location corner1 = new Location(pos1.getWorld(), pos1.getX(), pos1.getY(), pos1.getZ());
        Location corner2 = new Location(pos2.getWorld(), pos2.getX(), pos2.getY(), pos2.getZ());

        // Clear any existing corner data first to avoid partial updates
        config.set(configPath + ".cornerOne", null);
        config.set(configPath + ".cornerTwo", null);

        // Set the coordinates directly
        config.set(configPath + ".cornerOne.x", corner1.getX());
        config.set(configPath + ".cornerOne.y", corner1.getY());
        config.set(configPath + ".cornerOne.z", corner1.getZ());

        config.set(configPath + ".cornerTwo.x", corner2.getX());
        config.set(configPath + ".cornerTwo.y", corner2.getY());
        config.set(configPath + ".cornerTwo.z", corner2.getZ());

        try {
            config.save(mapFile);

            // Show more detailed success message
            player.sendMessage(ChatColor.GREEN + "Saved region " + ChatColor.YELLOW + configPath + ChatColor.GREEN +
                    " for map '" + mapName + "'!");
            player.sendMessage(ChatColor.GRAY + "Position 1: " + formatLocation(corner1));
            player.sendMessage(ChatColor.GRAY + "Position 2: " + formatLocation(corner2));
            player.sendMessage(ChatColor.YELLOW + "Use /bridge edit " + mapName + " to see updated status.");

            // Use a reference to the existing mapFile
            final File finalMapFile = mapFile; // Create a final reference for use in the lambda
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                player.openInventory(MapEditorGUI.createEditorGUI(player, mapName, finalMapFile));
            }, 20L); // 1-second delay instead of 2 ticks
            info("Saving to map file: " + mapFile.getAbsolutePath());

        } catch (IOException e) {
            e.printStackTrace();
            player.sendMessage(ChatColor.RED + "Error saving region to config!");
        }
    }

    /**
     * Improved method to save a single location to the map configuration.
     * Now more clearly shows the status and ensures the config doesn't show as "complete" prematurely.
     */
    private void saveSingleLocationToConfig(String mapName, String path, Location loc, Player player) {
        // Make sure the BridgeMaps directory exists
        File mapsDir = new File(plugin.getDataFolder(), "BridgeMaps");
        if (!mapsDir.exists()) {
            mapsDir.mkdirs();
        }

        File mapFile = new File(plugin.getDataFolder(), "BridgeMaps/" + mapName + ".yml");

        if (!mapFile.exists()) {
            player.sendMessage(ChatColor.RED + "Map file not found for '" + mapName + "'!");
            player.sendMessage(ChatColor.YELLOW + "Try running /bridge edit " + mapName + " to recreate it.");
            return;
        }

        // Load the config
        YamlConfiguration config = YamlConfiguration.loadConfiguration(mapFile);

        // Convert path from GUI format to config format
        String configPath = convertGuiPathToConfigPath(path);

        // Log which paths are being used (helpful for debugging)
        info("Converting GUI path: " + path + " to config path: " + configPath);

        // Clear any existing location data first to avoid partial updates
        config.set(configPath, null);

        // Save the location coordinates directly
        config.set(configPath + ".x", loc.getX());
        config.set(configPath + ".y", loc.getY());
        config.set(configPath + ".z", loc.getZ());
        config.set(configPath + ".yaw", loc.getYaw());
        config.set(configPath + ".pitch", loc.getPitch());

        try {
            config.save(mapFile);

            // Show more detailed success message
            player.sendMessage(ChatColor.GREEN + "Saved location " + ChatColor.YELLOW + configPath + ChatColor.GREEN +
                    " for map '" + mapName + "'!");
            player.sendMessage(ChatColor.GRAY + "Position: " + formatLocation(loc) +
                    " (Yaw: " + Math.round(loc.getYaw()) + ", Pitch: " + Math.round(loc.getPitch()) + ")");

            // Use a reference to the existing mapFile
            final File finalMapFile = mapFile; // Create a final reference for use in the lambda
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                player.openInventory(MapEditorGUI.createEditorGUI(player, mapName, finalMapFile));
            }, 20L); // 1-second delay instead of 2 ticks
        } catch (IOException e) {
            e.printStackTrace();
            player.sendMessage(ChatColor.RED + "Error saving location to config!");
        }
    }

    /**
     * Converts GUI paths to the appropriate config paths.
     * This ensures consistency between what the GUI expects and what's stored in the config file.
     *
     * @param guiPath The path used in the GUI/edit session
     * @return The corresponding path to use in the config file
     */
    private String convertGuiPathToConfigPath(String guiPath) {
        // Debugging log
        info("Converting path: " + guiPath);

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
            return guiPath.replace("team.red", "team-one").replace(".region", "");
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
            return guiPath.replace("team.blue", "team-two").replace(".region", "");
        }

        // Specific path mappings for arena, bridge, and build regions
        else if (guiPath.equals("arena.region")) {
            return "arena";
        }

        else if (guiPath.equals("bridge.region")) {
            return "constraints.bridge";
        }

        else if (guiPath.equals("build.region")) {
            return "constraints.build-area";
        }

        // Map mid.location to mid
        else if (guiPath.equals("mid.location")) {
            return "mid";
        }

        // If no specific conversion rule, use the original path
        return guiPath;
    }

    /**
     * Improved format location method to show more precise coordinates.
     */
    private String formatLocation(Location loc) {
        if (loc == null) return "null";
        return String.format("(%.2f, %.2f, %.2f)", loc.getX(), loc.getY(), loc.getZ());
    }

    /**
     * Reset the selection status for a player.
     * Called when the player finalizes or cancels a template.
     *
     * @param playerId The player UUID
     */
    public void resetSelectionStatus(UUID playerId) {
        selectionStatus.remove(playerId);
    }
}