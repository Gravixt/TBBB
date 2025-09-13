package me.term4.termbridgev2.party;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import java.util.*;

/**
 * Represents a party of players.
 */
public class Party {
    private final UUID id;
    private UUID leaderId;
    private final Set<UUID> members;
    private final long createdAt;

    public Party(UUID leaderId) {
        this.id = UUID.randomUUID();
        this.leaderId = leaderId;
        this.members = Collections.synchronizedSet(new HashSet<>());
        this.members.add(leaderId);
        this.createdAt = System.currentTimeMillis();
    }

    public UUID getId() {
        return id;
    }

    public UUID getLeaderId() {
        return leaderId;
    }

    public void setLeader(UUID leaderId) {
        if (members.contains(leaderId)) {
            this.leaderId = leaderId;
        }
    }

    public Set<UUID> getMembers() {
        return new HashSet<>(members);
    }

    public boolean isLeader(UUID playerId) {
        return leaderId.equals(playerId);
    }

    public boolean isMember(UUID playerId) {
        return members.contains(playerId);
    }

    public boolean isFull() {
        return members.size() >= PartyManager.getInstance().getMaxPartySize();
    }

    public void addMember(UUID playerId) {
        members.add(playerId);
    }

    public void removeMember(UUID playerId) {
        members.remove(playerId);
    }

    public int getSize() {
        return members.size();
    }

    /**
     * Broadcasts a message to all party members.
     */
    public void broadcast(String message) {
        for (UUID memberId : members) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null) {
                member.sendMessage(ChatColor.DARK_AQUA + "[Party] " + ChatColor.RESET + message);
            }
        }
    }

    /**
     * Gets online party members.
     */
    public List<Player> getOnlineMembers() {
        List<Player> online = new ArrayList<>();
        for (UUID memberId : members) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null) {
                online.add(member);
            }
        }
        return online;
    }
}