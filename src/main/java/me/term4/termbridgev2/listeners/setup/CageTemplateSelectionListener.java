package me.term4.termbridgev2.listeners.setup;

import me.term4.termbridgev2.setup.CageTemplateManager;
import me.term4.termbridgev2.setup.RegionSelectionManager;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Listener for detecting selection events for cage templates.
 */
public class CageTemplateSelectionListener implements Listener {

    private final JavaPlugin plugin;
    private final CageTemplateManager templateManager;
    private final RegionSelectionManager selectionManager;
    private final Map<UUID, Boolean> selectionStatus = new ConcurrentHashMap<>();

    public CageTemplateSelectionListener(JavaPlugin plugin,
                                         CageTemplateManager templateManager,
                                         RegionSelectionManager selectionManager) {
        this.plugin = plugin;
        this.templateManager = templateManager;
        this.selectionManager = selectionManager;
    }

    @EventHandler
    public void onSelectionMade(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();

        // Only interested in selection events
        if (event.getItem() == null || !event.getItem().hasItemMeta() ||
                !event.getItem().getItemMeta().hasDisplayName() ||
                !event.getItem().getItemMeta().getDisplayName().equals(ChatColor.AQUA + "Bridge Selection Tool")) {
            return;
        }

        // Check if this selection is for a cage template
        if (!selectionStatus.containsKey(playerId)) {
            selectionStatus.put(playerId, false);
        }

        // Check if selection is complete after this interaction
        if (event.getAction().name().contains("CLICK_BLOCK")) {
            // Wait a tick to let selection manager process the click first
            plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
                if (selectionManager.hasCompleteSelection(player) && !selectionStatus.get(playerId)) {
                    player.sendMessage(ChatColor.GREEN + "Selection complete!");
                    player.sendMessage(ChatColor.YELLOW + "Now stand where you want the cage center to be and type:");
                    player.sendMessage(ChatColor.AQUA + "/cagetemplate finalize");

                    // Mark that we've already notified about this completed selection
                    selectionStatus.put(playerId, true);
                }
            }, 1L);
        }
    }

    /**
     * Reset the selection status for a player.
     * Called when the player finalizes or cancels a template.
     *
     * @param playerId The player UUID
     */
    public void resetSelectionStatus(UUID playerId) {
        selectionStatus.remove(playerId);
    }
}