package me.term4.termbridgev2;

import me.term4.termbridgev2.commands.game.*;
import me.term4.termbridgev2.commands.setup.BridgeMapCommand;
import me.term4.termbridgev2.commands.setup.CageTemplateCommand;
import me.term4.termbridgev2.config.ConfigManager;
import me.term4.termbridgev2.config.KitConfig;
import me.term4.termbridgev2.config.CageSelectionConfig;
import me.term4.termbridgev2.game.ArrowRegenerationHandler;
import me.term4.termbridgev2.game.GameManager;
import me.term4.termbridgev2.game.ScoreboardManager;
import me.term4.termbridgev2.game.TitleManager;
import me.term4.termbridgev2.listeners.game.GameListener;
import me.term4.termbridgev2.listeners.PlayerCleanupListener;
import me.term4.termbridgev2.listeners.game.KitLayoutListener;
import me.term4.termbridgev2.listeners.player.CagePreviewListener;
import me.term4.termbridgev2.listeners.player.CageSelectionListener;
import me.term4.termbridgev2.commands.party.PartyCommand;
import me.term4.termbridgev2.listeners.game.TeamDamageListener;
import me.term4.termbridgev2.party.PartyManager;
import me.term4.termbridgev2.listeners.player.PartyCleanupListener;
import me.term4.termbridgev2.listeners.setup.*;
import me.term4.termbridgev2.setup.*;
import me.term4.termbridgev2.slime.WorldManager;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

/**
 * Main plugin class for TermBridge.
 * This plugin implements "The Bridge" minigame where players duel
 * by attempting to cross a bridge and reach the opponent's goal.
 * Updated for SlimeWorldManager integration.
 */
public final class TermBridgeV2 extends JavaPlugin {
    private static TermBridgeV2 instance;

    // Managers
    private WorldManager worldManager;
    private ConfigManager configManager;
    private EditSessionManager editSessionManager;
    private RegionSelectionManager regionSelectionManager;
    private CageTemplateManager cageTemplateManager;
    private CagePreviewManager cagePreviewManager;
    private GameManager gameManager;
    private ScoreboardManager scoreboardManager;
    private TitleManager titleManager;
    private CageCommand cageCommand;

    // Specialized Listeners
    private RegionSelectionListener regionSelectionListener;
    private GameListener gameListener;
    private KitLayoutListener kitLayoutListener;
    private PlayerCleanupListener playerCleanupListener;

