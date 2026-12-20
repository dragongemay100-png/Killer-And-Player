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
import net.minecraft.world.entity.npc.villager.Villager;

/**
 * Optional, removable NPC used to verify entity spawning and interaction.
 *
 * This is intentionally a vanilla villager test helper, not a participant
 * in the Killer/Citizen round manager. Keeping it separate prevents test
 * entities from changing multiplayer round selection.
 */
public final class NpcTestSystem {
    private static final String TEST_NPC_TAG = "kap_test_npc";
    private static final String TEST_NPC_NAME = "K&P Test NPC";

    private NpcTestSystem() {
    }

    public static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!entity.getScoreboardTags().contains(TEST_NPC_TAG)) {
                return InteractionResult.PASS;
            }

            if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
                var manager = KillerAndPlayer.getRoundManager();
                serverPlayer.sendSystemMessage(Component.literal("§bKiller & Player — NPC Test"));
                serverPlayer.sendSystemMessage(Component.literal(
                        "§7Phase: §f" + manager.getPhase()
                                + " §8| §7Waiting: §f" + manager.getWaitingPlayerCount()
                                + " §8| §7Participants: §f" + manager.getParticipantCount()));
                serverPlayer.sendSystemMessage(Component.literal(
                        "§7Remaining seconds: §f" + manager.getRemainingSeconds()));
                serverPlayer.sendSystemMessage(Component.literal(
                        "§eThis NPC is a test helper and does not count as a round player."));
            }

            return InteractionResult.SUCCESS;
        });
    }

    public static boolean spawn(ServerPlayer player) {
        ServerLevel level = (ServerLevel) player.level();
        Villager npc = EntityTypes.VILLAGER.create(level, EntitySpawnReason.COMMAND);
        if (npc == null) {
            return false;
        }

        npc.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
        npc.setCustomName(Component.literal("§b" + TEST_NPC_NAME));
        npc.setCustomNameVisible(true);
        npc.setPersistenceRequired();
        npc.setInvulnerable(true);
        npc.setNoAi(true);
        npc.addScoreboardTag(TEST_NPC_TAG);

        return level.addFreshEntity(npc);
    }

    public static int removeAll(ServerLevel level) {
        int removed = 0;
        for (Entity entity : level.getAllEntities()) {
            if (entity.getScoreboardTags().contains(TEST_NPC_TAG)) {
                entity.discard();
                removed++;
            }
        }
        return removed;
    }
}
