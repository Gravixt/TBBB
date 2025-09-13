package me.term4.termbridgev2.party;

import java.util.UUID;

/**
 * Represents a pending party invitation.
 */
public class PartyInvite {
    private final UUID partyId;
    private final UUID inviterId;
    private final UUID targetId;
    private final long timestamp;

    public PartyInvite(UUID partyId, UUID inviterId, UUID targetId) {
        this.partyId = partyId;
        this.inviterId = inviterId;
        this.targetId = targetId;
        this.timestamp = System.currentTimeMillis();
    }

    public UUID getPartyId() {
        return partyId;
    }

    public UUID getInviterId() {
        return inviterId;
    }

    public UUID getTargetId() {
        return targetId;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public boolean isExpired(long timeout) {
        return System.currentTimeMillis() - timestamp > timeout;
    }
}