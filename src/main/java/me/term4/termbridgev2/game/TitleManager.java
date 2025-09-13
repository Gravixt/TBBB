package me.term4.termbridgev2.game;
import static me.term4.termbridgev2.utils.LogUtil.*;

import org.bukkit.ChatColor;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages game titles for various events.
 * Uses reflection for controlling fade times for compatibility.
 */
public class TitleManager {
    private final JavaPlugin plugin;

    // Map to track active titles per player
    private final Map<UUID, String> activeTitles = new HashMap<>();

    // Maximum safe length for titles in Minecraft
    private static final int MAX_TITLE_LENGTH = 32;
    private static final int MAX_SUBTITLE_LENGTH = 32;

    // Constants for indicating title type
    private static final String DEFAULT_TITLE = "  "; // Double space to ensure it's not empty but virtually invisible
    private static final String NO_TITLE = ""; // Empty string explicitly indicating no title should be shown

    /**
     * Creates a new TitleManager.
     *
     * @param plugin The plugin instance
     */
    public TitleManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Displays a score title to a player.
     * Shows just "[Player] scored!" in the team's color with no fade.
     *
     * @param player The player who sees the title
     * @param scoringPlayerName The name of the player who scored
     * @param teamColor The ChatColor of the scoring team
     * @param teamName The name of the scoring team (unused)
     * @param score The current score of the team (unused)
     * @param isAllyTeam Whether the scoring team is the player's team
     */
    public void showScoreTitle(Player player, String scoringPlayerName, ChatColor teamColor,
                               String teamName, int score, boolean isAllyTeam) {
        try {
            // Format title with team color - just "[Player] scored!"
            final String title = teamColor + scoringPlayerName + " scored!";
            final String titleToDisplay = truncate(title, MAX_TITLE_LENGTH);

            // Store as active title - this is critical for keeping it visible during countdown
            activeTitles.put(player.getUniqueId(), titleToDisplay);

            // Play appropriate sound based on whether it's ally or enemy team
            if (isAllyTeam) {
                player.playSound(player.getLocation(), Sound.LEVEL_UP, 1.0f, 1.0f);
            } else {
                player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 0.75f);
            }

            // Explicitly clear any existing titles first
            clearTitle(player);

            // Send title with no fade in/out and no subtitle
            sendTitleWithoutFade(player, titleToDisplay, "");

            // Debug log for tracking
            // plugin.getLogger().info("Showing score title to " + player.getName() + ": " + titleToDisplay);
        } catch (Exception e) {
            warn("Error showing score title: " + e.getMessage());
            e.printStackTrace();
            // Fallback to chat message
            player.sendMessage(teamColor + scoringPlayerName + " scored!");
        }
    }

    /**
     * Displays a win title to a player.
     *
     * @param player The player who sees the title
     * @param teamColor The ChatColor of the winning team
     * @param teamName The name of the winning team
     * @param isWinner Whether the player is on the winning team
     */
    public void showWinTitle(Player player, ChatColor teamColor, String teamName, boolean isWinner) {
        try {
            // Format based on whether the player won or lost
            String title = teamColor + teamName + ChatColor.WHITE + " team wins!";
            title = truncate(title, MAX_TITLE_LENGTH);

            String subtitle;
            if (isWinner) {
                subtitle = ChatColor.GREEN + "Victory!";
            } else {
                subtitle = ChatColor.RED + "Game Over!";
            }
            subtitle = truncate(subtitle, MAX_SUBTITLE_LENGTH);

            // Play appropriate sound
            if (isWinner) {
                player.playSound(player.getLocation(), Sound.LEVEL_UP, 1.0f, 1.0f);
                player.playSound(player.getLocation(), Sound.FIREWORK_LARGE_BLAST, 1.0f, 0.8f);
            } else {
                player.playSound(player.getLocation(), Sound.WITHER_DEATH, 0.5f, 1.0f);
            }

            // Clear any existing titles first
            clearTitle(player);

            // Send title with normal fade
            player.sendTitle(title, subtitle);

            // Clear from active titles immediately
            activeTitles.remove(player.getUniqueId());
        } catch (Exception e) {
            warn("Error showing win title: " + e.getMessage());
            // Fallback to chat message
            player.sendMessage(teamColor + teamName + " team wins!");
        }
    }

    /**
     * Displays a countdown title during cage state.
     * Shows as a subtitle under any active title.
     * IMPORTANT: Now preserves the existing score title while showing countdown.
     * Countdown numbers change color at 3, 2, and 1 seconds for visual emphasis.
     *
     * @param player The player to show the title to
     * @param seconds The seconds remaining in the countdown
     */
    public void showCageCountdownTitle(Player player, int seconds) {
        try {
            if (seconds <= 0) {
                // Final FIGHT! message when cages open
                // Immediately clear any titles before showing "Fight!"
                clearTitle(player);

                // Show the "Fight!" message with fade out effect
                String subtitle = ChatColor.GREEN + "Fight!";
                sendFightTitle(player, subtitle);

                // Debug log
                // info("Showing FIGHT! title to " + player.getName());

                // Play start sound
                player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 2.0f);

                // Clear active title
                activeTitles.remove(player.getUniqueId());
            } else {
                // Get active title (if any) - this preserves the scoring message
                String title = activeTitles.getOrDefault(player.getUniqueId(), DEFAULT_TITLE);

                // If it's an actively tracked title, ensure we're keeping it visible
                // Add debug logging to see what's happening
                if (!title.equals(NO_TITLE) && !title.equals(DEFAULT_TITLE)) {
                    info("Preserving active title during countdown: '" + title +
                            "' for player " + player.getName());
                }

                // Change color of seconds based on time remaining
                ChatColor secondsColor;
                if (seconds == 1) {
                    secondsColor = ChatColor.RED; // Red for 1 second
                } else if (seconds <= 3) {
                    secondsColor = ChatColor.YELLOW; // Light yellow for 2-3 seconds
                } else {
                    secondsColor = ChatColor.GREEN; // Green for 4+ seconds
                }

                // Show countdown as subtitle with colored numbers
                String subtitle = ChatColor.GRAY + "Cages open in " +
                        secondsColor + seconds +
                        ChatColor.GRAY + "...";

                // Send the combined title: Score message as main title, countdown as subtitle
                // Both will be visible simultaneously with no fade
                sendTitleWithoutFade(player, title, subtitle);

                // Play tick sound - no pitch changes
                player.playSound(player.getLocation(), Sound.NOTE_STICKS, 0.8f, 1.0f);
            }
        } catch (Exception e) {
            warn("Error showing countdown title: " + e.getMessage());
            e.printStackTrace();
            // Fallback to chat
            player.sendMessage(ChatColor.YELLOW + "Cages open in " + seconds + "...");
        }
    }

    /**
     * Displays a post-score countdown title.
     * Shows the score title and countdown simultaneously.
     *
     * @param player The player to show the title to
     * @param seconds The seconds remaining in the countdown
     * @param scorerName The name of the player who scored
     * @param teamColor The team color of the scorer
     */
    public void showPostScoreCountdownTitle(Player player, int seconds, String scorerName, ChatColor teamColor) {
        try {
            if (seconds <= 0) {
                // Final FIGHT! message - same as normal countdown
                clearTitle(player);
                String subtitle = ChatColor.GREEN + "Fight!";
                sendFightTitle(player, subtitle);
                // info("Showing FIGHT! title after score to " + player.getName());
                player.playSound(player.getLocation(), Sound.NOTE_PLING, 1.0f, 2.0f);
            } else {
                // Always show the score title as the main title
                String title = teamColor + scorerName + " scored!";

                // Countdown as subtitle
                String subtitle = ChatColor.GRAY + "Cages open in " +
                        ChatColor.GREEN + seconds +
                        ChatColor.GRAY + "...";

                // Send combined title/subtitle with no fade
                sendTitleWithoutFade(player, title, subtitle);

                // Play tick sound
                float pitch = (seconds <= 3) ? 1.5f : 1.0f;
                player.playSound(player.getLocation(), Sound.NOTE_STICKS, 0.8f, pitch);
            }
        } catch (Exception e) {
            warn("Error showing post-score countdown title: " + e.getMessage());
            player.sendMessage(ChatColor.YELLOW + "Cages open in " + seconds + "...");
        }
    }

    /**
     * Sends a Fight! message with fade out effect.
     * This method is specifically for the Fight! subtitle that should fade out.
     *
     * @param player The player
     * @param subtitle The subtitle text (Fight!)
     */
    private void sendFightTitle(Player player, String subtitle) {
        try {
            // Get the CraftPlayer's handle
            Object entityPlayer = player.getClass().getMethod("getHandle").invoke(player);

            // Get the PlayerConnection
            Object playerConnection = entityPlayer.getClass().getField("playerConnection").get(entityPlayer);

            // Get the necessary classes
            Class<?> packetTitleClass = Class.forName("net.minecraft.server.v1_8_R3.PacketPlayOutTitle");
            Class<?> enumTitleActionClass = Class.forName("net.minecraft.server.v1_8_R3.PacketPlayOutTitle$EnumTitleAction");
            Class<?> chatComponentClass = Class.forName("net.minecraft.server.v1_8_R3.IChatBaseComponent");
            Class<?> chatSerializerClass = Class.forName("net.minecraft.server.v1_8_R3.IChatBaseComponent$ChatSerializer");

            // Get serialization method
            java.lang.reflect.Method serializeMethod = chatSerializerClass.getMethod("a", String.class);

            // Set fade times - 0 fade in, 30 ticks (1.5 second) stay, 20 ticks (1 second) fade out
            Object enumTIMES = enumTitleActionClass.getField("TIMES").get(null);
            Object timesPacket = packetTitleClass.getConstructor(enumTitleActionClass, chatComponentClass, int.class, int.class, int.class)
                    .newInstance(enumTIMES, null, 0, 30, 20);

            // Send the timing packet
            playerConnection.getClass().getMethod("sendPacket", Class.forName("net.minecraft.server.v1_8_R3.Packet"))
                    .invoke(playerConnection, timesPacket);

            // Send empty main title
            Object enumTITLE = enumTitleActionClass.getField("TITLE").get(null);
            Object titleComponent = serializeMethod.invoke(null, "{\"text\":\"\"}");
            Object titlePacket = packetTitleClass.getConstructor(enumTitleActionClass, chatComponentClass)
                    .newInstance(enumTITLE, titleComponent);

            playerConnection.getClass().getMethod("sendPacket", Class.forName("net.minecraft.server.v1_8_R3.Packet"))
                    .invoke(playerConnection, titlePacket);

            // Send subtitle with Fight! message
            Object enumSUBTITLE = enumTitleActionClass.getField("SUBTITLE").get(null);
            Object subtitleComponent = serializeMethod.invoke(null, "{\"text\":\"" + subtitle + "\"}");
            Object subtitlePacket = packetTitleClass.getConstructor(enumTitleActionClass, chatComponentClass)
                    .newInstance(enumSUBTITLE, subtitleComponent);

            playerConnection.getClass().getMethod("sendPacket", Class.forName("net.minecraft.server.v1_8_R3.Packet"))
                    .invoke(playerConnection, subtitlePacket);

            // Log success
            // info("Successfully sent Fight! title to " + player.getName());
        } catch (Exception e) {
            // Log the error
            warn("Failed to send Fight! title with custom fade: " + e.getMessage());
            e.printStackTrace();

            // Fall back to standard title method
            player.sendTitle("", subtitle);
        }
    }

    /**
     * Sends a title with no fade in/out effect.
     * Uses reflection to control title timing parameters.
     *
     * @param player The player
     * @param title The title text
     * @param subtitle The subtitle text
     */
    private void sendTitleWithoutFade(Player player, String title, String subtitle) {
        try {
            // Get the CraftPlayer's handle
            Object entityPlayer = player.getClass().getMethod("getHandle").invoke(player);

            // Get the PlayerConnection
            Object playerConnection = entityPlayer.getClass().getField("playerConnection").get(entityPlayer);

            // Get the necessary classes
            Class<?> packetTitleClass = Class.forName("net.minecraft.server.v1_8_R3.PacketPlayOutTitle");
            Class<?> enumTitleActionClass = Class.forName("net.minecraft.server.v1_8_R3.PacketPlayOutTitle$EnumTitleAction");
            Class<?> chatComponentClass = Class.forName("net.minecraft.server.v1_8_R3.IChatBaseComponent");
            Class<?> chatSerializerClass = Class.forName("net.minecraft.server.v1_8_R3.IChatBaseComponent$ChatSerializer");

            // Get serialization method
            java.lang.reflect.Method serializeMethod = chatSerializerClass.getMethod("a", String.class);

            // Set fade times - 0 fade in, 9999 ticks stay, 0 fade out
            Object enumTIMES = enumTitleActionClass.getField("TIMES").get(null);
            Object timesPacket = packetTitleClass.getConstructor(enumTitleActionClass, chatComponentClass, int.class, int.class, int.class)
                    .newInstance(enumTIMES, null, 0, 9999, 0);

            // Send the timing packet
            playerConnection.getClass().getMethod("sendPacket", Class.forName("net.minecraft.server.v1_8_R3.Packet"))
                    .invoke(playerConnection, timesPacket);

            // Send title if provided
            if (title != null && !title.isEmpty()) {
                Object enumTITLE = enumTitleActionClass.getField("TITLE").get(null);
                Object titleComponent = serializeMethod.invoke(null, "{\"text\":\"" + title + "\"}");
                Object titlePacket = packetTitleClass.getConstructor(enumTitleActionClass, chatComponentClass)
                        .newInstance(enumTITLE, titleComponent);

                playerConnection.getClass().getMethod("sendPacket", Class.forName("net.minecraft.server.v1_8_R3.Packet"))
                        .invoke(playerConnection, titlePacket);
            }

            // Send subtitle if provided
            if (subtitle != null && !subtitle.isEmpty()) {
                Object enumSUBTITLE = enumTitleActionClass.getField("SUBTITLE").get(null);
                Object subtitleComponent = serializeMethod.invoke(null, "{\"text\":\"" + subtitle + "\"}");
                Object subtitlePacket = packetTitleClass.getConstructor(enumTitleActionClass, chatComponentClass)
                        .newInstance(enumSUBTITLE, subtitleComponent);

                playerConnection.getClass().getMethod("sendPacket", Class.forName("net.minecraft.server.v1_8_R3.Packet"))
                        .invoke(playerConnection, subtitlePacket);
            }
        } catch (Exception e) {
            // Log the error in detail
            plugin.getLogger().warning("Failed to send title without fade: " + e.getMessage());
            e.printStackTrace();

            // Fall back to standard title if reflection fails
            player.sendTitle(title, subtitle);
        }
    }

    /**
     * Clears any existing titles for a player.
     *
     * @param player The player
     */
    public void clearTitle(Player player) {
        try {
            // Get the CraftPlayer's handle
            Object entityPlayer = player.getClass().getMethod("getHandle").invoke(player);

            // Get the PlayerConnection
            Object playerConnection = entityPlayer.getClass().getField("playerConnection").get(entityPlayer);

            // Get the necessary classes
            Class<?> packetTitleClass = Class.forName("net.minecraft.server.v1_8_R3.PacketPlayOutTitle");
            Class<?> enumTitleActionClass = Class.forName("net.minecraft.server.v1_8_R3.PacketPlayOutTitle$EnumTitleAction");
            Class<?> chatComponentClass = Class.forName("net.minecraft.server.v1_8_R3.IChatBaseComponent");

            // Send RESET packet to clear titles
            Object enumRESET = enumTitleActionClass.getField("RESET").get(null);
            Object resetPacket = packetTitleClass.getConstructor(enumTitleActionClass, chatComponentClass)
                    .newInstance(enumRESET, null);

            playerConnection.getClass().getMethod("sendPacket", Class.forName("net.minecraft.server.v1_8_R3.Packet"))
                    .invoke(playerConnection, resetPacket);
        } catch (Exception e) {
            // Fallback method
            player.resetTitle();
        }
    }

    /**
     * Clears titles for all players in a world.
     *
     * @param world The world
     */
    public void clearAllTitles(World world) {
        for (Player player : world.getPlayers()) {
            clearTitle(player);
        }
    }

    /**
     * Truncates a string to the specified maximum length.
     */
    private String truncate(String text, int maxLength) {
        if (text == null) return "";
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength);
    }

    /**
     * Gets the currently active title for a player.
     *
     * @param playerId The player UUID
     * @return The active title or null if none
     */
    public String getActiveTitle(UUID playerId) {
        return activeTitles.get(playerId);
    }

    /**
     * Sets an active title for a player without displaying it.
     * Useful for tracking titles during countdowns.
     *
     * @param playerId The player UUID
     * @param title The title to track
     */
    public void setActiveTitle(UUID playerId, String title) {
        activeTitles.put(playerId, title);
    }

    /**
     * Clears all active titles.
     */
    public void clearAllActiveTitles() {
        activeTitles.clear();
    }
}