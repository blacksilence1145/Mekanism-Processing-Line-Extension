# 化学品异步处理工厂（Chemical Asynchronous Processing Factory）设计方案

> 设计稿 v0.5 · 2026-12-20（v0.5 真异步实现与验证见 §14；§1–§13 为 v0.4 基线设计）
> 基线：仓库 `mekanism_processing_line_extension`，版本 `1.0.2-fix`（`03ca875`）
> 环境：Minecraft 1.21.1 / NeoForge 21.1.x / Mekanism 10.7.19.85 / MekanismElements 3.0.30
> 状态：v0.4 路线 B 已实现（§12、§13，本地提交 `db789e3`、`06c38de`；运行时展开计划、单体机、9 输入罐、显式目标选择、GUI/JEI、资源、自检均已落地）。**v0.5 真异步改版已实现**（10 输入罐 + 5 中间体罐、固定 K=4 并行进程、有效停点变体、删箭头+进程面板、Dump/`/reload` 语义等；实施与验证记录见 §14.12）。路线 A 的对比保留在 §9（未采用）。

---

## 0. 决策摘要（先看这里）

**已确认（2026-12-20，含第三轮）**

- **名称/ID**：使用正确拼写；单体机 block id 为 `chemical_asynchronous_processing_factory`（中文名：化学品异步处理工厂）。
- **形态**：只做单体机；不做 17 级工厂线；以后效仿 MekMM 做大型机器，先搁置。
- **配方来源**：**路线 B —— 运行时扫描全部已加载的 `mekanism:chemical_infusing` 配方，递归展开成最小整数批计划（Plan）**。不新增配方 JSON。任何模组（含 KubeJS）新增的灌注配方都会自动支持，这是与 1.21.1 现有"多输入固定配方机器"的主要差异点。
- **目标选择**：不自动选目标；必须由玩家显式选定。同一目标的多个方案变体可在变体内自动/手动选择。
- **展开策略**：运行时自动生成有效停点变体（不发 JSON、不加 stopChemicals 配置）；`disabledTargets` 配置仍未做。
- **罐数（v0.5）**：10 个输入罐 + 5 个内部中间体罐 + 1 个输出罐。
- **数值**：固定 K=4 个虚拟进程；`ticksPerOperation = 1`、每个活跃进程 `usage = 800 J/t`、`storage = 1,280,000 J`、罐容量 10,000 mB。
- **后续再做**：KubeJS 自定义一步配方、Mek-Energistics 样板自动化、公共 API 登记、大型机器、可配置 K、两氮共用罐位优化。

路线 A（显式多输入配方 JSON）未采用；其对比和任务清单保留在 §9、§10 供回顾。路线 B 的详细设计在 §1–§8，最终开发清单在 §11。

---

## 1. 背景与目标

> §1–§13 是 v0.4 基线设计；v0.5 的增量与实施结果以 §14 为准。以下 §1–§8 是**路线 B（运行时展开，已选定）**的完整设计；路线 A 的对比和任务清单见 §9、§10（未采用）。最终开发清单见 §11。

### 1.1 问题

`mekanismelements:aqua_regia` 的王水配方是 5 层配方树：

- 王水 ← 硝酸 + 氯化氢
- 硝酸 ← 二氧化氮 + 水蒸气
- 二氧化氮 ← 一氧化氮 + 氧气
- 一氧化氮 ← 氨 + 氧气
- 氨 ← 氮（`c:nitrogen` 标签）+ 氢气
- 氯化氢 ← 氢气 + 氯气（Mekanism 原生灌注配方）

玩家要摆 6 台化学灌注器（至少 5 个中间步骤）、接 5 种底部原料、处理中间产物，机器占地、管道与排错成本都很高。

### 1.2 目标

- **G1**：一台机器有多个化学品输入，能接收嵌套灌注链的所有叶子原料。
- **G2**：自动展开任意深度的 `chemical_infusing` 配方（不限于王水），一步给出最终产物。
- **G3**：不改变原版化学灌注器的配方与行为；其他模组新增的灌注配方自动生效。
- **G4**：与现有体系的升级、JEI、配置、可选模组兼容；缺可选模组时不崩。
- **G5**：行为可预测、可自动化（管道/能力接口）、可自检。

### 1.3 非目标（首版）

- 不处理化学压射、溶解、结晶、氧化、电解等**非灌注器**配方。
- 不替代 Mekanism 的化学灌注器，也不改写原配方。
- 首版不做 KubeJS 专用的"一步到位"新配方类型（只自动识别 KubeJS 写入的化学灌注配方）。
- 首版不做 Mek-Energistics 样板自动化适配（列为后续阶段）。

### 1.4 名称（已确认）

| 用途 | ID | 中文名 |
|---|---|---|
| 首版单体机 | `chemical_asynchronous_processing_factory` | 化学品异步处理工厂 |
| 未来大型机器 | 待定（后续单独设计） | 待定 |

- 拼写采用正确的 `asynchronous`，不使用 `asynchoronous`。
- 用户已确认：只做单体机，不做 17 级工厂线；后续若做大型机器再另开设计。

---

## 2. 王水示例（已按 jar 数据验算）

### 2.1 现有配方（mekanismelements 3.0.30 / Mekanism 10.7.19.85）

| 产物 | 配方（单位 mB） |
|---|---|
| 氨 `mekanismelements:ammonia` | 1 `c:nitrogen` 标签 + 3 氢 → 2 氨 |
| 一氧化氮 `nitric_oxide` | 4 氨 + 5 氧 → 4 一氧化氮 |
| 二氧化氮 `nitrogen_dioxide` | 2 一氧化氮 + 1 氧 → 2 二氧化氮 |
| 硝酸 `nitric_acid` | 3 二氧化氮 + 1 水蒸气 → 2 硝酸 |
| 氯化氢 `mekanism:hydrogen_chloride` | 1 氢 + 1 氯 → 1 氯化氢 |
| 王水 `aqua_regia` | 1 硝酸 + 3 氯化氢 → 1 王水 |

标签 `c:nitrogen` 在运行时会解析为 `mekanismelements:nitrogen`（另有 `evolvedmekanism:nitrogen` 可选）。机器必须按**具体化学品**入罐，所以方案里会为每个标签替代品生成一个变体。

### 2.2 完整展开（以 8 mB 王水为一个最小整数批）

```
8 王水   = 8 硝酸 + 24 氯化氢
8 硝酸   = 12 二氧化氮 + 4 水蒸气
12 二氧化氮 = 12 一氧化氮 + 6 氧气
12 一氧化氮 = 12 氨 + 15 氧气
12 氨    = 6 氮 + 18 氢气
24 氯化氢 = 24 氢气 + 24 氯气
```

**叶子原料（输入罐需要接受的化学品）：**

| 输入化学品 | 需求（mB） |
|---|---|
| `mekanismelements:nitrogen`（来自 `c:nitrogen`） | 6 |
| `mekanism:hydrogen` | 42 |
| `mekanism:chlorine` | 24 |
| `mekanism:oxygen` | 21 |
| `mekanism:water_vapor` | 4 |
| **输出：`mekanismelements:aqua_regia`** | **8** |

**内部操作次数：**

| 层 | 灌注步骤 | 次数 |
|---|---|---|
| 1 | 氨 ×6；氯化氢 ×24 | 30 |
| 2 | 一氧化氮 ×3 | 3 |
| 3 | 二氧化氮 ×6 | 6 |
| 4 | 硝酸 ×4 | 4 |
| 5 | 王水 ×8 | 8 |
| **合计** | 6 种配方 | **51 次灌注操作** |

- 最小整数批输出 = 8 mB；不完整的比例（如只做 1 mB 王水需要 0.75 个氮、0.375 次一氧化氮操作）会被配平到 8 mB。
- 提供 5 种输入化学品即可，正好覆盖 9 个输入罐；不需要任何中间产物罐。
- 如果配置允许"停点"，比如停在氯化氢，方案会变成：6 氮 + 18 氢 + 21 氧 + 4 水蒸气 + 24 氯化氢 → 8 王水（27 次操作，跳过 24 次氯化氢操作）。停在硝酸+氯化氢则只有 8 次操作（8 硝酸 + 24 氯化氢 → 8 王水）。

### 2.3 其他可自动识别的目标（当前 libs 组合，共 17 条灌注配方）

除王水外，还会自动得到：氨、硝酸、一氧化氮、二氧化氮、硫酸、三氧化硫、氯化氢、六氟化铀、含氟硅岩铀燃料、硝酸铵、溴、用尽的核废料混合物、氰化氢、碘化钾、氰化钾、氘氚聚变燃料等。**数量随安装的模组变化**，设计不写死条数。

> 注意：Mekanism 的 `processing/uranium/sulfuric_acid.json` 实际是 `chemical_infusing` 类型（输出六氟化铀）。所以扫描必须按 `RecipeType`，不能按资源路径或命名空间前缀猜。

---

## 3. 机器方案

### 3.1 物理结构

建议首版为一台**单体机**：

```
                      ┌─────────────────────────┐
   9 × 化学品输入罐 ──► │ 化学品异步处理机          │ ──► 1 × 化学品输出罐
   （每个 1 种化学品）  │ 内部按层调度 / 结算       │
   能量输入 ─────────► │                         │
                      └─────────────────────────┘
```

- **输入罐**：9 个。每个罐只能装 1 种化学品；所有罐的化学品总量之和用于匹配方案。
- **输出罐**：1 个。只接受机器内部结算写入的目标产物（`BasicChemicalTank.output` 语义），可被管道/弹出器抽出。
- **没有物品输入/输出槽**（灌注器只吃化学品）。保留能量槽/升级安装方式，沿用现有单机写法。
- **化学品容器槽**（可选增强）：可加 1 个额外槽，放入化学品容器后自动填入匹配的输入罐；首版可不做，交给管道。
- 储罐容量默认各 10,000 mB（可配置）。王水一批只需要 6/42/24/21/4 mB，储备空间充足。

### 3.2 机器内部一次处理的流程

1. **空闲**：读取目标化学品（玩家在 GUI 选定，或配置允许时自动选择）。
2. **选方案**：取该目标的所有 Plan 变体，按优先级找第一个满足"叶子原料总量够 + 输出罐能放下这一批 + 有能量"的方案。
3. **启动**：锁定目标与方案，记录 `copies`（首版固定 1，见 §3.6）和进度。
4. **运行**：每 tick 抽取能量；按层计算进度；输入罐在外部不可被抽出（见 §3.4），因此运行中原料不会被管道抢走。
5. **结算**：进度到点后再次校验输入和输出空间；从 9 个输入罐按顺序扣除叶子原料，向输出罐写入 `batchOutput`。若输出罐暂时满/化学品不符，则停在完成状态等待，不扣原料、不丢产物。
6. **重复**：目标不变、原料还有剩余时自动开始下一批；否则回到空闲。

**输入消耗时机**：建议在结算时一次性扣除（和 Mekanism 的 `CachedRecipe` 在完成时 `use` 输入一致）。这样能量不足/暂停时不会先吃掉原料；因为输入罐对外只进不出，运行中被抢料的风险也消除了。若更希望"启动即锁定原料"，可以在实现时改为启动扣除；两者选一即可，但必须保证中途暂停可恢复。

**进度与存档**：tile 需要在 NBT 中保存目标化学品 ID、进度、当前方案标识；输入/输出化学品由罐自身保存。读档或缓存重建时若方案已不存在，因为原料还没被扣，直接把进度清零即可，不丢物品。

### 3.3 目标选择（必须显式，避免抢料）

这是本机器最重要的交互点。举例：如果输入罐里有氢和氯，它们既可以做氯化氢，也可以是王水的原料；没有目标锁定，机器无法判断玩家想要哪个。

建议：

- **默认**：目标为空 = 待机。机器什么都不做，避免误消耗。
- **GUI 页签/面板**：列出当前所有可生产目标（来自 Plan 缓存），支持滚动/翻页（搜索可选）。每行显示化学品图标、名称、最小批次输出量、叶子原料种类数、操作次数/深度。点击即选定，再点一次或按清除按钮取消。
- **方案变体**：同一目标若有多个生产配方/标签替代品，面板可展开显示；默认选第一个可用变体。机器**只**在当前目标的变体内切换，不跨目标。
- **不自动选目标**（已确认）：机器不会根据原料自动决定做什么；没有目标就待机。后续也不加入自动模式。
- **JEI 联动**（后续）：在 JEI 的异步处理配方页按 `+`/点击可把该目标发给机器。
- 目标只存化学品注册 ID（不是数值索引），读档稳定；同步到客户端用 `SyncableChemicalStack` 或等价的同步字段。

### 3.4 输入/输出规则与自动化

- **输入罐校验**：按锁定目标的罐位分配过滤（每个罐只接受分配到的化学品，空闲罐不接受任何化学品；最新实现与清理规则见 §13）。使用同一个谓词同时作为罐子的 `canInsert` 和 `validator`（沿用 1.3.1 的经验：只设 `canInsert` 时 `isValid()` 仍可能为 true）。`BasicChemicalTank.create` 的第二个参数（能否抽出）保持恒为 true，外部抽出与否交给侧配置/`setupIOConfig` 控制。
- **输入罐对外**：允许管道注入；默认不允许外部抽出（`inputTankCanOutput = false` / 侧配置 INPUT），内部结算用 `INTERNAL`。
- **输出罐**：内部写入、外部可抽出；`TileComponentEjector` 只绑定输出罐（`setOutputData` + 只弹出输出罐），绝不能把输入罐当作输出。
- **多个罐的侧配置**：`TileComponentConfig.setupIOConfig` 只接收单罐，9 个输入罐需要参考 1.3.1 的多输出罐做法，先 setup 首罐，再手动 `addSlotInfo` 把其余罐加入 INPUT 槽位信息；否则管道/弹出器看不到其余输入罐。
- **能力接口**：保持 `BasicChemicalTank` 的标准 capability，管道（Mekanism 物流、其他模组的化学管道）直接可用。首版不接 ME 样板自动化；如果后续要接，需要按 1.3.1 的经验走 compat tile + 公共 API/ME SPI，并额外评估 9 个化学输入在样板里的映射方式。
- **配方/配置变化**：缓存重建后输入罐校验谓词会变。罐里已经存在、但不再是叶子的化学品会保留（不会自动消失）；玩家可以换目标或使用机器自带的清空/取出手段（建议加一个"倾倒"按钮或允许在 GUI 取出，避免死料）。
- **黑名单**：加配置 `disabledTargets`（化学品 ID 列表，默认空），可禁止某些过强/过便宜的目标，不影响原版配方。

### 3.5 时间与能耗模型（建议）

术语：

- `ops_l`：最小批次在配方树第 l 层的灌注操作次数（王水：30/3/6/4/8）。
- `D`：层数（王水 D = 5）。
- `L`：内部并行通道数。单体机 `L = 1`；若以后做工厂线，`L = tier.processes()`（基础 3、终极 9、无限多元 18）。
- `K`：一次同时处理的方案份数（首版固定 1；以后可做自动多批）。
- `t`：每次灌注操作的基础 tick，默认 1（Mekanism 10.7.19 的化学灌注器 `CachedRecipe` 默认 `requiredTicks = 1`、`baselineMaxOperations = 1`，见字节码）。配置项保留。

计算：

```
层耗时     = ceil(K × ops_l / L) × t
作业时长 T = Σ_l 层耗时
作业总操作 = K × totalOps
```

