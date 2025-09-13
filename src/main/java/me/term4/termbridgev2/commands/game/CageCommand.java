package me.term4.termbridgev2.commands.game;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.config.CageSelectionConfig;
import me.term4.termbridgev2.gui.player.CageSelectionGUI;
import me.term4.termbridgev2.setup.CagePreviewManager;
import me.term4.termbridgev2.setup.CageTemplateManager;
import me.term4.termbridgev2.utils.MessageUtils;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Command for players to view and select cage templates.
 * Updated to include GUI support.
 */
public class CageCommand implements CommandExecutor {

    private final TermBridgeV2 plugin;
    private final CageTemplateManager templateManager;
    private final CagePreviewManager previewManager;

    public CageCommand(TermBridgeV2 plugin, CageTemplateManager templateManager, CagePreviewManager previewManager) {
        this.plugin = plugin;
        this.templateManager = templateManager;
        this.previewManager = previewManager;

        // Register the command
        plugin.getCommand("cage").setExecutor(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return true;
        }

        Player player = (Player) sender;

        // No arguments - open the GUI
        if (args.length == 0) {
            openCageGUI(player);
            return true;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            case "gui":
            case "menu":
                openCageGUI(player);
                break;

            case "list":
                listCages(player);
                break;

            case "select":
                if (args.length < 2) {
                    MessageUtils.sendError(player, "Usage: /cage select <template>");
                    return true;
                }
                selectCage(player, args[1]);
                break;

            case "preview":
                if (args.length < 2) {
                    MessageUtils.sendError(player, "Usage: /cage preview <template>");
                    return true;
                }
                previewCage(player, args[1]);
                break;

            case "exit":
                exitPreview(player);
                break;

            case "current":
                showCurrentCage(player);
                break;

            case "help":
            default:
                showHelp(player);
                break;
        }

        return true;
    }

    /**
     * Opens the cage selection GUI.
     */
    private void openCageGUI(Player player) {
        player.openInventory(CageSelectionGUI.createCageSelectionGUI(player, templateManager));
    }

    /**
     * Lists available cage templates.
     */
    private void listCages(Player player) {
        String[] templates = getAvailableTemplates(player);

        if (templates.length == 0) {
            MessageUtils.sendWarning(player, "No cage templates are available.");
            return;
        }

        player.sendMessage(ChatColor.GOLD + "════════ Available Cages ════════");

        String currentTemplate = CageSelectionConfig.getPlayerTemplate(player.getUniqueId());

        for (String template : templates) {
            boolean isSelected = template.equalsIgnoreCase(currentTemplate);
            String marker = isSelected ? ChatColor.GREEN + " ✓ [SELECTED]" : "";

            if (templateManager.isTemplatePublic(template) || template.equalsIgnoreCase("default")) {
                player.sendMessage(ChatColor.AQUA + "• " + ChatColor.WHITE + template + marker);
            } else if (player.hasPermission("termbridge.admin")) {
                player.sendMessage(ChatColor.AQUA + "• " + ChatColor.GRAY + template +
                        ChatColor.RED + " [Admin]" + marker);
            }
        }

        player.sendMessage(ChatColor.GOLD + "═══════════════════════════════");
        player.sendMessage(ChatColor.YELLOW + "Use " + ChatColor.AQUA + "/cage" +
                ChatColor.YELLOW + " to open the selection GUI!");
    }

    /**
     * Selects a cage template for the player.
     */
    private void selectCage(Player player, String templateName) {
        // Validate template access
        String validatedName = validateTemplateAccess(player, templateName);
        if (validatedName == null) {
            return;
        }

        // Save the selection
        CageSelectionConfig.setPlayerTemplate(player.getUniqueId(), validatedName);
        MessageUtils.sendSuccess(player, "Cage set to: " + ChatColor.GREEN + validatedName);

        // If in preview mode, update the preview
        if (previewManager.isInPreviewMode(player.getUniqueId())) {
            previewManager.endPreview(player);
            previewManager.startPreview(player, validatedName);
        }
    }

