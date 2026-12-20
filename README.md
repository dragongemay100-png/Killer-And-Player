# Killer & Player

A Fabric multiplayer game mode for Minecraft 26.2.

## Environment

- Minecraft 26.2
- Fabric Loader 0.20.1+
- Java 25
- Mod ID: `killerandplayer`

## Player commands

- `/kap join` — join the waiting list for the next round.
- `/kap leave` — leave the waiting list before a round starts.
- `/kap status` — view the current round phase and participant count.

## Administrator commands

Requires permission level 2 (operator).

- `/kap start 60` — start a 60-minute round.
- `/kap start 90` — start a 90-minute round.
- `/kap stop` — stop the active round.
- `/kap reset` — clear the round state.

## Implemented round behavior

- Registered participants are assigned roles when an administrator starts a round.
- One participant is selected randomly as the Killer; all other participants become Citizens.
- The Killer receives Strength III for the round.
- The remaining time is sent to participants as an action-bar message every second.
- A Citizen defeating the Killer ends the round and receives the winner-reward eligibility message.
- The Killer eliminating a Citizen triggers a center-of-chat elimination announcement.
- The optional NPC test remains isolated under `src/testnpc` and is not required by the multiplayer core.

## Localization

- `en_us.json` contains English translations.
- `ar_sa.json` contains Arabic translations.
- Java source, identifiers, and code comments remain English-only.

## Planned integration work

HardLife integration remains optional. The HardLife API and exact reward table/probabilities must be confirmed before implementing heart/life changes or assigning reward values. The standalone game mode does not require HardLife to load.
