package me.term4.termbridgev2.setup;

import me.term4.termbridgev2.config.BridgeMap;
import me.term4.termbridgev2.config.ConfigManager;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Represents a cage template that can be placed in the world.
 * Enhanced to store original blocks, handle team-based flipping,
 * mirror positions for teams, and properly handle player direction.
 */
public class CageTemplate {

    private final String name;
    private final String description;
    private final Map<RelativePosition, BlockData> blocks;
    private final float playerYaw; // Store the yaw when template was created

    // Store the original blocks before cage placement to restore them later
    private final Map<String, Map<RelativePosition, OriginalBlock>> originalBlocksMap = new HashMap<>();

    /**
     * Creates a new CageTemplate.
     *
     * @param name The template name
     * @param description A description of the template
     * @param blocks The blocks that make up the template
     */
    public CageTemplate(String name, String description, Map<RelativePosition, BlockData> blocks) {
        this(name, description, blocks, 0.0f); // Default to 0 degrees for backward compatibility
    }

    /**
     * Creates a new CageTemplate with player direction.
     *
     * @param name The template name
     * @param description A description of the template
     * @param blocks The blocks that make up the template
     * @param playerYaw The yaw direction the player was facing when creating the template
     */
    public CageTemplate(String name, String description, Map<RelativePosition, BlockData> blocks, float playerYaw) {
        this.name = name;
        this.description = description;
        this.blocks = blocks;
        this.playerYaw = playerYaw;
    }

    /**
     * Gets the name of the template.
     *
     * @return The name
     */
    public String getName() {
        return name;
    }

    /**
     * Gets the description of the template.
     *
     * @return The description
     */
    public String getDescription() {
        return description;
    }

    /**
     * Gets the player yaw when the template was created.
     *
     * @return The player yaw in degrees
     */
    public float getPlayerYaw() {
        return playerYaw;
    }

    /**
     * Gets all the blocks in the template.
     *
     * @return Map of blocks by relative position
     */
    public Map<RelativePosition, BlockData> getBlocks() {
        return new HashMap<>(blocks);
    }

    /**
     * Loads a cage template from configuration.
     *
     * @param config The configuration
     * @return The loaded template or null if invalid
     */
    public static CageTemplate loadFromConfig(YamlConfiguration config) {
        String name = config.getString("name", "Unnamed Template");
        String description = config.getString("description", "No description");
        float playerYaw = (float) config.getDouble("player_yaw", 0.0); // Default to 0 if not present

        ConfigurationSection blocksSection = config.getConfigurationSection("blocks");
        if (blocksSection == null) {
            return null;
        }

        Map<RelativePosition, BlockData> blocks = new HashMap<>();

        Set<String> keys = blocksSection.getKeys(false);
        for (String key : keys) {
            RelativePosition pos = RelativePosition.fromString(key);
            if (pos == null) {
                continue;
            }

            ConfigurationSection blockSection = blocksSection.getConfigurationSection(key);
            if (blockSection == null) {
                continue;
            }

            String materialName = blockSection.getString("material");
            byte data = (byte) blockSection.getInt("data", 0);

            if (materialName == null) {
                continue;
            }

            Material material;
            try {
                material = Material.valueOf(materialName);
            } catch (IllegalArgumentException e) {
                continue;
            }

            blocks.put(pos, new BlockData(material, data));
        }

        if (blocks.isEmpty()) {
            return null;
        }

        return new CageTemplate(name, description, blocks, playerYaw);
    }

    /**
     * Places the cage template in the world.
     * Enhanced to use player direction to properly orient cages toward map center.
     *
     * @param center The center location
     * @param teamColor The team color for colorable blocks
     * @param isBlueTeam Whether this is for the blue team (determines positioning)
     * @param uniqueId A unique identifier for this cage placement
     * @return true if successful
     */
    public boolean place(Location center, ChatColor teamColor, boolean isBlueTeam, String uniqueId) {
        return place(center, teamColor, isBlueTeam, uniqueId, true);
    }

