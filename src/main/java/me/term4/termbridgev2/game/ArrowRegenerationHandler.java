package me.term4.termbridgev2.game;

import me.term4.termbridgev2.config.KitConfig;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Material;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Handles arrow regeneration for players across all game states.
 * Similar to GoldenAppleHandler, this provides a central place for arrow regeneration logic.
 */
public class ArrowRegenerationHandler {
    // Arrow regeneration properties
    private static final double ARROW_REGEN_TIME = 3.5; // Time in seconds for arrow regeneration
    private static final int ARROW_REGEN_TICKS = (int) (ARROW_REGEN_TIME * 20); // Convert to ticks

    // Store active arrow regeneration tasks
    private static final Map<UUID, BukkitTask> arrowRegen = new HashMap<>();

    /**
     * Starts arrow regeneration for a player.
     * Will cancel any existing regeneration task for the player first.
     *
     * @param player The player
     * @param plugin The plugin instance
     */
    public static void startArrowRegen(Player player, JavaPlugin plugin) {
        if (player == null || plugin == null) return;

        UUID playerId = player.getUniqueId();

        // Cancel existing task if any
        BukkitTask existingTask = arrowRegen.get(playerId);
        if (existingTask != null) {
            existingTask.cancel();
        }

        // Set initial XP bar state
        int initialSeconds = (int) Math.ceil(ARROW_REGEN_TIME);
        player.setLevel(initialSeconds);
        player.setExp(1.0f); // Full XP bar

        // Create XP bar countdown task
        final float expPerTick = 1.0f / ARROW_REGEN_TICKS;
        final double[] secondsLeft = {ARROW_REGEN_TIME};

        // Create new task for arrow regeneration with XP bar visualization
        BukkitTask task = new BukkitRunnable() {
            private int ticksElapsed = 0;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    cancel();
                    arrowRegen.remove(playerId);
                    return;
                }

                ticksElapsed++;

                // Update XP bar every tick
                float newExp = Math.max(0, 1.0f - (expPerTick * ticksElapsed));
                player.setExp(newExp);

                // Update level display as the seconds change
                double newSecondsLeft = ARROW_REGEN_TIME - (ticksElapsed / 20.0);
                if ((int) Math.ceil(newSecondsLeft) != (int) Math.ceil(secondsLeft[0])) {
                    secondsLeft[0] = newSecondsLeft;
                    player.setLevel((int) Math.ceil(newSecondsLeft));
                }

                // When the time is up, give the arrow
                if (ticksElapsed >= ARROW_REGEN_TICKS) {
                    // Find the arrow slot from the player's kit layout
                    int arrowSlot = findArrowSlotFromKit(player);

                    if (arrowSlot != -1) {
                        // Place arrow in the correct kit slot
                        player.getInventory().setItem(arrowSlot, new ItemStack(Material.ARROW, 1));
                    } else {
                        // Fallback to slot 8 (common arrow position)
                        player.getInventory().setItem(8, new ItemStack(Material.ARROW, 1));
                    }

                    player.playSound(player.getLocation(), Sound.ITEM_PICKUP, 1.0f, 1.0f);

                    // Reset XP bar
                    player.setExp(0);
                    player.setLevel(0);

                    // Remove the task
                    arrowRegen.remove(playerId);
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L); // Run every tick for smooth XP bar animation

        // Store the task
        arrowRegen.put(playerId, task);
    }

    /**
     * Finds the arrow slot from the player's kit layout.
     * @param player The player
     * @return The slot number, or -1 if not found
     */
    private static int findArrowSlotFromKit(Player player) {
        try {
            // Get the player's kit layout from KitConfig
            Map<Integer, KitManager.ItemData> layout = KitConfig.getPlayerKitLayout(player);

            for (Map.Entry<Integer, KitManager.ItemData> entry : layout.entrySet()) {
                if ("ARROW".equals(entry.getValue().getType())) {
                    return entry.getKey();
                }
            }
        } catch (Exception e) {
            // Log error but don't crash
            Bukkit.getLogger().warning("Error finding arrow slot for " + player.getName() + ": " + e.getMessage());
        }

        return -1; // Not found
    }

    /**
     * Cancels arrow regeneration for a player.
     *
     * @param playerId The player's UUID
     * @return True if a task was cancelled, false if no task existed
     */
    public static boolean cancelArrowRegen(UUID playerId) {
        BukkitTask task = arrowRegen.get(playerId);
        if (task != null) {
            task.cancel();
            arrowRegen.remove(playerId);

            // Try to reset XP bar if player is online
            Player player = Bukkit.getPlayer(playerId);
            if (player != null && player.isOnline()) {
                player.setExp(0);
                player.setLevel(0);
            }
            return true;
        }
        return false;
    }

    /**
     * Checks if a player has an active arrow regeneration.
     *
     * @param playerId The player's UUID
     * @return True if the player has an active arrow regeneration
     */
    public static boolean hasActiveRegen(UUID playerId) {
        return arrowRegen.containsKey(playerId);
    }

    /**
     * Cleans up all arrow regeneration tasks.
     * Should be called on plugin disable or game end.
     */
    public static void cleanupAllTasks() {
        for (BukkitTask task : arrowRegen.values()) {
            task.cancel();
        }
        arrowRegen.clear();
    }
}