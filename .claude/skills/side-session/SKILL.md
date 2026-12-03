---
name: side-session
description: Start and run Claude Desktop side sessions for GZR — use when Alex asks for a 子会话, a parallel or background session, or a preset environment such as "pixel art 环境" / "像素画环境" (create-pixel-art), or when plan steps split into independent sessions. Covers place and preset, model, ultracode, the brief template, waiting and relaying, and archiving.
---

> **Trigger**: Alex asks for a sub-session, parallel session or preset environment, or plan steps can each run on their own.
> **Scope**: `mcp__ccd_session__*` and `mcp__ccd_session_mgmt__*` in the Claude desktop app; elsewhere tell Alex the step to run by hand.
> **Done**: Every session started is verified (diff, SHA, CI) and archived, or Alex said to keep it.

## Start

| Stage | Action | Gate |
| --- | --- | --- |
| Place | Mod work: this checkout, `use_worktree: false` (Alex's sessions share the main checkout)<br>Preset: run `list_start_targets` first (names change); "pixel art 环境" = `create-pixel-art`<br>(`../assets/aseprite-gzr`); a preset start drops the environment's extra folders,<br>so say so and ask Alex to add them or start it from the picker | A pixel-art session never writes the mod;<br>a mod session wires its final PNGs in<br>from an integration list |
| Model | Pass `model` whenever Alex picked one (a preset carries its own default); confirm with `get_session` | Running on the picked model |
| Ultracode | A brief or message saying "ultracode" does nothing: give Alex the line `ultracode 继续`<br>to paste there, then count `Workflow` tool uses in its `.jsonl` | Workflow calls seen |
| Turn | `start_session` works only on Alex's own turn (not hook, task or session notes;<br>a card answered on an automated turn does not count); for a chain, start all now with<br>read-only prep and a hold-until-「Sn 开工」 brief, then release each with `SendMessage` | — |
| Contracts | A shared interface file parallel sessions read (API, packet, registry names):<br>ask Alex before creating it, then name it in every brief | — |

## Brief Template

- Goal, files or area, done criteria; allowed and forbidden paths; what each other live session owns (never two writers on one file).
- Rewrite in place; report only in the final message (≤15 lines), never in a report file.
- Ship through `commit-push`, then run `exit-session` itself.
- Subagents only through the gzr tiers, after Alex picks the tier.
- Pixel art: list reuse options first (existing body, badge, vanilla render); the mod session copies icons only after the pixel session's final version and wires a badge only where code uses it.

## While Running

| DO | DON'T |
| --- | --- |
| Wait on session notes; read a full report with `list_events`<br>(limit 4; the 400-character note is cut) | Poll; wait on report files |
| Foreign edits to a file you own: stop writing it, read theirs, ask Alex to split ownership<br>(his last pick: the later session owns `src/main`, the earlier one finishes `src/test` and the wiki) | Overwrite or revert another session's edits |
| A session stuck on a card: read its `AskUserQuestion` input from its `.jsonl`, put it to Alex here,<br>relay the answer | Re-list questions Alex already answered there |
| Before `data`/`runData`, check `git status` for other sessions' generated WIP and snapshot it<br>(the run rewrites every session's `src/generated`) | Run Gradle blind to sibling WIP |
| Batch instructions per `SendMessage`; if a send errors, stop and tell Alex | Wake finished sessions with status messages |

## Finish

- Verify the result (diff, SHA, CI) before telling Alex it is done; a session that ran `exit-session` archived itself.
- Uncommitted files outlive the archive: the main session ships them through `commit-push`.
- Archive the rest with `archive_session` without asking; a mid-turn session refuses, so tell it to stop and archive after its note. In auto mode the first call may bounce with a hook-added `session` label: resend that exact input.
- Keep sessions with an open to-do or unanswered question, and those Alex said to keep, until the task ships; then ask once.
