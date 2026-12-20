package net.killerandplayer.game;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Holds the server-side state for one Killer & Player round.
 * Player selection, combat rules, rewards and the HUD will be added in later stages.
 */
public final class RoundManager {
    private RoundPhase phase = RoundPhase.WAITING;
    private long remainingSeconds;
    private UUID killerId;
    private final Map<UUID, GameRole> roles = new LinkedHashMap<>();

    public RoundPhase getPhase() {
        return phase;
    }

    public long getRemainingSeconds() {
        return remainingSeconds;
    }

    public UUID getKillerId() {
        return killerId;
    }

    public Map<UUID, GameRole> getRoles() {
        return Collections.unmodifiableMap(roles);
    }

    public GameRole getRole(UUID playerId) {
        return roles.getOrDefault(playerId, GameRole.NONE);
    }

    public boolean isRunning() {
        return phase == RoundPhase.RUNNING;
    }

    /** Starts a round clock. Role assignment is intentionally handled by a later game-flow stage. */
    public boolean start(long durationSeconds) {
        if (phase == RoundPhase.RUNNING || durationSeconds <= 0) {
            return false;
        }

        remainingSeconds = durationSeconds;
        phase = RoundPhase.RUNNING;
        return true;
    }

    /** Called once per second by the future server tick integration. */
    public void tickSecond() {
        if (phase != RoundPhase.RUNNING) {
            return;
        }

        if (remainingSeconds > 0) {
            remainingSeconds--;
        }

        if (remainingSeconds == 0) {
            finish();
        }
    }

    public void setKiller(UUID playerId) {
        killerId = playerId;
        if (playerId != null) {
            roles.put(playerId, GameRole.KILLER);
        }
    }

    public void setCitizen(UUID playerId) {
        if (playerId != null && !playerId.equals(killerId)) {
            roles.put(playerId, GameRole.CITIZEN);
        }
    }

    public void removeParticipant(UUID playerId) {
        roles.remove(playerId);
        if (playerId != null && playerId.equals(killerId)) {
            killerId = null;
        }
    }

    public void finish() {
        phase = RoundPhase.FINISHED;
        remainingSeconds = 0;
    }

    public void reset() {
        phase = RoundPhase.WAITING;
        remainingSeconds = 0;
        killerId = null;
        roles.clear();
    }
}
