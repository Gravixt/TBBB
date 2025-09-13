package me.term4.termbridgev2.config;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * Represents a bridge map configuration.
 * Contains all locations and settings for a specific map.
 */
public class BridgeMap {
    private String name;
    private YamlConfiguration config;
    private File configFile;

    /**
     * Creates a new BridgeMap instance.
     *
     * @param name The name of the map
     * @param configFile The map's configuration file
     */
    public BridgeMap(String name, File configFile) {
        this.name = name;
        this.configFile = configFile;
        this.config = YamlConfiguration.loadConfiguration(configFile);


        // Additionally, check if the config actually has the expected values
        if (config.contains("team-one.spawn.x")) {
            double x = config.getDouble("team-one.spawn.x");
            double y = config.getDouble("team-one.spawn.y");
            double z = config.getDouble("team-one.spawn.z");
            Bukkit.getLogger().info("  - Config contains team-one.spawn: " + x + ", " + y + ", " + z);
        } else {
            Bukkit.getLogger().warning("  - Config does NOT contain team-one.spawn.x");
        }
    }

    /**
     * Gets the name of this map.
     *
     * @return The map name
     */
    public String getName() {
        return name;
    }

    /**
     * Gets the display name of this map.
     *
     * @return The display name
     */
    public String getDisplayName() {
        return config.getString("display-name", name);
    }

    /**
     * Gets the description of this map.
     *
     * @return The description
     */
    public String getDescription() {
        return config.getString("description", "A bridge map");
    }

    /**
     * Gets the minimum number of players for this map.
     *
     * @return The minimum players
     */
    public int getMinPlayers() {
        return config.getInt("min-players", 2);
    }

    /**
     * Gets the maximum number of players for this map.
     *
     * @return The maximum players
     */
    public int getMaxPlayers() {
        return config.getInt("max-players", 8);
    }

    /**
     * Gets the lobby spawn location.
     *
     * @param world The world
     * @return The lobby spawn location
     */
    public Location getLobbySpawn(World world) {
        return getLocation(world, "lobby-spawn");
    }

    /**
     * Gets the first team's spawn location.
     *
     * @param world The world
     * @return The team one spawn location
     */
    public Location getTeamOneSpawn(World world) {
        return getLocation(world, "team-one.spawn");
    }

    /**
     * Gets the second team's spawn location.
     *
     * @param world The world
     * @return The team two spawn location
     */
    public Location getTeamTwoSpawn(World world) {
        return getLocation(world, "team-two.spawn");
    }

    /**
     * Gets the first team's cage location.
     *
     * @param world The world
     * @return The team one cage location
     */
    public Location getTeamOneCage(World world) {
        return getLocation(world, "team-one.cage");
    }

    /**
     * Gets the second team's cage location.
     *
     * @param world The world
     * @return The team two cage location
     */
    public Location getTeamTwoCage(World world) {
        return getLocation(world, "team-two.cage");
    }

    /**
     * Gets the first team's goal area.
     *
     * @param world The world
     * @return The team one goal area corners
     */
    public Location[] getTeamOneGoalArea(World world) {
        return getRegion(world, "team-one.goal");
    }

    /**
     * Gets the second team's goal area.
     *
     * @param world The world
     * @return The team two goal area corners
     */
    public Location[] getTeamTwoGoalArea(World world) {
        return getRegion(world, "team-two.goal");
    }

    /**
     * Gets the bridge area where players can break blocks.
     *
     * @param world The world
     * @return The bridge area corners
     */
    public Location[] getBridgeArea(World world) {
        return getRegion(world, "constraints.bridge");
    }

    /**
     * Gets the build area where players can place blocks.
     *
     * @param world The world
     * @return The build area corners
     */
    public Location[] getBuildArea(World world) {
        return getRegion(world, "constraints.build-area");
    }

    /**
     * Checks if a location is within a region.
     *
     * @param location The location to check
     * @param region The region corners
     * @return True if the location is within the region
     */
    public static boolean isWithinRegion(Location location, Location[] region) {
        if (location == null || region == null || region.length < 2 ||
                region[0] == null || region[1] == null) {
            return false;
        }

        // Ensure world references match
        if (region[0].getWorld() == null) {
            region[0].setWorld(location.getWorld());
        }
        if (region[1].getWorld() == null) {
            region[1].setWorld(location.getWorld());
        }

        Location corner1 = region[0];
        Location corner2 = region[1];

        double minX = Math.min(corner1.getX(), corner2.getX());
        double minY = Math.min(corner1.getY(), corner2.getY());
        double minZ = Math.min(corner1.getZ(), corner2.getZ());

        double maxX = Math.max(corner1.getX(), corner2.getX());
        double maxY = Math.max(corner1.getY(), corner2.getY());
        double maxZ = Math.max(corner1.getZ(), corner2.getZ());

        double x = location.getX();
        double y = location.getY();
        double z = location.getZ();

        return x >= minX && x <= maxX &&
                y >= minY && y <= maxY &&
                z >= minZ && z <= maxZ;
    }

