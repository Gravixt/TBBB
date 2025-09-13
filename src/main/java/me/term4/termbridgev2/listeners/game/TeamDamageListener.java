package me.term4.termbridgev2.listeners.game;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.game.Game;
import me.term4.termbridgev2.game.GameManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/**
 * Handles damage between team members during games.
 * Party members are always on the same team, so this handles party friendly fire too.
 */
public class TeamDamageListener implements Listener {

    private final TermBridgeV2 plugin;
    private final GameManager gameManager;

    public TeamDamageListener(TermBridgeV2 plugin) {
        this.plugin = plugin;
        this.gameManager = GameManager.getInstance();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        // Check if both entities are players
        if (!(event.getEntity() instanceof Player) || !(event.getDamager() instanceof Player)) {
            return;
        }

        Player victim = (Player) event.getEntity();
        Player attacker = (Player) event.getDamager();

        // ONLY check team damage if they're in a game
        if (gameManager.isInGame(victim.getUniqueId()) && gameManager.isInGame(attacker.getUniqueId())) {
            Game victimGame = gameManager.getPlayerGame(victim.getUniqueId());
            Game attackerGame = gameManager.getPlayerGame(attacker.getUniqueId());

            // If in the same game, check if on same team
            if (victimGame != null && attackerGame != null &&
                    victimGame.getGameId().equals(attackerGame.getGameId())) {

                // Check if they're on the same team (this covers party members too since they're always on same team)
                if (victimGame.getPlayerTeam(victim.getUniqueId()) != null &&
                        victimGame.getPlayerTeam(victim.getUniqueId()) == victimGame.getPlayerTeam(attacker.getUniqueId())) {
                    // Cancel damage silently - no message
                    event.setCancelled(true);
                }
            }
        }
        // If not in a game, players can damage each other freely (even party members)
    }
}