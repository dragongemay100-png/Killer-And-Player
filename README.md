# Killer & Player

A Fabric mod for a Killer-versus-Players game mode, with optional integration with HardLife.

## Target environment

- Minecraft: 26.2
- Mod loader: Fabric
- Java: 25
- Mod ID: `killerandplayer`

## Current foundation

- Fabric mod entry point.
- Initial round lifecycle states.
- Player role model: Killer, Citizen, or None.
- A basic round clock manager.
- A separate, removable location reserved for the optional single-player NPC test.

## Planned gameplay

- Select one Killer randomly when a multiplayer round starts; all other participants become Citizens.
- Round duration: 60 or 90 minutes, with a visible on-screen countdown.
- The player or test NPC assigned as Killer receives the agreed Strength III status effect.
- Random rewards for valid eliminations, with the HardLife heart kept extremely rare.
- Center-screen announcements for eliminations and for a Citizen defeating the Killer.
- Optional HardLife integration for lives, one-life protection, and the agreed penalty rules.

## Development stages

1. **Foundation** — project setup and isolated core game state.
2. **Settings** — configurable round duration, test mode, rewards, and integration toggles.
3. **Gameplay** — participant selection, roles, timer display, and round outcomes.
4. **Rewards and announcements** — reward pools and center-screen messages.
5. **Optional NPC test** — one NPC for single-player testing, kept removable.
6. **HardLife integration** — optional compatibility layer; the core mod must still run without HardLife.

The NPC test is not part of the multiplayer game and must be removable without affecting the core mod.