    /**
     * Gets the mid location of the bridge.
     *
     * @param world The world
     * @return The mid location
     */
    public Location getMidLocation(World world) {
        // Check if mid location is explicitly defined
        if (config.contains("mid.x") && config.contains("mid.y") && config.contains("mid.z")) {
            double x = config.getDouble("mid.x");
            double y = config.getDouble("mid.y");
            double z = config.getDouble("mid.z");
            float yaw = (float) config.getDouble("mid.yaw", 0);
            float pitch = (float) config.getDouble("mid.pitch", 0);

            return new Location(world, x, y, z, yaw, pitch);
        }

        // If no mid is explicitly defined, calculate it as the middle point between the two team spawns
        Location redSpawn = getTeamOneCage(world);
        Location blueSpawn = getTeamTwoCage(world);

        if (redSpawn != null && blueSpawn != null) {
            double x = (redSpawn.getX() + blueSpawn.getX()) / 2;
            double y = (redSpawn.getY() + blueSpawn.getY()) / 2;
            double z = (redSpawn.getZ() + blueSpawn.getZ()) / 2;

            return new Location(world, x, y, z);
        }

        // If unable to calculate, return the world's spawn location or a default
        return world.getSpawnLocation();
    }

    /**
     * Simple method to get a location from the configuration.
     * Fixed to handle world references properly.
     *
     * @param world The world
     * @param path The configuration path
     * @return The location
     */
    private Location getLocation(World world, String path) {
        // If the path doesn't exist, log and return null or default
        if (!config.contains(path + ".x") || !config.contains(path + ".y") || !config.contains(path + ".z")) {
            Bukkit.getLogger().warning("Could not find location at path: " + path +
                    " in map " + name + ", falling back to defaults");

            // Instead of returning null, you could return a default value here
            // This would explain why you're seeing x=29, y=96, z=0
            return null;
        }

        // Get the x, y, z coordinates and create a location
        double x = config.getDouble(path + ".x");
        double y = config.getDouble(path + ".y");
        double z = config.getDouble(path + ".z");
        float yaw = (float) config.getDouble(path + ".yaw", 0);
        float pitch = (float) config.getDouble(path + ".pitch", 0);

        // Create the location with the provided world
        return new Location(world, x, y, z, yaw, pitch);
    }

    /**
     * Simple method to get a region from the configuration.
     * Fixed to handle world references properly.
     *
     * @param world The world
     * @param path The configuration path
     * @return The region corners
     */
    private Location[] getRegion(World world, String path) {
        // Check if cornerOne exists
        if (!config.contains(path + ".cornerOne.x") || !config.contains(path + ".cornerTwo.x")) {
            Bukkit.getLogger().warning("Missing region path in map config: " + path);

            if (path.equals("constraints.bridge")) {
                // Default bridge area
                Location corner1 = new Location(world, 20, 84, 0);
                Location corner2 = new Location(world, -20, 93, 0);
                return new Location[] {corner1, corner2};
            } else if (path.equals("constraints.build-area")) {
                // Default build area
                Location corner1 = new Location(world, 26, 99, 20);
                Location corner2 = new Location(world, -26, 84, -20);
                return new Location[] {corner1, corner2};
            } else if (path.equals("team-one.goal")) {
                // Default team one goal
                Location corner1 = new Location(world, 31, 89, -2);
                Location corner2 = new Location(world, 35, 88, 2);
                return new Location[] {corner1, corner2};
            } else if (path.equals("team-two.goal")) {
                // Default team two goal
                Location corner1 = new Location(world, -31, 89, 2);
                Location corner2 = new Location(world, -35, 88, -2);
                return new Location[] {corner1, corner2};
            }
            return null;
        }

        // Get the cornerOne coordinates
        double x1 = config.getDouble(path + ".cornerOne.x");
        double y1 = config.getDouble(path + ".cornerOne.y");
        double z1 = config.getDouble(path + ".cornerOne.z");
        Location corner1 = new Location(world, x1, y1, z1);

        // Get the cornerTwo coordinates
        double x2 = config.getDouble(path + ".cornerTwo.x");
        double y2 = config.getDouble(path + ".cornerTwo.y");
        double z2 = config.getDouble(path + ".cornerTwo.z");
        Location corner2 = new Location(world, x2, y2, z2);

        return new Location[] {corner1, corner2};
    }

    /**
     * Sets a location in the configuration.
     *
     * @param path The configuration path
     * @param location The location
     */
    public void setLocation(String path, Location location) {
        if (location == null) {
            config.set(path, null);
            return;
        }

        config.set(path + ".x", location.getX());
        config.set(path + ".y", location.getY());
        config.set(path + ".z", location.getZ());
        config.set(path + ".yaw", location.getYaw());
        config.set(path + ".pitch", location.getPitch());
    }

