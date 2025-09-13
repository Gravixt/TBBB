// CREATE NEW FILE: src/main/java/me/term4/termbridgev2/constants/GameConstants.java

package me.term4.termbridgev2.constants;

import org.bukkit.ChatColor;

/**
 * Central location for all game constants and configuration values.
 * This eliminates magic numbers and duplicate strings throughout the codebase.
 */
public final class GameConstants {

    // Prevent instantiation
    private GameConstants() {}

    // ==================== FILE PATHS ====================
    public static final String MAPS_FOLDER = "BridgeMaps/";
    public static final String TEMPLATES_FOLDER = "templates/";
    public static final String CAGE_TEMPLATES_FOLDER = "CageTemplates/";
    public static final String PLAYER_DATA_FOLDER = "PlayerData/";

    // ==================== COMMON MESSAGES ====================
    // Error messages
    public static final String MSG_NOT_IN_GAME = "You are not in a game!";
    public static final String MSG_ALREADY_IN_GAME = "You are already in a game!";
    public static final String MSG_NO_PERMISSION = "You don't have permission to use this command.";
    public static final String MSG_PLAYER_ONLY = "This command can only be used by players.";
    public static final String MSG_GAME_FULL = "This game is full!";
    public static final String MSG_MAP_NOT_FOUND = "Map not found!";
    public static final String MSG_PLAYER_NOT_FOUND = "Player not found!";

    // Success messages
    public static final String MSG_GAME_JOINED = "You have joined the game!";
    public static final String MSG_GAME_LEFT = "You have left the game.";
    public static final String MSG_MAP_CREATED = "Map created successfully!";
    public static final String MSG_MAP_SAVED = "Map saved successfully!";

    // ==================== GAME TIMINGS (in milliseconds) ====================
    public static final long SPAWN_PROTECTION_MS = 2000; // 2 seconds
    public static final long SCORE_COOLDOWN_MS = 2000; // 2 seconds
    public static final long CONFIRMATION_WINDOW_MS = 10000; // 10 seconds for delete confirmation

    // ==================== GAME TIMINGS (in seconds) ====================
    public static final int REQUEST_EXPIRY_TIME = 30; // Duel request expiry
    public static final int CAGE_COUNTDOWN_SECONDS = 5; // Cage countdown
    public static final int LOBBY_COUNTDOWN_SECONDS = 10; // Lobby countdown
    public static final int GAME_TIME_MINUTES = 10; // Default game time

    // ==================== GAME SETTINGS ====================
    public static final int MIN_PLAYERS = 2;
    public static final int MAX_PLAYERS = 2; // For duels
    public static final int DEFAULT_WIN_SCORE = 5;
    public static final int DEFAULT_BUILD_HEIGHT = 7;
    public static final int MAX_STRING_LENGTH = 16; // MC 1.8.8 limit

    // ==================== GUI TITLES ====================
    public static final String GUI_MAP_EDITOR = ChatColor.DARK_AQUA + "Map Editor: ";
    public static final String GUI_SELECT_MAP = ChatColor.DARK_AQUA + "Select a Map";
    public static final String GUI_KIT_LAYOUT = ChatColor.DARK_AQUA + "Kit Layout Editor";
    public static final String GUI_CAGE_SELECTION = ChatColor.DARK_AQUA + "Select a Cage";
    public static final String GUI_TEAM_SETTINGS = ChatColor.DARK_AQUA + "Team Settings: ";
    public static final String GUI_HEIGHT_SETTINGS = ChatColor.DARK_AQUA + "Height Settings: ";

    // ==================== PERMISSIONS ====================
    public static final String PERM_ADMIN = "termbridge.admin";
    public static final String PERM_DUEL = "termbridge.duel";
    public static final String PERM_KIT = "termbridge.kit";
    public static final String PERM_CAGE = "termbridge.cage";
    public static final String PERM_VIP = "termbridge.vip";

    // ==================== ITEM NAMES ====================
    public static final String ITEM_SELECTION_TOOL = ChatColor.AQUA + "Bridge Selection Tool";
    public static final String ITEM_KIT_EDITOR = ChatColor.GOLD + "Kit Layout Editor";

    // ==================== CONFIRMATION TIMINGS ====================

    // ==================== TEAM NAMES & COLORS ====================
    public static final String TEAM_RED = "Red";
    public static final String TEAM_BLUE = "Blue";
    public static final ChatColor COLOR_RED = ChatColor.RED;
    public static final ChatColor COLOR_BLUE = ChatColor.BLUE;

    // ==================== WORLD NAMES ====================
    public static final String PREVIEW_WORLD_NAME = "bridge_template_preview";
    public static final String DEFAULT_MAP_NAME = "chronon";
}