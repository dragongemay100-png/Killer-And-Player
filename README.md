# Killer & Player

A lightweight Fabric server-side minigame using vanilla Minecraft presentation.

## Current round rules

- At least two online participants are required.
- One participant is selected as the Killer; all others are Players.
- Role information is sent privately. The public role-selection animation never identifies the Killer.
- No Strength, Glowing, wall vision, tracking, custom entities, or custom rendering is used.
- The vanilla boss bar displays the countdown and changes green, yellow, then red.
- If the Killer eliminates one Player, the Killer wins and the round ends.
- If the Killer is eliminated, the round ends with no rewards.
- If the timer expires, the Players have escaped; the round ends with no rewards.
- No reward distribution is implemented yet.

## Operator commands

- `/kp start` — start a 60-minute round.
- `/kp start <minutes>` — start a round lasting 1–180 minutes.
- `/kp stop` — stop the active round.
- `/kp status` — show the current round status.

Commands require operator permission level 2.
