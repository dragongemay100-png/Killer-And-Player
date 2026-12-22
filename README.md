# Killer & Player

A Fabric server-side game mode built around vanilla Minecraft presentation.

## Current milestone: core round

- Starts a round with at least two online players.
- Randomly selects one Killer; all other participants become Players.
- Shows a short role-selection animation using the vanilla title overlay.
- Reveals each participant's role privately.
- Displays a vanilla boss bar countdown above the screen.
- Changes the timer bar from green to yellow to red as time runs out.
- Ends the round when the Killer is eliminated, all Players are eliminated, or time expires.

## Operator commands

- `/kp start` — start a 60-minute round.
- `/kp start <minutes>` — start a round from 1 to 180 minutes.
- `/kp stop` — stop the active round.
- `/kp status` — show the current round status.

Commands require operator permission level 2.

## Planned follow-up milestones

1. Reward distribution after the core round has been tested.
2. Optional HardLife integration and the HardLife gift item.
3. Additional vanilla-style reward items and balancing.

No custom NPCs, custom textures, or client-side rendering are included in this milestone.