    /**
     * Starts a cage preview for the player.
     */
    private void previewCage(Player player, String templateName) {
        // Validate template access
        String validatedName = validateTemplateAccess(player, templateName);
        if (validatedName == null) {
            return;
        }

        // Start the preview
        if (previewManager.startPreview(player, validatedName)) {
            MessageUtils.sendSuccess(player, "Previewing cage: " + ChatColor.AQUA + validatedName);
            MessageUtils.sendInfo(player, "Use " + ChatColor.YELLOW + "/cage exit" +
                    ChatColor.AQUA + " to stop previewing.");

            // Open the preview control GUI
            player.openInventory(CageSelectionGUI.createCagePreviewGUI(player, validatedName));
        } else {
            MessageUtils.sendError(player, "Failed to start cage preview!");
        }
    }

    /**
     * Exits preview mode for the player.
     */
    private void exitPreview(Player player) {
        if (!previewManager.isInPreviewMode(player.getUniqueId())) {
            MessageUtils.sendWarning(player, "You are not in preview mode.");
            return;
        }

        previewManager.endPreview(player);
        MessageUtils.sendSuccess(player, "Exited preview mode.");
    }

    /**
     * Shows the player's current cage selection.
     */
    private void showCurrentCage(Player player) {
        String currentTemplate = CageSelectionConfig.getPlayerTemplate(player.getUniqueId());

        MessageUtils.sendInfo(player, "Your current cage: " + ChatColor.AQUA + currentTemplate);

        // Show additional info about the cage
        if (templateManager.usesTeamColoring(currentTemplate)) {
            player.sendMessage(ChatColor.GRAY + "  • Uses team colors");
        }
        if (!templateManager.isTemplatePublic(currentTemplate) && !currentTemplate.equalsIgnoreCase("default")) {
            player.sendMessage(ChatColor.GRAY + "  • " + ChatColor.RED + "Admin-only template");
        }
    }

    /**
     * Shows the help message.
     */
    private void showHelp(Player player) {
        player.sendMessage(ChatColor.GOLD + "═══════ Cage Commands ═══════");
        player.sendMessage(ChatColor.AQUA + "/cage" + ChatColor.GRAY + " - Open cage selection GUI");
        player.sendMessage(ChatColor.AQUA + "/cage list" + ChatColor.GRAY + " - List available cages");
        player.sendMessage(ChatColor.AQUA + "/cage select <name>" + ChatColor.GRAY + " - Select a cage");
        player.sendMessage(ChatColor.AQUA + "/cage preview <name>" + ChatColor.GRAY + " - Preview a cage");
        player.sendMessage(ChatColor.AQUA + "/cage exit" + ChatColor.GRAY + " - Exit preview mode");
        player.sendMessage(ChatColor.AQUA + "/cage current" + ChatColor.GRAY + " - Show your current cage");
        player.sendMessage(ChatColor.GOLD + "═════════════════════════════");
    }

    /**
     * Validates if a template is available to a player.
     */
    private String validateTemplateAccess(Player player, String templateName) {
        String[] availableTemplates = getAvailableTemplates(player);

        for (String template : availableTemplates) {
            if (template.equalsIgnoreCase(templateName)) {
                return template;
            }
        }

        MessageUtils.sendError(player, "Template '" + templateName + "' does not exist or is not available to you.");
        MessageUtils.sendInfo(player, "Use " + ChatColor.AQUA + "/cage list" +
                ChatColor.YELLOW + " to see available templates.");
        return null;
    }

    /**
     * Gets the available templates for a player.
     */
    private String[] getAvailableTemplates(Player player) {
        String[] allTemplates = templateManager.getTemplateNames();

        if (player.hasPermission("termbridge.admin")) {
            return allTemplates;
        }

        List<String> availableTemplates = new ArrayList<>();
        for (String template : allTemplates) {
            if (template.equalsIgnoreCase("default") || templateManager.isTemplatePublic(template)) {
                availableTemplates.add(template);
            }
        }

        return availableTemplates.toArray(new String[0]);
    }
}