- 速度升级沿用 `MekanismUtils.getTicks(this, T)` 的方式缩短时长。
- 能量建议按"总操作量"计费：`总能耗 = usage × K × totalOps × t`，运行期按 `能耗/t = ceil(总能耗 / 实际作业时长)` 抽取。这样**同一批王水不管用多少并行通道，总能耗基本一致**；速度升级提高功率、总能耗不变（向上取整会有少量误差）。只按 tick 扣固定 `usage` 也可以，但那会让高等级/快速度意外地更省电，建议按前者。
- 储能、能耗配置沿用现有机器风格：`usage` 单位 J，对外 FE = J × 4/10。

**王水一批（8 mB）的例子**（无速度升级、`t = 1`、`K = 1`）：

| 机器 | L | 耗时 | 8 mB 的吞吐 |
|---|---|---|---|
| 单体机 | 1 | 30+3+6+4+8 = **51 tick** | ≈0.157 mB/t |
| 基础工厂 | 3 | 10+1+2+2+3 = **18 tick** | ≈0.444 mB/t |
| 终极工厂 | 9 | 4+1+1+1+1 = **8 tick** | 1.0 mB/t |
| 无限多元工厂 | 18 | 2+1+1+1+1 = **6 tick** | ≈1.33 mB/t |

（工厂列仅用于评估是否值得做工厂线；首版不做。）

如果默认 `usage = 800 J/t`（每内部通道每 tick，仅作建议），单体机一批总能耗约 `800 × 51 = 40,800 J = 16,320 FE`；若做基础工厂按上面模型总能耗仍约 40,800 J，只是功率更高。

### 3.6 可选：多批并行（K > 1）

如果以后要做高吞吐，可以把 `K` 设为 `min(每种叶子库存/每批需求, 输出罐剩余空间/每批输出, maxCopies)`，作业时间和总操作都乘以 K。它不会改变单位产出的能耗，只减少层与层之间的空转，建议作为 v1.1 的可选配置，首版 K=1。

### 3.7 升级

- 单体机：SPEED、ENERGY、MUFFLING（与现有单机一致）。
- 若以后做工厂线：沿用 `ExtractingTier` 的等级链、`AttributeUpgradeable` / `AttributeUpgradeSupport`、MEKE/EME 的 STACK 与 CREATIVE 规则；内部 `L = tier.processes()`。注意现有 `ExtractingTier.SINGLE` 的方块 ID 固定为浸出室，新单体机需要像微缩托卡马克/仿星器那样单独注册，不能直接复用该枚举的 SINGLE 条目。

---

## 4. 配方展开内核（核心设计）

### 4.1 数据来源

- 服务器每次缓存重建时，通过 `RecipeManager#getAllRecipesFor(MekanismRecipeTypes.TYPE_CHEMICAL_INFUSING.get())` 取**全部**灌注配方。
- 使用 Mekanism API：
  - `ChemicalChemicalToChemicalRecipe#getLeftInput()/getRightInput()`，`ChemicalStackIngredient#amount()` / `getRepresentations()`（`getRepresentations()` 返回标签/化学品的具体候选，含对应量）；
  - `getOutputDefinition()`（或 `getOutputRaw()`）取输出。
- 只接受**正好一个具体化学品输出**的配方；输出量 ≤ 0 跳过。
- 输入候选为空（标签没有匹配、`hasNoMatchingInstances()`）的配方跳过并计数；不要把空标签当成"死配方"。
- 生成计划时不需要按配方 ID 或路径过滤（KubeJS、其他模组都一样处理）。
- 目标集合 = 所有被接受的灌注配方的输出化学品。

### 4.2 图与变体

- 节点：具体 `Chemical`（不是标签）。边：从"输出化学品"指向"输入侧的候选具体化学品"。
- 同一化学品可能有多个生产者配方（每个生成一个变体）；同一输入可能是标签（每个标签候选生成一个变体）。变体太多时按上限截断并记录日志。
- 目标、配方和标签候选的组合用一个确定性的 `planId` 标识（建议由排序后的配方 ID/候选化学品/叶子集合计算，便于界面与存档）。

### 4.3 展开算法（最小整数批）

对选定的目标，从 `demand = 1`（1 mB 目标）开始递归：

```
resolve(chem, demand):
    if chem 在停点列表 或 chem 没有生产者配方:
        leaves[chem] += demand
        return
    for each 生产者配方变体 r:          # 多个生产者 → 多个计划变体
        runs = demand / r.outputAmount
        nodes[r].runs += runs
        for each 输入侧 (left, right):
            for each 输入候选 c in side.representations:   # 标签 → 多个变体
                resolve(c, runs × side.amount)
```

注意：实际实现应把"同一化学品的生产者选择"作为变体维度统一处理；对叶子/中间体的需求按路径累加。更简单可靠的做法是**自底向上求单位计划**并合并同节点的操作数，避免同一中间体被两条路径重复计算。

**最小整数批**：

- 每个节点（某种化学品的某个生产配方）的操作数 `runs` 是有理数。取所有 `runs` 分母的最小公倍数 `scale`，把 `scale` 乘到目标上：
  - `batchOutput = scale`（因为目标从 1 mB 起算）；
  - 所有节点操作数 `runs × scale` 都是整数；
  - 叶子量 = `scale × 单位叶子量`，也一定是整数。
- **不能只看叶子量分母**：需要保证每个中间节点的操作数都是整数。反例（虚构配方）：
  - R1：1 B → 2 A；R2：2 X → 2 B。
  - 1 个 A 需要 0.5 次 R1、0.5 个 B、0.25 次 R2、0.5 个 X。
  - 叶子 X 的分母是 2，按叶子配平得到 2 个 A（1 次 R1），但 R2 仍需要 0.5 次 → 必须按节点操作数分母取 lcm = 4，得到 4 个 A、1 次 R2、2 个 X。
  - 这就是为什么算法要收集**所有节点 runs 的分母**，而不是只收集叶子。

**计划字段（建议结构）**：

```java
record AsyncPlan(
    String planId,                    // 确定性 ID，用于 UI/存档
    Chemical target,
    long batchOutput,                 // scale（mB）
    Map<Chemical, Long> leaves,       // 叶子原料 → 每批需求量
    List<AsyncStep> steps,            // recipeId、化学品、runs、level
    long totalOperations,             // Σ runs
    int depth,                        // 最大层数
    Map<Integer, Long> opsByLevel     // 层 → 操作数
)
```

王水对应的计划：`batchOutput = 8`，`leaves = {N:6, H:42, Cl:24, O:21, 水蒸气:4}`，`depth = 5`，`totalOperations = 51`，`opsByLevel = {1:30, 2:3, 3:6, 4:4, 5:8}`。

### 4.4 层号与深度

- 叶子层号 = 0。
- 某个节点（生产化学品 X 的配方）的层号 = 1 + 该配方所有被内部生产的输入化学品节点的最大层号。
- 一个中间体被多个父节点依赖时，只生成一个节点，并把各路径的需求/操作数合并；它的层号仍由它自己的输入决定，与父节点无关。`opsByLevel` 按节点累计（避免重复计算）。
- 目标节点层号即计划 `depth`（王水 5：氨/氯化氢 1 → 一氧化氮 2 → 二氧化氮 3 → 硝酸 4 → 王水 5）。

### 4.5 终止、异常与上限

- **循环**：递归栈里出现相同化学品 → 该变体无效，跳过并计数。
- **空标签/空候选**、输出量 ≤ 0、未注册化学品 → 跳过。
- **上限**（全部建议做成配置/常量并记录日志）：
  - 最大深度（默认 16）；
  - 单个计划最多节点数（默认 128）；
  - 叶子种类上限 = 输入罐数量 9（超出的计划不生成，或以后加罐）；
  - 最小批输出/总操作上限（防止 lcm 爆炸，默认 100,000 次操作）；
  - 每个目标最大变体数（默认 16）、最大目标数。
- **溢出**：有理数用 `BigInteger` 或带溢出检查的 long 运算；`lcm`/`scale` 超过安全值就跳过计划。
- **去重**：`planId` 相同或叶子+节点完全相同的变体去重；保留来源配方 ID 用于显示。
- **停点列表**：`stopChemicals` 中的化学品即使有灌注配方也当作叶子；默认空（完全展开）。停点会让同一目标产生不同叶子集合；建议按当前配置只生成一组计划。若以后要"有中间体就用中间体、没有就展开"，再引入自适应变体（不在首版）。
- **不完整配方**：`isIncomplete()` 的配方仍可能自定义处理（缺失标签），建议直接跳过，避免生成看似可用但永远缺料的方案。

### 4.6 缓存生命周期

- 新增 `AsyncPlanCache`（与现有 `ProcessingRecipeCache` 同风格）：
  - 服务器：`ServerStartedEvent` 与既有缓存同一时机重建；
  - 客户端：`RecipesUpdatedEvent` 重建（与 `ExtractingRecipeCache` 一起），JEI 和 GUI 使用；
  - KubeJS/数据包 `/reload` 后必须重建，确保新加的灌注配方、标签变化生效。
- 缓存是不可变快照；每次重建递增版本号，机器只持有目标/方案标识。正在运行的作业若方案失效，因原料尚未扣除，重置进度即可。
- 日志建议：`[mppl] chemical infusing graph: N recipes → M targets / P plans, skipped=...`（英文关键字便于 grep）。
- 目标数量随模组变化，测试/文档不要写死 17 或某几个目标。

---

## 5. GUI / JEI / 文案

### 5.1 主界面（概念）

```
┌──────────────────────────────────────────────┐
│ 化学品异步处理机           [目标: 王水 ×8]    │
│  输入罐 3×3（小 gauge）        ┌──┐           │
│  [N2] [H2] [Cl2]              │  │ 输出罐     │
│  [O2] [H2O] [ ]               │→ │ (大 gauge) │
│  [ ]  [ ]  [ ]                └──┘           │
│  能量槽 / 电量条      进度条 / 当前层        │
│  玩家物品栏（含升级/能量/容器槽）             │
└──────────────────────────────────────────────┘
```

- 9 个输入用 `GaugeInfo.SMALL` 的化学品 gauge（约 16×28）排 3×3；输出用标准 gauge（如 58 高）。每个 gauge 悬停显示化学品名称与"现有量 / 方案需要量"。
- 目标显示器：顶部一个 ghost gauge + 名称 + 当前方案 `×N`；点击打开目标选择面板。
- 进度条：按阶段（层）显示，或简单显示整作业百分比；要处理 Mek `GuiProgress` 只在 active 时绘制的问题（沿用现有 GUI 做法）。
- 目标选择面板：滚动列表（化学品图标 + 名称 + 叶子数/操作数/深度），点击选定；同一目标的变体可展开。首版可以不做搜索，目标多时再补。
- 悬停提示：读配方时显示"这条方案会用到哪些叶子、各多少、共多少次操作、几层"。这正好向玩家解释"为什么需要这些输入"。
- 运行中目标不建议在 GUI 中修改（或修改仅在下批生效）；避免玩家误以为立刻切换。

### 5.2 JEI

- 新增分类 `chemical_async_processing`，**配方列表来自 `AsyncPlanCache` 的计划**（不是 Minecraft `Recipe` 注册表），每个 Plan 作为一个 JEI recipe 对象：
  - 左侧：叶子输入 gauge（最多 9 个，显示每批用量）；
  - 中间：箭头/机器；
  - 右侧：目标输出 gauge（每批产量）；
  - 标题：`8× 王水`；tooltip 显示操作数、层数、变体来源。
- 产物/目标顺序按注册 ID/名称排序，保持稳定。
- 可选增强：第二个"处理链"页，把内部灌注树按层画出来（氨→一氧化氮→二氧化氮→硝酸→王水，旁支氯化氢）；首版可以只在 tooltip 里列链。
- 渲染按现有 `ExtractingRecipeCategory` 的踩坑经验：gauge 用 `ChemicalStackRenderer`（capacity 传配方里的量）、自定义贴图在 `draw` 里裸 `blit`、`GuiSlot` 用 `renderShifted` 并传真实鼠标坐标等。
- 催化剂：机器方块（若以后做工厂线，把所有等级加入）。

### 5.3 语言键

- `block.mekanism_processing_line_extension.<id>`
- `description...`
- `container...`
- `gui.mekanism_processing_line_extension.chemical_async.target` / `.select` / `.no_target` / `.running` / `.missing_inputs` / `.batch`
- 目标名/化学品名来自化学品自身的语言键，无需重复。
- 配置界面键：`mekanism_processing_line_extension.configuration.machines.chemicalAsync...` 等（按 §6 配置项同步生成）。

---

## 6. 配置与代码落点（建议）

### 6.1 配置项（建议默认值，待平衡）

| 配置 | 默认 | 单位/说明 |
|---|---|---|
| `machines.chemicalAsyncUsage` | 800 | J（每条内部通道每 tick 的基准能耗） |
| `machines.chemicalAsyncStorage` | 1,280,000 | J |
| `machines.chemicalAsyncTankCapacity` | 10,000 | mB（每个输入/输出罐） |
| `machines.chemicalAsyncTicksPerOperation` | 1 | tick/Mek 灌注操作（默认对齐 1 tick） |
| `machines.chemicalAsyncMaxDepth` | 16 | 展开深度上限 |
| `machines.chemicalAsyncMaxOpsPerBatch` | 100,000 | 单批总操作上限 |
| `machines.chemicalAsyncMaxInputChemicals` | 9 | 叶子种类上限（与罐数一致） |
| `machines.chemicalAsyncMaxCopies` | 1 | 多批并行上限（首版固定 1；后续可选，§3.6） |
| `general.chemicalAsyncStopChemicals` | （后续） | 遇此化学品停止展开，当作叶子；**首版不做**，默认完全展开 |
| `general.chemicalAsyncDisabledTargets` | （后续） | 禁止生产的目标化学品 ID；**首版不做** |
| `general.chemicalAsyncVariantLimit` | 16 | 每目标变体上限 |

- 首版不实现"自动目标、停点、禁用目标"三个配置；它们已确认后续再加/不做。
- 配置注释里要写清 J/FE 与 mB 单位（沿用现有配置单位的写法）。
- 配置改变后：能耗/储罐等运行期读取；停点/目标上限/标签解析相关改完需重建配方缓存或 `/reload`（在注释中说明）。
- 速度升级通过 `MekanismUtils.getTicks` 处理总作业时间，保持行为一致；速度升级带来的功率变化按 §3.5 的"总能耗不变"模型计算。

### 6.2 新增/修改文件

**新增**

| 路径 | 作用 |
|---|---|
| `com/mppl/recipe/async/AsyncPlan.java` | 不可变计划记录（目标、叶子、节点、层） |
| `com/mppl/recipe/async/ChemicalInfusingGraph.java` | 从 RecipeManager 构图、展开、配平、过滤 |
| `com/mppl/recipe/async/AsyncPlanCache.java` | 服务器/客户端缓存与重建入口 |
| `com/mppl/content/tile/TileEntityChemicalAsyncProcessor.java` | 单体机 tile：9 输入 + 1 输出 + 能量 + 进度 + 目标 |
| `com/mppl/inventory/ChemicalAsyncProcessorContainer.java` | 容器（玩家背包、能量/升级槽、同步目标） |
| `com/mppl/client/GuiChemicalAsyncProcessor.java` | 主 GUI + 目标选择面板 |
| `com/mppl/network/SetAsyncTargetPayload.java` | 选择目标/清除目标/（可选）变体切换 |
| `com/mppl/client/jei/AsyncRecipeCategory.java` | JEI 分类（动态计划） |
| `docs/chemical-asynchronous-processing-factory-design.md` | 本设计稿 |

