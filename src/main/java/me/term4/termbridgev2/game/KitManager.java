package me.term4.termbridgev2.game;

import me.term4.termbridgev2.config.KitConfig;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.*;

/**
 * Manages player kits and equipment for the bridge duels.
 * Uses a simplified approach where players can fully customize their inventory layout.
 */
public class KitManager {

    private static final Random random = new Random();

    // Available team colors for random color selection
    private static final ChatColor[] AVAILABLE_COLORS = {
            ChatColor.RED, ChatColor.BLUE, ChatColor.GREEN, ChatColor.YELLOW,
            ChatColor.AQUA, ChatColor.GOLD, ChatColor.LIGHT_PURPLE, ChatColor.DARK_PURPLE,
            ChatColor.DARK_AQUA, ChatColor.DARK_GREEN
    };

    /**
     * Gives a player their kit with the specified team color.
     * Uses the player's saved kit layout if available.
     *
     * @param player The player to give the kit to
     * @param teamColor The ChatColor representing the player's team
     */
    public static void giveBridgeKit(Player player, ChatColor teamColor) {
        // Clear inventory first
        player.getInventory().clear();

        // Give armor
        giveArmor(player, teamColor);

        // Load the player's saved kit layout from the config
        Map<Integer, ItemData> layout = KitConfig.getPlayerKitLayout(player);

        // Create base items
        ItemStack sword = createUnbreakableItem(Material.IRON_SWORD);
        ItemStack bow = createUnbreakableItem(Material.BOW);
        ItemStack pickaxe = createUnbreakableItem(Material.DIAMOND_PICKAXE);
        pickaxe.addEnchantment(Enchantment.DIG_SPEED, 2);
        ItemStack gapple = new ItemStack(Material.GOLDEN_APPLE, 8);
        ItemStack arrow = new ItemStack(Material.ARROW, 1);

        // Get the clay color from the team color
        byte dataValue = getClayColorFromChatColor(teamColor);

        // Set items according to the saved layout
        for (Map.Entry<Integer, ItemData> entry : layout.entrySet()) {
            int slot = entry.getKey();
            ItemData data = entry.getValue();

            switch (data.getType()) {
                case "SWORD":
                    player.getInventory().setItem(slot, sword);
                    break;
                case "BOW":
                    player.getInventory().setItem(slot, bow);
                    break;
                case "PICKAXE":
                    player.getInventory().setItem(slot, pickaxe);
                    break;
                case "BLOCKS":
                    // Create a stack of blocks with the saved amount
                    ItemStack blocks = new ItemStack(Material.STAINED_CLAY, data.getAmount(), dataValue);
                    player.getInventory().setItem(slot, blocks);
                    break;
                case "GOLDEN_APPLE":
                    player.getInventory().setItem(slot, gapple);
                    break;
                case "ARROW":
                    player.getInventory().setItem(slot, arrow);
                    break;
            }
        }

        // Update player's inventory
        player.updateInventory();
    }

