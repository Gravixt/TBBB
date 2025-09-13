package me.term4.termbridgev2.listeners.player;

import me.term4.termbridgev2.party.PartyManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Handles cleanup when players disconnect.
 */
public class PartyCleanupListener implements Listener {

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        PartyManager partyManager = PartyManager.getInstance();

        // Remove player from their party if they're in one
        if (partyManager.isInParty(event.getPlayer().getUniqueId())) {
            partyManager.removePlayerFromParty(event.getPlayer());
        }

        // Clean up any pending invites
        partyManager.cleanupPlayerInvites(event.getPlayer().getUniqueId());
    }
}