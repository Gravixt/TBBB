package me.term4.termbridgev2.slime;

import com.grinderwolf.swm.api.SlimePlugin;
import static me.term4.termbridgev2.utils.LogUtil.*;
import com.grinderwolf.swm.api.exceptions.*;
import com.grinderwolf.swm.api.loaders.SlimeLoader;
import com.grinderwolf.swm.api.world.SlimeWorld;
import com.grinderwolf.swm.api.world.properties.SlimeProperties;
import com.grinderwolf.swm.api.world.properties.SlimePropertyMap;
import me.term4.termbridgev2.TermBridgeV2;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.logging.Level;

/**
 * Manages world creation and loading using SlimeWorldManager.
 * Handles template worlds and game instance worlds.
 * Fixed for compatibility with SlimeWorldManager API.
 */
public class WorldManager {
    private static WorldManager instance;
    private TermBridgeV2 plugin;
    private SlimePlugin slimePlugin;
    private SlimeLoader fileLoader;
    private SlimeLoader templateLoader; // Loader for templates
    private SlimePropertyMap properties;

    // Track active game worlds
    private final Map<UUID, SlimeWorld> activeGameWorlds = new HashMap<>();

    // Default world spawn location properties
    private static final int DEFAULT_SPAWN_Y = 100;

    /**
     * Creates a new WorldManager.
     *
     * @param plugin The plugin instance
     */
    public WorldManager(TermBridgeV2 plugin) {
        if (instance != null) {
            return;
        }

        this.plugin = plugin;
        instance = this;

        // Initialize SlimeWorldManager
        slimePlugin = (SlimePlugin) Bukkit.getPluginManager().getPlugin("SlimeWorldManager");

        if (slimePlugin == null) {
            error("SlimeWorldManager plugin not found! Bridge maps will not work correctly.");
            return;
        }

        // Get the standard file loader
        fileLoader = slimePlugin.getLoader("file");

        // Create template directory if it doesn't exist
        File templateDir = new File(plugin.getDataFolder(), "templates");
        if (!templateDir.exists()) {
            templateDir.mkdirs();
            info("Created templates directory at: " + templateDir.getAbsolutePath());
        }

        // Try to set up template loader
        String templatesPath = new File(plugin.getDataFolder(), "templates").getAbsolutePath();
        try {
            // Check if template loader already exists
            templateLoader = slimePlugin.getLoader("bridge_templates");
            if (templateLoader == null) {
                // For now, use the standard file loader since we can't register custom loaders easily
                templateLoader = fileLoader;
                info("Using standard file loader for templates");
            }
        } catch (Exception e) {
            warn("Failed to create custom template loader: " + e.getMessage());
            templateLoader = fileLoader; // Fallback to standard loader
            info("Using standard file loader for templates");
        }

        // Create default property map for game worlds
        properties = new SlimePropertyMap();
        properties.setBoolean(SlimeProperties.ALLOW_MONSTERS, false);
        properties.setBoolean(SlimeProperties.ALLOW_ANIMALS, false);
        properties.setBoolean(SlimeProperties.PVP, true);
        properties.setString(SlimeProperties.DIFFICULTY, "normal");

        info("WorldManager initialized successfully with SlimeWorldManager integration");
    }

    /**
     * Gets the WorldManager instance.
     *
     * @return The instance
     */
    public static WorldManager getInstance() {
        return instance;
    }

    /**
     * Creates a new game world from a template.
     *
     * @param gameId The UUID of the game
     * @param mapName The name of the map template to use
     * @return The created Bukkit World, or null if creation failed
     */
    public World createGameWorld(UUID gameId, String mapName) {
        SlimeWorld templateWorld;
        String worldName = gameId.toString();

        try {
            // Load the template world using templateLoader
            templateWorld = loadTemplateWorld(mapName);
            if (templateWorld == null) {
                return null;
            }

            // Clone the template for this game instance
            SlimeWorld gameWorld = templateWorld.clone(worldName);

            // Store for tracking
            activeGameWorlds.put(gameId, gameWorld);

            // Generate the Bukkit world
            slimePlugin.generateWorld(gameWorld);

            // Configure the world
            World bukkitWorld = Bukkit.getWorld(worldName);
            if (bukkitWorld != null) {
                configureGameWorld(bukkitWorld);
                info("Created game world instance: " + worldName + " using map: " + mapName);
                return bukkitWorld;
            } else {
                error("Failed to get Bukkit world after generation: " + worldName);
                return null;
            }
        } catch (Exception e) {
            error("Error creating game world for: " + mapName, e);
            return null;
        }
    }

