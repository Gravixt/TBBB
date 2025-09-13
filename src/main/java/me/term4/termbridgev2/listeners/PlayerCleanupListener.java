package me.term4.termbridgev2.listeners;

import me.term4.termbridgev2.config.CageSelectionConfig;
import static me.term4.termbridgev2.utils.LogUtil.*;
import me.term4.termbridgev2.config.KitConfig;
import me.term4.termbridgev2.game.GameManager;
import me.term4.termbridgev2.game.GearManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.UUID;
import java.util.logging.Level;

/**
 * Handles cleanup of player data when they disconnect to prevent memory leaks.
 */
public class PlayerCleanupListener implements Listener {

    private final JavaPlugin plugin;

    public PlayerCleanupListener(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();

        // Clean up each system that stores player data
        try {
            // Clean up cage selections
            CageSelectionConfig.cleanupPlayer(playerId);

            // Clean up kit layouts
            KitConfig.cleanupPlayer(playerId);

            // Clean up gear manager data
            GearManager.cleanupPlayer(playerId);

            // Remove from any pending duels, edit sessions, etc.
            cleanupPendingActions(playerId);

            info("Cleaned up data for player: " + event.getPlayer().getName());

        } catch (Exception e) {
            warn("Error during player cleanup for " + event.getPlayer().getName(), e);
        }
    }

    private void cleanupPendingActions(UUID playerId) {
        // Clean up any other temporary data
        // This is where you'd clean up things like:
        // - Pending duel requests
        // - Edit sessions
        // - Preview sessions
        // etc.
    }
}