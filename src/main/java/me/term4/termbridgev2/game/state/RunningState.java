package me.term4.termbridgev2.game.state;

import me.term4.termbridgev2.TermBridgeV2;
import static me.term4.termbridgev2.utils.LogUtil.*;
import me.term4.termbridgev2.config.BridgeMap;
import me.term4.termbridgev2.game.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static me.term4.termbridgev2.constants.GameConstants.SPAWN_PROTECTION_MS;

/**
 * The main game state where players are bridging and trying to score.
 */
public class RunningState extends GameState implements Listener {
    private Game game;
    private TermBridgeV2 plugin;
    private final Map<UUID, Long> spawnProtection = new HashMap<>();

    private BukkitTask gameTimerTask;

    // Get these values from config instead of hardcoding
    private long spawnProtectionMs;
    private long scoreCooldownMs;

    // Add cooldown to prevent multiple scores - per-player basis (uses UUID)
    private final Map<UUID, Long> scoreCooldown = new HashMap<>();

    @Override
    public void onStart(Game game) {
        this.game = game;
        this.plugin = TermBridgeV2.getInstance();

        // Load config values with defaults
        this.spawnProtectionMs = plugin.getConfig().getLong("gameplay.spawn_protection_ms", 2000);
        this.scoreCooldownMs = plugin.getConfig().getLong("gameplay.score_cooldown_ms", 2000);

        info("RunningState started with spawn protection: " + spawnProtectionMs + "ms, score cooldown: " + scoreCooldownMs + "ms");

        // Register events
        Bukkit.getPluginManager().registerEvents(this, plugin);

        // Start the game timer
        startGameTimer();

        // Send message
        game.broadcast(ChatColor.GREEN + "GO! Race to the other team's goal to score!");

        // Play sound
        for (Player player : getPlayers()) {
            player.playSound(player.getLocation(), Sound.WITHER_SPAWN, 1.0f, 1.0f);
        }
    }

    /**
     * Starts the game timer that ends the game when time expires.
     * Updated to prevent duplicate end-game messages.
     */
    private void startGameTimer() {
        int maxGameMinutes = plugin.getConfig().getInt("gameplay.game_duration_minutes", 15);

        gameTimerTask = new BukkitRunnable() {
            @Override
            public void run() {
                // Check if game time has expired
                long gameStartTime = game.getStartTime();
                if (gameStartTime > 0) {
                    long elapsedTime = System.currentTimeMillis() - gameStartTime;
                    long maxGameTime = maxGameMinutes * 60 * 1000; // Convert to milliseconds

                    if (elapsedTime >= maxGameTime) {
                        // Time's up! Determine winner and end cleanly
                        Team winningTeam = determineWinnerByScore();

                        // Use consolidated endGame method with TIME_UP reason to prevent duplicate messages
                        game.endGame(winningTeam, Game.EndGameReason.TIME_UP, null);
                        cancel();
                    }
                }
            }
        }.runTaskTimer(plugin, 20L, 20L); // Check every second
    }

    /**
     * Determines the winning team based on current score.
     * Used when time expires.
     */
    private Team determineWinnerByScore() {
        if (game.getRedTeam().getScore() > game.getBlueTeam().getScore()) {
            return game.getRedTeam();
        } else if (game.getBlueTeam().getScore() > game.getRedTeam().getScore()) {
            return game.getBlueTeam();
        } else {
            // Tie - could return either team, or you could add tie-breaking logic
            return game.getRedTeam(); // Default to red in case of tie
        }
    }

