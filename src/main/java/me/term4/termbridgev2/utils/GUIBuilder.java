package me.term4.termbridgev2.utils;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Utility class for creating GUI items consistently across the plugin.
 * Eliminates duplicate ItemStack creation code.
 */
public class GUIBuilder {

    // ==================== CORE ITEM CREATION ====================

    /**
     * Creates a menu item with status indicator (the most common GUI item type).
     * Used in map editor, team settings, etc.
     *
     * @param material The item material
     * @param name The display name
     * @param status The status (Complete/Incomplete/etc)
     * @param description The description text
     * @return The created ItemStack
     */
    public static ItemStack createMenuItem(Material material, String name, String status, String description) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Status: " + ChatColor.WHITE + status,
                ChatColor.GRAY + description
        ));

        // Add enchantment glow for completed items
        if (status.equalsIgnoreCase("Complete")) {
            meta.addEnchant(Enchantment.DURABILITY, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        item.setItemMeta(meta);
        return item;
    }

    /**
     * Creates a menu item with custom data value (for colored wool, etc).
     *
     * @param material The item material
     * @param data The data value (for color, etc)
     * @param name The display name
     * @param status The status text
     * @param description The description
     * @return The created ItemStack
     */
    public static ItemStack createMenuItem(Material material, short data, String name, String status, String description) {
        ItemStack item = new ItemStack(material, 1, data);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Status: " + ChatColor.WHITE + status,
                ChatColor.GRAY + description
        ));

        if (status.equalsIgnoreCase("Complete")) {
            meta.addEnchant(Enchantment.DURABILITY, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        item.setItemMeta(meta);
        return item;
    }

    /**
     * Creates an action item (clickable button).
     *
     * @param material The item material
     * @param name The display name
     * @param lore The lore lines
     * @return The created ItemStack
     */
    public static ItemStack createActionItem(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(name);

        if (lore.length > 0) {
            List<String> loreList = new ArrayList<>();
            for (String line : lore) {
                if (line != null && !line.isEmpty()) {
                    loreList.add(ChatColor.GRAY + line);
                }
            }
            meta.setLore(loreList);
        }

        // Action items always have enchantment glow
        meta.addEnchant(Enchantment.DURABILITY, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);

        item.setItemMeta(meta);
        return item;
    }

    // ==================== SPECIALIZED ITEMS ====================

    /**
     * Creates a height selection item for build height GUI.
     *
     * @param height The height value
     * @param selected Whether this height is currently selected
     * @return The created ItemStack
     */
    public static ItemStack createHeightItem(int height, boolean selected) {
        Material material = selected ? Material.GOLD_BLOCK : Material.IRON_BLOCK;
        ItemStack item = new ItemStack(material, height); // Stack size shows the height
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(ChatColor.AQUA + String.valueOf(height) + " Blocks");

        List<String> lore = new ArrayList<>();
        if (selected) {
            lore.add(ChatColor.GREEN + "✓ SELECTED");
            meta.addEnchant(Enchantment.DURABILITY, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        } else {
            lore.add(ChatColor.GRAY + "Click to select");
        }
        meta.setLore(lore);

        item.setItemMeta(meta);
        return item;
    }

    /**
     * Creates an info/help item (usually a book).
     *
     * @param title The title
     * @param info The info lines
     * @return The created ItemStack
     */
    public static ItemStack createInfoItem(String title, String... info) {
        ItemStack item = new ItemStack(Material.BOOK);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(title);

        List<String> lore = new ArrayList<>();
        for (String line : info) {
            // Auto-wrap long lines
            if (line.length() > 40) {
                String[] words = line.split(" ");
                StringBuilder currentLine = new StringBuilder();

                for (String word : words) {
                    if (currentLine.length() + word.length() > 40) {
                        lore.add(ChatColor.GRAY + currentLine.toString().trim());
                        currentLine = new StringBuilder(word).append(" ");
                    } else {
                        currentLine.append(word).append(" ");
                    }
                }
                if (currentLine.length() > 0) {
                    lore.add(ChatColor.GRAY + currentLine.toString().trim());
                }
            } else {
                lore.add(ChatColor.GRAY + line);
            }
        }
        meta.setLore(lore);

        item.setItemMeta(meta);
        return item;
    }

    /**
     * Creates a toggle item (on/off states).
     *
     * @param enabled Whether the toggle is enabled
     * @param enabledName The name when enabled
     * @param disabledName The name when disabled
     * @param description The description
     * @return The created ItemStack
     */
    public static ItemStack createToggleItem(boolean enabled, String enabledName, String disabledName, String description) {
        Material material = enabled ? Material.REDSTONE_TORCH_ON : Material.REDSTONE_TORCH_OFF;
        String name = enabled ? enabledName : disabledName;
        String status = enabled ? "Enabled" : "Disabled";

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Status: " + (enabled ? ChatColor.GREEN : ChatColor.RED) + status,
                ChatColor.GRAY + description,
                ChatColor.YELLOW + "Click to toggle"
        ));

        if (enabled) {
            meta.addEnchant(Enchantment.DURABILITY, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        item.setItemMeta(meta);
        return item;
    }

    // ==================== NAVIGATION ITEMS ====================

    /**
     * Creates a back button.
     *
     * @return The back button ItemStack
     */
    public static ItemStack createBackButton() {
        return createActionItem(Material.BARRIER,
                ChatColor.RED + "Back",
                "Return to previous menu");
    }

    /**
     * Creates a close button.
     *
     * @return The close button ItemStack
     */
    public static ItemStack createCloseButton() {
        return createActionItem(Material.BARRIER,
                ChatColor.DARK_RED + "Close",
                "Close this menu");
    }

    /**
     * Creates a save button.
     *
     * @return The save button ItemStack
     */
    public static ItemStack createSaveButton() {
        return createActionItem(Material.EMERALD,
                ChatColor.GREEN + "Save",
                "Save changes");
    }

    /**
     * Creates a delete button with warning.
     *
     * @param itemName What will be deleted
     * @return The delete button ItemStack
     */
    public static ItemStack createDeleteButton(String itemName) {
        return createActionItem(Material.TNT,
                ChatColor.RED + "Delete " + itemName,
                ChatColor.DARK_RED + "⚠ This action cannot be undone!",
                "Click again to confirm");
    }

    // ==================== SPECIAL TOOLS ====================

    /**
     * Creates the region selection tool.
     *
     * @return The selection tool ItemStack
     */
    public static ItemStack createSelectionTool() {
        ItemStack tool = new ItemStack(Material.GOLD_SPADE);
        ItemMeta meta = tool.getItemMeta();

        meta.setDisplayName(ChatColor.AQUA + "Bridge Selection Tool");
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Left-click: " + ChatColor.YELLOW + "Set position 1",
                ChatColor.GRAY + "Right-click: " + ChatColor.YELLOW + "Set position 2",
                "",
                ChatColor.DARK_GRAY + "Use this tool to select",
                ChatColor.DARK_GRAY + "regions for your map"
        ));

        meta.addEnchant(Enchantment.DURABILITY, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);

        tool.setItemMeta(meta);
        return tool;
    }

    /**
     * Creates the kit layout editor item.
     *
     * @return The kit editor ItemStack
     */
    public static ItemStack createKitEditor() {
        ItemStack item = new ItemStack(Material.CHEST);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(ChatColor.GOLD + "Kit Layout Editor");
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Click to open the kit editor",
                ChatColor.GRAY + "Arrange items in your hotbar",
                ChatColor.GRAY + "then save your layout"
        ));

        meta.addEnchant(Enchantment.DURABILITY, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);

        item.setItemMeta(meta);
        return item;
    }

    // ==================== PLAYER HEADS ====================

    /**
     * Creates a player head item.
     *
     * @param playerName The player's name
     * @param displayName The display name for the item
     * @param lore The lore lines
     * @return The player head ItemStack
     */
    public static ItemStack createPlayerHead(String playerName, String displayName, String... lore) {
        ItemStack head = new ItemStack(Material.SKULL_ITEM, 1, (short) 3);
        SkullMeta meta = (SkullMeta) head.getItemMeta();

        meta.setOwner(playerName);
        meta.setDisplayName(displayName);

        if (lore.length > 0) {
            List<String> loreList = new ArrayList<>();
            for (String line : lore) {
                loreList.add(ChatColor.GRAY + line);
            }
            meta.setLore(loreList);
        }

        head.setItemMeta(meta);
        return head;
    }

    // ==================== FILLER ITEMS ====================

    /**
     * Creates a glass pane filler item.
     *
     * @param color The glass color (0-15)
     * @return The glass pane ItemStack
     */
    public static ItemStack createFillerGlass(short color) {
        ItemStack glass = new ItemStack(Material.STAINED_GLASS_PANE, 1, color);
        ItemMeta meta = glass.getItemMeta();
        meta.setDisplayName(" "); // Empty name
        glass.setItemMeta(meta);
        return glass;
    }

    /**
     * Creates a gray glass pane filler.
     *
     * @return The gray glass pane ItemStack
     */
    public static ItemStack createGrayFiller() {
        return createFillerGlass((short) 7);
    }

    // ==================== UTILITY METHODS ====================

    /**
     * Adds an enchantment glow to an existing item.
     *
     * @param item The item to add glow to
     * @return The same item with glow added
     */
    public static ItemStack addGlow(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.addEnchant(Enchantment.DURABILITY, 1, true);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Updates the lore of an existing item.
     *
     * @param item The item to update
     * @param lore The new lore lines
     * @return The same item with updated lore
     */
    public static ItemStack updateLore(ItemStack item, String... lore) {
        ItemMeta meta = item.getItemMeta();
        List<String> loreList = new ArrayList<>();
        for (String line : lore) {
            loreList.add(ChatColor.GRAY + line);
        }
        meta.setLore(loreList);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Checks if an item is the selection tool.
     *
     * @param item The item to check
     * @return true if it's the selection tool
     */
    public static boolean isSelectionTool(ItemStack item) {
        if (item == null || item.getType() != Material.GOLD_SPADE) {
            return false;
        }

        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.hasDisplayName() &&
                meta.getDisplayName().contains("Selection Tool");
    }
}