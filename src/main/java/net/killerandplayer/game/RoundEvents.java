package net.killerandplayer.game;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.network.ServerPlayerEntity;

public final class RoundEvents {
    private RoundEvents() {
    }

    public static void register(RoundManager manager) {
        ServerTickEvents.END_SERVER_TICK.register(manager::tick);

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof ServerPlayerEntity deadPlayer) {
                ServerPlayerEntity attacker = damageSource.getAttacker() instanceof ServerPlayerEntity player
                        ? player
                        : null;
                manager.handleDeath(deadPlayer.getServer(), deadPlayer, attacker);
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                manager.handleDisconnect(server, handler.player.getUuid()));
    }
}
