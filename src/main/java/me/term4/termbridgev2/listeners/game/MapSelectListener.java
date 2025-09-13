package me.term4.termbridgev2.listeners.game;

import me.term4.termbridgev2.gui.player.MapSelectGUI;
import static me.term4.termbridgev2.utils.LogUtil.*;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Handles interactions with the map selection GUI.
 */
public class MapSelectListener implements Listener {

    private final JavaPlugin plugin;

    public MapSelectListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();
        String title = event.getInventory().getTitle();

        // Check if this is our map selection GUI
        if (!title.equals(ChatColor.DARK_AQUA + "Select a Map")) {
            return;
        }

        // Cancel the event to prevent taking items
        event.setCancelled(true);

        // Check if a valid item was clicked
        if (event.getCurrentItem() == null || event.getCurrentItem().getType() == Material.AIR) {
            return;
        }

        // Only handle map items (MAP material)
        ItemStack clicked = event.getCurrentItem();
        if (clicked.getType() == Material.MAP && clicked.hasItemMeta() && clicked.getItemMeta().hasDisplayName()) {
            // Get the map name (without the color code)
            String mapName = ChatColor.stripColor(clicked.getItemMeta().getDisplayName());

            // Get the target player name
            String targetName = MapSelectGUI.getTargetPlayer(player.getUniqueId());

            if (targetName != null) {
                // Log for debugging
                // info("Map selected: " + mapName + " for target: " + targetName);

                // Get target player UUID for storing the selected map
                Player targetPlayer = Bukkit.getPlayer(targetName);
                if (targetPlayer != null) {
                    // Store the selected map for this duel
                    MapSelectGUI.setSelectedMap(targetPlayer.getUniqueId(), mapName);
                    // info("Stored selected map " + mapName + " for target UUID: " + targetPlayer.getUniqueId());
                }

                // Close the inventory
                player.closeInventory();

                // Execute the duel command directly
                Bukkit.dispatchCommand(player, "duel " + targetName + " " + mapName);

                // Clean up the stored target
                MapSelectGUI.removeTargetPlayer(player.getUniqueId());
            } else {
                player.sendMessage(ChatColor.RED + "Error: Target player not found.");
                player.closeInventory();

                // Add debug log
                warn("Target player not found for " + player.getName() + " in MapSelectListener");
            }
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getPlayer();
        String title = event.getInventory().getTitle();

        // Check if this is our map selection GUI
        if (title.equals(ChatColor.DARK_AQUA + "Select a Map")) {
            // Clean up the stored target player
            String targetName = MapSelectGUI.getTargetPlayer(player.getUniqueId());
            if (targetName != null) {
                // info("Cleaning up target player data for " + player.getName() + " on inventory close");
                MapSelectGUI.removeTargetPlayer(player.getUniqueId());
            }
        }
    }
}