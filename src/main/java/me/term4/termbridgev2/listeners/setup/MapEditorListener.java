package me.term4.termbridgev2.listeners.setup;

import me.term4.termbridgev2.gui.setup.HeightSettingsGUI;
import me.term4.termbridgev2.gui.setup.MapEditorGUI;
import me.term4.termbridgev2.gui.setup.TeamSettingsGUI;
import me.term4.termbridgev2.setup.EditSessionManager;
import me.term4.termbridgev2.slime.WorldManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;

/**
 * Handles interactions with the map editor GUI.
 */
public class MapEditorListener implements Listener {

    private final EditSessionManager editSessionManager;
    private final JavaPlugin plugin;
    private final RespawnProtectionListener respawnProtectionListener;
    private final WorldManager worldManager;

    public MapEditorListener(EditSessionManager editSessionManager, JavaPlugin plugin,
                             RespawnProtectionListener respawnProtectionListener) {
        this.editSessionManager = editSessionManager;
        this.plugin = plugin;
        this.respawnProtectionListener = respawnProtectionListener;
        this.worldManager = WorldManager.getInstance();
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        // Only handle clicks from players
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();

        // Check if this is our map editor GUI
        String title = event.getInventory().getTitle();
        if (title == null || !title.startsWith(ChatColor.DARK_AQUA + "Editing: ")) {
            return;
        }

        // Cancel the click to prevent taking items
        event.setCancelled(true);

        // Get the slot that was clicked
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getInventory().getSize()) {
            return; // Clicked outside the inventory
        }

        // Extract the map name from the title
        String mapName = title.substring((ChatColor.DARK_AQUA + "Editing: ").length());
        File mapFile = new File(plugin.getDataFolder(), "BridgeMaps/" + mapName + ".yml");
        YamlConfiguration config = YamlConfiguration.loadConfiguration(mapFile);

