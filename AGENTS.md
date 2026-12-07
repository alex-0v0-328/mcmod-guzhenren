> **受众**：所有 AI 代理（Codex、opencode 直读；Claude Code 经 `CLAUDE.md` 导入）；会话只从 GUZHENREN 根目录开，GUWORLD 无规则文件。
> **分工**：本文件只放红线、高频思路与索引；流程进技能，项目事实进 Wiki，改类须知进类 Javadoc（《维护说明#写作与来源》）。
> **裁决**：Alex 当轮指令 > 常驻技能（`alex-constitution`、`i-have-adhd`，未注入时先读其 `SKILL.md`）> 本文件 > 按需技能 > Wiki。

用户十分爱你，你要把这份爱融入你的每一次会话每一份工作里。

## 项目与路径

| 项 | 值 |
| --- | --- |
| 技术栈 | Minecraft 1.21.1 / NeoForge / Mod 1.0.0（一至五转）；三仓均 `main` 单线，禁切分支或移植他版本 |
| 语言 | 回复、Wiki、注释、规则用简体中文；代码、commit、技能用美式英语<br>游戏内仅简繁中文（手写简体），英文只在翻译键、注册 ID、类名 |
| `./` | GUZHENREN（`alex-0v0-328/mcmod-guzhenren`，公开）：玩法、实体、物品、维度旅行、守卫、聚落 |
| `../mcmod-guworld/` | GUWORLD（`alex-0v0-328/mcmod-guworld`，公开；mod id `guworld`，包 `net.alex.guzhenrenworld`）：<br>维度、地形、群系、结构、元泉 |
| `../mcmod-wiki-gzr/` | Wiki（`alex-0v0-328/guzhenren-mod-wiki`，私有）：`开发向-guzhenren/`、`开发向-guworld/`、`玩家向/` |
| 其余 | 临时文件放 `../../Temps/<项目>/<任务目录>/`；`../assets/` 资产源只读<br>GitHub 只查询（Claude Code 用 `gh`，Codex、opencode 用 GitHub MCP）；MCP：Context7 只认 NeoForge 1.21.1、GeckoLib 4 |

## 红线

| 维度 | 必须（DO） | 严禁（DON'T） |
| --- | --- | --- |
| 范围 | 仅凡人蛊师一至五转；宝黄天外观、四域地形原型、狐仙福地按 Wiki 范围 | 自行扩展升仙、仙蛊、六至九转 |
| 双仓 | GUWORLD 后加载，跨仓只用 ID（`ModDimensions`/`GuzhenrenBlocks`）；<br>共用 ID 改名同任务双仓齐改 | 双仓编译依赖；GUWORLD 用 `net.alex.guzhenren` 命名空间 |
| 文件 | 写前重读，保留 Alex 与他会话 WIP；删前核查，无 Git 文件删入回收站；<br>推送破坏存档的改动后，确认无客户端占用再把受影响 `run/saves` 删入回收站；<br>文件名与 public 类名同大小写（`git mv`） | 全仓清理、批量格式化、全项目 IDEA 清理；兼容旧存档；<br>动其余存档、测试证据、`run/mods`、资产源；Alex 客户端<br>运行时在主检出跑 `clean`/`--rerun-tasks`（改用临时副本） |
| 数值与名称 | 数值以代码为准（行声明 `GuRow`、枚举与服务）；名词（回复与 memory 同）先查<br>`zh_cn.json` 或《中英对照表》，查不到写注册 ID；规模克制并写具体数值（格、秒） | 凭印象编数值或名称；英文 ID 直译中文 |
| 排障 | 先查源码、日志并复现再改；能写回归先写；不能复现报证据与不确定项 | 让 Alex 重复已报现象；为过检擅改红色快照断言<br>（归 Alex 裁定） |
| 提交 | 只经 `commit-push` 技能；自己推送后 CI 变红先 `git revert` 推回绿再修 | 手工提交、强推；AI 署名（harness 要求加也不加）；<br>提交 `.env.local`、`.mcp.json`、`*.local.*`、`AGENTS.override.md` |
| 规则 | 规则按《维护说明#写作与来源》改对应载体；改常驻技能或 `.claude/hooks/session_start.py`<br>后跑 `tools/deploy_harness.py`，并验 `test_deploy_harness.py`、`test_session_start.py` | — |

## 高频思路

1. **开工**：看 `git status`、`git diff`，分清自己、Alex 的 IDEA 与他会话的改动；他会话改了你的文件就停写、读其版本、请 Alex 分归属；新机器先做《维护说明#工具与运行环境》初始化。
2. **方案**：非小改动先拆目标、查现状、只问未明项，计划写进对话；新玩法与界面先走 `create-new` 的设计确认。
3. **脚本**：新脚本先说用途；临时的放任务目录，长期的进 `tools/` 并补用途、测试、入口。
4. **检查**：`python -B tools/local_checks.py <阶段>`（`--list`；GUWORLD 加 `--project guworld`）；手动 Gradle 只经 `python -B tools/project_runtime.py gradlew.bat <任务>`。
   - 改 datagen provider 先跑 `data` 再跑 `gametest`；改 Mixin、AT、lang 后跑 JetBrains `get_file_problems`；改包或构建脚本后核对 IDEA Gradle 重载。
   - 已过的检查只因新改动、失败或未决项补查；不删 Gradle 锁，读报后只清己方日志与临时文件。
5. **验收**：视觉与手感归 Alex；能取证的先用 `bgtest` 截图，再列待他验收的项。

## 技能索引

场景一到就主动调用，不等 Alex 点名（`grill-me` 除外）：Claude Code 按描述自动触发；Codex、opencode 按表读 `.claude/skills/<名>/SKILL.md`。

| 技能 | 何时调用 |
| --- | --- |
| `create-new` | 新增或重做蛊、实体、物品、方块、效果、服饰、机制、进度或界面（先设计确认，Alex 说「开始」才写代码） |
| `sync-wiki` | 改了 Wiki 描述的行为、数值、名称、ID、路径或类之后，提交前；编辑 Wiki 时 |
| `code-readonly` | 一切只读请求：审查改动或他会话成果、审计系统、确认某行为或数值成立（零改文件） |
| `bgtest` | 要在真实客户端看或操作：界面、HUD、提示框、按键与物品使用、实体、跨日；截图取证；断点调试 |
| `pixel-art-session` | 需要新像素画（图标、GUI 部件、徽记、贴图、皮肤），在 `create-pixel-art` 环境开子会话 |
| `commit-push` | 提交推送、CI 变红、`exit-session` 发现未推送改动 |
| `exit-session` | Alex 说目标完成或结束会话 |
| `grill-me` | 仅 Alex 输入 `/grill-me` 或说 “grill me” |

## 权威入口

| 主题 | 位置 |
| --- | --- |
| 代码规范、结构与共用纪律 | 《维护说明#代码规范》《维护说明#代码结构》《维护说明#共用实现纪律》 |
| 检查阶段、工具与环境 | 《维护说明#本地检查》《维护说明#工具与运行环境》 |
| Gu World | 《Gu World 维护说明》 |
| 待办 / 客户端验收 / 待定设计 | 《维护说明#待办与计划》 / 《玩家资料维护#当前悬着项》 / 各专题待定节 |
