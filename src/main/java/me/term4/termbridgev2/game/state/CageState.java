package me.term4.termbridgev2.game.state;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.config.BridgeMap;
import me.term4.termbridgev2.game.ArrowRegenerationHandler;
import static me.term4.termbridgev2.utils.LogUtil.*;
import me.term4.termbridgev2.game.Game;
import me.term4.termbridgev2.game.GoldenAppleHandler;
import me.term4.termbridgev2.game.Team;
import me.term4.termbridgev2.setup.CageTemplateManager;
import me.term4.termbridgev2.config.CageSelectionConfig;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Effect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;

/**
 * State for when players are in cages at the start of a round.
 * UPDATED: Now only spawns ONE cage per team for better performance.
 */
public class CageState extends GameState implements Listener {
    // Timing constants - now loaded from config
    private int cageCountdownSeconds;
    private static final int STABILIZATION_DELAY_TICKS = 40; // 1-second stabilization delay

    // Game references and state
    private Game game;
    private TermBridgeV2 plugin;
    private BukkitRunnable countdownTask;
    private int secondsLeft;
    private boolean cagesOpened = false;

    // Track if this is the first CageState instance for game timer
    private static boolean isFirstCageState = true;

    // Scoring player information for post-score countdowns
    private String lastScorerName = null;
    private ChatColor lastScorerTeamColor = null;

    // For cage template system - NOW ONLY STORES TWO CAGES (one per team)
    private CageTemplateManager cageTemplateManager;
    private final Map<String, CageInfo> teamCages = new HashMap<>(); // "red" or "blue" -> CageInfo

    /**
     * Helper class to store cage information for a team
     */
    private static class CageInfo {
        final String cageId;
        final String templateName;
        final Location location;

        CageInfo(String cageId, String templateName, Location location) {
            this.cageId = cageId;
            this.templateName = templateName;
            this.location = location;
        }
    }

    /**
     * Creates a new CageState with no scoring information.
     * Used for the initial round.
     */
    public CageState() {
        this(null, null);
    }

    /**
     * Creates a new CageState with scoring information.
     * Used for rounds after a player scores.
     *
     * @param scorerName The name of the player who scored
     * @param teamColor The team color of the scorer
     */
    public CageState(String scorerName, ChatColor teamColor) {
        this.lastScorerName = scorerName;
        this.lastScorerTeamColor = teamColor;
    }

