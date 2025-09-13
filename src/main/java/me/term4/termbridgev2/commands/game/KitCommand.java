package me.term4.termbridgev2.commands.game;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.game.KitManager;
import me.term4.termbridgev2.game.KitManager;
import me.term4.termbridgev2.listeners.game.KitLayoutListener;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Command for managing kit layouts.
 * Usage: /kit [edit|save|reset|help]
 */
public class KitCommand implements CommandExecutor {

    private final JavaPlugin plugin;

    public KitCommand(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.getCommand("kit").setExecutor(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        // Only players can use this command
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command is only available to players.");
            return true;
        }

        Player player = (Player) sender;

        // Basic permission check
        if (!player.hasPermission("termbridge.kit")) {
            player.sendMessage(ChatColor.RED + "You don't have permission to use this command.");
            return true;
        }

        // Get the KitLayoutListener instance for tracking edit mode
        KitLayoutListener kitLayoutListener = null;
        if (plugin instanceof TermBridgeV2) {
            kitLayoutListener = ((TermBridgeV2) plugin).getKitLayoutListener();
        }

        // Handle subcommands
        if (args.length > 0) {
            String subCommand = args[0].toLowerCase();

            switch (subCommand) {
                case "edit":
                    // If already in edit mode, exit first
                    if (kitLayoutListener != null && kitLayoutListener.isPlayerEditing(player)) {
                        kitLayoutListener.removePlayerEditing(player);
                    }

                    // First add player to editing mode BEFORE giving them kit items
                    if (kitLayoutListener != null) {
                        kitLayoutListener.addPlayerEditing(player);
                    }

                    // Then give kit items for editing
                    KitManager.giveBridgeKitForEditing(player);

                    player.sendMessage(ChatColor.GREEN + "Entered kit edit mode. Arrange your items in your hotbar how you want them.");
                    player.sendMessage(ChatColor.YELLOW + "Close your inventory to save changes and exit edit mode.");
                    return true;

                case "save":
                    // Save the current layout
                    if (KitManager.savePlayerKitLayout(player)) {
                        player.sendMessage(ChatColor.GREEN + "Kit layout saved successfully!");

                        // Now also exit edit mode
                        if (kitLayoutListener != null && kitLayoutListener.isPlayerEditing(player)) {
                            kitLayoutListener.removePlayerEditing(player);
                        }
                    } else {
                        player.sendMessage(ChatColor.RED + "Failed to save kit layout. Make sure you have kit items in your hotbar.");
                    }
                    return true;

                case "reset":
                    // If already in edit mode, exit first
                    if (kitLayoutListener != null && kitLayoutListener.isPlayerEditing(player)) {
                        kitLayoutListener.removePlayerEditing(player);
                    }

                    // Reset to default layout
                    if (KitManager.savePlayerKitLayout(player)) {
                        player.sendMessage(ChatColor.GREEN + "Your kit layout has been reset to default.");
                    } else {
                        player.sendMessage(ChatColor.RED + "Failed to reset kit layout.");
                        return true;
                    }

                    // First add to edit mode to save current inventory
                    if (kitLayoutListener != null) {
                        kitLayoutListener.addPlayerEditing(player);
                    }

                    // Then give the default layout for editing
                    KitManager.giveBridgeKitForEditing(player);

                    player.sendMessage(ChatColor.GREEN + "Entered kit edit mode with default layout.");
                    player.sendMessage(ChatColor.YELLOW + "Close your inventory to save changes and exit edit mode.");
                    return true;

                case "help":
                    // Show help
                    showHelp(player);
                    return true;

                default:
                    player.sendMessage(ChatColor.RED + "Unknown subcommand: " + subCommand);
                    showHelp(player);
                    return true;
            }
        }

        // No args - default to edit mode
        // If already in edit mode, exit first
        if (kitLayoutListener != null && kitLayoutListener.isPlayerEditing(player)) {
            kitLayoutListener.removePlayerEditing(player);
        }

        // CRITICAL: First add player to edit mode (to save inventory)
        if (kitLayoutListener != null) {
            kitLayoutListener.addPlayerEditing(player);
        }

        // THEN give them the kit items
        KitManager.giveBridgeKitForEditing(player);

        player.sendMessage(ChatColor.GREEN + "Entered kit edit mode. Arrange your items in your hotbar how you want them.");
        player.sendMessage(ChatColor.YELLOW + "Close your inventory to save changes and exit edit mode.");
        return true;
    }

    /**
     * Shows the help message for the command.
     *
     * @param player The player to show the help to
     */
    private void showHelp(Player player) {
        player.sendMessage(ChatColor.GOLD + "=== Kit Layout Command Help ===");
        player.sendMessage(ChatColor.YELLOW + "/kit " + ChatColor.GRAY + "- Enter kit editing mode");
        player.sendMessage(ChatColor.YELLOW + "/kit edit " + ChatColor.GRAY + "- Same as above");
        player.sendMessage(ChatColor.YELLOW + "/kit save " + ChatColor.GRAY + "- Save your current kit layout and exit edit mode");
        player.sendMessage(ChatColor.YELLOW + "/kit reset " + ChatColor.GRAY + "- Reset your kit layout to default");
        player.sendMessage(ChatColor.YELLOW + "/kit help " + ChatColor.GRAY + "- Show this help message");
        player.sendMessage("");
        player.sendMessage(ChatColor.GRAY + "In edit mode, arrange items in your hotbar (slots 1-9)");
        player.sendMessage(ChatColor.GRAY + "to customize where each item appears during games.");
        player.sendMessage(ChatColor.GRAY + "Close your inventory to save and exit edit mode.");
    }
}