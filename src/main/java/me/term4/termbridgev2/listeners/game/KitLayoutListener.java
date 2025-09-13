package me.term4.termbridgev2.listeners.game;

import me.term4.termbridgev2.game.KitManager;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import me.term4.termbridgev2.game.KitManager;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Listener for handling kit layout customization.
 * Tracks players in edit mode and saves their layouts when they exit.
 */
public class KitLayoutListener implements Listener {

    private final JavaPlugin plugin;
    private final Map<UUID, ItemStack[]> originalInventories = new HashMap<>();
    private final Map<UUID, ItemStack[]> originalArmor = new HashMap<>(); // Store armor separately

    /**
     * Creates a new KitLayoutListener.
     *
     * @param plugin The plugin instance
     */
    public KitLayoutListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Adds a player to editing mode.
     * Stores their original inventory AND armor to restore later.
     *
     * @param player The player
     */
    public void addPlayerEditing(Player player) {
        UUID playerId = player.getUniqueId();

        // Store their current inventory contents
        originalInventories.put(playerId, player.getInventory().getContents());

        // Store their current armor separately
        ItemStack[] armor = new ItemStack[4];
        armor[0] = player.getInventory().getHelmet();
        armor[1] = player.getInventory().getChestplate();
        armor[2] = player.getInventory().getLeggings();
        armor[3] = player.getInventory().getBoots();
        originalArmor.put(playerId, armor);
    }

    /**
     * Removes a player from editing mode.
     * Restores their original inventory AND armor.
     *
     * @param player The player
     */
    public void removePlayerEditing(Player player) {
        UUID playerId = player.getUniqueId();

        // Restore original inventory if we have it
        if (originalInventories.containsKey(playerId)) {
            player.getInventory().setContents(originalInventories.get(playerId));
            originalInventories.remove(playerId);
        }

        // Restore original armor if we have it
        if (originalArmor.containsKey(playerId)) {
            ItemStack[] armor = originalArmor.get(playerId);
            player.getInventory().setHelmet(armor[0]);
            player.getInventory().setChestplate(armor[1]);
            player.getInventory().setLeggings(armor[2]);
            player.getInventory().setBoots(armor[3]);
            originalArmor.remove(playerId);
        }

        player.updateInventory();
    }

    /**
     * Checks if a player is currently in edit mode.
     *
     * @param player The player
     * @return true if the player is in edit mode
     */
    public boolean isPlayerEditing(Player player) {
        return originalInventories.containsKey(player.getUniqueId());
    }

    /**
     * Handles when a player closes their inventory while in edit mode.
     */
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getPlayer();

        if (isPlayerEditing(player)) {
            // Save the layout
            boolean saved = KitManager.savePlayerKitLayout(player);

            if (saved) {
                player.sendMessage(ChatColor.GREEN + "Kit layout saved successfully!");
            } else {
                player.sendMessage(ChatColor.RED + "Failed to save kit layout.");
            }

            // Exit edit mode and restore original inventory
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                removePlayerEditing(player);
            }, 1L);
        }
    }

    /**
     * Handles when a player quits while in edit mode.
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();

        if (isPlayerEditing(player)) {
            // Clean up both maps
            originalInventories.remove(player.getUniqueId());
            originalArmor.remove(player.getUniqueId());
        }
    }

    // Add all the existing event handlers from the previous fix:
    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        if (isPlayerEditing(player)) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "You cannot drop items while editing your kit!");
        }
    }

    @EventHandler
    public void onPlayerPickupItem(PlayerPickupItemEvent event) {
        Player player = event.getPlayer();
        if (isPlayerEditing(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (isPlayerEditing(player)) {
            // Prevent using bow (shooting arrows)
            ItemStack item = event.getItem();
            if (item != null && item.getType() == Material.BOW) {
                event.setCancelled(true);
                player.sendMessage(ChatColor.RED + "You cannot shoot your bow while editing your kit!");
            }
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (isPlayerEditing(player)) {
            event.setCancelled(true);
            player.sendMessage(ChatColor.RED + "You cannot place blocks while editing your kit!");
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();
        if (isPlayerEditing(player)) {
            // Prevent armor removal (slots 36-39 are armor slots)
            if (event.getSlot() >= 36 && event.getSlot() <= 39) {
                event.setCancelled(true);
                player.sendMessage(ChatColor.RED + "You cannot remove your armor while editing your kit!");
            }
        }
    }
}