    /**
     * Gives a player the bridge kit with a random team color.
     * This is for kit layout editing or non-competitive usage.
     *
     * @param player The player to give the kit to
     */
    public static void giveBridgeKitForEditing(Player player) {
        // Clear inventory first
        player.getInventory().clear();

        // Get a random color for the editing session
        ChatColor randomColor = AVAILABLE_COLORS[random.nextInt(AVAILABLE_COLORS.length)];

        // Give armor with random color
        giveArmor(player, randomColor);

        // Create editable items with identifiers
        ItemStack sword = createEditableItem(Material.IRON_SWORD, "Sword", "SWORD");
        ItemStack bow = createEditableItem(Material.BOW, "Bow", "BOW");
        ItemStack pickaxe = createEditableItem(Material.DIAMOND_PICKAXE, "Pickaxe", "PICKAXE");
        pickaxe.addEnchantment(Enchantment.DIG_SPEED, 2);
        ItemStack gapple = createEditableItem(Material.GOLDEN_APPLE, "Golden Apples", "GOLDEN_APPLE", 8);
        ItemStack arrow = createEditableItem(Material.ARROW, "Arrow", "ARROW");

        // Create blocks for the player to work with
        byte dataValue = getClayColorFromChatColor(randomColor);
        ItemStack blocks64 = createEditableItem(Material.STAINED_CLAY, "Blocks", "BLOCKS", dataValue, 64);

        // Load the player's existing layout if available
        Map<Integer, ItemData> layout = KitConfig.getPlayerKitLayout(player);

        // Track how many block stacks have been assigned
        int blockStacksAssigned = 0;

        // If the player has a saved layout, use it
        if (!layout.isEmpty()) {
            for (Map.Entry<Integer, ItemData> entry : layout.entrySet()) {
                int slot = entry.getKey();
                ItemData data = entry.getValue();

                switch (data.getType()) {
                    case "SWORD":
                        player.getInventory().setItem(slot, sword);
                        break;
                    case "BOW":
                        player.getInventory().setItem(slot, bow);
                        break;
                    case "PICKAXE":
                        player.getInventory().setItem(slot, pickaxe);
                        break;
                    case "BLOCKS":
                        // Create a stack of blocks with the saved amount
                        ItemStack blocksWithAmount = createEditableItem(
                                Material.STAINED_CLAY, "Blocks", "BLOCKS", dataValue, data.getAmount());
                        player.getInventory().setItem(slot, blocksWithAmount);
                        blockStacksAssigned++;
                        break;
                    case "GOLDEN_APPLE":
                        player.getInventory().setItem(slot, gapple);
                        break;
                    case "ARROW":
                        player.getInventory().setItem(slot, arrow);
                        break;
                }
            }

            // Ensure player has at least 2 block stacks
            if (blockStacksAssigned < 2) {
                // Find empty slots in hotbar to add additional block stacks
                for (int slot = 0; slot < 9; slot++) {
                    if (player.getInventory().getItem(slot) == null && blockStacksAssigned < 2) {
                        player.getInventory().setItem(slot, blocks64.clone());
                        blockStacksAssigned++;
                    }
                }
            }
        } else {
            // Use a default layout if the player has no saved layout
            player.getInventory().setItem(0, sword);
            player.getInventory().setItem(1, bow);
            player.getInventory().setItem(2, pickaxe);
            player.getInventory().setItem(3, blocks64.clone());  // First block stack
            player.getInventory().setItem(4, blocks64.clone());  // Second block stack
            player.getInventory().setItem(5, gapple);
            player.getInventory().setItem(8, arrow);
        }

        // Update player's inventory
        player.updateInventory();
    }

    /**
     * Saves a player's current kit layout.
     *
     * @param player The player whose kit to save
     * @return true if the save was successful
     */
    public static boolean savePlayerKitLayout(Player player) {
        // Create a new layout to save
        Map<Integer, ItemData> layout = new HashMap<>();

        // Check each slot in the hotbar
        for (int slot = 0; slot < 9; slot++) {
            ItemStack item = player.getInventory().getItem(slot);

            // Skip empty slots
            if (item == null || item.getType() == Material.AIR) {
                continue;
            }

            // If it's one of our editable items, save its position and type
            String itemType = getItemType(item);
            if (itemType != null) {
                int amount = item.getAmount();
                layout.put(slot, new ItemData(itemType, amount));
            }
        }

        // Save the layout to the config
        return KitConfig.savePlayerKitLayout(player, layout);
    }

    /**
     * Gets the item type from an editable item.
     *
     * @param item The item to check
     * @return The item type or null if not an editable item
     */
    private static String getItemType(ItemStack item) {
        if (item == null || !item.hasItemMeta() || !item.getItemMeta().hasLore()) {
            return null;
        }

        ItemMeta meta = item.getItemMeta();
        for (String lore : meta.getLore()) {
            if (lore.startsWith(ChatColor.GRAY + "Kit Item: ")) {
                return lore.substring((ChatColor.GRAY + "Kit Item: ").length());
            }
        }

        return null;
    }

    /**
     * Creates an item for kit editing with special lore.
     *
     * @param material The material
     * @param name The display name
     * @param identifier The item type identifier
     * @return The created item
     */
    private static ItemStack createEditableItem(Material material, String name, String identifier) {
        return createEditableItem(material, name, identifier, (byte)0, 1);
    }

    /**
     * Creates an item for kit editing with special lore and a custom amount.
     *
     * @param material The material
     * @param name The display name
     * @param identifier The item type identifier
     * @param amount The amount
     * @return The created item
     */
    private static ItemStack createEditableItem(Material material, String name, String identifier, int amount) {
        return createEditableItem(material, name, identifier, (byte)0, amount);
    }

    /**
     * Creates an item for kit editing with special lore, data value, and amount.
     *
     * @param material The material
     * @param name The display name
     * @param identifier The item type identifier
     * @param data The data value
     * @param amount The amount
     * @return The created item
     */
    private static ItemStack createEditableItem(Material material, String name, String identifier, byte data, int amount) {
        ItemStack item = new ItemStack(material, amount, data);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(ChatColor.AQUA + name);
        meta.setLore(Arrays.asList(
                ChatColor.GRAY + "Kit Item: " + identifier,
                ChatColor.YELLOW + "Place in your hotbar",
                ChatColor.YELLOW + "where you want it in-game"
        ));

        item.setItemMeta(meta);
        return item;
    }

