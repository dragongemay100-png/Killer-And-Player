package net.killerandplayer.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.killerandplayer.game.RoundManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;

public final class GameCommands {
    private GameCommands() {
    }

    public static void register(RoundManager manager) {
        net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("kap")
                        .then(CommandManager.literal("join").executes(context -> {
                            ServerPlayerEntity player = context.getSource().getPlayer();
                            if (player == null) {
                                context.getSource().sendError(Text.translatable("message.kap.players_only"));
                                return 0;
                            }
                            if (!manager.join(player)) {
                                context.getSource().sendError(Text.translatable("message.kap.join_failed"));
                                return 0;
                            }
                            return 1;
                        }))
                        .then(CommandManager.literal("leave").executes(context -> {
                            ServerPlayerEntity player = context.getSource().getPlayer();
                            if (player == null) {
                                context.getSource().sendError(Text.translatable("message.kap.players_only"));
                                return 0;
                            }
                            if (!manager.leave(player)) {
                                context.getSource().sendError(Text.translatable("message.kap.leave_failed"));
                                return 0;
                            }
                            return 1;
                        }))
                        .then(CommandManager.literal("status").executes(context -> {
                            ServerCommandSource source = context.getSource();
                            source.sendFeedback(() -> Text.translatable(
                                    "message.kap.status",
                                    manager.getPhase().name(),
                                    manager.getParticipantCount(),
                                    manager.getRemainingSeconds()
                            ), false);
                            return 1;
                        }))
                        .then(CommandManager.literal("start")
                                .requires(source -> source.hasPermissionLevel(2))
                                .then(CommandManager.argument("minutes", IntegerArgumentType.integer(60, 90))
                                        .executes(context -> {
                                            int minutes = IntegerArgumentType.getInteger(context, "minutes");
                                            if (minutes != 60 && minutes != 90) {
                                                context.getSource().sendError(Text.translatable("message.kap.duration_invalid"));
                                                return 0;
                                            }
                                            boolean started = manager.start(context.getSource().getServer(), minutes * 60L);
                                            if (!started) {
                                                context.getSource().sendError(Text.translatable("message.kap.start_failed"));
                                                return 0;
                                            }
                                            context.getSource().sendFeedback(
                                                    () -> Text.translatable("message.kap.admin_started", minutes), false);
                                            return 1;
                                        })))
                        .then(CommandManager.literal("stop")
                                .requires(source -> source.hasPermissionLevel(2))
                                .executes(context -> manager.stop(context.getSource().getServer()) ? 1 : 0))
                        .then(CommandManager.literal("reset")
                                .requires(source -> source.hasPermissionLevel(2))
                                .executes(context -> {
                                    manager.reset();
                                    context.getSource().sendFeedback(
                                            () -> Text.translatable("message.kap.reset_done"), false);
                                    return 1;
                                }))
                ));
    }
}