**修改**

| 文件 | 改动 |
|---|---|
| `MPPLRegistration.java` | 注册方块/物品/tile/容器/界面、创造栏；新增 `MachineSeries` 时同步 |
| `MPPLConfig.java` | 新配置项与默认值 |
| `MPPLMod.java` | 容器界面注册、事件监听 |
| `MPPLClientEvents.java` / `MPPLCommonEvents.java` | 缓存重建、JEI 联动/自检入口、`RecipesUpdatedEvent` |
| `CEJeiPlugin.java` | 注册分类、配方、催化剂、点击区 |
| `MPPLLanguageProvider.java` + generated lang | 中英文键 |
| datagen：blockstate/item model/loot/recipe | 新方块资产与合成配方 |
| `README.md` | 功能、配置、流程、兼容性说明 |
| `MPPLApi`（如首版纳入） | `MachineSeries`/`MachineDescriptor`/主机/配方目录（可选） |

**不需要**：新增 `RecipeType`、`RecipeSerializer` 或配方 JSON 文件（首版）。这意味着 JEI 配方列表要由缓存动态生成，而不是由 datagen 生成。

### 6.3 合成配方（占位，待平衡）

建议科技位置在化学灌注器之后、不需要王水本身。示例（**仅占位**，具体材料待定）：

```
C A C        C = mekanism:ultimate_control_circuit
A M A        A = mekanism:alloy_ultimate（或用 elite）
C A C        M = mekanism:chemical_infuser
```

或围绕一个 `mekanism:ultimate_chemical_tank`。无论采用哪种，都需要能通过普通合成获得，不能用需要王水/灌注中间体的配方作为门槛。

### 6.4 公共 API / Mek-Energistics

- `com.mppl.api.v1` 当前没有 `CHEMICAL_ASYNC` 系列；如果首版机器要出现在 `MPPLApi.machines()`/配方目录中，需要新增 series/descriptor 与 host 实现。建议先不纳入，避免影响现有 API 语义与自检计数；等核心稳定后再加。
- 若以后接 ME SPI，按 1.3.1 的经验：optional 依赖、仅在 ME 存在时加载 compat tile、注册 block ID 在 mod 构造阶段；9 个化学输入没有物品槽，样板编码/供应映射需要单独设计，不能只套用现有四系列的 I/O 模板。

---

## 7. 分阶段实施与验收

### 7.1 阶段

> 已确认：首版只做阶段 1–4；阶段 5（工厂线）和 6（公共 API/ME）已搁置。阶段 0 已完成（2026-12-20）。

| 阶段 | 内容 | 产出/验收 |
|---|---|---|
| 0 | 设计确认（本稿） | 已完成（2026-12-20） |
| 1 | 图与计划内核 | `AsyncPlan`/`ChemicalInfusingGraph`/缓存；自检打印王水计划数据；不注册方块 |
| 2 | 单体机 tile + 配置 + NBT | 自检放置/选目标/灌料/运行/结算；输入输出能力与过滤 |
| 3 | GUI + 目标选择 + 网络包 | 客户端 probe 打开界面、选目标、截图；目标不可做时显示缺料 |
| 4 | JEI + 资产/模型/语言/合成 | JEI 页面显示动态计划；像素采样检查 gauge 填充；无崩报 |
| 5 | （已搁置）工厂线 | 17 级注册、模型/LED、升级/安装器、并行通道公式与自检 |
| 6 | （已搁置）公共 API / ME 兼容 | host/API/样板自动化；按 1.3.1 经验做双环境测试 |

### 7.2 自检证据（建议）

- `[selftest] infuser graph: recipes=N targets=N plans=N skipped=N`
- `[selftest] aqua plan: out=8 ops=51 depth=5 leaves={nitrogen=6,hydrogen=42,chlorine=24,oxygen=21,water_vapor=4}`
- `[selftest] async tank counts: inputs=9 outputs=1`
- `[selftest] async run: target=aqua_regia out=8 expected=8 ticks=51 produced=true`
- `[selftest] async input consume: hydrogen=42 chlorine=24 oxygen=21 nitrogen=6 water_vapor=4`
- `[selftest] async filter: unrelated chemical accepted=false; inputTank extractable externally=false; output ejectable=true`
- 客户端 probe：打开 GUI → 目标列表 → 选定王水 → 截图；JEI 打开 async 分类 → 截图。
- 可选模组环境：无 MekMM（单机仍注册）、无 MEKE/EME（无对应等级）、无 ME（无 compat 类加载错误）；有/无其他灌注配方模组时缓存数量变化但不崩。
- `/reload`/KubeJS 新增一条 `mekanism:chemical_infusing` 配方后计划列表更新。
- 游戏外单测（可选但推荐）：用假的配方集合验证循环、空标签、多生产者、最小批配平（4 A 反例）、溢出保护。

### 7.3 风险

| 风险 | 说明 | 应对 |
|---|---|---|
| 外部模组的复杂/循环灌注配方 | 可能生成巨大或无效计划 | 深度/节点/操作/变体上限；循环跳过；缓存日志 |
| lcm 溢出 | 极端比例导致批量和操作数爆炸 | `BigInteger` + 上限，超限跳过 |
| 目标/变体选择不符合预期 | 多个可行方案时消耗了玩家不想用的原料 | 显式目标；变体内只选可执行；GUI 显示实际方案；可禁用目标/停点 |
| 管道抽走输入 | 运行中原料被外部抽走导致失败 | 输入罐对外不可抽；结算时统一扣料；暂停可恢复 |
| 9 个罐的侧配置/弹出器漏罐 | 管道看不到或误弹输入 | 参考 1.3.1 多罐 `addSlotInfo` 做法，自检 9 个 INPUT/输出角色 |
| 与 Mekanism 11.x/高版本不兼容 | Recipe API/标签路径变化 | 只依赖公开 Recipe API；构建期用 `javap` 校验；可选依赖用反射/门控 |
| JEI 动态配方列表 | 不是 Minecraft Recipe，可能被 JEI 缓存/重载时序影响 | 在客户端 `RecipesUpdatedEvent` 重建；JEI `registerRecipes` 从缓存读取；不硬编码数量 |
| 平衡性 | 自动跳过中间体可能让其他模组的廉价灌注配方变强 | `disabledTargets` 黑名单、`stopChemicals`、能耗/时间配置；说明这是"自动化"而不是"无中生有" |

---

## 8. 待确认的决策（v0.1 记录）

> 本节是 v0.1 的待确认项，已被 2026-12-20 第二、三轮的确认覆盖；最终结论见 §9.1、§11。保留作历史记录。

请逐项确认或修改（括号内是建议默认）：

1. **命名/ID**：是否采用修正后的 `chemical_asynchronous_...`？单体机用 `chemical_asynchronous_processor` 还是直接沿用你给的 `chemical_asynchronous_processing_factory`？（建议先定 ID，避免后续改方块/配方/语言。）
2. **范围**：首版做单体机，工厂线（17 级）留到第二阶段；还是首版就要完整工厂系列？（建议前者。）
3. **目标选择**：显式选目标 + 变体自动（建议）；是否还要"自动模式"（只在唯一方案可做时自动开始，默认关闭）？
4. **展开策略**：默认完全展开到"没有任何灌注配方"的叶子（建议）；`stopChemicals`/`disabledTargets` 是否需要首版就有？是否希望以后支持"有中间体就优先用中间体"的自适应？
5. **输入数量**：9 个输入罐 + 1 个输出罐可以接受吗？是否需要更多（12/16）或更少（6）？
6. **数值**：`ticksPerOperation=1`、`usage=800 J/t`、`storage=1,280,000 J`、罐容量 10,000 mB 是否作为初始默认？（可后续调整。）
7. **首版边界**：KubeJS 自定义"一步配方"、Mek-Energistics 样板自动化、公共 API 登记是否都放到后续？（建议都后续。）

---

## 附录 A：从现有代码继承的注意事项

- 机器 ticker 必须走 Mekanism 静态 `TileEntityMekanism.tickServer(level, pos, state, tile)`（若以后接 ME，这条是硬要求；单体机也建议统一），不能只调自定义实例 `tickServer()`。
- `TileEntityConfigurableMachine` 构造期陷阱：`getInitialInventory/getInitialChemicalTanks` 在 `super()` 内调用；数组/字段不要用初始化器覆盖，tier 等放在 `presetVariables()` 或访问器兜底。
- `ejectorComponent` 必须自行创建并 `setOutputData`；否则 `onUpdateServer` 会 NPE。
- 输入罐过滤要同时设 `canInsert` 与 `validator`；`BasicChemicalTank.create` 的布尔参数顺序要按实际 jar 签名确认。
- 多个输入/输出罐的 `TileComponentConfig` 需要手动 `addSlotInfo`；`setupIOConfig` 只处理单罐。
- JEI 的 gauge 容量参数要用配方用量（否则满格显示成细线）；`GuiProgress` 只在 active 时画箭头；`addAnimatedRecipeArrow` 参数是 `(tickTime, x, y)`。
- 自检日志用 ASCII 关键字；测试前确认启动的是目标实例，并以 `Mod List`/`--gameDir` 为准。
- 修改 GUI/模型后要跑客户端 probe 截图；像素采样验证 gauge 是否真的填充。
- 构建使用 `mirror.init.gradle`，JDK 用 `java-runtime-delta`；仓库当前 HEAD 为 `03ca875`，本次设计不产生代码提交。

## 附录 B：验证用的原始数据（jar 内）

- MekanismElements 3.0.30：
  - `data/mekanismelements/recipe/chemical_infusing/aqua_regia.json`：`nitric_acid*1 + hydrogen_chloride*3 -> aqua_regia*1`
  - `nitric_acid`：`nitrogen_dioxide*3 + water_vapor*1 -> nitric_acid*2`
  - `nitrogen_dioxide`：`nitric_oxide*2 + oxygen*1 -> nitrogen_dioxide*2`
  - `nitric_oxide`：`ammonia*4 + oxygen*5 -> nitric_oxide*4`
  - `ammonia`：`tag c:nitrogen*1 + hydrogen*3 -> ammonia*2`
- Mekanism 10.7.19.85：
  - `chemical_infusing/hydrogen_chloride.json`：`hydrogen*1 + chlorine*1 -> hydrogen_chloride*1`
- 标签文件：`data/c/tags/mekanism/chemical/nitrogen.json`，包含 `mekanismelements:nitrogen`，以及可选（`required: false`）的 `evolvedmekanism:nitrogen`。

以上数据来自本仓库 `libs/` 下的 jar，实际整合包中会随版本/可选模组变化；本设计只依赖运行时 `RecipeManager` 的结果，不硬编码这些 ID。

---

## 9. 显式配方 vs 运行时展开（决策记录）

> 2026-12-20 第二轮提出对比，第三轮用户已选定**路线 B**。以下保留作决策记录；路线 A 的开发事项（§10）未采用。当前任务见 §11。

### 9.1 已确认的决策

| 项 | 结论 |
|---|---|
| 名称/ID | 正确拼写；单体机 `chemical_asynchronous_processing_factory`；中文名"化学品异步处理工厂" |
| 形态 | 只做单体机；不做 17 级工厂线；后续效仿 MekMM 做大型机器，先搁置 |
| 目标选择 | 不自动选目标；必须显式选定 |
| 展开策略 | 默认完全展开；`stopChemicals` / `disabledTargets` 配置后续再加 |
| 输入罐数量 | 9 个输入罐已确认（路线 B；当前完整展开最多 5 种，9 是预留） |
| 数值 | 占位：1 tick/等效灌注操作、`usage=800 J/t`、`storage=1,280,000 J`、罐容量 10,000 mB |
| 暂缓 | KubeJS 自定义一步配方、ME 样板自动化、公共 API 登记、大型机器 |
| 配方来源 | **已确认：路线 B（运行时展开）**（2026-12-20 第三轮）；路线 A 未采用 |

### 9.2 两条路线对比

| 维度 | 路线 A：显式多输入配方 JSON | 路线 B：运行时展开配方树（§1–§8） |
|---|---|---|
| 配方来源 | 每个目标写一条自己的配方（多化学品输入列表 → 输出） | 不写新配方；扫描全部 `mekanism:chemical_infusing` |
| 配方树/有理数配平 | 不需要；数值在写 JSON 时一次算好 | 需要构图、有理数运算、取操作数分母的 lcm、层号 |
| 标签/多生产者/循环/溢出 | 不需要处理（由配方作者保证；标签可由 `ChemicalStackIngredient` 支持） | 需要专门处理并设上限 |
| 新目标 | 增加/修改一条 JSON | 其他模组加了灌注配方就自动出现 |
| 上游配方变化 | 需要手动同步 JSON（王水当前就是稳定数据） | 自动跟随上游 |
| 输入罐数量 | 由所写配方中最多输入种数决定；完全展开王水 = 5 | 当前完整展开最多 5 种，首版为预留取 9 |
| 减少输入罐 | 可以；用中间体配方可降到 2–3，但玩家仍需自己造中间体 | 完全展开时最低也是 5；配停点可降但配置后续才做 |
| 平衡/可预测性 | 只开放你审过的配方，精确可控 | 所有模组的灌注配方都会变成可一步合成，需黑名单 |
| JEI | 新的普通 RecipeType 分类，天然按配方的输入/输出显示 | 需要从缓存动态生成"叶子→目标"页面 |
| KubeJS | 以后可基于新的 RecipeType 用 `event.custom` 写显式配方 | 自动识别 KubeJS 的 `chemical_infusing` 配方 |
| 代码复杂度/风险 | 低–中；无图内核 | 中–高；图内核 + 变体/上限 + 动态 JEI |
| 机器外壳（tile/罐/能量/GUI/资产/目标选择） | 共用 | 共用 |
| "异步"的含义 | 一台机器一次完成多输入到目标（直接配方） | 机器内部按层展开并并发执行配方树 |
| 适合 | 当前范围（只要王水、单机、不自动选目标、后续扩展都搁置） | 未来希望自动支持任意模组的灌注链 |

### 9.3 结论与推荐

> 第三轮已选路线 B；以下"推荐 A"是第二轮的成本比较，保留作记录，不再作为当前建议。

**（第二轮时）推荐路线 A。** 理由：

1. 当前只关心王水/少量目标、单机、不自动选目标、KubeJS/ME/API 全部搁置；路线 B 的"自动识别所有模组配方"优势在首版用不上。
2. 路线 A 省掉整个配方图内核（递归展开、最小整数批 lcm、循环/空标签/多生产者/变体、动态计划缓存、动态 JEI）；这些正是最容易出 bug、测试量最大的部分。
3. 王水的配方数值已经算好：5 种叶子原料 → 8 mB 王水，51 tick / 800 J/t（占位）。写一条 JSON 即可。
4. 以后若想要更多目标，路线 A 加 JSON 即可；若以后真的需要"任意灌注配方自动展开"，再升级为路线 B 也来得及（机器外壳可保留）。

**关于"写死 JSON"的形式**：建议做成**自定义 RecipeType + JSON**，而不是在 Java 里写死一个 Map：

