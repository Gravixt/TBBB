package me.term4.termbridgev2.gui.player;

import me.term4.termbridgev2.utils.GUIBuilder;
import me.term4.termbridgev2.config.CageSelectionConfig;
import me.term4.termbridgev2.setup.CageTemplateManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * GUI for players to select their cage template - FIXED VERSION.
 * This GUI is currently unused but ready for implementation.
 */
public class CageSelectionGUI {

    public static Inventory createCageSelectionGUI(Player player, CageTemplateManager cageManager) {
        // Get available templates using the ACTUAL method name
        String[] templateArray = cageManager.getTemplateNames();
        Set<String> templates = new HashSet<>(Arrays.asList(templateArray));

        // Filter to only show public templates for non-admin players
        if (!player.hasPermission("termbridge.admin")) {
            Set<String> publicTemplates = new HashSet<>();
            for (String template : templates) {
                if (template.equalsIgnoreCase("default") || cageManager.isTemplatePublic(template)) {
                    publicTemplates.add(template);
                }
            }
            templates = publicTemplates;
        }

        // Calculate GUI size (multiple of 9)
        int size = Math.min(54, ((templates.size() + 17) / 9) * 9); // Added extra space for buttons
        if (size < 27) size = 27; // Minimum 3 rows

        // Create inventory
        Inventory inv = Bukkit.createInventory(null, size,
                ChatColor.DARK_AQUA + "Select a Cage");

        // Get player's current selection
        String currentTemplate = CageSelectionConfig.getPlayerTemplate(player.getUniqueId());

        // Add info item at the top
        inv.setItem(4, GUIBuilder.createInfoItem(
                ChatColor.GOLD + "Cage Selection",
                "Choose your spawn cage design",
                "Click a cage to select it",
                "",
                "Current: " + ChatColor.AQUA + currentTemplate
        ));

        // Add template options starting from row 2
        int slot = 9;
        for (String templateName : templates) {
            if (slot >= size - 9) break; // Leave last row for buttons

            boolean isSelected = templateName.equalsIgnoreCase(currentTemplate);
            Material material = isSelected ? Material.GOLD_BLOCK : Material.IRON_FENCE;

            ItemStack cageItem;
            if (isSelected) {
                // Create a glowing item for the selected cage
                cageItem = GUIBuilder.createMenuItem(
                        material,
                        ChatColor.GREEN + templateName,
                        "SELECTED",
                        "This is your current cage"
                );
            } else {
                cageItem = GUIBuilder.createActionItem(
                        material,
                        ChatColor.YELLOW + templateName,
                        "Click to select this cage",
                        "Preview before selecting!"
                );
            }

            inv.setItem(slot, cageItem);
            slot++;
        }

        // Bottom row buttons

        // Add preview button
        inv.setItem(size - 5, GUIBuilder.createActionItem(
                Material.EYE_OF_ENDER,
                ChatColor.LIGHT_PURPLE + "Preview Mode",
                "See cages before selecting",
                "Right-click a cage to preview"
        ));

        // Add reset to default button
        inv.setItem(size - 7, GUIBuilder.createActionItem(
                Material.PAPER,
                ChatColor.YELLOW + "Reset to Default",
                "Use the default cage"
        ));

        // Add close button
        inv.setItem(size - 1, GUIBuilder.createCloseButton());

        return inv;
    }

    /**
     * Creates a cage preview GUI.
     */
    public static Inventory createCagePreviewGUI(Player player, String templateName) {
        Inventory inv = Bukkit.createInventory(null, 9,
                ChatColor.DARK_AQUA + "Preview: " + templateName);

        // Info about the cage
        inv.setItem(0, GUIBuilder.createInfoItem(
                ChatColor.GOLD + templateName,
                "This is a preview of the cage",
                "You are currently viewing it in-game"
        ));

        // Select button
        inv.setItem(3, GUIBuilder.createActionItem(
                Material.EMERALD,
                ChatColor.GREEN + "Select This Cage",
                "Click to use this cage"
        ));

        // Continue browsing button
        inv.setItem(5, GUIBuilder.createActionItem(
                Material.COMPASS,
                ChatColor.YELLOW + "Browse More",
                "Return to cage selection"
        ));

        // Exit preview button
        inv.setItem(8, GUIBuilder.createActionItem(
                Material.BARRIER,
                ChatColor.RED + "Exit Preview",
                "Return to normal world"
        ));

        return inv;
    }
}