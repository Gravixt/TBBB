package me.term4.termbridgev2.commands.party;

import me.term4.termbridgev2.party.Party;
import me.term4.termbridgev2.party.PartyManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Handles party-related commands.
 * Updated to auto-create parties and use clickable invites.
 */
public class PartyCommand implements CommandExecutor {
    private final PartyManager partyManager = PartyManager.getInstance();

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "This command can only be used by players.");
            return true;
        }

        Player player = (Player) sender;

        if (args.length == 0) {
            showHelp(player);
            return true;
        }

        String subCommand = args[0].toLowerCase();

        switch (subCommand) {
            // REMOVED "create" case - parties are now auto-created

            case "invite":
                if (args.length < 2) {
                    player.sendMessage(ChatColor.RED + "Usage: /party invite <player>");
                    return true;
                }
                handleInvite(player, args[1]);
                break;

            case "accept":
                handleAccept(player);
                break;

            case "decline":
            case "deny":
                handleDecline(player);
                break;

            case "leave":
                handleLeave(player);
                break;

            case "disband":
                handleDisband(player);
                break;

            case "kick":
                if (args.length < 2) {
                    player.sendMessage(ChatColor.RED + "Usage: /party kick <player>");
                    return true;
                }
                handleKick(player, args[1]);
                break;

            case "promote":
                if (args.length < 2) {
                    player.sendMessage(ChatColor.RED + "Usage: /party promote <player>");
                    return true;
                }
                handlePromote(player, args[1]);
                break;

            case "list":
            case "members":
                handleList(player);
                break;

            case "chat":
            case "c":
                if (args.length < 2) {
                    player.sendMessage(ChatColor.RED + "Usage: /party chat <message>");
                    return true;
                }
                handleChat(player, args);
                break;

            default:
                showHelp(player);
                break;
        }

        return true;
    }

    /**
     * Handles party invites with auto-creation and clickable messages.
     */
    private void handleInvite(Player player, String targetName) {
        Player target = Bukkit.getPlayer(targetName);
        if (target == null) {
            player.sendMessage(ChatColor.RED + "Player not found!");
            return;
        }

        if (target.equals(player)) {
            player.sendMessage(ChatColor.RED + "You cannot invite yourself!");
            return;
        }

        // Check if target is already in a party
        if (partyManager.isInParty(target.getUniqueId())) {
            Party targetParty = partyManager.getParty(target.getUniqueId());
            Party playerParty = partyManager.getParty(player.getUniqueId());

            // Check if they're in the same party
            if (playerParty != null && targetParty != null &&
                    playerParty.getId().equals(targetParty.getId())) {
                player.sendMessage(ChatColor.RED + target.getName() + " is already in your party!");
            } else {
                player.sendMessage(ChatColor.RED + target.getName() + " is already in another party!");
            }
            return;
        }

        // Auto-create party if sender isn't in one (silently)
        if (!partyManager.isInParty(player.getUniqueId())) {
            partyManager.createParty(player);
        }

        Party party = partyManager.getParty(player.getUniqueId());

        // Check if player is leader
        if (!party.isLeader(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the party leader can invite players!");
            return;
        }

        // Check party size
        if (party.getSize() >= partyManager.getMaxPartySize()) {
            player.sendMessage(ChatColor.RED + "Your party is full! (Max: " + partyManager.getMaxPartySize() + " players)");
            return;
        }

        // Send the invite with clickable buttons
        sendClickableInvite(player, target);
    }

    /**
     * Sends a party invite with clickable accept/decline buttons.
     */
    private void sendClickableInvite(Player inviter, Player target) {
        // Use PartyManager to handle the actual invite logic
        partyManager.invitePlayer(inviter, target);

        // Send messages
        inviter.sendMessage(ChatColor.GREEN + "Party invite sent to " + target.getName());

        target.sendMessage(ChatColor.YELLOW + "════════════════════════════════");
        target.sendMessage(ChatColor.GREEN + inviter.getName() + " has invited you to their party!");

        // Send clickable accept/decline message
        String clickableMessage = "[\"\", " +
                "{\"text\":\"[\",\"color\":\"gray\"}, " +
                "{\"text\":\"ACCEPT\",\"color\":\"green\",\"bold\":true," +
                "\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/party accept\"}," +
                "\"hoverEvent\":{\"action\":\"show_text\",\"value\":\"Click to join the party\"}}, " +
                "{\"text\":\"]\",\"color\":\"gray\"}, " +
                "{\"text\":\" or \",\"color\":\"white\"}, " +
                "{\"text\":\"[\",\"color\":\"gray\"}, " +
                "{\"text\":\"DECLINE\",\"color\":\"red\",\"bold\":true," +
                "\"clickEvent\":{\"action\":\"run_command\",\"value\":\"/party decline\"}," +
                "\"hoverEvent\":{\"action\":\"show_text\",\"value\":\"Click to decline the invite\"}}, " +
                "{\"text\":\"]\",\"color\":\"gray\"}" +
                "]";

        // Send the clickable message
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                "tellraw " + target.getName() + " " + clickableMessage);

        target.sendMessage(ChatColor.GRAY + "This invite expires in 60 seconds.");
        target.sendMessage(ChatColor.YELLOW + "════════════════════════════════");
    }

    private void handleAccept(Player player) {
        // Check if already in a party
        if (partyManager.isInParty(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You are already in a party! Use /party leave first.");
            return;
        }

        partyManager.acceptInvite(player);
    }

    private void handleDecline(Player player) {
        // Check if player is already in a party (meaning they already accepted)
        if (partyManager.isInParty(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You are already in a party! Use /party leave to leave.");
            return;
        }

        // Check if they have a pending invite
        if (!partyManager.hasPendingInvite(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You don't have any pending party invites!");
            return;
        }

        // Decline the invite
        partyManager.declineInvite(player);
        player.sendMessage(ChatColor.YELLOW + "You declined the party invite.");
    }



    private void handleLeave(Player player) {
        if (!partyManager.isInParty(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "You are not in a party!");
            return;
        }

        Party party = partyManager.getParty(player.getUniqueId());
        String partySize = String.valueOf(party.getSize());

        partyManager.removePlayerFromParty(player);
        player.sendMessage(ChatColor.YELLOW + "You have left the party.");

        // If party still exists after leaving, notify remaining members
        if (party.getSize() > 0) {
            party.broadcast(ChatColor.YELLOW + player.getName() + " has left the party. (" +
                    (party.getSize()) + "/" + partyManager.getMaxPartySize() + ")");
        }
    }

    private void handleDisband(Player player) {
        Party party = partyManager.getParty(player.getUniqueId());
        if (party == null) {
            player.sendMessage(ChatColor.RED + "You are not in a party!");
            return;
        }

        if (!party.isLeader(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the party leader can disband the party!");
            return;
        }

        partyManager.disbandParty(party);
    }

    private void handleKick(Player player, String targetName) {
        Party party = partyManager.getParty(player.getUniqueId());
        if (party == null) {
            player.sendMessage(ChatColor.RED + "You are not in a party!");
            return;
        }

        if (!party.isLeader(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the party leader can kick members!");
            return;
        }

        Player target = Bukkit.getPlayer(targetName);
        if (target == null) {
            player.sendMessage(ChatColor.RED + "Player not found!");
            return;
        }

        if (!party.isMember(target.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "That player is not in your party!");
            return;
        }

        if (target.equals(player)) {
            player.sendMessage(ChatColor.RED + "You cannot kick yourself! Use /party disband or /party leave");
            return;
        }

        partyManager.removePlayerFromParty(target);
        target.sendMessage(ChatColor.RED + "You have been kicked from the party.");
        party.broadcast(ChatColor.YELLOW + target.getName() + " has been kicked from the party.");
    }

    private void handlePromote(Player player, String targetName) {
        Party party = partyManager.getParty(player.getUniqueId());
        if (party == null) {
            player.sendMessage(ChatColor.RED + "You are not in a party!");
            return;
        }

        if (!party.isLeader(player.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "Only the party leader can promote members!");
            return;
        }

        Player target = Bukkit.getPlayer(targetName);
        if (target == null) {
            player.sendMessage(ChatColor.RED + "Player not found!");
            return;
        }

        if (!party.isMember(target.getUniqueId())) {
            player.sendMessage(ChatColor.RED + "That player is not in your party!");
            return;
        }

        if (target.equals(player)) {
            player.sendMessage(ChatColor.RED + "You are already the party leader!");
            return;
        }

        party.setLeader(target.getUniqueId());
        party.broadcast(ChatColor.AQUA + target.getName() + " has been promoted to party leader!");
    }

    private void handleList(Player player) {
        Party party = partyManager.getParty(player.getUniqueId());
        if (party == null) {
            player.sendMessage(ChatColor.RED + "You are not in a party!");
            return;
        }

        player.sendMessage(ChatColor.YELLOW + "════════ Party Members (" + party.getSize() + "/" +
                partyManager.getMaxPartySize() + ") ════════");

        for (UUID memberId : party.getMembers()) {
            Player member = Bukkit.getPlayer(memberId);
            String name = member != null ? member.getName() : "Offline Player";
            String status = member != null ? ChatColor.GREEN + " (Online)" : ChatColor.GRAY + " (Offline)";
            String role = party.isLeader(memberId) ? ChatColor.GOLD + " [Leader]" : "";

            player.sendMessage(ChatColor.WHITE + "• " + name + status + role);
        }
    }

    private void handleChat(Player player, String[] args) {
        Party party = partyManager.getParty(player.getUniqueId());
        if (party == null) {
            player.sendMessage(ChatColor.RED + "You are not in a party!");
            return;
        }

        StringBuilder message = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            message.append(args[i]).append(" ");
        }

        party.broadcast(ChatColor.AQUA + player.getName() + ChatColor.WHITE + ": " + message.toString().trim());
    }

    private void showHelp(Player player) {
        player.sendMessage(ChatColor.YELLOW + "════════ Party Commands ════════");
        // REMOVED: /party create from help
        player.sendMessage(ChatColor.GREEN + "/party invite <player>" + ChatColor.GRAY + " - Invite a player");
        player.sendMessage(ChatColor.GREEN + "/party accept" + ChatColor.GRAY + " - Accept a party invite");
        player.sendMessage(ChatColor.GREEN + "/party decline" + ChatColor.GRAY + " - Decline a party invite");
        player.sendMessage(ChatColor.GREEN + "/party leave" + ChatColor.GRAY + " - Leave your current party");
        player.sendMessage(ChatColor.GREEN + "/party list" + ChatColor.GRAY + " - List party members");
        player.sendMessage(ChatColor.GREEN + "/party chat <msg>" + ChatColor.GRAY + " - Send party message");
        player.sendMessage(ChatColor.YELLOW + "═══ Leader Commands ═══");
        player.sendMessage(ChatColor.GREEN + "/party kick <player>" + ChatColor.GRAY + " - Kick a member");
        player.sendMessage(ChatColor.GREEN + "/party promote <player>" + ChatColor.GRAY + " - Promote to leader");
        player.sendMessage(ChatColor.GREEN + "/party disband" + ChatColor.GRAY + " - Disband the party");
    }
}