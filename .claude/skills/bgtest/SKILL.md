---
name: bgtest
description: Background in-game testing for GZR through the bgtest and mcpfabric MCP servers — use when a change must be seen or driven in a real client (screens, HUD, tooltips, key or item use, entities, multi-day ticks), when a goal lists in-game observations that need screenshot evidence, when a breakpoint in the running game is needed, or when Alex says "实机测一下", "进游戏看看", "截图给我" or "bgtest". Covers status → start → act → stop, Alex's rules and the known traps.
---

> **Trigger**: A behavior needs a real client: GUI/HUD/tooltip look, key or item use, entity or world state, day advance, a debugger breakpoint, or screenshots for a goal-listed check.
> **Manual**: `../mcmod-bgtest/README.md` (every tool, start argument and `bgtest.json` field); project config `bgtest.json`.
> **Boundary**: Produces evidence only; feel and taste stay Alex's acceptance and are never a `/goal` criterion.

## Rules (Alex 定)

| DO | DON'T |
| --- | --- |
| Call `status` first; `stop` at the end, also after a failure | Start beside Alex's own client (start refuses;<br>`queueSeconds` waits for it) |
| One bgtest client at a time across sessions; pass `owner` and `reason` | Leave a client running past the task |
| Mix mods, resource packs and shaders freely; test the full pack too (`mods: "pack"`)<br>when a change meets other mods | Prebuild the GUWORLD jar for GZR; use `project: "guworld"`<br>for fresh terrain |

## Flow

| Stage | Action | Gate |
| --- | --- | --- |
| Prepare | `status` (running client, pid, kept worlds); choose `project`, `mods`/`packMods`,<br>`resourcepacks`, `shaders` (need `packMods: ["iris", "sodium-neoforge"]`), `size`,<br>`setup` console commands (`@p` = player), `keepWorld` | No other client, or `queueSeconds` set |
| Start | `start` builds through the Gradle lock wrapper, then joins a world | `ready: true`; `screen` empty or expected;<br>`loaded` lists the mods |
| Act | `key`/`repeat` (mod key handlers fire), `screen` + `click` (GUI coordinates, JEI sees it),<br>`tooltip`, `nbt` (player attachments), `invoke` (`$player`, `$server`, `$screen`…),<br>`advance` (days, ticks), `messages` (action bar, title);<br>mcpfabric: `screenshot`, `run_command`, `query_entities`, `get_ui`, `tick_control` | Every claim backed by a returned value or a shot |
| Debug | JetBrains MCP: `xdebug_attach_to_process {pid}` → `jvm_debug_set_method_breakpoint` →<br>`xdebug_control_session WAIT_FOR_PAUSE` → evaluate → `RESUME`; `STOP` detaches | First debugger call waits for Alex's approval in IDEA |
| Stop & report | `stop` (`keepWorld: true` keeps the save for the next start);<br>send shots with `SendUserFile` (`bgtest-shots/`), values, and the items left for Alex's feel check | `status` shows no client |

## Traps

- Act only after `ready`: the player exists before the terrain screen closes, and keys sent earlier go to the loading screens.
- The integrated server has no `save-all`; save mid-run with `invoke $server#saveEverything`.
- A kept modded world asks the experimental world-gen backup question; the companion mod answers it.
- `invoke`, `nbt`, `tooltip`, `repeat` and `screen` return longs past 2^53, NaN and infinities as text.
- `tp` places the feet: subtract the 1.62 eye height when aiming a close-up shot.
- Tools missing from mcpfabric: local `.mcp.json` needs `MCPFABRIC_TOOLSETS=operator,entities,vision,session,ui,devtools` (never `compact`), then a Claude Desktop restart.

## Fallback

A check that needs a dedicated server plus a client (multiplayer sync, RCON setup scripts) uses `tools/game_window.py scene` (wiki《维护说明#工具与运行环境》); worked recipes in `RECIPES.md`.
