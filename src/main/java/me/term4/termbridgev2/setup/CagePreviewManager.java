package me.term4.termbridgev2.setup;

import org.bukkit.Bukkit;
import static me.term4.termbridgev2.utils.LogUtil.*;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import me.term4.termbridgev2.slime.WorldManager;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages cage template preview functionality.
 * Improved to use SlimeWorldManager and player inventory for controls.
 */
public class CagePreviewManager {

    private static final String PREVIEW_WORLD_NAME = "bridge_template_preview";

    private final JavaPlugin plugin;
    private final CageTemplateManager cageTemplateManager;
    private final WorldManager worldManager;

    // Store player's original location for return teleport
    private final Map<UUID, Location> originalLocations = new HashMap<>();

    // Store which template each player is previewing
    private final Map<UUID, String> activePreviewTemplates = new HashMap<>();

    // Store the IDs of active cage placements
    private final Map<UUID, String> activeCageIds = new HashMap<>();

    // Track current team color for preview
    private final Map<UUID, Boolean> currentTeamBlue = new HashMap<>();

    // Track if the preview world has been initialized
    private boolean worldInitialized = false;
    private World previewWorld = null;

    public CagePreviewManager(JavaPlugin plugin, CageTemplateManager cageTemplateManager) {
        this.plugin = plugin;
        this.cageTemplateManager = cageTemplateManager;
        this.worldManager = WorldManager.getInstance();
    }

    /**
     * Initializes the preview world using SlimeWorldManager.
     */
    public void initializePreviewWorld() {
        // Check if world already exists
        previewWorld = Bukkit.getWorld(PREVIEW_WORLD_NAME);

        if (previewWorld == null) {
            info("Creating cage preview world...");

            // Create a preview SlimeWorld
            try {
                boolean success = worldManager.createTemplateWorld(PREVIEW_WORLD_NAME, null);
                if (success) {
                    previewWorld = Bukkit.getWorld(PREVIEW_WORLD_NAME);
                } else {
                    warn("Failed to create preview world");
                    return;
                }
            } catch (Exception e) {
                error("Error creating preview world: " + e.getMessage());
                e.printStackTrace();
                return;
            }

            // Configure world settings
            if (previewWorld != null) {
                previewWorld.setGameRuleValue("doDaylightCycle", "false");
                previewWorld.setGameRuleValue("doWeatherCycle", "false");
                previewWorld.setGameRuleValue("doMobSpawning", "false");
                previewWorld.setTime(6000); // Midday

                // Create a platform of glass for better visibility
                for (int x = -5; x <= 5; x++) {
                    for (int z = -5; z <= 5; z++) {
                        previewWorld.getBlockAt(x, 99, z).setType(Material.STAINED_GLASS);
                    }
                }
            }
        }

        worldInitialized = true;
    }

    /**
     * Starts a preview session for a player.
     *
     * @param player The player
     * @param templateName The name of the cage template to preview
     * @return true if preview started successfully
     */
    public boolean startPreview(Player player, String templateName) {
        UUID playerId = player.getUniqueId();

        // Ensure the world is initialized
        if (!worldInitialized) {
            initializePreviewWorld();
        }

        if (previewWorld == null) {
            player.sendMessage(ChatColor.RED + "Failed to create preview world!");
            return false;
        }

        // Store the player's current location
        originalLocations.put(playerId, player.getLocation().clone());

        // Set default to red team preview
        currentTeamBlue.put(playerId, false);

        // Teleport player to preview world
        Location previewLocation = new Location(previewWorld, 0, 100, 0);
        player.teleport(previewLocation);

        // Set to creative mode for better viewing
        player.setGameMode(GameMode.CREATIVE);
        player.setAllowFlight(true);
        player.setFlying(true);

        // Give the player preview control items
        givePreviewControls(player);

        // Place the cage template
        String cageId = UUID.randomUUID().toString();
        boolean success = cageTemplateManager.placeCage(
                templateName,
                previewLocation,
                ChatColor.RED, // Default to red for preview
                false, // Use red version for preview
                cageId
        );

        if (success) {
            // Store the active preview info
            activePreviewTemplates.put(playerId, templateName);
            activeCageIds.put(playerId, cageId);

            // Give feedback
            player.sendMessage(ChatColor.GREEN + "Previewing cage template '" + templateName + "'");
            player.sendMessage(ChatColor.YELLOW + "Use items in your hotbar to control the preview");

            return true;
        } else {
            // Cleanup on failure
            player.teleport(originalLocations.get(playerId));
            originalLocations.remove(playerId);
            player.sendMessage(ChatColor.RED + "Failed to preview cage template '" + templateName + "'");
            return false;
        }
    }

