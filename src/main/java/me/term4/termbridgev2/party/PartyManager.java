package me.term4.termbridgev2.party;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages party system for grouping players together.
 */
public class PartyManager {
    private static PartyManager instance;
    private final Map<UUID, Party> playerParties = new ConcurrentHashMap<>();
    private final Map<UUID, Party> parties = new ConcurrentHashMap<>();
    private final Map<UUID, PartyInvite> pendingInvites = new ConcurrentHashMap<>();

    // Config values
    private int maxPartySize = 20;
    private long inviteTimeout = 60000; // 60 seconds

    private PartyManager() {}

    public static PartyManager getInstance() {
        if (instance == null) {
            instance = new PartyManager();
        }
        return instance;
    }

    /**
     * Checks if a player has a pending party invite.
     *
     * @param playerId The player's UUID
     * @return true if the player has a pending invite
     */
    public boolean hasPendingInvite(UUID playerId) {
        return pendingInvites.containsKey(playerId);
    }

    /**
     * Declines a party invite for a player.
     *
     * @param player The player declining the invite
     */
    public void declineInvite(Player player) {
        PartyInvite invite = pendingInvites.remove(player.getUniqueId());
        if (invite != null) {
            Player inviter = Bukkit.getPlayer(invite.getInviterId());
            if (inviter != null && inviter.isOnline()) {
                inviter.sendMessage(ChatColor.RED + player.getName() + " declined your party invite.");
            }
        }
    }

    /**
     * Creates a party with a player as leader.
     * Modified to be silent (no message sent).
     *
     * @param leader The player who will be the party leader
     * @return The created party, or null if player is already in a party
     */
    public Party createParty(Player leader) {
        if (isInParty(leader.getUniqueId())) {
            return null;
        }

        Party party = new Party(leader.getUniqueId());
        parties.put(party.getId(), party);
        playerParties.put(leader.getUniqueId(), party);

        // REMOVED: No longer sends "Party created!" message
        // Parties are created silently when inviting

        return party;
    }

    /**
     * Disbands a party.
     */
    public void disbandParty(Party party) {
        for (UUID memberId : party.getMembers()) {
            playerParties.remove(memberId);
            Player member = Bukkit.getPlayer(memberId);
            if (member != null) {
                member.sendMessage(ChatColor.RED + "The party has been disbanded.");
            }
        }
        parties.remove(party.getId());
    }

    /**
     * Adds a player to a party.
     */
    public boolean addPlayerToParty(Player player, Party party) {
        if (isInParty(player.getUniqueId())) {
            return false;
        }

        if (party.isFull()) {
            return false;
        }

        party.addMember(player.getUniqueId());
        playerParties.put(player.getUniqueId(), party);

        // Notify party members
        party.broadcast(ChatColor.GREEN + player.getName() + " has joined the party!");
        return true;
    }

    /**
     * Removes a player from their party.
     */
    public void removePlayerFromParty(Player player) {
        Party party = getParty(player.getUniqueId());
        if (party == null) return;

        UUID playerId = player.getUniqueId();
        party.removeMember(playerId);
        playerParties.remove(playerId);

        // Check if party should be disbanded
        if (party.getMembers().isEmpty()) {
            disbandParty(party);
        } else {
            party.broadcast(ChatColor.YELLOW + player.getName() + " has left the party.");

            // If leader left, promote new leader
            if (party.getLeaderId().equals(playerId) && !party.getMembers().isEmpty()) {
                UUID newLeaderId = party.getMembers().iterator().next();
                party.setLeader(newLeaderId);
                Player newLeader = Bukkit.getPlayer(newLeaderId);
                if (newLeader != null) {
                    party.broadcast(ChatColor.AQUA + newLeader.getName() + " is now the party leader!");
                }
            }
        }
    }

