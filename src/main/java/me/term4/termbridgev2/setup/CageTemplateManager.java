package me.term4.termbridgev2.setup;

import org.bukkit.ChatColor;
import static me.term4.termbridgev2.utils.LogUtil.*;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages cage templates for bridge maps.
 * Handles saving, loading, and applying cage templates to maps.
 * Enhanced to support cage flipping and original block restoration.
 */
public class CageTemplateManager {

    private final JavaPlugin plugin;
    private final File templateFolder;
    private final Map<String, CageTemplate> loadedTemplates = new HashMap<>();

    // Track active cage placements for cleanup
    private final Map<String, CagePlacement> activePlacements = new HashMap<>();

    /**
     * Creates a new CageTemplateManager.
     *
     * @param plugin The plugin instance
     */
    public CageTemplateManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.templateFolder = new File(plugin.getDataFolder(), "CageTemplates");

        if (!templateFolder.exists()) {
            templateFolder.mkdirs();
        }

        // Load default templates if none exist
        createDefaultTemplate();

        // Load all templates
        loadTemplates();
    }

    /**
     * Loads all cage templates from the templates folder.
     */
    public void loadTemplates() {
        loadedTemplates.clear();

        File[] files = templateFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null || files.length == 0) {
            warn("No cage templates found.");
            return;
        }

        for (File file : files) {
            try {
                YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
                String templateName = file.getName().replace(".yml", "");

                // Create template from file
                CageTemplate template = CageTemplate.loadFromConfig(config);
                if (template != null) {
                    loadedTemplates.put(templateName, template);
                    info("Loaded cage template: " + templateName);
                }
            } catch (Exception e) {
                warn("Failed to load cage template from " + file.getName() + ": " + e.getMessage());
            }
        }

        info("Loaded " + loadedTemplates.size() + " cage templates.");
    }

    /**
     * Creates a default cage template if none exists.
     */
    private void createDefaultTemplate() {
        File defaultFile = new File(templateFolder, "default.yml");
        if (defaultFile.exists()) {
            return;
        }

        YamlConfiguration config = new YamlConfiguration();

        // Simple default cage (3x3x3 box)
        Map<RelativePosition, CageTemplate.BlockData> blocks = new HashMap<>();

        // Floor
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                blocks.put(new RelativePosition(x, 0, z), new CageTemplate.BlockData(Material.BEDROCK, (byte) 0));
            }
        }

        // Walls and ceiling - using team colored blocks for demonstration
        for (int x = -1; x <= 1; x++) {
            for (int y = 1; y <= 3; y++) {
                for (int z = -1; z <= 1; z++) {
                    // Skip the interior blocks
                    if (x == 0 && z == 0 && y < 3) {
                        continue;
                    }

                    // Use red blocks in some places to demonstrate team coloring
                    if (x == 1 && y == 2) {
                        // Red wool (will be flipped for blue team)
                        blocks.put(new RelativePosition(x, y, z), new CageTemplate.BlockData(Material.WOOL, (byte) 14));
                    } else if (x == -1 && y == 2) {
                        // Blue wool
                        blocks.put(new RelativePosition(x, y, z), new CageTemplate.BlockData(Material.WOOL, (byte) 11));
                    } else {
                        // Regular glass for other parts
                        blocks.put(new RelativePosition(x, y, z), new CageTemplate.BlockData(Material.GLASS, (byte) 0));
                    }
                }
            }
        }

        // Save blocks to config
        ConfigurationSection blocksSection = config.createSection("blocks");
        for (Map.Entry<RelativePosition, CageTemplate.BlockData> entry : blocks.entrySet()) {
            RelativePosition pos = entry.getKey();
            CageTemplate.BlockData blockData = entry.getValue();

            String key = pos.getX() + "," + pos.getY() + "," + pos.getZ();
            ConfigurationSection block = blocksSection.createSection(key);
            block.set("material", blockData.getMaterial().name());
            block.set("data", blockData.getData());
        }

        // Add metadata
        config.set("name", "Default Cage");
        config.set("description", "A simple 3x3x3 cage with glass walls and team-colored accents");
        config.set("public", true);
        config.set("team_coloring", true);

        try {
            config.save(defaultFile);
            info("Created default cage template.");
        } catch (IOException e) {
            error("Failed to create default cage template: " + e.getMessage());
        }
    }

    /**
     * Saves a cage template from a region in the world with additional options.
     *
     * @param name The template name
     * @param description A description for the template
     * @param min The minimum corner of the region
     * @param max The maximum corner of the region
     * @param center The center reference point (where player spawns)
     * @param isPublic Whether the template is public for all players to use
     * @param useTeamColoring Whether the template should change colors based on team
     * @return true if successfully saved
     */
    public boolean saveTemplate(String name, String description, Location min, Location max, Location center,
                                float playerYaw, boolean isPublic, boolean useTeamColoring) {
        if (min == null || max == null || center == null || !min.getWorld().equals(max.getWorld())) {
            return false;
        }

        World world = min.getWorld();

        // Gather blocks (same as before)
        Map<RelativePosition, CageTemplate.BlockData> blocks = new HashMap<>();

        int minX = Math.min(min.getBlockX(), max.getBlockX());
        int minY = Math.min(min.getBlockY(), max.getBlockY());
        int minZ = Math.min(min.getBlockZ(), max.getBlockZ());

        int maxX = Math.max(min.getBlockX(), max.getBlockX());
        int maxY = Math.max(min.getBlockY(), max.getBlockY());
        int maxZ = Math.max(min.getBlockZ(), max.getBlockZ());

        int centerX = center.getBlockX();
        int centerY = center.getBlockY();
        int centerZ = center.getBlockZ();

        // Store blocks relative to center
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    Block block = world.getBlockAt(x, y, z);

                    // Skip air blocks
                    if (block.getType() == Material.AIR) {
                        continue;
                    }

                    // Calculate relative position
                    int relX = x - centerX;
                    int relY = y - centerY;
                    int relZ = z - centerZ;

                    RelativePosition pos = new RelativePosition(relX, relY, relZ);
                    CageTemplate.BlockData blockData = new CageTemplate.BlockData(block.getType(), block.getData());

                    blocks.put(pos, blockData);
                }
            }
        }

        // Create template with player yaw
        CageTemplate template = new CageTemplate(name, description, blocks, playerYaw);

        // Save to file
        File templateFile = new File(templateFolder, name.toLowerCase() + ".yml");
        YamlConfiguration config = new YamlConfiguration();

        // Save metadata including player yaw
        config.set("name", name);
        config.set("description", description);
        config.set("player_yaw", playerYaw); // NEW: Store the player's facing direction
        config.set("public", isPublic);
        config.set("team_coloring", useTeamColoring);

        // Save blocks (same as before)
        ConfigurationSection blocksSection = config.createSection("blocks");
        for (Map.Entry<RelativePosition, CageTemplate.BlockData> entry : blocks.entrySet()) {
            RelativePosition pos = entry.getKey();
            CageTemplate.BlockData blockData = entry.getValue();

            String key = pos.getX() + "," + pos.getY() + "," + pos.getZ();
            ConfigurationSection block = blocksSection.createSection(key);
            block.set("material", blockData.getMaterial().name());
            block.set("data", blockData.getData());
        }

        try {
            config.save(templateFile);
            // Add to loaded templates
            loadedTemplates.put(name.toLowerCase(), template);
            return true;
        } catch (IOException e) {
            error("Failed to save cage template: " + e.getMessage());
            return false;
        }
    }

    /**
     * Checks if a template is marked as public (available to all players).
     *
     * @param templateName The template name
     * @return true if the template is public
     */
    public boolean isTemplatePublic(String templateName) {
        File templateFile = new File(templateFolder, templateName.toLowerCase() + ".yml");
        if (!templateFile.exists()) {
            return false;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(templateFile);
        return config.getBoolean("public", false);
    }

    /**
     * Checks if a template uses team coloring.
     *
     * @param templateName The template name
     * @return true if the template uses team coloring
     */
    public boolean usesTeamColoring(String templateName) {
        File templateFile = new File(templateFolder, templateName.toLowerCase() + ".yml");
        if (!templateFile.exists()) {
            return false;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(templateFile);
        return config.getBoolean("team_coloring", true);
    }

    /**
     * Sets a template's public status.
     *
     * @param templateName The template name
     * @param isPublic Whether the template should be public
     * @return true if successful
     */
    public boolean setTemplatePublic(String templateName, boolean isPublic) {
        File templateFile = new File(templateFolder, templateName.toLowerCase() + ".yml");
        if (!templateFile.exists()) {
            return false;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(templateFile);
        config.set("public", isPublic);

        try {
            config.save(templateFile);
            return true;
        } catch (IOException e) {
            error("Failed to update template: " + e.getMessage());
            return false;
        }
    }

    /**
     * Sets a template's team coloring status.
     *
     * @param templateName The template name
     * @param useTeamColoring Whether the template should use team coloring
     * @return true if successful
     */
    public boolean setTemplateTeamColoring(String templateName, boolean useTeamColoring) {
        File templateFile = new File(templateFolder, templateName.toLowerCase() + ".yml");
        if (!templateFile.exists()) {
            return false;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(templateFile);
        config.set("team_coloring", useTeamColoring);

        try {
            config.save(templateFile);
            return true;
        } catch (IOException e) {
            error("Failed to update template: " + e.getMessage());
            return false;
        }
    }

    /**
     * Gets a list of all available template names.
     *
     * @return Array of template names
     */
    public String[] getTemplateNames() {
        return loadedTemplates.keySet().toArray(new String[0]);
    }

    /**
     * Gets a cage template by name.
     *
     * @param name The template name
     * @return The template or null if not found
     */
    public CageTemplate getTemplate(String name) {
        return loadedTemplates.get(name.toLowerCase());
    }

    /**
     * Gets template information.
     *
     * @param templateName The template name
     * @return Map containing template information
     */
    public Map<String, Object> getTemplateInfo(String templateName) {
        Map<String, Object> info = new HashMap<>();

        File templateFile = new File(templateFolder, templateName.toLowerCase() + ".yml");
        if (!templateFile.exists()) {
            return info;
        }

        YamlConfiguration config = YamlConfiguration.loadConfiguration(templateFile);
        info.put("name", config.getString("name", templateName));
        info.put("description", config.getString("description", "No description"));
        info.put("public", config.getBoolean("public", false));
        info.put("team_coloring", config.getBoolean("team_coloring", true));

        return info;
    }

    /**
     * Represents a cage placement in the world.
     */
    private static class CagePlacement {
        private final String templateName;
        private final Location center;
        private final boolean isBlueTeam;
        private final String uniqueId;

        public CagePlacement(String templateName, Location center, boolean isBlueTeam, String uniqueId) {
            this.templateName = templateName;
            this.center = center;
            this.isBlueTeam = isBlueTeam;
            this.uniqueId = uniqueId;
        }
    }

    /**
     * Places a cage template in the world.
     *
     * @param templateName The template name
     * @param center The center location to place at
     * @param teamColor The team color (for colored blocks)
     * @param isBlueTeam Whether this is for the blue team (used for flipping)
     * @param placementId The unique identifier for this placement (if null, one will be generated)
     * @return true if successful
     */
    public boolean placeCage(String templateName, Location center, ChatColor teamColor, boolean isBlueTeam, String placementId) {
        CageTemplate template = getTemplate(templateName);
        if (template == null || center == null) {
            // Fall back to default template if not found
            template = getTemplate("default");
            if (template == null) {
                return false;
            }
        }

        // Generate a unique ID for this placement if not provided
        String uniqueId = placementId != null ? placementId : UUID.randomUUID().toString();

        // Check if team coloring should be applied
        boolean useTeamColoring = usesTeamColoring(templateName);

        // Place the cage
        boolean success = template.place(center, teamColor, isBlueTeam, uniqueId, useTeamColoring);

        if (success) {
            // Track this placement
            activePlacements.put(uniqueId, new CagePlacement(templateName, center, isBlueTeam, uniqueId));
        }

        return success;
    }

    /**
     * Removes a cage from the world.
     *
     * @param templateName The template name
     * @param center The center location where the cage was placed
     * @param placementId The unique ID for this placement if known, or null to auto-detect
     * @return true if successful
     */
    public boolean removeCage(String templateName, Location center, String placementId) {
        // If placementId is provided, use it directly
        if (placementId != null && activePlacements.containsKey(placementId)) {
            CagePlacement placement = activePlacements.get(placementId);
            CageTemplate template = getTemplate(placement.templateName);

            if (template == null) {
                template = getTemplate("default");
                if (template == null) {
                    return false;
                }
            }

            boolean success = template.removeCage(placement.center, placementId);
            if (success) {
                activePlacements.remove(placementId);
            }
            return success;
        }

        // Otherwise, try to find a placement at this location
        for (Map.Entry<String, CagePlacement> entry : activePlacements.entrySet()) {
            CagePlacement placement = entry.getValue();

            // Check if this placement is for the same template and location
            if (placement.templateName.equals(templateName) &&
                    placement.center.getWorld().equals(center.getWorld()) &&
                    placement.center.getBlockX() == center.getBlockX() &&
                    placement.center.getBlockY() == center.getBlockY() &&
                    placement.center.getBlockZ() == center.getBlockZ()) {

                // Found a match, remove it
                String id = entry.getKey();
                CageTemplate template = getTemplate(placement.templateName);

                if (template == null) {
                    template = getTemplate("default");
                    if (template == null) {
                        return false;
                    }
                }

                boolean success = template.removeCage(placement.center, id);
                if (success) {
                    activePlacements.remove(id);
                }
                return success;
            }
        }

        // No matching placement found, just try to remove by template
        CageTemplate template = getTemplate(templateName);
        if (template == null) {
            template = getTemplate("default");
            if (template == null) {
                return false;
            }
        }

        // Find a placement at the same location to determine if it's a blue team cage
        boolean isBlueTeam = false;
        for (CagePlacement placement : activePlacements.values()) {
            if (placement.center.equals(center)) {
                isBlueTeam = placement.isBlueTeam;
                break;
            }
        }

        // Just clear the space when we don't have a record of the original blocks
        return template.clearSpace(center, isBlueTeam);
    }

    /**
     * Deletes a cage template.
     *
     * @param name The template name
     * @return true if successful
     */
    public boolean deleteTemplate(String name) {
        // Don't allow deleting the default template
        if (name.equalsIgnoreCase("default")) {
            return false;
        }

        File templateFile = new File(templateFolder, name.toLowerCase() + ".yml");
        if (!templateFile.exists()) {
            return false;
        }

        boolean deleted = templateFile.delete();
        if (deleted) {
            loadedTemplates.remove(name.toLowerCase());
        }

        return deleted;
    }
}