    /**
     * Loads a template world.
     *
     * @param mapName The name of the template
     * @return The loaded SlimeWorld, or null if loading failed
     */
    public SlimeWorld loadTemplateWorld(String mapName) {
        try {
            // Use templateLoader instead of fileLoader
            return slimePlugin.loadWorld(templateLoader, mapName, true, properties);
        } catch (UnknownWorldException e) {
            error("Map template not found: " + mapName);
            plugin.getLogger().info("Please ensure that a SlimeWorld with name '" + mapName + "' exists");
            return null;
        } catch (IOException e) {
            error("I/O error loading world template: " + mapName, e);
            return null;
        } catch (CorruptedWorldException e) {
            error("World template is corrupted: " + mapName, e);
            return null;
        } catch (NewerFormatException e) {
            error("World template uses a newer format: " + mapName, e);
            return null;
        } catch (WorldInUseException e) {
            error("World template is already in use: " + mapName, e);
            return null;
        } catch (Exception e) {
            // Catch any other exceptions that might be thrown by different SlimeWorldManager versions
            error("Unknown error loading world template: " + mapName, e);
            return null;
        }
    }

    /**
     * Configures a newly created game world with standard settings.
     *
     * @param world The world to configure
     */
    private void configureGameWorld(World world) {
        world.setTime(6000); // Set to midday
        world.setGameRuleValue("doDaylightCycle", "false");
        world.setGameRuleValue("doWeatherCycle", "false");
        world.setGameRuleValue("doMobSpawning", "false");
        world.setGameRuleValue("keepInventory", "true");
    }

    /**
     * Checks if a template world exists.
     *
     * @param templateName The name of the template
     * @return True if it exists
     */
    public boolean templateExists(String templateName) {
        try {
            return templateLoader.worldExists(templateName);
        } catch (IOException e) {
            error("Error checking if template exists: " + templateName, e);
            return false;
        }
    }

    /**
     * Creates a new template world for map editing.
     *
     * @param templateName The name of the template
     * @param copyFrom Optional name of another template to copy from, null for empty world
     * @return True if created successfully
     */
    public boolean createTemplateWorld(String templateName, String copyFrom) {
        try {
            if (templateExists(templateName)) {
                warn("Template already exists: " + templateName);
                return false;
            }

            // Set up template properties
            SlimePropertyMap templateProps = new SlimePropertyMap();
            templateProps.setBoolean(SlimeProperties.ALLOW_MONSTERS, false);
            templateProps.setBoolean(SlimeProperties.ALLOW_ANIMALS, false);
            templateProps.setInt(SlimeProperties.SPAWN_X, 0);
            templateProps.setInt(SlimeProperties.SPAWN_Y, DEFAULT_SPAWN_Y);
            templateProps.setInt(SlimeProperties.SPAWN_Z, 0);

            SlimeWorld templateWorld;

            // Either create a new empty world or clone from existing
            if (copyFrom != null && templateExists(copyFrom)) {
                SlimeWorld sourceWorld = loadTemplateWorld(copyFrom);
                if (sourceWorld != null) {
                    templateWorld = sourceWorld.clone(templateName);
                } else {
                    warn("Could not load source template: " + copyFrom);
                    return false;
                }
            } else {
                // Use templateLoader instead of fileLoader
                templateWorld = slimePlugin.createEmptyWorld(templateLoader, templateName, false, templateProps);
            }

            // Generate the template world
            slimePlugin.generateWorld(templateWorld);

            // Configure the world
            World bukkitWorld = Bukkit.getWorld(templateName);
            if (bukkitWorld != null) {
                configureGameWorld(bukkitWorld);
                bukkitWorld.setKeepSpawnInMemory(true);
                info("Created new template world: " + templateName);
                return true;
            } else {
                error("Failed to get Bukkit world after template generation: " + templateName);
                return false;
            }
        } catch (Exception e) {
            error("Error creating template world: " + templateName, e);
            return false;
        }
    }

    /**
     * Saves changes to a template world.
     *
     * @param templateName The name of the template
     * @return True if saved successfully
     */
    public boolean saveTemplateWorld(String templateName) {
        World world = Bukkit.getWorld(templateName);
        if (world == null) {
            warn("Cannot save world that isn't loaded: " + templateName);
            return false;
        }

        try {
            // Save all chunks first - do this before teleporting players
            world.save();
            info("Saved chunks for world: " + templateName);

            // Teleport any players in this world to the main world
            World mainWorld = Bukkit.getWorlds().get(0);
            for (Player player : new ArrayList<>(world.getPlayers())) {
                player.teleport(mainWorld.getSpawnLocation());
                player.sendMessage(ChatColor.YELLOW + "You've been teleported out of the template world to save changes.");
            }

            // Wait a brief moment to ensure teleports complete
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                // Unload the world after players are teleported out
                try {
                    if (!Bukkit.unloadWorld(world, true)) {
                        warn("Failed to unload template world: " + templateName);
                    } else {
                        info("Successfully unloaded template world: " + templateName);
                    }
                } catch (Exception e) {
                    error("Error unloading world: " + e.getMessage(), e);
                }
            }, 10L); // Half-second delay to ensure teleports complete

