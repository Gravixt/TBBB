package me.term4.termbridgev2.commands.game;

import me.term4.termbridgev2.TermBridgeV2;
import me.term4.termbridgev2.config.ConfigManager;
import me.term4.termbridgev2.game.Game;
import me.term4.termbridgev2.game.GameManager;
import me.term4.termbridgev2.gui.player.MapSelectGUI;
import me.term4.termbridgev2.party.Party;
import me.term4.termbridgev2.party.PartyManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * Handles duel commands for challenging other players and parties.
 * Now supports party vs party duels with flexible team sizes.
 */
public class DuelCommand implements CommandExecutor {
    private final TermBridgeV2 plugin;

    // Track active duel requests: key=target player UUID, value=DuelRequest object
    private final Map<UUID, DuelRequest> pendingDuels = new HashMap<>();

    // Track challenger to target mapping: key=challenger UUID, value=target UUID
    private static final Map<UUID, UUID> challengerToTarget = new HashMap<>();

    // Track duel request expiration timers
    private final Map<UUID, Integer> duelTimers = new HashMap<>();

    // Time in seconds before a duel request expires
    private static final int REQUEST_EXPIRY_TIME = 30;

    /**
     * Inner class to store duel request information including party data
     */
    private static class DuelRequest {
        final UUID challengerId;
        final UUID targetId;
        final String mapName;
        final Party challengerParty;
        final Party targetParty;
        final long timestamp;

        DuelRequest(UUID challengerId, UUID targetId, String mapName, Party challengerParty, Party targetParty) {
            this.challengerId = challengerId;
            this.targetId = targetId;
            this.mapName = mapName;
            this.challengerParty = challengerParty;
            this.targetParty = targetParty;
            this.timestamp = System.currentTimeMillis();
        }
    }

