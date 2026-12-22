package net.killerandplayer;

import net.fabricmc.api.ModInitializer;
import net.killerandplayer.command.GameCommands;
import net.killerandplayer.game.RoundManager;
import net.killerandplayer.game.RewardManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entry point. The gameplay implementation uses vanilla Minecraft UI
 * elements and is intentionally split into small systems.
 */
public final class KillerAndPlayer implements ModInitializer {
    public static final String MOD_ID = "killerandplayer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        RewardManager.registerEvents();
        RoundManager.registerEvents();
        GameCommands.register();
        LOGGER.info("Killer & Player initialized.");
    }
}