    /**
     * Invites a player to a party.
     * Modified to NOT send the clickable message (that's handled by PartyCommand).
     *
     * @param inviter The player sending the invite
     * @param target The player being invited
     */
    public void invitePlayer(Player inviter, Player target) {
        Party party = getParty(inviter.getUniqueId());

        // Create party if doesn't exist
        if (party == null) {
            party = createParty(inviter);
        }

        // Check if inviter is leader
        if (!party.isLeader(inviter.getUniqueId())) {
            inviter.sendMessage(ChatColor.RED + "Only the party leader can invite players!");
            return;
        }

        // Check if target is already in a party
        if (isInParty(target.getUniqueId())) {
            inviter.sendMessage(ChatColor.RED + target.getName() + " is already in a party!");
            return;
        }

        // Check party size
        if (party.isFull()) {
            inviter.sendMessage(ChatColor.RED + "The party is full! (Max: " + maxPartySize + " players)");
            return;
        }

        // Create invite
        PartyInvite invite = new PartyInvite(party.getId(), inviter.getUniqueId(), target.getUniqueId());
        pendingInvites.put(target.getUniqueId(), invite);

        // Note: The actual messages and clickable buttons are sent by PartyCommand

        // Schedule timeout
        Bukkit.getScheduler().runTaskLater(Bukkit.getPluginManager().getPlugin("TermBridge"), () -> {
            if (pendingInvites.remove(target.getUniqueId()) != null) {
                target.sendMessage(ChatColor.RED + "Party invite from " + inviter.getName() + " has expired.");
            }
        }, inviteTimeout / 50); // Convert to ticks
    }

    /**
     * Accepts a party invite.
     *
     * @param player The player accepting the invite
     */
    public void acceptInvite(Player player) {
        PartyInvite invite = pendingInvites.remove(player.getUniqueId());
        if (invite == null) {
            player.sendMessage(ChatColor.RED + "You don't have any pending party invites!");
            return;
        }

        Party party = parties.get(invite.getPartyId());
        if (party == null) {
            player.sendMessage(ChatColor.RED + "That party no longer exists!");
            return;
        }

        if (party.isFull()) {
            player.sendMessage(ChatColor.RED + "That party is now full!");
            return;
        }

        // Add player to party
        party.addMember(player.getUniqueId());
        playerParties.put(player.getUniqueId(), party);

        // Notify everyone
        party.broadcast(ChatColor.GREEN + player.getName() + " has joined the party! (" +
                party.getSize() + "/" + maxPartySize + ")");

        Player inviter = Bukkit.getPlayer(invite.getInviterId());
        if (inviter != null && inviter.isOnline()) {
            inviter.sendMessage(ChatColor.GREEN + player.getName() + " accepted your party invite!");
        }
    }

    /**
     * Gets or creates a party for a player.
     * If the player isn't in a party, creates a solo party.
     * This ensures EVERY player always has a party.
     */
    public Party getOrCreateParty(Player player) {
        Party existing = getParty(player.getUniqueId());
        if (existing != null) {
            return existing;
        }

        // Create a solo party silently
        Party soloParty = new Party(player.getUniqueId());
        parties.put(soloParty.getId(), soloParty);
        playerParties.put(player.getUniqueId(), soloParty);
        return soloParty;
    }

    /**
     * Checks if a player is in a multi-person party (not solo).
     */
    public boolean isInMultiParty(UUID playerId) {
        Party party = getParty(playerId);
        return party != null && party.getSize() > 1;
    }

    /**
     * Gets a player's party.
     */
    public Party getParty(UUID playerId) {
        return playerParties.get(playerId);
    }

    /**
     * Checks if a player is in a party.
     */
    public boolean isInParty(UUID playerId) {
        return playerParties.containsKey(playerId);
    }

    /**
     * Gets all parties (for potential GUI or listing).
     */
    public Collection<Party> getAllParties() {
        return parties.values();
    }

    public void setMaxPartySize(int size) {
        this.maxPartySize = Math.max(2, Math.min(size, 100));
    }

    public int getMaxPartySize() {
        return maxPartySize;
    }

    public void setInviteTimeout(long timeout) {
        this.inviteTimeout = timeout;
    }

    public long getInviteTimeout() {
        return inviteTimeout;
    }

    /**
     * Cleans up invites for a disconnected player.
     */
    public void cleanupPlayerInvites(UUID playerId) {
        pendingInvites.remove(playerId);
    }

    /**
     * Cleans up all parties (for server shutdown).
     */
    public void cleanupAllParties() {
        for (Party party : parties.values()) {
            party.broadcast(ChatColor.RED + "Server is shutting down, party disbanded.");
        }
        parties.clear();
        playerParties.clear();
        pendingInvites.clear();
    }
}