- 仍然走 RecipeManager：`/reload`/数据包生效、可用标签、以后可被 KubeJS 的 `event.custom` 使用；
- JEI 分类可以直接基于该 RecipeType；
- 比 Java 静态表多出的代码很少（一个 Serializer/Codec + 注册），和现有两个自定义配方类型（leaching / processing）风格一致。
- 如果只求最低开发成本，Java 静态表确实更省，但会失去数据包/配方体系和后续扩展性，不建议。

### 9.4 输入罐能降到几个

路线 A 下，输入罐数 = 所写配方中**不同化学品输入的最大数量**（不是固定值）。王水可以写成不同输入集合：

| 写进配方的输入 | 输入罐数 | 玩家仍需自己生产什么 |
|---|---|---|
| 氮 + 氢 + 氯 + 氧 + 水蒸气（完全展开） | **5** | 只需准备这 5 种基础化学品 |
| 硝酸 + 氢 + 氯（把氯化氢/最终步骤合并） | 3 | 硝酸链（氨→一氧化氮→二氧化氮→硝酸），氢/氯直供 |
| 硝酸 + 氯化氢（只跳过最后一步） | 2 | 硝酸链 + 氯化氢链，仍要做大部分中间步骤 |

- 想要"从基础原料一步到王水"，**最少 5 个输入罐**；这是王水完全展开的 5 种叶子决定的，不是动态/写死路线决定的。
- 若愿意把硝酸等中间产物作为输入，可以降到 3 或 2 个罐；但那样玩家为了得到这些中间产物仍要搭原有的灌注链，与"减少繁琐"的目标相冲突。
- 如果路线 A 只写王水这一条完全展开配方：建议 **5 输入 + 1 输出**，GUI 也更简洁。如果考虑以后加其他需要超过 5 种原料的配方，保留 9 个输入罐更省事（代价只是多 4 个空 gauge/罐）。
- 若最终选路线 B：沿用已确认的 9 个输入罐（当前最大叶子数 5，9 是预留）。

### 9.5 路线 A 的示例配方（占位）

```json
{
  "type": "mekanism_processing_line_extension:chemical_asynchronous_processing",
  "chemical_inputs": [
    { "chemical": "mekanismelements:nitrogen", "amount": 6 },
    { "chemical": "mekanism:hydrogen", "amount": 42 },
    { "chemical": "mekanism:chlorine", "amount": 24 },
    { "chemical": "mekanism:oxygen", "amount": 21 },
    { "chemical": "mekanism:water_vapor", "amount": 4 }
  ],
  "output": { "id": "mekanismelements:aqua_regia", "amount": 8 },
  "processing_ticks": 51
}
```

- 类型名、字段名（`chemical_inputs` / `processing_ticks`）为建议，实现前可定稿。
- 配方值来自 §2 的精确展开：8 mB 王水 / 51 次等效灌注操作。
- 机器只读取这种配方；不递归、不自动识别 `chemical_infusing`。
- 如果以后要支持其他目标：再追加 JSON（输入集合和数值单独确认）。同一目标也可以有多个配方（如完全展开 / 中间体版本）；首版建议每个目标只写一条，玩家直接选择配方条目（目标）。
- 时间：路线 A 用配方自己的 `processing_ticks`（占位 51）；`usage/storage/tank` 仍用配置。速度升级用 `MekanismUtils.getTicks`。

### 9.6 第三轮结论（当前生效）

- **选定路线 B（运行时展开）**。理由：保留"自动识别全部已加载的 `chemical_infusing` 配方"的差异化，不因节省首版开发量而退化成又一台固定多输入配方机器。
- 接受更高的开发成本与风险；用深度/节点/操作/变体上限、缓存重建和自动化测试控制。
- 首版仍为：单体机、9 输入罐、显式选目标、默认完全展开；KubeJS 一步配方、ME、公共 API、大型机器继续搁置。
- 路线 B 的最终开发事项见 §11。

---

## 10. 路线 A 开发事项（未采用，仅作对比记录）

> 路线 A 在 2026-12-20 第三轮被否定；以下内容**不作为当前任务**。当前任务见 §11。机器外壳的通用注意事项见 §6.2、附录 A。

### 10.1 必做

| # | 事项 | 产出 |
|---|---|---|
| A1 | 新 RecipeType / Serializer / Codec / StreamCodec：多化学品输入列表 + 输出 + `processing_ticks`；注册 | 可加载 JSON 配方；JEI 能拿到配方 |
| A2 | 王水配方 JSON（占位数据见 §9.5），通过手写资源或 datagen 生成 | `mekanismelements:aqua_regia` 配方加载成功 |
| A3 | 方块/物品/tile/container：单体机 `chemical_asynchronous_processing_factory`；不依赖 MekMM；输入罐（建议 5/或保留 9）+ 1 输出罐 + 能量；无物品输入输出（保留能量/升级槽） | 可放置/打开/存读档 |
| A4 | tile 逻辑：按选定配方匹配多罐输入；校验输出空间；按 `processing_ticks` 推进；结算扣料/出料；输入过滤；侧配置与 ejector 只绑输出；NBT 保存所选配方与进度 | 自检可跑通一批 8 mB 王水 |
| A5 | 目标/配方选择 GUI + 网络包：玩家显式选择，不自动选；配方列表显示输入摘要/产出/耗时 | 可切换目标，无目标时待机 |
| A6 | JEI 分类（新 RecipeType，输入 gauge → 输出 gauge；显示处理 tick）；催化剂 | JEI 页面正常 |
| A7 | 资产：blockstate/模型/物品模型/loot/合成配方/中英文语言/配置项（usage、storage、罐容量）与配置界面翻译 | 资源完整、无缺失日志 |
| A8 | 自检：配方加载、罐数、5 种输入消耗、51 tick 出 8 王水、无目标待机、输入过滤、侧配置/ejector、GUI/JEI probe 截图；无 MekMM/无 ME 环境；`/reload` 后配方仍在 | 一行行 ASCII 证据 |

### 10.2 明确不做（已确认搁置）

- 17 级工厂线 / 大型机器（后续另开）。
- 自动选择目标。
- 运行时配方树展开、动态目标发现、`stopChemicals`/`disabledTargets` 配置（配置后续再加；路线 A 下需要用"多写一条配方"替代停点）。
- KubeJS 自定义一步配方（路线 A 的 RecipeType 以后可扩展）。
- Mek-Energistics 样板自动化、公共 API 登记。
- 物品输入/输出自动化；额外化学品容器槽（可后续加）。

### 10.3 风险/注意

- 路线 A 的配方值手工维护：MekanismElements / Mekanism 改配方后，需要同步更新我们的 JSON；建议在 README/注释中标注来源版本。
- 输入罐数若选 5，今后加入需要 >5 种输入的配方会被拒绝（或需要改机器）；若选 9 则留更多余量。
- 机器无物品槽，自动化依靠化学品管道；输入罐对外只进不出，输出罐可弹出。
- 其余通用陷阱（ticker 静态调用、构造期字段、ejector 必须创建、BasicChemicalTank 参数顺序、JEI gauge capacity 等）沿用附录 A。

### 10.4 当时的确认项（已失效）

路线 B 已在第三轮选定；以下仅作历史记录：

1. 当时的路线选择：A / B（已选 B）。
2. 若选 A：输入罐 5 / 9（不再适用；路线 B 使用 9）。
3. 若选 A：自定义 RecipeType + JSON / Java 静态表（不再适用）。

---

## 11. 路线 B 最终开发事项（v0.3，当前生效）

> 本清单取代 §10 的路线 A 清单；§1–§8 的详细设计仍然有效。第三轮已确认路线 B；**先不急着开工**，等用户明确说开始后再写代码。

### 11.1 首版范围（冻结）

| 项 | 首版 |
|---|---|
| 机器 | 单体机 `chemical_asynchronous_processing_factory`；无工厂线/无大型机器 |
| 输入/输出 | 9 个化学品输入罐 + 1 个化学品输出罐 + 能量；无物品输入/输出；保留能量/升级槽 |
| 配方 | 运行时扫描全部 `mekanism:chemical_infusing`；递归展开成最小整数批计划；不写新配方 JSON |
| 展开 | 默认完全展开；首版不做 `stopChemicals` / `disabledTargets` 配置 |
| 目标 | 玩家显式选择；不自动选目标 |
| 数值 | 占位：1 tick/操作、usage 800 J/t、storage 1,280,000 J、罐容量 10,000 mB、单体 1 通道、K=1 |
| 暂缓 | 工厂线、大型机器、KubeJS 自定义一步配方、ME 样板自动化、公共 API 登记、多批并行 |

### 11.2 开发任务（按依赖顺序）

**B1. 计划内核（先做，无方块依赖）**
- `AsyncPlan`、`ChemicalInfusingGraph`、`AsyncPlanCache`。
- 数据源：`RecipeManager#getAllRecipesFor(MekanismRecipeTypes.TYPE_CHEMICAL_INFUSING.get())`；`ChemicalStackIngredient.getRepresentations()` / `amount()`、`getOutputDefinition()`。
- 精确有理数展开 + 按所有节点操作数分母取 lcm；循环、空标签、多生产者、变体去重；深度/节点/操作/变体/叶子种类上限（9）。
- 客户端/服务器重建入口（`RecipesUpdatedEvent` / `ServerStartedEvent`；补齐 `/reload` 触发点）。
- 自检黄金数据：王水 plan `out=8 ops=51 depth=5 leaves={nitrogen=6,hydrogen=42,chlorine=24,oxygen=21,water_vapor=4}`。
- 不注册方块、配方类型或资源。

**B2. 机器基础**
- 注册单体机方块/物品/tile/container：`chemical_asynchronous_processing_factory`；不依赖 MekMM。
- 9 个输入罐 + 1 个输出罐 + 能量；输入罐按"Plan 缓存中出现过的叶子"过滤（`canInsert` 与 `validator` 同一谓词）；输入对外不可抽；输出只由内部写入、可弹出；`TileComponentConfig` 手动把 9 个输入罐加入 INPUT 侧信息，ejector 只绑输出。
- 进度/目标/NBT；静态 ticker 走 `TileEntityMekanism.tickServer`；构造器里创建 ejector。
- 无目标/无可用方案/缺料/输出放不下时的行为与 GUI 状态。

**B3. 目标选择与执行**
- 显式目标选择网络包与 tile 同步字段；目标 ID 持久化；读档/缓存重建后校验。
- 运行方式：锁定目标/变体/进度；每 tick 能量；结束结算（按 §3.5：速度升级走 `MekanismUtils.getTicks`，总能耗按操作量，首版 L=1、K=1）。
- 首版不做多批 K>1；保持 K=1。

**B4. GUI / JEI**
- 主 GUI：9 输入 gauge（3×3 小 gauge）+ 输出 gauge + 能量/进度 + 目标显示；目标选择面板（不自动）。
- JEI 分类：从 `AsyncPlanCache` 的动态计划生成页面；叶子→目标、操作数/层数/变体信息；催化剂为机器。
- 渲染沿用现有 JEI 经验（capacity、`draw` 里 blit、`GuiSlot` 鼠标坐标等）。

**B5. 资源与配置**
- blockstate（facing×active×fluid_logged）、模型/物品模型、loot、合成配方（占位）、中英文语言、配置界面翻译、README/version。
- 配置：usage、storage、tankCapacity、ticksPerOperation、maxDepth、maxOpsPerBatch、maxInputChemicals(9)、variantLimit；首版不加 stop/disabled/autoTarget 配置。

**B6. 验证**
- 服务端 selftest：图/计划、9 罐、王水放置→选目标→灌 5 种料→51 tick→出 8 王水、消耗精确、无目标待机、过滤/侧配置/ejector、读档恢复、`/reload` 新增/移除配方。
- 客户端 probe：目标列表 + 选定王水 + 截图；JEI 页面截图；像素采样 gauge 填充。
- 环境：有/无 MekMM、有/无 ME（无 compat 类加载错误）、可选模组组合；不崩。
- 只有以上通过后再更新 state/skill/PPT（如需要）。

### 11.3 验收证据（建议日志）

```text
[selftest] infuser graph: recipes=N targets=N plans=N skipped=N
[selftest] aqua plan: out=8 ops=51 depth=5 leaves={nitrogen=6,hydrogen=42,chlorine=24,oxygen=21,water_vapor=4}
[selftest] async tank counts: inputs=9 outputs=1
[selftest] async run: target=aqua_regia out=8 expected=8 ticks=51 produced=true
[selftest] async input consume: nitrogen=6 hydrogen=42 chlorine=24 oxygen=21 water_vapor=4
[selftest] async filter: unrelated=false inputExtract=false outputEject=true
```

### 11.4 已知风险（路线 B）

- 外部配方图复杂/循环/空标签/多生产者 → 上限 + 跳过 + 日志；自检含边界测试。
- 标签解析/客户端缓存与服务器一致性；目标列表来自客户端缓存，服务器校验。
- 目标/变体选择可能消耗玩家不想用的原料 → 显式目标、变体界面可见、首版无自动目标。
- 首版不做停点/黑名单；完全展开可能让其他模组的廉价灌注配方变强；后续再加配置。
- 9 罐上限使超过 9 种叶子的计划被跳过；当前最大 5 种。

### 11.5 开工前状态

- 已确认：路线 B、名称/ID、单体机、9 输入、无自动目标、默认完全展开、占位数值、暂缓项。
- 不需要再确认设计；只等用户明确说"开始"。

---

## 12. 实施记录（2026-12-20，路线 B，已完成）

### 12.1 已实现的代码与资源

- **计划内核**：`com.mppl.recipe.async` 下的 `Rational`、`AsyncPlan`、`AsyncStep`、`ChemicalInfusingGraph`、`AsyncPlanCache`、`AsyncProcessingConstants`。扫描 `MekanismRecipeTypes.TYPE_CHEMICAL_INFUSING`，按所有节点操作数分母取 lcm 精确配平，支持多生产者/标签候选/循环跳过/上限截断/去重。
- **机器**：`TileEntityChemicalAsyncProcessor`、`ChemicalAsyncProcessorContainer`、`chemical_asynchronous_processing_factory` 方块/物品/tile/容器；9 输入罐 + 1 输出罐 + 能量槽；输入按锁定目标的罐位分配过滤（每罐一种化学品，空闲罐不收料；目标有效时清掉错位旧内容）；输入侧配置为不可外部抽出，输出写入内部、ejector 只绑定输出；实现 `IHasDumpButton`。
- **目标与运行**：显式目标选择（`AsyncTargetScreen` + `SetAsyncTargetPayload`，无目标待机，无自动目标）；`MPPLClientEvents`/`MPPLCommonEvents` 增加计划重建与 `/reload` 后的下一 tick 重建（`AddReloadListenerEvent` 标志）。
- **GUI/JEI**：`GuiChemicalAsyncProcessor`（5+4 输入 gauge、输出 gauge、能量、进度、目标按钮、Dump；输入 gauge 悬停显示「输入: X」/「空闲（不接受化学品）」）；`AsyncRecipeCategory`（动态方案页）；`MekGaugeOverlay` 支持 SMALL 尺寸；`InvtweaksCompat` 纳入新 GUI；客户端自检新增 probe 12=机器 GUI、13=JEI、14=目标选择界面。
- **资源**：`chamber_c_async` 模型、`machine_front_async` 3×3 化学端口贴图、blockstate/物品模型/战利品/合成配方/中英文语言/配置翻译（`runData` 生成）。
- **配置**：`chemicalAsyncUsage=800`、`chemicalAsyncStorage=1280000`、`chemicalAsyncTankCapacity=10000`、`chemicalAsyncTicksPerOperation=1`、`chemicalAsyncMaxDepth=16`、`chemicalAsyncMaxOpsPerBatch=100000`、`chemicalAsyncMaxInputChemicals=9`、`chemicalAsyncVariantLimit=16`、`chemicalAsyncMaxNodesPerPlan=128`。
- **未实现**（按确认范围）：工厂线/大型机器、`stopChemicals`/`disabledTargets`、多批并行、KubeJS 自定义一步配方、ME 样板/公共 API。

