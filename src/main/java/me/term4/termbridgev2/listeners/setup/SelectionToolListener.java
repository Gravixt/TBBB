package me.term4.termbridgev2.listeners.setup;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import me.term4.termbridgev2.setup.EditSessionManager;
import me.term4.termbridgev2.listeners.setup.RegionSelectionListener;

/**
 * Prevents block breaking when using the selection tool.
 * Also helps display useful messages when players use the tool.
 */
public class SelectionToolListener implements Listener {

    private final RegionSelectionListener regionSelectionListener;
    private final EditSessionManager editSessionManager;

    public SelectionToolListener(RegionSelectionListener regionSelectionListener, EditSessionManager editSessionManager) {
        this.regionSelectionListener = regionSelectionListener;
        this.editSessionManager = editSessionManager;
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();

        // Check if the player is holding the selection tool
        ItemStack held = player.getItemInHand(); // 1.8 method for held item

        if (held == null || held.getType() != Material.GOLD_HOE) {
            return;
        }

        ItemMeta meta = held.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) {
            return;
        }

        // If it's the bridge selection tool, cancel the block break
        if (meta.getDisplayName().equals(ChatColor.AQUA + "Bridge Selection Tool")) {
            event.setCancelled(true);

            // Only show the "used for creating cage templates" message if they're actually creating a cage template
            if (meta.hasLore() && meta.getLore().contains(ChatColor.YELLOW + "Used for creating cage templates") &&
                    regionSelectionListener.isCreatingCageTemplate(player.getUniqueId())) {
                player.sendMessage(ChatColor.YELLOW + "Use left-click to set position 1, right-click to set position 2.");
                player.sendMessage(ChatColor.YELLOW + "Then use /cagetemplate finalize to create the template.");
            }
        }
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        ItemStack item = event.getItem();

        // Check if the player is holding the selection tool
        if (item == null || item.getType() != Material.GOLD_HOE) {
            return;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasDisplayName()) {
            return;
        }

        // If it's the bridge selection tool and player is actually editing something, don't spam help messages
        if (meta.getDisplayName().equals(ChatColor.AQUA + "Bridge Selection Tool")) {
            // Only show messages if there's no block clicked AND player is in the correct editing mode
            if (event.getClickedBlock() == null && event.getAction().name().contains("RIGHT")) {
                // Check if player is in cage template creation mode
                if (meta.hasLore() && meta.getLore().contains(ChatColor.YELLOW + "Used for creating cage templates") &&
                        regionSelectionListener.isCreatingCageTemplate(player.getUniqueId())) {
                    player.sendMessage(ChatColor.YELLOW + "Click on blocks to select a region for your cage template.");
                }
                // Check if player is in bridge map editing mode
                else if (editSessionManager.hasSession(player)) {
                    player.sendMessage(ChatColor.YELLOW + "Click on blocks to select the region for your bridge map.");
                }
                // If neither, then don't show any messages
            }
        }
    }
}