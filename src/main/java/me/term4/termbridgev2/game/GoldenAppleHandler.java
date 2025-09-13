package me.term4.termbridgev2.game;

import org.bukkit.Effect;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Handles custom golden apple consumption across different game states.
 */
public class GoldenAppleHandler {

    /**
     * Handles a player attempting to consume a golden apple.
     * Cancels the vanilla event and applies custom effects.
     *
     * @param player The player
     * @param handItem The item in the player's hand
     * @return true if a golden apple was successfully consumed
     */
    public static boolean handleGoldenAppleConsumption(Player player, ItemStack handItem) {
        // Verify it's a golden apple
        if (handItem == null || handItem.getType() != Material.GOLDEN_APPLE) {
            return false;
        }

        // Remove one golden apple
        if (handItem.getAmount() > 1) {
            handItem.setAmount(handItem.getAmount() - 1);
            player.setItemInHand(handItem);
        } else {
            player.setItemInHand(null);
        }

        // Apply custom effects:

        // 1. Heal to full health
        player.setHealth(20.0);

        // 2. Apply 1 minute absorption if player doesn't have it already
        if (!player.hasPotionEffect(PotionEffectType.ABSORPTION)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 20 * 60, 0)); // 60 seconds
        }

        return true;
    }
}