package me.term4.termbridgev2.setup;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.config.BridgeMap;
import me.term4.termbridgev2.config.ConfigManager;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Manages edit sessions for map region selection.
 */
public class EditSessionManager implements Listener {
    private final TermBridgeV2 plugin;
    private final ConfigManager configManager;

    // Sessions that track region selection in progress
    private final Map<UUID, EditSession> sessions = new HashMap<>();

    /**
     * Creates a new EditSessionManager.
     *
     * @param plugin The plugin instance
     */
    public EditSessionManager(TermBridgeV2 plugin) {
        this.plugin = plugin;
        this.configManager = ConfigManager.getInstance();

        // Register events
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    /**
     * Starts a new edit session for a player.
     *
     * @param player The player
     * @param mapName The map name
     * @param path The configuration path
     * @param isRegion Whether this is a region or single location
     */
    public void startSession(Player player, String mapName, String path, boolean isRegion) {
        // Validate map file existence first
        BridgeMap map = configManager.loadBridgeMap(mapName);
        if (map == null) {
            player.sendMessage(ChatColor.RED + "Map '" + mapName + "' doesn't exist!");
            return;
        }

        // Create the session
        sessions.put(player.getUniqueId(), new EditSession(mapName, path, isRegion));

        player.sendMessage(ChatColor.GREEN + "Started edit session for " + mapName + " - " + path);

        if (isRegion) {
            player.sendMessage(ChatColor.YELLOW + "Left-click to set position 1");
            player.sendMessage(ChatColor.YELLOW + "Right-click to set position 2");
        } else {
            player.sendMessage(ChatColor.YELLOW + "Right-click to set the location");
        }
    }

    /**
     * Gets the active edit session for a player.
     *
     * @param player The player
     * @return The edit session or null if none exists
     */
    public EditSession getSession(Player player) {
        return sessions.get(player.getUniqueId());
    }

    /**
     * Ends the edit session for a player.
     *
     * @param player The player
     */
    public void endSession(Player player) {
        sessions.remove(player.getUniqueId());
    }

    /**
     * Checks if a player has an active edit session.
     *
     * @param player The player
     * @return true if the player has an active session
     */
    public boolean hasSession(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    /**
     * Handles player quit to clean up sessions.
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (hasSession(player)) {
            endSession(player);
        }
    }

    /**
     * Formats a location for display.
     *
     * @param loc The location
     * @return Formatted location string
     */
    private String formatLocation(Location loc) {
        return String.format("%d, %d, %d", loc.getBlockX(), loc.getBlockY(), loc.getBlockZ());
    }

    /**
     * Represents an active edit session.
     */
    public static class EditSession {
        private final String mapName;
        private final String path;
        private final boolean isRegion;
        private Location pos1;
        private Location pos2;

        /**
         * Creates a new edit session.
         *
         * @param mapName The map name
         * @param path The configuration path
         * @param isRegion Whether this is a region selection
         */
        public EditSession(String mapName, String path, boolean isRegion) {
            this.mapName = mapName;
            this.path = path;
            this.isRegion = isRegion;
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
         * Gets the configuration path.
         *
         * @return The path
         */
        public String getPath() {
            return path;
        }

        /**
         * Checks if this is a region selection.
         *
         * @return true if region selection
         */
        public boolean isRegion() {
            return isRegion;
        }

        /**
         * Sets position 1.
         *
         * @param pos1 The position
         */
        public void setPos1(Location pos1) {
            this.pos1 = pos1;
        }

        /**
         * Sets position 2.
         *
         * @param pos2 The position
         */
        public void setPos2(Location pos2) {
            this.pos2 = pos2;
        }

        /**
         * Gets position 1.
         *
         * @return Position 1
         */
        public Location getPos1() {
            return pos1;
        }

        /**
         * Gets position 2.
         *
         * @return Position 2
         */
        public Location getPos2() {
            return pos2;
        }

        /**
         * Checks if the region selection is complete.
         *
         * @return true if both positions are set
         */
        public boolean isComplete() {
            return pos1 != null && pos2 != null;
        }
    }
}