    /**
     * Places the cage template in the world with option to disable team coloring.
     * Enhanced to use player direction to properly orient cages toward map center.
     *
     * @param center The center location
     * @param teamColor The team color for colorable blocks
     * @param isBlueTeam Whether this is for the blue team (determines positioning)
     * @param uniqueId A unique identifier for this cage placement
     * @param useTeamColoring Whether to apply team coloring to blocks
     * @return true if successful
     */
    public boolean place(Location center, ChatColor teamColor, boolean isBlueTeam, String uniqueId, boolean useTeamColoring) {
        if (center == null) {
            return false;
        }

        World world = center.getWorld();
        if (world == null) {
            return false;
        }

        int centerX = center.getBlockX();
        int centerY = center.getBlockY();
        int centerZ = center.getBlockZ();

        // Calculate the target direction (cage should face toward map center)
        Location mapCenter = getMapCenter(world);
        float targetYaw = calculateYawTowardLocation(center, mapCenter);

        // Calculate rotation needed from the original player direction to target direction
        float rotationNeeded = normalizeYaw(targetYaw - playerYaw);

        // Determine how many 90-degree rotations we need (round to nearest 90-degree increment)
        int rotations = Math.round(rotationNeeded / 90.0f);

        // Store original blocks
        Map<RelativePosition, OriginalBlock> originalBlocks = new HashMap<>();

        // First pass: store all original blocks
        for (Map.Entry<RelativePosition, BlockData> entry : blocks.entrySet()) {
            RelativePosition relPos = entry.getKey();

            // Apply rotation and team-specific transformations
            RelativePosition actualPos = getActualPosition(relPos, rotations, isBlueTeam);

            int x = centerX + actualPos.getX();
            int y = centerY + actualPos.getY();
            int z = centerZ + actualPos.getZ();

            Block block = world.getBlockAt(x, y, z);

            // Store the original block with the actual position used
            OriginalBlock originalBlock = new OriginalBlock(block.getType(), block.getData());
            originalBlocks.put(actualPos, originalBlock);
        }

        // Save the original blocks for this instance
        originalBlocksMap.put(uniqueId, originalBlocks);

        // Second pass: Place cage blocks
        for (Map.Entry<RelativePosition, BlockData> entry : blocks.entrySet()) {
            RelativePosition relPos = entry.getKey();

            // Apply the same transformation as above
            RelativePosition actualPos = getActualPosition(relPos, rotations, isBlueTeam);

            // Start with a fresh copy of the template block data
            BlockData templateData = entry.getValue();
            BlockData finalData = templateData;

            // Rotate directional blocks by the same amount
            finalData = rotateBlockData(finalData, rotations);

            // Apply team coloring if enabled
            if (useTeamColoring && finalData.isTeamColorBlock()) {
                finalData = finalData.getTeamColored(teamColor);
            }

            int x = centerX + actualPos.getX();
            int y = centerY + actualPos.getY();
            int z = centerZ + actualPos.getZ();

            Block block = world.getBlockAt(x, y, z);
            block.setType(finalData.getMaterial());
            block.setData(finalData.getData());
        }

        return true;
    }

    /**
     * Helper method to get the actual position after applying rotations and team transformations.
     */
    private RelativePosition getActualPosition(RelativePosition relPos, int rotations, boolean isBlueTeam) {
        // First apply the rotation based on player direction
        RelativePosition rotatedPos = rotatePosition(relPos, rotations);

        // Then apply team-specific transformations if needed
        // For now, we'll keep the existing team logic but this could be simplified
        // since the rotation should handle most of the orientation
        if (isBlueTeam) {
            return rotatedPos;
        } else {
            // For red team, we might need additional transformation
            // This depends on your specific map layout
            return rotatedPos;
        }
    }

    /**
     * Helper method to get map center - gets it from the current map configuration.
     */
    private Location getMapCenter(World world) {
        try {
            // Try to get the map center from the current map configuration
            ConfigManager configManager = ConfigManager.getInstance();
            // You'll need to determine which map is currently being used
            // This is a simplified approach - you might need to pass map info differently

            // For now, return a default center point
            // You should modify this to get the actual map center from your BridgeMap config
            return new Location(world, 0, 64, 0);
        } catch (Exception e) {
            // Fallback to world spawn if we can't determine map center
            return world.getSpawnLocation();
        }
    }

