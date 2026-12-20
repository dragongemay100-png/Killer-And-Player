package net.killerandplayer.npc;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.killerandplayer.KillerAndPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.Mannequin;

/**
 * Player-shaped vanilla mannequin used as a visible test target.
 * The mannequin is deliberately not yet an AI-controlled round participant.
 */
public final class NpcTestSystem {
    private static final String TEST_NPC_NAME = "K&P Test Mannequin";

    private NpcTestSystem() {
    }

    public static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!isTestNpc(entity)) {
                return InteractionResult.PASS;
            }

            if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
                var manager = KillerAndPlayer.getRoundManager();
                serverPlayer.sendSystemMessage(Component.literal("§bKiller & Player — Mannequin Test"));
                serverPlayer.sendSystemMessage(Component.literal(
                        "§7Phase: §f" + manager.getPhase()
                                + " §8| §7Waiting: §f" + manager.getWaitingPlayerCount()
                                + " §8| §7Participants: §f" + manager.getParticipantCount()));
                serverPlayer.sendSystemMessage(Component.literal(
                        "§7Remaining seconds: §f" + manager.getRemainingSeconds()));
                serverPlayer.sendSystemMessage(Component.literal(
                        "§ePlayer-model mannequin test target. It is not an AI player yet."));
            }

            return InteractionResult.SUCCESS;
        });
    }

    public static boolean spawn(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        Mannequin npc = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.COMMAND);
        if (npc == null) {
            return false;
        }

        npc.snapTo(player.getX() + player.getLookAngle().x * 2.0,
                player.getY(), player.getZ() + player.getLookAngle().z * 2.0,
                player.getYRot(), 0.0F);
        npc.setCustomName(Component.literal("§b" + TEST_NPC_NAME));
        npc.setCustomNameVisible(true);
        npc.setInvulnerable(true);

        return level.addFreshEntity(npc);
    }

    public static int removeAll(ServerLevel level) {
        int removed = 0;
        for (Entity entity : level.getAllEntities()) {
            if (isTestNpc(entity)) {
                entity.discard();
                removed++;
            }
        }
        return removed;
    }

    private static boolean isTestNpc(Entity entity) {
        Component customName = entity.getCustomName();
        return customName != null && TEST_NPC_NAME.equals(customName.getString());
    }
}
