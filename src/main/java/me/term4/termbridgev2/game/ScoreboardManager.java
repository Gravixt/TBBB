package me.term4.termbridgev2.game;

import me.term4.termbridgev2.TermBridgeV2;
import static me.term4.termbridgev2.utils.LogUtil.*;
import me.term4.termbridgev2.game.state.*;
import static me.term4.termbridgev2.utils.LogUtil.*;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

// TODO: Fix not all players loading on scoreboard for all players

/**
 * Manages game scoreboards for displaying scores and other information.
 * Matches the exact appearance of the old scoreboard.
 */
public class ScoreboardManager {
    private final TermBridgeV2 plugin;
    private final Map<UUID, Scoreboard> playerScoreboards = new HashMap<>();
    private BukkitTask updateTask;

    // Constant keys for scoreboard entries (exact match with old version)
    private static final String MAP_KEY = ChatColor.GRAY + "Map: ";
    private static final String TIME_LEFT_KEY = ChatColor.GREEN + "Time Left: ";
    private static final String RED_GOALS_KEY = ChatColor.RED + "Red Goals: ";
    private static final String BLUE_GOALS_KEY = ChatColor.BLUE + "Blue Goals: ";
    private static final String SERVER_KEY = ChatColor.YELLOW + "www.termnet.xyz";

    /**
     * Creates a new ScoreboardManager.
     *
     * @param plugin The plugin instance
     */
    public ScoreboardManager(TermBridgeV2 plugin) {
        this.plugin = plugin;
        startUpdateTask();
    }