### 12.2 最终实机验证（两个环境）

最终 jar：`build/libs/mekanism_processing_line_extension-1.0.2-fix.jar`（1,962,484 B，2026-12-20 17:55）。

**环境 A：`1.21.1-NeoForge_21.1.268`（49 mods，含 MekMM/MEKE，无 EM/EME/ME）**

- `[selftest] async graph: recipes=17 targets=17 plans=17 leafChemicals=16 skipped=0`
- `[selftest] aqua plan PASS out=8 ops=51 depth=5`
- `[selftest] async tanks inputs=9 outputs=1 capacity=10000`
- `[selftest] async filter leafAllowed=true antimatterAllowed=false`（§13 前的旧验证行；按罐位分配的最新验证见 §13.3）
- `[selftest] async result target=mekanismelements:aqua_regia output=8 mekanismelements:aqua_regia expectedOut=8 leavesConsumed=true leftover=[] PASS=true`
- 客户端 probe 0–14 全部打开/关闭，包括 12=机器 GUI、13=JEI（17 条方案）、14=目标选择界面；无新增崩溃报告。
- 末次自检用时约 107 s。

**环境 B：`WSQbeta`（301 mods，含 EM/MEKE/EME/ME 等）**

- `[selftest] async graph: recipes=18 targets=18 plans=29 leafChemicals=18 skipped=0`
- `[selftest] aqua plan PASS out=8 ops=51 depth=5`
- `[selftest] async result target=mekanismelements:aqua_regia output=8 mekanismelements:aqua_regia expectedOut=8 leavesConsumed=true leftover=[] PASS=true`
- `[selftest] jei recipes for mekanism_processing_line_extension:chemical_async = 29`
- 客户端 probe 0–14 打开/关闭（机器 GUI/JEI/目标选择界面均正常）；无新增崩溃报告。
- 末次自检用时约 132 s。

**截图证据**（工作区 `shots/`）：`async-gui.png`（机器 GUI）、`async-jei.png`（JEI 页）、`async-target.png`（目标选择界面）。

### 12.3 说明与遗留

- 客户端 probe 直接 `new` 容器打开 GUI，没有经过服务端 `openMenu` 的初始同步，因此 probe 12 的截图在验证渲染时把客户端副本的 target 填成王水，并按目标分配的罐位填入对应化学品（只影响客户端自检）。正式游玩时，化学品罐内容由 `TileEntityMekanism` 基类的自动容器追踪同步，目标由 `SyncableChemicalStack` 追踪。
- 目标选择界面的「点击某行 → 发包 → 服务端 setTarget → openGui 重开机器界面」链路未做自动化模拟点击；它的三段（屏幕渲染、`setTarget` 的服务器校验、`openGui`）分别由 probe 14、selftest 的 `seedAsyncMachine` 与 Mek 原生 openGui 路径覆盖。建议手测一次完整点击。
- `/reload` 后计划缓存的重建路径已接入 `AddReloadListenerEvent` 标志，未在自动冒烟中单独执行 `/reload` 命令。
- 版本号未 bump（仍 `1.0.2-fix`）；初始实现已本地提交 `db789e3`，未推送。测试用的临时世界已删除，用户存档未动。输入罐分配追加修正见 §13。

---

## 13. 追加修正：输入罐按锁定目标分配（2026-12-20）

### 13.1 触发

用户实测截图：目标为「无」时 9 个输入罐都被氢（hydrogen）灌满，导致其他原料进不来；要求锁定目标配方后给每个储罐分配对应化学品，空闲储罐不接受任何化学品。

### 13.2 实现

- `AsyncPlanCache.assignedInputChemicals(Chemical target, int capacity)`：按方案顺序把目标各变体的叶子原料去重后逐个分配给罐位（一个化学品独占一个罐；同一化学品的多个变体共用同一个罐）；容量不够时跳过引入新叶子的后续变体。
- `TileEntityChemicalAsyncProcessor`：
  - 输入罐 `canInsert` 与 `validator` 改为按罐位判断 `isAssignedInput(index, chemical)`，未分配/空闲罐 `isValid` 与插入均为 false；
  - 新增 `getAssignedInput(index)` / `getAssignedInputCount()`（按当前目标、当前缓存实时计算，无需额外同步分配表）；
  - `available()` / `consumeInputs()` 只使用该化学品对应的那个输入罐，不再把其他罐里的同类化学品算作可用；
  - `pruneMismatchedInputs()` 在选目标（`setTarget`）时和服务器 tick（目标有效时）清掉与当前分配不符的旧内容；
  - 目标为空时不清空已有内容（输入罐仍全部锁死、不接受新化学品）；玩家可用 Dump 清掉后再选目标。
- GUI：输入 gauge 的 tooltip 动态显示「输入: X」或「空闲（不接受化学品）」；目标文字与罐位分配都随同步后的目标更新。
- 自检：客户端 probe 12 按 `getAssignedInput` 填充；服务端 selftest 增加「分配数/空闲数/错罐拒绝/空闲罐拒绝」检查，并模拟「9 罐全氢 → 锁定目标」的清理（应只保留氢对应的 1 个罐）。

### 13.3 验证（新 jar 1,965,711 B，2026-12-20 18:25）

- 环境 A（49 mods）：
  - `[selftest] async assignment assigned=5 idle=4 leafAllowed=true wrongTankRejected=true idleRejected=true antimatterAllowed=false`
  - `[selftest] async assignment map [0=mekanism:chlorine 1=mekanism:hydrogen 2=mekanism:oxygen 3=mekanism:water_vapor 4=mekanismelements:nitrogen]`
  - `[selftest] async assignment prune allHydrogenTanks=9 hydrogenTanksAfter=1 hydrogenTankIndex=1 nonEmptyAfter=1 PASS=true`
  - `async result ... PASS=true`；probe 0–14 正常；无新增崩报。
- 环境 B（WSQbeta，301 mods）：
  - `[selftest] async assignment assigned=6 idle=3 leafAllowed=true wrongTankRejected=true idleRejected=true antimatterAllowed=false`
  - `[selftest] async assignment map [0=evolvedmekanism:nitrogen 1=mekanism:chlorine 2=mekanism:hydrogen 3=mekanism:oxygen 4=mekanism:water_vapor 5=mekanismelements:nitrogen]`
  - `[selftest] async assignment prune allHydrogenTanks=9 hydrogenTanksAfter=1 hydrogenTankIndex=2 nonEmptyAfter=1 PASS=true`
  - `async result ... PASS=true`；JEI 29 条；probe 0–14 正常；无新增崩报。
- 新截图 `shots/async-gui.png`：王水目标下 5 个输入罐按分配填充、4 个空闲罐为空（此前误显示为 9 个罐全部可填）。

### 13.4 使用说明

- 未选目标时 9 个输入罐全部锁死；先通过「目标」按钮选择目标，再按罐位说明（悬停 tooltip）投料。
- 目标有效时，旧存档/切换目标后不符合罐位分配的旧内容会在 tick 或选择目标时自动清掉；当前目标为「无」且罐里已有内容时不会自动清空，可用 Dump 或先选择目标。
- 同一目标存在多个方案变体时，罐位按变体叶子去重分配；超过 9 种的后续变体不会被机器采用（当前环境的王水变体只多用 1 个氮源罐，仍可全部覆盖）。
- 本轮修改另行本地提交，未推送；版本仍 `1.0.2-fix`。

---

## 14. 真异步处理改版草案（v0.5，未开工，待确认）

> 2026-12-20 第四轮：用户指出当前实现虽然运行时展开配方，但执行仍是“叶子原料汇聚 + 单一进度”，实际产出与写死 JSON 的路线 A 类似；要求真正异步处理：中间体实际进入储罐、内部有多个虚拟灌注机进程执行配方、停点改作变体配方、GUI 箭头重做或删除。两种氮占罐先列为待办。
>
> **本节只是方案，尚未改任何代码。** 当前可运行实现仍是 §12/§13；§3.2、§3.5、§4.3 的叶子汇聚与单进度模型是 v0.4 的实现，改版后以本节为准。

### 14.1 改版目标与边界

**目标**

- 选定目标/变体后，机器内部按 `chemical_infusing` 节点真正分步执行：每个节点只做自己的配方操作，上游产物（中间体）写入专属内部储罐，下游节点从输入罐/中间体罐取料。
- 内部有多个**虚拟灌注机进程**，节点之间并行推进，不再是一个“整批操作数求和后的单进度条”。
- 每批仍使用精确有理数计算出的最小整数批；输出的整批数量不变（例如王水 8 mB）。
- 中间体有实际存量、实际消耗和输出空间限制；能量/速度升级仍生效。
- 停点不再通过配置文件指定；不同停点集合形成不同的变体方案（见 §14.5）。
- 保留 v0.4 的运行时扫描全部 `chemical_infusing` 配方、自动发现目标/变体和 JEI 联动；改版改变的是**执行模型**，不改“运行时识别其他模组配方”这一点。

**边界**

- 仍只做单体机；不做工厂线/大型机器、ME 样板/公共 API、KubeJS 自定义一步配方。
- 首版仍然是一批完成后才能再次开始下一批；不把“多批并行”作为必需项（多个虚拟进程是同一批内的并行，见 §14.3 的确认项）。
- 两种氮（以及一般的多标签/多生产者变体）同时占输入罐的问题，按用户要求**列为待办**（§14.9），本节只提出它与新变体选择的交互，不先定方案。

### 14.2 计划图需要从“叶子 + 步骤”扩展为“可执行节点图”

v0.4 的 `AsyncPlan` 只有叶子总量、每层配方 ID/输出/操作数和层号；它没有保存每个节点的两个输入分别选用了哪个具体化学品、每次操作消耗/产出多少，因此无法直接拿来逐节点执行。

建议扩展为：

```java
record AsyncProcessNode(
    String nodeId,                 // 计划内稳定 ID（输入输出/配方/层号）
    ResourceLocation recipeId,
    Chemical leftChemical, long leftAmount,     // 每次操作
    Chemical rightChemical, long rightAmount,   // 每次操作
    Chemical output, long outputAmount,         // 每次操作
    long operations,                            // 本批需要执行的操作次数
    int level,
    Set<String> dependencies                    // 依赖的上游节点（用于展示/排序，运行期还看实际库存）
)
```

- 节点输入必须是**已经解析好的具体化学品**（标签候选、多个生产者选哪一个都已固定在变体里）；输出是单一化学品。
- 同一个化学品可能在计划中出现多个生产者节点；这时它们共享同一个中间体罐，输出空间需要运行期预留（见 §14.3）。
- 操作数由现有 lcm 配平算法产生；`batchOutput`、最少原料量、最小批语义不变。
- `planId` 需要包含节点输入候选和停点集合；旧 `planId` 会变化，读档只按“目标 + 变体 ID + 已保存运行状态”校验，不兼容旧计划时按 §14.7 处理。
- 层号只用于展示和调度优先级，不再作为“整层必须同时结束”的屏障。

### 14.3 虚拟灌注机进程模型（已确认：K=4 个通用并行进程）

- 已确认采用 **K=4 个通用虚拟灌注机进程**。本实现固定为 4；`chemicalAsyncProcessCount` 配置项暂未加入。每个进程同一时刻只执行一个节点的**一次操作**。
- 多个进程可以同时执行同一节点的不同操作（例如 24 次氯化氢操作可以由多个进程并行），也可以执行不同节点的操作；节点剩余操作数是共享预算，操作一旦开始就扣除预算。
- 每个进程状态：空闲 / 等原料 / 等输出空间 / 运行中（记录节点、本次操作进度、计划输入输出）。低能量时暂停。
- 备选方案（未采用）：每个配方节点固定一个进程。

**作业生命周期（已确认整批启动）**

1. **锁定**：玩家显式选择目标 + 变体（§14.5）；锁定后不能再换目标/变体，直到这批结束或 Dump。
2. **启动条件（已确认）**：叶子输入罐中本批所需的全部原料齐全，输出罐能容纳整批 `batchOutput`，中间体罐为空且容量足够；不满足则待机。必须凑齐整批再启动，避免中途缺料留下半批中间体；不做“边进料边开始”。
3. **领取操作**：空闲进程从剩余操作数 > 0 的节点中选择可执行操作：本次输入在输入罐/中间体罐中实际存在；本次输出在目标罐/中间体罐有足够空间（必要时预留）。优先选择下游节点（高 level）以尽快消耗中间体；同层按节点 ID 稳定排序。
4. **执行**：操作开始时**扣除**本次所需的输入原料（叶子或中间体），并扣减该节点剩余操作数；同时**预留**输出空间。进程按 `chemicalAsyncTicksPerOperation` 推进本次操作；只有运行中的进程消耗能量。
5. **完成**：把本次操作产物写入输出罐或对应中间体罐（使用预留空间），释放预留；进程继续领取下一次操作。
6. **整批完成**：所有节点剩余操作数为 0、所有进程空闲、所有预留为 0、中间体罐为空，且输出罐比启动时多出 `batchOutput`。此时解锁，可自动开始下一批（若原料/空间仍满足）。

**能量/速度（已确认）**

- `chemicalAsyncUsage` 改为“**每个活跃虚拟进程每 tick**”的能量；若 N 个进程正在运行，则每 tick 消耗 N × `energyContainer.getEnergyPerTick()`（`getEnergyPerTick` 已包含现有机器速度/能量升级修正）。等待原料/空间的进程不耗能。
- 速度升级应让每个进程的操作推进更快（必要时用 Mekanism 的 `getTicksD`/`getOperationsPerTick` 允许一 tick 完成多次操作，避免 `ticksPerOperation=1` 时速度升级无效）；能量升级沿用 `MachineEnergyContainer` 的既有逻辑。
- 能量不足时暂停所有运行中的进程；进度和已消耗的输入保留（所以需要持久化运行状态，见 §14.7）。
- 以 `t=1`、无升级为例，活跃进程的总运行 tick 仍等于总操作数（51），所以整批总能量与旧模型近似一致；并行主要提高峰值功率和缩短墙钟时间。
- 输入在操作开始扣除是异步并发的常规语义；如果坚持“整批结算时一次性扣除”，就必须延后实际消耗，和真正异步/中间体库存语义冲突，需要另行确认。

### 14.4 中间体储罐

王水完整展开的中间体是 **5 种**：氨、一氧化氮、二氧化氮、硝酸、氯化氢。v0.4 的 9 个输入罐在本环境只用 5 个，剩 4 个；**4 个空闲输入罐不足以缓存王水的 5 种中间体**。因此 v0.5 扩为 10 个输入罐并新增 5 个内部中间体罐。

建议：

