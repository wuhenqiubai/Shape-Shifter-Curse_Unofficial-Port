# 注册规范

- Perk 和 PerkTree 在 `perk/RegPerks.java` 中注册，便于统一调整图标等 API。不要放回 `studio/StudioGenerated.java`。
- 按现有写法声明 `public static final Identifier P_Xxx = registerPerkCommon(new NormalPerk(...).setIcon(...).cost(...).addPower(...).removePower(...));`；树使用 `T_Xxx = registerPerkTree(new PerkTree(...).addNode(P_Xxx, tier, y, P_Previous));`。Perk ID 只在其注册构造器中定义，节点及前置直接引用常量，禁止重复拼写 Perk ID。先声明 Perk，再声明引用它们的树；费用使用 `BaseCost`/`ItemCost`。
- 静态形态的技能树在 `registerPlayerForm(new ... .perkTree(RegPerks.XXX))` 的构建链中挂载。注册会调用 `onRegister()`，之后不得再修改形态的技能树等构建数据。
- 物品、实体、召唤物和客户端渲染器分别放到对应的现有注册类中；不要建立聚合多个注册域的形态专属 Content 类。
- Studio 管理的内容定义保存在 `.ssc-studio/content.json`。生成器在 `RegPerks.java` 的明确标记区域中维护 Perk/树字段，并修改形态声明中的树绑定；区域外的手写代码需要保留。
- Studio 字段保留 `SSC_P_`/`SSC_T_` 前缀以区分所有权，树节点同样引用常量（包括区域外已有的 `P_Xxx`）。转为手写注册的定义应从 Studio 管理清单中移出，避免重复注册；不得自动覆盖同 ID 手写代码。旧生成区域仅在与旧配置完全匹配时迁移。
- 调整注册生成规范时，同时修改相邻 `SSC_studio` 仓库的生成器、迁移保护和测试；不能只修一次生成结果。

<!-- gitnexus:start -->

# GitNexus — Code Intelligence

This project is indexed by GitNexus as **Shape-Shifter-Curse_Unofficial-Port** (16640 symbols, 49421 relationships, 563
execution flows).

> Index stale? Run `node .gitnexus/run.cjs analyze --index-only` from the project root — it auto-selects an available
> runner. No `.gitnexus/run.cjs` yet? Bootstrap with `npx`, `bunx`, or `pnpm dlx` — e.g. `bunx gitnexus@latest analyze`
> (npm 11 npx crash; #1939).

## Always Do

- **MUST run impact before editing.** Use `impact({target: "symbolName", direction: "upstream"})` or
  `node .gitnexus/run.cjs impact "symbolName" --direction upstream --repo .`; report callers, processes, and risk. Never
  substitute grep for graph analysis.
- **MUST analyze graph changes before committing.** Use `detect_changes({scope: "all"})` (MCP) or
  `node .gitnexus/run.cjs detect-changes --scope all --repo .` (CLI fallback). `partial: true` or `truncated: true` is
  not a clean check — a zero means unseen, not unaffected; re-run it. For regression review:
  `detect_changes({scope: "compare", base_ref: "ver/1.21.1_main"})` or
  `node .gitnexus/run.cjs detect-changes --scope compare --base-ref "ver/1.21.1_main" --repo .`.
- MUST warn on HIGH/CRITICAL `risk` pre-edit; never use `riskSharedAxes` to waive a HIGH/CRITICAL `risk` warning.
  Compare File/symbol: MCP File omits axes; Graph-RAG expands File.
- **MUST treat `risk: UNKNOWN` as unresolved, not as low.** An empty caller set is not evidence the symbol is unused —
  it can also mean the callers are not resolvable by the index (plain-object property access, dynamic dispatch,
  cross-language calls). `impact` pairs `UNKNOWN` with a `riskNote` saying so. Confirm with a text search before
  treating the symbol as safe to change or delete; do not proceed on the strength of a zero.
- **MUST use `query({search_query: "concept"})` for concepts/flows, `context({name: "symbolName"})` for a named symbol,
  or `impact` for blast radius, on read-only callers, dependencies, imports, or execution flow.** Graph first; text
  search only for empty/`UNKNOWN`/literals.
- For security review, `explain({target: "fileOrSymbol"})` lists taint findings (source→sink flows; needs
  `analyze --pdg`).

## Never Do

- NEVER edit a function, class, or method before MCP/CLI impact analysis.
- NEVER ignore HIGH or CRITICAL risk warnings from impact analysis, and never read `UNKNOWN` as an all-clear — it means
  the walk could not answer, which is the one verdict that requires confirming by other means.
- NEVER rename symbols with find-and-replace — use `rename` which understands the call graph.
- NEVER commit before MCP/CLI graph change analysis.

## Resources

| Resource                                                             | Use for                                  |
|----------------------------------------------------------------------|------------------------------------------|
| `gitnexus://repo/Shape-Shifter-Curse_Unofficial-Port/context`        | Codebase overview, check index freshness |
| `gitnexus://repo/Shape-Shifter-Curse_Unofficial-Port/clusters`       | All functional areas                     |
| `gitnexus://repo/Shape-Shifter-Curse_Unofficial-Port/processes`      | All execution flows                      |
| `gitnexus://repo/Shape-Shifter-Curse_Unofficial-Port/process/{name}` | Step-by-step execution trace             |

## CLI

| Task                                         | Read this skill file                               |
|----------------------------------------------|----------------------------------------------------|
| Understand architecture / "How does X work?" | `.claude/skills/gitnexus-exploring/SKILL.md`       |
| Blast radius / "What breaks if I change X?"  | `.claude/skills/gitnexus-impact-analysis/SKILL.md` |
| Trace bugs / "Why is X failing?"             | `.claude/skills/gitnexus-debugging/SKILL.md`       |
| Rename / extract / split / refactor          | `.claude/skills/gitnexus-refactoring/SKILL.md`     |
| Tools, resources, schema reference           | `.claude/skills/gitnexus-guide/SKILL.md`           |
| Index, status, clean, wiki CLI commands      | `.claude/skills/gitnexus-cli/SKILL.md`             |

<!-- gitnexus:end -->