    /**
     * Gives preview control items to player.
     *
     * @param player The player
     */
    private void givePreviewControls(Player player) {
        // Clear inventory first
        player.getInventory().clear();

        // Red team button (slot 0)
        ItemStack redItem = new ItemStack(Material.WOOL, 1, (short)14); // Red wool
        ItemMeta redMeta = redItem.getItemMeta();
        redMeta.setDisplayName(ChatColor.RED + "Red Team View");
        redMeta.setLore(Arrays.asList(ChatColor.GRAY + "Click to view as red team"));
        redItem.setItemMeta(redMeta);
        player.getInventory().setItem(0, redItem);

        // Blue team button (slot 1)
        ItemStack blueItem = new ItemStack(Material.WOOL, 1, (short)11); // Blue wool
        ItemMeta blueMeta = blueItem.getItemMeta();
        blueMeta.setDisplayName(ChatColor.BLUE + "Blue Team View");
        blueMeta.setLore(Arrays.asList(ChatColor.GRAY + "Click to view as blue team"));
        blueItem.setItemMeta(blueMeta);
        player.getInventory().setItem(1, blueItem);

        // Exit button (slot 8)
        ItemStack exitItem = new ItemStack(Material.BARRIER);
        ItemMeta exitMeta = exitItem.getItemMeta();
        exitMeta.setDisplayName(ChatColor.RED + "Exit Preview");
        exitMeta.setLore(Arrays.asList(ChatColor.GRAY + "Click to exit the preview"));
        exitItem.setItemMeta(exitMeta);
        player.getInventory().setItem(8, exitItem);

        // Update inventory
        player.updateInventory();
    }

    /**
     * Ends a preview session for a player.
     *
     * @param player The player
     */
    public void endPreview(Player player) {
        UUID playerId = player.getUniqueId();

        // Check if player is in preview mode
        if (!activePreviewTemplates.containsKey(playerId)) {
            return;
        }

        // Get the cage ID and template name
        String cageId = activeCageIds.get(playerId);
        String templateName = activePreviewTemplates.get(playerId);

        // Remove the cage
        if (cageId != null && templateName != null) {
            Location cageLocation = new Location(previewWorld, 0, 100, 0);
            cageTemplateManager.removeCage(templateName, cageLocation, cageId);
        }

        // Close inventory and restore original inventory
        player.getInventory().clear();

        // Teleport back to original location
        Location originalLocation = originalLocations.get(playerId);
        if (originalLocation != null) {
            player.teleport(originalLocation);
        }

        // Reset gamemode if it was changed
        if (player.getGameMode() == GameMode.CREATIVE) {
            player.setGameMode(GameMode.SURVIVAL);
        }

        // Clean up stored data
        originalLocations.remove(playerId);
        activePreviewTemplates.remove(playerId);
        activeCageIds.remove(playerId);
        currentTeamBlue.remove(playerId);

        player.sendMessage(ChatColor.GREEN + "Exited cage preview mode");
    }

    /**
     * Changes the team color for a player's active preview.
     *
     * @param player The player
     * @param isBlueTeam Whether to show the blue team version
     */
    public void changePreviewColor(Player player, boolean isBlueTeam) {
        UUID playerId = player.getUniqueId();

        // Check if player is in preview mode
        if (!activePreviewTemplates.containsKey(playerId)) {
            return;
        }

        // If already showing this team color, do nothing
        if (currentTeamBlue.containsKey(playerId) && currentTeamBlue.get(playerId) == isBlueTeam) {
            return;
        }

        // Update current team tracking
        currentTeamBlue.put(playerId, isBlueTeam);

        // Get the template name
        String templateName = activePreviewTemplates.get(playerId);

        // Get the old cage ID
        String oldCageId = activeCageIds.get(playerId);

        // Remove the old cage
        if (oldCageId != null) {
            Location cageLocation = new Location(previewWorld, 0, 100, 0);
            cageTemplateManager.removeCage(templateName, cageLocation, oldCageId);
        }

        // Place the new cage with the selected team color
        String newCageId = UUID.randomUUID().toString();
        ChatColor teamColor = isBlueTeam ? ChatColor.BLUE : ChatColor.RED;

        Location cageLocation = new Location(previewWorld, 0, 100, 0);
        boolean success = cageTemplateManager.placeCage(
                templateName,
                cageLocation,
                teamColor,
                isBlueTeam,
                newCageId
        );

        if (success) {
            // Update the stored cage ID
            activeCageIds.put(playerId, newCageId);

            // Notify the player
            player.sendMessage(ChatColor.GREEN + "Showing " +
                    (isBlueTeam ? ChatColor.BLUE + "Blue" : ChatColor.RED + "Red") +
                    ChatColor.GREEN + " team version");
        } else {
            player.sendMessage(ChatColor.RED + "Failed to change team color");
        }
    }

    /**
     * Checks if a player is currently in preview mode.
     *
     * @param playerId The player's UUID
     * @return true if the player is in preview mode
     */
    public boolean isInPreviewMode(UUID playerId) {
        return activePreviewTemplates.containsKey(playerId);
    }

    /**
     * Gets the name of the template the player is previewing.
     *
     * @param playerId The player's UUID
     * @return The template name, or null if not in preview mode
     */
    public String getPreviewingTemplate(UUID playerId) {
        return activePreviewTemplates.get(playerId);
    }
}