- **已确认：10 个输入罐 + 5 个内部中间体罐**（固定数量；保留一个输出罐）。中间体罐容量沿用 `chemicalAsyncTankCapacity=10000`。
- 中间体罐**仅内部使用**：不作为管道/外部化学品能力暴露，玩家不能直接往里灌/抽；只由虚拟进程读写，GUI 展示。
- 输入罐与中间体罐都按**所选停点变体**分配：叶子集合 = 该变体内所有生产者/标签子方案的叶子并集；中间体集合 = 该变体的中间体并集。一个化学品一个罐，空闲罐不接受任何化学品；超过罐数的变体跳过并日志，不悄悄截断。
- 两种氮在“完整展开”和“停在 HCl”等仍生产氨的变体里仍会占两个输入罐（两氮待办）；但按所选变体分配后，王水单变体最多 6 个叶子，10 个输入罐足够（按目标级并集才会到 10/11 个）。
- 中间体罐容量要能容纳单次操作的最大产出；运行期用输出预留防止多个进程写同一个罐时溢出。若容量小于一次操作产出，该变体应被排除。
- 中间体罐不接外部管道/能力，NBT 随 tile 保存（实现时确认内部罐的序列化方式）。

### 14.5 停点改作变体配方（按用户指示，不再做配置项）

**定义**：停点化学品在本方案中不被生产，而是作为叶子原料从输入罐供应；它的生产者节点和上游子树从该变体中移除。

以王水为例（按单氮候选计）：

| 变体 | 每批产出 | 每批操作 | 中间体种类 | 中间体 |
|---|---:|---:|---:|---|
| 完整展开 | 8 mB | 51 | 5 | 氨/NO/NO₂/硝酸/氯化氢 |
| 停在氨 | 8 mB | 45 | 4 | NO/NO₂/硝酸/氯化氢 |
| 停在 NO | 4 mB | 21 | 3 | NO₂/硝酸/氯化氢 |
| 停在 NO₂ | 2 mB | 9 | 2 | 硝酸/氯化氢 |
| 停在硝酸 | 1 mB | 4 | 1 | 氯化氢 |
| 停在氯化氢 | 8 mB | 27 | 4 | 氨/NO/NO₂/硝酸 |
| 停在氨 + HCl | 8 mB | 21 | 3 | NO/NO₂/硝酸 |
| 停在 NO + HCl | 4 mB | 9 | 2 | NO₂/硝酸 |
| 停在 NO₂ + HCl | 2 mB | 3 | 1 | 硝酸 |
| 停在硝酸 + HCl | 1 mB | 1 | 0 | 无 |

> 注意：停点会改变最小整数批的配平，所以停点变体的 `batchOutput` 不全是 8 mB（上表已按实际最小批列出）。“中间体种类”只统计该变体内部仍会生成的中间体；叶子种类见 §14.11 的完整表。

- 不再新增 `chemicalAsyncStopChemicals` 配置；每个停点集合生成一个方案变体，有自己的 `planId`、叶子集合、中间体集合和操作数。
- **已确认采用有效停点组**：玩家可见变体按“停点集合”分组，多余的上游-下游冗余组合不生成（王水 5 个中间体的 32 个原始子集去重后为 10 个停点组）；同一停点组内的标签/生产者子方案仍自动选择（所以 WSQbeta 的完整/停 HCl 两个组各有 2 个内部方案，王水共 12 个完整方案）。
- 当前 v0.4 王水变体：49 mods 环境 1 个（`mekanismelements:nitrogen`），WSQbeta 2 个（再加 `evolvedmekanism:nitrogen`）；“32 个”是停点集合的理论上限，不是现有配方数。
- 有效停点组为：完整、停氨、停 NO、停 NO₂、停硝酸、停 HCl、停氨+HCl、停 NO+HCl、停 NO₂+HCl、停硝酸+HCl（10 个；详见下表）。
- “注册”按**运行时变体**处理：目标/停点变体选择界面按停点组列出独立条目，不写 JSON 配方、不注册新的 `RecipeType`。JEI 当前仍按内部方案逐条展示（选择界面才合并停点组），两氮环境因此可能看到多于 10 条的方案。
- 变体选择界面：按目标列表 → 该目标的停点变体子列表/展开项，或直接把停点变体作为独立行（显示停点集合、叶子种类、中间体数、操作数）。两氮等待办仍按组内子方案自动选择。
- 变体选择必须足以确定叶子集合和中间体集合。当前标签/生产者变体（如两种氮）继续自动择一，不单独作为可见变体（两氮待办）。

### 14.6 GUI：删掉单箭头后的方案（已确认）

**单进度箭头删除**：异步后没有“一个整批进度”可以对应，保留箭头会误导；因此不再使用 `GuiProgress` 表示整批进度，也不再保留 `requiredTicks` 单值显示。

**已确认方案：同容器内的“进程/中间体”面板**

- 主界面保留：10 个输入 gauge、输出 gauge、能量槽/电量条、目标文字、选择目标按钮、Dump。
- 删掉箭头后，在原箭头位置放一个“进程”按钮（或一个可展开面板）；主界面显示简短汇总，例如 `运行中 3/4` / `待机`。
- 点击后在**同一容器内**打开只读面板（页签/覆盖层，不关闭容器，容器同步不断）：
  - K 个虚拟进程行：进程编号、当前配方/产物（图标+名称）、操作进度（已完成/总数或当前操作进度条）、状态（运行/等原料/等空间/低能量/空闲）。
  - 中间体罐组：5 个小 gauge，悬停显示化学品名和当前量；可按变体显示空闲罐。
- **为什么不建议直接做独立 Screen**：现有目标选择 Screen 会关闭主容器，若进程面板也作为独立 Screen，就需要额外处理服务端重开/只读容器与同步；同容器页签/面板实现更直接。
- 目标/变体选择与 JEI 也按停点变体展示；JEI 页显示变体（停点、叶子、中间体步骤、操作数），不再是单箭头。
- 现有客户端 probe 12 需要随新界面重拍。

### 14.7 作业存档、失败与 Dump

- 运行状态需要持久化：目标、变体/planId、各节点剩余操作数、每个进程当前节点/本次操作进度、中间体罐内容、输出空间预留。叶子输入和输出仍由输入/输出罐保存。
- 读档/`/reload` 后（已确认）：`/reload` 后机器**暂停**，保留输入/中间体/输出罐中的所有化学品，**目标置为无**，清空当前运行批次/进程状态；不自动继续旧配方。重新选择目标/变体后才开始新的处理。
- 若 planId 已不存在（配方变化/停点变体变化），保留已有内容并暂停，不静默清除；玩家可 Dump 或重新选择变体。
- Dump（已确认）：清空输入罐和中间体罐，终止当前批并复位所有进程/预留状态；**输出罐保留**。
- 目标/变体切换只在没有运行中进程时允许；若中间体罐/输入罐有残留，按现有思路清理不再适用的内容或要求 Dump（与 §13 的清理规则保持一致的体验）。
- 若输出罐满、中间体罐满或能量不足，进程暂停并保留进度；完整批启动前已校验输出空间，正常不会在最终产物处卡住。

### 14.8 实现后的验证计划

- 计划节点图：检查每个节点的输入/输出量、操作数、依赖和叶子汇总守恒；王水完整展开仍是 51 次操作、5 种中间体、8 mB 输出。
- 虚拟进程：验证 K 个进程可同时运行、同节点并行、等待空间/原料、低能量暂停；总输入/输出守恒。
- 中间体：完成前中间体罐有实际存量、完成时为空；中间体罐满时上游暂停、下游继续；容量小于单次操作产物的变体被排除。
- 停点变体：至少验证“停在 HCl”（8 mB 批、27 次操作、4 中间体）和“停在 HNO₃+HCl”（1 mB 批、1 次操作、0 中间体）；目标选择界面按停点组展示，JEI 仍按内部方案逐条展示（两氮环境条目数可能更多）。
- 作业：整批启动校验、输出空间不足、Dump、保存/读档、`/reload` 后 plan 存在/不存在、目标/变体切换限制。
- GUI/JEI：无单箭头；进程面板/中间体 gauge 的客户端 probe（截图）；JEI 按内部方案展示，选择界面按停点组展示。
- 能量/升级：K 个活跃进程的耗能、速度升级、能量升级、低能量暂停。

### 14.9 待办

- **两种氮（及多标签/多生产者候选）同时占输入罐**：当前按目标叶子并集分配；新变体选择是否收窄到所选变体、是否把氮源选择暴露为显式变体，留待之后决定。本节不默认解决，按用户要求列为待办。
- 工厂线/大型机器、ME 样板/公共 API、KubeJS 自定义一步配方、可配置 K 仍暂缓。
- 中间体罐是否需要外部管道访问、Dump 是否清中间体等，见确认项。

### 14.10 开工前问题（已由 §14.11 回答，保留记录）

1. **进程模型**：采用 K 个通用虚拟灌注进程（建议默认 4，可在配置中调整；同一节点允许多个进程并行）？还是每个配方节点固定一个进程、节点内操作串行？如果采用通用进程池，K 的默认值和是否做升级扩展请定。
2. **中间体罐**：王水完整展开需要 5 种中间体，4 个空闲输入罐不够。是否保留 9 个输入罐、**新增 5 个内部中间体罐**？中间体罐是否只供内部进程使用（不接外部管道）、容量仍为 10,000 mB？若不想增加罐数，是否接受复用空闲输入罐/共享罐池（会限制可分配叶子数）？
3. **启动条件**：是否要求整批叶子原料齐全、输出罐有整批空间后才启动（建议）？还是允许只要有部分原料就开始、缺料时暂停留下中间体？
4. **停点变体枚举**：要生成哪些变体——只做单停点、所有停点组合（王水 32 个），还是限定组合数量？确认“变体配方注册”指选择界面/JEI 的运行时变体，不写死 JSON/不新建 RecipeType。两氮/多生产者变体是否也作为显式变体展示？
5. **GUI**：确认删掉单箭头；采用“主界面进程汇总 + 同容器进程/中间体面板（页签/覆盖层）”，还是主界面加宽后常驻中间体 gauge/进程条？目标/变体选择和 JEI 的变体展示方式也请定。
6. **能量**：`chemicalAsyncUsage` 按每个活跃虚拟进程每 tick 计（建议），还是按整机固定能耗？K=4 的默认值是否接受？
7. **两种氮**：只列待办即可，还是希望后续通过“显式选择具体变体（包括氮源/生产者）”解决？旧存档的输入罐清理/切换规则是否需要同步调整？
8. **Dump / 存档恢复**：Dump 是否同时清空中间体罐并复位所有进程？`/reload` 后 plan 消失时应暂停保留内容还是允许 Dump 后重选？是否接受把运行节点规格序列化进 NBT 以支持断点续跑？

### 14.11 用户确认记录（2026-12-20）与开工范围

| # | 确认结果 |
|---|---|
| 1 | 采用并行：**K=4 个通用虚拟灌注进程**；同节点允许多进程并行。本实现固定 K=4，暂不提供配置项。 |
| 2 | **10 个输入罐 + 5 个中间体罐**（另 1 个输出罐）。 |
| 3 | 启动条件按方案：凑齐整批叶子原料 + 输出空间后才启动。 |
| 4 | 王水原变体只有 1 个（49 mods）/2 个（WSQbeta，两氮）；32 是停点子集理论上限；采用去冗余后的**10 个有效停点组**（见下表），组内标签/生产者子方案自动选择。 |
| 5 | 采用方案：删除单箭头；主界面进程汇总 + 同容器进程/中间体面板。 |
| 6 | 能量按每个活跃进程每 tick 计；K=4 可接受（实现固定为 4）。 |
| 7 | 10 个输入罐目前够用；两氮占罐继续列为待办。 |
| 8 | Dump 清空输入+中间体并复位所有进程；`/reload` 后暂停、保留化学品、目标设为无。 |

**王水有效停点组**（单氮候选计；WSQbeta 的“完整/停 HCl”组内各有两个氮源子方案）：

| # | 停点组 | 每批产出 | 每批操作 | 中间体种类 | 中间体 |
|---|---|---:|---:|---:|---|
| 1 | 完整展开 | 8 mB | 51 | 5 | 氨、NO、NO₂、硝酸、HCl |
| 2 | 停氨 | 8 mB | 45 | 4 | NO、NO₂、硝酸、HCl |
| 3 | 停 NO | 4 mB | 21 | 3 | NO₂、硝酸、HCl |
| 4 | 停 NO₂ | 2 mB | 9 | 2 | 硝酸、HCl |
| 5 | 停硝酸 | 1 mB | 4 | 1 | HCl |
| 6 | 停 HCl | 8 mB | 27 | 4 | 氨、NO、NO₂、硝酸 |
| 7 | 停氨 + HCl | 8 mB | 21 | 3 | NO、NO₂、硝酸 |
| 8 | 停 NO + HCl | 4 mB | 9 | 2 | NO₂、硝酸 |
| 9 | 停 NO₂ + HCl | 2 mB | 3 | 1 | 硝酸 |
| 10 | 停硝酸 + HCl | 1 mB | 1 | 0 | 无 |

> 更正：停点会改变最小整数批的配平，因此 `每批操作` 不是按 8 mB 统一缩放；实际批量输出见“每批产出”。

**实现范围**：按上表有效停点组实现停点变体选择；按所选变体分配输入/中间体罐（组内子方案取并集，保留两氮占两罐的行为）；节点级中间体库存、K=4 并行进程、同容器进程/中间体面板、Dump 与 `/reload` 语义。实现阶段以本节和 §14.1–14.7 为准。

### 14.12 实现与验证记录（2026-12-20）

**核心实现**

- 计划模型：`AsyncStep` 保存具体输入/输出化学品与每批操作数；`AsyncPlan` 增加中间体集合；`ChemicalInfusingGraph` 支持按停点集合解析；`AsyncVariant`/`AsyncPlanCache` 把有效停点组、组内方案、输入并集和中间体并集缓存起来。
- 机器：`TileEntityChemicalAsyncProcessor` 改为 10 个输入罐 + 5 个内部中间体罐 + 输出罐 + 4 个固定虚拟进程。中间体罐不加入外部化学品能力；按所选变体分配输入/中间体罐；只有叶子齐、输出能容纳整批且中间体为空才启动；输入在操作开始扣除、输出按整批预留；Dump 清输入/中间体并复位进程但保留目标/输出；`/reload` 代际变化后清目标但保留罐内化学品。
- 界面：主界面 10 个输入 gauge（5+5），删除单进度箭头，新增「进程/返回」按钮；同容器面板显示 5 个中间体 gauge、4 个进程行和运行中计数；目标按钮改为停点变体列表（支持搜索目标/停点，按停点组显示每批产量与操作数）。JEI 仍逐条展示内部方案，输入上限改为 10。
- 暂停界面修复：selftest 客户端在探测期间自动关闭意外的 `PauseScreen`，并在所有 probe 结束后主动打开一次暂停界面做回归测试，确认能自动关闭继续执行。

**实机冒烟（2026-12-20）**

| 环境 | graph 日志 | 王水内部方案 | 进程/中间体运行证据 | 结果 |
|---|---|---|---|---|
| `1.21.1-NeoForge_21.1.268` | recipes=17 targets=17 variants=48 plans=48 | 10 个方案（10 个变体） | tick 2/4 有 4 个进程运行，tick 4 中间体 HCl=8，tick 8 HCl=24；`intermediateSeen=true maxRunningWorkers=4 intermediateLeft=0` | 8 mB 输出、原料耗尽、10 罐分配清理、Dump 5 个中间体清空、GUI/JEI/target/process probe、暂停回归全部 PASS；无新增崩溃 |
| `WSQbeta` | recipes=18 targets=18 variants=49 plans=64 | 12 个方案（10 个变体；完整/停 HCl 各含两个氮源子方案） | 输入分配 6 种（两氮各占一罐），其余同左；`maxRunningWorkers=4`、中间体在运行中使用并在结束清空 | 输出、分配清理、Dump、GUI/JEI/target/process、暂停回归全部 PASS；无新增崩溃 |

