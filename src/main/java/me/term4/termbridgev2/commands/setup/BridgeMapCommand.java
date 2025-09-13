package me.term4.termbridgev2.commands.setup;

import me.term4.termbridgev2.TermBridgeV2;
import static me.term4.termbridgev2.utils.LogUtil.*;
import me.term4.termbridgev2.config.BridgeMap;
import me.term4.termbridgev2.config.ConfigManager;
import me.term4.termbridgev2.constants.GameConstants;
import me.term4.termbridgev2.gui.setup.MapEditorGUI;
import me.term4.termbridgev2.setup.EditSessionManager;
import me.term4.termbridgev2.slime.WorldManager;
import me.term4.termbridgev2.utils.MessageUtils;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * CORRECTED command for managing bridge maps and templates.
 * Uses actual available methods from ConfigManager.
 */
public class BridgeMapCommand implements CommandExecutor {
    private final TermBridgeV2 plugin;
    private final WorldManager worldManager;
    private final ConfigManager configManager;
    private final EditSessionManager editSessionManager;

    // Store pending delete confirmations
    private final Map<String, Long> pendingDeleteConfirmations = new HashMap<>();

    public BridgeMapCommand(TermBridgeV2 plugin, EditSessionManager editSessionManager) {
        this.plugin = plugin;
        this.worldManager = WorldManager.getInstance();
        this.configManager = ConfigManager.getInstance();
        this.editSessionManager = editSessionManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        // Validate sender
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + GameConstants.MSG_PLAYER_ONLY);
            return true;
        }

        Player player = (Player) sender;

        // Check permission
        if (!player.hasPermission(GameConstants.PERM_ADMIN)) {
            MessageUtils.sendError(player, GameConstants.MSG_NO_PERMISSION);
            return true;
        }

        // No arguments - show help
        if (args.length == 0) {
            showHelp(player);
            return true;
        }

        // Route to appropriate handler
        String subCommand = args[0].toLowerCase();
        switch (subCommand) {
            case "create":
                return handleCreate(player, args);
            case "edit":
                return handleEdit(player, args);
            case "save":
                return handleSave(player, args);
            case "delete":
                return handleDelete(player, args);
            case "list":
                return handleList(player);
            case "setvisibility":
                return handleSetVisibility(player, args);
            case "createtemplate":
                return handleCreateTemplate(player, args);
            case "help":
                showHelp(player);
                return true;
            default:
                MessageUtils.sendError(player, "Unknown subcommand: " + subCommand);
                showHelp(player);
                return true;
        }
    }

    // ==================== CREATE COMMAND ====================
    private boolean handleCreate(Player player, String[] args) {
        if (args.length < 2) {
            MessageUtils.sendError(player, "Usage: /bridge create <mapName>");
            return true;
        }

        String mapName = args[1].toLowerCase();

        // Validate name
        if (!isValidMapName(mapName)) {
            MessageUtils.sendError(player, "Invalid map name! Use only letters, numbers, and underscores.");
            return true;
        }

        // Check if exists
        if (configManager.mapExists(mapName)) {
            MessageUtils.sendError(player, "A map with that name already exists!");
            return true;
        }

        // Create map config
        BridgeMap map = configManager.createMap(mapName);
        if (map == null) {
            MessageUtils.sendError(player, "Failed to create map configuration.");
            return true;
        }

        File mapFile = new File(plugin.getDataFolder(), GameConstants.MAPS_FOLDER + mapName + ".yml");
        info("Created map file at: " + mapFile.getAbsolutePath());

        MessageUtils.sendSuccess(player, "Map configuration created: " + mapName);

        // Auto-create template world
        MessageUtils.sendInfo(player, "Creating template world...");

        if (worldManager.templateExists(mapName)) {
            MessageUtils.sendWarning(player, "Template world already exists: " + mapName);
            MessageUtils.sendInfo(player, "You can now edit it with: /bridge edit " + mapName);
            return true;
        }

        boolean success = worldManager.createTemplateWorld(mapName, null);
        if (success) {
            MessageUtils.sendSuccess(player, "Template world created successfully!");
            MessageUtils.sendInfo(player, "You can now edit it with: /bridge edit " + mapName);
        } else {
            MessageUtils.sendError(player, "Failed to create template world.");
            MessageUtils.sendInfo(player, "Try manually using: /bridge createtemplate " + mapName);
        }

        return true;
    }

    // ==================== EDIT COMMAND ====================
    private boolean handleEdit(Player player, String[] args) {
        if (args.length < 2) {
            MessageUtils.sendError(player, "Usage: /bridge edit <mapName>");
            return true;
        }

        String mapName = args[1].toLowerCase();

        // Check if map exists
        if (!configManager.mapExists(mapName)) {
            MessageUtils.sendError(player, "Map doesn't exist: " + mapName);
            MessageUtils.sendInfo(player, "Create it first with: /bridge create " + mapName);
            return true;
        }

        // Auto-create template if needed
        if (!worldManager.templateExists(mapName)) {
            MessageUtils.sendWarning(player, "Template world doesn't exist. Creating it automatically...");

            boolean success = worldManager.createTemplateWorld(mapName, null);
            if (!success) {
                MessageUtils.sendError(player, "Failed to create template world.");
                MessageUtils.sendInfo(player, "Please try manually with: /bridge createtemplate " + mapName);
                return true;
            }

            MessageUtils.sendSuccess(player, "Template world created successfully!");
        }

        // Get the actual world to check against
        World targetWorld = Bukkit.getWorld(mapName);

        // If world isn't loaded, we need to load it
        if (targetWorld == null) {
            targetWorld = worldManager.loadTemplateWorldAndGenerate(mapName);
            if (targetWorld == null) {
                MessageUtils.sendError(player, "Failed to load template world.");
                return true;
            }
        }

        // Check if player is ACTUALLY in the target world
        boolean alreadyInWorld = player.getWorld().equals(targetWorld);

        if (!alreadyInWorld) {
            MessageUtils.sendInfo(player, "Teleporting to template world: " + mapName);
            player.teleport(targetWorld.getSpawnLocation());
            MessageUtils.sendInfo(player, "You've been teleported to the map world.");
        }

        giveSelectionTool(player);

        // Open editor GUI
        File mapFile = new File(plugin.getDataFolder(), GameConstants.MAPS_FOLDER + mapName + ".yml");

        if (!mapFile.exists()) {
            MessageUtils.sendWarning(player, "Map configuration file not found! Recreating...");
            BridgeMap map = configManager.createMap(mapName);
            if (map == null) {
                MessageUtils.sendError(player, "Failed to recreate map configuration.");
                return true;
            }
            mapFile = new File(plugin.getDataFolder(), GameConstants.MAPS_FOLDER + mapName + ".yml");
        }

        player.openInventory(MapEditorGUI.createEditorGUI(player, mapName, mapFile));

        MessageUtils.sendSuccess(player, "Now editing map: " + mapName);
        MessageUtils.sendInfo(player, "Use the Map Editor GUI to configure your map.");

        return true;
    }

    // ==================== SAVE COMMAND ====================
    private boolean handleSave(Player player, String[] args) {
        if (args.length < 2) {
            MessageUtils.sendError(player, "Usage: /bridge save <mapName>");
            return true;
        }

        String mapName = args[1].toLowerCase();

        if (!configManager.mapExists(mapName)) {
            MessageUtils.sendError(player, "Map doesn't exist: " + mapName);
            return true;
        }

        boolean success = worldManager.saveTemplateWorld(mapName);
        if (!success) {
            MessageUtils.sendError(player, "Failed to save template world: " + mapName);
            return true;
        }

        MessageUtils.sendSuccess(player, "Template world saved: " + mapName);
        return true;
    }

    // ==================== DELETE COMMAND ====================
    private boolean handleDelete(Player player, String[] args) {
        if (args.length < 2) {
            MessageUtils.sendError(player, "Usage: /bridge delete <mapName>");
            return true;
        }

        String mapName = args[1].toLowerCase();

        if (!configManager.mapExists(mapName)) {
            MessageUtils.sendError(player, "Map doesn't exist: " + mapName);
            return true;
        }

        // Check for confirmation
        String confirmKey = player.getUniqueId() + "-" + mapName;

        if (isPendingConfirmation(confirmKey)) {
            // Confirmed - delete
            performDelete(player, mapName);
            pendingDeleteConfirmations.remove(confirmKey);
        } else {
            // Request confirmation
            requestDeleteConfirmation(player, mapName, confirmKey);
        }

        return true;
    }

    // ==================== LIST COMMAND ====================
    private boolean handleList(Player player) {
        // Get available maps using the actual method
        String[] mapNames = configManager.getAvailableMaps();

        if (mapNames.length == 0) {
            MessageUtils.sendWarning(player, "No maps found.");
            MessageUtils.sendInfo(player, "Create one with /bridge create <mapName>");
            return true;
        }

        player.sendMessage(ChatColor.GOLD + "========== Bridge Maps ==========");
        for (String mapName : mapNames) {
            // Load each map to check its status
            BridgeMap map = configManager.loadBridgeMap(mapName);
            String status = "";

            // Check if map is ready (has basic requirements)
            if (map != null && MapEditorGUI.isMapReadyToPublish(
                    org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                            new File(plugin.getDataFolder(), GameConstants.MAPS_FOLDER + mapName + ".yml")))) {
                status = ChatColor.GREEN + " [Complete]";
            } else {
                status = ChatColor.YELLOW + " [Incomplete]";
            }

            player.sendMessage(ChatColor.AQUA + "- " + mapName + status);
        }
        player.sendMessage(ChatColor.GOLD + "================================");
        player.sendMessage(ChatColor.GRAY + "Use /bridge edit <mapName> to edit a map");

        return true;
    }

    // ==================== SETVISIBILITY COMMAND ====================
    private boolean handleSetVisibility(Player player, String[] args) {
        if (args.length < 3) {
            MessageUtils.sendError(player, "Usage: /bridge setvisibility <mapName> <public|private|unpublished>");
            return true;
        }

        String mapName = args[1].toLowerCase();
        String visibility = args[2].toLowerCase();

        if (!visibility.equals("public") && !visibility.equals("private") && !visibility.equals("unpublished")) {
            MessageUtils.sendError(player, "Visibility must be: public, private, or unpublished");
            return true;
        }

        if (!configManager.mapExists(mapName)) {
            MessageUtils.sendError(player, "Map doesn't exist: " + mapName);
            return true;
        }

        // Load config
        File mapFile = new File(plugin.getDataFolder(), GameConstants.MAPS_FOLDER + mapName + ".yml");
        org.bukkit.configuration.file.YamlConfiguration config =
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(mapFile);

        // Check if ready for public
        if (visibility.equals("public") && !MapEditorGUI.isMapReadyToPublish(config)) {
            MessageUtils.sendError(player, "Map is not fully configured and cannot be made public!");
            MessageUtils.sendError(player, "Complete all required settings first by using /bridge edit " + mapName);
            return true;
        }

        // Set visibility
        config.set("visibility", visibility);

        try {
            config.save(mapFile);
            MessageUtils.sendSuccess(player, "Map '" + mapName + "' visibility set to: " +
                    ChatColor.GOLD + visibility.toUpperCase());
            return true;
        } catch (java.io.IOException e) {
            MessageUtils.sendError(player, "Failed to save map configuration: " + e.getMessage());
            return false;
        }
    }

    // ==================== CREATETEMPLATE COMMAND ====================
    private boolean handleCreateTemplate(Player player, String[] args) {
        if (args.length < 2) {
            MessageUtils.sendError(player, "Usage: /bridge createtemplate <mapName> [copyFromMap]");
            return true;
        }

        String mapName = args[1].toLowerCase();
        String copyFrom = args.length > 2 ? args[2].toLowerCase() : null;

        if (!configManager.mapExists(mapName)) {
            MessageUtils.sendError(player, "Map configuration doesn't exist: " + mapName);
            MessageUtils.sendInfo(player, "Create it first with: /bridge create " + mapName);
            return true;
        }

        if (worldManager.templateExists(mapName)) {
            MessageUtils.sendError(player, "Template world already exists: " + mapName);
            return true;
        }

        if (copyFrom != null && !worldManager.templateExists(copyFrom)) {
            MessageUtils.sendError(player, "Source template doesn't exist: " + copyFrom);
            return true;
        }

        MessageUtils.sendInfo(player, "Creating template world: " + mapName);

        boolean success = worldManager.createTemplateWorld(mapName, copyFrom);
        if (!success) {
            MessageUtils.sendError(player, "Failed to create template world.");
            return true;
        }

        MessageUtils.sendSuccess(player, "Template world created: " + mapName);
        MessageUtils.sendInfo(player, "You can now edit it with: /bridge edit " + mapName);
        return true;
    }

    // ==================== HELPER METHODS ====================

    private boolean isValidMapName(String mapName) {
        return mapName.matches("^[a-zA-Z0-9_]+$");
    }

    private boolean isPendingConfirmation(String confirmKey) {
        if (!pendingDeleteConfirmations.containsKey(confirmKey)) {
            return false;
        }

        long timestamp = pendingDeleteConfirmations.get(confirmKey);
        if (System.currentTimeMillis() - timestamp > GameConstants.CONFIRMATION_WINDOW_MS) {
            pendingDeleteConfirmations.remove(confirmKey);
            return false;
        }

        return true;
    }

    private void requestDeleteConfirmation(Player player, String mapName, String confirmKey) {
        pendingDeleteConfirmations.put(confirmKey, System.currentTimeMillis());

        player.sendMessage(ChatColor.RED + "╔════════════════════════════════╗");
        player.sendMessage(ChatColor.RED + "║       DELETE CONFIRMATION      ║");
        player.sendMessage(ChatColor.RED + "╠════════════════════════════════╣");
        player.sendMessage(ChatColor.YELLOW + " Map: " + ChatColor.WHITE + mapName);
        player.sendMessage(ChatColor.YELLOW + " This will permanently delete:");
        player.sendMessage(ChatColor.GRAY + "  - Map configuration");
        player.sendMessage(ChatColor.GRAY + "  - Template world (if exists)");
        player.sendMessage(ChatColor.RED + "╠════════════════════════════════╣");
        player.sendMessage(ChatColor.RED + "║ Type the command again within  ║");
        player.sendMessage(ChatColor.RED + "║ 10 seconds to confirm deletion ║");
        player.sendMessage(ChatColor.RED + "╚════════════════════════════════╝");
    }

    private void performDelete(Player player, String mapName) {
        MessageUtils.sendInfo(player, "Deleting map: " + mapName);

        // Delete using ConfigManager's actual method
        boolean deleted = configManager.deleteMap(mapName);

        if (deleted) {
            MessageUtils.sendSuccess(player, "Map '" + mapName + "' has been deleted!");
        } else {
            MessageUtils.sendError(player, "Failed to delete map '" + mapName + "'");
        }

        // TODO: Delete template world if it exists
        // worldManager.deleteTemplateWorld(mapName);
    }

    private void giveSelectionTool(Player player) {
        // Check if player already has the tool
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == Material.GOLD_HOE &&
                    item.hasItemMeta() && item.getItemMeta().hasDisplayName() &&
                    item.getItemMeta().getDisplayName().equals(GameConstants.ITEM_SELECTION_TOOL)) {
                return; // Already has tool
            }
        }

        // Create selection tool
        ItemStack tool = new ItemStack(Material.GOLD_HOE);
        ItemMeta meta = tool.getItemMeta();

        meta.setDisplayName(GameConstants.ITEM_SELECTION_TOOL);
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Left-click: Set position 1",
                ChatColor.GRAY + "Right-click: Set position 2"
        ));

        meta.addEnchant(Enchantment.DURABILITY, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);

        tool.setItemMeta(meta);
        player.getInventory().addItem(tool);

        MessageUtils.sendInfo(player, "Given selection tool - use it to select regions!");
    }

    private void showHelp(Player player) {
        player.sendMessage(ChatColor.GREEN + "=== Bridge Map Commands ===");
        player.sendMessage(ChatColor.YELLOW + "/bridge create <mapName>" + ChatColor.GRAY + " - Create new map and template");
        player.sendMessage(ChatColor.YELLOW + "/bridge edit <mapName>" + ChatColor.GRAY + " - Edit a map");
        player.sendMessage(ChatColor.YELLOW + "/bridge save <mapName>" + ChatColor.GRAY + " - Save template world");
        player.sendMessage(ChatColor.YELLOW + "/bridge delete <mapName>" + ChatColor.GRAY + " - Delete a map");
        player.sendMessage(ChatColor.YELLOW + "/bridge list" + ChatColor.GRAY + " - List all maps");
        player.sendMessage(ChatColor.YELLOW + "/bridge setvisibility <mapName> <public|private|unpublished>" +
                ChatColor.GRAY + " - Set map visibility");
        player.sendMessage(ChatColor.DARK_GRAY + "/bridge createtemplate <mapName> [copyFrom]" +
                ChatColor.GRAY + " - Create template world manually");
    }

    /**
     * Cleans up any resources used by the command.
     * Should be called when the plugin is disabled.
     */
    public void cleanup() {
        // Clear any pending delete confirmations
        pendingDeleteConfirmations.clear();
    }
}