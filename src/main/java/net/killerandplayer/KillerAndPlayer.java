package net.killerandplayer;

import net.fabricmc.api.ModInitializer;
import net.killerandplayer.command.GameCommands;
import net.killerandplayer.game.RoundEvents;
import net.killerandplayer.game.RoundManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main Fabric entry point.
 *
 * The optional singleplayer NPC test remains isolated from multiplayer
 * round registration so it can be removed independently.
 */
public final class KillerAndPlayer implements ModInitializer {
    public static final String MOD_ID = "killerandplayer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final RoundManager ROUND_MANAGER = new RoundManager();

    @Override
    public void onInitialize() {
        GameCommands.register();
        RoundEvents.register();
        LOGGER.info("Killer & Player initialized.");
    }

    public static RoundManager getRoundManager() {
        return ROUND_MANAGER;
    }
}
