# Optional NPC test helper

The test helper is implemented separately from the round manager.

## Commands

- `/kap npc spawn` — administrator command; creates an invulnerable, stationary vanilla villager named **K&P Test NPC** at the administrator's position.
- `/kap npc remove` — administrator command; removes all test NPCs in the current dimension.
- Right-click the NPC — displays the current round phase, waiting count, participant count, and remaining seconds.

## Important scope

- The NPC is a test helper for entity spawning, visibility, persistence, interaction callbacks, and cleanup.
- It is **not** a Killer/Citizen participant and does not count toward the two-player minimum.
- It does not yet have custom skins, a custom renderer, pathfinding/combat AI, dialogue screens, or the ability to join/play a round as a bot.
- The NPC is tagged with `kap_test_npc`; removal only targets entities with that tag.
- The entire helper can be removed by deleting `NpcTestSystem.java`, removing its registration from `KillerAndPlayer.java`, and removing the NPC command branch/import from `GameCommands.java`.

This keeps the test entity isolated and prevents it from changing multiplayer role selection.
