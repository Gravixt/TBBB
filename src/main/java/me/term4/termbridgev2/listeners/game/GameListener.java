package me.term4.termbridgev2.listeners.game;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.game.Game;
import me.term4.termbridgev2.game.GameManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Handles game-related events like player join and quit.
 */
public class GameListener implements Listener {
    private final TermBridgeV2 plugin;

    /**
     * Creates a new GameListener.
     *
     * @param plugin The plugin instance
     */
    public GameListener(TermBridgeV2 plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        // Setup scoreboard for player if in a game
        GameManager gameManager = plugin.getGameManager();
        if (gameManager.isInGame(player.getUniqueId())) {
            Game game = gameManager.getPlayerGame(player.getUniqueId());
            if (game != null) {
                // Create scoreboard for the player
                plugin.getScoreboardManager().createScoreboard(player, game);
            }
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();

        // Handle player leaving a game
        GameManager gameManager = plugin.getGameManager();
        if (gameManager.isInGame(player.getUniqueId())) {
            Game game = gameManager.getPlayerGame(player.getUniqueId());
            if (game != null) {
                // Get player's UUID
                String playerName = player.getName();

                // Broadcast message
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getUniqueId() != player.getUniqueId() &&
                            game.getPlayers().contains(p.getUniqueId())) {
                        p.sendMessage(ChatColor.YELLOW + playerName + " has left the game!");
                    }
                }

                // Remove player from game
                gameManager.removePlayerFromGame(player.getUniqueId());
            }
        }

        // Remove scoreboard
        plugin.getScoreboardManager().removeScoreboard(player);
    }
}