- 王水实测最小批（49 mods 环境，停点组）：完整 8 mB/51 操作、停氨 8/45、停 NO 4/21、停 NO₂ 2/9、停硝酸 1/4、停 HCl 8/27、停氨+HCl 8/21、停 NO+HCl 4/9、停 NO₂+HCl 2/3、停硝酸+HCl 1/1。
- **本记录未覆盖的验证**：未在自动冒烟中真的输入 `/reload` 命令（代际检测、缓存重建和客户端重建事件已接线）；未自动点击目标列表条目完成一次客户端→服务端选变体；未自动测运行中途保存/读档；K 配置项未加（固定 4）；两氮共用罐位仍是待办；JEI 未按停点组合并。

## 15. 2026-12-21 异步工厂几何/碰撞与四工厂 GUI 收紧

### 15.1 异步工厂改用 MekMM 液化工厂几何并修复邻块剔除

- **根因**：`chemicalAsyncBlockType()` 没有调用 `builder.withCustomShape(...)`。异步工厂模型不是满方块，但方块默认遮挡形状仍是满方块，Minecraft 会把相邻方块朝向机器的整面当遮挡剔除；之前给其他单体机/工厂补过同一个修复。现在补上 `ASYNC_SHAPES` 并集形状。
- **模型**：`chamber_c_async.json` 几何改为 MekMM `block/factory/liquifying/base` 的 17 个元素；正面仍用 `machine_front_async`（9 端口贴图不变），顶面换成 `machine_top_simple`（去强化筋），侧面 `machine_side`、底部 `machine_bottom`、外部背面 `machine_back`，内部面 `machine_back_plain`；背面端口/LED 保留 Mek 的 `ports`/`ports_led`。
- **碰撞/遮挡**：`ASYNC_BOXES` 按模型元素列并集（front/back/base/top、左右 core、connector、tube、凸出 0.02 的背面端口），经 `machineShapes` 旋转成四朝向；blockstate 仍覆盖 `facing × active × fluid_logged`，朝向由同一 `AttributeStateFacing` 驱动。
- **验证**：自动化日志四个朝向 `solidRender=false`，旋转后 bounds 分别落在正确一侧（背面端口 +0.000625）；临时把异步工厂下方放石头后 `Block.shouldRenderFace(...UP...)` 返回 true，确认相邻方块面不会被剔除。世界截图探针扩为“本模组工厂 / Mek 参考 / 异步工厂”三机位（40 tick 间隔，截图时隐藏 HUD/手/工具提示），异步机位从北侧俯视以看见 9 端口正面。
- **顺带**：GUI probe 的“最宽工厂”改为再处理工厂（浸出由 probe0 的 3 列工厂覆盖），四系列 GUI 都进入截图验证；`widest factory` 日志明确 series，避免把 17/19 列界面误认为浸出系列。

### 15.2 四工厂 GUI 紧凑布局

- `FACTORY_RIGHT_PAD` 从 30 收紧到 14；新增 `FACTORY_COLUMN_CENTER_PAD=30` 只用于 3/5 列列区的旧居中，列起点不变。
- 新增 `factoryLastSlotX` / `factoryEnergyX` / `factoryBottomBarWidth`：
  - 能量条 x = 最右物品槽右边 + 4px（竖直 4px 宽，y=19..81）；
  - DUMP x = 最右物品输出槽 x（TOKAMAK 无输出槽，则对齐最右输出 gauge；y 仍为 85/97）；
  - 底部流体/化学品条右端 = 最右槽 x - 3px，为 DUMP 让位；
  - GUI 宽度仍用 `32 + columns × spacing + 14`（最小 176）。17 列由 385 收窄到 369，19 列由 423 收窄到 407；3/5 列保持 176 和原列位置。
- 冒烟：A 与 WSQbeta 均通过；A 覆盖 3 列浸出、17 列再处理、3 列托卡马克、3 列仿星器截图，WSQbeta 覆盖 19 列再处理；无新崩溃，机器原有自检、异步自检、暂停回归均为 PASS。

## 16. 2026-12-21 1.2.0 增量：氮分组合并、额外储罐槽与大型机器

本节记录 1.2.0 对本文 v0.5 设计的增量；与旧文冲突处（例如“只做单体机/不做大型机器”“两氮各占一罐”“JEI 不去重”）以本节为准。

### 16.1 标签叶子分组合并

- 当一条化学品输入的候选列表全部是叶子（候选自身没有可生产配方，或位于当前停点集合内），图展开时把这些候选折叠为一个叶子和一个输入罐；代表化学品取按 ID 排序的第一个候选。
- 服务端从 JSON 加载的 `TagChemicalIngredient` 能提供标签 ID；客户端同步配方时标签输入会被展开为具体化学列表，标签 ID 丢失。因此分组判定改为“候选集合 >1 且全部是叶子”，不依赖标签 ID；计划 ID 也不把标签 ID 纳入指纹，只在分组对象里保留标签信息用于界面显示。客户端标签丢失时界面显示候选化学品名称。
- 测试（WSQbeta）：服务端/客户端 graph 均为 `recipes=18 targets=18 variants=49 plans=49 leafChemicals=25`；王水 `aqua plans=10`，氮只占一个输入罐，修正前为 12 个方案。

### 16.2 额外化学品储罐槽

- 单体与大型异步工厂在 `(7,55)` 新增 `DataType.EXTRA` 输入槽；验证器接受带化学品能力的物品（Mekanism 储罐），拒绝创造化学品储罐。
- 每 tick 在选定目标/变体后，按当前输入罐分配从储罐中抽取匹配化学品，使用 `ChemicalInventorySlot.fillChemicalTank`；仅当目标/变体有效时运行。
- 自检：放置机器、选择王水全展开变体、输入 1000 mB 氯储罐，tick 260 时输入罐为 1000 mB；GUI 进程面板标签右移到 x=28，不与额外槽重叠。

### 16.3 大型 3×3×2 化学品异步处理工厂

> 2026-12-21 后续变更：包围盒已改为 **3×3×3**（1 控制器 + 26 bounding），控制器仍在底面中心；碰撞/选择形状按用户要求改回 **两格高**（3×3×2），顶层为结构层，现有端口仍位于下两层，占位模型顶层待补。下文为 1.2.0 的原始记录。

- 控制器位于结构底面中心，`AttributeHasBounding` 生成另外 17 个不可见 bounding block。模型为覆盖整个 3×3×2 的占位大立方体，六面暂用 `machine_top_simple`；碰撞/遮挡形状覆盖同一体积并按朝向旋转。物品栏/手持模型使用 MEKMM 大型燃气发电机的 `display` 缩放。另按 10 个化学品输入面、1 个输出面和 2 个输电面渲染 6×6 发光 LED 环（化学品为金色、电为绿色），见 §16.7。
- 端口面（按机器局部坐标，控制器为 (0,0,0)）：背面 z=1、x∈[-1,1]、y∈{0,1} 六个输入面；左/右面 x=±1、y=0、z∈{-1,1} 各两个输入面；正面中心 (0,0,-1) 一个输出面；左/右面 x=±1、y=0、z=0 各一个输电面。背面底角同时提供背面和侧面两个输入面。
- 控制器不向自身注册化学品/能量能力；bounding block 通过 Mekanism 的代理 provider 调用控制器的 `getOffsetCapabilityIfEnabled`。**关键坐标约定**：10.7.19 的 `TileEntityBoundingBlock` 传入的是 `boundingPos - mainPos`（该块相对控制器的偏移），不是反方向。按此修正后：bounding=17/17、十个输入面各暴露 10 个输入罐、输出面暴露 1 个输出罐、两个输电面均接受 FE；控制器直连化学品/能量为 null，非端口面为 null。
- 输入端口包装器对每个输入面暴露全部 10 个输入罐，插入时按当前变体的输入罐校验自动选择；输出端口只暴露输出罐并只允许抽出。能量端口用 `EnergyCompatUtils.wrapStrictEnergyHandler` 包装内部 `MachineEnergyContainer`，端口能力绕过侧配置。
- 自检：王水全展开、从背面端口输入 100 mB 化学品成功；输出罐经正面端口可读/可抽；内部复用单体的 K=4 与目标/变体缓存。
- 测试环境 A 与 WSQbeta 均 PASS；WSQbeta 额外验证外部钨场景下该机器仍正常。

### 16.4 回退钨与静态战利品表

- 回退钨矿石/粗钨块/钨块只在没有 AnvilCraft/NeoECOAE 时注册。由于静态战利品表会在外部来源存在时引用不存在的回退物品，改为 `TungstenOreBlock` / `RawTungstenBlock` / `TungstenBlock` 直接实现 `getDrops`（矿石：普通/时运/精准采集；普通=1 粗钨，时运按 `minecraft:ore_drops` 同公式；粗钨块与钨块掉落自身），并让 datagen 不再生成这些回退方块的战利品表。`tungsten_steel_block` 与方块形态的 `tungsten_steel_casing` 始终注册并使用普通掉落表。
- 外部检查：WSQbeta `tungsten fallbackActive=false external=true ownSeries=false customChain=false fallbackOre=false enriched=true denseDust=true`，日志不再有本模组的钨战利品表解析错误；环境 A `fallbackActive=true ownSeries=true customChain=true fallbackOre=true`，矿石掉落为 1 粗钨、粗钨块掉落自身。

### 16.5 研磨系列、砂叶与可选神秘农业

- 研磨系列采用 `mppl:grinding` 自定义配方（主粉 + 砂叶粉 → 致密粉），单机/工厂 GUI/JEI 参考融合机；工厂共享额外槽位于 (8,65)。单机使用 `ProgressType.BAR`，工厂使用 `DOWN`。研磨工厂 GUI 高度为 184、玩家物品栏从 y=102 开始，输出行（y=65）与物品栏之间留有空隙；JEI 槽位绘制 Mekanism `gui/slot/{input,extra,output,power}.png` 背景。
- 砂叶为无种子花，补充 `minecraft:flowers`、`small_flowers`、`c:flowers` 标签、平原/向日葵平原/深岩洞穴/滴水石洞穴世界生成与 Mekanism 粉碎配方。
- 可选 `MPPLMysticalAgriculturePlugin`（`@MysticalAgriculturePlugin`）注册 `mysticalagriculture:sandleaf_crop/essence/seeds`；构建需 `libs/MysticalAgriculture-1.21.1-8.0.30.jar`（compileOnly），运行期缺失不加载。WSQbeta 自检 `installed=true crop=true essence=true seeds=true`，A 环境 `installed=false` 且无错误。
- 研磨自检（A/WSQbeta）：`grinder out=2`、`grinding factory out=6`、额外砂叶粉槽按共享量扣减；配置 `grindingMultiplier` 0/非零切换在注册阶段决定致密粉与配方是否注册。

### 16.6 1.2.0 验证汇总

- 环境 A（无 AnvilCraft/NeoECOAE、无 MA）：`[selftest] 120` 钨回退、砂叶、研磨、额外槽、大型端口全部 PASS；JEI 研磨 50 条；`client GUI probes 20/20`；无新崩溃。
- WSQbeta（NeoECOAE、MA、外部钨）：服务端/客户端 graph 均 49 plans；王水 10 plans；`120` 各行 PASS；MA 作物注册；无本模组钨/砂叶/研磨/大型相关解析错误；无新崩溃。

### 16.7 1.2.0 视觉/界面补充（2026-12-21）

- **钨系列占位贴图**：`raw_tungsten`、`tungsten_ingot`、`enriched_tungsten`、`tungsten_steel_dust/ingot` 分别改用 Mekanism `raw_osmium` / `ingot_osmium` / `enriched_osmium`（MEKE）/ `dust_steel` / `ingot_steel` 换色；`tungsten_ore` / `deepslate_tungsten_ore` 只重染矿脉像素，保留石头/深板岩底材；`raw_tungsten_block`、`tungsten_block`、`tungsten_steel_block` 使用锇块模板，`tungsten_steel_casing` 使用钢机壳模板。`tungsten_block` 仅在回退钨启用时注册并沿用直接掉落；`tungsten_steel_block` 与方块形态的 `tungsten_steel_casing` 始终注册并生成普通掉落表。新方块带 `c:storage_blocks/tungsten`、`c:storage_blocks/tungsten_steel` 与 `minecraft:mineable/pickaxe`、`needs_stone_tool` 标签。
- **致密粉**：全部 50 个已注册矿种的 16×16 贴图重绘为占据画布中部的等轴粉末立方体，按 OreKind 色着色并保留低分辨率硬边；生成器 `tools/make_120_followup_textures.py` 同时覆盖钨/钨钢/端口 LED/单体研磨机正面，`tools/make_120_textures.mjs` 现在只保留砂叶两张贴图。
- **大型异步工厂模型/物品**：3×3×2 占位大立方体六面统一 `machine_top_simple`，按 §16.3 的端口坐标叠加 13 个 6×6 LED 环元素（10 个化学品输入 + 1 个输出用金色，2 个输电用绿色），LED 面带 `block_light/sky_light=15`。首次实现使用 32.02/-16.02 的 LED 元素超出 Minecraft 元素边界 [-16,32]，导致 `large_async.json` 加载失败并显示缺图；现改为占位立方体内缩 0.02、LED 外表面精确落在 32/-16 边界。物品模型使用 MEKMM 大型燃气发电机的 `display` 缩放到物品栏/手持。
- **单体研磨机/研磨工厂顶面**：单体研磨机顶面改 `machine_top_simple`，正面新建 `machine_front_grinder`（深色屏幕 + 金色齿轮），侧面/背面/底面改用无警戒线的 `machine_side`/`machine_back_plain`/`machine_bottom`；研磨工厂顶面使用 `factory_top_simple`。小型异步工厂背面外贴图从 `machine_back` 改为 `machine_back_plain`，去掉错位警戒线。
- **创造栏**：每个矿的致密粉紧跟在污浊水晶后（外部钨等无水晶条目的矿放在末尾兜底）；单体研磨机移到小型异步处理工厂之前。
- **GUI/JEI**：研磨工厂 GUI 高度 184、玩家物品栏起点 102，输出行与物品栏之间留空；JEI 研磨分类补画 `gui/slot/{input,extra,output,power}.png`，修复槽位背景缺失。
- **验证（最终 jar `2,311,671 B`）**：
  * 环境 A（无外部钨、无 MA、无 AnvilCraft/NeoECOAE）：`120 storageBlocks tungsten=true tungstenTag=true steelBlock=true steelTag=true casingBlock=true casingItem=true`；`120 grinding GUI factoryHeight=184 factoryPlayerTop=102 singleHeight=166 singlePlayerTop=84`；`120 tungsten drops` 矿石→粗钨、粗钨块→自身、钨块→自身；`client GUI probes 20/20`；`run-smoke.ps1` 模型/贴图加载检查 PASS（此前会报 `Failed to load model ...large_async.json`）；无新崩溃。
  * WSQbeta（NeoECOAE、MA、外部钨）：`fallbackActive=false external=true`，`storageBlocks tungsten=false tungstenTag=false steelBlock=true steelTag=true casingBlock=true casingItem=true`；`grindingRecipes=44`、`grinding factory out=6 PASS`、`large output=32 outputViaPort=true`、MA 作物注册；graph 49 plans、王水 10 plans；`client GUI probes 20/20`；模型/贴图加载检查 PASS；无新崩溃。
  * 临时相机机位（仅用于本次视觉检查，验后已恢复原 selftest 机位）分别截图大型异步工厂正面/背面/右侧：正面 1 个金色输出 LED、背面 6 个金色输入 LED、右侧 2 个金色输入 + 中间绿色输电 LED，模型无加载错误（当时的六面占位为 `factory_top_simple`，现已按 §16.8 改为 `machine_top_simple`）。
  * 已知测试布局备注：环境 A 本次的服务器端研磨工厂机械结果检查位恰好落在大异步 GUI 样机（随玩家位置生成）的 bounding 体积内，导致该条结果日志缺失；研磨工厂 GUI 探针 17 不受影响，且环境 B 的同一服务器端检查输出 `out=6 PASS`。

