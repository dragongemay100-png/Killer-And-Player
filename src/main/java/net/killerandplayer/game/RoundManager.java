package net.killerandplayer.game;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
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
import java.lang.reflect.Method;

/**
 * Owns one active round. Uses vanilla title packets and the vanilla boss bar.
 * Roles are revealed privately; no tracking, glowing, or strength effects are applied.
 */
public final class RoundManager {
    private static final int ROLE_ROLL_TICKS = 100;
    private static final int ROLE_ROLL_STEP_TICKS = 4;
    private static final Map<UUID, GameRole> ROLES = new HashMap<>();
    private static final Set<UUID> LIVING_PLAYERS = new HashSet<>();
    private static final Map<UUID, Integer> LIVES_BEFORE_DEATH = new HashMap<>();
    private static final Map<UUID, Integer> PENDING_LIFE_RESTORES = new HashMap<>();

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
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, damageSource, damageAmount) -> {
            if (entity instanceof ServerPlayer player) {
                Integer lives = getHardLifeLives(player);
                if (lives != null && lives >= 0) {
                    LIVES_BEFORE_DEATH.put(player.getUUID(), lives);
                }
            }
            return true;
        });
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
        LIVES_BEFORE_DEATH.clear();
        PENDING_LIFE_RESTORES.clear();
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
                Component.translatable("killerandplayer.role.selecting_subtitle")
            ));
            player.connection.send(new ClientboundSetTitleTextPacket(
                Component.translatable("killerandplayer.role.selecting_title")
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
                    Component.translatable("killerandplayer.round.stopped")
                ));
            }
        }
        clearRound();
    }

    public static Component getStatusMessage() {
        if (selecting) {
            return Component.translatable("killerandplayer.status.selecting");
        }
        if (!running) {
            return Component.translatable("killerandplayer.status.no_round");
        }
        return Component.translatable(
            "killerandplayer.status.running", formatTime(remainingTicks), LIVING_PLAYERS.size()
        );
    }

    private static void tick(MinecraftServer server) {
        if (selecting) {
            selectionTicks++;

            if (selectionTicks % ROLE_ROLL_STEP_TICKS == 0) {
                boolean showKiller = ((selectionTicks / ROLE_ROLL_STEP_TICKS) % 2) == 0;
                Component frameText = Component.translatable(
                    showKiller ? "killerandplayer.role.killer" : "killerandplayer.role.citizen"
                ).withStyle(showKiller ? ChatFormatting.RED : ChatFormatting.GREEN);
                for (ServerPlayer player : getParticipants(server)) {
                    player.connection.send(new ClientboundSetTitleTextPacket(frameText));
                }
            }

            if (selectionTicks >= ROLE_ROLL_TICKS) {
                revealRoles(server);
            }
            return;
        }

        processPendingLifeRestores(server);
        if (!running) {
            return;
        }
        if (remainingTicks <= 0) {
            finishRound(server, EndReason.TIME_EXPIRED);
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
            Component title = Component.translatable(
                isKiller ? "killerandplayer.role.revealed_killer" : "killerandplayer.role.revealed_citizen"
            ).withStyle(isKiller ? ChatFormatting.RED : ChatFormatting.GREEN);
            Component subtitle = Component.translatable("killerandplayer.role.keep_secret");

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

        timerBar.setName(Component.translatable("killerandplayer.timer", formatTime(remainingTicks)));
    }

    private static void onPlayerDeath(ServerPlayer player, DamageSource damageSource) {
        if (!running) {
            LIVES_BEFORE_DEATH.remove(player.getUUID());
            return;
        }

        UUID playerId = player.getUUID();
        GameRole role = ROLES.get(playerId);
        if (role == null || activeServer == null) {
            LIVES_BEFORE_DEATH.remove(playerId);
            return;
        }

        Integer livesBeforeDeath = LIVES_BEFORE_DEATH.remove(playerId);
        UUID scoringKiller = damageSource.getEntity() instanceof ServerPlayer attacker
            && attacker.getUUID().equals(killerId) ? killerId : null;
        RewardManager.recordPlayerDeath(playerId, scoringKiller);

        if (role == GameRole.KILLER) {
            finishRound(activeServer, EndReason.KILLER_ELIMINATED);
            return;
        }

        if (scoringKiller != null && livesBeforeDeath != null && livesBeforeDeath == 1) {
            PENDING_LIFE_RESTORES.put(playerId, 1);
            int penaltyMinutes = ThreadLocalRandom.current().nextInt(10, 21);
            int penaltyTicks = penaltyMinutes * 60 * 20;
            remainingTicks = Math.max(0, remainingTicks - penaltyTicks);
            updateTimerBar();
            announceCitizenDeath(activeServer, scoringKiller, player);
            for (ServerPlayer participant : getParticipants(activeServer)) {
                participant.connection.send(new ClientboundSetActionBarTextPacket(
                    Component.translatable("killerandplayer.penalty.minutes", penaltyMinutes)
                        .withStyle(ChatFormatting.RED)
                ));
            }
            return;
        }

        LIVING_PLAYERS.remove(playerId);
        if (scoringKiller != null) {
            announceCitizenDeath(activeServer, scoringKiller, player);
            finishRound(activeServer, EndReason.KILLER_CAUGHT_A_PLAYER);
        }
    }

    private static void announceCitizenDeath(MinecraftServer server, UUID killerUuid, ServerPlayer citizen) {
        ServerPlayer killer = server.getPlayerList().getPlayer(killerUuid);
        String killerName = killer == null ? "?" : killer.getName().getString();
        Component killerLine = Component.translatable("killerandplayer.death.killer", killerName)
            .withStyle(ChatFormatting.RED);
        Component citizenLine = Component.translatable("killerandplayer.death.citizen", citizen.getName().getString())
            .withStyle(ChatFormatting.GREEN);
        for (ServerPlayer participant : getParticipants(server)) {
            participant.connection.send(new ClientboundSetTitlesAnimationPacket(5, 60, 10));
            participant.connection.send(new ClientboundSetTitleTextPacket(killerLine));
            participant.connection.send(new ClientboundSetSubtitleTextPacket(citizenLine));
        }
    }

    private static Integer getHardLifeLives(ServerPlayer player) {
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("hardlife")) return null;
        try {
            Class<?> api = Class.forName(
                "net.dragongemay.hardlife.api.HardLifeApi", true, RoundManager.class.getClassLoader()
            );
            Method method = api.getMethod("getLives", ServerPlayer.class);
            Object result = method.invoke(null, player);
            return result instanceof Integer value ? value : null;
        } catch (ReflectiveOperationException | LinkageError exception) {
            return null;
        }
    }

    private static void processPendingLifeRestores(MinecraftServer server) {
        if (PENDING_LIFE_RESTORES.isEmpty()) return;
        var iterator = PENDING_LIFE_RESTORES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Integer> entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                iterator.remove();
                continue;
            }
            try {
                Class<?> api = Class.forName(
                    "net.dragongemay.hardlife.api.HardLifeApi", true, RoundManager.class.getClassLoader()
                );
                Method method = api.getMethod("setLives", ServerPlayer.class, int.class);
                Object result = method.invoke(null, player, entry.getValue());
                if (Boolean.TRUE.equals(result)) {
                    player.sendSystemMessage(Component.translatable("killerandplayer.citizen.compensated"));
                }
            } catch (ReflectiveOperationException | LinkageError exception) {
                // Optional integration: the round remains playable without Hard Life.
            }
            iterator.remove();
        }
    }

    private static void finishRound(MinecraftServer server, EndReason reason) {
        Component title;
        Component subtitle;
        switch (reason) {
            case KILLER_CAUGHT_A_PLAYER -> {
                title = Component.translatable("killerandplayer.round.killer_wins").withStyle(ChatFormatting.RED);
                subtitle = Component.translatable("killerandplayer.round.killer_wins_subtitle");
                ServerPlayer killer = server.getPlayerList().getPlayer(killerId);
                if (killer != null) {
                    RewardManager.completeRound(server, List.of(killer), 1);
                } else {
                    RewardManager.completeRound(server, List.<ServerPlayer>of(), 0);
                }
            }
            case KILLER_ELIMINATED -> {
                title = Component.translatable("killerandplayer.round.citizens_win").withStyle(ChatFormatting.GREEN);
                subtitle = Component.translatable("killerandplayer.round.citizens_win_subtitle");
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
                title = Component.translatable("killerandplayer.round.killer_lost").withStyle(ChatFormatting.RED);
                subtitle = Component.translatable("killerandplayer.round.time_expired");
                running = false;
                ServerPlayer expiredKiller = server.getPlayerList().getPlayer(killerId);
                if (expiredKiller != null) {
                    expiredKiller.kill((net.minecraft.server.level.ServerLevel) expiredKiller.level());
                }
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
            player.connection.send(new ClientboundSetTitleTextPacket(title));
            player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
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
        LIVES_BEFORE_DEATH.clear();
        PENDING_LIFE_RESTORES.clear();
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
