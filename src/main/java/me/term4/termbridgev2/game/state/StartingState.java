package me.term4.termbridgev2.game.state;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.game.Game;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.UUID;

/**
 * State for when the game is counting down to start.
 */
public class StartingState extends GameState implements Listener {
    private static final int COUNTDOWN_SECONDS = 5; // Reduced from 10 to 5 seconds

    private Game game;
    private TermBridgeV2 plugin;
    private BukkitRunnable countdownTask;
    private int secondsLeft;

    @Override
    public void onStart(Game game) {
        this.game = game;
        this.plugin = TermBridgeV2.getInstance();
        this.secondsLeft = COUNTDOWN_SECONDS;

        // Register events
        Bukkit.getPluginManager().registerEvents(this, plugin);

        // Assign players to teams
        game.assignTeams();

        // Initialize ALL players and put them in spectator mode
        // Use a scheduled task to ensure all players are properly set
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (UUID playerId : game.getPlayers()) {
                Player player = Bukkit.getPlayer(playerId);
                if (player != null && player.isOnline()) {
                    // Force spectator mode
                    player.setGameMode(GameMode.SPECTATOR);

                    // Teleport to viewing position
                    Location midPoint = game.getMapConfig().getMidLocation(game.getGameWorld());
                    if (midPoint != null) {
                        midPoint.setY(midPoint.getY() + 10);
                        player.teleport(midPoint);
                    } else {
                        game.teleportToLobby(player);
                    }

                    // Send starting message
                    player.sendMessage(ChatColor.GREEN + "Game is starting in " + COUNTDOWN_SECONDS + " seconds!");
                    player.sendMessage(ChatColor.YELLOW + "You are in spectator mode until the game begins.");
                }
            }
        }, 1L); // 1 tick delay to ensure players are fully in the game

        // Broadcast team assignments
        game.broadcast(ChatColor.YELLOW + "Teams have been assigned:");
        game.broadcast(ChatColor.RED + "Red Team: " + formatPlayerList(game.getRedTeam().getOnlinePlayers()));
        game.broadcast(ChatColor.BLUE + "Blue Team: " + formatPlayerList(game.getBlueTeam().getOnlinePlayers()));

        // Start countdown
        startCountdown();
    }

    @Override
    public void onEnd(Game game) {
        // Cancel countdown task
        if (countdownTask != null) {
            countdownTask.cancel();
        }

        // Unregister listeners
        HandlerList.unregisterAll(this);
    }

    /**
     * Starts the countdown timer.
     */
    private void startCountdown() {
        countdownTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (secondsLeft <= 0) {
                    // Time's up, move to cage state
                    game.setState(new CageState());
                    cancel();
                    return;
                }

                // Always announce the countdown (no conditional checks)
                game.broadcast(ChatColor.YELLOW + "Game starting in " + ChatColor.RED + secondsLeft +
                        ChatColor.YELLOW + " second" + (secondsLeft == 1 ? "" : "s") + "!");

                // Play sound for all players
                for (Player player : getPlayers()) {
                    player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 1.0f);
                }

                secondsLeft--;
            }
        };

        // Run the task once per second
        countdownTask.runTaskTimer(plugin, 0L, 20L);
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

    /**
     * Formats a list of players as a comma-separated string.
     *
     * @param players The players to format
     * @return Formatted string
     */
    private String formatPlayerList(Iterable<Player> players) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;

        for (Player player : players) {
            if (!first) {
                sb.append(", ");
            }
            sb.append(player.getName());
            first = false;
        }

        return sb.toString();
    }
}