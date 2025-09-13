package me.term4.termbridgev2.commands.setup;

import me.term4.termbridgev2.config.BridgeMap;
import me.term4.termbridgev2.config.ConfigManager;
import me.term4.termbridgev2.setup.CagePreviewManager;
import me.term4.termbridgev2.setup.CageTemplateManager;
import me.term4.termbridgev2.setup.RegionSelectionManager;
import me.term4.termbridgev2.setup.RegionSelectionManager.Selection;
import me.term4.termbridgev2.listeners.setup.RegionSelectionListener;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

/**
 * Enhanced command for managing cage templates by administrators.
 * Improved organization and features including team coloring options.
 */
public class CageTemplateCommand implements CommandExecutor, TabCompleter {

    private final JavaPlugin plugin;
    private final CageTemplateManager templateManager;
    private final RegionSelectionManager selectionManager;
    private final RegionSelectionListener regionListener;
    private final CagePreviewManager previewManager;
    private final ConfigManager configManager;

    // Track which players are in "cage creation mode"
    private final Map<UUID, CageCreationSession> pendingCreations = new HashMap<>();

    /**
     * Creates a new CageTemplateCommand.
     *
     * @param plugin The plugin instance
     * @param templateManager The template manager
     * @param selectionManager The selection manager
     * @param regionListener The region listener
     * @param previewManager The preview manager
     */
    public CageTemplateCommand(JavaPlugin plugin, CageTemplateManager templateManager,
                               RegionSelectionManager selectionManager, RegionSelectionListener regionListener,
                               CagePreviewManager previewManager) {
        this.plugin = plugin;
        this.templateManager = templateManager;
        this.selectionManager = selectionManager;
        this.regionListener = regionListener;
        this.previewManager = previewManager;
        this.configManager = ConfigManager.getInstance();

        plugin.getCommand("cagetemplate").setExecutor(this);
        plugin.getCommand("cagetemplate").setTabCompleter(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command is for players only.");
            return true;
        }

        Player player = (Player) sender;
        UUID playerId = player.getUniqueId();

        // Check permission
        if (!player.hasPermission("termbridge.admin")) {
            player.sendMessage(ChatColor.RED + "You don't have permission to use this command.");
            return true;
        }

        if (args.length < 1) {
            showHelp(player);
            return true;
        }

        String subCommand = args[0].toLowerCase();

        // Group commands by category for better organization
        switch (subCommand) {
            // Template Management Commands
            case "create":
                handleCreate(player, args);
                break;
            case "delete":
                handleDelete(player, args);
                break;
            case "list":
                handleList(player);
                break;
            case "info":
                handleInfo(player, args);
                break;

            // Creation Process Commands
            case "finalize":
                handleFinalize(player, args);
                break;
            case "cancel":
                handleCancel(player);
                break;

            // Preview Commands
            case "preview":
                handlePreview(player, args);
                break;

            // Template Properties Commands
            case "public":
                handlePublic(player, args);
                break;
            case "private":
                handlePrivate(player, args);
                break;
            case "teamcolor":
                handleTeamColor(player, args);
                break;

            // Map Configuration Commands
            case "setmap":
                handleSetMap(player, args);
                break;
            case "whitelist":
                handleWhitelist(player, args);
                break;
            case "blacklist":
                handleBlacklist(player, args);
                break;

            default:
                showHelp(player);
                break;
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            // First argument - subcommand
            String[] subCommands = {
                    // Template Management
                    "create", "delete", "list", "info",
                    // Creation Process
                    "finalize", "cancel",
                    // Preview
                    "preview",
                    // Template Properties
                    "public", "private", "teamcolor",
                    // Map Configuration
                    "setmap", "whitelist", "blacklist"
            };

            for (String sub : subCommands) {
                if (sub.startsWith(args[0].toLowerCase())) {
                    completions.add(sub);
                }
            }
        } else if (args.length == 2) {
            // Second argument depends on first subcommand
            switch (args[0].toLowerCase()) {
                case "delete":
                case "preview":
                case "info":
                case "public":
                case "private":
                    // Complete with template names
                    String[] templates = templateManager.getTemplateNames();
                    for (String template : templates) {
                        if (template.startsWith(args[1].toLowerCase())) {
                            completions.add(template);
                        }
                    }
                    break;

                case "setmap":
                case "whitelist":
                case "blacklist":
                    // Complete with map names
                    String[] maps = configManager.getAvailableMaps();
                    for (String map : maps) {
                        if (map.startsWith(args[1].toLowerCase())) {
                            completions.add(map);
                        }
                    }
                    break;

                case "teamcolor":
                    // Complete with on/off
                    if ("on".startsWith(args[1].toLowerCase())) completions.add("on");
                    if ("off".startsWith(args[1].toLowerCase())) completions.add("off");
                    break;
            }
        } else if (args.length == 3) {
            // Third argument for setmap is template name
            if (args[0].equalsIgnoreCase("setmap")) {
                String[] templates = templateManager.getTemplateNames();
                for (String template : templates) {
                    if (template.startsWith(args[2].toLowerCase())) {
                        completions.add(template);
                    }
                }
            }
            // Third argument for whitelist/blacklist is template name or mode
            else if (args[0].equalsIgnoreCase("whitelist")) {
                if ("add".startsWith(args[2].toLowerCase())) completions.add("add");
                if ("remove".startsWith(args[2].toLowerCase())) completions.add("remove");
                if ("mode".startsWith(args[2].toLowerCase())) completions.add("mode");
            }
            else if (args[0].equalsIgnoreCase("blacklist")) {
                String[] templates = templateManager.getTemplateNames();
                for (String template : templates) {
                    if (template.startsWith(args[2].toLowerCase())) {
                        completions.add(template);
                    }
                }
            }
            else if (args[0].equalsIgnoreCase("teamcolor")) {
                String[] templates = templateManager.getTemplateNames();
                for (String template : templates) {
                    if (template.startsWith(args[2].toLowerCase())) {
                        completions.add(template);
                    }
                }
            }
        } else if (args.length == 4) {
            // Fourth argument for whitelist mode is the mode type
            if (args[0].equalsIgnoreCase("whitelist") && args[2].equalsIgnoreCase("mode")) {
                if ("any".startsWith(args[3].toLowerCase())) completions.add("any");
                if ("specific".startsWith(args[3].toLowerCase())) completions.add("specific");
                if ("whitelist".startsWith(args[3].toLowerCase())) completions.add("whitelist");
            }
            // Fourth argument for whitelist add is template name
            else if (args[0].equalsIgnoreCase("whitelist") && args[2].equalsIgnoreCase("add")) {
                String[] templates = templateManager.getTemplateNames();
                for (String template : templates) {
                    if (template.startsWith(args[3].toLowerCase())) {
                        completions.add(template);
                    }
                }
            }
            // Fourth argument for whitelist remove is template name
            else if (args[0].equalsIgnoreCase("whitelist") && args[2].equalsIgnoreCase("remove")) {
                BridgeMap map = configManager.loadBridgeMap(args[1]);
                if (map != null) {
                    List<String> allowedTemplates = map.getAllowedCageTemplates();
                    for (String template : allowedTemplates) {
                        if (template.startsWith(args[3].toLowerCase())) {
                            completions.add(template);
                        }
                    }
                }
            }
        }

        return completions;
    }

