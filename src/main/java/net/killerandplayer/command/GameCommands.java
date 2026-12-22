package net.killerandplayer.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.killerandplayer.game.RoundManager;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Operator commands for managing a Killer & Player round.
 */
public final class GameCommands {
    private GameCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
            dispatcher.register(Commands.literal("kp")
                .requires(source -> {
                    ServerPlayer player = source.getPlayer();
                    return player == null
                        || source.getServer().getPlayerList().isOp(player.getGameProfile());
                })
                .then(Commands.literal("start")
                    .executes(context -> start(context.getSource(), 60))
                    .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 180))
                        .executes(context -> start(
                            context.getSource(),
                            IntegerArgumentType.getInteger(context, "minutes")
                        ))
                    )
                )
                .then(Commands.literal("stop")
                    .executes(context -> {
                        RoundManager.stop(context.getSource().getServer());
                        context.getSource().sendSuccess(
                            () -> Component.literal("Killer & Player round stopped."),
                            true
                        );
                        return 1;
                    })
                )
                .then(Commands.literal("status")
                    .executes(context -> {
                        context.getSource().sendSuccess(
                            () -> Component.literal(RoundManager.getStatus()),
                            false
                        );
                        return 1;
                    })
                )
            )
        );
    }

    private static int start(net.minecraft.commands.CommandSourceStack source, int minutes) {
        boolean started = RoundManager.start(source.getServer(), minutes);
        if (!started) {
            source.sendFailure(Component.literal(
                "A round is already running, or at least two online players are required."
            ));
            return 0;
        }

        source.sendSuccess(
            () -> Component.literal("Killer & Player selection started. Duration: " + minutes + " minutes."),
            true
        );
        return 1;
    }
}