    @Override
    public void onEnd(Game game) {
        // Cancel the game timer
        if (gameTimerTask != null) {
            gameTimerTask.cancel();
            gameTimerTask = null;
        }

        // Cancel all arrow regen tasks
        for (UUID playerId : game.getPlayers()) {
            ArrowRegenerationHandler.cancelArrowRegen(playerId);
        }

        // Clear collections
        spawnProtection.clear();

        // Unregister listeners
        HandlerList.unregisterAll(this);
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();

        if (!isGamePlayer(player)) {
            return;
        }

        Block block = event.getBlock();
        Location blockLoc = block.getLocation();

        // Always allow breaking of player-placed blocks
        if (game.getPlacedBlocks().contains(blockLoc)) {
            // Cancel spawn protection if they break a block
            if (spawnProtection.containsKey(player.getUniqueId())) {
                spawnProtection.remove(player.getUniqueId());
            }

            // Allow the break by not cancelling the event and returning
            return;
        }

        // For non-placed blocks, check if they are within the bridge region
        if (isWithinBridgeRegion(blockLoc)) {
            // Allow bridge blocks
            if (block.getType() == Material.STAINED_CLAY) {
                // Cancel spawn protection
                if (spawnProtection.containsKey(player.getUniqueId())) {
                    spawnProtection.remove(player.getUniqueId());
                }
                return; // Allow the break
            }
        }

        // By default, cancel the event
        event.setCancelled(true);
        player.sendMessage(ChatColor.RED + "You can't place blocks here!");
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();

        if (!isGamePlayer(player)) {
            return;
        }

        Block block = event.getBlock();
        Location blockLoc = block.getLocation();

        // Check if the block is within the build region (only X and Z limits)
        if (isWithinHorizontalBuildRegion(blockLoc)) {
            // Check Y-axis limits
            int minY = getMinBuildY();
            int maxY = getMaxBuildY();

            if (blockLoc.getBlockY() >= minY && blockLoc.getBlockY() <= maxY) {
                // Check for respawn protection - only exact blocks
                BridgeMap mapConfig = game.getMapConfig();
                if (mapConfig != null && mapConfig.isRespawnProtected()) {
                    // Get team spawn locations
                    Location redSpawn = mapConfig.getTeamOneSpawn(game.getGameWorld());
                    Location blueSpawn = mapConfig.getTeamTwoSpawn(game.getGameWorld());

                    // Check if block is exactly at a spawn location or one block above
                    if (isExactSpawnBlock(blockLoc, redSpawn) || isExactSpawnBlock(blockLoc, blueSpawn)) {
                        event.setCancelled(true);
                        player.sendMessage(ChatColor.RED + "You can't build on respawn locations!");
                        return;
                    }
                }

                // Allow the placement and track it
                game.addPlacedBlock(blockLoc);

                // Cancel spawn protection
                if (spawnProtection.containsKey(player.getUniqueId())) {
                    spawnProtection.remove(player.getUniqueId());
                }

                return; // Allow the placement
            } else {
                // Block is outside the vertical build limits
                event.setCancelled(true);
                player.sendMessage(ChatColor.RED + "You can't place blocks here!");
                return;
            }
        }

        // By default, cancel the event
        event.setCancelled(true);
        player.sendMessage(ChatColor.RED + "You can't place blocks here!");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBlockPlaceMonitor(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (isGamePlayer(player)) {
            info("TermBridge MONITOR: BlockPlace for " + player.getName() +
                    " final result: cancelled=" + event.isCancelled());
        }
    }

    /**
     * Handles player damage during gameplay, preventing fall damage.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getEntity();

        if (!isGamePlayer(player)) {
            return;
        }

        // Cancel fall damage completely
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            event.setCancelled(true);
            return;
        }

        // Check spawn protection using the configurable value and helper method
        UUID playerId = player.getUniqueId();
        long currentTime = System.currentTimeMillis();
        if (hasSpawnProtection(playerId, currentTime)) {
            event.setCancelled(true);

            // Show remaining protection time using configurable value
            long remainingMs = spawnProtectionMs - (currentTime - spawnProtection.get(playerId));
            double remainingSeconds = remainingMs / 1000.0;
            player.sendMessage(ChatColor.GRAY + String.format("Spawn protection active (%.1fs remaining)", remainingSeconds));
            return;
        }

        // If damage would kill player, respawn instead
        if (event.getFinalDamage() >= player.getHealth()) {
            event.setCancelled(true);
            handlePlayerDeath(player, null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player)) {
            return;
        }

        Player victim = (Player) event.getEntity();

        if (!isGamePlayer(victim)) {
            return;
        }

        // Get attacker - handle both direct attacks and projectiles
        Player attacker = null;
        if (event.getDamager() instanceof Player) {
            attacker = (Player) event.getDamager();
        } else if (event.getDamager() instanceof Projectile) {
            Projectile projectile = (Projectile) event.getDamager();
            if (projectile.getShooter() instanceof Player) {
                attacker = (Player) projectile.getShooter();
            }
        }

        // If no valid attacker, just use default damage handling
        if (attacker == null || !isGamePlayer(attacker)) {
            return;
        }

        // Check if players are on same team
        Team victimTeam = game.getPlayerTeam(victim.getUniqueId());
        Team attackerTeam = game.getPlayerTeam(attacker.getUniqueId());

        if (victimTeam == attackerTeam) {
            // Cancel friendly fire
            event.setCancelled(true);
            return;
        }

        // Check spawn protection using the configurable helper method
        UUID victimId = victim.getUniqueId();
        long currentTime = System.currentTimeMillis();
        if (hasSpawnProtection(victimId, currentTime)) {
            event.setCancelled(true);

            // Show remaining protection time to attacker
            long remainingMs = spawnProtectionMs - (currentTime - spawnProtection.get(victimId));
            double remainingSeconds = remainingMs / 1000.0;
            attacker.sendMessage(ChatColor.GRAY + victim.getName() + " has spawn protection " +
                    String.format("(%.1fs remaining)", remainingSeconds));
            return;
        }

        // If damage is from an arrow, show health message
        if (event.getDamager() instanceof Arrow) {
            double newHealth = victim.getHealth() - event.getFinalDamage();
            if (newHealth > 0) {
                attacker.sendMessage(
                        victimTeam.getColor() + victim.getName() +
                                ChatColor.GRAY + " is now at " +
                                ChatColor.RED + String.format("%.1f", newHealth) + " ❤"
                );
            }
        }

        // Cancel attacker's spawn protection when they attack someone
        UUID attackerId = attacker.getUniqueId();
        if (spawnProtection.containsKey(attackerId)) {
            spawnProtection.remove(attackerId);
            attacker.sendMessage(ChatColor.YELLOW + "Spawn protection removed (attacked another player)");
        }

        // If damage would kill the player, handle death
        if (event.getFinalDamage() >= victim.getHealth()) {
            event.setCancelled(true);
            handlePlayerDeath(victim, attacker);
        }
    }

    /**
     * Handles player movement to detect scoring.
     */
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();

        if (!isGamePlayer(player)) {
            return;
        }

        // Handle void death check
        handleVoidDeath(player, event.getTo());

        // Get player's team
        Team team = game.getPlayerTeam(player.getUniqueId());
        if (team == null) {
            return;
        }

        // Check if player is on cooldown
        long currentTime = System.currentTimeMillis();
        if (isOnScoreCooldown(playerId, currentTime)) {
            return;
        }

        // Check if player entered enemy goal
        boolean isRedTeam = team == game.getRedTeam();
        Location to = event.getTo();

        // Check if player is in enemy goal
        if (isInEnemyGoal(to, isRedTeam)) {
            scoreCooldown.put(playerId, currentTime); // Set cooldown
            handleScoring(player, team);
        }
    }

