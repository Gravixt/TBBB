package me.term4.termbridgev2.setup;

import java.util.Objects;

/**
 * Represents a relative position from a reference point.
 * Used for storing cage template blocks relative to the center.
 */
public class RelativePosition {
    private final int x;
    private final int y;
    private final int z;

    /**
     * Creates a new RelativePosition.
     *
     * @param x The relative X coordinate
     * @param y The relative Y coordinate
     * @param z The relative Z coordinate
     */
    public RelativePosition(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /**
     * Gets the relative X coordinate.
     *
     * @return The X coordinate
     */
    public int getX() {
        return x;
    }

    /**
     * Gets the relative Y coordinate.
     *
     * @return The Y coordinate
     */
    public int getY() {
        return y;
    }

    /**
     * Gets the relative Z coordinate.
     *
     * @return The Z coordinate
     */
    public int getZ() {
        return z;
    }

    /**
     * Parses a RelativePosition from a string format "x,y,z".
     *
     * @param str The string to parse
     * @return The parsed RelativePosition or null if invalid
     */
    public static RelativePosition fromString(String str) {
        if (str == null) {
            return null;
        }

        String[] parts = str.split(",");
        if (parts.length != 3) {
            return null;
        }

        try {
            int x = Integer.parseInt(parts[0]);
            int y = Integer.parseInt(parts[1]);
            int z = Integer.parseInt(parts[2]);

            return new RelativePosition(x, y, z);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RelativePosition that = (RelativePosition) o;
        return x == that.x &&
                y == that.y &&
                z == that.z;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y, z);
    }

    @Override
    public String toString() {
        return x + "," + y + "," + z;
    }
}