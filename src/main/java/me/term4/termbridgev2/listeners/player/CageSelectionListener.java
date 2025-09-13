package me.term4.termbridgev2.listeners.player;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.config.CageSelectionConfig;
import me.term4.termbridgev2.gui.player.CageSelectionGUI;
import me.term4.termbridgev2.setup.CagePreviewManager;
import me.term4.termbridgev2.setup.CageTemplateManager;
import me.term4.termbridgev2.utils.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Handles interactions with the cage selection GUI - SAFE VERSION.
 * Fixed to prevent crashes when closing preview GUI.
 */
public class CageSelectionListener implements Listener {

    private final TermBridgeV2 plugin;
    private final CageTemplateManager templateManager;
    private final CagePreviewManager previewManager;

    public CageSelectionListener(TermBridgeV2 plugin) {
        this.plugin = plugin;
        this.templateManager = plugin.getCageTemplateManager();
        this.previewManager = plugin.getCagePreviewManager();
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();

        // Null check for inventory
        if (event.getInventory() == null) {
            return;
        }

        String title = event.getInventory().getTitle();

        // Null check for title
        if (title == null) {
            return;
        }

        // Check if this is our cage selection GUI
        if (title.equals(ChatColor.DARK_AQUA + "Select a Cage")) {
            handleCageSelectionClick(event, player);
        }
        // Check if this is the cage preview GUI
        else if (title.startsWith(ChatColor.DARK_AQUA + "Preview: ")) {
            handleCagePreviewClick(event, player);
        }
    }

