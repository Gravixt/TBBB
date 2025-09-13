package me.term4.termbridgev2.listeners.setup;

import me.term4.termbridgev2.gui.setup.HeightSettingsGUI;
import me.term4.termbridgev2.gui.setup.MapEditorGUI;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

/**
 * Handles interactions with the height settings GUI.
 */
public class HeightSettingsListener implements Listener {

    private final JavaPlugin plugin;

    public HeightSettingsListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        // Only handle clicks from players
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();

        // Check if this is our height settings GUI
        String title = event.getInventory().getTitle();
        if (title == null || !title.startsWith(ChatColor.DARK_AQUA + "Build Height: ")) {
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
        String mapName = title.substring((ChatColor.DARK_AQUA + "Build Height: ").length());

        // Handle the click based on the slot
        if (slot == 0) {
            // Clicked the info book - do nothing
            return;
        } else if (slot == 8) {
            // Back to map editor
            player.closeInventory();
            File mapFile = new File(plugin.getDataFolder(), "BridgeMaps/" + mapName + ".yml");
            player.openInventory(MapEditorGUI.createEditorGUI(player, mapName, mapFile));
            return;
        } else if (slot >= 1 && slot <= 7) {
            // Height option slots
            ItemStack clickedItem = event.getInventory().getItem(slot);
            if (clickedItem != null) {
                // The stack size represents the height value
                int height = clickedItem.getAmount();

                // Apply the height setting
                if (HeightSettingsGUI.applyHeightSetting(player, mapName, height)) {
                    // Refresh the GUI with the new setting
                    player.openInventory(HeightSettingsGUI.createHeightSettingsGUI(player, mapName));
                }
            }
        }
    }
}