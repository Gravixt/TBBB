package me.term4.termbridgev2.game;

import me.term4.termbridgev2.TermBridgeV2;
import static me.term4.termbridgev2.utils.LogUtil.*;
import me.term4.termbridgev2.config.BridgeMap;
import me.term4.termbridgev2.config.ConfigManager;
import me.term4.termbridgev2.game.state.*;
// Changed the import to use the correct Team class
import me.term4.termbridgev2.game.Team;
import me.term4.termbridgev2.slime.WorldManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.logging.Level;

/**
 * Represents a single bridge game instance.
 */
public class Game {
    private final UUID gameId;
    private final String mapName;
    private final TermBridgeV2 plugin;
    private final Set<UUID> players;
    private final List<Location> placedBlocks;

    private GameState state;
    private Team redTeam;
    private Team blueTeam;
    private World gameWorld;
    private BridgeMap mapConfig;

    private long startTime;
    private long endTime;
    private int winScore;
    private boolean gameEnded;

    private TitleManager titleManager;

    /**
     * Creates a new game.
     *
     * @param gameId The unique game ID
     * @param mapName The name of the map to use
     * @param plugin The plugin instance
     */
    public Game(UUID gameId, String mapName, TermBridgeV2 plugin) {
        this.gameId = gameId;
        this.mapName = mapName;
        this.plugin = plugin;
        this.players = new HashSet<>();
        this.placedBlocks = new ArrayList<>();
        this.redTeam = new Team(ChatColor.RED, "Red");
        this.blueTeam = new Team(ChatColor.BLUE, "Blue");
        this.state = null;
        this.startTime = 0;
        this.winScore = ConfigManager.getInstance().getWinScore();
        this.gameEnded = false;
        this.titleManager = new TitleManager(plugin);

        // Load the map configuration
        this.mapConfig = ConfigManager.getInstance().loadBridgeMap(mapName);

        // Create the game world
        createGameWorld();

        // Set initial state
        setState(new LobbyState());
    }

    /**
     * Creates the game world from the template.
     */
    private void createGameWorld() {
        try {
            // Use the WorldManager to create a new instance of the map
            this.gameWorld = plugin.getWorldManager().createGameWorld(gameId, mapName);

            if (gameWorld == null) {
                error("Failed to create game world for map: " + mapName);
            } else {
                info("Created game world: " + gameWorld.getName() + " for game: " + gameId);
            }
        } catch (Exception e) {
            error("Error creating game world", e);
        }
    }

    /**
     * Gets the game ID.
     *
     * @return The game ID
     */
    public UUID getGameId() {
        return gameId;
    }

    /**
     * Gets the map name.
     *
     * @return The map name
     */
    public String getMapName() {
        return mapName;
    }

    /**
     * Gets the game world.
     *
     * @return The game world
     */
    public World getGameWorld() {
        return gameWorld;
    }

    /**
     * Gets the map configuration.
     *
     * @return The map configuration
     */
    public BridgeMap getMapConfig() {
        return mapConfig;
    }

    /**
     * Gets the red team.
     *
     * @return The red team
     */
    public Team getRedTeam() {
        return redTeam;
    }

    /**
     * Gets the blue team.
     *
     * @return The blue team
     */
    public Team getBlueTeam() {
        return blueTeam;
    }

    /**
     * Gets a set of all players in the game.
     *
     * @return Set of player UUIDs
     */
    public Set<UUID> getPlayers() {
        return new HashSet<>(players);
    }

    /**
     * Gets the list of blocks placed during the game.
     *
     * @return List of block locations
     */
    public List<Location> getPlacedBlocks() {
        return placedBlocks;
    }

    /**
     * Gets the current game state.
     *
     * @return The game state
     */
    public GameState getState() {
        return state;
    }

    /**
     * Sets the game state.
     *
     * @param newState The new state
     */
    public void setState(GameState newState) {
        if (state != null) {
            state.onEnd(this);
        }

        state = newState;
        state.onStart(this);
    }

    /**
     * Gets the start time.
     *
     * @return The start time in milliseconds
     */
    public long getStartTime() {
        return startTime;
    }

    /**
     * Sets the start time.
     *
     * @param startTime The start time in milliseconds
     */
    public void setStartTime(long startTime) {
        this.startTime = startTime;
    }

    /**
     * Gets the winning score.
     *
     * @return The winning score
     */
    public int getWinScore() {
        return winScore;
    }

