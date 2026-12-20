package net.killerandplayer.game;

import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Owns the multiplayer round state. It has no dependency on the optional NPC test module. */
public final class RoundManager {
    private RoundPhase phase = RoundPhase.WAITING;
    private long remainingSeconds;
    private UUID killerId;
    private int tickCounter;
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

    public int getParticipantCount() {
        return roles.size();
    }

    public boolean isParticipant(UUID playerId) {
        return roles.containsKey(playerId);
    }

    public boolean isRunning() {
        return phase == RoundPhase.RUNNING;
    }

    public boolean join(ServerPlayerEntity player) {
        if (phase == RoundPhase.RUNNING || roles.containsKey(player.getUuid())) {
            return false;
        }
        roles.put(player.getUuid(), GameRole.NONE);
        player.sendMessage(Text.translatable("message.kap.joined"), false);
        return true;
    }

    public boolean leave(ServerPlayerEntity player) {
        if (phase == RoundPhase.RUNNING || !roles.containsKey(player.getUuid())) {
            return false;
        }
        roles.remove(player.getUuid());
        player.sendMessage(Text.translatable("message.kap.left"), false);
        return true;
    }

    public boolean start(MinecraftServer server, long durationSeconds) {
        if (phase == RoundPhase.RUNNING || durationSeconds <= 0 || roles.size() < 2) {
            return false;
        }

        List<UUID> candidates = new ArrayList<>(roles.keySet());
        Collections.shuffle(candidates);
        killerId = candidates.getFirst();

        for (UUID participantId : candidates) {
            roles.put(participantId, participantId.equals(killerId) ? GameRole.KILLER : GameRole.CITIZEN);
        }

        remainingSeconds = durationSeconds;
        tickCounter = 0;
        phase = RoundPhase.RUNNING;

        int effectDuration = (int) Math.min(durationSeconds * 20L, Integer.MAX_VALUE);
        ServerPlayerEntity killer = server.getPlayerManager().getPlayer(killerId);
        if (killer != null) {
            killer.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, effectDuration, 2));
            killer.sendMessage(Text.translatable("message.kap.role_killer"), false);
        }

        for (Map.Entry<UUID, GameRole> entry : roles.entrySet()) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            if (entry.getValue() == GameRole.CITIZEN) {
                player.sendMessage(Text.translatable("message.kap.role_citizen"), false);
            }
        }

        broadcast(server, Text.translatable("message.kap.round_started"));
        broadcast(server, Text.translatable("message.kap.timer", formatTime(remainingSeconds)));
        return true;
    }

    public void tick(MinecraftServer server) {
        if (phase != RoundPhase.RUNNING) {
            return;
        }

        tickCounter++;
        if (tickCounter < 20) {
            return;
        }
        tickCounter = 0;

        if (remainingSeconds > 0) {
            remainingSeconds--;
        }

        Text timer = Text.translatable("message.kap.timer", formatTime(remainingSeconds));
        for (UUID participantId : roles.keySet()) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(participantId);
            if (player != null) {
                player.sendMessage(timer, true);
            }
        }

        if (remainingSeconds <= 0) {
            phase = RoundPhase.FINISHED;
            broadcast(server, Text.translatable("message.kap.time_up"));
        }
    }

    public void handleDeath(MinecraftServer server, ServerPlayerEntity deadPlayer, ServerPlayerEntity attacker) {
        if (phase != RoundPhase.RUNNING || !roles.containsKey(deadPlayer.getUuid())) {
            return;
        }

        GameRole deadRole = getRole(deadPlayer.getUuid());
        GameRole attackerRole = attacker == null ? GameRole.NONE : getRole(attacker.getUuid());

        if (deadRole == GameRole.KILLER) {
            phase = RoundPhase.FINISHED;
            remainingSeconds = 0;
            if (attackerRole == GameRole.CITIZEN) {
                broadcast(server, Text.translatable("message.kap.killer_defeated", attacker.getName()));
                attacker.sendMessage(Text.translatable("message.kap.winner_reward_notice"), false);
            } else {
                broadcast(server, Text.translatable("message.kap.killer_defeated_unknown"));
            }
            return;
        }

        if (deadRole == GameRole.CITIZEN && attackerRole == GameRole.KILLER) {
            broadcast(server, Text.translatable("message.kap.citizen_eliminated", deadPlayer.getName()));
        }
    }

    public void handleDisconnect(MinecraftServer server, UUID playerId) {
        if (phase == RoundPhase.RUNNING && playerId.equals(killerId)) {
            phase = RoundPhase.FINISHED;
            remainingSeconds = 0;
            broadcast(server, Text.translatable("message.kap.killer_left"));
        }
        roles.remove(playerId);
    }

    public boolean stop(MinecraftServer server) {
        if (phase != RoundPhase.RUNNING) {
            return false;
        }
        phase = RoundPhase.FINISHED;
        remainingSeconds = 0;
        broadcast(server, Text.translatable("message.kap.round_stopped"));
        return true;
    }

    public void reset() {
        phase = RoundPhase.WAITING;
        remainingSeconds = 0;
        killerId = null;
        tickCounter = 0;
        roles.clear();
    }

    private void broadcast(MinecraftServer server, Text message) {
        for (UUID participantId : roles.keySet()) {
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(participantId);
            if (player != null) {
                player.sendMessage(message, false);
            }
        }
    }

    private static String formatTime(long totalSeconds) {
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        return hours > 0
                ? String.format("%d:%02d:%02d", hours, minutes, seconds)
                : String.format("%02d:%02d", minutes, seconds);
    }
}