    /**
     * Holds information about a pending cage template creation.
     */
    private static class CageCreationSession {
        String name;
        String description;
        boolean isPublic;
        boolean useTeamColoring;

        CageCreationSession(String name, String description, boolean isPublic, boolean useTeamColoring) {
            this.name = name;
            this.description = description;
            this.isPublic = isPublic;
            this.useTeamColoring = useTeamColoring;
        }
    }

    /**
     * Handles the create subcommand.
     */
    private void handleCreate(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /cagetemplate create <name> [description] [public] [teamcolor]");
            player.sendMessage(ChatColor.YELLOW + "Example: /cagetemplate create fancy \"A fancy cage\" true true");
            return;
        }

        UUID playerId = player.getUniqueId();
        String name = args[1];

        // Parse optional parameters
        StringBuilder description = new StringBuilder();
        boolean isPublic = false;
        boolean useTeamColoring = true;

        // Check for description in quotes
        if (args.length > 2) {
            int startIndex = 2;
            if (args[2].startsWith("\"")) {
                // Find the closing quote
                StringBuilder descBuilder = new StringBuilder(args[2].substring(1));
                int i = 3;
                while (i < args.length && !args[i-1].endsWith("\"")) {
                    descBuilder.append(" ").append(args[i]);
                    i++;
                }

                if (i > 3 && args[i-1].endsWith("\"")) {
                    // Remove the closing quote
                    String desc = descBuilder.toString();
                    description = new StringBuilder(desc.substring(0, desc.length() - 1));
                    startIndex = i;
                } else {
                    description = descBuilder;
                    startIndex = i;
                }
            } else {
                description = new StringBuilder(args[2]);
                startIndex = 3;
            }

            // Look for public and teamcolor flags
            for (int i = startIndex; i < args.length; i++) {
                if (args[i].equalsIgnoreCase("true") || args[i].equalsIgnoreCase("false")) {
                    if (i == startIndex) {
                        isPublic = Boolean.parseBoolean(args[i]);
                    } else if (i == startIndex + 1) {
                        useTeamColoring = Boolean.parseBoolean(args[i]);
                    }
                }
            }
        } else {
            description = new StringBuilder("No description provided");
        }

