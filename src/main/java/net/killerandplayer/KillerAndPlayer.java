package net.killerandplayer;

import net.fabricmc.api.ModInitializer;
import net.killerandplayer.command.GameCommands;
import net.killerandplayer.game.RoundManager;
import net.killerandplayer.game.RoundEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class KillerAndPlayer implements ModInitializer {
    public static final String MOD_ID = "killerandplayer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final RoundManager ROUND_MANAGER = new RoundManager();

    @Override
    public void onInitialize() {
        GameCommands.register(ROUND_MANAGER);
        RoundEvents.register(ROUND_MANAGER);
        LOGGER.info("Killer & Player initialized.");
    }

    public static RoundManager getRoundManager() {
        return ROUND_MANAGER;
    }
}
