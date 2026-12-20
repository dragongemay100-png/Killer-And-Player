package net.killerandplayer;

import net.fabricmc.api.ModInitializer;
import net.killerandplayer.command.GameCommands;
import net.killerandplayer.game.RoundEvents;
import net.killerandplayer.game.RoundManager;
import net.killerandplayer.npc.NpcTestSystem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Main Fabric entry point.
 *
 * The optional NPC test helper is registered separately from multiplayer
 * round logic so it can be removed without changing the round manager.
 */
public final class KillerAndPlayer implements ModInitializer {
    public static final String MOD_ID = "killerandplayer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final RoundManager ROUND_MANAGER = new RoundManager();

    @Override
    public void onInitialize() {
        GameCommands.register();
        RoundEvents.register();
        NpcTestSystem.register();
        LOGGER.info("Killer & Player initialized.");
    }

    public static RoundManager getRoundManager() {
        return ROUND_MANAGER;
    }
}
