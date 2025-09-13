package me.term4.termbridgev2.gui.setup;

import me.term4.termbridgev2.config.BridgeMap;
import me.term4.termbridgev2.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Arrays;

/**
 * GUI for toggling respawn location protection.
 */
public class RespawnProtectionGUI {

    private static final int GUI_SIZE = 9;
    private final JavaPlugin plugin;

    public RespawnProtectionGUI(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Opens the respawn protection settings GUI for a player.
     *
     * @param player The player viewing the GUI
     * @param mapName The name of the map being edited
     */
    public void openRespawnProtectionGUI(Player player, String mapName) {
        // Create inventory with title
        Inventory inv = Bukkit.createInventory(null, GUI_SIZE,
                ChatColor.DARK_AQUA + "Respawn Protection: " + mapName);

        // Load the map configuration
        ConfigManager configManager = ConfigManager.getInstance();
        BridgeMap mapConfig = configManager.loadBridgeMap(mapName);

        if (mapConfig == null) {
            player.sendMessage(ChatColor.RED + "Failed to load map configuration for " + mapName);
            return;
        }

        // Determine protection status
        boolean isProtected = mapConfig.isRespawnProtected();

        // Add explanation item
        inv.setItem(0, createInfoItem(Material.BOOK,
                ChatColor.YELLOW + "Respawn Protection",
                "When enabled, players cannot build on",
                "respawn locations (prevents spawn camping)",
                "Current: " + (isProtected ? ChatColor.GREEN + "ENABLED" : ChatColor.RED + "DISABLED")));

        // Add enable button (glowing if already enabled)
        inv.setItem(3, createToggleButton(Material.EMERALD_BLOCK, (short)0,
                ChatColor.GREEN + "Enable Protection",
                isProtected,
                "Players cannot build on respawn locations",
                "Prevents spawn camping"));

        // Add disable button (glowing if already disabled)
        inv.setItem(5, createToggleButton(Material.REDSTONE_BLOCK, (short)0,
                ChatColor.RED + "Disable Protection",
                !isProtected,
                "Players can build anywhere",
                "May allow spawn camping"));

        // Add back button
        inv.setItem(8, createButton(Material.BARRIER,
                ChatColor.RED + "Back",
                "Return to map editor"));

        // Show the GUI
        player.openInventory(inv);
    }

    /**
     * Toggles respawn protection for a map.
     *
     * @param player The player making the change
     * @param mapName The map name
     * @param enableProtection Whether to enable protection
     * @return True if successful
     */
    public boolean toggleRespawnProtection(Player player, String mapName, boolean enableProtection) {
        ConfigManager configManager = ConfigManager.getInstance();
        BridgeMap mapConfig = configManager.loadBridgeMap(mapName);

        if (mapConfig == null) {
            player.sendMessage(ChatColor.RED + "Failed to load map configuration for " + mapName);
            return false;
        }

        // Set the protection setting
        mapConfig.setProtectRespawnLocation(enableProtection);
        boolean success = mapConfig.save();

        if (success) {
            String status = enableProtection ? "enabled" : "disabled";
            player.sendMessage(ChatColor.GREEN + "Respawn location protection " + status + " for map " + mapName);
        } else {
            player.sendMessage(ChatColor.RED + "Failed to save map configuration.");
        }

        return success;
    }

    /**
     * Creates an info item for the GUI.
     */
    private ItemStack createInfoItem(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(lore));
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Creates a toggle button for the GUI.
     */
    private ItemStack createToggleButton(Material material, short data, String name, boolean isSelected, String... lore) {
        ItemStack item = new ItemStack(material, 1, data);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);

        if (isSelected) {
            // Add "CURRENTLY SELECTED" to the beginning of the lore
            String[] newLore = new String[lore.length + 1];
            newLore[0] = ChatColor.GREEN + "CURRENTLY SELECTED";
            System.arraycopy(lore, 0, newLore, 1, lore.length);
            meta.setLore(Arrays.asList(newLore));

            // Make it glow
            meta.addEnchant(org.bukkit.enchantments.Enchantment.DURABILITY, 1, true);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS);
        } else {
            meta.setLore(Arrays.asList(lore));
        }

        item.setItemMeta(meta);
        return item;
    }

    /**
     * Creates a basic button for the GUI.
     */
    private ItemStack createButton(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(lore));
        item.setItemMeta(meta);
        return item;
    }
}