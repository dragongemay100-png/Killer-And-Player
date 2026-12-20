# Killer & Player

A Fabric mod foundation for a Killer-versus-Players game mode, with optional HardLife integration.

## Target environment

- Minecraft: 26.2
- Mod loader: Fabric
- Java: 25
- Mod ID: `killerandplayer`

## Implemented foundation

- Fabric mod entry point.
- Round lifecycle states: waiting, running, and finished.
- Player role model: Killer, Citizen, or None.
- Basic round clock state.
- Optional NPC test location kept separate from the main source set.

## Planned gameplay

- Randomly select one Killer when a multiplayer round starts.
- Assign all other participants as Citizens.
- Support 60- or 90-minute rounds with an on-screen timer.
- Add round announcements and reward distribution.
- Add optional HardLife integration through a confirmed compatibility API.

## Compatibility note

Minecraft 26.2 uses Mojang's unobfuscated class names. Older Yarn-based source imports must be migrated before Minecraft-facing commands, events, and effects are reintroduced. The current commit restores the last verified compiling foundation rather than shipping unverified gameplay code.

## Localization

- `en_us.json` contains English text.
- `ar_sa.json` contains Arabic text.
- Java identifiers, source code, and code comments remain English-only.
