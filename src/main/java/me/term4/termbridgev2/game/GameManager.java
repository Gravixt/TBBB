package me.term4.termbridgev2.game;

import me.term4.termbridgev2.TermBridgeV2;
import static me.term4.termbridgev2.utils.LogUtil.*;
import me.term4.termbridgev2.config.BridgeMap;
import me.term4.termbridgev2.config.ConfigManager;
import me.term4.termbridgev2.slime.WorldManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.logging.Level;

/**
 * Manages all active Bridge games.
 */
public class GameManager {
    private static GameManager instance;

    private final TermBridgeV2 plugin;
    private final Map<UUID, Game> games;
    private final Map<UUID, UUID> playerGames;

    /**
     * Creates a new GameManager.
     *
     * @param plugin The plugin instance
     */
    public GameManager(TermBridgeV2 plugin) {
        if (instance != null) {
            throw new IllegalStateException("GameManager has already been instantiated");
        }
        this.plugin = plugin;
        this.games = new HashMap<>();
        this.playerGames = new HashMap<>();
        instance = this;
        info("GameManager initialized");
    }


    /**
     * Gets the GameManager instance.
     *
     * @return The instance
     */
    public static GameManager getInstance() {
        return instance;
    }

    /**
     * Creates a new game with a specific map.
     *
     * @param mapName The name of the map to use
     * @return The created game, or null if creation failed
     */
    public Game createGame(String mapName) {
        try {
            // Generate a unique ID for the game
            UUID gameId = UUID.randomUUID();

            // Load the map configuration
            BridgeMap mapConfig = ConfigManager.getInstance().loadBridgeMap(mapName);
            if (mapConfig == null) {
                warn("Failed to load map: " + mapName);
                return null;
            }

            // Create the game instance
            Game game = new Game(gameId, mapName, plugin);

            // Register the game
            games.put(gameId, game);

            info("Created new game with ID: " + gameId + " using map: " + mapName);
            return game;
        } catch (Exception e) {
            error("Error creating game with map: " + mapName, e);
            return null;
        }
    }

    /**
     * Gets a game by its ID.
     *
     * @param gameId The game ID
     * @return The game, or null if not found
     */
    public Game getGame(UUID gameId) {
        return games.get(gameId);
    }

    /**
     * Gets a player's current game.
     *
     * @param playerId The player's UUID
     * @return The game the player is in, or null if not in a game
     */
    public Game getPlayerGame(UUID playerId) {
        UUID gameId = playerGames.get(playerId);
        if (gameId == null) {
            return null;
        }
        return games.get(gameId);
    }

    /**
     * Checks if a player is in a game.
     *
     * @param playerId The player's UUID
     * @return true if the player is in a game
     */
    public boolean isInGame(UUID playerId) {
        return playerGames.containsKey(playerId);
    }

    /**
     * Adds a player to a game.
     *
     * @param player The player
     * @param game The game
     * @return true if added successfully
     */
    public boolean addPlayerToGame(Player player, Game game) {
        if (isInGame(player.getUniqueId())) {
            return false;
        }

        boolean success = game.addPlayer(player);
        if (success) {
            playerGames.put(player.getUniqueId(), game.getGameId());
        }

        return success;
    }

    /**
     * Removes a player from their current game.
     *
     * @param playerId The player's UUID
     * @return true if removed successfully
     */
    public boolean removePlayerFromGame(UUID playerId) {
        Game game = getPlayerGame(playerId);
        if (game == null) {
            return false;
        }

        boolean success = game.removePlayer(playerId);
        if (success) {
            playerGames.remove(playerId);
        }

        return success;
    }

    /**
     * Ends and cleans up a game.
     *
     * @param gameId The game ID
     */
    public void endGame(UUID gameId) {
        Game game = games.get(gameId);
        if (game == null) {
            return;
        }

        // Track the game world for cleanup
        World gameWorld = game.getGameWorld();
        String worldName = gameWorld != null ? gameWorld.getName() : null;

        // Remove all players from the game before ending
        for (UUID playerId : new HashSet<>(game.getPlayers())) {
            // Get the player's online status
            Player player = Bukkit.getPlayer(playerId);

            // If player is online, teleport them to the main world spawn
            if (player != null && player.isOnline()) {
                World mainWorld = Bukkit.getWorlds().get(0);
                player.teleport(mainWorld.getSpawnLocation());
                player.sendMessage(ChatColor.GREEN + "Game ended! Teleported back to spawn.");

                // Clear their inventory and armor
                player.getInventory().clear();
                player.getInventory().setHelmet(null);
                player.getInventory().setChestplate(null);
                player.getInventory().setLeggings(null);
                player.getInventory().setBoots(null);
                player.updateInventory();

                // Clear their scoreboard
                plugin.getScoreboardManager().removeScoreboard(player);
            }

            // Now remove them from the internal player tracking
            playerGames.remove(playerId);
        }

        // End the game (this calls game.end() which handles state cleanup)
        game.end();

        // Remove the game from our registry
        games.remove(gameId);

        // Clean up the world if it exists
        if (worldName != null) {
            // Schedule world cleanup with a slight delay to ensure all players are out
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                WorldManager worldManager = plugin.getWorldManager();
                worldManager.cleanupGameWorld(UUID.fromString(worldName));
                info("Cleaned up game world: " + worldName);
            }, 20L); // 1 second delay
        }

        info("Ended game with ID: " + gameId);
    }

    /**
     * Cleans up all games and releases resources.
     * Improved to handle potential exceptions and ensure thorough cleanup.
     */
    public void shutdown() {
        info("Game Manager shutting down - cleaning up " + games.size() + " active games");

        // Take a snapshot of current games to avoid concurrent modification
        Set<UUID> gameIds = new HashSet<>(games.keySet());

        // End each game individually
        for (UUID gameId : gameIds) {
            try {
                info("Shutting down game: " + gameId);
                endGame(gameId);
            } catch (Exception e) {
                warn("Error ending game " + gameId + ": " + e.getMessage());
            }
        }

        // Additional cleanup for any players that might still be tracked
        // This ensures no player remains stuck in "in-game" status
        for (UUID playerId : new HashSet<>(playerGames.keySet())) {
            try {
                Player player = Bukkit.getPlayer(playerId);
                if (player != null && player.isOnline()) {
                    // Teleport back to main world
                    player.teleport(Bukkit.getWorlds().get(0).getSpawnLocation());
                    player.sendMessage(ChatColor.RED + "All games are being shut down. You've been teleported to spawn.");

                    // Remove scoreboard
                    plugin.getScoreboardManager().removeScoreboard(player);
                }

                // Remove from tracking
                playerGames.remove(playerId);
            } catch (Exception e) {
                warn("Error cleaning up player " + playerId + ": " + e.getMessage());
            }
        }

        // Final cleanup
        games.clear();
        playerGames.clear();

        info("Game Manager shutdown complete");
    }
}