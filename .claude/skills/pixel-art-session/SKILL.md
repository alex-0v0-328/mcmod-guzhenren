---
name: pixel-art-session
description: Pixel-art side session for GZR in the create-pixel-art preset environment — use whenever new pixel art is needed (item or Gu icons, GUI parts, badges, textures, clothing or entity skins), when Alex says "pixel art 环境", "像素画环境", "开个画图子会话" or "让像素画会话画", or when create-new's design step lists art that no existing body, badge or vanilla render can cover. Covers reuse check, starting in create-pixel-art, the brief, waiting, wiring the final PNGs into the mod, and archiving.
---

> **Trigger**: New pixel art is needed for GZR, or Alex asks for the pixel-art environment.
> **Scope**: `mcp__ccd_session__*` and `mcp__ccd_session_mgmt__*` in the Claude desktop app; elsewhere tell Alex the step to run by hand.
> **Done**: The final PNGs are wired into the mod and the pixel session is archived, or Alex said to keep it.

## Start

| Stage | Action | Gate |
| --- | --- | --- |
| Reuse | List reuse options first: existing body, badge or vanilla render<br>(「GUI 图标部件化」 in `../assets/aseprite-gzr/AGENTS.md`) | Alex picked new art over reuse |
| Place | Run `list_start_targets` first (names change); start in preset `create-pixel-art`<br>(`../assets/aseprite-gzr`); a preset start drops the environment's extra folders,<br>so say so and ask Alex to add them or start it from the picker | The pixel session never writes the mod |
| Model | Pass `model` whenever Alex picked one (the preset carries its own default);<br>confirm with `get_session` | Running on the picked model |
| Turn | `start_session` works only on Alex's own turn (not hook, task or session notes;<br>a card answered on an automated turn does not count) | — |

## Brief Template

- Each sprite: name, size in px, vanilla reference, palette or colors, placement, and the reuse options Alex turned down.
- Output: final PNGs plus an integration list (file → mod path → where code uses it).
- Rewrite in place; report only in the final message (≤15 lines), never in a report file.
- Ship through `commit-push` in its own repo, then run `exit-session` itself.
- Subagents only through the gzr tiers, after Alex picks the tier.

## While Running

| DO | DON'T |
| --- | --- |
| Wait on session notes; read a full report with `list_events`<br>(limit 4; the 400-character note is cut) | Poll; wait on report files |
| A session stuck on a card: read its `AskUserQuestion` input from its `.jsonl`, put it to Alex here,<br>relay the answer | Re-list questions Alex already answered there |
| Batch instructions per `SendMessage`; if a send errors, stop and tell Alex | Wake a finished session with status messages |

## Finish

- Copy icons into the mod only after the pixel session's final version; wire a badge only where code uses it.
- Verify the pixel repo's SHA before telling Alex it is done; a session that ran `exit-session` archived itself.
- Otherwise archive it with `archive_session` without asking; a mid-turn session refuses, so tell it to stop and archive after its note. In auto mode the first call may bounce with a hook-added `session` label: resend that exact input.
- Keep it while it has an open to-do or unanswered question, or Alex said to keep it; then ask once after the task ships.