### 16.8 2026-12-21 颜色/顶面二次修正（按用户要求不跑冒烟）

- **顶面贴图归属**：大型异步工厂六面改为 `machine_top_simple`；单体研磨机顶面改为 `machine_top_simple`（独立正面、单体侧面/背面/底面保留）；研磨工厂顶面改为 `factory_top_simple`。同步更新 `grinder.json`、`large_async.json`、`factory/grinding/body.json` 与 `tools/make_grinding_models.py`。
- **砂叶粉**：`sandleaf_dust` 改用 Mekanism `bio_fuel` 物品贴图，以砂叶金色 ramp 换色；生成逻辑移入 `tools/make_120_followup_textures.py`，`make_120_textures.mjs` 只保留砂叶本体/物品贴图。
- **富集钨/机壳色调**：`enriched_tungsten` 改用与钨系列一致的 `TUNGSTEN_RAMP`（不再金色），化学品颜色 `0xFFD4C0A8` → `0xFFD0BCC5`；`tungsten_steel_casing` 以钢制机壳模板改用 `TUNGSTEN_RAMP`，呈粉灰色。`tungsten_steel_ingot` / `tungsten_steel_block` / `tungsten_steel_dust` 保持原 `TUNGSTEN_STEEL_RAMP`，未改动。
- **验证**：按用户要求未跑冒烟测试；仅执行 `gradle build`（成功）并做静态检查：全部本模组模型元素坐标在 [-16,32] 内、本模组本地贴图引用全部存在。最终 jar `build/libs/mekanism_processing_line_extension-1.2.0.jar`（2,311,663 B）已部署到两个测试实例，等待用户实机验收。

### 16.9 2026-12-21 研磨 JEI 槽热区/能量条/闪电（按用户要求不跑冒烟）

- **物品热区对齐**：Mekanism `BaseRecipeCategory.initItem` 把 JEI ingredient 放在槽框内 `(x+1,y+1)`；`GrindingRecipeCategory.setRecipe` 的主输入、额外输入、输出槽统一改为 `(x+1,y+1)`，与 `gui/slot/{input,extra,output}.png` 的 18×18 槽框对齐。power 槽框从 (10,18) 校正为融合机相对坐标 (11,19)。
- **能量条**：按融合机 JEI 的 `GuiVerticalPowerBar` 布局（GUI (164,15)，分类偏移 (-28,-16)）在分类 (136,-1) 绘制 6×54 底框（`gui/bar/base.png`，九宫格 border 2）和 4×52 绿色填充（`gui/bar/vertical_power.png`）。
- **能量槽闪电**：在 power 槽框上叠加 `gui/slot/overlay_power.png`。
- **验证**：按用户要求未跑冒烟；`gradle build` 成功，最终 jar `build/libs/mekanism_processing_line_extension-1.2.0.jar`（2,311,908 B）已部署至两个测试实例，等待用户验收。

### 16.10 2026-12-21 1.2.1 收尾（MekMM 必需、钨全量注册、配方/父标签、全部机器 ME SPI）

- **版本**：`build.gradle.kts` / `mods.toml` 升到 `1.2.1`。
- **研磨系数**：`multipliers.grindingMultiplier` 范围改为 `0–Long.MAX_VALUE`，默认仍为 2；注册期预读 clamp 同步移除 64 上限。
- **MekMM**：`mods.toml` 中 `mekmm` 由 optional 改为 required；删除 `MPPLRegistration.MEKMM_LOADED` 及所有“mekmm 缺失时不注册工厂/升级目标/属性”的门限；工厂、单体机、安装器升级链、ME SPI block ID 全部无条件注册。静态工厂配方文件中的冗余 `neoforge:mod_loaded:mekmm` 条件也已删除（85 个文件）。
- **化学品显示名**：`mekanism_processing_line_extension:enriched_tungsten` 的中英文显示名改为「钨 / Tungsten」；注册 ID 不变。物品 `enriched_tungsten` 仍为「富集钨 / Enriched Tungsten」。
- **用户配方与工作台配方**：
  - 化学品转化：1 `#c:dusts/tungsten` → 10 mB 钨；1 富集钨 → 80 mB 钨。
  - 富集：1 `#c:dusts/tungsten` → 1 富集钨。
  - 灌注：1 `mekanism:steel_casing` + 40 mB 钨 → 1 钨钢机壳；1 `#c:dusts/steel` + 10 mB 钨 → 1 钨钢粉。
  - 熔炼：1 `#c:dusts/tungsten_steel` → 1 钨钢锭（200 tick、0.1 经验）。
  - 工作台配方已接入提供的 6 个机器配方（化学浸出室、化学品异步处理工厂、大型异步工厂、研磨机、微缩托卡马克、微缩仿星器）与钨钢机壳 A/B、钨钢粉；锭、玻璃、钢粉、钨粉、块、osmium 锭等原材料改用 `c:` 标签。
- **钨始终注册**：`OreKind.TUNGSTEN` 改为普通自有系列，不再因 AnvilCraft/NeoECOAE 存在而跳过；钨系列物品、中间产物与处理配方全部注册，配方冲突交给 AlmostUnified。钨矿世界生成仍通过 `biome_modifier`/configured_feature 的外部模组条件控制，外部来源存在时不重复生成。创造栏把五项原始中间产物从 `more_intermediates` 移回主栏，紧跟富集钨，顺序为晶体→碎块→碎片→污浊粉→粉。
- **父标签**：补齐 `c:ingots`（tungsten、tungsten_steel）、`c:ores`（tungsten）、`c:raw_materials`（tungsten）、`c:dusts`（tungsten_steel、sandleaf）、`c:storage_blocks`（raw_tungsten、tungsten、tungsten_steel，物品与方块）与 `mekanism:enriched`（tungsten）父标签；修复钨钢粉/砂叶粉/钨钢锭缺少父标签的问题。
- **数值**：新增 `grinderUsage=50 J/t`、`grinderStorage=40000 J`（对齐 Mekanism 融合机）；大型异步工厂使用 `largeChemicalAsyncUsage=100 J/t`（每活跃进程）、`largeChemicalAsyncStorage=4096000 J`、输入/中间体罐 5000000 mB、输出罐 10000000 mB（对齐 MekMM 大型化学灌注器）；大型异步工厂 tile 用容量重写方法区分输入/中间体/输出容量。
- **ME SPI**：`mePatternAutomationBlockIds()` 增加研磨工厂系列、单体研磨机、化学品异步工厂、大型异步工厂，共 91 个 ID；研磨工厂不再走非 compat tile；单体研磨机、化学品异步工厂、大型异步工厂使用 compat tile（新增 `MeTileEntityChemicalAsyncProcessor`、`MeTileEntityLargeChemicalAsyncProcessor`）。异步工厂暴露 10 个化学品输入罐、1 个输出罐、能量容器与额外储罐手动槽；`TileEntityLeachingFactory.itemInputs()` 补上研磨共享砂叶粉槽。`MeSelfTest` 探针扩展到 11 台，覆盖所有 host tile 类。
- **验证（真实实机，未跳过）**：
  - 实例 A（无 ME、无 NeoECOAE，有 AlmostUnified/AllTheOres）：`120 tungsten fallbackActive=true external=false ownSeries=true customChain=true fallbackOre=true`；20 个客户端 GUI/JEI 探针完成；`grinder out=2`、`grinding factory out=6`、大型异步 `out=32`；无新崩报、无本模组模型/贴图加载错误。
  - 实例 WSQbeta（ME 4.0.0-beta1、NeoECOAE、AlmostUnified 1.5.0）：`120 tungsten fallbackActive=true external=true ownSeries=true customChain=true`，确认外部钨存在时本模组钨链仍注册；`me spi registeredBlocks=91 hosts=11 targets=11 withCards=11 withPatternSlots=11 busyResolved=11 busyErrors=0`，其中 grinder `io=2/1`、basic_grinding_factory `io=4/3`、chemical_async `io=0/0/0/0/10/1/1`、large_chemical_async 同样 `io=0/0/0/0/10/1/1`；20 个客户端探针完成，无新崩报。
- **测试世界**：A 使用 `MPPL_121_SMOKE_A` / `MPPL_121_FINAL_A`，WSQ 使用 `MPPL_121_SMOKE_WSQ` / `MPPL_121_FINAL_WSQ`（从用户存档临时复制，不触碰用户存档），两轮测试后均已删除。最终 jar `build/libs/mekanism_processing_line_extension-1.2.1.jar`（2,318,412 B，SHA-256 `D4ED975BFF9910E5C08B76C912BC0E08CFF0D069C4AA93F604A2DFD85CC35E53`）已部署至 A/WSQ 两个实例；旧版保留为 `mekanism_processing_line_extension-1.2.0.jar.bak`。

## 17. 1.0.0-release 修订（2026-12-24）

- 大型异步工厂的控制器外壳重新暴露化学品/能量能力，固定端口能力继续保留；Jade 可读取全部储罐与电量。
- 大型异步工厂的 5 个中间体罐以只读视图加入外壳能力，Jade 可显示，但外部自动化不能抽取/注入；小型工厂界面与侧配置不变。
- 小型与大型异步工厂的额外储罐槽都接受创造化学品储罐。
- 大型异步工厂 GUI 移除侧面配置页签；小型异步工厂保持原样。

## 18. 1.0.0-release 后续调整（2026-12-24）

- 用户要求大型异步工厂的处理效率与小型区分；默认值参考 MekMM 大型化学灌注器相对小型化学灌注器的关系：大型机在无速度升级时的批量处理量为小型机的 4 倍。
- 实现为 `largeChemicalAsyncSpeedMultiplier`（默认 4.0，范围 0.1–64.0）：大型工厂的 `operationSpeed` 为小型工厂基础速度 × 该倍率，速度升级再按 Mekanism 标准乘算；小型工厂行为不变。该数值为可调默认值，用户尚未最终定值。
- 同次调整还新增再处理/研磨中间体“含卤<矿物>粉”（`halogen_remaining_<ore>_dust`，父标签 `c:halogen_remaining_dusts`）、删除全部致密粉烧炼/高炉成锭配方并改为 Mek 富集仓 1:1 富集；这些配方/物品改动见 README 与项目状态 §7.124。

## 19. 速度升级按 Mek 化学灌注器缓存配方规则与批量合并（2026-12-24，修订）

- 问题：v0.5 固定 4 个虚拟进程、每次只跑一个最小批。先用 `getTicksD` 估算速度升级得到约 10×，但 Mek 的化学灌注器实际不走 `getTicksD` 的 10× 时间公式，而走 `CachedRecipe.baselineMaxOperations = 2^速度升级数`；MekMM 大型化学灌注器另外设置 `baseOperations = 4 × max(1, 速度升级数)`，并把两者相乘作为每 tick 最大操作数。因此 8 次速度升级的大型灌注器相对未升级小型为 `4×8×2^8 = 8192` 倍（`TileEntityLargeChemicalInfuser.recalculateUpgrades` 字节码与 `lambda$createNewCachedRecipe$8` 的乘积），16 次升级为 `4×16×2^16 = 4,194,304` 倍。
- 方案比较：
  - **每个配方节点固定进程**：会让一个节点的所有操作串行（如氯化氢 30 次操作），基准吞吐反而下降，还需要节点数级进程、GUI/同步/存档改造；不采用。
  - **只放大产出、不放大输入**：破坏物质守恒和平衡；不采用。
  - **采用速度升级驱动的基础批合并**：保留 4 个通用进程；一次作业合并 `B` 个基础批。每个节点的操作数、叶子投入、中间体流量与目标产出都乘 `B`，保持守恒；高速度下进程始终有足够操作，不再在依赖层间空转。这实现 §3.6 的多批并行思路。
- 规则（与 Mek 缓存配方一致）：设实际安装的速度升级数为 `n`，小型速度倍率 `S = 2^n`；大型 `S = largeChemicalAsyncSpeedMultiplier × max(1,n) × 2^n`，默认常数为 4.0（无升级时为4，8次升级为8192，16次升级为4,194,304）。`B_target = clamp(ceil(S), 1, 4194304)`；启动时再按输出空间、各叶子库存和 long 溢出限制取实际 `B`。资源不足时自动缩小并启动，不为凑满目标批量而等待。操作速度因子与 B 使用同一个 S。
- 数值：王水基础批 8 mB / 51 次操作；无速度升级时小型 S=1、大型 S=4；标准 8 次升级时小型 S=256、大型 S=8192；`useless_mod` 的 16 次升级时小型 S=65,536、大型 S=4,194,304。能量继续用 Mekanism 原版 `MachineEnergyContainer` 公式（用户确认不改为线性功率）。
- 上限：操作速度、单 tick 操作数与批量份数统一封顶 4,194,304（Mek 大型灌注器 16 次升级值）；高于此的升级/配置不再放大。先前临时加入的 64 上限已被移除。
- 界面：进程面板的“进程 x/4”与“批量×B”分成两行，批量行位于进程行下一行、左侧宽度 70px，避开右侧“返回”按钮；目标选择界面的方案数值标为“基础每批”。当前批数用 `SyncableLong` 同步，作业结束/无作业时显示 1。
- 实现文件：`TileEntityChemicalAsyncProcessor` 新增 `speedUpgradeFactor()`、`getSpeedBatchCopies()`、`startCopiesForPlan()`、`batchCopies` 同步/NBT 与 `lastBatchCopies` 自检保留；`TileEntityLargeChemicalAsyncProcessor.speedUpgradeFactor()` 使用 `largeChemicalAsyncSpeedMultiplier × max(1,n) × 2^n`；保留 `WORKER_COUNT=4`。
- 测试：`1.21.1-NeoForge_21.1.268` 标准环境（Mek 速度升级上限 8）冒烟：小型满速度 target=256（受 10k 输入罐容量限制实际 copies=238，输出 1904 mB）；大型无升级 output=32 mB；大型满速度 `copies=8192 observedCopies=8192 expectedOut=65536 output=65536 target=8192 PASS=true`。临时放入 `useless_mod`（`max_upgrade=16`）后：小型 target=65,536（实际 copies=238，输出1904）；大型 `copies=119047 observedCopies=119047 expectedOut=952376 output=952376 target=4194304 PASS=true`；基础小型 output=8、基础大型 output=32，全部通过，无新增崩溃/模型错误。测试后已从第二个实例移除临时 `useless_mod` 与测试世界。
