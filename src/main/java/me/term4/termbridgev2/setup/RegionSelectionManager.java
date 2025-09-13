package me.term4.termbridgev2.setup;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Manages region selections for map editing.
 */
public class RegionSelectionManager {
    // Store each player's selection (pos1 and pos2)
    private final Map<UUID, Selection> selections = new HashMap<>();

    /**
     * Represents a region selection with two corners.
     */
    public static class Selection {
        private Location pos1;
        private Location pos2;

        /**
         * Sets the first position of the selection.
         *
         * @param pos1 The location
         */
        public void setPos1(Location pos1) {
            this.pos1 = pos1;
        }

        /**
         * Sets the second position of the selection.
         *
         * @param pos2 The location
         */
        public void setPos2(Location pos2) {
            this.pos2 = pos2;
        }

        /**
         * Gets the first position of the selection.
         *
         * @return The location
         */
        public Location getPos1() {
            return pos1;
        }

        /**
         * Gets the second position of the selection.
         *
         * @return The location
         */
        public Location getPos2() {
            return pos2;
        }

        /**
         * Checks if both positions are set.
         *
         * @return true if both positions are set
         */
        public boolean isComplete() {
            return pos1 != null && pos2 != null;
        }
    }

    /**
     * Sets position 1 for a player's selection.
     *
     * @param player The player
     * @param loc The location
     */
    public void setPos1(Player player, Location loc) {
        UUID id = player.getUniqueId();
        Selection sel = selections.getOrDefault(id, new Selection());
        sel.setPos1(loc);
        selections.put(id, sel);
    }

    /**
     * Sets position 2 for a player's selection.
     *
     * @param player The player
     * @param loc The location
     */
    public void setPos2(Player player, Location loc) {
        UUID id = player.getUniqueId();
        Selection sel = selections.getOrDefault(id, new Selection());
        sel.setPos2(loc);
        selections.put(id, sel);
    }

    /**
     * Gets a player's current selection.
     *
     * @param player The player
     * @return The selection or null if no selection exists
     */
    public Selection getSelection(Player player) {
        return selections.get(player.getUniqueId());
    }

    /**
     * Clears a player's selection.
     *
     * @param player The player
     */
    public void clearSelection(Player player) {
        selections.remove(player.getUniqueId());
    }

    /**
     * Checks if a player has a complete selection.
     *
     * @param player The player
     * @return true if both positions are set
     */
    public boolean hasCompleteSelection(Player player) {
        Selection sel = getSelection(player);
        return sel != null && sel.isComplete();
    }
}