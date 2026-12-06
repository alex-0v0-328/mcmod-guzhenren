@AGENTS.md

> **受众**：Claude Code 专属补充；通用规则与裁决顺序见 `AGENTS.md`。

- **子代理委派**：只经 `.claude/agents/` 的预设 `preset-lv-top`、`preset-lv-mid`、`preset-lv-eco`（工作流 `agentType` 同此；缺工具时才用内置类型），预设由 Alex 先选。
- **常驻技能注入**：SessionStart 每技能单独一条（上限 10,000 字符）；若只到预览（Output too large），先读落盘文件再答。
- **`/goal`**：手感验收与 Alex 留作占位的数值不算目标条件；目标列了实机观察就用 `bgtest` 截图取证。
  - 只剩 Alex 的项时问一次「本次目标是否到此关闭？」；目标文本本身要求他实机验收时，直接告诉他输入 `/goal clear`。
  - 等子会话时挂一个后台监视（如 HEAD 变化）让 Stop hook 延后，不逐轮发状态行。
- **memory**：只存跨会话进行中状态、本机环境事实与外部指针；规则与偏好进 `AGENTS.md`、常驻技能或按需技能，设计事实与 Alex 的裁定进 Wiki 后只留指针。