            info("Template world saved successfully: " + templateName);
            return true;
        } catch (Exception e) {
            error("Error saving template world: " + templateName, e);
            return false;
        }
    }

    /**
     * Deletes a template world.
     *
     * @param templateName The name of the template
     * @return True if deleted successfully
     */
    public boolean deleteTemplateWorld(String templateName) {
        World world = Bukkit.getWorld(templateName);
        if (world != null) {
            if (!Bukkit.unloadWorld(world, false)) {
                warn("Failed to unload world before deletion: " + templateName);
                return false;
            }
        }

        try {
            if (!templateExists(templateName)) {
                warn("Template doesn't exist: " + templateName);
                return false;
            }

            // Use templateLoader for deletion
            templateLoader.deleteWorld(templateName);
            info("Deleted template world: " + templateName);
            return true;
        } catch (UnknownWorldException e) {
            warn("Template world not found in storage: " + templateName);
            return false;
        } catch (Exception e) {
            error("Error deleting template world: " + templateName, e);
            return false;
        }
    }

    /**
     * Cleans up a game world when no longer needed.
     *
     * @param gameId The UUID of the game
     */
    public void cleanupGameWorld(UUID gameId) {
        String worldName = gameId.toString();
        World world = Bukkit.getWorld(worldName);

        if (world != null) {
            // Teleport any remaining players out first
            for (Player player : new ArrayList<>(world.getPlayers())) {
                player.teleport(Bukkit.getWorlds().get(0).getSpawnLocation());
                player.sendMessage(ChatColor.YELLOW + "The game world is being cleaned up. You've been teleported to spawn.");
            }

            // Unload the world
            info("Attempting to unload game world: " + worldName);
            boolean unloaded = Bukkit.unloadWorld(world, false);

            if (unloaded) {
                info("Successfully unloaded game world: " + worldName);

                // Now try to delete the files
                try {
                    if (fileLoader.worldExists(worldName)) {
                        try {
                            fileLoader.deleteWorld(worldName);
                            info("Deleted SlimeWorld data for: " + worldName);
                        } catch (UnknownWorldException e) {
                            info("World " + worldName + " doesn't exist in SlimeWorld storage, skipping deletion");
                        } catch (IOException e) {
                            warn("Error deleting SlimeWorld: " + worldName, e);
                        }
                    }
                } catch (IOException e) {
                    warn("Error checking if SlimeWorld exists: " + worldName, e);
                }
            } else {
                warn("Failed to unload game world: " + worldName);
            }
        } else {
            info("World " + worldName + " not found or already unloaded.");

            // Try to delete if it wasn't loaded but still exists in SlimeWorld storage
            try {
                if (fileLoader.worldExists(worldName)) {
                    try {
                        fileLoader.deleteWorld(worldName);
                        info("Deleted SlimeWorld data for: " + worldName);
                    } catch (UnknownWorldException e) {
                        info("World " + worldName + " doesn't exist in SlimeWorld storage, skipping deletion");
                    } catch (IOException e) {
                        warn("Error deleting SlimeWorld: " + worldName, e);
                    }
                }
            } catch (IOException e) {
                warn("Error checking if SlimeWorld exists: " + worldName, e);
            }
        }

        // Remove from tracking
        activeGameWorlds.remove(gameId);
    }

    /**
     * Cleans up all game worlds that might have been left behind.
     * This is called on startup to ensure no orphaned worlds exist.
     * COMPLETE REPLACEMENT for the cleanupAllGameWorlds() method in WorldManager.java
     */
    public void cleanupAllGameWorlds() {
        info("Starting game world cleanup...");

        // Track failed cleanups for reporting
        List<String> failedCleanups = new ArrayList<>();

        // First, clean up any loaded Bukkit worlds that are game worlds
        for (World world : new ArrayList<>(Bukkit.getWorlds())) {
            String worldName = world.getName();

            // Check if world name is a UUID (which means it's a game world)
            if (isGameWorld(worldName)) {
                cleanupLoadedWorld(world, failedCleanups);
            }
        }

        // Now check SlimeWorld storage for orphaned game worlds
        cleanupOrphanedSlimeWorlds(failedCleanups);

        // Clear any tracking we might have
        activeGameWorlds.clear();

        // Report results
        if (!failedCleanups.isEmpty()) {
            warn("Failed to cleanup the following worlds: " + String.join(", ", failedCleanups));
            warn("You may need to manually delete these from the slime_worlds folder");
        }

        info("Game world cleanup completed");
    }

    /**
     * Helper method to check if a world name represents a game world (UUID format)
     */
    private boolean isGameWorld(String worldName) {
        try {
            UUID worldId = UUID.fromString(worldName);
            // If we can parse it as UUID and it matches the string representation, it's a game world
            return worldName.equals(worldId.toString());
        } catch (IllegalArgumentException e) {
            // Not a UUID, so not a game world
            return false;
        }
    }

    /**
     * Cleans up a loaded Bukkit world that is identified as a game world
     */
    private void cleanupLoadedWorld(World world, List<String> failedCleanups) {
        String worldName = world.getName();
        info("Found game world to clean up: " + worldName);

        // Teleport any players out
        for (Player player : new ArrayList<>(world.getPlayers())) {
            player.teleport(Bukkit.getWorlds().get(0).getSpawnLocation());
            player.sendMessage(ChatColor.YELLOW + "The game world is being cleaned up. You've been teleported to spawn.");
        }

        // Unload the world
        boolean unloaded = Bukkit.unloadWorld(world, false);
        if (unloaded) {
            info("Unloaded game world: " + worldName);

            // Now try to delete the SlimeWorld data
            if (!deleteSlimeWorld(worldName)) {
                failedCleanups.add(worldName);
            }
        } else {
            warn("Failed to unload game world: " + worldName);
            failedCleanups.add(worldName);
        }
    }

    /**
     * Cleans up orphaned SlimeWorlds that aren't loaded in Bukkit
     */
    private void cleanupOrphanedSlimeWorlds(List<String> failedCleanups) {
        try {
            List<String> slimeWorlds = fileLoader.listWorlds();

            for (String worldName : slimeWorlds) {
                // Only process if it's a game world (UUID format)
                if (isGameWorld(worldName)) {
                    info("Found orphaned SlimeWorld: " + worldName);

                    // Delete it if not already handled
                    if (!deleteSlimeWorld(worldName)) {
                        failedCleanups.add(worldName);
                    }
                }
            }
        } catch (IOException e) {
            warn("Error listing SlimeWorlds for cleanup", e);
        }
    }

    /**
     * Attempts to delete a SlimeWorld from storage
     * @return true if successful or doesn't exist, false if failed
     */
    private boolean deleteSlimeWorld(String worldName) {
        try {
            if (fileLoader.worldExists(worldName)) {
                try {
                    fileLoader.deleteWorld(worldName);
                    info("Deleted SlimeWorld data for: " + worldName);
                    return true;
                } catch (UnknownWorldException e) {
                    // This shouldn't happen if worldExists returned true, but handle it anyway
                    info("World " + worldName + " doesn't exist in SlimeWorld storage");
                    return true; // Consider it successful since it doesn't exist
                } catch (IOException e) {
                    warn("Error deleting SlimeWorld: " + worldName, e);
                    return false;
                }
            } else {
                // World doesn't exist, that's fine
                return true;
            }
        } catch (IOException e) {
            warn("Error checking if SlimeWorld exists: " + worldName, e);
            return false;
        }
    }

    /**
     * Gets the SlimePlugin instance.
     *
     * @return The SlimePlugin
     */
    public SlimePlugin getSlimePlugin() {
        return slimePlugin;
    }

    /**
     * Gets the file loader.
     *
     * @return The SlimeLoader
     */
    public SlimeLoader getFileLoader() {
        return fileLoader;
    }

    /**
     * Loads a template world and generates it in Bukkit.
     * This combines the SlimeWorld loading and generation into one step.
     *
     * @param mapName The name of the template
     * @return The loaded Bukkit World, or null if loading failed
     */
    public World loadTemplateWorldAndGenerate(String mapName) {
        try {
            // First check if the world is already loaded
            World existingWorld = Bukkit.getWorld(mapName);
            if (existingWorld != null) {
                return existingWorld;
            }

            // Load template world as a SlimeWorld
            SlimeWorld slimeWorld = loadTemplateWorld(mapName);
            if (slimeWorld == null) {
                error("Failed to load SlimeWorld template: " + mapName);
                return null;
            }

            // Generate the world in Bukkit
            slimePlugin.generateWorld(slimeWorld);

            // Return the generated Bukkit world
            return Bukkit.getWorld(mapName);
        } catch (Exception e) {
            error("Error loading and generating template world: " + mapName, e);
            return null;
        }
    }
}