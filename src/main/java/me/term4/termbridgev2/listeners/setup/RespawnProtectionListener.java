package me.term4.termbridgev2.listeners.setup;

import me.term4.termbridgev2.gui.setup.MapEditorGUI;
import me.term4.termbridgev2.gui.setup.RespawnProtectionGUI;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

/**
 * Listener for handling clicks in the respawn protection GUI.
 */
public class RespawnProtectionListener implements Listener {

    private final JavaPlugin plugin;
    private final RespawnProtectionGUI respawnProtectionGUI;

    public RespawnProtectionListener(JavaPlugin plugin) {
        this.plugin = plugin;
        this.respawnProtectionGUI = new RespawnProtectionGUI(plugin);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        // Only handle clicks from players
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();
        String title = event.getInventory().getTitle();

        // Check if this is our respawn protection GUI
        if (title == null || !title.startsWith(ChatColor.DARK_AQUA + "Respawn Protection: ")) {
            return;
        }

        // Cancel the click to prevent taking items
        event.setCancelled(true);

        // Extract the map name from the title
        String mapName = title.substring((ChatColor.DARK_AQUA + "Respawn Protection: ").length());

        // Get the slot that was clicked
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getInventory().getSize()) {
            return; // Clicked outside the inventory
        }

        // Handle specific button clicks
        switch (slot) {
            case 3: // Enable protection button
                handleToggleProtection(player, mapName, true);
                break;

            case 5: // Disable protection button
                handleToggleProtection(player, mapName, false);
                break;

            case 8: // Back button
                handleBackToEditor(player, mapName);
                break;
        }
    }

    /**
     * Handles toggling the respawn protection setting.
     */
    private void handleToggleProtection(Player player, String mapName, boolean enableProtection) {
        boolean success = respawnProtectionGUI.toggleRespawnProtection(player, mapName, enableProtection);

        if (success) {
            // Reopen the GUI with updated settings
            respawnProtectionGUI.openRespawnProtectionGUI(player, mapName);
        }
    }

    /**
     * Handles returning to the map editor.
     */
    private void handleBackToEditor(Player player, String mapName) {
        player.closeInventory();

        // Return to map editor
        File mapFile = new File(plugin.getDataFolder(), "BridgeMaps/" + mapName + ".yml");
        if (mapFile.exists()) {
            player.openInventory(MapEditorGUI.createEditorGUI(player, mapName, mapFile));
        } else {
            player.sendMessage(ChatColor.RED + "Could not find map file for " + mapName);
        }
    }

    /**
     * Opens the respawn protection GUI for a player.
     *
     * @param player The player
     * @param mapName The map name
     */
    public void openRespawnProtectionGUI(Player player, String mapName) {
        respawnProtectionGUI.openRespawnProtectionGUI(player, mapName);
    }
}