package me.term4.termbridgev2.commands.game;

import me.term4.termbridgev2.game.Game;
import me.term4.termbridgev2.game.GameManager;
import me.term4.termbridgev2.game.state.EndState;
import me.term4.termbridgev2.game.state.LobbyState;
import me.term4.termbridgev2.game.state.StartingState;
import me.term4.termbridgev2.game.Team;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

/**
 * Command for forfeiting a duel.
 * Updated to require all team members to forfeit.
 */
public class ForfeitCommand implements CommandExecutor {
    private final JavaPlugin plugin;
    private final GameManager gameManager;

    // Track forfeit votes per game (gameId -> set of player UUIDs who voted)
    private final Map<UUID, Set<UUID>> gameForfeitVotes = new HashMap<>();

    /**
     * Creates a new ForfeitCommand.
     *
     * @param plugin The plugin instance
     * @param gameManager The game manager
     */
    public ForfeitCommand(JavaPlugin plugin, GameManager gameManager) {
        this.plugin = plugin;
        this.gameManager = gameManager;
        plugin.getCommand("ff").setExecutor(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return true;
        }

        Player player = (Player) sender;

        // Check if player is in a game
        if (!gameManager.isInGame(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You are not in a game!");
            return true;
        }

        Game game = gameManager.getPlayerGame(player.getUniqueId());
        if (game == null) {
            player.sendMessage(ChatColor.RED + "Failed to find your game!");
            return true;
        }

        // Don't allow forfeit if game is already in EndState
        if (game.getState() instanceof EndState) {
            player.sendMessage(ChatColor.RED + "The game has already ended!");
            return true;
        }

        // Handle forfeit differently based on game state
        if (game.getState() instanceof LobbyState || game.getState() instanceof StartingState) {
            // Game hasn't started yet, just leave
            player.sendMessage(ChatColor.YELLOW + "You have left the game.");
            game.broadcast(ChatColor.YELLOW + player.getName() + " has left the game.");

            // Reset player state BEFORE removing from game
            resetPlayerState(player);

            // Remove the player
            gameManager.removePlayerFromGame(player.getUniqueId());

            // If not enough players remain, cancel the game
            if (game.getPlayers().size() < 2) {
                game.broadcast(ChatColor.RED + "Not enough players, game cancelled!");
                gameManager.endGame(game.getGameId());
            }

            return true;
        }

        // Game is running - handle team forfeit voting
        Team playerTeam = game.getPlayerTeam(player.getUniqueId());
        if (playerTeam == null) {
            player.sendMessage(ChatColor.RED + "Error: You're not on a team!");
            return true;
        }

        // Get or create forfeit vote set for this game
        Set<UUID> forfeitVotes = gameForfeitVotes.computeIfAbsent(
                game.getGameId(), k -> new HashSet<>());

        // Check if player already voted
        if (forfeitVotes.contains(player.getUniqueId())) {
            player.sendMessage(ChatColor.YELLOW + "You have already voted to forfeit!");
            return true;
        }

        // Add this player's vote
        forfeitVotes.add(player.getUniqueId());

        // Count how many team members need to vote
        int votesNeeded = 0;
        int currentVotes = 0;

        for (UUID teamMemberId : playerTeam.getPlayers()) {
            Player teamMember = Bukkit.getPlayer(teamMemberId);
            if (teamMember != null && teamMember.isOnline()) {
                votesNeeded++;
                if (forfeitVotes.contains(teamMemberId)) {
                    currentVotes++;
                }
            }
        }

        // Special case: solo player (1v1)
        if (votesNeeded == 1) {
            // Solo forfeit - immediate
            Team winningTeam = (playerTeam == game.getRedTeam()) ?
                    game.getBlueTeam() : game.getRedTeam();

            game.broadcast(ChatColor.RED + player.getName() + " has forfeited the match!");

            // End the game
            game.endGame(winningTeam);

            // Clean up forfeit votes
            gameForfeitVotes.remove(game.getGameId());

            return true;
        }

        // Multiple team members - announce the vote
        String teamName = playerTeam.getColor() + playerTeam.getName();
        game.broadcast(ChatColor.YELLOW + player.getName() + " (" + teamName + ChatColor.YELLOW +
                ") has voted to forfeit! (" + currentVotes + "/" + votesNeeded + ")");

        // Check if all team members have voted
        if (currentVotes >= votesNeeded) {
            // All team members voted - forfeit the game
            Team winningTeam = (playerTeam == game.getRedTeam()) ?
                    game.getBlueTeam() : game.getRedTeam();

            game.broadcast(ChatColor.RED + teamName + ChatColor.RED +
                    " team has forfeited the match!");

            // End the game
            game.endGame(winningTeam);

            // Clean up forfeit votes
            gameForfeitVotes.remove(game.getGameId());
        } else {
            // Not enough votes yet
            player.sendMessage(ChatColor.YELLOW + "Waiting for all team members to forfeit...");
            player.sendMessage(ChatColor.GRAY + "Team members who haven't voted can type /ff to forfeit.");
        }

        return true;
    }

    /**
     * Resets a player's state when they leave a game early.
     * Prevents them from being stuck in spectator mode.
     *
     * @param player The player to reset
     */
    private void resetPlayerState(Player player) {
        // Reset game mode to SURVIVAL (not spectator)
        player.setGameMode(GameMode.SURVIVAL);

        // Teleport to spawn
        player.teleport(player.getWorld().getSpawnLocation());

        // Clear inventory
        player.getInventory().clear();
        player.getInventory().setArmorContents(null);

        // Reset health and food
        player.setHealth(20.0);
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
        player.setFireTicks(0);
        player.setFallDistance(0);

        // Clear potion effects
        player.getActivePotionEffects().forEach(effect ->
                player.removePotionEffect(effect.getType()));

        // Clear XP
        player.setLevel(0);
        player.setExp(0);
    }

    /**
     * Cleans up forfeit votes when a game ends.
     * Call this from GameManager when a game ends.
     *
     * @param gameId The game ID to clean up
     */
    public void cleanupGame(UUID gameId) {
        gameForfeitVotes.remove(gameId);
    }
}