    /**
     * Checks if the game is joinable.
     *
     * @return true if the game is in a joinable state
     */
    public boolean isJoinable() {
        return state instanceof LobbyState && players.size() < 8;
    }

    /**
     * Adds a player to the game.
     *
     * @param player The player to add
     * @return true if added successfully
     */
    public boolean addPlayer(Player player) {
        if (gameEnded || (!(state instanceof LobbyState) && !(state instanceof StartingState))) {
            return false;
        }

        players.add(player.getUniqueId());

        // Teleport to lobby spawn
        teleportToLobby(player);

        // Create scoreboard for the player
        plugin.getScoreboardManager().createScoreboard(player, this);

        // Send welcome message
        player.sendMessage(ChatColor.GREEN + "You've joined a Bridge game on map: " + mapName);

        // Broadcast join message
        broadcast(ChatColor.YELLOW + player.getName() + " has joined the game! (" + players.size() + "/8)");

        // Start countdown if enough players
        if (players.size() >= 2 && state instanceof LobbyState) {
            setState(new StartingState());
        }

        return true;
    }

    /**
     * Removes a player from the game.
     *
     * @param playerId The player's UUID
     * @return true if removed successfully
     */
    public boolean removePlayer(UUID playerId) {
        if (!players.contains(playerId)) {
            return false;
        }

        players.remove(playerId);

        // Remove from teams
        redTeam.removePlayer(playerId);
        blueTeam.removePlayer(playerId);

        Player player = Bukkit.getPlayer(playerId);
        if (player != null && player.isOnline()) {
            // Teleport to main world
            World mainWorld = Bukkit.getWorlds().get(0);
            player.teleport(mainWorld.getSpawnLocation());

            // Reset player state
            player.setScoreboard(Bukkit.getScoreboardManager().getNewScoreboard());

            // Inform player
            player.sendMessage(ChatColor.RED + "You've left the Bridge game.");
        }

        // Broadcast leave message
        String playerName = player != null ? player.getName() : "Unknown";
        broadcast(ChatColor.YELLOW + playerName + " has left the game! (" + players.size() + "/8)");

        // Check if game should end
        checkGameEnd();

        return true;
    }

    /**
     * Teleports a player to the lobby spawn.
     *
     * @param player The player
     */
    public void teleportToLobby(Player player) {
        if (gameWorld != null && mapConfig != null) {
            Location lobbySpawn = mapConfig.getLobbySpawn(gameWorld);
            if (lobbySpawn != null) {
                player.teleport(lobbySpawn);
            } else {
                player.teleport(gameWorld.getSpawnLocation());
            }
        }
    }

