package net.killerandplayer.npc;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.killerandplayer.KillerAndPlayer;
import net.killerandplayer.game.GameRole;
import net.killerandplayer.game.RoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.phys.Vec3;

/**
 * Test participants rendered as vanilla Java Mannequins.
 *
 * Mannequins are not Mob entities and have no built-in path navigation, so
 * this class supplies a lightweight server-side steering and combat controller.
 */
public final class NpcTestSystem {
    private static final String TEST_NPC_PREFIX = "K&P Test NPC ";
    private static final Map<UUID, Mannequin> TEST_NPCS = new LinkedHashMap<>();
    private static int aiTick;

    private NpcTestSystem() {
    }

    public static void register() {
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!isTestNpc(entity)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
                RoundManager manager = KillerAndPlayer.getRoundManager();
                GameRole role = manager.getRole(entity.getUUID());
                serverPlayer.sendSystemMessage(Component.literal("§bKiller & Player — AI Mannequin"));
                serverPlayer.sendSystemMessage(Component.literal("§7Role: §f" + role
                        + " §8| §7Phase: §f" + manager.getPhase()));
                serverPlayer.sendSystemMessage(Component.literal("§7NPCs in round: §f"
                        + TEST_NPCS.size() + " §8| §7Time: §f" + manager.getRemainingSeconds()));
            }
            return InteractionResult.SUCCESS;
        });
    }

    /** Adds the command user and three vanilla mannequins to the waiting list. */
    public static int setup(ServerPlayer player) {
        RoundManager manager = KillerAndPlayer.getRoundManager();
        if (!manager.joinWaitingList(player.getUUID()) && !manager.getWaitingPlayers().contains(player.getUUID())) {
            return 0;
        }

        int spawned = 0;
        for (int i = 1; i <= 3; i++) {
            if (spawn(player, i)) {
                spawned++;
            }
        }
        return spawned;
    }

    public static boolean spawn(ServerPlayer player) {
        return spawn(player, TEST_NPCS.size() + 1);
    }

    private static boolean spawn(ServerPlayer player, int index) {
        ServerLevel level = (ServerLevel) player.level();
        Mannequin npc = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.COMMAND);
        if (npc == null) {
            return false;
        }

        double angle = (index - 1) * (Math.PI * 2.0 / 3.0);
        double x = player.getX() + Math.cos(angle) * 2.5;
        double z = player.getZ() + Math.sin(angle) * 2.5;
        npc.snapTo(x, player.getY(), z, player.getYRot(), 0.0F);
        npc.setCustomName(Component.literal("§b" + TEST_NPC_PREFIX + index));
        npc.setCustomNameVisible(true);
        npc.setInvulnerable(false);

        if (!level.addFreshEntity(npc)) {
            return false;
        }
        TEST_NPCS.put(npc.getUUID(), npc);
        KillerAndPlayer.getRoundManager().joinWaitingList(npc.getUUID());
        return true;
    }

    /** Called once per server tick. Mannequins use simple direct steering, not mob pathfinding. */
    public static void tick(MinecraftServer server) {
        RoundManager manager = KillerAndPlayer.getRoundManager();
        if (!manager.isRunning() || TEST_NPCS.isEmpty()) {
            return;
        }
        if (++aiTick < 4) {
            return;
        }
        aiTick = 0;

        TEST_NPCS.entrySet().removeIf(entry -> entry.getValue().isRemoved());
        for (Mannequin npc : TEST_NPCS.values()) {
            if (!(npc.level() instanceof ServerLevel level) || !npc.isAlive()) {
                continue;
            }
            GameRole role = manager.getRole(npc.getUUID());
            if (role == GameRole.NONE || manager.getEliminatedPlayers().contains(npc.getUUID())) {
                continue;
            }

            LivingEntity target = findTarget(level, npc, role, manager);
            if (target == null) {
                continue;
            }

            double distance = npc.distanceTo(target);
            if (role == GameRole.KILLER) {
                if (distance <= 1.8) {
                    attack(level, npc, target, manager);
                } else {
                    moveToward(npc, target.position(), 0.20);
                }
            } else {
                if (distance < 7.0) {
                    Vec3 away = npc.position().subtract(target.position());
                    moveToward(npc, npc.position().add(away.normalize().scale(5.0)), 0.18);
                }
            }
        }
    }

    private static LivingEntity findTarget(ServerLevel level, Mannequin npc, GameRole role,
                                            RoundManager manager) {
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;

        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.isDeadOrDying()) {
                continue;
            }
            GameRole playerRole = manager.getRole(player.getUUID());
            if (role == GameRole.KILLER && playerRole == GameRole.CITIZEN
                    || role == GameRole.CITIZEN && playerRole == GameRole.KILLER) {
                double distance = npc.distanceTo(player);
                if (distance < bestDistance) {
                    best = player;
                    bestDistance = distance;
                }
            }
        }

        for (Mannequin other : TEST_NPCS.values()) {
            if (other == npc || !other.isAlive()) {
                continue;
            }
            GameRole otherRole = manager.getRole(other.getUUID());
            if (role == GameRole.KILLER && otherRole == GameRole.CITIZEN
                    || role == GameRole.CITIZEN && otherRole == GameRole.KILLER) {
                double distance = npc.distanceTo(other);
                if (distance < bestDistance) {
                    best = other;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }

    private static void moveToward(Mannequin npc, Vec3 destination, double speed) {
        Vec3 delta = destination.subtract(npc.position());
        Vec3 horizontal = new Vec3(delta.x, 0.0, delta.z);
        if (horizontal.lengthSqr() < 0.04) {
            return;
        }
        Vec3 step = horizontal.normalize().scale(speed);
        npc.setPos(npc.getX() + step.x, npc.getY(), npc.getZ() + step.z);
        float yaw = (float) (Math.atan2(-step.x, step.z) * (180.0 / Math.PI));
        npc.setYRot(yaw);
        npc.setYHeadRot(yaw);
    }

    private static void attack(ServerLevel level, Mannequin attacker, LivingEntity target,
                               RoundManager manager) {
        if (target instanceof ServerPlayer player) {
            player.hurtServer(level, level.damageSources().mobAttack(attacker), 3.0F);
        } else if (target instanceof Mannequin targetNpc && isTestNpc(targetNpc)) {
            targetNpc.hurtServer(level, level.damageSources().mobAttack(attacker), 4.0F);
            if (!targetNpc.isAlive()) {
                manager.eliminate(targetNpc.getUUID());
            }
        }
    }

    public static boolean isTestNpc(Entity entity) {
        return entity instanceof Mannequin && TEST_NPCS.containsKey(entity.getUUID());
    }

    public static void onNpcDeath(Mannequin npc) {
        if (TEST_NPCS.remove(npc.getUUID()) != null) {
            KillerAndPlayer.getRoundManager().eliminate(npc.getUUID());
        }
    }

    public static int removeAll(ServerLevel level) {
        int removed = 0;
        RoundManager manager = KillerAndPlayer.getRoundManager();
        for (Mannequin npc : TEST_NPCS.values().toArray(Mannequin[]::new)) {
            if (npc.level() == level) {
                manager.removeParticipant(npc.getUUID());
                npc.discard();
                TEST_NPCS.remove(npc.getUUID());
                removed++;
            }
        }
        return removed;
    }
}