        // Handle the click based on the slot
        switch (slot) {
            case 0: // Arena Region
                player.closeInventory();
                editSessionManager.startSession(player, mapName, "arena.region", true);
                player.sendMessage(ChatColor.YELLOW + "[Arena Region] Select pos1 & pos2 with the selection tool!");
                break;

            case 1: // Bridge Region
                player.closeInventory();
                editSessionManager.startSession(player, mapName, "bridge.region", true);
                player.sendMessage(ChatColor.YELLOW + "[Bridge Region] Select pos1 & pos2 with the selection tool!");
                break;

            case 2: // Build Region
                player.closeInventory();
                editSessionManager.startSession(player, mapName, "build.region", true);
                player.sendMessage(ChatColor.YELLOW + "[Build Region] Select pos1 & pos2 with the selection tool!");
                break;

            case 3: // Mid Location
                player.closeInventory();
                editSessionManager.startSession(player, mapName, "mid.location", false);
                player.sendMessage(ChatColor.YELLOW + "[Mid Location] Select a single block or stand where you want mid!");
                break;

            case 4: // Team Red Settings
                player.closeInventory();
                player.openInventory(TeamSettingsGUI.createTeamSettingsGUI(player, mapName, "team.red"));
                break;

            case 5: // Team Blue Settings
                player.closeInventory();
                player.openInventory(TeamSettingsGUI.createTeamSettingsGUI(player, mapName, "team.blue"));
                break;

            case 6: // Build Height Settings
                player.closeInventory();
                player.openInventory(HeightSettingsGUI.createHeightSettingsGUI(player, mapName));
                break;

            case 8: // Close Editor
                player.closeInventory();
                player.sendMessage(ChatColor.GREEN + "Closed map editor for '" + mapName + "'.");
                break;

            case 9: // Respawn Protection Settings
                player.closeInventory();
                respawnProtectionListener.openRespawnProtectionGUI(player, mapName);
                break;

            case 10: // Preview Map - uses SlimeWorldManager directly instead of Multiverse
                player.closeInventory();
                previewMap(player, mapName);
                break;

            case 11: // Save Map Changes
                player.closeInventory();
                saveMapChanges(player, mapName);
                break;

            case 12: // Map Visibility Settings
                player.closeInventory();
                toggleMapVisibility(player, mapName);
                break;

            default:
                break;
        }
    }

    /**
     * Toggles the map visibility between public, private, and unpublished
     * Updated to prevent data loss when changing visibility
     *
     * @param player The player changing the visibility
     * @param mapName The name of the map
     */
    private void toggleMapVisibility(Player player, String mapName) {
        // Open the file directly
        File mapFile = new File(plugin.getDataFolder(), "BridgeMaps/" + mapName + ".yml");

        if (!mapFile.exists()) {
            player.sendMessage(ChatColor.RED + "Map file not found!");
            return;
        }

        // Use a separate method to change just the visibility setting
        boolean success = setMapVisibility(mapFile, player, mapName);

        if (success) {
            // Reload the file and reopen GUI
            player.openInventory(MapEditorGUI.createEditorGUI(player, mapName, mapFile));
        }
    }

    /**
     * Helper method to safely change only the visibility setting
     */
    private boolean setMapVisibility(File mapFile, Player player, String mapName) {
        try {
            // Read the file as a string
            java.nio.file.Path path = mapFile.toPath();
            String content = new String(java.nio.file.Files.readAllBytes(path));

            // Determine the next visibility state
            String currentVisibility = "unpublished"; // Default

            if (content.contains("visibility: public")) {
                currentVisibility = "public";
            } else if (content.contains("visibility: private")) {
                currentVisibility = "private";
            } else if (content.contains("visibility: unpublished")) {
                currentVisibility = "unpublished";
            }

            // Determine next state
            String newVisibility;
            switch (currentVisibility) {
                case "unpublished":
                    newVisibility = "private";
                    break;
                case "private":
                    // Check if map is ready to be public
                    YamlConfiguration config = YamlConfiguration.loadConfiguration(mapFile);
                    if (MapEditorGUI.isMapReadyToPublish(config)) {
                        newVisibility = "public";
                    } else {
                        player.sendMessage(ChatColor.RED + "Map is not fully configured and cannot be made public!");
                        player.sendMessage(ChatColor.RED + "Complete all required settings first.");
                        return false;
                    }
                    break;
                case "public":
                    newVisibility = "unpublished";
                    break;
                default:
                    newVisibility = "unpublished";
                    break;
            }

            // Replace just the visibility line without changing the rest of the file
            String updatedContent;
            if (content.contains("visibility: ")) {
                updatedContent = content.replaceAll("visibility: \\w+", "visibility: " + newVisibility);
            } else {
                // If visibility doesn't exist yet, add it at the end
                updatedContent = content + "\nvisibility: " + newVisibility;
            }

            // Write back to the file
            java.nio.file.Files.write(path, updatedContent.getBytes());

            player.sendMessage(ChatColor.GREEN + "Map '" + mapName + "' visibility set to: " +
                    ChatColor.GOLD + newVisibility.toUpperCase());

            return true;
        } catch (IOException e) {
            player.sendMessage(ChatColor.RED + "Failed to update map visibility: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Previews a map by teleporting the player to its template world and giving them tools
     * Uses SlimeWorldManager directly instead of Multiverse
     *
     * @param player The player
     * @param mapName The name of the map to preview
     */
    private void previewMap(Player player, String mapName) {
        // Check if template exists first
        if (!worldManager.templateExists(mapName)) {
            player.sendMessage(ChatColor.RED + "Template world does not exist!");
            player.sendMessage(ChatColor.YELLOW + "Create it with: /bridge createtemplate " + mapName);
            return;
        }

        // Check if the player is already in the correct world
        if (player.getWorld().getName().equals(mapName)) {
            player.sendMessage(ChatColor.GREEN + "You are already in the template world!");

            // Still give them the selection tool if they need it
            if (!playerHasSelectionTool(player)) {
                giveSelectionTool(player);
                player.sendMessage(ChatColor.GREEN + "Selection tool provided for editing.");
            }
            return;
        }

        // Use the method to load and generate the world if not already loaded
        player.sendMessage(ChatColor.YELLOW + "Loading map template world...");
        org.bukkit.World world = Bukkit.getWorld(mapName);

        if (world == null) {
            try {
                // Use WorldManager to load and generate the world
                worldManager.loadTemplateWorldAndGenerate(mapName);
                world = Bukkit.getWorld(mapName);

                if (world == null) {
                    player.sendMessage(ChatColor.RED + "Failed to load template world.");
                    return;
                }
            } catch (Exception e) {
                player.sendMessage(ChatColor.RED + "Error loading template world: " + e.getMessage());
                return;
            }
        }

        // Get spawn location - use a safe approach that works in 1.8
        Location spawnLoc = world.getSpawnLocation();

        // Teleport player to the world
        player.teleport(spawnLoc);
        player.sendMessage(ChatColor.GREEN + "Teleported to template world: " + mapName);

        // Give them the selection tool
        giveSelectionTool(player);
    }

    /**
     * Checks if a player already has a selection tool
     *
     * @param player The player to check
     * @return true if the player has a selection tool
     */
    private boolean playerHasSelectionTool(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == Material.GOLD_HOE &&
                    item.hasItemMeta() && item.getItemMeta().hasDisplayName() &&
                    item.getItemMeta().getDisplayName().equals(ChatColor.AQUA + "Bridge Selection Tool")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Gives the player a selection tool if they don't already have one
     *
     * @param player The player to give the tool to
     */
    private void giveSelectionTool(Player player) {
        // Check if player already has the tool FIRST
        if (playerHasSelectionTool(player)) {
            // Don't give duplicate
            return;
        }

        ItemStack tool = new ItemStack(Material.GOLD_HOE);
        ItemMeta meta = tool.getItemMeta();

        meta.setDisplayName(ChatColor.AQUA + "Bridge Selection Tool");
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Left-click: Set position 1",
                ChatColor.GRAY + "Right-click: Set position 2"
        ));

        // Add enchantment glint
        meta.addEnchant(Enchantment.DURABILITY, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);

        tool.setItemMeta(meta);
        player.getInventory().addItem(tool);
    }

    /**
     * Saves changes to the map template world
     *
     * @param player The player
     * @param mapName The name of the map
     */
    private void saveMapChanges(Player player, String mapName) {
        player.sendMessage(ChatColor.YELLOW + "Saving map template...");

        boolean success = worldManager.saveTemplateWorld(mapName);
        if (success) {
            player.sendMessage(ChatColor.GREEN + "Map template saved successfully!");
        } else {
            player.sendMessage(ChatColor.RED + "Failed to save map template!");
        }
    }
}