    @Override
    public void onStart(Game game) {
        this.game = game;
        this.plugin = TermBridgeV2.getInstance();

        // Load cage countdown from config
        this.cageCountdownSeconds = plugin.getConfig().getInt("gameplay.cage-countdown-seconds", 5);
        this.secondsLeft = cageCountdownSeconds;
        this.cagesOpened = false;
        this.cageTemplateManager = plugin.getCageTemplateManager();

        info("CageState started with " + cageCountdownSeconds + " second countdown");

        // Register events
        Bukkit.getPluginManager().registerEvents(this, plugin);

        // Create cages and teleport players - NEW METHOD
        createTeamCagesAndTeleport();

        // Give players their kits
        game.getRedTeam().giveKits();
        game.getBlueTeam().giveKits();

        // Set game modes and clear effects
        for (Player player : getPlayers()) {
            player.setGameMode(GameMode.SURVIVAL);
            player.setHealth(20.0);
            player.setFoodLevel(20);

            // Remove all potion effects
            for (PotionEffect effect : player.getActivePotionEffects()) {
                player.removePotionEffect(effect.getType());
            }
        }

        // Send initial message
        game.broadcast(ChatColor.YELLOW + "Get ready! Preparing round...");

        // Only apply stabilization delay to the first cage state
        if (isFirstCageState) {
            // Add a stabilization delay before starting the countdown
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                updateCountdownTitles();
                startCountdown();
            }, STABILIZATION_DELAY_TICKS);
        } else {
            // For subsequent rounds, start immediately without delay
            updateCountdownTitles();
            startCountdown();
        }
    }

    /**
     * NEW METHOD: Creates ONE cage per team and teleports all team members to it.
     * This replaces the old createCagesAndTeleport() method.
     */
    private void createTeamCagesAndTeleport() {
        World gameWorld = game.getGameWorld();
        BridgeMap mapConfig = game.getMapConfig();

        // Get team spawn locations
        Location redSpawn = mapConfig.getTeamOneCage(gameWorld);
        Location blueSpawn = mapConfig.getTeamTwoCage(gameWorld);

        // Calculate mid point for orientation
        Location midLocation = mapConfig.getMidLocation(gameWorld);
        if (midLocation == null) {
            midLocation = new Location(gameWorld, 0, 90, 0);
        }

        // Process RED team
        processTeamCage(
                game.getRedTeam(),
                "red",
                redSpawn,
                midLocation,
                ChatColor.RED,
                false
        );

        // Process BLUE team
        processTeamCage(
                game.getBlueTeam(),
                "blue",
                blueSpawn,
                midLocation,
                ChatColor.BLUE,
                true
        );
    }

    /**
     * Processes a single team: selects ONE cage, spawns it, and teleports all members.
     */
    private void processTeamCage(
            me.term4.termbridgev2.game.Team team,
            String teamKey,
            Location cageLocation,
            Location midLocation,
            ChatColor teamColor,
            boolean isBlueTeam) {

        if (cageLocation == null) {
            warn("No cage location for " + teamKey + " team!");
            return;
        }

        // Get all team members
        Set<UUID> teamPlayers = team.getPlayers();
        if (teamPlayers.isEmpty()) {
            info("No players on " + teamKey + " team");
            return;
        }

        // RANDOMLY select ONE player from the team to use their cage
        List<UUID> playerList = new ArrayList<>(teamPlayers);
        UUID selectedPlayerId = playerList.get(new Random().nextInt(playerList.size()));

        Player selectedPlayer = Bukkit.getPlayer(selectedPlayerId);
        String selectedPlayerName = selectedPlayer != null ? selectedPlayer.getName() : "Unknown";

        // Determine which template to use for this ONE cage
        String cageTemplate = determineCageTemplate(game.getMapConfig(), selectedPlayerId);

        info("Using " + selectedPlayerName + "'s cage (" + cageTemplate + ") for " + teamKey + " team");

        // Create ONE cage for the entire team
        String cageId = "game_" + game.getGameId() + "_" + teamKey;
        boolean success = cageTemplateManager.placeCage(
                cageTemplate,
                cageLocation,
                teamColor,
                isBlueTeam,
                cageId
        );

        if (success) {
            // Store cage info for removal later
            teamCages.put(teamKey, new CageInfo(cageId, cageTemplate, cageLocation));
        } else {
            warn("Failed to place " + teamKey + " team cage");
        }

        // Calculate adjusted spawn location for teleportation
        Location adjustedSpawn = getAdjustedSpawnLocation(cageLocation, midLocation, isBlueTeam);
        if (adjustedSpawn == null) {
            // Fallback
            adjustedSpawn = isBlueTeam ?
                    new Location(game.getGameWorld(), -29, 64, 0, 90, 0) :
                    new Location(game.getGameWorld(), 29, 64, 0, -90, 0);
        }

        // Teleport ALL team members to the SAME cage
        for (UUID playerId : teamPlayers) {
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.teleport(adjustedSpawn);
            }
        }
    }

    /**
     * Determines which cage template to use based on map configuration and player preference.
     * (Keeping your existing method as-is)
     */
    private String determineCageTemplate(BridgeMap mapConfig, UUID playerId) {
        // Check if the player has a preferred template
        String playerTemplate = CageSelectionConfig.getPlayerTemplate(playerId);

        // If player has a preference, check if it's allowed for this map
        if (playerTemplate != null && !playerTemplate.equals("default")) {
            String cageMode = mapConfig.getCageTemplateMode();
            List<String> allowedTemplates = mapConfig.getAllowedCageTemplates();

            if (cageMode.equalsIgnoreCase("any")) {
                return playerTemplate;
            }
            else if (cageMode.equalsIgnoreCase("specific") && !allowedTemplates.isEmpty()) {
                return allowedTemplates.get(0);
            }
            else if (cageMode.equalsIgnoreCase("whitelist") && !allowedTemplates.isEmpty()) {
                for (String allowed : allowedTemplates) {
                    if (allowed.equalsIgnoreCase(playerTemplate)) {
                        return playerTemplate;
                    }
                }
                return allowedTemplates.get(0);
            }
        }

        // No valid player preference, fall back to map settings
        String cageMode = mapConfig.getCageTemplateMode();
        List<String> allowedTemplates = mapConfig.getAllowedCageTemplates();

        if (cageMode.equalsIgnoreCase("specific") && !allowedTemplates.isEmpty()) {
            return allowedTemplates.get(0);
        }
        else if (cageMode.equalsIgnoreCase("whitelist") && !allowedTemplates.isEmpty()) {
            int index = new Random().nextInt(allowedTemplates.size());
            return allowedTemplates.get(index);
        }

        return "default";
    }

    /**
     * Adjusts a spawn location for proper player teleportation.
     * (Keeping your existing method)
     */
    private Location getAdjustedSpawnLocation(Location spawnLoc, Location midLoc, boolean isBlue) {
        if (spawnLoc == null) return null;

        Location adjusted = spawnLoc.clone();

        // Center the player on the block
        adjusted.setX(Math.floor(adjusted.getX()) + 0.5);
        adjusted.setZ(Math.floor(adjusted.getZ()) + 0.5);

        // Move player up slightly to prevent them from being in the floor
        adjusted.setY(Math.floor(adjusted.getY()) + 1.2);

        // Calculate the direction to the mid point
        double dx = midLoc.getX() - adjusted.getX();
        double dz = midLoc.getZ() - adjusted.getZ();

        // Force yaw based on team if we can't calculate it properly
        if (Math.abs(dx) < 0.001 && Math.abs(dz) < 0.001) {
            adjusted.setYaw(isBlue ? 90 : -90);
        } else {
            // Calculate yaw angle to look at mid
            double yaw = Math.toDegrees(Math.atan2(-dx, dz));
            adjusted.setYaw((float) yaw);
        }

        // Set a flat pitch
        adjusted.setPitch(0f);

        return adjusted;
    }

    /**
     * NEW METHOD: Removes only the TWO team cages.
     */
    private void removeCages() {
        // Remove red team cage
        CageInfo redCage = teamCages.get("red");
        if (redCage != null) {
            cageTemplateManager.removeCage(redCage.templateName, redCage.location, redCage.cageId);
            info("Removed red team cage");
        }

        // Remove blue team cage
        CageInfo blueCage = teamCages.get("blue");
        if (blueCage != null) {
            cageTemplateManager.removeCage(blueCage.templateName, blueCage.location, blueCage.cageId);
            info("Removed blue team cage");
        }

        // Clear tracking
        teamCages.clear();

        // Mark cages as opened
        cagesOpened = true;
    }

    /**
     * Starts the countdown timer.
     * (Keeping your existing implementation)
     */
    private void startCountdown() {
        // For the FIRST cage state, set the start time right as countdown begins
        if (isFirstCageState) {
            game.setStartTime(System.currentTimeMillis());
            isFirstCageState = false;

            // Force immediate scoreboard update with a slight delay to ensure sync
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (UUID playerId : game.getPlayers()) {
                    Player p = Bukkit.getPlayer(playerId);
                    if (p != null) {
                        plugin.getScoreboardManager().updateScoreboard(p, game);
                    }
                }
            }, 1L);
        }

        countdownTask = new BukkitRunnable() {
            @Override
            public void run() {
                if (secondsLeft <= 0) {
                    // Time's up, end countdown
                    cancel();

                    // Remove cages immediately
                    removeCages();

                    // Show fight message and transition to running state
                    showFightMessageAndTransition();
                    return;
                }

                // Update countdown titles for all players
                updateCountdownTitles();

                // Update scoreboard for all players every second to ensure sync
                for (UUID playerId : game.getPlayers()) {
                    Player p = Bukkit.getPlayer(playerId);
                    if (p != null) {
                        plugin.getScoreboardManager().updateScoreboard(p, game);
                    }
                }

                secondsLeft--;
            }
        };

        // Run the task once per second
        countdownTask.runTaskTimer(plugin, 0L, 20L);
    }

    @Override
    public void onEnd(Game game) {
        // Cancel countdown task
        if (countdownTask != null) {
            countdownTask.cancel();
        }

        // Remove cages if they haven't been removed yet
        if (!cagesOpened) {
            removeCages();
        }

        // Unregister listeners
        HandlerList.unregisterAll(this);

        info("CageState ended and cleaned up");
    }

    // ============ ALL YOUR EXISTING METHODS BELOW (unchanged) ============

    /**
     * Update countdown titles for all players based on scoring/initial state.
     */
    private void updateCountdownTitles() {
        for (Player player : getPlayers()) {
            if (lastScorerName != null && lastScorerTeamColor != null) {
                // This is a post-score countdown
                plugin.getTitleManager().showPostScoreCountdownTitle(
                        player, secondsLeft, lastScorerName, lastScorerTeamColor);
            } else {
                // This is the initial countdown
                plugin.getTitleManager().showCageCountdownTitle(player, secondsLeft);
            }
        }
    }

    /**
     * Shows the Fight! message and transitions to RunningState.
     */
    private void showFightMessageAndTransition() {
        // Show the "Fight!" title to all players and add effects
        for (Player player : getPlayers()) {
            if (lastScorerName != null && lastScorerTeamColor != null) {
                // This is a post-score countdown ending
                plugin.getTitleManager().showPostScoreCountdownTitle(player, 0, lastScorerName, lastScorerTeamColor);
            } else {
                // This is the initial countdown ending
                plugin.getTitleManager().showCageCountdownTitle(player, 0);
            }

            // Add particles and effects around player
            player.getWorld().playEffect(player.getLocation(), Effect.ENDER_SIGNAL, 0);
            player.getWorld().playEffect(player.getLocation().add(0, 1, 0), Effect.FLAME, 0);
            player.playSound(player.getLocation(), Sound.WITHER_SPAWN, 0.5f, 1.2f);
        }

        // Move to running state
        game.setState(new RunningState());
    }

    /**
     * Gets all online players in the game.
     */
    private Player[] getPlayers() {
        return game.getPlayers().stream()
                .map(Bukkit::getPlayer)
                .filter(player -> player != null && player.isOnline())
                .toArray(Player[]::new);
    }

    /**
     * Formats a location for logging.
     */
    private String formatLocation(Location loc) {
        if (loc == null) return "null";
        return String.format("(%.2f, %.2f, %.2f, yaw:%.2f, pitch:%.2f)",
                loc.getX(), loc.getY(), loc.getZ(),
                loc.getYaw(), loc.getPitch());
    }

    /**
     * Checks if a player is in this game.
     */
    private boolean isGamePlayer(Player player) {
        return game.getPlayers().contains(player.getUniqueId());
    }

    /**
     * Resets the first cage state marker.
     * Called when the game ends or is reset.
     */
    public static void resetFirstCageState() {
        isFirstCageState = true;
    }

    /**
     * Helper method to check if a slot is an armor slot.
     */
    private boolean isArmorSlot(int slot) {
        // In player inventory: 36=boots, 37=leggings, 38=chestplate, 39=helmet
        return slot >= 36 && slot <= 39;
    }

    // ============ ALL YOUR EVENT HANDLERS (keeping them exactly as they are) ============

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();

        if (!isGamePlayer(player)) {
            return;
        }

        // Cancel all item dropping during cage stage
        event.setCancelled(true);
        player.sendMessage(ChatColor.RED + "You cannot drop items during the game!");
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();

        if (!isGamePlayer(player)) {
            return;
        }

        // Allow reorganizing inventory but prevent dropping armor and other specific actions
        if (event.getClickedInventory() != null) {
            // Check if they're trying to move armor (prevent armor removal)
            if (isArmorSlot(event.getSlot()) && event.getClickedInventory().getType() == InventoryType.PLAYER) {
                event.setCancelled(true);
                player.sendMessage(ChatColor.RED + "You cannot remove your armor!");
                return;
            }

            // Only prevent certain dangerous click types that could lead to item loss
            ClickType clickType = event.getClick();
            if (clickType == ClickType.DROP || clickType == ClickType.CONTROL_DROP) {
                event.setCancelled(true);
                player.sendMessage(ChatColor.RED + "You cannot drop items during the game!");
                return;
            }
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (isGamePlayer(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (isGamePlayer(event.getPlayer())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player && isGamePlayer((Player) event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player && isGamePlayer((Player) event.getEntity())) {
            if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!isGamePlayer(player)) {
            return;
        }

        // If cages are already opened, allow free movement
        if (cagesOpened) {
            return;
        }

        // Prevent players from leaving their cage
        Location from = event.getFrom();
        Location to = event.getTo();

        // Only restrict horizontal movement, not looking around
        if (from.getBlockX() != to.getBlockX() || from.getBlockZ() != to.getBlockZ()) {
            // Get team cage center
            me.term4.termbridgev2.game.Team playerTeam = game.getPlayerTeam(player.getUniqueId());
            if (playerTeam == null) return;

            Location cageCenter;
            if (playerTeam == game.getRedTeam()) {
                cageCenter = game.getMapConfig().getTeamOneCage(game.getGameWorld());
            } else {
                cageCenter = game.getMapConfig().getTeamTwoCage(game.getGameWorld());
            }

            if (cageCenter == null) return;

            // Check if player is too far from cage center (more than 1 block away)
            int centerX = cageCenter.getBlockX();
            int centerZ = cageCenter.getBlockZ();

            if (Math.abs(to.getBlockX() - centerX) > 1 || Math.abs(to.getBlockZ() - centerZ) > 1) {
                // Player is trying to leave the cage - only cancel horizontal movement
                to.setX(from.getX());
                to.setZ(from.getZ());
                event.setTo(to);
            }
        }
    }

    @EventHandler
    public void onGoldenAppleConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        if (!isGamePlayer(player)) return;

        ItemStack item = event.getItem();
        if (item.getType() != Material.GOLDEN_APPLE) return;

        // Cancel the vanilla consumption
        event.setCancelled(true);

        // Handle with the common golden apple handler
        GoldenAppleHandler.handleGoldenAppleConsumption(player, player.getItemInHand());
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile instanceof Arrow) || !(projectile.getShooter() instanceof Player)) return;

        Player shooter = (Player) projectile.getShooter();
        if (!isGamePlayer(shooter)) return;

        // Start arrow regeneration
        ArrowRegenerationHandler.startArrowRegen(shooter, plugin);
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();

        // Only handle arrows
        if (!(projectile instanceof Arrow)) return;

        // Check if it's from a player in our game
        if (projectile.getShooter() instanceof Player) {
            Player shooter = (Player) projectile.getShooter();
            if (isGamePlayer(shooter)) {
                // Remove the arrow immediately to prevent it from sticking
                projectile.remove();
            }
        } else {
            // If it's not a player arrow but still in our game world, remove it as well
            if (projectile.getWorld().equals(game.getGameWorld())) {
                projectile.remove();
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        // Only check player vs player damage
        if (!(event.getEntity() instanceof Player)) {
            return;
        }

        Player victim = (Player) event.getEntity();
        if (!isGamePlayer(victim)) {
            return;
        }

        // Determine the attacker
        Player attacker = null;

        // Direct player damage
        if (event.getDamager() instanceof Player) {
            attacker = (Player) event.getDamager();
        }
        // Projectile damage (arrows, etc)
        else if (event.getDamager() instanceof Projectile) {
            Projectile projectile = (Projectile) event.getDamager();
            if (projectile.getShooter() instanceof Player) {
                attacker = (Player) projectile.getShooter();
            }
        }

        // If no player attacker found, allow the damage
        if (attacker == null) {
            return;
        }

        // Check if attacker is in the game
        if (!isGamePlayer(attacker)) {
            return;
        }

        // Now check if they're on the same team
        Team victimTeam = game.getPlayerTeam(victim.getUniqueId());
        Team attackerTeam = game.getPlayerTeam(attacker.getUniqueId());

        // If both on same team, cancel the damage
        if (victimTeam != null && attackerTeam != null && victimTeam == attackerTeam) {
            event.setCancelled(true);
            // Optionally send a message (but might spam during rapid fire)
            // attacker.sendMessage(ChatColor.RED + "You cannot damage teammates during the countdown!");
        }
        // Otherwise, allow the damage (opponents can shoot each other in cages)
    }
}