    /**
     * Gives armor pieces to the player.
     *
     * @param player The player
     * @param teamColor The team color
     */
    private static void giveArmor(Player player, ChatColor teamColor) {
        // No helmet
        player.getInventory().setHelmet(null);

        // Colored leather armor for the rest
        player.getInventory().setChestplate(createColoredArmor(Material.LEATHER_CHESTPLATE, teamColor));
        player.getInventory().setLeggings(createColoredArmor(Material.LEATHER_LEGGINGS, teamColor));
        player.getInventory().setBoots(createColoredArmor(Material.LEATHER_BOOTS, teamColor));
    }

    /**
     * Creates an unbreakable item with the specified material.
     *
     * @param material The material
     * @return The created item
     */
    private static ItemStack createUnbreakableItem(Material material) {
        ItemStack item = new ItemStack(material, 1);
        ItemMeta meta = item.getItemMeta();
        meta.spigot().setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Creates a colored leather armor piece.
     *
     * @param material The armor material
     * @param teamColor The team color
     * @return The colored armor item
     */
    private static ItemStack createColoredArmor(Material material, ChatColor teamColor) {
        // Convert ChatColor to Bukkit Color
        Color color = chatColorToColor(teamColor);

        ItemStack item = new ItemStack(material, 1);
        LeatherArmorMeta meta = (LeatherArmorMeta) item.getItemMeta();
        meta.setColor(color);
        meta.spigot().setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        item.setItemMeta(meta);

        return item;
    }

    /**
     * Converts a ChatColor to a Bukkit Color.
     *
     * @param chatColor The ChatColor
     * @return The corresponding Color
     */
    private static Color chatColorToColor(ChatColor chatColor) {
        switch (chatColor) {
            case RED:
                return Color.RED;
            case BLUE:
                return Color.BLUE;
            case GREEN:
                return Color.GREEN;
            case AQUA:
                return Color.AQUA;
            case YELLOW:
                return Color.YELLOW;
            case GOLD:
                return Color.fromRGB(255, 170, 0);
            case LIGHT_PURPLE:
                return Color.fromRGB(255, 85, 255);
            case DARK_PURPLE:
                return Color.PURPLE;
            case DARK_AQUA:
                return Color.TEAL;
            case DARK_GREEN:
                return Color.fromRGB(0, 100, 0); // Dark green
            case DARK_RED:
                return Color.fromRGB(139, 0, 0); // Dark red
            case DARK_BLUE:
                return Color.fromRGB(0, 0, 139); // Dark blue
            case BLACK:
                return Color.BLACK;
            case DARK_GRAY:
                return Color.fromRGB(64, 64, 64); // Dark gray
            case GRAY:
                return Color.GRAY;
            case WHITE:
            default:
                return Color.WHITE;
        }
    }

    /**
     * Gets the clay color data value from a ChatColor.
     *
     * @param chatColor The ChatColor
     * @return The corresponding clay data value
     */
    private static byte getClayColorFromChatColor(ChatColor chatColor) {
        switch (chatColor) {
            case RED:
                return 14; // Red clay
            case BLUE:
                return 11; // Blue clay
            case GREEN:
                return 13; // Green clay
            case YELLOW:
                return 4;  // Yellow clay
            case AQUA:
                return 3;  // Light blue clay
            case GOLD:
                return 1;  // Orange clay
            case LIGHT_PURPLE:
                return 2;  // Magenta clay
            case DARK_PURPLE:
                return 10; // Purple clay
            case DARK_AQUA:
                return 9;  // Cyan clay
            case DARK_GREEN:
                return 13; // Green clay
            case DARK_RED:
                return 14; // Red clay
            case DARK_BLUE:
                return 11; // Blue clay
            case BLACK:
                return 15; // Black clay
            case DARK_GRAY:
                return 7;  // Gray clay
            case GRAY:
                return 8;  // Light gray clay
            case WHITE:
            default:
                return 0;  // White clay
        }
    }

    /**
     * Data class to store item information.
     */
    public static class ItemData {
        private final String type;
        private final int amount;

        public ItemData(String type, int amount) {
            this.type = type;
            this.amount = amount;
        }

        public String getType() {
            return type;
        }

        public int getAmount() {
            return amount;
        }
    }
}