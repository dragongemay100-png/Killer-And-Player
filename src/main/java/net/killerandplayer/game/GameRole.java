package net.killerandplayer.game;

/**
 * Roles available to registered round participants.
 *
 * NONE: The player has no active role.
 * KILLER: The selected Killer.
 * CITIZEN: A player working to identify the Killer.
 */
public enum GameRole {
    NONE,
    KILLER,
    CITIZEN
}