    /**
     * Checks if a location is exactly at a spawn block (the player's spawn block or the one above it).
     *
     * @param blockLoc The location to check
     * @param spawnLoc The spawn location
     * @return true if the location is at a spawn block
     */
    private boolean isExactSpawnBlock(Location blockLoc, Location spawnLoc) {
        if (blockLoc == null || spawnLoc == null || !blockLoc.getWorld().equals(spawnLoc.getWorld())) {
            return false;
        }

        int bx = blockLoc.getBlockX();
        int by = blockLoc.getBlockY();
        int bz = blockLoc.getBlockZ();

        int sx = spawnLoc.getBlockX();
        int sy = spawnLoc.getBlockY();
        int sz = spawnLoc.getBlockZ();

        // Check if this is the exact spawn block or one block above it
        return (bx == sx && bz == sz) && (by == sy + 1|| by == sy + 2);
    }

    /**
     * Checks if a player is on scoring cooldown (PER-PLAYER basis)
     */
    private boolean isOnScoreCooldown(UUID playerId, long currentTime) {
        Long lastScoreTime = scoreCooldown.get(playerId);
        return lastScoreTime != null && (currentTime - lastScoreTime) < scoreCooldownMs;
    }

    /**
     * Checks if a player has spawn protection active
     */
    private boolean hasSpawnProtection(UUID playerId, long currentTime) {
        Long spawnTime = spawnProtection.get(playerId);
        return spawnTime != null && (currentTime - spawnTime) < spawnProtectionMs;
    }

