package net.killerandplayer.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Stores the authoritative state for one multiplayer round.
 * This class has no Minecraft dependencies so its rules can be tested
 * independently from the game integration layer.
 */
public final class RoundManager {
    private RoundPhase phase = RoundPhase.WAITING;
    private long remainingSeconds;
    private UUID killerId;
    private final Set<UUID> waitingPlayers = new LinkedHashSet<>();
    private final Map<UUID, GameRole> roles = new LinkedHashMap<>();
    private final Set<UUID> eliminatedPlayers = new LinkedHashSet<>();

    public RoundPhase getPhase() {
        return phase;
    }

    public long getRemainingSeconds() {
        return remainingSeconds;
    }

    public UUID getKillerId() {
        return killerId;
    }

    public int getWaitingPlayerCount() {
        return waitingPlayers.size();
    }

    public int getParticipantCount() {
        return roles.size();
    }

    public Map<UUID, GameRole> getRoles() {
        return Collections.unmodifiableMap(roles);
    }

    public Set<UUID> getWaitingPlayers() {
        return Collections.unmodifiableSet(waitingPlayers);
    }

    public Set<UUID> getEliminatedPlayers() {
        return Collections.unmodifiableSet(eliminatedPlayers);
    }

    public GameRole getRole(UUID playerId) {
        return roles.getOrDefault(playerId, GameRole.NONE);
    }

    public boolean isRunning() {
        return phase == RoundPhase.RUNNING;
    }

    public boolean joinWaitingList(UUID playerId) {
        if (playerId == null || phase != RoundPhase.WAITING || roles.containsKey(playerId)) {
            return false;
        }
        return waitingPlayers.add(playerId);
    }

    public boolean leaveWaitingList(UUID playerId) {
        return phase == RoundPhase.WAITING && playerId != null && waitingPlayers.remove(playerId);
    }

    /**
     * Starts a round and chooses exactly one Killer uniformly at random.
     * A fresh round always starts with clean role and elimination state.
     */
    public boolean start(long durationSeconds) {
        if (phase != RoundPhase.WAITING || durationSeconds <= 0 || waitingPlayers.size() < 2) {
            return false;
        }

        resetRoundData();
        List<UUID> players = new ArrayList<>(waitingPlayers);
        UUID selectedKiller = players.get(ThreadLocalRandom.current().nextInt(players.size()));

        for (UUID playerId : players) {
            roles.put(playerId, playerId.equals(selectedKiller) ? GameRole.KILLER : GameRole.CITIZEN);
        }

        killerId = selectedKiller;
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

    public boolean eliminate(UUID playerId) {
        if (phase != RoundPhase.RUNNING || playerId == null || !roles.containsKey(playerId)) {
            return false;
        }

        if (!eliminatedPlayers.add(playerId)) {
            return false;
        }

        if (playerId.equals(killerId)) {
            finish();
            return true;
        }

        long livingCitizens = roles.entrySet().stream()
                .filter(entry -> entry.getValue() == GameRole.CITIZEN)
                .filter(entry -> !eliminatedPlayers.contains(entry.getKey()))
                .count();

        if (livingCitizens == 0) {
            finish();
        }
        return true;
    }

    public boolean removeParticipant(UUID playerId) {
        if (playerId == null) {
            return false;
        }

        boolean removedFromWaiting = waitingPlayers.remove(playerId);
        if (phase != RoundPhase.RUNNING || !roles.containsKey(playerId)) {
            return removedFromWaiting;
        }

        if (playerId.equals(killerId)) {
            finish();
            return true;
        }

        return eliminate(playerId);
    }

    public void finish() {
        if (phase == RoundPhase.RUNNING) {
            phase = RoundPhase.FINISHED;
            remainingSeconds = 0;
        }
    }

    public void reset() {
        phase = RoundPhase.WAITING;
        remainingSeconds = 0;
        killerId = null;
        waitingPlayers.clear();
        resetRoundData();
    }

    private void resetRoundData() {
        roles.clear();
        eliminatedPlayers.clear();
        killerId = null;
    }
}
