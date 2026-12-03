# game_window.py Scene recipes

## 福地 panel (地灵 screen)

Worked 2026-11-28 to 2026-11-30. The mountain site is not at the origin, so fixed coordinates from older scripts fail.

1. Options: `key_key.use:key.keyboard.u`, and prefix `check.client_options` with `version:3955\n` (without it the key line breaks options parsing).
2. `guworld enter guworld:blissful_land_fox_immortal {player}`, then wait for the log line `Waterways of blissful_land_fox_immortal`: the first entry blocks the server about 48 s, and an RCON call sent meanwhile times out and kills the run.
3. `data get entity {player} Pos`: the entry sits 160 blocks due south of the mountain center, so center = (x, z − 160), chunk middle.
4. RCON runs in the Overworld: wrap every world command (`forceload`, `setblock`, `fill`, `tp`, `summon`, `execute if block`) in `execute in guworld:blissful_land_fox_immortal …`.
5. Claim: forceload the center chunk; from the highest `guzhenren:soulsunder_stone` in the center column upward, `setblock` a stone at y and `tp` the player onto it, at least 1.1 s per step (the claim runs on the once-per-second heartbeat). The broadcast `易主` in the Scene log confirms it.
6. Build a glass platform away from the pillar, summon `guzhenren:earth_spirit_blissful_land_fox_immortal` with `NoAI:1b` 3 blocks in front of the player, press `U`. Number keys switch pages (`1` = map).
7. Map hover without focus: post `WM_MOUSEMOVE` (0x0200, lParam = y << 16 | x in client px) through `gw.post`, twice about 0.6 s apart, before the shot. Size 1600×1000 with `guiScale:2` avoids the compact layout.

Extra mods for both sides go in Scene's `mods` (JEI, kotlinforforge + libIPN + IPN from `run/mods`).

## Tracking bursts

Animation claims: `data get entity … Pos` → `tp` → shot, about 0.6 s a frame, with an explicit interval; cinematic moves (温养 fly-back takes 1 s) need cleared terrain (`fill … air`) and the F5 front view.
