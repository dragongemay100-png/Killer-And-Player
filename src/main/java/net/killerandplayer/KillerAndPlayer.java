package net.killerandplayer;

import net.fabricmc.api.ModInitializer;
import net.killerandplayer.game.RoundManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main entry point for Killer & Player.
 * Game systems are initialized here; experimental NPC code is kept separate.
 */
public final class KillerAndPlayer implements ModInitializer {
    public static final String MOD_ID = "killerandplayer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static final RoundManager ROUND_MANAGER = new RoundManager();

    @Override
    public void onInitialize() {
        LOGGER.info("Killer & Player foundation loaded.");
    }

    public static RoundManager getRoundManager() {
        return ROUND_MANAGER;
    }
}