    @Override
    public void onEnable() {
        // Store instance
        instance = this;

        // Save default config
        saveDefaultConfig();

        // Check for SlimeWorldManager
        if (getServer().getPluginManager().getPlugin("SlimeWorldManager") == null) {
            getLogger().severe("SlimeWorldManager not found! This plugin requires SlimeWorldManager to function properly.");
            getLogger().severe("Please install SlimeWorldManager and restart the server.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // Initialize managers in the correct order
        initializeManagers();

        // Initialize Configs
        KitConfig.initialize(this);
        CageSelectionConfig.initialize(this);

        // CLEANUP ALL GAME WORLDS ON STARTUP
        worldManager.cleanupAllGameWorlds();

        // Register commands
        registerCommands();

        // Register listeners
        registerListeners();

        // ========== INITIALIZE PARTY SYSTEM ==========
        initializePartySystem();

        getLogger().info("TermBridgeV2 has been enabled with SlimeWorldManager integration!");
    }

    @Override
    public void onDisable() {
        getLogger().info("TermBridgeV2 is being disabled - cleaning up resources...");

        // Cancel all pending tasks first
        try {
            Bukkit.getScheduler().cancelTasks(this);
            getLogger().info("Cancelled all scheduled tasks");
        } catch (Exception e) {
            getLogger().log(Level.WARNING, "Error cancelling tasks on shutdown", e);
        }

        // Clean up utility handlers
        try {
            ArrowRegenerationHandler.cleanupAllTasks();
            getLogger().info("Cleaned up arrow regeneration tasks");
        } catch (Exception e) {
            getLogger().log(Level.WARNING, "Error cleaning up arrow handlers", e);
        }

        // Shutdown game manager to clean up games
        if (gameManager != null) {
            try {
                gameManager.shutdown();
                getLogger().info("Game manager shutdown completed");
            } catch (Exception e) {
                getLogger().log(Level.WARNING, "Error in game manager shutdown", e);
            }
        }

        // Save player cage selections
        try {
            CageSelectionConfig.saveAllSelections();
            getLogger().info("Saved player cage selections");
        } catch (Exception e) {
            getLogger().log(Level.WARNING, "Error saving cage selections", e);
        }

        // Save player kit layouts
        try {
            KitConfig.saveAllLayouts();
            getLogger().info("Saved player kit layouts");
        } catch (Exception e) {
            getLogger().log(Level.WARNING, "Error saving kit layouts", e);
        }

        // Clean up scoreboards
        if (scoreboardManager != null) {
            try {
                scoreboardManager.cleanup();
                getLogger().info("Scoreboard manager cleanup completed");
            } catch (Exception e) {
                getLogger().log(Level.WARNING, "Error in scoreboard manager cleanup", e);
            }
        }

        // Clean up all parties on shutdown
        PartyManager partyManager = PartyManager.getInstance();
        if (partyManager != null) {
            partyManager.cleanupAllParties();
            getLogger().info("Cleaned up all active parties");
        }

        // Access the BridgeMapCommand directly from the command map if needed
        try {
            // Get the command from Bukkit's command map
            BridgeMapCommand bridgeMapCmd = null;
            org.bukkit.command.PluginCommand cmd = this.getCommand("bridge");
            if (cmd != null && cmd.getExecutor() instanceof BridgeMapCommand) {
                bridgeMapCmd = (BridgeMapCommand) cmd.getExecutor();
                bridgeMapCmd.cleanup();
                getLogger().info("Bridge map command cleanup completed");
            }
        } catch (Exception e) {
            getLogger().log(Level.WARNING, "Error cleaning up bridge map command", e);
        }

        // Do world cleanup as a final step
        if (worldManager != null) {
            try {
                worldManager.cleanupAllGameWorlds();
                getLogger().info("World cleanup completed");
            } catch (Exception e) {
                getLogger().log(Level.SEVERE, "Failed to clean up game worlds", e);
            }
        }

        // Unregister all listeners
        try {
            HandlerList.unregisterAll(this);
            getLogger().info("Unregistered all event listeners");
        } catch (Exception e) {
            getLogger().log(Level.WARNING, "Error unregistering listeners", e);
        }

        getLogger().info("TermBridgeV2 has been disabled!");
    }

    /**
     * Gets the TermBridgeV2 instance.
     *
     * @return The instance
     */
    public static TermBridgeV2 getInstance() {
        return instance;
    }

    /**
     * Initializes all managers in the correct order.
     */
    private void initializeManagers() {
        // Initialize in dependency order
        worldManager = new WorldManager(this);
        configManager = new ConfigManager(this);

        // Initialize setup tools
        regionSelectionManager = new RegionSelectionManager();
        editSessionManager = new EditSessionManager(this);

        // Initialize map systems
        cageTemplateManager = new CageTemplateManager(this);
        cagePreviewManager = new CagePreviewManager(this, cageTemplateManager);

        // Initialize the kit layout listener
        kitLayoutListener = new KitLayoutListener(this);

        // Initialize clean up listener
        playerCleanupListener = new PlayerCleanupListener(this);

        // Initialize gameplay systems
        gameManager = new GameManager(this);
        scoreboardManager = new ScoreboardManager(this);
        titleManager = new TitleManager(this);
    }

    /**
     * Registers all plugin commands.
     */
    /**
     * Registers all plugin commands.
     */
    private void registerCommands() {
        // Setup commands
        regionSelectionListener = new RegionSelectionListener(regionSelectionManager, editSessionManager, this);
        getCommand("bridge").setExecutor(new BridgeMapCommand(this, editSessionManager));
        getCommand("cagetemplate").setExecutor(
                new CageTemplateCommand(this, cageTemplateManager, regionSelectionManager, regionSelectionListener, cagePreviewManager));

        // Add the new CageCommand for players
        cageCommand = new CageCommand(this, cageTemplateManager, cagePreviewManager);

        // Kit Command
        new KitCommand(this);

        // Gameplay commands
        new DuelCommand(this);
        new ForfeitCommand(this, gameManager);
    }

    /**
     * Registers all event listeners.
     */
    private void registerListeners() {

        // Selection and edit listeners
        getServer().getPluginManager().registerEvents(regionSelectionListener, this);
        getServer().getPluginManager().registerEvents(
                new SelectionToolListener(regionSelectionListener, editSessionManager), this);

        // GUI Listeners
        RespawnProtectionListener respawnProtectionListener = new RespawnProtectionListener(this);
        getServer().getPluginManager().registerEvents(respawnProtectionListener, this);
        getServer().getPluginManager().registerEvents(
                new MapEditorListener(editSessionManager, this, respawnProtectionListener), this);
        getServer().getPluginManager().registerEvents(new TeamSettingsListener(editSessionManager, this), this);
        getServer().getPluginManager().registerEvents(new HeightSettingsListener(this), this);
        getServer().getPluginManager().registerEvents(
                new CageTemplateSelectionListener(this, cageTemplateManager, regionSelectionManager), this);
        getServer().getPluginManager().registerEvents(new CagePreviewListener(this, cagePreviewManager), this);

        getServer().getPluginManager().registerEvents(new CageSelectionListener(this), this);

        // Map selection GUI listener for duels
        getServer().getPluginManager().registerEvents(new me.term4.termbridgev2.listeners.game.MapSelectListener(this), this);

        // Register kit layout listener
        getServer().getPluginManager().registerEvents(kitLayoutListener, this);

        // Clean up listeners (prevent memory leaks)
        getServer().getPluginManager().registerEvents(playerCleanupListener, this);

        // Game listeners
        gameListener = new GameListener(this);
        getServer().getPluginManager().registerEvents(gameListener, this);
    }

    /**
     * Initializes the party system components.
     */
    private void initializePartySystem() {
        // Initialize the PartyManager singleton
        PartyManager partyManager = PartyManager.getInstance();

        // Load party configuration from config.yml
        int maxPartySize = getConfig().getInt("party.max-size", 20);
        long inviteTimeout = getConfig().getLong("party.invite-timeout", 60) * 1000; // Convert to ms

        // Apply configuration to PartyManager
        partyManager.setMaxPartySize(maxPartySize);
        partyManager.setInviteTimeout(inviteTimeout);

        // Register party command
        getCommand("party").setExecutor(new PartyCommand());

        // Register party-related listeners
        getServer().getPluginManager().registerEvents(new PartyCleanupListener(), this);
        getServer().getPluginManager().registerEvents(new TeamDamageListener(this), this);

        // Log initialization
        getLogger().info("Party system initialized:");
        getLogger().info("  - Max party size: " + maxPartySize);
        getLogger().info("  - Invite timeout: " + (inviteTimeout / 1000) + " seconds");
        getLogger().info("  - Friendly fire: " + getConfig().getBoolean("party.allow-friendly-fire", false));
    }

    // Accessor methods for various managers and components

    public WorldManager getWorldManager() {
        return worldManager;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public EditSessionManager getEditSessionManager() {
        return editSessionManager;
    }

    public RegionSelectionManager getRegionSelectionManager() {
        return regionSelectionManager;
    }

    public CageTemplateManager getCageTemplateManager() {
        return cageTemplateManager;
    }

    public CagePreviewManager getCagePreviewManager() {
        return cagePreviewManager;
    }

    public GameManager getGameManager() {
        return gameManager;
    }

    public ScoreboardManager getScoreboardManager() {
        return scoreboardManager;
    }

    // Add a getter for the CageCommand
    public CageCommand getCageCommand() {
        return cageCommand;
    }

    public KitLayoutListener getKitLayoutListener() {
        return kitLayoutListener;
    }

    /**
     * Gets the TitleManager instance.
     *
     * @return The TitleManager
     */
    public TitleManager getTitleManager() {
        return titleManager;
    }
}