package net.killerandplayer.game;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Stores the core state for a single game round.
 *
 * This foundation deliberately avoids Minecraft internals until the
 * 26.2 Mojang-mapped gameplay layer is migrated and verified.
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

    public boolean start(long durationSeconds) {
        if (phase == RoundPhase.RUNNING || durationSeconds <= 0) {
            return false;
        }

        remainingSeconds = durationSeconds;
        phase = RoundPhase.RUNNING;
        return true;
    }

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
