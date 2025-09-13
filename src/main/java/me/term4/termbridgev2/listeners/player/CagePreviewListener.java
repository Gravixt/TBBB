package me.term4.termbridgev2.listeners.player;

import me.term4.termbridgev2.setup.CagePreviewManager;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Listener for the improved cage preview interactions.
 * Now uses player inventory instead of a separate GUI.
 */
public class CagePreviewListener implements Listener {

    private final JavaPlugin plugin;
    private final CagePreviewManager previewManager;

    public CagePreviewListener(JavaPlugin plugin, CagePreviewManager previewManager) {
        this.plugin = plugin;
        this.previewManager = previewManager;
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();

        // Only process if player is in preview mode
        if (!previewManager.isInPreviewMode(player.getUniqueId())) {
            return;
        }

        // Only handle right clicks on items
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        ItemStack item = event.getItem();
        if (item == null) {
            return;
        }

        // Prevent block placement while in preview mode
        event.setCancelled(true);

        // Handle the preview control items
        if (item.getType() == Material.WOOL) {
            if (item.getDurability() == 14) { // Red wool
                previewManager.changePreviewColor(player, false);
            } else if (item.getDurability() == 11) { // Blue wool
                previewManager.changePreviewColor(player, true);
            }
        } else if (item.getType() == Material.BARRIER) {
            // Exit preview
            previewManager.endPreview(player);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();

        // Only process if player is in preview mode
        if (previewManager.isInPreviewMode(player.getUniqueId())) {
            // Cancel all inventory interactions while in preview mode
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();

        // Only process if player is in preview mode
        if (previewManager.isInPreviewMode(player.getUniqueId())) {
            // Cancel dropping of control items
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();

        // End preview if player logs out
        if (previewManager.isInPreviewMode(player.getUniqueId())) {
            previewManager.endPreview(player);
        }
    }
}