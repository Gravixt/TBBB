package me.term4.termbridgev2.utils;

import me.term4.termbridgev2.TermBridgeV2;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Centralized logging utility for the TermBridge plugin.
 * Provides consistent logging methods with optional debug mode support.
 */
public class LogUtil {

    private static Logger logger;
    private static boolean debugMode = false;

    /**
     * Initialize the logger with the plugin instance.
     * Call this once in your main plugin class onEnable().
     *
     * @param plugin The plugin instance
     */
    public static void initialize(TermBridgeV2 plugin) {
        logger = plugin.getLogger();
        debugMode = plugin.getConfig().getBoolean("debug.enabled", false);
    }

    // ==================== ERROR LOGGING ====================

    /**
     * Logs an error message with exception details.
     *
     * @param message The error message
     * @param e The exception
     */
    public static void error(String message, Exception e) {
        if (logger != null) {
            logger.log(Level.SEVERE, message, e);
        }
    }

    /**
     * Logs an error message.
     *
     * @param message The error message
     */
    public static void error(String message) {
        if (logger != null) {
            logger.severe(message);
        }
    }

    /**
     * Logs an error with class context.
     *
     * @param clazz The class where the error occurred
     * @param message The error message
     * @param e The exception
     */
    public static void error(Class<?> clazz, String message, Exception e) {
        if (logger != null) {
            logger.log(Level.SEVERE, "[" + clazz.getSimpleName() + "] " + message, e);
        }
    }

    /**
     * Logs an error with class context.
     *
     * @param clazz The class where the error occurred
     * @param message The error message
     */
    public static void error(Class<?> clazz, String message) {
        if (logger != null) {
            logger.severe("[" + clazz.getSimpleName() + "] " + message);
        }
    }

    // ==================== WARNING LOGGING ====================

    /**
     * Logs a warning message with exception details.
     *
     * @param message The warning message
     * @param e The exception
     */
    public static void warn(String message, Exception e) {
        if (logger != null) {
            logger.log(Level.WARNING, message, e);
        }
    }

    /**
     * Logs a warning message.
     *
     * @param message The warning message
     */
    public static void warn(String message) {
        if (logger != null) {
            logger.warning(message);
        }
    }

    /**
     * Logs a warning with class context.
     *
     * @param clazz The class where the warning occurred
     * @param message The warning message
     */
    public static void warn(Class<?> clazz, String message) {
        if (logger != null) {
            logger.warning("[" + clazz.getSimpleName() + "] " + message);
        }
    }

    // ==================== INFO LOGGING ====================

    /**
     * Logs an info message.
     *
     * @param message The info message
     */
    public static void info(String message) {
        if (logger != null) {
            logger.info(message);
        }
    }

    /**
     * Logs an info message with class context.
     *
     * @param clazz The class where the info originated
     * @param message The info message
     */
    public static void info(Class<?> clazz, String message) {
        if (logger != null) {
            logger.info("[" + clazz.getSimpleName() + "] " + message);
        }
    }

    // ==================== DEBUG LOGGING ====================

    /**
     * Logs a debug message (only if debug mode is enabled).
     *
     * @param message The debug message
     */
    public static void debug(String message) {
        if (logger != null && debugMode) {
            logger.info("[DEBUG] " + message);
        }
    }

    /**
     * Logs a debug message with class context (only if debug mode is enabled).
     *
     * @param clazz The class where the debug originated
     * @param message The debug message
     */
    public static void debug(Class<?> clazz, String message) {
        if (logger != null && debugMode) {
            logger.info("[DEBUG] [" + clazz.getSimpleName() + "] " + message);
        }
    }

    /**
     * Logs a debug message for a specific category (only if that category is enabled).
     *
     * @param category The debug category (e.g., "scoring", "cage_spawn")
     * @param message The debug message
     */
    public static void debug(String category, String message) {
        if (logger != null && isDebugCategoryEnabled(category)) {
            logger.info("[DEBUG] [" + category.toUpperCase() + "] " + message);
        }
    }

    /**
     * Logs a debug message for a specific category with class context.
     *
     * @param category The debug category
     * @param clazz The class where the debug originated
     * @param message The debug message
     */
    public static void debug(String category, Class<?> clazz, String message) {
        if (logger != null && isDebugCategoryEnabled(category)) {
            logger.info("[DEBUG] [" + category.toUpperCase() + "] [" + clazz.getSimpleName() + "] " + message);
        }
    }

    // ==================== UTILITY METHODS ====================

    /**
     * Checks if debug mode is enabled.
     *
     * @return true if debug mode is enabled
     */
    public static boolean isDebugEnabled() {
        return debugMode;
    }

    /**
     * Checks if a specific debug category is enabled.
     *
     * @param category The debug category to check
     * @return true if the category is enabled
     */
    private static boolean isDebugCategoryEnabled(String category) {
        if (!debugMode) return false;

        try {
            // Try to get the plugin instance to check config
            TermBridgeV2 plugin = TermBridgeV2.getInstance();
            if (plugin != null) {
                return plugin.getConfig().getBoolean("debug." + category, false);
            }
        } catch (Exception e) {
            // If we can't check config, just use general debug mode
        }

        return debugMode;
    }

    /**
     * Updates the debug mode setting.
     * Useful for runtime config reloading.
     *
     * @param enabled Whether debug mode should be enabled
     */
    public static void setDebugMode(boolean enabled) {
        debugMode = enabled;
        if (enabled) {
            info("Debug mode enabled");
        }
    }

    /**
     * Logs a method entry for debugging (only in debug mode).
     *
     * @param clazz The class
     * @param methodName The method name
     */
    public static void debugEnter(Class<?> clazz, String methodName) {
        debug(clazz, "Entering " + methodName + "()");
    }

    /**
     * Logs a method exit for debugging (only in debug mode).
     *
     * @param clazz The class
     * @param methodName The method name
     */
    public static void debugExit(Class<?> clazz, String methodName) {
        debug(clazz, "Exiting " + methodName + "()");
    }

    /**
     * Logs performance timing for debugging.
     *
     * @param clazz The class
     * @param operation The operation name
     * @param startTime The start time in milliseconds
     */
    public static void debugTiming(Class<?> clazz, String operation, long startTime) {
        if (debugMode) {
            long elapsed = System.currentTimeMillis() - startTime;
            debug(clazz, operation + " took " + elapsed + "ms");
        }
    }
}