    /**
     * Assigns players to teams.
     */
    public void assignTeams() {
        // Clear current teams
        redTeam.clearPlayers();
        blueTeam.clearPlayers();

        // Shuffle players
        List<UUID> shuffledPlayers = new ArrayList<>(players);
        Collections.shuffle(shuffledPlayers);

        // Distribute players evenly
        boolean isRed = true;
        for (UUID playerId : shuffledPlayers) {
            if (isRed) {
                redTeam.addPlayer(playerId);
            } else {
                blueTeam.addPlayer(playerId);
            }
            isRed = !isRed;
        }

        // Inform players of their team
        for (UUID playerId : players) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                if (redTeam.hasPlayer(playerId)) {
                    player.sendMessage(ChatColor.RED + "You are on the " + ChatColor.BOLD + "RED" + ChatColor.RED + " team!");
                } else if (blueTeam.hasPlayer(playerId)) {
                    player.sendMessage(ChatColor.BLUE + "You are on the " + ChatColor.BOLD + "BLUE" + ChatColor.BLUE + " team!");
                }
            }
        }
    }

    /**
     * Gets the team of a player.
     *
     * @param playerId The player's UUID
     * @return The player's team, or null if not on a team
     */
    public Team getPlayerTeam(UUID playerId) {
        if (redTeam.hasPlayer(playerId)) {
            return redTeam;
        } else if (blueTeam.hasPlayer(playerId)) {
            return blueTeam;
        }
        return null;
    }

    /**
     * Gets a single representative player for cage spawning for each team.
     * For parties, randomly selects one member. For solo players, returns the player.
     *
     * @return Map with "red" and "blue" keys containing the selected player UUIDs
     */
    public Map<String, UUID> getTeamCageRepresentatives() {
        Map<String, UUID> representatives = new HashMap<>();
        Random random = new Random();

        // Get red team representative
        List<UUID> redPlayers = new ArrayList<>(redTeam.getPlayers());
        if (!redPlayers.isEmpty()) {
            // Randomly select one player from red team for cage
            UUID redRep = redPlayers.get(random.nextInt(redPlayers.size()));
            representatives.put("red", redRep);
        }

        // Get blue team representative
        List<UUID> bluePlayers = new ArrayList<>(blueTeam.getPlayers());
        if (!bluePlayers.isEmpty()) {
            // Randomly select one player from blue team for cage
            UUID blueRep = bluePlayers.get(random.nextInt(bluePlayers.size()));
            representatives.put("blue", blueRep);
        }

        return representatives;
    }

    /**
     * Broadcasts a message to all players in the game.
     *
     * @param message The message to broadcast
     */
    public void broadcast(String message) {
        for (UUID playerId : players) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                player.sendMessage(message);
            }
        }
    }


    /**
     * Ends the game with a winning team.
     * Consolidated to prevent duplicate broadcasts and calls.
     */
    public void endGame(Team winningTeam) {
        endGame(winningTeam, EndGameReason.NORMAL_WIN, null);
    }

    /**
     * Ends the game with a winning team and specific reason.
     * Consolidated method to handle all game ending scenarios and prevent duplicate messages.
     */
    public void endGame(Team winningTeam, EndGameReason reason, Player forfeitingPlayer) {
        if (gameEnded) {
            // If already ended, don't process again
            info("Ignoring duplicate endGame call for game " + gameId);
            return;
        }

        // Mark as ended immediately to prevent multiple calls
        gameEnded = true;

        // Show different messages based on end reason
        if (reason == EndGameReason.FORFEIT && forfeitingPlayer != null) {
            // Single forfeit announcement
            broadcast(ChatColor.RED + forfeitingPlayer.getName() + " has forfeited! " +
                    winningTeam.getColor() + winningTeam.getName() + ChatColor.GOLD + " team wins!");
        } else if (reason == EndGameReason.TIME_UP) {
            // Time expiration announcement
            broadcast(ChatColor.YELLOW + "Time's up! " +
                    winningTeam.getColor() + winningTeam.getName() + ChatColor.GOLD + " team wins!");
        } else {
            // Normal scoring win announcement
            broadcast(ChatColor.GOLD + "=====================");
            broadcast(winningTeam.getColor() + winningTeam.getName() + " team wins the game!");
            broadcast(ChatColor.RED + "Red: " + redTeam.getScore() + " points");
            broadcast(ChatColor.BLUE + "Blue: " + blueTeam.getScore() + " points");
            broadcast(ChatColor.GOLD + "=====================");
        }

        // Show victory effects to all players - consolidated
        showWinEffectsToAllPlayers(winningTeam);

        // Set end state
        setState(new EndState());

        // Schedule cleanup without additional messages
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (GameManager.getInstance().getGame(gameId) != null) {
                // Clean up without additional broadcast - EndState handles final messages
                GameManager.getInstance().endGame(gameId);
            }
        }, 100L); // 5 seconds
    }

    /**
     * Shows win-related titles and plays sounds for all players.
     * Consolidated to eliminate duplicate loops in endGame scenarios.
     */
    private void showWinEffectsToAllPlayers(Team winningTeam) {
        for (UUID playerId : players) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                // Determine if this player is on the winning team
                boolean isWinner = winningTeam.hasPlayer(playerId);

                // Show title and play appropriate sound
                titleManager.showWinTitle(player, winningTeam.getColor(), winningTeam.getName(), isWinner);
                SoundManager.playGameWinSound(player, isWinner);
            }
        }
    }

    /**
     * Enum for different game ending reasons to control messaging.
     */
    public enum EndGameReason {
        NORMAL_WIN,    // Regular scoring win
        FORFEIT,       // Player forfeited
        TIME_UP,       // Game time expired
        CANCELLED      // Game cancelled (not enough players)
    }

    // Make the checkGameEnd method more robust
    private void checkGameEnd() {
        if (gameEnded) {
            // Game is already ending, don't interfere
            return;
        }

        if (players.isEmpty()) {
            // End game if all players have left
            info("No players left in game " + gameId + ", ending game");
            GameManager.getInstance().endGame(gameId);
        } else if (players.size() < 2 && !(state instanceof LobbyState)) {
            // Return to lobby if fewer than 2 players (during game)
            broadcast(ChatColor.RED + "Not enough players to continue the game!");
            setState(new LobbyState());
        }
    }

    /**
     * Respawns a player after death.
     *
     * @param playerId The player's UUID
     */
    public void respawnPlayer(UUID playerId) {
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) {
            return;
        }

        Team team = getPlayerTeam(playerId);
        if (team == null) {
            return;
        }

        // Get team spawn point
        Location spawnPoint;
        boolean isRedTeam = (team == redTeam);

        if (isRedTeam) {
            spawnPoint = mapConfig.getTeamOneSpawn(gameWorld);
        } else {
            spawnPoint = mapConfig.getTeamTwoSpawn(gameWorld);
        }

        // If spawn point is null, use a fallback
        if (spawnPoint == null) {
            if (isRedTeam) {
                spawnPoint = new Location(gameWorld, 29, 64, 0, -90, 0);
            } else {
                spawnPoint = new Location(gameWorld, -29, 64, 0, 90, 0);
            }
            warn("Using fallback spawn for player " + player.getName());
        }

        // Fix respawn orientation - make sure player faces the mid point
        Location midPoint = mapConfig.getMidLocation(gameWorld);
        if (midPoint != null) {
            // Calculate direction to mid
            double dx = midPoint.getX() - spawnPoint.getX();
            double dz = midPoint.getZ() - spawnPoint.getZ();

            // Calculate yaw
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));

            // Override the spawn's yaw with the calculated direction
            spawnPoint.setYaw(yaw);

            // Debug log
            if (plugin.getConfig().getBoolean("debug.cage_spawn", false)) {
                info("Respawning " + player.getName() + " at " +
                        formatLocation(spawnPoint) + " facing mid at " +
                        formatLocation(midPoint));
            }
        } else {
            // If no mid point, set yaw based on team
            spawnPoint.setYaw(isRedTeam ? -90 : 90);
        }

        // Set a level pitch
        spawnPoint.setPitch(0f);

        // Ensure spawning on center of block and slightly above ground
        spawnPoint.setX(Math.floor(spawnPoint.getX()) + 0.5);
        spawnPoint.setZ(Math.floor(spawnPoint.getZ()) + 0.5);

        // Make sure player is at least 1 block above ground
        if (spawnPoint.getY() - Math.floor(spawnPoint.getY()) < 0.5) {
            spawnPoint.setY(Math.floor(spawnPoint.getY()) + 1.2);
        }

        // Teleport player
        player.teleport(spawnPoint);

        // Reset player state
        player.setHealth(20.0);
        player.setFoodLevel(20);

        // Give kit
        GearManager.giveKit(player, isRedTeam);

        // Apply spawn protection
        if (state instanceof RunningState) {
            RunningState runningState = (RunningState) state;
            runningState.applySpawnProtection(player);
        }
    }

    /**
     * Helper method to format a location for logging.
     */
    private String formatLocation(Location loc) {
        if (loc == null) return "null";
        return String.format("(%.2f, %.2f, %.2f, yaw:%.2f)",
                loc.getX(), loc.getY(), loc.getZ(), loc.getYaw());
    }

    /**
     * Handles scoring when a player enters a goal area.
     * Consolidated to eliminate duplicate chat messages and code.
     */
    public void onPlayerScore(Player player, boolean isRedGoal) {
        // Prevent scoring during invalid states
        GameState state = getState();
        if (!(state instanceof RunningState)) {
            info("Ignoring score attempt - game state is " +
                    (state != null ? state.getClass().getSimpleName() : "null"));
            return;
        }

        Team playerTeam = getPlayerTeam(player.getUniqueId());
        if (playerTeam == null) {
            warn("Player " + player.getName() + " not on any team!");
            return;
        }

        boolean isPlayerOnRedTeam = (playerTeam == redTeam);

        info("Player " + player.getName() + " is on " +
                (isPlayerOnRedTeam ? "RED" : "BLUE") + " team and is in " +
                (isRedGoal ? "RED" : "BLUE") + " goal");

        // Valid scoring logic:
        // Red team player scores by entering Blue goal (isRedGoal = false)
        // Blue team player scores by entering Red goal (isRedGoal = true)
        boolean validScore = (isPlayerOnRedTeam && !isRedGoal) || (!isPlayerOnRedTeam && isRedGoal);

        if (validScore) {
            // VALID SCORE! Add point to appropriate team
            info("VALID SCORE: " + player.getName() + " (Team: " +
                    (isPlayerOnRedTeam ? "RED" : "BLUE") + ") scored in " +
                    (isRedGoal ? "RED" : "BLUE") + " goal");

            if (isPlayerOnRedTeam) {
                addTeamPoint(redTeam, player);
            } else {
                addTeamPoint(blueTeam, player);
            }
        } else {
            // Player tried to score in their own goal
            info("INVALID SCORE: " + player.getName() + " tried to score in their own goal");
            player.sendMessage(ChatColor.RED + "You cannot score in your own goal!");
            respawnPlayer(player.getUniqueId());
        }
    }

    /**
     * Consolidated method to add a point to any team.
     * Eliminates all the duplicate code between addRedPoint() and addBluePoint().
     */
    private void addTeamPoint(Team scoringTeam, Player scoringPlayer) {
        scoringTeam.addPoint();

        String playerName = scoringPlayer != null ? scoringPlayer.getName() : "Unknown";
        ChatColor teamColor = scoringTeam.getColor();
        String teamName = scoringTeam.getName();

        // Single announcement - no duplicates
        broadcast(teamColor + playerName + " scored for " + ChatColor.BOLD + teamName.toUpperCase() + teamColor + " team!");
        broadcast(ChatColor.RED + "Score: " + ChatColor.RED + "Red " + redTeam.getScore() +
                ChatColor.GRAY + " - " +
                ChatColor.BLUE + "Blue " + blueTeam.getScore());

        // Show titles and play sounds for all players - consolidated loop
        showScoreEffectsToAllPlayers(playerName, teamColor, teamName, scoringTeam.getScore(), scoringTeam);

        // Check for win condition
        if (scoringTeam.getScore() >= winScore) {
            endGame(scoringTeam);
        } else {
            // Transition to cage state
            setState(new CageState(playerName, teamColor));
        }
    }

    /**
     * Shows score-related titles and plays sounds for all players.
     * Consolidated to eliminate duplicate loops in addRedPoint/addBluePoint.
     */
    private void showScoreEffectsToAllPlayers(String playerName, ChatColor teamColor, String teamName, int teamScore, Team scoringTeam) {
        for (UUID playerId : players) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                // Determine if this player is on the scoring team
                boolean isScoringTeamPlayer = scoringTeam.hasPlayer(playerId);

                // Show title and play sound
                titleManager.showScoreTitle(player, playerName, teamColor, teamName, teamScore, isScoringTeamPlayer);
                SoundManager.playScoreSound(player, isScoringTeamPlayer);
            }
        }
    }

    /**
     * Adds a placed block to track.
     *
     * @param location The block location
     */
    public void addPlacedBlock(Location location) {
        // Create a copy of the location to avoid reference issues
        Location blockLoc = new Location(
                location.getWorld(),
                location.getBlockX(),
                location.getBlockY(),
                location.getBlockZ()
        );

        // Log if debugging is enabled
        if (plugin.getConfig().getBoolean("debug.blocks", false)) {
            info("Tracking placed block at " +
                    blockLoc.getBlockX() + "," +
                    blockLoc.getBlockY() + "," +
                    blockLoc.getBlockZ());
        }

        // Add to our tracking list
        placedBlocks.add(blockLoc);
    }

    /**
     * Gets the end time.
     * @return The end time in milliseconds
     */
    public long getEndTime() {
        return endTime;
    }

    /**
     * Sets the end time.
     * @param endTime The end time in milliseconds
     */
    public void setEndTime(long endTime) {
        this.endTime = endTime;
    }

    /**
     * Cleans up the game and releases resources.
     */
    public void end() {
        if (state != null) {
            state.onEnd(this);
        }

        // Log details for troubleshooting
        info("Ending game " + gameId + " with " + players.size() + " players, state: "
                + (state != null ? state.getClass().getSimpleName() : "null"));

        // Clear placed blocks (important to avoid memory leaks)
        placedBlocks.clear();

        // Cancel any pending tasks (important!)
        for (UUID playerId : players) {
            ArrowRegenerationHandler.cancelArrowRegen(playerId);
        }

        // Clear teams
        redTeam.clearPlayers();
        blueTeam.clearPlayers();

        // Clear players last - no longer used after this method
        players.clear();

        // Mark as ended
        gameEnded = true;

        // Reset the first cage state flag for future games
        CageState.resetFirstCageState();

        // Log completion of game end
        info("Game " + gameId + " ending completed");
    }
}