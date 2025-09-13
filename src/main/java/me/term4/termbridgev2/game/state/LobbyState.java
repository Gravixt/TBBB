package me.term4.termbridgev2.game.state;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.game.Game;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerMoveEvent;

/**
 * State for when players are in the lobby waiting for the game to start.
 */
public class LobbyState extends GameState implements Listener {
    private Game game;
    private TermBridgeV2 plugin;

    @Override
    public void onStart(Game game) {
        this.game = game;
        this.plugin = TermBridgeV2.getInstance();

        // Register events
        Bukkit.getPluginManager().registerEvents(this, plugin);

        // Reset teams
        game.getRedTeam().setScore(0);
        game.getBlueTeam().setScore(0);

        // Reset placed blocks
        game.getPlacedBlocks().clear();

        // Configure players
        for (Player player : getPlayers()) {
            // Set game mode and other properties
            player.setGameMode(GameMode.ADVENTURE);
            player.setHealth(20.0);
            player.setFoodLevel(20);
            player.getInventory().clear();

            // Teleport to lobby
            game.teleportToLobby(player);

            // Send status message
            player.sendMessage(ChatColor.YELLOW + "Waiting for players to start the game...");
            player.sendMessage(ChatColor.YELLOW + "Need at least 2 players to start.");
        }
    }

    @Override
    public void onEnd(Game game) {
        // Unregister listeners
        HandlerList.unregisterAll(this);
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (isGamePlayer(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (isGamePlayer(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player && isGamePlayer((Player) event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player && isGamePlayer((Player) event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!isGamePlayer(player)) {
            return;
        }

        // Check if player fell into the void
        if (event.getTo().getY() < 0) {
            game.teleportToLobby(player);
        }
    }

    /**
     * Gets all online players in the game.
     *
     * @return Array of online players
     */
    private Player[] getPlayers() {
        return game.getPlayers().stream()
                .map(Bukkit::getPlayer)
                .filter(player -> player != null && player.isOnline())
                .toArray(Player[]::new);
    }

    /**
     * Checks if a player is in this game.
     *
     * @param player The player to check
     * @return true if the player is in this game
     */
    private boolean isGamePlayer(Player player) {
        return game.getPlayers().contains(player.getUniqueId());
    }
}