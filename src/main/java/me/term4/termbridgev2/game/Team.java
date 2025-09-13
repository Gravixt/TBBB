package me.term4.termbridgev2.game;

import me.term4.termbridgev2.game.GearManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Represents a team in the Bridge game.
 */
public class Team {
    private final ChatColor color;
    private final String name;
    private final Set<UUID> players;
    private int score;

    // Maximum string length for Minecraft 1.8.8
    private static final int MAX_STRING_LENGTH = 16;

    /**
     * Creates a new team.
     *
     * @param color The team color
     * @param name The team name
     */
    public Team(ChatColor color, String name) {
        this.color = color;
        this.name = name;
        this.players = new HashSet<>();
        this.score = 0;
    }

    /**
     * Gets the team color.
     *
     * @return The team color
     */
    public ChatColor getColor() {
        return color;
    }

    /**
     * Gets the team name.
     *
     * @return The team name
     */
    public String getName() {
        return name;
    }

    /**
     * Gets the team score.
     *
     * @return The score
     */
    public int getScore() {
        return score;
    }

    /**
     * Adds a point to the team's score.
     */
    public void addPoint() {
        score++;
    }

    /**
     * Sets the team's score.
     *
     * @param score The new score
     */
    public void setScore(int score) {
        this.score = score;
    }

    /**
     * Gets all players on the team.
     *
     * @return Set of player UUIDs
     */
    public Set<UUID> getPlayers() {
        return new HashSet<>(players);
    }

    /**
     * Adds a player to the team.
     *
     * @param playerId The player's UUID
     */
    public void addPlayer(UUID playerId) {
        players.add(playerId);
    }

    /**
     * Removes a player from the team.
     *
     * @param playerId The player's UUID
     */
    public void removePlayer(UUID playerId) {
        players.remove(playerId);
    }

    /**
     * Checks if a player is on this team.
     *
     * @param playerId The player's UUID
     * @return true if the player is on this team
     */
    public boolean hasPlayer(UUID playerId) {
        return players.contains(playerId);
    }

    /**
     * Clears all players from the team.
     */
    public void clearPlayers() {
        players.clear();
    }

    /**
     * Teleports all team members to a location.
     *
     * @param location The location
     */
    public void teleportAll(Location location) {
        for (UUID playerId : players) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.teleport(location);
            }
        }
    }

    /**
     * Sends a message to all team members.
     * Ensures message is not too long for MC 1.8.8
     *
     * @param message The message to send
     */
    public void sendMessage(String message) {
        for (UUID playerId : players) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.sendMessage(message);
            }
        }
    }

    /**
     * Gets online players from this team.
     *
     * @return Set of online players
     */
    public Set<Player> getOnlinePlayers() {
        Set<Player> onlinePlayers = new HashSet<>();
        for (UUID playerId : players) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                onlinePlayers.add(player);
            }
        }
        return onlinePlayers;
    }

    /**
     * Gets the formatted score display.
     * Safely ensures string isn't too long.
     *
     * @return Formatted score string
     */
    public String getScoreDisplay() {
        String scoreStr = color + name + ": " + score;
        if (scoreStr.length() > MAX_STRING_LENGTH) {
            // Use shortened name if needed
            return color + name.substring(0, 2) + ": " + score;
        }
        return scoreStr;
    }

    /**
     * Gets the colored team name.
     * Ensures the result isn't too long for MC 1.8.8.
     *
     * @return Colored team name
     */
    public String getColoredName() {
        String coloredName = color + name;
        if (coloredName.length() > MAX_STRING_LENGTH) {
            return color + name.substring(0, MAX_STRING_LENGTH - 2) + "..";
        }
        return coloredName;
    }

    /**
     * Gets a shortened colored team name for display in tight spaces.
     *
     * @return Short colored team name
     */
    public String getShortColoredName() {
        return color + name.substring(0, Math.min(3, name.length()));
    }

    /**
     * Gives team-specific kits to all players.
     */
    public void giveKits() {
        boolean isRed = color == ChatColor.RED;
        for (UUID playerId : players) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                GearManager.giveKit(player, isRed);
            }
        }
    }
}