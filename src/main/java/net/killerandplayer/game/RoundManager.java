package net.killerandplayer.game;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Owns one active round. Uses vanilla title packets and the vanilla boss bar.
 * Roles are revealed privately; no tracking, glowing, or strength effects are applied.
 */
public final class RoundManager {
    private static final int ROLE_ROLL_TICKS = 100;
    private static final int ROLE_ROLL_STEP_TICKS = 4;
    private static final String[] ROLL_FRAMES = {
        "KILLER & PLAYER", "SELECTING ROLES", "KILLER & PLAYER", "SELECTING ROLES"
    };

    private static final Map<UUID, GameRole> ROLES = new HashMap<>();
    private static final Set<UUID> LIVING_PLAYERS = new HashSet<>();

    private static UUID killerId;
    private static MinecraftServer activeServer;
    private static ServerBossEvent timerBar;
    private static boolean selecting;
    private static boolean running;
    private static int selectionTicks;
    private static int remainingTicks;
    private static int totalTicks;

    private RoundManager() {
    }

    public static void registerEvents() {
        ServerTickEvents.END_SERVER_TICK.register(RoundManager::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayer player) {
                onPlayerDeath(player, damageSource);
            }
        });
    }

    public static boolean start(MinecraftServer server, int durationMinutes) {
        if (selecting || running) {
            return false;
        }

        List<ServerPlayer> participants = new ArrayList<>(server.getPlayerList().getPlayers());
        if (participants.size() < 2) {
            return false;
        }

        ROLES.clear();
        LIVING_PLAYERS.clear();
        activeServer = server;

        ServerPlayer selectedKiller = participants.get(
            ThreadLocalRandom.current().nextInt(participants.size())
        );
        killerId = selectedKiller.getUUID();

        for (ServerPlayer player : participants) {
            GameRole role = player.getUUID().equals(killerId)
                ? GameRole.KILLER
                : GameRole.PLAYER;
            ROLES.put(player.getUUID(), role);
            if (role == GameRole.PLAYER) {
                LIVING_PLAYERS.add(player.getUUID());
            }
        }

        totalTicks = durationMinutes * 60 * 20;
        remainingTicks = totalTicks;
        selectionTicks = 0;
        selecting = true;
        running = false;

        timerBar = new ServerBossEvent(
            UUID.randomUUID(),
            Component.literal("Killer & Player"),
            BossEvent.BossBarColor.GREEN,
            BossEvent.BossBarOverlay.PROGRESS
        );
        timerBar.setProgress(1.0F);

        for (ServerPlayer player : participants) {
            timerBar.addPlayer(player);
            player.connection.send(new ClientboundSetTitlesAnimationPacket(0, 8, 0));
            player.connection.send(new ClientboundSetSubtitleTextPacket(
                Component.literal("PRIVATE ROLE SELECTION")
            ));
            player.connection.send(new ClientboundSetTitleTextPacket(
                Component.literal("KILLER & PLAYER")
            ));
        }

        return true;
    }

    public static void stop(MinecraftServer server) {
        if (!selecting && !running) {
            return;
        }

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (ROLES.containsKey(player.getUUID())) {
                player.connection.send(new ClientboundSetActionBarTextPacket(
                    Component.literal("Killer & Player round stopped.")
                ));
            }
        }
        clearRound();
    }

    public static String getStatus() {
        if (selecting) {
            return "Killer & Player: selecting roles.";
        }
        if (!running) {
            return "Killer & Player: no active round.";
        }

        return "Killer & Player: running. Time left: " + formatTime(remainingTicks)
            + ". Players remaining: " + LIVING_PLAYERS.size() + ".";
    }

    private static void tick(MinecraftServer server) {
        if (selecting) {
            selectionTicks++;

            if (selectionTicks % ROLE_ROLL_STEP_TICKS == 0) {
                int frame = (selectionTicks / ROLE_ROLL_STEP_TICKS) % ROLL_FRAMES.length;
                Component frameText = Component.literal(ROLL_FRAMES[frame]);
                for (ServerPlayer player : getParticipants(server)) {
                    player.connection.send(new ClientboundSetTitleTextPacket(frameText));
                }
            }

            if (selectionTicks >= ROLE_ROLL_TICKS) {
                revealRoles(server);
            }
            return;
        }

        if (!running) {
            return;
        }

        remainingTicks--;
        if (remainingTicks <= 0) {
            finishRound(server, EndReason.TIME_EXPIRED);
            return;
        }

        if (remainingTicks % 20 == 0) {
            updateTimerBar();
        }
    }

    private static void revealRoles(MinecraftServer server) {
        selecting = false;
        running = true;

        for (ServerPlayer player : getParticipants(server)) {
            boolean isKiller = ROLES.get(player.getUUID()) == GameRole.KILLER;
            Component title = Component.literal(isKiller ? "YOU ARE THE KILLER" : "YOU ARE A PLAYER");
            Component subtitle = Component.literal(
                isKiller
                    ? "Your role is secret. Find a player."
                    : "Your role is secret. Escape and survive."
            );

            player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 70, 15));
            player.connection.send(new ClientboundSetTitleTextPacket(title));
            player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        }

        updateTimerBar();
    }

    private static void updateTimerBar() {
        if (timerBar == null || !running) {
            return;
        }

        float progress = Math.max(0.0F, Math.min(1.0F, (float) remainingTicks / totalTicks));
        timerBar.setProgress(progress);

        if (progress > 0.50F) {
            timerBar.setColor(BossEvent.BossBarColor.GREEN);
        } else if (progress > 0.25F) {
            timerBar.setColor(BossEvent.BossBarColor.YELLOW);
        } else {
            timerBar.setColor(BossEvent.BossBarColor.RED);
        }

        timerBar.setName(Component.literal("Killer & Player  |  Time: " + formatTime(remainingTicks)));
    }

    private static void onPlayerDeath(ServerPlayer player, DamageSource damageSource) {
        if (!running) {
            return;
        }

        UUID playerId = player.getUUID();
        GameRole role = ROLES.get(playerId);
        if (role == null || activeServer == null) {
            return;
        }

        UUID scoringKiller = damageSource.getEntity() instanceof ServerPlayer attacker
            && attacker.getUUID().equals(killerId) ? killerId : null;
        RewardManager.recordPlayerDeath(playerId, scoringKiller);

        if (role == GameRole.KILLER) {
            finishRound(activeServer, EndReason.KILLER_ELIMINATED);
            return;
        }

        LIVING_PLAYERS.remove(playerId);

        // A Player death only awards the Killer a win when the Killer caused it.
        // Environmental deaths and deaths caused by other players never count.
        if (damageSource.getEntity() instanceof ServerPlayer attacker
            && attacker.getUUID().equals(killerId)) {
            finishRound(activeServer, EndReason.KILLER_CAUGHT_A_PLAYER);
        }
    }

    private static void finishRound(MinecraftServer server, EndReason reason) {
        String title;
        String subtitle;
        switch (reason) {
            case KILLER_CAUGHT_A_PLAYER -> {
                title = "KILLER WINS";
                subtitle = "The Killer eliminated a Player.";
                ServerPlayer killer = server.getPlayerList().getPlayer(killerId);
                if (killer != null) {
                    RewardManager.completeRound(server, List.of(killer), 1);
                } else {
                    RewardManager.completeRound(server, List.<ServerPlayer>of(), 0);
                }
            }
            case KILLER_ELIMINATED -> {
                title = "CITIZENS WIN";
                subtitle = "The Killer was eliminated. All Players win!";
                List<ServerPlayer> citizenWinners = new ArrayList<>();
                for (Map.Entry<UUID, GameRole> entry : ROLES.entrySet()) {
                    if (entry.getValue() == GameRole.PLAYER) {
                        ServerPlayer citizen = server.getPlayerList().getPlayer(entry.getKey());
                        if (citizen != null) {
                            citizenWinners.add(citizen);
                        }
                    }
                }
                RewardManager.completeRound(server, citizenWinners, 2);
            }
            case TIME_EXPIRED -> {
                title = "KILLER LOSES";
                subtitle = "Time expired without the Killer eliminating a Player. No rewards.";
                RewardManager.completeRound(server, List.<ServerPlayer>of(), 0);
            }
            default -> throw new IllegalStateException("Unexpected round end reason");
        }

        RewardManager.recordRoundStats(
            ROLES,
            killerId,
            reason == EndReason.KILLER_CAUGHT_A_PLAYER,
            reason == EndReason.KILLER_ELIMINATED
        );

        for (ServerPlayer player : getParticipants(server)) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 80, 20));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title)));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle)));
        }
        clearRound();
    }

    private static List<ServerPlayer> getParticipants(MinecraftServer server) {
        List<ServerPlayer> participants = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (ROLES.containsKey(player.getUUID())) {
                participants.add(player);
            }
        }
        return participants;
    }

    private static void clearRound() {
        if (timerBar != null) {
            timerBar.removeAllPlayers();
            timerBar = null;
        }

        ROLES.clear();
        LIVING_PLAYERS.clear();
        killerId = null;
        activeServer = null;
        selecting = false;
        running = false;
        selectionTicks = 0;
        remainingTicks = 0;
        totalTicks = 0;
    }

    private static String formatTime(int ticks) {
        int seconds = Math.max(0, ticks / 20);
        int minutes = seconds / 60;
        int remainingSeconds = seconds % 60;
        return String.format("%02d:%02d", minutes, remainingSeconds);
    }

    private enum EndReason {
        KILLER_CAUGHT_A_PLAYER,
        KILLER_ELIMINATED,
        TIME_EXPIRED
    }
}