    /**
     * Handles void death check from player movement
     */
    private void handleVoidDeath(Player player, Location location) {
        BridgeMap mapConfig = game.getMapConfig();
        if (mapConfig == null) {
            // Fall back to Y=0 if no map config
            if (location.getY() < 0) {
                handlePlayerDeath(player, null);
            }
            return;
        }

        // Get bridge region
        Location[] bridgeRegion = mapConfig.getBridgeArea(game.getGameWorld());
        if (bridgeRegion == null || bridgeRegion.length < 2 || bridgeRegion[0] == null || bridgeRegion[1] == null) {
            // Fall back to Y=0 if no bridge region defined
            if (location.getY() < 0) {
                handlePlayerDeath(player, null);
            }
            return;
        }

        // Calculate fall threshold (5 blocks below lowest bridge Y)
        double lowestBridgeY = Math.min(bridgeRegion[0].getY(), bridgeRegion[1].getY());
        double fallThreshold = lowestBridgeY - 5;

        // Debug message
        if (plugin.getConfig().getBoolean("debug.void", false) &&
                location.getY() < lowestBridgeY) {
            player.sendMessage(ChatColor.DARK_GRAY +
                    "Debug: Y=" + String.format("%.1f", location.getY()) +
                    ", Fall threshold=" + String.format("%.1f", fallThreshold));
        }

        // Check if player fell below the threshold
        if (location.getY() < fallThreshold) {
            handlePlayerDeath(player, null);
        }
    }

    /**
     * Checks if a player is in the enemy goal
     *
     * @param location The player's location
     * @param isRedTeam Whether the player is on the red team
     * @return true if player is in enemy goal
     */
    private boolean isInEnemyGoal(Location location, boolean isRedTeam) {
        // Red team players need to be in blue goal
        // Blue team players need to be in red goal
        return isRedTeam ? isWithinBlueGoal(location) : isWithinRedGoal(location);
    }

    /**
     * Checks if a location is within a goal region.
     *
     * @param location The location to check
     * @param isRedGoal Whether to check the red goal (true) or blue goal (false)
     * @return true if the location is in the specified goal
     */
    private boolean isWithinGoal(Location location, boolean isRedGoal) {
        BridgeMap mapConfig = game.getMapConfig();
        if (mapConfig == null) {
            return false;
        }

        // Get the appropriate goal area based on which goal we're checking
        Location[] region = isRedGoal ?
                mapConfig.getTeamOneGoalArea(location.getWorld()) :
                mapConfig.getTeamTwoGoalArea(location.getWorld());

        if (region == null || region.length < 2 || region[0] == null || region[1] == null) {
            warn((isRedGoal ? "Red" : "Blue") + " goal region is not properly defined!");
            return false;
        }

        // Calculate Y bounds - extend ONLY downward by 4 blocks
        double minY = Math.min(region[0].getY(), region[1].getY()) - 4;
        double maxY = Math.min(region[0].getY(), region[1].getY()); // No upward extension

        // Calculate X and Z bounds
        double minX = Math.min(region[0].getX(), region[1].getX());
        double maxX = Math.max(region[0].getX(), region[1].getX()) + 1.0; // Add 1.0 to include full block width
        double minZ = Math.min(region[0].getZ(), region[1].getZ());
        double maxZ = Math.max(region[0].getZ(), region[1].getZ()) + 1.0; // Add 1.0 to include full block width

        // Debug goal regions if enabled
        if (plugin.getConfig().getBoolean("debug.regions", false)) {
            info((isRedGoal ? "Red" : "Blue") + " Goal Region Check: Player at " +
                    formatLocation(location) + " Goal: " +
                    minX + "-" + maxX + " (X), " +
                    minY + "-" + maxY + " (Y), " +
                    minZ + "-" + maxZ + " (Z)");
        }

        // Check if player is within the extended bounds
        return location.getX() >= minX && location.getX() <= maxX &&
                location.getY() >= minY && location.getY() <= maxY &&
                location.getZ() >= minZ && location.getZ() <= maxZ;
    }

    /**
     * Checks if a location is within the red team's goal.
     */
    private boolean isWithinRedGoal(Location location) {
        return isWithinGoal(location, true); // true for red goal
    }

    /**
     * Checks if a location is within the blue team's goal.
     */
    private boolean isWithinBlueGoal(Location location) {
        return isWithinGoal(location, false); // false for blue goal
    }

    @EventHandler
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (event.getEntity() instanceof Player && isGamePlayer((Player) event.getEntity())) {
            // Keep hunger full
            event.setCancelled(true);
            event.setFoodLevel(20);
        }
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        Projectile projectile = event.getEntity();

        if (!(projectile instanceof Arrow) || !(projectile.getShooter() instanceof Player)) {
            return;
        }

        Player shooter = (Player) projectile.getShooter();

