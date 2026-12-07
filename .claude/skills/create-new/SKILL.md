---
name: create-new
description: New content for GZR — use whenever a task adds or reworks a Gu, entity, item, block, effect, clothing piece, mechanic, advancement or UI screen, including when Alex says "新增", "加一个", "做个新蛊", "新机制" or "新界面", and before any code for it. Covers the design confirmation Alex must answer with 「开始」, lifecycle classification, registrar chains, entity and asset contracts, test layers, and the wiki and count updates the same task owes.
---

> **Trigger**: Adding or reworking Gu, entities, items, blocks, effects, clothing, mechanics or UI screens in GZR.
> **Goal**: Deliver complete gameplay path, assets, tests, and aligned docs within approved design (compile pass alone is insufficient).
> **Authority**: `AGENTS.md`, `《维护说明#写作与来源》`, and `sync-wiki` skill.

## Flow & Gates

| Stage | Action | Gate |
| --- | --- | --- |
| Confirm design | Confirm the final effect first: trace current behavior, show flow + parameter table,<br>UI mockups as one PNG per screen (sent as files, notes in captions; never HTML or artifacts);<br>offer real-world terms, Alex names the Chinese term and code English; numbers settle in rounds<br>Icons reuse an existing body/badge or vanilla render (「GUI 图标部件化」 in<br>`../assets/aseprite-gzr/AGENTS.md`); new pixel art or models go to `creative-session` | Alex said 「开始」;<br>no code before it |
| Study & classify | Read owning wiki page + existing sibling in same seam: a new Gu is one `GuRow` chain in `ModItems`<br>plus a new `SubForm` only when no existing form fits<br>Classify lifecycle by the design sheet's use (`GuUse`) and raise (`GuRaise`) tags, or as entity<br>Features hooking into the Gu system read《维护说明#共用实现纪律》 (接进蛊虫系统的功能) first | Seam and lifecycle class settled before coding |
| Declare | One registrar chain per item or effect, per《维护说明#代码结构》(语言与注册链 row);<br>providers and `EffectIcons` read the chains: never hand-write their lang keys, icons or tag members | Registry edits for a Gu + food + effect:<br>`ModItems`, `ModItemTags`, `ModEffects` only |
| Entity contract | Include type, attributes, spawn predicates, biome modifier,<br>renderer, model, texture, animation, lang, loot<br>Server owns writes/damage; client renders synced state<br>Settle cooldown, owner, death, load, dimension change, and target loss upfront | No spawn egg, taming, or breeding added |
| Visual assets | Import models read-only from Blockbench authority;<br>custom renderers preserve invisibility, team visibility, and glow<br>Supply placeholder texture passing `runData`<br>+ exact asset spec (vanilla ref, dimensions, mcmeta, colors, placement) for Alex<br>Armor/clothing: fit both 4 px (wide) and 3 px (slim) skin arms — `*_arm_wide` / `*_arm_slim` bones,<br>Epic Fight `<side>Arm` / `<side>ArmSlim` parts, hide the mismatch per wearer<br>(pattern: `ClothingArmorRenderer`, `EpicFightClientIntegration`); runClient's `Dev` wears the slim<br>Efe skin (3 px arms), so check wide arms separately | `runData` passes; asset spec complete;<br>armor checked on slim and wide skins |
| Tests & datagen | Layers per《维护说明#测试分层》: registry-free logic in L1 `src/test/pure`,<br>registered objects, worlds and ticks in L2 `src/test/game` via `GameTestPlayers`<br>After provider edits run `local_checks.py data`, inspect `src/generated`, then `gametest` | L1/L2 tests and `data` drift check green |
| Docs & triggers | New item: update wiki gate item groups, player-table row, and homepage count in same task<br>(`GuRow` change updates player table)<br>Fire advancement triggers only on successful use (never commands)<br>Put implementation invariants in class Javadoc; put spec/rationale in wiki, never both<br>Finish with `sync-wiki` skill and required `AGENTS.md` checks | Wiki gate, `doc_conventions.py`, and `local_checks.py` green |
