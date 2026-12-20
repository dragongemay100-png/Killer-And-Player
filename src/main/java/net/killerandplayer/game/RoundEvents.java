package net.killerandplayer.game;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.killerandplayer.KillerAndPlayer;
import net.killerandplayer.npc.NpcTestSystem;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class RoundEvents {
    private static int tickCounter;
    private static MinecraftServer activeServer;

    private RoundEvents() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(RoundEvents::onServerTick);

        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, damageSource, damageAmount) -> {
            if (entity instanceof Mannequin mannequin && NpcTestSystem.isTestNpc(mannequin)) {
                NpcTestSystem.onNpcDeath(mannequin);
            }
            return true;
        });

        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, damageSource, damageAmount) -> {
            if (!(entity instanceof ServerPlayer player)) {
                return true;
            }

            RoundManager manager = KillerAndPlayer.getRoundManager();
            GameRole role = manager.getRole(player.getUUID());
            if (!manager.isRunning() || role == GameRole.NONE) {
                return true;
            }

            var attacker = damageSource.getEntity();
            manager.eliminate(player.getUUID());

            MinecraftServer server = activeServer;
            if (server != null) {
                if (role == GameRole.KILLER) {
                    String winnerName = attacker instanceof ServerPlayer winner
                            ? winner.getName().getString() : "A Citizen";
                    server.getPlayerList().broadcastSystemMessage(
                            Component.translatable("message.kap.killer_defeated", winnerName), false);
                } else if (attacker instanceof ServerPlayer attackerPlayer
                        && manager.getRole(attackerPlayer.getUUID()) == GameRole.KILLER) {
                    server.getPlayerList().broadcastSystemMessage(
                            Component.translatable("message.kap.citizen_eliminated",
                                    player.getName().getString()), false);
                    if (!manager.isRunning()) {
                        server.getPlayerList().broadcastSystemMessage(
                                Component.translatable("message.kap.killer_won"), false);
                    }
                }
            }
            return true;
        });

        ServerPlayerEvents.LEAVE.register(player -> {
            RoundManager manager = KillerAndPlayer.getRoundManager();
            GameRole role = manager.getRole(player.getUUID());
            if (role != GameRole.NONE) {
                manager.removeParticipant(player.getUUID());
                MinecraftServer server = activeServer;
                if (server != null && role == GameRole.KILLER) {
                    server.getPlayerList().broadcastSystemMessage(
                            Component.translatable("message.kap.killer_left"), false);
                } else if (server != null && role == GameRole.CITIZEN && !manager.isRunning()) {
                    server.getPlayerList().broadcastSystemMessage(
                            Component.translatable("message.kap.killer_won"), false);
                }
            } else {
                manager.leaveWaitingList(player.getUUID());
            }
        });
    }

    private static void onServerTick(MinecraftServer server) {
        activeServer = server;
        NpcTestSystem.tick(server);
        RoundManager manager = KillerAndPlayer.getRoundManager();
        if (!manager.isRunning()) {
            tickCounter = 0;
            return;
        }

        if (++tickCounter < 20) {
            return;
        }
        tickCounter = 0;

        manager.tickSecond();
        long remaining = manager.getRemainingSeconds();
        if (remaining > 0 && remaining % 60 == 0) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.translatable("message.kap.timer", remaining / 60), false);
        } else if (!manager.isRunning()) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.translatable("message.kap.time_up"), false);
        }
    }
}
