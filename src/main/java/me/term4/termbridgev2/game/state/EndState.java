package me.term4.termbridgev2.game.state;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.game.Game;
import me.term4.termbridgev2.game.Team;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Random;

/**
 * State for when the game has ended.
 */
public class EndState extends GameState implements Listener {
    private Game game;
    private TermBridgeV2 plugin;
    private final Random random = new Random();
    private Team winningTeam;
    private long gameEndTime;

    @Override
    public void onStart(Game game) {
        this.game = game;
        this.plugin = TermBridgeV2.getInstance();

        // Set the game end time
        game.setEndTime(System.currentTimeMillis());

        // Register events
        Bukkit.getPluginManager().registerEvents(this, plugin);

        // Determine the winning team
        if (game.getRedTeam().getScore() > game.getBlueTeam().getScore()) {
            winningTeam = game.getRedTeam();
        } else {
            winningTeam = game.getBlueTeam();
        }

        // Configure players (but don't teleport - GameManager will handle that)
        for (Player player : getPlayers()) {
            // Set game mode and clear inventory
            player.setGameMode(GameMode.ADVENTURE);
            player.getInventory().clear();

            // Clear potion effects
            for (PotionEffect effect : player.getActivePotionEffects()) {
                player.removePotionEffect(effect.getType());
            }

            // NO teleportation - GameManager.endGame() will handle it
        }

        // Show fireworks for the winning team
        spawnFireworks();

        // Show SINGLE consolidated game summary after a brief delay (so win messages appear first)
        Bukkit.getScheduler().runTaskLater(plugin, this::showGameSummary, 40L); // 2 seconds delay

        // That's it! GameManager.endGame() will handle all teleportation and cleanup
    }

    @Override
    public void onEnd(Game game) {
        // Unregister listeners
        HandlerList.unregisterAll(this);
    }

    /**
     * Spawns fireworks around the winning team's goal.
     */
    private void spawnFireworks() {
        World world = game.getGameWorld();
        if (world == null) {
            return;
        }

        // Get appropriate goal area based on winning team
        Location[] goalArea;
        if (winningTeam == game.getRedTeam()) {
            goalArea = game.getMapConfig().getTeamOneGoalArea(world);
        } else {
            goalArea = game.getMapConfig().getTeamTwoGoalArea(world);
        }

        if (goalArea == null || goalArea.length < 2) {
            return;
        }

        // Calculate bounds
        double minX = Math.min(goalArea[0].getX(), goalArea[1].getX());
        double minY = Math.min(goalArea[0].getY(), goalArea[1].getY());
        double minZ = Math.min(goalArea[0].getZ(), goalArea[1].getZ());
        double maxX = Math.max(goalArea[0].getX(), goalArea[1].getX());
        double maxY = Math.max(goalArea[0].getY(), goalArea[1].getY()) + 5; // Spawn a bit higher
        double maxZ = Math.max(goalArea[0].getZ(), goalArea[1].getZ());

        // Get team color for fireworks
        FireworkEffect.Type[] types = {
                FireworkEffect.Type.BALL,
                FireworkEffect.Type.BALL_LARGE,
                FireworkEffect.Type.BURST,
                FireworkEffect.Type.STAR
        };

        org.bukkit.Color fireworkColor = winningTeam == game.getRedTeam() ?
                org.bukkit.Color.RED : org.bukkit.Color.BLUE;

        // Schedule firework spawns
        for (int i = 0; i < 10; i++) {
            final int index = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (world.getPlayers().isEmpty()) {
                    return; // Don't spawn fireworks if no players remain
                }

                // Create random position within bounds
                double x = minX + random.nextDouble() * (maxX - minX);
                double y = minY + random.nextDouble() * (maxY - minY);
                double z = minZ + random.nextDouble() * (maxZ - minZ);
                Location location = new Location(world, x, y, z);

                // Spawn firework
                Firework firework = (Firework) world.spawnEntity(location, EntityType.FIREWORK);
                FireworkMeta meta = firework.getFireworkMeta();

                FireworkEffect effect = FireworkEffect.builder()
                        .with(types[random.nextInt(types.length)])
                        .withColor(fireworkColor)
                        .withTrail()
                        .build();

                meta.addEffect(effect);
                meta.setPower(1);
                firework.setFireworkMeta(meta);
            }, 10L * i); // Staggered spawning
        }
    }

    /**
     * Shows a single, comprehensive game summary.
     * Called after a delay to avoid overlap with win announcements.
     */
    private void showGameSummary() {
        // Calculate game duration - but cap it at the maximum game time for time-limited games
        long duration = game.getEndTime() - game.getStartTime();

        // Round to nearest second for display
        long totalSeconds = Math.round(duration / 1000.0);
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;

        // Get the configured maximum game time
        int maxGameMinutes = plugin.getConfig().getInt("gameplay.game_duration_minutes", 15);
        long maxGameTimeMs = maxGameMinutes * 60 * 1000;

        // If this was a time-limited game (duration >= max time), cap the display at exactly max time
        if (duration >= maxGameTimeMs) {
            minutes = maxGameMinutes;
            seconds = 0;
        }

        // Show comprehensive but non-redundant summary
        game.broadcast("");
        game.broadcast(ChatColor.GOLD + "=== GAME SUMMARY ===");
        game.broadcast(ChatColor.YELLOW + "Duration: " + minutes + "m " + seconds + "s");

        // Only show score details if it wasn't a forfeit (forfeit messages already show the outcome)
        boolean wasForfeit = (game.getRedTeam().getScore() == 0 && game.getBlueTeam().getScore() == 0) ||
                Math.abs(game.getRedTeam().getScore() - game.getBlueTeam().getScore()) > 1;

        if (!wasForfeit) {
            game.broadcast(ChatColor.RED + "Red: " + game.getRedTeam().getScore() + " points");
            game.broadcast(ChatColor.BLUE + "Blue: " + game.getBlueTeam().getScore() + " points");
        }

        game.broadcast(ChatColor.GREEN + "Thanks for playing! Returning to lobby...");
        game.broadcast(ChatColor.GOLD + "==================");

        // Play final sound
        for (Player player : getPlayers()) {
            player.playSound(player.getLocation(), Sound.LEVEL_UP, 0.7f, 1.2f);
        }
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