        if (!isGamePlayer(shooter)) {
            return;
        }

        // Start arrow regeneration
        ArrowRegenerationHandler.startArrowRegen(shooter, plugin);

        // Cancel spawn protection
        if (spawnProtection.containsKey(shooter.getUniqueId())) {
            spawnProtection.remove(shooter.getUniqueId());
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();

        if (!(projectile instanceof Arrow) || !(projectile.getShooter() instanceof Player)) {
            return;
        }

        Player shooter = (Player) projectile.getShooter();

        if (!isGamePlayer(shooter)) {
            return;
        }

        // Remove the arrow to prevent collection
        projectile.remove();
    }

    @EventHandler
    public void onGoldenAppleConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();

        if (!isGamePlayer(player)) {
            return;
        }

        ItemStack item = event.getItem();

        if (item.getType() != Material.GOLDEN_APPLE) {
            return;
        }

        // Cancel the vanilla consumption
        event.setCancelled(true);

        // Handle with the common golden apple handler
        GoldenAppleHandler.handleGoldenAppleConsumption(player, player.getItemInHand());
    }

    // Add to RunningState.java

    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();

        if (!isGamePlayer(player)) {
            return;
        }

        // Cancel all item dropping during games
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

            // Allow shift-clicking for inventory organization
            // Allow normal clicks for inventory organization
            // This enables players to reorganize their inventory freely
        }
    }

    private boolean isArmorSlot(int slot) {
        // In player inventory: 36=boots, 37=leggings, 38=chestplate, 39=helmet
        return slot >= 36 && slot <= 39;
    }

    /**
     * Gets the minimum Y coordinate for building.
     * This is the lowest Y coordinate of the bridge region.
     *
     * @return The minimum Y coordinate for building
     */
    private int getMinBuildY() {
        BridgeMap mapConfig = game.getMapConfig();
        if (mapConfig == null) {
            return 0; // Some fallback value
        }

        Location[] region = mapConfig.getBridgeArea(game.getGameWorld());
        if (region == null || region.length < 2 || region[0] == null || region[1] == null) {
            return 0; // Some fallback value
        }

        return (int) Math.min(region[0].getY(), region[1].getY());
    }

    /**
     * Gets the maximum Y coordinate for building.
     * This is calculated from the bridge Y level plus the allowed build height minus 1.
     *
     * @return The maximum Y coordinate for building
     */
    private int getMaxBuildY() {
        BridgeMap mapConfig = game.getMapConfig();
        if (mapConfig == null) {
            return 255; // Default world height
        }

        // Get the bridge Y level (the base level players stand on)
        int bridgeYLevel = mapConfig.getBridgeYLevel();

        // Get the allowed build height (how many blocks above bridge level)
        int allowedBuildHeight = mapConfig.getAllowedBuildHeight();

        // Calculate max build height (subtract 1 to match the expected behavior)
        // If we say build height is 6, they should be able to build 6 blocks up, making the top block at y+5
        return bridgeYLevel + allowedBuildHeight - 1;
    }

    /**
     * Checks if a location is within the horizontal bounds of the build region.
     * Only considers X and Z coordinates.
     *
     * @param location The location to check
     * @return true if the location is in the horizontal build region
     */
    private boolean isWithinHorizontalBuildRegion(Location location) {
        BridgeMap mapConfig = game.getMapConfig();
        if (mapConfig == null) {
            return false;
        }

        Location[] region = mapConfig.getBuildArea(location.getWorld());
        if (region == null || region.length < 2 || region[0] == null || region[1] == null) {
            return false;
        }

        // Only check X and Z coordinates
        double minX = Math.min(region[0].getX(), region[1].getX());
        double minZ = Math.min(region[0].getZ(), region[1].getZ());
        double maxX = Math.max(region[0].getX(), region[1].getX());
        double maxZ = Math.max(region[0].getZ(), region[1].getZ());

        double x = location.getX();
        double z = location.getZ();

        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    /**
     * Checks if a location is within the bridge region.
     *
     * @param location The location to check
     * @return true if the location is in the bridge region
     */
    private boolean isWithinBridgeRegion(Location location) {
        BridgeMap mapConfig = game.getMapConfig();
        if (mapConfig == null) {
            return false;
        }

        Location[] region = mapConfig.getBridgeArea(location.getWorld());
        return BridgeMap.isWithinRegion(location, region);
    }

    /**
     * Handles when a player scores.
     *
     * @param player The player
     * @param team The player's team
     */
    private void handleScoring(Player player, Team team) {
        // Prevent duplicate scoring by checking if we're already scoring
        if (game.getState() instanceof EndState || game.getState() instanceof CageState) {
            info("Ignoring score - game is already in " +
                    game.getState().getClass().getSimpleName() + " state");
            return;
        }

        // Debug message
        info("SCORE EVENT: " + player.getName() + " entered goal area for team " + team.getName());

        // Show scoring debug to player
        if (plugin.getConfig().getBoolean("debug.scoring", false)) {
            player.sendMessage(ChatColor.GREEN + "You entered the goal area!" +
                    " Team: " + team.getColor() + team.getName());
        }

        // Call the game's score handling with clear goal team indication
        boolean isRedGoal = team == game.getBlueTeam(); // If blue team player, they're in the red goal
        game.onPlayerScore(player, isRedGoal);
    }

    /**
     * Handles a player's death.
     *
     * @param player The player who died
     * @param killer The player who caused the death, or null if not player-caused
     */
    /**
     * Handles a player's death with consolidated messaging and sound effects.
     * Updated to eliminate duplicate sound calls.
     */
    private void handlePlayerDeath(Player player, Player killer) {
        Team team = game.getPlayerTeam(player.getUniqueId());
        if (team == null) {
            return;
        }

        // Cancel arrow regen
        ArrowRegenerationHandler.cancelArrowRegen(player.getUniqueId());

        // Remove all potion effects
        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }

        // Single broadcast death message
        if (killer != null) {
            Team killerTeam = game.getPlayerTeam(killer.getUniqueId());
            game.broadcast(
                    team.getColor() + player.getName() +
                            ChatColor.GRAY + " was killed by " +
                            killerTeam.getColor() + killer.getName()
            );
        } else {
            game.broadcast(
                    team.getColor() + player.getName() +
                            ChatColor.GRAY + " died"
            );
        }

        // Consolidated sound effects for all players in single loop
        playDeathSoundsToAllPlayers(player, killer, team);

        // Respawn player
        game.respawnPlayer(player.getUniqueId());

        // Apply spawn protection
        spawnProtection.put(player.getUniqueId(), System.currentTimeMillis());
    }

    /**
     * Plays appropriate death sounds to all players in a single consolidated loop.
     * Eliminates duplicate sound-playing code in handlePlayerDeath.
     */
    private void playDeathSoundsToAllPlayers(Player victim, Player killer, Team victimTeam) {
        for (UUID playerId : game.getPlayers()) {
            Player gamePlayer = Bukkit.getPlayer(playerId);
            if (gamePlayer == null) continue;

            Team playerTeam = game.getPlayerTeam(playerId);

            if (gamePlayer.equals(victim)) {
                // Victim hears own death sound
                SoundManager.playDeathSound(gamePlayer, true);
            } else if (gamePlayer.equals(killer)) {
                // Killer hears enemy death sound
                SoundManager.playDeathSound(gamePlayer, false);
            } else {
                // Other players hear based on team allegiance
                boolean isAlly = (playerTeam == victimTeam);
                SoundManager.playDeathSound(gamePlayer, isAlly);
            }
        }
    }

    /**
     * Applies spawn protection to a player.
     * This is called when a player respawns.
     *
     * @param player The player
     */
    public void applySpawnProtection(Player player) {
        if (player == null) return;

        UUID playerId = player.getUniqueId();
        spawnProtection.put(playerId, System.currentTimeMillis());

        // Let the player know they're protected
        player.sendMessage(ChatColor.GRAY + "You have spawn protection for " +
                (SPAWN_PROTECTION_MS / 1000) + " seconds!");
    }

    /**
     * Formats a location for debug output.
     */
    private String formatLocation(Location loc) {
        if (loc == null) return "null";
        return String.format("(%.1f, %.1f, %.1f)", loc.getX(), loc.getY(), loc.getZ());
    }

    /**
     * Gets all online players in the game.
     *
     * @return Array of online players
     */
    private Player[] getPlayers() {
        return game.getPlayers().stream()
                .map(Bukkit::getPlayer)
                .filter(player -> player != null && player.isOnline())
                .toArray(Player[]::new);
    }

    /**
     * Checks if a player is in this game.
     *
     * @param player The player to check
     * @return true if the player is in this game
     */
    private boolean isGamePlayer(Player player) {
        return game.getPlayers().contains(player.getUniqueId());
    }
}