    /**
     * Handles clicks in the main cage selection GUI.
     */
    private void handleCageSelectionClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) {
            return;
        }

        int slot = event.getRawSlot();

        // Check if clicked outside the inventory
        if (slot < 0 || slot >= event.getInventory().getSize()) {
            return;
        }

        // Get the item's display name
        if (!clicked.hasItemMeta() || !clicked.getItemMeta().hasDisplayName()) {
            return;
        }

        String itemName = ChatColor.stripColor(clicked.getItemMeta().getDisplayName());

        // Handle close button
        if (clicked.getType() == Material.BARRIER && itemName.equals("Close")) {
            player.closeInventory();
            return;
        }

        // Handle preview mode button
        if (clicked.getType() == Material.EYE_OF_ENDER && itemName.contains("Preview Mode")) {
            MessageUtils.sendInfo(player, "Right-click a cage to preview it before selecting!");
            return;
        }

        // Handle reset to default button
        if (clicked.getType() == Material.PAPER && itemName.contains("Reset to Default")) {
            CageSelectionConfig.setPlayerTemplate(player.getUniqueId(), "default");
            MessageUtils.sendSuccess(player, "Cage reset to default!");

            // Refresh the GUI
            player.openInventory(CageSelectionGUI.createCageSelectionGUI(player, templateManager));
            return;
        }

        // Handle cage selection
        if (clicked.getType() == Material.IRON_FENCE || clicked.getType() == Material.GOLD_BLOCK) {
            handleCageSelection(player, itemName, event);
        }
    }

    /**
     * Handles cage selection from the GUI.
     */
    private void handleCageSelection(Player player, String cageName, InventoryClickEvent event) {
        // Check if this was a right-click (preview)
        if (event.isRightClick()) {
            // Close inventory first to avoid conflicts
            player.closeInventory();

            // Start preview mode with a delay to ensure inventory is closed
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (previewManager.startPreview(player, cageName)) {
                    MessageUtils.sendInfo(player, "Previewing cage: " + ChatColor.AQUA + cageName);

                    // Open the preview control GUI after a short delay
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        player.openInventory(CageSelectionGUI.createCagePreviewGUI(player, cageName));
                    }, 10L); // Half second delay
                } else {
                    MessageUtils.sendError(player, "Failed to start cage preview!");

                    // Reopen selection GUI
                    player.openInventory(CageSelectionGUI.createCageSelectionGUI(player, templateManager));
                }
            }, 5L); // Quarter second delay
        }
        // Left-click (select)
        else if (event.isLeftClick()) {
            // Check if player has permission for this cage
            if (!player.hasPermission("termbridge.admin") && !templateManager.isTemplatePublic(cageName)) {
                MessageUtils.sendError(player, "You don't have permission to use this cage!");
                return;
            }

            // Save the selection
            CageSelectionConfig.setPlayerTemplate(player.getUniqueId(), cageName);
            MessageUtils.sendSuccess(player, "Selected cage: " + ChatColor.GREEN + cageName);

            // Play a success sound
            player.playSound(player.getLocation(), org.bukkit.Sound.LEVEL_UP, 1.0f, 1.0f);

            // Refresh the GUI to show the new selection
            player.openInventory(CageSelectionGUI.createCageSelectionGUI(player, templateManager));
        }
    }

    /**
     * Handles clicks in the cage preview GUI.
     */
    private void handleCagePreviewClick(InventoryClickEvent event, Player player) {
        event.setCancelled(true);

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) {
            return;
        }

        if (!clicked.hasItemMeta() || !clicked.getItemMeta().hasDisplayName()) {
            return;
        }

        String itemName = ChatColor.stripColor(clicked.getItemMeta().getDisplayName());

        // Extract cage name from title safely
        String title = event.getInventory().getTitle();
        if (!title.startsWith(ChatColor.DARK_AQUA + "Preview: ")) {
            return;
        }

        String cageName = title.substring((ChatColor.DARK_AQUA + "Preview: ").length());

        // Handle select button
        if (clicked.getType() == Material.EMERALD && itemName.contains("Select This Cage")) {
            // Close inventory first
            player.closeInventory();

            // Handle selection with a delay
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                // End preview
                if (previewManager.isInPreviewMode(player.getUniqueId())) {
                    previewManager.endPreview(player);
                }

                // Save selection
                CageSelectionConfig.setPlayerTemplate(player.getUniqueId(), cageName);
                MessageUtils.sendSuccess(player, "Selected cage: " + ChatColor.GREEN + cageName);

                // Return to selection GUI after a delay
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    player.openInventory(CageSelectionGUI.createCageSelectionGUI(player, templateManager));
                }, 10L);
            }, 5L);
        }
        // Handle browse more button
        else if (clicked.getType() == Material.COMPASS && itemName.contains("Browse More")) {
            // Close inventory first
            player.closeInventory();

            // Handle with a delay
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                // End preview
                if (previewManager.isInPreviewMode(player.getUniqueId())) {
                    previewManager.endPreview(player);
                }

                // Return to selection GUI
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    player.openInventory(CageSelectionGUI.createCageSelectionGUI(player, templateManager));
                }, 10L);
            }, 5L);
        }
        // Handle exit preview button
        else if (clicked.getType() == Material.BARRIER && itemName.contains("Exit Preview")) {
            // Close inventory first
            player.closeInventory();

            // Handle with a delay
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                // End preview
                if (previewManager.isInPreviewMode(player.getUniqueId())) {
                    previewManager.endPreview(player);
                }
                MessageUtils.sendInfo(player, "Exited cage preview mode.");
            }, 5L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getPlayer();

        // Null check for inventory
        if (event.getInventory() == null) {
            return;
        }

        String title = event.getInventory().getTitle();

        // Null check for title
        if (title == null) {
            return;
        }

        // If closing a preview GUI, handle it safely
        if (title.startsWith(ChatColor.DARK_AQUA + "Preview: ")) {
            // Don't end preview immediately - let the player look around
            // They can use /cage exit or the exit button to leave preview mode

            // Just send a reminder message after a short delay
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (previewManager.isInPreviewMode(player.getUniqueId())) {
                    MessageUtils.sendInfo(player, "You're still in preview mode. Use " +
                            ChatColor.YELLOW + "/cage exit" + ChatColor.AQUA +
                            " to return to normal.");
                }
            }, 20L); // 1 second delay
        }
    }
}