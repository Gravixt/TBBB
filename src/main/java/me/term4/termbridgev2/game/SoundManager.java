package me.term4.termbridgev2.game;

import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Manages game sounds for various events.
 */
public class SoundManager {
    private final JavaPlugin plugin;

    // Sound settings
    private static final Sound SCORE_SOUND = Sound.ENDERDRAGON_GROWL;
    private static final Sound PLAYER_DEATH_SOUND = Sound.HURT_FLESH;
    private static final Sound ENEMY_DEATH_SOUND = Sound.SUCCESSFUL_HIT;
    private static final Sound BLOCKED_HIT_SOUND = Sound.ANVIL_LAND;
    private static final Sound GAME_WIN_SOUND = Sound.WITHER_DEATH;
    private static final Sound COUNTDOWN_SOUND = Sound.NOTE_PLING;
    private static final Sound BOW_HIT_SOUND = Sound.SUCCESSFUL_HIT;
    private static final Sound GAME_START_SOUND = Sound.WITHER_SPAWN;

    /**
     * Creates a new SoundManager.
     *
     * @param plugin The plugin instance
     */
    public SoundManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Plays a sound when a player scores.
     *
     * @param player The player who scored
     * @param isAlly Whether this is for the scoring player's team (allies)
     */
    public static void playScoreSound(Player player, boolean isAlly) {
        if (isAlly) {
            // Your team scored - celebratory sound
            player.playSound(player.getLocation(), SCORE_SOUND, 1.0f, 1.0f);
        } else {
            // Enemy team scored - lower pitch
            player.playSound(player.getLocation(), SCORE_SOUND, 1.0f, 0.5f);
        }
    }

    /**
     * Plays a sound when a player dies.
     *
     * @param player The player who hears the sound
     * @param isAlly Whether the death was an ally
     */
    public static void playDeathSound(Player player, boolean isAlly) {
        player.playSound(player.getLocation(),
                isAlly ? PLAYER_DEATH_SOUND : ENEMY_DEATH_SOUND,
                1.0f, 1.0f);
    }

    /**
     * Plays a sound for blocked hits.
     *
     * @param player The player who hears the sound
     */
    public static void playBlockedHitSound(Player player) {
        player.playSound(player.getLocation(), BLOCKED_HIT_SOUND, 0.5f, 1.0f);
    }

    /**
     * Plays a sound when the game is won.
     *
     * @param player The player who hears the sound
     * @param isWinner Whether the player is on the winning team
     */
    public static void playGameWinSound(Player player, boolean isWinner) {
        player.playSound(player.getLocation(), GAME_WIN_SOUND, 1.0f, isWinner ? 1.2f : 0.8f);
    }

    /**
     * Plays a countdown sound.
     *
     * @param player The player who hears the sound
     * @param timeLeft Seconds left in the countdown
     */
    public static void playCountdownSound(Player player, int timeLeft) {
        // Different pitch based on how much time is left
        float pitch = timeLeft <= 3 ? 2.0f : 1.0f;
        player.playSound(player.getLocation(), COUNTDOWN_SOUND, 1.0f, pitch);
    }

    /**
     * Plays a sound when the game starts.
     *
     * @param player The player who hears the sound
     */
    public static void playGameStartSound(Player player) {
        player.playSound(player.getLocation(), GAME_START_SOUND, 1.0f, 1.0f);
    }
}