    /**
     * Sets a region in the configuration.
     *
     * @param path The configuration path
     * @param corner1 The first corner
     * @param corner2 The second corner
     */
    public void setRegion(String path, Location corner1, Location corner2) {
        setLocation(path + ".cornerOne", corner1);
        setLocation(path + ".cornerTwo", corner2);
    }

    /**
     * Saves the map configuration.
     *
     * @return True if saved successfully
     */
    public boolean save() {
        try {
            config.save(configFile);
            return true;
        } catch (IOException e) {
            Bukkit.getLogger().log(Level.SEVERE, "Failed to save map configuration: " + name, e);
            return false;
        }
    }

    /**
     * Checks if respawn locations are protected from block placement.
     *
     * @return True if respawn locations are protected
     */
    public boolean isRespawnProtected() {
        return config.getBoolean("arena.protectRespawnLocation", true);
    }

    /**
     * Sets whether respawn locations are protected.
     *
     * @param protect True to protect respawn locations
     */
    public void setProtectRespawnLocation(boolean protect) {
        config.set("arena.protectRespawnLocation", protect);
    }

    /**
     * Gets the bridge Y level used for build height calculations.
     *
     * @return The bridge Y level
     */
    public int getBridgeYLevel() {
        return config.getInt("arena.bridgeYLevel", 93);
    }

    /**
     * Gets the allowed build height above the bridge level.
     *
     * @return The allowed build height
     */
    public int getAllowedBuildHeight() {
        return config.getInt("arena.allowedBuildHeight", 7);
    }

    /**
     * Creates a new map configuration file without filling in default positions.
     * This avoids showing regions as "complete" before they're actually set.
     *
     * @param mapFolder The maps folder
     * @param mapName The name of the map
     * @return The created BridgeMap, or null if creation failed
     */
    public static BridgeMap createEmpty(File mapFolder, String mapName) {
        File mapFile = new File(mapFolder, mapName + ".yml");

        if (mapFile.exists()) {
            Bukkit.getLogger().warning("Map already exists: " + mapName);
            return null;
        }

        YamlConfiguration config = new YamlConfiguration();

        // Set basic map info
        config.set("map-name", mapName);
        config.set("display-name", mapName);
        config.set("description", "A new bridge map");
        config.set("min-players", 2);
        config.set("max-players", 8);

        // Set default visibility
        config.set("visibility", "unpublished");

        // Set only basic arena settings WITHOUT coordinates
        config.set("arena.bridgeYLevel", 93);
        config.set("arena.allowedBuildHeight", 7);
        config.set("arena.maxBuildHeight", 100);
        config.set("arena.protectRespawnLocation", true);

        // Set default cage template setting
        config.set("cage_template.mode", "any");

        try {
            config.save(mapFile);
            return new BridgeMap(mapName, mapFile);
        } catch (IOException e) {
            Bukkit.getLogger().log(Level.SEVERE, "Failed to create map configuration: " + mapName, e);
            return null;
        }
    }

    /**
     * Custom cage functionality
     */

    /**
     * Gets the cage template mode.
     *
     * @return The cage template mode (any, specific, whitelist)
     */
    public String getCageTemplateMode() {
        return config.getString("cage_template.mode", "any");
    }

    /**
     * Sets the cage template mode.
     *
     * @param mode The mode to set (any, specific, whitelist)
     */
    public void setCageTemplateMode(String mode) {
        config.set("cage_template.mode", mode);
    }

    /**
     * Gets the allowed cage templates.
     *
     * @return List of allowed template names
     */
    public List<String> getAllowedCageTemplates() {
        return config.getStringList("cage_template.allowed");
    }

    /**
     * Adds a template to the allowed list.
     *
     * @param templateName The template to add
     */
    public void addAllowedCageTemplate(String templateName) {
        List<String> allowed = getAllowedCageTemplates();
        if (!allowed.contains(templateName)) {
            allowed.add(templateName);
            config.set("cage_template.allowed", allowed);
        }
    }

    /**
     * Removes a template from the allowed list.
     *
     * @param templateName The template to remove
     * @return true if the template was removed
     */
    public boolean removeAllowedCageTemplate(String templateName) {
        List<String> allowed = getAllowedCageTemplates();
        boolean removed = allowed.remove(templateName);
        if (removed) {
            config.set("cage_template.allowed", allowed);
        }
        return removed;
    }

    /**
     * Clears all allowed templates.
     */
    public void clearAllowedCageTemplates() {
        config.set("cage_template.allowed", new ArrayList<String>());
    }

    /**
     * Sets a specific template as the required template.
     * Also changes the mode to "specific".
     *
     * @param templateName The template to set as required
     */
    public void setSpecificCageTemplate(String templateName) {
        List<String> templates = new ArrayList<>();
        templates.add(templateName);
        config.set("cage_template.allowed", templates);
        config.set("cage_template.mode", "specific");
    }
}