    /**
     * Creates a new DuelCommand.
     *
     * @param plugin The plugin instance
     */
    public DuelCommand(TermBridgeV2 plugin) {
        this.plugin = plugin;
        plugin.getCommand("duel").setExecutor(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return true;
        }

        Player player = (Player) sender;

        // Check if player is already in a game
        GameManager gameManager = GameManager.getInstance();
        if (gameManager.isInGame(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You are already in a game!");
            return true;
        }

        if (args.length == 0) {
            showHelp(player);
            return true;
        }

        // Handle accept/decline/cancel subcommands
        String subCommand = args[0].toLowerCase();
        switch (subCommand) {
            case "accept":
                if (args.length >= 2) {
                    handleAcceptDuel(player, args[1]);
                } else {
                    handleAcceptDuel(player, null);
                }
                return true;

            case "decline":
                if (args.length >= 2) {
                    handleDeclineDuel(player, args[1]);
                } else {
                    handleDeclineDuel(player, null);
                }
                return true;

            case "cancel":
                handleCancelDuel(player);
                return true;
        }

        // Otherwise, it's a player name for dueling
        String targetName = args[0];
        Player target = Bukkit.getPlayer(targetName);

        // ========== ALL VALIDATION BEFORE GUI ==========

        // Check if target exists
        if (target == null || !target.isOnline()) {
            player.sendMessage(ChatColor.RED + "Player '" + targetName + "' is not online.");
            return true;
        }

        // Check if dueling self
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You cannot duel yourself!");
            return true;
        }

        // Check if target is in a game
        if (gameManager.isInGame(target.getUniqueId())) {
            player.sendMessage(ChatColor.RED + target.getName() + " is already in a game!");
            return true;
        }

        // Check for same party BEFORE any resource usage
        PartyManager partyManager = PartyManager.getInstance();
        Party playerParty = partyManager.getParty(player.getUniqueId());
        Party targetParty = partyManager.getParty(target.getUniqueId());

        if (playerParty != null && targetParty != null &&
                playerParty.getId().equals(targetParty.getId())) {
            player.sendMessage(ChatColor.RED + "You cannot duel your own party members!");
            return true;
        }

        // Check if challenger is party leader (if in party)
        if (playerParty != null && !playerParty.isLeader(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the party leader can send duel requests!");
            return true;
        }

        // ========== ONLY NOW DO WE PROCEED WITH GUI/MAP SELECTION ==========

        // Store the challenger to target mapping
        challengerToTarget.put(player.getUniqueId(), target.getUniqueId());

        // If a map is specified, use it directly
        if (args.length >= 2) {
            String mapName = args[1].toLowerCase();

            // Check if map exists
            if (!ConfigManager.getInstance().mapExists(mapName)) {
                player.sendMessage(ChatColor.RED + "Map '" + mapName + "' doesn't exist!");
                // Clean up the mapping since we're not proceeding
                challengerToTarget.remove(player.getUniqueId());
                return true;
            }

            // Send duel request
            sendDuelRequest(player, target, mapName);
        } else {
            // Only NOW open map selection GUI after all checks pass
            ConfigManager configManager = ConfigManager.getInstance();
            String[] mapNames = configManager.getAvailableMaps();

            if (mapNames.length == 0) {
                player.sendMessage(ChatColor.RED + "No maps are available for dueling!");
                // Clean up the mapping since we're not proceeding
                challengerToTarget.remove(player.getUniqueId());
                return true;
            }

            // This is where resources are actually used - ONLY after all validation
            MapSelectGUI.openMapSelectGUI(player, target.getName(), mapNames, plugin);
        }

        return true;
    }

    /**
     * Shows the help message.
     *
     * @param player The player
     */
    private void showHelp(Player player) {
        player.sendMessage(ChatColor.GREEN + "===== Bridge Duel Commands =====");
        player.sendMessage(ChatColor.YELLOW + "/duel <player>" + ChatColor.GRAY + " - Challenge a player to a duel");
        player.sendMessage(ChatColor.YELLOW + "/duel <player> <map>" + ChatColor.GRAY + " - Challenge to a specific map");
        player.sendMessage(ChatColor.YELLOW + "/duel accept [player]" + ChatColor.GRAY + " - Accept a duel request");
        player.sendMessage(ChatColor.YELLOW + "/duel decline [player]" + ChatColor.GRAY + " - Decline a duel request");
        player.sendMessage(ChatColor.YELLOW + "/duel cancel" + ChatColor.GRAY + " - Cancel your sent request");
        player.sendMessage(ChatColor.DARK_AQUA + "Note: If you're in a party, duels will include all party members!");

        // Admin commands (only show if player has permission)
        if (player.hasPermission("termbridge.admin")) {
            player.sendMessage(ChatColor.GREEN + "===== Admin Commands =====");
            player.sendMessage(ChatColor.YELLOW + "/duel forcestart" + ChatColor.GRAY + " - Force start your current duel");
            player.sendMessage(ChatColor.YELLOW + "/duel forceend" + ChatColor.GRAY + " - End your current duel");
        }
    }

    /**
     * Sends a duel request to the target player with party support.
     *
     * @param challenger The player sending the request
     * @param target The player receiving the request
     * @param mapName The map for the duel
     */
    public void sendDuelRequest(Player challenger, Player target, String mapName) {
        UUID targetId = target.getUniqueId();
        UUID challengerId = challenger.getUniqueId();

        PartyManager partyManager = PartyManager.getInstance();
        Party challengerParty = partyManager.getParty(challengerId);
        Party targetParty = partyManager.getParty(targetId);

        // Double-check: Prevent dueling own party members
        if (challengerParty != null && targetParty != null &&
                challengerParty.getId().equals(targetParty.getId())) {
            challenger.sendMessage(ChatColor.RED + "You cannot duel your own party members!");
            return;
        }

        // Check if there's already a pending request for this target
        if (pendingDuels.containsKey(targetId)) {
            DuelRequest existingRequest = pendingDuels.get(targetId);

            if (existingRequest.challengerId.equals(challengerId)) {
                challenger.sendMessage(ChatColor.RED + "You already have a pending duel request with " + target.getName() + "!");
                return;
            } else {
                Player otherChallenger = Bukkit.getPlayer(existingRequest.challengerId);
                String challengerName = otherChallenger != null ? otherChallenger.getName() : "another player";
                challenger.sendMessage(ChatColor.RED + target.getName() + " already has a duel request from " + challengerName + "!");
                return;
            }
        }

        // Prepare team information
        List<Player> challengerTeam = new ArrayList<>();
        List<Player> targetTeam = new ArrayList<>();

        if (challengerParty != null) {
            for (UUID memberId : challengerParty.getMembers()) {
                Player member = Bukkit.getPlayer(memberId);
                if (member != null && member.isOnline()) {
                    challengerTeam.add(member);
                }
            }
        } else {
            challengerTeam.add(challenger);
        }

        if (targetParty != null) {
            for (UUID memberId : targetParty.getMembers()) {
                Player member = Bukkit.getPlayer(memberId);
                if (member != null && member.isOnline()) {
                    targetTeam.add(member);
                }
            }
        } else {
            targetTeam.add(target);
        }

        // Check total player count
        int totalPlayers = challengerTeam.size() + targetTeam.size();
        if (totalPlayers > 40) { // Reasonable max for performance
            challenger.sendMessage(ChatColor.RED + "Too many players for a duel! (Max 40 total)");
            return;
        }

        // Send message to challenger with proper grammar
        String challMessage;
        if (challengerParty != null) {
            // Party message - "Your party HAS challenged..."
            challMessage = ChatColor.GREEN + "Your party has challenged ";
            if (targetParty != null) {
                challMessage += ChatColor.AQUA + target.getName() + "'s party (" + targetTeam.size() + " players)";
            } else {
                challMessage += ChatColor.YELLOW + target.getName();
            }
        } else {
            // Solo message - "You have challenged..."
            challMessage = ChatColor.GREEN + "You have challenged ";
            if (targetParty != null) {
                challMessage += ChatColor.AQUA + target.getName() + "'s party (" + targetTeam.size() + " players)";
            } else {
                challMessage += ChatColor.YELLOW + target.getName();
            }
        }
        challMessage += ChatColor.GREEN + " to a duel on map '" + ChatColor.GOLD + mapName + ChatColor.GREEN + "'!";

        // SEND THE MESSAGE TO CHALLENGER
        challenger.sendMessage(challMessage);

        // Notify challenger's party members
        if (challengerParty != null) {
            for (Player member : challengerTeam) {
                if (!member.equals(challenger)) {
                    member.sendMessage(ChatColor.GREEN + "Your party leader has challenged " +
                            (targetParty != null ? target.getName() + "'s party" : target.getName()) + " to a duel!");
                }
            }
        }

        // Build message for target
        String targetMsg = ChatColor.GREEN + "";
        if (challengerParty != null) {
            targetMsg += challenger.getName() + "'s party (" + challengerTeam.size() + " players) has";
        } else {
            targetMsg += challenger.getName() + " has";
        }
        targetMsg += " challenged ";
        if (targetParty != null) {
            targetMsg += "your party (" + targetTeam.size() + " players)";
        } else {
            targetMsg += "you";
        }
        targetMsg += " to a duel!";

        // Send to target
        target.sendMessage(ChatColor.YELLOW + "════════════════════════════════");
        target.sendMessage(targetMsg);
        target.sendMessage(ChatColor.GRAY + "Map: " + ChatColor.GOLD + mapName);

        if (challengerParty != null || targetParty != null) {
            target.sendMessage(ChatColor.AQUA + "Match Type: " +
                    ChatColor.WHITE + challengerTeam.size() + "v" + targetTeam.size());
        }

        // Notify target's party members
        if (targetParty != null) {
            for (Player member : targetTeam) {
                if (!member.equals(target)) {
                    member.sendMessage(ChatColor.YELLOW + "════════════════════════════════");
                    member.sendMessage(ChatColor.GREEN + "Your party has been challenged to a duel by " +
                            (challengerParty != null ? challenger.getName() + "'s party" : challenger.getName()) + "!");
                    member.sendMessage(ChatColor.GRAY + "Any party member can accept this challenge.");
                    member.sendMessage(ChatColor.GRAY + "Type " + ChatColor.YELLOW + "/duel accept " + challenger.getName() +
                            ChatColor.GRAY + " to accept");
                }
            }
        }

        // Send clickable accept/decline message
        String clickableMessage = "[\"\", " +
                "{\"text\":\"[\",\"color\":\"gray\"}, " +
                "{\"text\":\"ACCEPT\",\"color\":\"green\",\"bold\":true," +
                "\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/duel accept " + challenger.getName() + "\"}," +
                "\"hoverEvent\":{\"action\":\"show_text\",\"value\":\"Click to accept the duel\"}}, " +
                "{\"text\":\"]\",\"color\":\"gray\"}, " +
                "{\"text\":\" or \",\"color\":\"white\"}, " +
                "{\"text\":\"[\",\"color\":\"gray\"}, " +
                "{\"text\":\"DECLINE\",\"color\":\"red\",\"bold\":true," +
                "\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/duel decline " + challenger.getName() + "\"}," +
                "\"hoverEvent\":{\"action\":\"show_text\",\"value\":\"Click to decline the duel\"}}, " +
                "{\"text\":\"]\",\"color\":\"gray\"}" +
                "]";

        // Send clickable message to all relevant players
        if (targetParty != null) {
            for (Player member : targetTeam) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        "tellraw " + member.getName() + " " + clickableMessage);
            }
        } else {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                    "tellraw " + target.getName() + " " + clickableMessage);
        }

        target.sendMessage(ChatColor.YELLOW + "════════════════════════════════");

        // Store the request with party information
        DuelRequest request = new DuelRequest(challengerId, targetId, mapName, challengerParty, targetParty);
        pendingDuels.put(targetId, request);

        // Also store for all party members if target is in a party
        if (targetParty != null) {
            for (UUID memberId : targetParty.getMembers()) {
                if (!memberId.equals(targetId)) {
                    pendingDuels.put(memberId, request);
                }
            }
        }

        // Store the map name
        MapSelectGUI.setSelectedMap(targetId, mapName);

        // Create expiration timer
        int taskId = Bukkit.getScheduler().scheduleSyncDelayedTask(plugin, () -> {
            // Check if the request is still pending
            if (pendingDuels.containsKey(targetId) && pendingDuels.get(targetId).challengerId.equals(challengerId)) {
                // Clean up for all party members
                if (targetParty != null) {
                    for (UUID memberId : targetParty.getMembers()) {
                        pendingDuels.remove(memberId);
                    }
                } else {
                    pendingDuels.remove(targetId);
                }

                duelTimers.remove(targetId);

                // Clean up challenger to target mapping
                if (challengerToTarget.containsKey(challengerId) &&
                        challengerToTarget.get(challengerId).equals(targetId)) {
                    challengerToTarget.remove(challengerId);
                }

                Player onlineChallenger = Bukkit.getPlayer(challengerId);
                Player onlineTarget = Bukkit.getPlayer(targetId);

                if (onlineChallenger != null) {
                    onlineChallenger.sendMessage(ChatColor.RED + "Your duel request to " + target.getName() + " has expired.");
                }

                if (onlineTarget != null) {
                    onlineTarget.sendMessage(ChatColor.RED + "Duel request from " + challenger.getName() + " has expired.");
                }

                // Notify party members
                if (targetParty != null) {
                    for (Player member : targetParty.getOnlineMembers()) {
                        if (!member.equals(onlineTarget)) {
                            member.sendMessage(ChatColor.RED + "The duel request from " + challenger.getName() + " has expired.");
                        }
                    }
                }
            }
        }, REQUEST_EXPIRY_TIME * 20L);

        duelTimers.put(targetId, taskId);
    }

    /**
     * Handles when a player accepts a duel request with party support.
     *
     * @param player The player accepting the request
     * @param challengerName The name of the challenger (optional)
     */
    private void handleAcceptDuel(Player player, String challengerName) {
        UUID playerId = player.getUniqueId();

        if (!pendingDuels.containsKey(playerId)) {
            player.sendMessage(ChatColor.RED + "You don't have any pending duel requests!");
            return;
        }

        DuelRequest request = pendingDuels.get(playerId);
        UUID challengerId = request.challengerId;
        Player challenger = Bukkit.getPlayer(challengerId);

        // If challenger name is specified, verify it matches
        if (challengerName != null && challenger != null &&
                !challenger.getName().equalsIgnoreCase(challengerName)) {
            player.sendMessage(ChatColor.RED + "You don't have a duel request from " + challengerName + "!");
            return;
        }

        if (challenger == null || !challenger.isOnline()) {
            player.sendMessage(ChatColor.RED + "The player who challenged you is no longer online!");
            cleanupDuelRequest(request);
            return;
        }

        // Get party managers
        PartyManager partyManager = PartyManager.getInstance();
        GameManager gameManager = GameManager.getInstance();

        // Check current parties (they might have changed since the request)
        Party currentChallengerParty = partyManager.getParty(challengerId);
        Party currentAccepterParty = partyManager.getParty(playerId);

        // Build team lists
        List<Player> challengerTeam = new ArrayList<>();
        List<Player> accepterTeam = new ArrayList<>();

        // Add challenger's team
        if (currentChallengerParty != null) {
            for (UUID memberId : currentChallengerParty.getMembers()) {
                Player member = Bukkit.getPlayer(memberId);
                if (member != null && member.isOnline()) {
                    challengerTeam.add(member);
                }
            }
        } else {
            challengerTeam.add(challenger);
        }

        // Add accepter's team
        if (currentAccepterParty != null) {
            for (UUID memberId : currentAccepterParty.getMembers()) {
                Player member = Bukkit.getPlayer(memberId);
                if (member != null && member.isOnline()) {
                    accepterTeam.add(member);
                }
            }
        } else {
            accepterTeam.add(player);
        }

        // Check if any players are in a game
        for (Player p : challengerTeam) {
            if (gameManager.isInGame(p.getUniqueId())) {
                player.sendMessage(ChatColor.RED + "Cannot start duel - " + p.getName() + " is already in a game!");
                challenger.sendMessage(ChatColor.RED + "Cannot start duel - " + p.getName() + " is already in a game!");
                cleanupDuelRequest(request);
                return;
            }
        }

        for (Player p : accepterTeam) {
            if (gameManager.isInGame(p.getUniqueId())) {
                player.sendMessage(ChatColor.RED + "Cannot start duel - " + p.getName() + " is already in a game!");
                challenger.sendMessage(ChatColor.RED + "Cannot start duel - " + p.getName() + " is already in a game!");
                cleanupDuelRequest(request);
                return;
            }
        }

        // Get the map name
        String mapName = request.mapName;
        if (mapName == null) {
            mapName = ConfigManager.getInstance().getDefaultMapName();
        }

        // Create the game
        Game game = gameManager.createGame(mapName);
        if (game == null) {
            player.sendMessage(ChatColor.RED + "Failed to create game!");
            challenger.sendMessage(ChatColor.RED + "Failed to create game!");
            cleanupDuelRequest(request);
            return;
        }

        // RANDOMIZE TEAM COLORS
        boolean challengerIsRed = new Random().nextBoolean();

        // Add all players to the game FIRST, then assign teams
        boolean success = true;

        // Add all players to game
        for (Player member : challengerTeam) {
            if (!gameManager.addPlayerToGame(member, game)) {
                success = false;
                break;
            }
        }

        if (success) {
            for (Player member : accepterTeam) {
                if (!gameManager.addPlayerToGame(member, game)) {
                    success = false;
                    break;
                }
            }
        }

        // Now assign teams AFTER all players are added
        if (success) {
            // Clear any existing team assignments first
            game.getRedTeam().clearPlayers();
            game.getBlueTeam().clearPlayers();

            // Assign challenger's team
            for (Player member : challengerTeam) {
                if (challengerIsRed) {
                    game.getRedTeam().addPlayer(member.getUniqueId());
                } else {
                    game.getBlueTeam().addPlayer(member.getUniqueId());
                }
            }

            // Assign accepter's team
            for (Player member : accepterTeam) {
                if (challengerIsRed) {
                    game.getBlueTeam().addPlayer(member.getUniqueId());
                } else {
                    game.getRedTeam().addPlayer(member.getUniqueId());
                }
            }
        }

        if (!success) {
            // Clean up on failure
            for (Player p : challengerTeam) {
                gameManager.removePlayerFromGame(p.getUniqueId());
            }
            for (Player p : accepterTeam) {
                gameManager.removePlayerFromGame(p.getUniqueId());
            }

            gameManager.endGame(game.getGameId());
            player.sendMessage(ChatColor.RED + "Failed to start duel!");
            challenger.sendMessage(ChatColor.RED + "Failed to start duel!");
            cleanupDuelRequest(request);
            return;
        }

        // Success - announce to all players
        String matchType = challengerTeam.size() + "v" + accepterTeam.size();

        game.broadcast(ChatColor.GREEN + "════════════════════════════════");
        if (challengerTeam.size() > 1 || accepterTeam.size() > 1) {
            game.broadcast(ChatColor.AQUA + "Party Duel Starting! (" + matchType + ")");
        } else {
            game.broadcast(ChatColor.GREEN + "Duel Starting!");
        }

        // Display teams with their actual assigned colors
        if (challengerIsRed) {
            game.broadcast(ChatColor.RED + "Red Team: " + getTeamNames(challengerTeam));
            game.broadcast(ChatColor.BLUE + "Blue Team: " + getTeamNames(accepterTeam));
        } else {
            game.broadcast(ChatColor.RED + "Red Team: " + getTeamNames(accepterTeam));
            game.broadcast(ChatColor.BLUE + "Blue Team: " + getTeamNames(challengerTeam));
        }

        game.broadcast(ChatColor.GREEN + "════════════════════════════════");

        // Clean up
        cleanupDuelRequest(request);
    }

    /**
     * Helper method to get team member names as a formatted string
     */
    private String getTeamNames(List<Player> team) {
        if (team.size() == 1) {
            return team.get(0).getName();
        }

        StringBuilder names = new StringBuilder();
        for (int i = 0; i < team.size(); i++) {
            names.append(team.get(i).getName());
            if (i < team.size() - 1) {
                names.append(", ");
            }
        }
        return names.toString() + " (" + team.size() + " players)";
    }

    /**
     * Handles when a player declines a duel request.
     *
     * @param player The player declining the request
     * @param challengerName The name of the challenger (optional)
     */
    private void handleDeclineDuel(Player player, String challengerName) {
        UUID playerId = player.getUniqueId();

        if (!pendingDuels.containsKey(playerId)) {
            player.sendMessage(ChatColor.RED + "You don't have any pending duel requests!");
            return;
        }

        DuelRequest request = pendingDuels.get(playerId);
        UUID challengerId = request.challengerId;
        Player challenger = Bukkit.getPlayer(challengerId);

        // If challenger name is specified, verify it matches
        if (challengerName != null && challenger != null &&
                !challenger.getName().equalsIgnoreCase(challengerName)) {
            player.sendMessage(ChatColor.RED + "You don't have a duel request from " + challengerName + "!");
            return;
        }

        // Send messages
        player.sendMessage(ChatColor.YELLOW + "You declined the duel request.");

        if (challenger != null && challenger.isOnline()) {
            challenger.sendMessage(ChatColor.RED + player.getName() + " declined your duel request.");
        }

        // Notify parties if applicable
        PartyManager partyManager = PartyManager.getInstance();
        Party accepterParty = partyManager.getParty(playerId);

        if (accepterParty != null) {
            for (Player member : accepterParty.getOnlineMembers()) {
                if (!member.equals(player)) {
                    member.sendMessage(ChatColor.YELLOW + player.getName() + " declined the duel request.");
                }
            }
        }

        // Clean up
        cleanupDuelRequest(request);
    }

    /**
     * Handles when a player cancels a duel request they sent.
     *
     * @param player The player canceling their request
     */
    private void handleCancelDuel(Player player) {
        UUID playerId = player.getUniqueId();

        // Find if this player has sent any request
        UUID targetId = challengerToTarget.get(playerId);

        if (targetId == null) {
            player.sendMessage(ChatColor.RED + "You don't have any outgoing duel requests!");
            return;
        }

        DuelRequest request = pendingDuels.get(targetId);
        if (request == null || !request.challengerId.equals(playerId)) {
            player.sendMessage(ChatColor.RED + "You don't have any outgoing duel requests!");
            challengerToTarget.remove(playerId); // Clean up stale mapping
            return;
        }

        Player target = Bukkit.getPlayer(targetId);

        // Send messages
        player.sendMessage(ChatColor.YELLOW + "You cancelled your duel request.");

        if (target != null && target.isOnline()) {
            target.sendMessage(ChatColor.RED + player.getName() + " cancelled their duel request.");
        }

        // Notify target party if applicable
        if (request.targetParty != null) {
            for (Player member : request.targetParty.getOnlineMembers()) {
                if (!member.equals(target)) {
                    member.sendMessage(ChatColor.RED + player.getName() + " cancelled their duel request.");
                }
            }
        }

        // Clean up
        cleanupDuelRequest(request);
    }

    /**
     * Cleans up a duel request and all associated data
     */
    private void cleanupDuelRequest(DuelRequest request) {
        // Remove from pending duels
        pendingDuels.remove(request.targetId);

        // Remove for all party members if target was in a party
        if (request.targetParty != null) {
            for (UUID memberId : request.targetParty.getMembers()) {
                pendingDuels.remove(memberId);
            }
        }

        // Cancel timer
        cancelDuelTimer(request.targetId);

        // Remove challenger to target mapping
        challengerToTarget.remove(request.challengerId);
    }

    /**
     * Cleans up pending duel when GUI is closed without selection
     */
    public static void cleanupPendingDuel(UUID playerId) {
        challengerToTarget.remove(playerId);
    }

    /**
     * Cancels a duel request timer.
     *
     * @param targetId The UUID of the target player
     */
    private void cancelDuelTimer(UUID targetId) {
        if (duelTimers.containsKey(targetId)) {
            int taskId = duelTimers.get(targetId);
            Bukkit.getScheduler().cancelTask(taskId);
            duelTimers.remove(targetId);
        }
    }
}