    /**
     * Creates a new scoreboard for a player.
     *
     * @param player The player
     * @param game The game
     */
    public void createScoreboard(Player player, Game game) {
        try {
            // Get the scoreboard manager
            org.bukkit.scoreboard.ScoreboardManager manager = Bukkit.getScoreboardManager();
            if (manager == null) {
                error("\"Failed to get scoreboard manager\"");
                return;
            }

            // Create a new scoreboard
            Scoreboard board = manager.getNewScoreboard();

            // Create the objective
            Objective objective = board.registerNewObjective("gameScore", "dummy");
            objective.setDisplayName(ChatColor.GOLD + "The Bridge");
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);

            // Initial scoreboard setup
            setupInitialScoreboard(objective, game.getMapName());

            // Store the scoreboard
            playerScoreboards.put(player.getUniqueId(), board);

            // Set the scoreboard for the player
            player.setScoreboard(board);

            // Update immediately to show current game state
            updateScoreboard(player, game);
        } catch (Exception e) {
            warn("Error creating scoreboard: " + e.getMessage());
        }
    }

    /**
     * Sets up the initial scoreboard entries.
     *
     * @param objective The scoreboard objective
     * @param mapName The name of the map
     */
    private void setupInitialScoreboard(Objective objective, String mapName) {
        // Set up lines with exact spacing and formatting from old version
        addScoreboardLine(objective, ChatColor.GRAY + "---------------", 11);
        addScoreboardLine(objective, MAP_KEY + ChatColor.WHITE + mapName, 10);
        addScoreboardLine(objective, "", 9);
        addScoreboardLine(objective, TIME_LEFT_KEY + ChatColor.WHITE + "15:00", 8);
        addScoreboardLine(objective, "", 7);
        addScoreboardLine(objective, RED_GOALS_KEY + ChatColor.WHITE + "0", 6);
        addScoreboardLine(objective, BLUE_GOALS_KEY + ChatColor.WHITE + "0", 5);
        addScoreboardLine(objective, "", 4);
        addScoreboardLine(objective, SERVER_KEY, 1);
    }

    /**
     * Adds a line to the scoreboard.
     *
     * @param objective The scoreboard objective
     * @param text The text to display
     * @param position The position on the scoreboard (higher = higher on scoreboard)
     */
    private void addScoreboardLine(Objective objective, String text, int position) {
        objective.getScore(text).setScore(position);
    }

    /**
     * Updates a player's scoreboard based on current game state.
     *
     * @param player The player
     * @param game The game
     */
    public void updateScoreboard(Player player, Game game) {
        if (player == null || !player.isOnline() || game == null) return;

        try {
            UUID playerId = player.getUniqueId();
            Scoreboard board = playerScoreboards.get(playerId);

            if (board == null) {
                createScoreboard(player, game);
                board = playerScoreboards.get(playerId);
                if (board == null) return;
            }

            Objective objective = board.getObjective("gameScore");
            if (objective == null) return;

            // Handle different game states ADD DEBUGGING
            if (game.getState() instanceof LobbyState) {
                updateLobbyScoreboard(objective, game);
            } else if (game.getState() instanceof StartingState) {
                updateStartingScoreboard(objective, game);
            } else if (game.getState() instanceof CageState || game.getState() instanceof RunningState) {
                updateRunningScoreboard(objective, game);
            } else if (game.getState() instanceof EndState) {
                updateEndScoreboard(objective, game);
            }
        } catch (Exception e) {
            warn("Error updating scoreboard: " + e.getMessage());
        }
    }

    /**
     * Updates the scoreboard for the lobby state.
     */
    private void updateLobbyScoreboard(Objective objective, Game game) {
        // Update map name
        updateOrAddScore(objective, MAP_KEY + ChatColor.WHITE + game.getMapName(), 10);

        // Update status
        updateOrAddScore(objective, ChatColor.GREEN + "Status: " + ChatColor.WHITE + "Waiting", 8);

        // Update player count
        updateOrAddScore(objective, ChatColor.YELLOW + "Players: " + ChatColor.WHITE +
                game.getPlayers().size() + "/8", 6);

        // Clear scores that shouldn't be in this state
        clearScores(objective, RED_GOALS_KEY + ChatColor.WHITE + "0");
        clearScores(objective, BLUE_GOALS_KEY + ChatColor.WHITE + "0");
        clearScores(objective, TIME_LEFT_KEY + ChatColor.WHITE + "15:00");
    }

    /**
     * Updates the scoreboard for the starting state.
     */
    private void updateStartingScoreboard(Objective objective, Game game) {
        // Update map name
        updateOrAddScore(objective, MAP_KEY + ChatColor.WHITE + game.getMapName(), 10);

        // Update status
        updateOrAddScore(objective, ChatColor.GREEN + "Status: " + ChatColor.WHITE + "Starting", 8);

        // Show teams
        updateOrAddScore(objective, ChatColor.RED + "Red Team: " + ChatColor.WHITE +
                game.getRedTeam().getPlayers().size() + " players", 6);
        updateOrAddScore(objective, ChatColor.BLUE + "Blue Team: " + ChatColor.WHITE +
                game.getBlueTeam().getPlayers().size() + " players", 5);

        // Clear scores that shouldn't be in this state
        clearScores(objective, TIME_LEFT_KEY + ChatColor.WHITE + "15:00");
    }

    /**
     * Updates the scoreboard for the running state.
     * Modified to show max time initially before game starts.
     */
    private void updateRunningScoreboard(Objective objective, Game game) {
        // Update map name
        updateOrAddScore(objective, MAP_KEY + ChatColor.WHITE + game.getMapName(), 10);

        // ADD THIS LINE - Update status to show the game is in progress
        updateOrAddScore(objective, ChatColor.GREEN + "Status: " + ChatColor.WHITE + "Playing", 9);

        // Calculate time - with special handling for game not started yet
        long gameStartTime = game.getStartTime();
        int maxGameMinutes = plugin.getConfig().getInt("gameplay.game_duration_minutes", 15);
        String timeDisplay;

        if (gameStartTime == 0) {
            // Game hasn't started yet - show full time
            timeDisplay = String.format("%d:%02d", maxGameMinutes, 0);
        } else {
            // Game is in progress - calculate actual time left
            long gameTime = System.currentTimeMillis() - gameStartTime;
            long timeLeftMillis = (maxGameMinutes * 60 * 1000) - gameTime;

            if (timeLeftMillis < 0) timeLeftMillis = 0;

            // Round to nearest second instead of truncating
            int totalSecondsLeft = (int)Math.round(timeLeftMillis / 1000.0);
            int minutesLeft = totalSecondsLeft / 60;
            int secondsLeft = totalSecondsLeft % 60;

            timeDisplay = String.format("%d:%02d", minutesLeft, secondsLeft);
        }

        // Update time display
        updateOrAddScore(objective, TIME_LEFT_KEY + ChatColor.WHITE + timeDisplay, 8);

        // Update scores - use exactly the same format as old version
        updateOrAddScore(objective, RED_GOALS_KEY + ChatColor.WHITE + game.getRedTeam().getScore(), 6);
        updateOrAddScore(objective, BLUE_GOALS_KEY + ChatColor.WHITE + game.getBlueTeam().getScore(), 5);
    }

    /**
     * Updates the scoreboard for the end state.
     */
    private void updateEndScoreboard(Objective objective, Game game) {
        // Update map name
        updateOrAddScore(objective, MAP_KEY + ChatColor.WHITE + game.getMapName(), 10);

        // Update status
        updateOrAddScore(objective, ChatColor.GREEN + "Status: " + ChatColor.WHITE + "Game Over", 8);

        // Update final scores
        updateOrAddScore(objective, RED_GOALS_KEY + ChatColor.WHITE + game.getRedTeam().getScore(), 6);
        updateOrAddScore(objective, BLUE_GOALS_KEY + ChatColor.WHITE + game.getBlueTeam().getScore(), 5);

        // Show winner
        if (game.getRedTeam().getScore() > game.getBlueTeam().getScore()) {
            updateOrAddScore(objective, ChatColor.RED + "Red Team Wins!", 3);
        } else if (game.getBlueTeam().getScore() > game.getRedTeam().getScore()) {
            updateOrAddScore(objective, ChatColor.BLUE + "Blue Team Wins!", 3);
        } else {
            updateOrAddScore(objective, ChatColor.YELLOW + "Game Tied!", 3);
        }
    }

    /**
     * Updates or adds a score to the objective.
     */
    private void updateOrAddScore(Objective objective, String text, int score) {
        clearSimilarScores(objective, text);
        objective.getScore(text).setScore(score);
    }

    /**
     * Clears scores that start with the same prefix to avoid duplicates.
     */
    private void clearSimilarScores(Objective objective, String text) {
        String prefix;

        if (text.contains(":")) {
            prefix = text.split(":")[0] + ":";
        } else {
            // Use first word as prefix for other entries
            String[] words = ChatColor.stripColor(text).split(" ");
            prefix = words.length > 0 ? words[0] : text;
        }

        Scoreboard board = objective.getScoreboard();
        for (String entry : board.getEntries()) {
            if (entry.contains(prefix)) {
                board.resetScores(entry);
            }
        }
    }

    /**
     * Clears specific score entries.
     */
    private void clearScores(Objective objective, String text) {
        objective.getScoreboard().resetScores(text);
    }

    /**
     * Starts the update task to periodically refresh scoreboards.
     */
    private void startUpdateTask() {
        updateTask = new BukkitRunnable() {
            @Override
            public void run() {
                try {
                    GameManager gameManager = plugin.getGameManager();
                    if (gameManager == null) return;

                    // Update scoreboards for all players
                    for (UUID playerId : new HashMap<>(playerScoreboards).keySet()) {
                        Player player = Bukkit.getPlayer(playerId);

                        // Remove scoreboard if player is offline
                        if (player == null || !player.isOnline()) {
                            playerScoreboards.remove(playerId);
                            continue;
                        }

                        // Get player's game
                        Game game = gameManager.getPlayerGame(playerId);

                        // Remove scoreboard if player is not in a game
                        if (game == null) {
                            removeScoreboard(player);
                            continue;
                        }

                        // Update the scoreboard
                        updateScoreboard(player, game);
                    }
                } catch (Exception e) {
                    warn("Error in scoreboard update task: " + e.getMessage());
                }
            }
        }.runTaskTimer(plugin, 0L, 20L); // Update every second
    }

    /**
     * Removes a scoreboard from a player.
     */
    public void removeScoreboard(Player player) {
        if (player == null || !player.isOnline()) return;

        try {
            // Set empty scoreboard
            org.bukkit.scoreboard.ScoreboardManager manager = Bukkit.getScoreboardManager();
            if (manager != null) {
                player.setScoreboard(manager.getNewScoreboard());
            }

            // Remove from tracking
            playerScoreboards.remove(player.getUniqueId());
        } catch (Exception e) {
            warn("Error removing scoreboard: " + e.getMessage());
        }
    }

    /**
     * Cleans up on plugin disable.
     */
    public void cleanup() {
        // Cancel update task
        if (updateTask != null) {
            updateTask.cancel();
            updateTask = null;
        }

        // Remove all scoreboards
        for (UUID playerId : playerScoreboards.keySet()) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                removeScoreboard(player);
            }
        }

        // Clear map
        playerScoreboards.clear();
    }
}