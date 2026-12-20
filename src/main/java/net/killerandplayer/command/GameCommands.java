package net.killerandplayer.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.killerandplayer.KillerAndPlayer;
import net.killerandplayer.game.GameRole;
import net.killerandplayer.game.RoundManager;
import net.killerandplayer.npc.NpcTestSystem;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

public final class GameCommands {
    private GameCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                dispatcher.register(Commands.literal("kap")
                        .then(Commands.literal("join").executes(context -> join(context.getSource())))
                        .then(Commands.literal("leave").executes(context -> leave(context.getSource())))
                        .then(Commands.literal("status").executes(context -> status(context.getSource())))
                        .then(Commands.literal("start")
                                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_MODERATOR))
                                .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 90))
                                        .executes(context -> start(context.getSource(),
                                                IntegerArgumentType.getInteger(context, "minutes")))))
                        .then(Commands.literal("stop")
                                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_MODERATOR))
                                .executes(context -> stop(context.getSource())))
                        .then(Commands.literal("reset")
                                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_MODERATOR))
                                .executes(context -> reset(context.getSource())))
                        .then(Commands.literal("npc")
                                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_MODERATOR))
                                .then(Commands.literal("setup")
                                        .executes(context -> setupNpcs(context.getSource())))
                                .then(Commands.literal("spawn")
                                        .executes(context -> spawnNpc(context.getSource())))
                                .then(Commands.literal("remove")
                                        .executes(context -> removeNpcs(context.getSource()))))));
    }

    private static int join(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        RoundManager manager = KillerAndPlayer.getRoundManager();
        if (!manager.joinWaitingList(player.getUUID())) {
            source.sendFailure(Component.literal("You cannot join the waiting list right now."));
            return 0;
        }
        player.sendSystemMessage(Component.translatable("message.kap.joined"));
        return 1;
    }

    private static int leave(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!KillerAndPlayer.getRoundManager().leaveWaitingList(player.getUUID())) {
            source.sendFailure(Component.literal("You cannot leave the waiting list right now."));
            return 0;
        }
        player.sendSystemMessage(Component.translatable("message.kap.left"));
        return 1;
    }

    private static int status(CommandSourceStack source) {
        RoundManager manager = KillerAndPlayer.getRoundManager();
        source.sendSuccess(() -> Component.literal("Phase: " + manager.getPhase()
                + " | Waiting: " + manager.getWaitingPlayerCount()
                + " | Participants: " + manager.getParticipantCount()
                + " | Seconds remaining: " + manager.getRemainingSeconds()), false);
        return 1;
    }

    private static int start(CommandSourceStack source, int minutes) {
        if (minutes != 60 && minutes != 90) {
            source.sendFailure(Component.translatable("message.kap.duration_invalid"));
            return 0;
        }

        RoundManager manager = KillerAndPlayer.getRoundManager();
        if (!manager.start(minutes * 60L)) {
            source.sendFailure(Component.translatable("message.kap.start_failed"));
            return 0;
        }

        MinecraftServer server = source.getServer();
        for (var entry : manager.getRoles().entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            if (entry.getValue() == GameRole.KILLER) {
                player.sendSystemMessage(Component.translatable("message.kap.role_killer"));
            } else {
                player.sendSystemMessage(Component.translatable("message.kap.role_citizen"));
            }
        }

        server.getPlayerList().broadcastSystemMessage(Component.translatable("message.kap.round_started"), false);
        source.sendSuccess(() -> Component.translatable("message.kap.admin_started", minutes), true);
        return 1;
    }

    private static int stop(CommandSourceStack source) {
        RoundManager manager = KillerAndPlayer.getRoundManager();
        if (!manager.isRunning()) {
            source.sendFailure(Component.literal("There is no active round."));
            return 0;
        }
        manager.finish();
        source.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("message.kap.round_stopped"), false);
        return 1;
    }

    private static int reset(CommandSourceStack source) {
        KillerAndPlayer.getRoundManager().reset();
        source.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("message.kap.reset_done"), false);
        return 1;
    }

    private static int setupNpcs(CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        int spawned = NpcTestSystem.setup(player);
        if (spawned < 2) {
            source.sendFailure(Component.literal("Could not create enough test mannequins."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Added you and " + spawned
                + " AI mannequins to the waiting list. Use /kap start 60 or /kap start 90."), false);
        return spawned;
    }

    private static int spawnNpc(CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!NpcTestSystem.spawn(player)) {
            source.sendFailure(Component.translatable("message.kap.npc_spawn_failed"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("message.kap.npc_spawned"), false);
        return 1;
    }

    private static int removeNpcs(CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        int removed = NpcTestSystem.removeAll((ServerLevel) player.level());
        source.sendSuccess(() -> Component.translatable("message.kap.npc_removed", removed), false);
        return removed;
    }
}
