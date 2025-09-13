package me.term4.termbridgev2.setup;

/**
 * Represents an active map editing session.
 */
public class EditSession {
    private final String mapName;    // The name of the map being edited
    private final String path;       // The config path being edited (e.g., "arena.region")
    private final boolean isRegion;  // Whether this is a region (true) or single location (false)

    /**
     * Creates a new edit session.
     *
     * @param mapName The name of the map being edited
     * @param path The configuration path being edited
     * @param isRegion Whether this is a region (needs pos1/pos2) or single location
     */
    public EditSession(String mapName, String path, boolean isRegion) {
        this.mapName = mapName;
        this.path = path;
        this.isRegion = isRegion;
    }

    /**
     * Gets the name of the map being edited.
     *
     * @return The map name
     */
    public String getMapName() {
        return mapName;
    }

    /**
     * Gets the configuration path being edited.
     *
     * @return The path
     */
    public String getPath() {
        return path;
    }

    /**
     * Checks if this edit session is for a region.
     *
     * @return true if editing a region, false if editing a single location
     */
    public boolean isRegion() {
        return isRegion;
    }
}