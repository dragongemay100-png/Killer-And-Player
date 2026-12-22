package net.killerandplayer;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Minimal Fabric entry point for the clean Killer & Player foundation.
 * Gameplay systems will be added in small, testable steps.
 */
public final class KillerAndPlayer implements ModInitializer {
    public static final String MOD_ID = "killerandplayer";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Killer & Player foundation loaded.");
    }
}