        // Check if name is already in use
        for (String template : templateManager.getTemplateNames()) {
            if (template.equalsIgnoreCase(name)) {
                player.sendMessage(ChatColor.RED + "A template with that name already exists!");
                return;
            }
        }

        // Check if the player already has a selection
        Selection selection = selectionManager.getSelection(player);
        if (selection != null && selection.isComplete()) {
            // They already have a selection, use it directly
            createTemplateFromSelection(player, name, description.toString(), selection, isPublic, useTeamColoring);
        } else {
            // Put player in cage creation mode and give selection tool
            pendingCreations.put(playerId, new CageCreationSession(name, description.toString(), isPublic, useTeamColoring));

            // Register this player as a cage template creator in the universal selection listener
            regionListener.registerCageCreator(playerId);

            // Give selection tool
            ItemStack selectionTool = createSelectionTool();
            player.getInventory().addItem(selectionTool);

            player.sendMessage("");
            player.sendMessage(ChatColor.GREEN + "Starting cage template creation mode:");
            player.sendMessage(ChatColor.YELLOW + "• Template name: " + ChatColor.WHITE + name);
            player.sendMessage(ChatColor.YELLOW + "• Description: " + ChatColor.WHITE + description);
            player.sendMessage(ChatColor.YELLOW + "• Public: " + (isPublic ? ChatColor.GREEN + "Yes" : ChatColor.RED + "No"));
            player.sendMessage(ChatColor.YELLOW + "• Team coloring: " + (useTeamColoring ? ChatColor.GREEN + "Yes" : ChatColor.RED + "No"));
            player.sendMessage("");
            player.sendMessage(ChatColor.YELLOW + "Use the selection tool to select the cage region.");
            player.sendMessage(ChatColor.YELLOW + "Once you've made your selection, stand where you want the cage center and type:");
            player.sendMessage(ChatColor.AQUA + "/cagetemplate finalize");
            player.sendMessage(ChatColor.YELLOW + "Or use " + ChatColor.AQUA + "/cagetemplate cancel" + ChatColor.YELLOW + " to abort.");
        }
    }

    /**
     * Handles the finalize subcommand (used after selecting a region).
     */
    private void handleFinalize(Player player, String[] args) {
        UUID playerId = player.getUniqueId();

        // Check if player is in cage creation mode
        if (!pendingCreations.containsKey(playerId)) {
            player.sendMessage(ChatColor.RED + "You are not currently creating a cage template.");
            return;
        }

        // Get the cage creation session
        CageCreationSession session = pendingCreations.get(playerId);

        // Check if player has a complete selection
        Selection selection = selectionManager.getSelection(player);
        if (selection == null || !selection.isComplete()) {
            player.sendMessage(ChatColor.RED + "You must make a complete selection first! Use the bridge selection tool.");
            return;
        }

        // Create the template
        createTemplateFromSelection(player, session.name, session.description, selection, session.isPublic, session.useTeamColoring);

        // Clean up
        pendingCreations.remove(playerId);
        regionListener.unregisterCageCreator(playerId);
        regionListener.resetSelectionStatus(playerId);
    }

    /**
     * Handles the cancel subcommand.
     */
    private void handleCancel(Player player) {
        UUID playerId = player.getUniqueId();

        // Check if player is in cage creation mode
        if (!pendingCreations.containsKey(playerId)) {
            player.sendMessage(ChatColor.RED + "You are not currently creating a cage template.");
            return;
        }

        // Clean up
        pendingCreations.remove(playerId);
        regionListener.unregisterCageCreator(playerId);
        regionListener.resetSelectionStatus(playerId);

        player.sendMessage(ChatColor.YELLOW + "Cage template creation cancelled.");
    }

    /**
     * Creates a cage template from a selection.
     */
    private void createTemplateFromSelection(Player player, String name, String description, Selection selection,
                                             boolean isPublic, boolean useTeamColoring) {
        // Use player's location as center
        Location center = player.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);

        // IMPORTANT: Capture the player's yaw when they finalize the template
        float playerYaw = player.getLocation().getYaw();

        // Save the template with player direction
        boolean success = templateManager.saveTemplate(name, description,
                selection.getPos1(), selection.getPos2(), center, playerYaw, isPublic, useTeamColoring);

        if (success) {
            player.sendMessage("");
            player.sendMessage(ChatColor.GREEN + "✓ Cage template '" + name + "' created successfully!");
            player.sendMessage(ChatColor.YELLOW + "• Description: " + ChatColor.WHITE + description);
            player.sendMessage(ChatColor.YELLOW + "• Player direction: " + ChatColor.WHITE + String.format("%.1f°", playerYaw));
            player.sendMessage(ChatColor.YELLOW + "• Public: " + (isPublic ? ChatColor.GREEN + "Yes" : ChatColor.RED + "No"));
            player.sendMessage(ChatColor.YELLOW + "• Team coloring: " + (useTeamColoring ? ChatColor.GREEN + "Yes" : ChatColor.RED + "No"));
            player.sendMessage(ChatColor.GREEN + "The cage will be rotated to face toward the center when placed in-game.");
        } else {
            player.sendMessage(ChatColor.RED + "Failed to save cage template.");
        }
    }

    /**
     * Handles the list subcommand.
     * Shows all available templates with their public and team coloring status.
     */
    private void handleList(Player player) {
        String[] templates = templateManager.getTemplateNames();

        if (templates.length == 0) {
            player.sendMessage(ChatColor.YELLOW + "No cage templates found.");
            return;
        }

        player.sendMessage(ChatColor.GREEN + "Available cage templates:");
        for (String template : templates) {
            Map<String, Object> info = templateManager.getTemplateInfo(template);
            boolean isPublic = (boolean) info.getOrDefault("public", false);
            boolean useTeamColoring = (boolean) info.getOrDefault("team_coloring", true);

            StringBuilder status = new StringBuilder();
            if (isPublic) status.append(ChatColor.GREEN).append(" [Public]");
            else status.append(ChatColor.RED).append(" [Private]");

            if (useTeamColoring) status.append(ChatColor.AQUA).append(" [Team Colors]");
            else status.append(ChatColor.GRAY).append(" [No Team Colors]");

            player.sendMessage(ChatColor.GRAY + "• " + ChatColor.WHITE + template + status);
        }
    }

    /**
     * Handles the info subcommand.
     * Shows detailed information about a specific template.
     */
    private void handleInfo(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /cagetemplate info <template>");
            return;
        }

        String templateName = args[1];

        // Find template with case insensitive search
        boolean found = false;
        for (String template : templateManager.getTemplateNames()) {
            if (template.equalsIgnoreCase(templateName)) {
                templateName = template; // Use the correct case
                found = true;
                break;
            }
        }

        if (!found) {
            player.sendMessage(ChatColor.RED + "Template '" + templateName + "' does not exist.");
            return;
        }

        // Get template info
        Map<String, Object> info = templateManager.getTemplateInfo(templateName);
        String description = (String) info.getOrDefault("description", "No description");
        boolean isPublic = (boolean) info.getOrDefault("public", false);
        boolean useTeamColoring = (boolean) info.getOrDefault("team_coloring", true);

        player.sendMessage("");
        player.sendMessage(ChatColor.GREEN + "Cage Template: " + ChatColor.WHITE + templateName);
        player.sendMessage(ChatColor.YELLOW + "• Description: " + ChatColor.WHITE + description);
        player.sendMessage(ChatColor.YELLOW + "• Public: " + (isPublic ? ChatColor.GREEN + "Yes" : ChatColor.RED + "No"));
        player.sendMessage(ChatColor.YELLOW + "• Team coloring: " + (useTeamColoring ? ChatColor.GREEN + "Yes" : ChatColor.RED + "No"));
        player.sendMessage("");
        player.sendMessage(ChatColor.GRAY + "You can preview this template with: " +
                ChatColor.AQUA + "/cagetemplate preview " + templateName);
    }

    /**
     * Handles the delete subcommand.
     */
    private void handleDelete(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /cagetemplate delete <name>");
            return;
        }

        String name = args[1];

        // Cannot delete default template
        if (name.equalsIgnoreCase("default")) {
            player.sendMessage(ChatColor.RED + "You cannot delete the default template!");
            return;
        }

        boolean success = templateManager.deleteTemplate(name);

        if (success) {
            player.sendMessage(ChatColor.GREEN + "Cage template '" + name + "' deleted successfully!");
        } else {
            player.sendMessage(ChatColor.RED + "Failed to delete cage template '" + name + "'. Does it exist?");
        }
    }

    /**
     * Handles the preview subcommand using the preview manager.
     */
    private void handlePreview(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /cagetemplate preview <name>");
            return;
        }

        String name = args[1];

        // Check if the template exists
        boolean exists = false;
        String[] templateNames = templateManager.getTemplateNames();
        for (String template : templateNames) {
            if (template.equalsIgnoreCase(name)) {
                exists = true;
                name = template; // Use the correct case
                break;
            }
        }

        if (!exists) {
            player.sendMessage(ChatColor.RED + "Cage template '" + name + "' does not exist.");
            return;
        }

        // Start preview using the preview manager
        boolean success = previewManager.startPreview(player, name);

        if (!success) {
            player.sendMessage(ChatColor.RED + "Failed to start cage template preview.");
        }
    }

    /**
     * Handles the public subcommand.
     * Makes a template available to all players.
     */
    private void handlePublic(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /cagetemplate public <template>");
            return;
        }

        String templateName = args[1];

        // Find template with case insensitive search
        boolean found = false;
        for (String template : templateManager.getTemplateNames()) {
            if (template.equalsIgnoreCase(templateName)) {
                templateName = template; // Use the correct case
                found = true;
                break;
            }
        }

        if (!found) {
            player.sendMessage(ChatColor.RED + "Template '" + templateName + "' does not exist.");
            return;
        }

        // Update the template
        boolean success = templateManager.setTemplatePublic(templateName, true);

        if (success) {
            player.sendMessage(ChatColor.GREEN + "Template '" + templateName + "' is now " +
                    ChatColor.AQUA + "public" + ChatColor.GREEN + " (available to all players).");
        } else {
            player.sendMessage(ChatColor.RED + "Failed to update template properties.");
        }
    }

    /**
     * Handles the private subcommand.
     * Makes a template only available to admins.
     */
    private void handlePrivate(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(ChatColor.RED + "Usage: /cagetemplate private <template>");
            return;
        }

        String templateName = args[1];

        // Find template with case insensitive search
        boolean found = false;
        for (String template : templateManager.getTemplateNames()) {
            if (template.equalsIgnoreCase(templateName)) {
                templateName = template; // Use the correct case
                found = true;
                break;
            }
        }

        if (!found) {
            player.sendMessage(ChatColor.RED + "Template '" + templateName + "' does not exist.");
            return;
        }

        // Update the template
        boolean success = templateManager.setTemplatePublic(templateName, false);

        if (success) {
            player.sendMessage(ChatColor.GREEN + "Template '" + templateName + "' is now " +
                    ChatColor.RED + "private" + ChatColor.GREEN + " (only available to admins).");
        } else {
            player.sendMessage(ChatColor.RED + "Failed to update template properties.");
        }
    }

    /**
     * Handles the teamcolor subcommand.
     * Toggles whether a template uses team coloring.
     */
    private void handleTeamColor(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage(ChatColor.RED + "Usage: /cagetemplate teamcolor <on|off> <template>");
            return;
        }

        String option = args[1].toLowerCase();
        String templateName = args[2];

        // Check if the option is valid
        if (!option.equals("on") && !option.equals("off")) {
            player.sendMessage(ChatColor.RED + "Invalid option. Use 'on' or 'off'.");
            return;
        }

        boolean useTeamColoring = option.equals("on");

        // Find template with case insensitive search
        boolean found = false;
        for (String template : templateManager.getTemplateNames()) {
            if (template.equalsIgnoreCase(templateName)) {
                templateName = template; // Use the correct case
                found = true;
                break;
            }
        }

        if (!found) {
            player.sendMessage(ChatColor.RED + "Template '" + templateName + "' does not exist.");
            return;
        }

        // Update the template
        boolean success = templateManager.setTemplateTeamColoring(templateName, useTeamColoring);

        if (success) {
            player.sendMessage(ChatColor.GREEN + "Team coloring for '" + templateName + "' is now " +
                    (useTeamColoring ? ChatColor.AQUA + "enabled" : ChatColor.RED + "disabled") +
                    ChatColor.GREEN + ".");
        } else {
            player.sendMessage(ChatColor.RED + "Failed to update template properties.");
        }
    }

    /**
     * Handles the setmap subcommand.
     * Sets a specific template for a map.
     */
    private void handleSetMap(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage(ChatColor.RED + "Usage: /cagetemplate setmap <map> <template>");
            return;
        }

        String mapName = args[1];
        String templateName = args[2];

        // Check if map exists
        BridgeMap map = configManager.loadBridgeMap(mapName);
        if (map == null) {
            player.sendMessage(ChatColor.RED + "Map '" + mapName + "' does not exist!");
            return;
        }

        // Check if template exists
        boolean templateExists = false;
        String[] templates = templateManager.getTemplateNames();
        for (String template : templates) {
            if (template.equalsIgnoreCase(templateName)) {
                templateName = template; // Use correct case
                templateExists = true;
                break;
            }
        }

        if (!templateExists) {
            player.sendMessage(ChatColor.RED + "Template '" + templateName + "' does not exist!");
            return;
        }

        // Set the template as specific
        map.setSpecificCageTemplate(templateName);

        // Save the map config
        if (map.save()) {
            player.sendMessage(ChatColor.GREEN + "Set map '" + mapName + "' to use the specific cage template: " +
                    ChatColor.AQUA + templateName);
        } else {
            player.sendMessage(ChatColor.RED + "Failed to save map configuration!");
        }
    }

    /**
     * Handles the whitelist subcommand.
     * Manages whitelist for a map.
     */
    private void handleWhitelist(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage(ChatColor.RED + "Usage: /cagetemplate whitelist <map> <add|remove|mode> [template|modeType]");
            player.sendMessage(ChatColor.YELLOW + "Example: /cagetemplate whitelist chronon add default");
            player.sendMessage(ChatColor.YELLOW + "Example: /cagetemplate whitelist chronon mode whitelist");
            return;
        }

        String mapName = args[1];
        String action = args[2].toLowerCase();

        // Check if map exists
        BridgeMap map = configManager.loadBridgeMap(mapName);
        if (map == null) {
            player.sendMessage(ChatColor.RED + "Map '" + mapName + "' does not exist!");
            return;
        }

        // Handle different actions
        switch (action) {
            case "add":
                if (args.length < 4) {
                    player.sendMessage(ChatColor.RED + "Usage: /cagetemplate whitelist " + mapName + " add <template>");
                    return;
                }
                handleWhitelistAdd(player, map, args[3]);
                break;

            case "remove":
                if (args.length < 4) {
                    player.sendMessage(ChatColor.RED + "Usage: /cagetemplate whitelist " + mapName + " remove <template>");
                    return;
                }
                handleWhitelistRemove(player, map, args[3]);
                break;

            case "mode":
                if (args.length < 4) {
                    player.sendMessage(ChatColor.RED + "Usage: /cagetemplate whitelist " + mapName + " mode <any|specific|whitelist>");
                    return;
                }
                handleWhitelistMode(player, map, args[3]);
                break;

            case "list":
                handleWhitelistList(player, map);
                break;

            default:
                player.sendMessage(ChatColor.RED + "Unknown whitelist action: " + action);
                player.sendMessage(ChatColor.YELLOW + "Valid actions: add, remove, mode, list");
                break;
        }
    }

    /**
     * Handles the whitelist add action.
     */
    private void handleWhitelistAdd(Player player, BridgeMap map, String templateName) {
        // Check if template exists
        boolean templateExists = false;
        String[] templates = templateManager.getTemplateNames();
        for (String template : templates) {
            if (template.equalsIgnoreCase(templateName)) {
                templateName = template; // Use correct case
                templateExists = true;
                break;
            }
        }

        if (!templateExists) {
            player.sendMessage(ChatColor.RED + "Template '" + templateName + "' does not exist!");
            return;
        }

        // Add to whitelist
        map.addAllowedCageTemplate(templateName);

        // Make sure mode is compatible
        String currentMode = map.getCageTemplateMode();
        if (currentMode.equals("any")) {
            // If in "any" mode, switch to whitelist mode
            map.setCageTemplateMode("whitelist");
            player.sendMessage(ChatColor.YELLOW + "Changed cage template mode from 'any' to 'whitelist'");
        }

        // Save the map config
        if (map.save()) {
            player.sendMessage(ChatColor.GREEN + "Added template '" + templateName + "' to allowed list for map '" +
                    map.getName() + "'");
        } else {
            player.sendMessage(ChatColor.RED + "Failed to save map configuration!");
        }
    }

    /**
     * Handles the whitelist remove action.
     */
    private void handleWhitelistRemove(Player player, BridgeMap map, String templateName) {
        // Remove from whitelist
        boolean removed = map.removeAllowedCageTemplate(templateName);

        if (!removed) {
            player.sendMessage(ChatColor.YELLOW + "Template '" + templateName + "' was not in the allowed list for this map.");
            return;
        }

        // Check if whitelist is now empty
        List<String> allowedTemplates = map.getAllowedCageTemplates();
        if (allowedTemplates.isEmpty()) {
            // If the list is empty and we're in specific or whitelist mode, switch to "any" mode
            String currentMode = map.getCageTemplateMode();
            if (currentMode.equals("specific") || currentMode.equals("whitelist")) {
                map.setCageTemplateMode("any");
                player.sendMessage(ChatColor.YELLOW + "Whitelist is now empty. Changed mode to 'any'.");
            }
        }

        // Save the map config
        if (map.save()) {
            player.sendMessage(ChatColor.GREEN + "Removed template '" + templateName + "' from allowed list for map '" +
                    map.getName() + "'");
        } else {
            player.sendMessage(ChatColor.RED + "Failed to save map configuration!");
        }
    }

    /**
     * Handles the whitelist mode action.
     */
    private void handleWhitelistMode(Player player, BridgeMap map, String mode) {
        // Validate mode
        if (!mode.equals("any") && !mode.equals("specific") && !mode.equals("whitelist")) {
            player.sendMessage(ChatColor.RED + "Invalid mode: " + mode);
            player.sendMessage(ChatColor.YELLOW + "Valid modes: any, specific, whitelist");
            return;
        }

        // Check if changing to specific mode with no templates
        if (mode.equals("specific") && map.getAllowedCageTemplates().isEmpty()) {
            player.sendMessage(ChatColor.RED + "Cannot set mode to 'specific' without any allowed templates.");
            player.sendMessage(ChatColor.YELLOW + "Add a template first with: /cagetemplate whitelist " +
                    map.getName() + " add <template>");
            return;
        }

        // Set the mode
        map.setCageTemplateMode(mode);

        // Special handling for specific mode
        if (mode.equals("specific") && map.getAllowedCageTemplates().size() > 1) {
            // Keep only the first template
            String firstTemplate = map.getAllowedCageTemplates().get(0);
            map.clearAllowedCageTemplates();
            map.addAllowedCageTemplate(firstTemplate);
            player.sendMessage(ChatColor.YELLOW + "Keeping only the first template: " + firstTemplate);
        }

        // Save the map config
        if (map.save()) {
            player.sendMessage(ChatColor.GREEN + "Set cage template mode to '" + mode + "' for map '" +
                    map.getName() + "'");
        } else {
            player.sendMessage(ChatColor.RED + "Failed to save map configuration!");
        }
    }

    /**
     * Handles the whitelist list action.
     */
    private void handleWhitelistList(Player player, BridgeMap map) {
        String mode = map.getCageTemplateMode();
        List<String> allowedTemplates = map.getAllowedCageTemplates();

        player.sendMessage("");
        player.sendMessage(ChatColor.GREEN + "Cage template settings for map '" + map.getName() + "':");
        player.sendMessage(ChatColor.YELLOW + "• Mode: " + ChatColor.WHITE + mode);

        if (mode.equals("any")) {
            player.sendMessage(ChatColor.YELLOW + "• Status: " + ChatColor.WHITE + "Any template can be used");
        } else if (mode.equals("specific")) {
            player.sendMessage(ChatColor.YELLOW + "• Template: " + ChatColor.WHITE +
                    (allowedTemplates.isEmpty() ? "None" : allowedTemplates.get(0)));
        } else if (mode.equals("whitelist")) {
            player.sendMessage(ChatColor.YELLOW + "• Allowed templates (" + allowedTemplates.size() + "):");
            if (allowedTemplates.isEmpty()) {
                player.sendMessage(ChatColor.RED + "  No templates allowed!");
            } else {
                for (String template : allowedTemplates) {
                    player.sendMessage(ChatColor.GRAY + "  - " + template);
                }
            }
        }
    }

    /**
     * Handles the blacklist subcommand.
     * This is a convenience shortcut for removing from the whitelist.
     */
    private void handleBlacklist(Player player, String[] args) {
        if (args.length < 3) {
            player.sendMessage(ChatColor.RED + "Usage: /cagetemplate blacklist <map> <template>");
            return;
        }

        String mapName = args[1];
        String templateName = args[2];

        // Check if map exists
        BridgeMap map = configManager.loadBridgeMap(mapName);
        if (map == null) {
            player.sendMessage(ChatColor.RED + "Map '" + mapName + "' does not exist!");
            return;
        }

        // Check if the map is in whitelist mode
        String mode = map.getCageTemplateMode();
        if (!mode.equals("whitelist")) {
            player.sendMessage(ChatColor.RED + "Map '" + mapName + "' is not in whitelist mode!");
            player.sendMessage(ChatColor.YELLOW + "Set whitelist mode first: /cagetemplate whitelist " +
                    mapName + " mode whitelist");
            return;
        }

        // Check if template exists
        boolean templateExists = false;
        String[] templates = templateManager.getTemplateNames();
        for (String template : templates) {
            if (template.equalsIgnoreCase(templateName)) {
                templateName = template; // Use correct case
                templateExists = true;
                break;
            }
        }

        if (!templateExists) {
            player.sendMessage(ChatColor.RED + "Template '" + templateName + "' does not exist!");
            return;
        }

        // Remove from whitelist (blacklist)
        boolean removed = map.removeAllowedCageTemplate(templateName);

        // Save the map config
        if (map.save()) {
            if (removed) {
                player.sendMessage(ChatColor.GREEN + "Added template '" + templateName + "' to blacklist for map '" +
                        map.getName() + "'");
            } else {
                player.sendMessage(ChatColor.YELLOW + "Template '" + templateName + "' was already on the blacklist.");
            }
        } else {
            player.sendMessage(ChatColor.RED + "Failed to save map configuration!");
        }
    }

    /**
     * Shows the help message.
     * Now better organized into categories.
     */
    private void showHelp(Player player) {
        player.sendMessage("");
        player.sendMessage(ChatColor.GREEN + "==== Cage Template Commands ====");

        // Template Management
        player.sendMessage(ChatColor.GOLD + "Template Management:");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate create <name> [desc] [pub] [teamcolor]" + ChatColor.GRAY + " - Create template");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate list" + ChatColor.GRAY + " - List all templates");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate info <name>" + ChatColor.GRAY + " - View template details");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate delete <name>" + ChatColor.GRAY + " - Delete a template");

        // Creation Process
        player.sendMessage(ChatColor.GOLD + "Creation Process:");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate finalize" + ChatColor.GRAY + " - Finalize after selection");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate cancel" + ChatColor.GRAY + " - Cancel creation");

        // Preview
        player.sendMessage(ChatColor.GOLD + "Preview:");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate preview <name>" + ChatColor.GRAY + " - Preview a template");

        // Template Properties
        player.sendMessage(ChatColor.GOLD + "Template Properties:");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate public <name>" + ChatColor.GRAY + " - Make template public");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate private <name>" + ChatColor.GRAY + " - Make template private");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate teamcolor <on|off> <name>" + ChatColor.GRAY + " - Toggle team coloring");

        // Map Configuration
        player.sendMessage(ChatColor.GOLD + "Map Configuration:");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate setmap <map> <template>" + ChatColor.GRAY + " - Set specific template");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate whitelist <map> <action>" + ChatColor.GRAY + " - Manage whitelist");
        player.sendMessage(ChatColor.YELLOW + "/cagetemplate blacklist <map> <template>" + ChatColor.GRAY + " - Add to blacklist");

        player.sendMessage("");
        player.sendMessage(ChatColor.GRAY + "Note: Players can use " + ChatColor.AQUA + "/cage" +
                ChatColor.GRAY + " to preview and select public templates");
    }

    /**
     * Creates the cage selection tool item.
     */
    private ItemStack createSelectionTool() {
        ItemStack tool = new ItemStack(Material.GOLD_HOE);
        ItemMeta meta = tool.getItemMeta();

        meta.setDisplayName(ChatColor.AQUA + "Bridge Selection Tool");
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Left-click: Set position 1",
                ChatColor.GRAY + "Right-click: Set position 2",
                ChatColor.YELLOW + "Used for creating cage templates"
        ));

        // Add glint effect
        meta.addEnchant(Enchantment.DURABILITY, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);

        tool.setItemMeta(meta);
        return tool;
    }

    /**
     * Formats a location for display.
     */
    private String formatLocation(Location loc) {
        if (loc == null) return "null";
        return String.format("(%.1f, %.1f, %.1f)", loc.getX(), loc.getY(), loc.getZ());
    }
}