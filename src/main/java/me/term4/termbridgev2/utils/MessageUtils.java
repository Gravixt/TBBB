package me.term4.termbridgev2.utils;

import me.term4.termbridgev2.game.Game;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

public class MessageUtils {
    // Standard prefixes
    private static final String PREFIX = ChatColor.GOLD + "[Bridge] " + ChatColor.RESET;

    public static void sendError(Player player, String message) {
        player.sendMessage(PREFIX + ChatColor.RED + message);
    }

    public static void sendSuccess(Player player, String message) {
        player.sendMessage(PREFIX + ChatColor.GREEN + message);
    }

    public static void sendInfo(Player player, String message) {
        player.sendMessage(PREFIX + ChatColor.YELLOW + message);
    }

    public static void sendWarning(Player player, String message) {
        player.sendMessage(PREFIX + ChatColor.GOLD + message);
    }

    public static void broadcast(Game game, String message) {
        game.getPlayers().forEach(uuid -> {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) p.sendMessage(PREFIX + message);
        });
    }
}