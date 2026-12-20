package net.killerandplayer.game;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.killerandplayer.KillerAndPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class RoundEvents {
    private static int tickCounter;

    private RoundEvents() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(RoundEvents::onServerTick);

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
            boolean killerWasDefeated = role == GameRole.KILLER;
            manager.eliminate(player.getUUID());

            MinecraftServer server = player.getServer();
            if (server != null) {
                if (killerWasDefeated) {
                    String winnerName = attacker instanceof ServerPlayer winner
                            ? winner.getName().getString() : "A Citizen";
                    server.getPlayerList().broadcastSystemMessage(
                            Component.translatable("message.kap.killer_defeated", winnerName), false);
                } else if (attacker instanceof ServerPlayer attackerPlayer
                        && manager.getRole(attackerPlayer.getUUID()) == GameRole.KILLER) {
                    server.getPlayerList().broadcastSystemMessage(
                            Component.translatable("message.kap.citizen_eliminated",
                                    player.getName().getString()), false);
                }

                if (!manager.isRunning() && !killerWasDefeated) {
                    server.getPlayerList().broadcastSystemMessage(
                            Component.translatable("message.kap.time_up"), false);
                }
            }
            return true;
        });

        ServerPlayerEvents.LEAVE.register(player -> {
            RoundManager manager = KillerAndPlayer.getRoundManager();
            if (manager.getRole(player.getUUID()) != GameRole.NONE) {
                manager.removeParticipant(player.getUUID());
            } else {
                manager.leaveWaitingList(player.getUUID());
            }
        });
    }

    private static void onServerTick(MinecraftServer server) {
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
