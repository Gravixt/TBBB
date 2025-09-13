package me.term4.termbridgev2.game;

/**
 * Represents a player's kit slot layout preferences.
 */
public class KitLayout {
    // Default kit layout
    public static final KitLayout DEFAULT = new KitLayout(0, 1, 2, 3, 4, 8, 9);

    private final int swordSlot;
    private final int bowSlot;
    private final int pickaxeSlot;
    private final int blockSlot1;
    private final int blockSlot2;
    private final int gappleSlot;
    private final int arrowSlot;

    /**
     * Creates a new kit layout.
     *
     * @param swordSlot The slot for the sword
     * @param bowSlot The slot for the bow
     * @param pickaxeSlot The slot for the pickaxe
     * @param blockSlot1 The first slot for blocks
     * @param blockSlot2 The second slot for blocks
     * @param gappleSlot The slot for golden apples
     * @param arrowSlot The slot for arrows
     */
    public KitLayout(int swordSlot, int bowSlot, int pickaxeSlot, int blockSlot1, int blockSlot2, int gappleSlot, int arrowSlot) {
        this.swordSlot = swordSlot;
        this.bowSlot = bowSlot;
        this.pickaxeSlot = pickaxeSlot;
        this.blockSlot1 = blockSlot1;
        this.blockSlot2 = blockSlot2;
        this.gappleSlot = gappleSlot;
        this.arrowSlot = arrowSlot;
    }

    /**
     * Gets the sword slot.
     *
     * @return The sword slot
     */
    public int getSwordSlot() {
        return swordSlot;
    }

    /**
     * Gets the bow slot.
     *
     * @return The bow slot
     */
    public int getBowSlot() {
        return bowSlot;
    }

    /**
     * Gets the pickaxe slot.
     *
     * @return The pickaxe slot
     */
    public int getPickaxeSlot() {
        return pickaxeSlot;
    }

    /**
     * Gets the first block slot.
     *
     * @return The first block slot
     */
    public int getBlockSlot1() {
        return blockSlot1;
    }

    /**
     * Gets the second block slot.
     *
     * @return The second block slot
     */
    public int getBlockSlot2() {
        return blockSlot2;
    }

    /**
     * Gets the golden apple slot.
     *
     * @return The golden apple slot
     */
    public int getGappleSlot() {
        return gappleSlot;
    }

    /**
     * Gets the arrow slot.
     *
     * @return The arrow slot
     */
    public int getArrowSlot() {
        return arrowSlot;
    }

    /**
     * Creates a new kit layout from an existing one.
     *
     * @param layout The layout to copy
     * @return A new instance with the same values
     */
    public static KitLayout from(KitLayout layout) {
        return new KitLayout(
                layout.getSwordSlot(),
                layout.getBowSlot(),
                layout.getPickaxeSlot(),
                layout.getBlockSlot1(),
                layout.getBlockSlot2(),
                layout.getGappleSlot(),
                layout.getArrowSlot()
        );
    }

    /**
     * Creates a builder for modifying kit layouts.
     *
     * @return A new builder
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Creates a builder based on an existing layout.
     *
     * @param layout The layout to base the builder on
     * @return A new builder
     */
    public static Builder builder(KitLayout layout) {
        return new Builder(layout);
    }

    /**
     * Builder for creating kit layouts.
     */
    public static class Builder {
        private int swordSlot;
        private int bowSlot;
        private int pickaxeSlot;
        private int blockSlot1;
        private int blockSlot2;
        private int gappleSlot;
        private int arrowSlot;

        /**
         * Creates a new builder with default values.
         */
        public Builder() {
            this.swordSlot = DEFAULT.swordSlot;
            this.bowSlot = DEFAULT.bowSlot;
            this.pickaxeSlot = DEFAULT.pickaxeSlot;
            this.blockSlot1 = DEFAULT.blockSlot1;
            this.blockSlot2 = DEFAULT.blockSlot2;
            this.gappleSlot = DEFAULT.gappleSlot;
            this.arrowSlot = DEFAULT.arrowSlot;
        }

        /**
         * Creates a new builder based on an existing layout.
         *
         * @param layout The layout to base the builder on
         */
        public Builder(KitLayout layout) {
            this.swordSlot = layout.swordSlot;
            this.bowSlot = layout.bowSlot;
            this.pickaxeSlot = layout.pickaxeSlot;
            this.blockSlot1 = layout.blockSlot1;
            this.blockSlot2 = layout.blockSlot2;
            this.gappleSlot = layout.gappleSlot;
            this.arrowSlot = layout.arrowSlot;
        }

        public Builder swordSlot(int slot) {
            this.swordSlot = slot;
            return this;
        }

        public Builder bowSlot(int slot) {
            this.bowSlot = slot;
            return this;
        }

        public Builder pickaxeSlot(int slot) {
            this.pickaxeSlot = slot;
            return this;
        }

        public Builder blockSlot1(int slot) {
            this.blockSlot1 = slot;
            return this;
        }

        public Builder blockSlot2(int slot) {
            this.blockSlot2 = slot;
            return this;
        }

        public Builder gappleSlot(int slot) {
            this.gappleSlot = slot;
            return this;
        }

        public Builder arrowSlot(int slot) {
            this.arrowSlot = slot;
            return this;
        }

        /**
         * Builds a new KitLayout with the configured values.
         *
         * @return The new KitLayout
         */
        public KitLayout build() {
            return new KitLayout(
                    swordSlot,
                    bowSlot,
                    pickaxeSlot,
                    blockSlot1,
                    blockSlot2,
                    gappleSlot,
                    arrowSlot
            );
        }
    }
}