package me.term4.termbridgev2.game;

import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages player gear and kit distribution.
 */
public class GearManager {
    // Store player kit preferences (slot arrangements)
    private static final Map<UUID, KitLayout> playerKitLayouts = new HashMap<>();

    /**
     * Gives a player their kit based on team.
     *
     * @param player The player
     * @param isRedTeam Whether the player is on the red team
     */
    public static void giveKit(Player player, boolean isRedTeam) {
        // Use the simplified kit manager with the appropriate team color
        KitManager.giveBridgeKit(player, isRedTeam ? ChatColor.RED : ChatColor.BLUE);
    }

    /**
     * Removes a player's data from memory when they disconnect.
     *
     * @param playerId The UUID of the player to clean up
     */
    public static void cleanupPlayer(UUID playerId) {
        playerKitLayouts.remove(playerId);
    }
}