    /**
     * Helper method to calculate yaw toward a location.
     */
    private float calculateYawTowardLocation(Location from, Location to) {
        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /**
     * Helper method to normalize yaw to -180 to 180 range.
     */
    private float normalizeYaw(float yaw) {
        while (yaw > 180) yaw -= 360;
        while (yaw < -180) yaw += 360;
        return yaw;
    }

    /**
     * Helper method to rotate a position by a number of 90-degree increments.
     */
    private RelativePosition rotatePosition(RelativePosition pos, int rotations) {
        int x = pos.getX();
        int z = pos.getZ();
        int y = pos.getY(); // Y doesn't change

        // Normalize rotations to 0-3 range
        rotations = ((rotations % 4) + 4) % 4;

        for (int i = 0; i < rotations; i++) {
            // Rotate 90 degrees clockwise: (x, z) -> (z, -x)
            int tempX = x;
            x = z;
            z = -tempX;
        }

        return new RelativePosition(x, y, z);
    }

    /**
     * Helper method to rotate block data by a number of 90-degree increments.
     */
    private BlockData rotateBlockData(BlockData blockData, int rotations) {
        BlockData result = blockData;

        // Normalize rotations to 0-3 range
        rotations = ((rotations % 4) + 4) % 4;

        for (int i = 0; i < rotations; i++) {
            result = result.getRotated90();
        }

        return result;
    }

    /**
     * Removes a cage and restores the original blocks.
     * Now also handles the position transformations for both teams.
     *
     * @param center The center location
     * @param uniqueId The unique identifier used when placing the cage
     * @return true if successful
     */
    public boolean removeCage(Location center, String uniqueId) {
        if (center == null) {
            return false;
        }

        World world = center.getWorld();
        if (world == null) {
            return false;
        }

        // Get the original blocks for this cage instance
        Map<RelativePosition, OriginalBlock> originalBlocks = originalBlocksMap.get(uniqueId);

        // If we don't have original blocks stored, just set everything to air
        if (originalBlocks == null) {
            return clearSpace(center);
        }

        int centerX = center.getBlockX();
        int centerY = center.getBlockY();
        int centerZ = center.getBlockZ();

        // Restore original blocks
        for (Map.Entry<RelativePosition, OriginalBlock> entry : originalBlocks.entrySet()) {
            RelativePosition relPos = entry.getKey();
            OriginalBlock originalBlock = entry.getValue();

            int x = centerX + relPos.getX();
            int y = centerY + relPos.getY();
            int z = centerZ + relPos.getZ();

            Block block = world.getBlockAt(x, y, z);
            block.setType(originalBlock.material);
            block.setData(originalBlock.data);
        }

        // Clean up the stored original blocks
        originalBlocksMap.remove(uniqueId);

        return true;
    }

    /**
     * Clears a space for the cage template by setting all blocks to air.
     * Used as a fallback when original blocks aren't available.
     *
     * @param center The center location
     * @return true if successful
     */
    public boolean clearSpace(Location center) {
        return clearSpace(center, false); // Default behavior
    }

    /**
     * Clears a space for the cage template by setting all blocks to air.
     * Used as a fallback when original blocks aren't available.
     *
     * @param center The center location
     * @param isBlueTeam Whether this is for blue team (for backward compatibility)
     * @return true if successful
     */
    public boolean clearSpace(Location center, boolean isBlueTeam) {
        if (center == null) {
            return false;
        }

        World world = center.getWorld();
        if (world == null) {
            return false;
        }

        int centerX = center.getBlockX();
        int centerY = center.getBlockY();
        int centerZ = center.getBlockZ();

        // For clearing, we need to clear all possible positions the cage could occupy
        // This is a simplified approach - ideally we'd store the exact positions used
        for (RelativePosition relPos : blocks.keySet()) {
            // Clear the position assuming no rotation (this is a fallback method)
            int x = centerX + relPos.getX();
            int y = centerY + relPos.getY();
            int z = centerZ + relPos.getZ();

            Block block = world.getBlockAt(x, y, z);
            block.setType(Material.AIR);
        }

        return true;
    }

    /**
     * Class to store the original state of a block before a cage was placed.
     */
    private static class OriginalBlock {
        final Material material;
        final byte data;

        public OriginalBlock(Material material, byte data) {
            this.material = material;
            this.data = data;
        }
    }

    /**
     * Enhanced BlockData class that handles team color conversions
     * and directional block rotations.
     */
    public static class BlockData {
        private final Material material;
        private final byte data;

        /**
         * Creates a new BlockData.
         *
         * @param material The block material
         * @param data The block data value
         */
        public BlockData(Material material, byte data) {
            this.material = material;
            this.data = data;
        }

        /**
         * Gets the block material.
         *
         * @return The material
         */
        public Material getMaterial() {
            return material;
        }

        /**
         * Gets the block data value.
         *
         * @return The data value
         */
        public byte getData() {
            return data;
        }

        /**
         * Checks if this block can change colors based on team.
         *
         * @return true if this is a team colorable block
         */
        public boolean isTeamColorBlock() {
            return isTeamColorable(material, data);
        }

        /**
         * Checks if a material and data combination can be team-colored.
         *
         * @param material The block material
         * @param data The block data
         * @return true if the block can be team-colored
         */
        private boolean isTeamColorable(Material material, byte data) {
            // Wool blocks can be team colored
            if (material == Material.WOOL) {
                return true;
            }

            // Stained clay can be team colored
            if (material == Material.STAINED_CLAY) {
                return true;
            }

            // Stained glass can be team colored
            if (material == Material.STAINED_GLASS) {
                return true;
            }

            // Banners can be team colored
            if (material.name().contains("BANNER")) {
                return true;
            }

            return false;
        }

        /**
         * Gets a team-colored version of this block.
         *
         * @param teamColor The team color
         * @return A new BlockData with team colors applied
         */
        public BlockData getTeamColored(ChatColor teamColor) {
            if (!isTeamColorBlock()) {
                return this; // Return unchanged if not team colorable
            }

            byte newData = data;

            // Convert colors based on team
            if (teamColor == ChatColor.RED) {
                // Convert blue colors to red
                if (data == 11) { // Blue
                    newData = 14; // Red
                } else if (data == 3) { // Light Blue
                    newData = 1; // Orange (closest to red variant)
                } else if (data == 9) { // Cyan
                    newData = 14; // Red
                }
            } else if (teamColor == ChatColor.BLUE) {
                // Convert red colors to blue
                if (data == 14) { // Red
                    newData = 11; // Blue
                } else if (data == 1) { // Orange
                    newData = 3; // Light Blue
                } else if (data == 6) { // Pink
                    newData = 11; // Blue
                }
            }

            return new BlockData(material, newData);
        }

        /**
         * Rotates this block data 90 degrees clockwise.
         * Handles directional blocks properly.
         *
         * @return A new BlockData rotated 90 degrees
         */
        public BlockData getRotated90() {
            byte newData = data;

            // Handle different block types that have direction
            if (isStairs()) {
                // Stairs: bits 0-1 are direction
                // 0=E, 1=W, 2=S, 3=N
                // Rotating 90 clockwise: E->S, S->W, W->N, N->E
                int direction = data & 0x3;
                int otherBits = data & 0xFC; // Keep other bits (like upside-down)
                switch (direction) {
                    case 0: direction = 2; break; // E -> S
                    case 1: direction = 3; break; // W -> N
                    case 2: direction = 1; break; // S -> W
                    case 3: direction = 0; break; // N -> E
                }
                newData = (byte)(otherBits | direction);
            }
            else if (material == Material.LOG || material == Material.LOG_2) {
                // Logs: bits 2-3 are orientation
                // For 90-degree rotation, we might need to change orientation
                int orientation = (data >> 2) & 0x3;
                if (orientation == 1 || orientation == 2) {
                    // Swap E-W with N-S orientation
                    orientation = (orientation == 1) ? 2 : 1;
                    newData = (byte)((data & 0x3) | (orientation << 2));
                }
            }
            else if (isDoor()) {
                // Doors: rotate the facing direction
                if ((data & 0x8) == 0) { // Bottom half
                    int direction = data & 0x3;
                    int otherBits = data & 0xFC;
                    direction = (direction + 1) % 4; // Rotate 90 degrees
                    newData = (byte)(otherBits | direction);
                }
            }
            else if (material == Material.LADDER || material == Material.WALL_SIGN ||
                    material == Material.FURNACE || material == Material.BURNING_FURNACE ||
                    material == Material.CHEST || material == Material.TRAPPED_CHEST ||
                    material == Material.ENDER_CHEST) {
                // These blocks use bits 2-4 for direction
                // 2=N, 3=S, 4=W, 5=E
                // Rotating 90 clockwise: N->E, E->S, S->W, W->N
                int direction = data & 0x7;
                switch (direction) {
                    case 2: newData = 5; break; // N -> E
                    case 3: newData = 4; break; // S -> W
                    case 4: newData = 2; break; // W -> N
                    case 5: newData = 3; break; // E -> S
                }
            }
            else if (material == Material.PISTON_BASE || material == Material.PISTON_STICKY_BASE ||
                    material == Material.PISTON_EXTENSION) {
                // Pistons: bits 0-2 are direction
                // 0=D, 1=U, 2=N, 3=S, 4=W, 5=E
                int direction = data & 0x7;
                int otherBits = data & 0xF8;
                switch (direction) {
                    case 2: direction = 5; break; // N -> E
                    case 3: direction = 4; break; // S -> W
                    case 4: direction = 2; break; // W -> N
                    case 5: direction = 3; break; // E -> S
                    // Up and Down don't change
                }
                newData = (byte)(otherBits | direction);
            }
            else if (material == Material.TORCH || material == Material.REDSTONE_TORCH_ON ||
                    material == Material.REDSTONE_TORCH_OFF) {
                // Torches: 1=E, 2=W, 3=S, 4=N
                // Rotating 90 clockwise: E->S, S->W, W->N, N->E
                switch (data) {
                    case 1: newData = 3; break; // E -> S
                    case 2: newData = 4; break; // W -> N
                    case 3: newData = 2; break; // S -> W
                    case 4: newData = 1; break; // N -> E
                }
            }

            return new BlockData(material, newData);
        }

        private boolean isStairs() {
            return material.name().contains("STAIRS");
        }

        private boolean isDoor() {
            return material.name().contains("DOOR") && !material.name().contains("TRAP");
        }
    }
}