# 1.1.0 / 1.1.0-fix 更新任务交接（规划与实现规格）

> 输入：`C:\Users\a\Desktop\1.1.0更新计划.md`（用户取舍后的 1.1.0 范围）+ `docs/future-update-plan.md`（技术补充）+ `C:\Users\a\Desktop\一体机方案改进.md`（§2-1 权威口径）。
> 基线：`1.0.0-fix1` → `1.0.2`（commit `f5b7688`）→ `1.1.0`（commit `1b5fde8`）；当前版本 **`1.1.0-fix`**（本轮按用户指令 bump/commit/push）。
> 状态：**§2-1、§2-2/§2-3、§3-1/§3-2/§3-3/§3-4/§3-5 已实现；用户已完成机器功能验收并确认全部正常。**2026-12-28 优化轮补丁：一体机动态罐容量缩减后自动裁剪化学品/流体溢出、所有机器补能量页签（GuiEnergyTab）及实际能耗 supplier、大型化学清洗机补四个容器/能量物品槽与能量页签/进度箭头/JEI 催化剂、18 台浸出系列补液体储罐输入输出槽（不拓宽 GUI）、虚空滴管改用 Mekanism `gauge_dropper` 黑白反色贴图、大型化学清洗机六面占位贴图改 `machine_top_simple` 并缩为四固定端口、一体机订单/诊断视图隐藏能量物品槽。按用户要求移除大型化学清洗机/大型异步阵列的侧面配置与传输配置页签（一体机本就没有这两类页签），并移除本模组全部机器界面（含玩家物品栏）的 Invtweaks 整理/堆叠按钮。用户验收后反馈 3 项遗漏，1.1.0-fix 已修复：①大型清洗机中文显示名改为“大型化学清洗机”；②JEI 催化剂改用 `MekanismJEI.genericRecipeType(RecipeViewerRecipeType.WASHING)`（与 Mekanism `CatalystRegistryHelper`/箭头点击同一类型），使大型清洗机出现在 WASHING 催化剂列表；③一体机正面移除订单输入口（迁到背面中间层居中），并禁用控制器正面中心的 ITEM/CHEMICAL/FLUID/ENERGY 能力，正面只保留矿石输入与污浊粉输出两个物品口。`compileJava`、`runData`、`build` 均通过；最终 jar `build/libs/mekanism_processing_line_extension-1.1.0-fix.jar`（2,839,955 B，SHA-256 `A09FA1091924AC2B90255C8AE1E388BC8594E6500F314333BFDAD17CAFC90F98`），已部署 WSQbeta 与 `1.21.1-NeoForge_21.1.268`（旧 1.1.0 活动 jar 改名 `.1.1.0.jar.disabled`，并保留 `.1.1.0.jar.bak`；更早 `.bak`/`.bak.old` 保留）。**本轮未启动游戏/未跑 selftest，1.1.0-fix 等待人工验收；已按用户指令 commit/push（未打 tag）。**
> 协作约定：用户人工验收优先，非必要不扩写 selftest；用户明确版本号和 push 指令后再执行发布动作。
> 范围外：用户本次未选择的“通用压缩物品/压缩缓存”仍留在 `docs/future-update-plan.md` §5 作为后续提案，**1.1.0 不做**；不要在本轮重新引入。

> 2026-12-28 最新拍板：兼容性后移并保持当前基线；模块体系改为 31 个（4 反质子 + 9 原型 + 1 通用单机 + 17 通用升级版），删除 153 个阶段工厂模块；通用升级同时保留“一般升级线”和“安装器升级线”（各 17 条）；大型化学清洗机照抄 MekMM 大型化学灌注器；虚空滴管点击销毁整罐。详见 §5。

本文中【决定】表示已经就取舍作出结论；【待确认】表示写代码前必须先让用户拍板，不能默默假设。

## 0. 构建框架与已知约束

### 0-1 Multiplier / Ratio 语义

- `Multiplier`（倍率）控制**入口路线最终产量**：拥有倍率系数的机器可以接受原矿，经过整条线后最终得到 `M` 份污浊粉；`Multiplier` 不是某个中间步骤再次凭空倍增。
- `Ratio`（配比）控制**中间转换比例**：拥有配比系数的机器不能接受原矿，只能接受中间产物，并在中间步骤把数量放大/换算 `R` 倍。
- 当前默认：`plasmaIonizingMultiplier = 3250`、`crackingRatio = 10`、`plasmaPerOre = 325`。因此主链为：
  - 1 ore → 325 mB plasma → 325 pellets → 3250 fragments → 3250 dirty crystals → 650,000 mB dirty slurry → 650,000 mB clean slurry → 3250 crystals → 3250 shards → 3250 clumps → 3250 dirty dust。
  - 第 6 步是每 1 个 dirty crystal 需要 200 次 1 mB 洗涤，默认 1 个 ore 对应 650,000 次操作。
- 代码入口：
  - `MPPLConfig.plasmaIonizingMultiplier` / `crackingRatio` / `plasmaPerOre`；
  - `RecipeScaling` 及其工厂/机器分级生成；`MPPLNewOreRecipeProvider` 中的倍率配方；
  - 一体机路线/阶段计划 `IntegratedOrePlan` 与单机配方生成必须继续遵守上述语义。
- 本次改线程、缓存、吞吐面板或订单队列时，**不得新增隐藏倍率**，也不得用缓存容量/并行数改变每份中间体的化学计量。吞吐验证必须能还原出物料守恒表。

### 0-2 “线程”与“并行”的术语

【决定】以用户后续给出的《一体机方案改进.md》为准：

- 模块规格的 `processes` 在面向玩家文案中叫**基础线程数**（module 的“线程”）。一体化机内它不产生真实线程，只参与全局 `P_min` 与伪多线程逻辑线程数 `L`。
- 一体机仍是**单线程多并行的串行批处理**：不创建真实线程实例；实际并行基础数按全局最低模块数量 `N_min`，STACK/堆叠升级在该基础上提高并行数。
- 全局 `P_min` = 当前已安装的非第二阶段模块中最低的单模块 `processes`；全局 `N_min` = 这些模块中最低的槽内数量；两者互不替代：`L = P_min × N_min`。
- `P` 不因模块数量变化，`N` 不因模块等级变化；木桶效应取全局最低值。
- 用户可见文案：
  - `module.*.tooltip.parallel`（中文“基础并行”/英文“Base parallel”）→ “基础线程”/“Base threads”。
  - 化学品异步处理 GUI 的 `processes`/`process_summary` 文案改为“线程”/“Threads”。
  - 模块 Javadoc 与 GUI 中，模块数值称“基础线程”；GUI 上的逻辑线程显示用 `当前线程: <L>x`。
- **Registry ID、NBT、模块配方 ID、方块实体类名不改**。内部字段/方法名可保留 `processes` 以降低风险；新增方法用 `standardProcesses`/`minimumModuleCount`/`logicalThreadCount` 等语义名。
- STACK/堆叠升级的说明继续使用“并行”；在独立工厂中它提高真实每线程并行，在一体机中它从 `N_min` 基础上提高并行。
- 管理员级操作协议：按用户决定**彻底删除物品注册与相关模块体系**（不再保留为普通物品），后续不做迁移；旧存档中该物品/槽位内容会失效。

### 0-3 化学品升级不得改变中间产物消耗

这是硬约束，1.0.0-fix1 已经修复，本轮不能回退：

- `chemicalUsagePerOperation(Upgrade.CHEMICAL)` 只能作用于**外部试剂进料**；链条内部的 plasma、dirty slurry、clean slurry、各中间缓冲/内部罐必须按配方原量消耗。
- 当前实现通过 `chemicalInputNeed(stagePlan)`（`TileEntityIntegratedOreProcessor`）统一选择“是否缩放”，并且 `chooseBatch` 与 `consumeChemical` 共用它；新增线程/缓存时必须让这条路径保持单一来源。
- 验收需覆盖：速度升级数分别大于、等于、小于化学品升级数的组合；最终产量和残留在所有组合下都要一致，不能只测两者都满级（会因指数抵消掩盖 bug）。
- 大型化学清洗机等新增机器如果输入的是污浊浆液等中间产物，也必须遵循同一规则：不得让化学品升级减少中间浆液的消耗量。
- 0-2 提到的“并行”只影响吞吐/批量，不得改变每次操作的化学品计量。

### 0-4 依赖与测试基线（本交接补充）

【决定】兼容性窗口后移。1.1.0 保持当前基线：Mekanism 10.7.19.85、MekanismGenerators 10.7.19.85、MEKE 1.4.1、EMExtras 1.2.2、EvolvedMekanism 1.3.0-fix3。本轮不升级 Mekanism/Generators，也不处理 MEKE 1.4.2 + EMExtras 1.2.2 的上游冲突，不对外声称支持该组合；下面的测试矩阵保留为后续兼容性工作的参考。

- 当前已知可用全环境（WSQbeta）：Mekanism 10.7.19.85、MekanismGenerators 10.7.19.85、MEKE 1.4.1、EMExtras 1.2.2、EvolvedMekanism 1.3.0-fix3。
- 已知问题：MEKE 1.4.2 把方法名改成了 `mekextras$...`，EMExtras 1.2.2 仍引用旧的 `mekanism_Extras$...`，组合会出严重兼容问题；该冲突在当前模组源码中不直接引用，属于上游组合阻断。当前全环境仍停留在 MEKE 1.4.1 + EMExtras 1.2.2。
- 用户提到 Mekanism / MekanismGenerators 已更新；必须**单独**先验证新 Mekanism/Generators，再验证 MEKE 1.4.2，最后规划 EMExtras。不要三项一起升。
- 建议测试矩阵：
  1. Mekanism-only，无 MEKE/EM/EMExtras；
  2. Mekanism + MEKE（分别测 1.4.1 / 1.4.2）；
  3. 全环境：MEKE 1.4.1 + EMExtras 1.2.2（当前已知可用）；
  4. 若上游仍无修复，1.1.0 对外只声明已知可用组合，不声称支持 MEKE 1.4.2 + EMExtras 1.2.2。
- 1.1.0 的新功能依赖 STACK 升级、Tier Installer 和 GuideME 可选联动；新增依赖要有可选/缺失保护，缺模组时不能崩。
- 【决定】GuideME 采用 optional 依赖（compileOnly + 可选运行期联动）；缺少 GuideME 时不能影响模组加载；测试实例已有 `guideme-21.1.22.jar`。

### 0-5 现有代码入口（开工定位）

- 一体机：`src/main/java/com/mppl/content/tile/TileEntityIntegratedOreProcessor.java`
  - 模块槽/路线、`baseParallelForModule`、`stackParallelFactor`、`stageBatch`、`chooseBatch`、`chemicalInputNeed`、内部/外部罐、9×n+1 输出槽、锁定逻辑都在这里。
  - 当前容量硬编码在常量/建槽/建罐处（外部试剂 3,240,000 mB、内部化学 3,240,000 mB、物品 32,768、输出缓存 4,096 等），2-1 需要整体改为动态公式。
- 模块系统：`content/module/IntegratedModuleSpec.java`、`IntegratedModuleTier.java`、`IntegratedModuleKind.java`、`IntegratedModules.java`、`IntegratedSpeedProfile.java`；物品与提示 `content/item/IntegratedModuleItem.java`；模块配方 `datagen/MPPLModuleRecipeProvider.java`。
- 异步阵列：`content/tile/TileEntityChemicalAsyncProcessor.java`、`TileEntityLargeChemicalAsyncProcessor.java`、`recipe/async/AsyncProcessingConstants.java`、`MPPLConfig.java`。
- GUI/容器：`client/GuiIntegratedOreProcessor.java`、`client/GuiChemicalAsyncProcessor.java`、`inventory/IntegratedOreProcessorContainer.java`、`inventory/IntegratedSlot.java`。
- 注册/资产/语言：`registration/MPPLRegistration.java`、对应物品/方块注册类、`datagen/MPPLBlockStateProvider`、物品模型/语言/GUI provider。
- 兼容/测试：`MPPLCommonEvents.java`、`MPPLClientEvents.java`；本轮遵守用户的“人工验收优先”，不要为了每个新功能扩写一大堆 selftest。

## 1. 大型化学品异步处理阵列性能优化

### 1-1 更名

【决定】用户可见名称：

- 化学品异步处理工厂 → **化学品异步处理阵列**（Chemical Asynchronous Processing Array）。
- 大型化学品异步处理工厂 → **大型化学品异步处理阵列**（Large Chemical Asynchronous Processing Array）。

实现范围：

- 改 `MPPLLanguageProvider` 中两项 block 名称/描述、物品/GUI/创造栏条目、README/模组描述；如有 JEI 名称也同步。
- **保留 registries / NBT / recipe ID**（`*_chemical_asynchronous_processing_factory` 等 ID 不动），避免存档、配方和外部兼容断掉。
- 类名如需清理可在后续破坏性版本再改；本轮只改用户可见文案。

状态（2026-12-28）：已实现显示名更名。修改 `MPPLLanguageProvider`、`README.md`、`neoforge.mods.toml`；registry/NBT/recipe ID/config key 均未变；JEI 分类仍用“化学品异步处理”。

### 1-2 已确认的性能问题

- 环境：`useless_mod`；大型化学品异步阵列，16 级速度升级，名义并行 4,194,304，处理大/多批次时 server TPS 被拖垮。
- 代码计算：
  - `MAX_SPEED_FACTOR = 4,194,304`；
  - 小型：`2^speed`；
  - 大型：再乘 `largeChemicalAsyncSpeedMultiplier(4.0) × max(1, speed)`，所以 speed=16 时约 `2^16 × 4 × 16 = 4,194,304`；
  - `MAX_OPERATIONS_PER_WORKER_TICK = 4,194,304`，每 worker 每 tick 的 `advanceWorker` 循环最多执行这么多次 `completeOperation`；
  - 4 个虚拟 worker 的理论单 tick 操作上限约 16,777,216；每次操作存在化学栈分配、配方/输入查找、罐/节点处理、变更标记等成本，必须限制单 tick 实际工作量。
- `MAX_BATCH_COPIES` 也会在速度高时放大批量，不能让 `speed × batch × worker` 共同爆炸。
- 更正一个容易误读的点：当前 `operationSpeed` 是 `min(MAX_SPEED_FACTOR, speed)/baseTicks`；真正造成每 tick 巨大循环的是 `advanceWorker` 的 `guard < MAX_OPERATIONS_PER_WORKER_TICK` 与 4 worker，而不是仅 `2^n` 一项。

### 1-3 实现方案（按优先级）

1. **P0：单 tick 工作预算**
   - 在机器内增加每 tick 操作预算（配置项，例如 `chemicalAsyncMaxOperationsPerTick`），由本 tick 的 4 个 worker **共享**；`advanceWorker` 返回本 tick 实际完成操作数，预算耗尽立即停止循环。
   - 保留未完成工作和已有 `workerProgress` 语义；不要把进度积累到几百万后突然释放。预算上限应小于理论 `MAX_OPERATIONS_PER_WORKER_TICK`，并把原来的 4,194,304 级 guard 降为受预算控制的保护上限。
   - `tryStartOperation` 仍只负责开工；跨 tick 的进度要能续上。守卫/预算耗尽时不能丢节点、丢输入或重复扣料。
   - 默认真实数值待 profiling；建议先从低量级（例如每机器数百至数千操作/tick 的量级）实测后定配置默认值，不把 4,194,304 留在默认路径。
   - 能量扣费保持“本 tick 开始活跃的 worker”的现行语义，不能因预算截断导致欠费/多扣。
2. **P1：服务器级总预算与公平性**
   - 多台大型阵列同时高速度运行时，只做单机预算仍可能超出服务器能力；需要服务器级预算/令牌桶或按机器份额限流。
   - 建议统一放在 tick 调度层，所有大型异步阵列共用；默认值/算法以 profiling 为准。
   - 需要记录“因预算而暂停”的状态，避免玩家误以为卡住；可在 GUI 显示限流状态。
3. **P2：热路径合并**
   - 对同一计划节点/同一转换的重复操作，尽可能合并为批量数量处理，减少每次 `completeOperation` 的分配与查找；至少消除每操作的日志和冗余对象。
   - 合并时必须保留输入/输出数量、中间体序号、reservation、容量和依赖顺序的精确语义；不能通过改变中间体倍率来“提速”。
   - 若 P2 无法保证完整正确性，P0/P1 限流仍必须先落地，不能带着 TPS 冻结继续拖。
4. **清理/收口**
   - 检查 `MAX_OPERATIONS_PER_WORKER_TICK`、`MAX_BATCH_COPIES`、`MAX_SPEED_FACTOR` 与大型倍率公式的组合；将硬编码改为配置/统一上限，避免高速度直接放大循环。
   - 不改变已知正确的化学品配比/输出；不触碰 0-3 的化学品升级规则。
   - 更名（1-1）与性能改造同轮进行。

**实现状态（2026-12-28）**

- 已实现 P0/P1：配置 `chemicalAsyncMaxOperationsPerTick`（默认 1024，范围 1..1,048,576）是每台阵列每 tick 共享给全部 worker 的操作预算；`chemicalAsyncServerMaxOperationsPerTick`（默认 4096，范围 1..16,777,216）是所有阵列共享的服务器预算，按上一 tick 活跃阵列数计算公平份额并设硬上限，未用份额退回。
- 预算在本 tick 开始时活跃的 worker 间切分；预算不足时轮转起点，避免固定 worker 拿不到操作。预算耗尽时把已有速度进度钳制到 <1，防止之后一次性释放；能量扣费仍按“本 tick 开始时活跃的 worker”计算。
- 机器/服务器限流状态已记录并同步到容器；GUI 进程页在限流时显示“限流/Throttled”。
- 已做 P2 保守热路径收口：`tickWorkers`/`advanceWorker`/`completeOperation` 在单 tick 内复用传入的变体与预算盒，`rebuildReservations`/`intermediateIndexOf` 也改为接受传入变体，减少每操作/每 worker 的变体查询和 `int[1]` 分配；未做同节点批量合并，因为会改变下游优先调度顺序和中间体 reservation 时机。`MAX_BATCH_COPIES` 仍为 4,194,304，单 tick 实际完成数由预算约束。既有大型满速 selftest 探针的灌入份数已缩小到默认预算约 150 tick 可完成的规模（未新增自检框架/断言）。

### 1-4 验收

- 在 `useless_mod` + 16 级速度、大/多批次下，记录 MSPT/TPS，确认 tick 不再被单次循环冻结；1 台/多台大型阵列都要测。
- 同时验证：产物总量、输入消耗、残留、进度、能量扣费和“预算耗尽后继续工作”的正确性；不能以牺牲物料守恒换 TPS。
- 可用配置降低/提高预算，确认实际吞吐、限流状态与配置一致；如果速度升级超过预算能力，GUI 或文档要能解释“当前受限流限制”。
- 不默认扩写 selftest；以手工/基准日志为准，若必须加探针则只保留最小证据，不新增成片测试框架。

## 2. 集成矿物处理系统更新

### 2-1 数值平衡与“伪多线程化”

本节以用户后续给出的《一体机方案改进.md》为准，**旧的“真实/虚拟多线程、每线程独立缓存、2A/2B、管理员 33M 线程”方案全部作废**。

#### 基础数值

- 每个处理模块的 `processes` = 该模块的**基准线程数 P**；模块槽内数量 = **模块安装数 N**。阶段 2 不参与以下全局最小值的计算。
- 全局基准线程数 `P_min` = 当前已安装的非阶段 2 模块中最低的 P；全局模块安装数 `N_min` = 这些模块中最低的 N。P 不受模块数量影响，N 不受模块等级影响。
- 逻辑线程数 `L = P_min × N_min`。它不是真实线程数；机器仍为**单线程多并行的串行批处理**，不创建隐藏线程对象。
- 实际基础并行数：阶段 1/3–10 统一为 `N_min`；阶段 2 完全保持原样（仍按反质子合成模块自身的 processes × 数量）。MEKE STACK/堆叠升级在基础并行上提高并行数，速度档案继续沿用现有逻辑。
- GUI 9×n 输出缓存右侧空白区显示“当前线程:”和“`<L>x`”（分两行显示，保证不越界）。例：P_min=18、N_min=64 ⇒ L=1152。

#### 入口/出口与外部试剂缩放（每次操作）

| 对象 | 缩放 |
|---|---|
| 入口原矿/粗矿/粗矿块（`ItemSource.ENTRY`） | ×L |
| 外部物品试剂（当前为氟石粉，`ItemSource.FLUORITE`） | ×L |
| 外部化学品输入（`ChemicalSource.EXTERNAL`） | ×L（先按化学品升级算，再乘 L） |
| 外部流体输入 | ×L |
| 中间产物物品与中间化学品 | 不缩放 |
| 最终产物（第 10 步物品输出） | ×L |

- M/R 语义与每矿最终产率不变：缩放只把 L 份入口操作压缩成一条逻辑流水线，再在最终出口还原 L 倍产出，不引入隐藏倍率。
- 例：L=18×64=1152 时，入口消耗 1152 个铁原矿，仍得到 325 mB 铁等离子体，经中间链得到 3250 个铁碎块，最终输出 3250×1152=3,744,000 个污浊铁粉；外部试剂相应 ×1152。
- 化学升级对中间体（plasma/dirty slurry/clean slurry 等）的消耗缩放规则保持不变（见 0-3）；进入 `chemicalInputNeed` 的外部试剂才再乘 L。
- “顶罐行为”保留：当 M 或产出过大时，较低阶段/缓存先到容量上限是设计预期，不应通过隐藏倍率绕开。
- 阶段 2 不参与 P_min/N_min 和新的基础并行计算；其反质子合成模块处理逻辑保持原样。外部试剂（包括氟石粉）仍按本节 §L 规定缩放。

#### 缓存容量

- **储罐**：基础值由配置项 `integratedOreTankBaseCapacity` 控制（默认 10000）。内部 plasma/dirty/clean 中间体罐容量 = `10000 × P_min²`；外部试剂罐（6 个化学品罐 + 2 个流体罐）容量 = `10000 × P_min² × N_min`（匹配外部试剂消耗的 L 缩放）。
- **所有物品槽**容量按 P_min 分档：1–9 ⇒ 64；11/12 ⇒ 512；13/14 ⇒ 1024；15/16 ⇒ 2048；17/18/19 ⇒ 4096。模块槽固定 64，不参与缩放。
- 矿物入口槽和全部 `9*n+1` 个输出缓存槽在 P_min 档位容量上再乘 `N_min`。氟石粉槽和中间产物槽只按 P_min 分档。
- 外部试剂罐仍是一套共享罐，容量在 `10000 × P_min²` 基础上再乘 `N_min`（匹配外部试剂消耗的 `L=P_min×N_min` 缩放）；内部中间体罐只按 `10000 × P_min²`。容量随模块配置动态计算，不做真实每线程缓存。
- 已实现动态物品槽上限与动态化学品/流体罐容量，避免模块变更时重建罐对象/丢失库存；已有内容超过新容量时不会被主动删除（只会限制继续注入，后续按当前容量使用）。

#### 管理员级操作协议

【决定】彻底删除：

- 删除物品注册、`IntegratedModules` 目录项、`ADMIN` 模块 kind、`ALL_STAGES` 阶段、管理员专属名称颜色/逻辑、生成语言与物品模型、源贴图纹理。
- 不再有管理员模块配方或 P=19 的 `standard_processes` 特例；P=19 仍可由 EM 高等级工厂模块自然取得。
- 不做旧存档迁移：旧存档里的该物品及其模块槽内容会失效/丢失；后续不计划恢复（用户已确认意义不大）。

#### 代码落点（当前实现）

- `TileEntityIntegratedOreProcessor`：
  - `getStandardProcesses()` / `getMinimumModuleCount()` / `getLogicalThreadCount()`；
  - `baseParallel(stage)`：非阶段 2 返回 N_min，阶段 2 保留原模块口径；
  - `itemInputNeed`、`fluidInputNeed`、`itemOutputPerOperation`、`chemicalInputNeed` 集中处理 L 缩放；
  - `DynamicChemicalTank` / `DynamicFluidTank` 与动态物品槽容量；
  - `integratedOreTankBaseCapacity` 配置读取。
- `IntegratedSlot` 增加动态 `IntSupplier` 容量重载；`MPPLConfig` 增加储罐基础容量配置；`GuiIntegratedOreProcessor` 增加当前线程标签。
- 模块目录/注册：`IntegratedModuleKind`、`IntegratedModuleStage`、`IntegratedModuleSpec`、`IntegratedModules`、`MPPLRegistration`、`MPPLModuleRecipeProvider`、`MPPLLanguageProvider` 及资源文件已同步删除管理员协议。
- 模块验收旧断言已调整：模块总数由 167 变为 166；模块 A/B 配方数仍为 166/153（管理员协议原本无配方）。阶段 6 洗涤自检期望改用 N_min 基础并行和 L 缩放。

#### 验收口径

- P_min/N_min 分别取全局最低，模块数量/等级互不影响；阶段 2 不参与。
- 在 L>1（如各阶段 64 模块、不同 P_min）时，入口矿石/外部试剂与最终产物按 L 精确缩放；中间产物数量、化学品升级规则、M/R 与每矿产量正确。
- 各等级物品槽/罐容量符合公式；动态模块增删后 GUI/机器读取一致；从旧存档加载不丢已有高容量内容。
- 管理员协议物品及资源/配方/创造栏项完全不存在；模块目录数为 166。
- 用户人工验收；不扩写 selftest。已知限制：已有库存超过新容量时按当前容量显示并禁止继续注入。

### 2-2 吞吐可视化面板

【决定】新增一个位于一体机 GUI 的只读诊断页/面板，入口与现有“模块/机器视图”同一套 UI 切换机制，不额外开一个方块。

建议内容：

- 顶部：路线起止阶段、目标矿、当前 M/R（倍率/配比）与最终预期产物数。
- 每阶段：实际基础并行（阶段 1/3–10 为 N_min，阶段 2 为其模块自身并行）、STACK/堆叠升级后的并行、当前 batch 数量、所需 tick、单位时间理论操作数；显示 P_min/N_min/L 及阶段 2 的独立口径。
- 当前瓶颈原因：输入物品不足、化学品不足、水不足、输出槽满、能量不足、批量/缓存上限、被限流（异步阵列）。
- 缓存：P_min 档位容量、N_min 入口/输出加成、当前存量；显示当前逻辑线程 L 与伪多线程缩放。
- 能量：当前每 tick 消耗与每操作等效能耗（若能稳定计算）。
- 订单队列当前/下一个目标（与 2-3 联动）。

实现要点：

- 瓶颈原因不能靠客户端重复模拟；应让服务端在 `chooseBatch`/阶段检查处产出 **BatchDecision（batch 上限 + 限制原因）** 或等价诊断数据；`chooseBatch` 的返回值不能改变执行语义。
- 快照在服务端生成，建议只在打开面板或数据变化时同步，周期性刷新上限要低（例如每 20 tick 或状态变化时），不要每帧/每 tick 发大包。
- 面板数据为展示用，不能改变 tick 实际运行结果；诊断/网络错误不得阻断机器运行。
- 不创建任何真实线程或逐线程缓存；只展示全局数值与当前缩放。
- 与存储/液体化学品 tooltip 复用格式化工具，避免大数溢出。
- 若新增网络 payload，沿用项目现有 payload/注册方式；不要把复杂对象放进 ContainerData。
- 人工验收：在缺料、输出满、能量不足、正常运行、L>1、STACK 升级等状态下看到的原因与实际行为一致。

### 2-3 矿物订单队列

【已拍板 MVP】

- **订单存储**：一体机内增加 **9 个订单槽**（FIFO）。每槽存真实物品栈（原矿/粗矿/粗矿块，沿用现有目标识别与配方缩放规则）；一槽的一叠就是一张订单，数量取槽内数量。订单槽容量按 2-1 入口矿槽同口径：**P_min 分档 × N_min**。
- **执行**：第一张非空订单作为当前目标；当前订单的 item 消耗完、无 plan/stageBatch、所有内部缓冲清空后，才按 FIFO 推进到下一张。切换目标期间绝不混矿/混中间体；当前订单未清空时不得启动不同目标。
- **模块**：沿用现有“模块放一次、对所有非阶段 2 矿石通用”的模型。目标切换不改变模块/等级/L；不需要为订单重装模块。阶段 2 不在本轮改动。
- **锁定/防丢**：订单槽内容进入 `hasBuffers`/模块锁策略（队列非空且会改变缓存/线程时禁止拆装模块），但“目标完成判定”区分订单队列与流水线内部缓冲。机器被拆除时订单物品按现有掉落逻辑保留，不得吞物品。
- **自动化**：已决定新增**独立的订单输入 IItemHandler/端口**（不是只靠玩家手动填当前矿物输入槽，也不复用现有矿石输入口）；具体端口位置随多块结构落地，现有矿物输入语义不变。
- **UI**：现有 GUI 增加“订单”页/按钮显示队列、顺序和当前订单；支持查看/取出尚未开始的订单；首版**不做**拖拽重排、跳过当前订单、取消/批量设定数量。主视图仍只有一个线程视图。
- **替代实现**：ghost 目标+数量方案不采用。
- 实现细节（订单槽到现有矿物处理输入的内部转移/当前订单消费路径、订单页按钮布局）在实现时按现有多块结构落地，不再作为用户开放项。

## 3. QoL

### 3-1 Void Gauge Dropper（虚空滴管）

- 【已拍板】点击（普通点击/右键）罐体即销毁该罐当前全部内容，语义等同 dump/排空整罐，不是只销毁一份；Shift+点击同样保持排空整罐语义，不复制、不残留。
- 【已拍板】同时支持化学品和流体；物品自身不长期保存内容；与普通 Gauge Dropper 同时存在时点击分派不串。
- 【已拍板】配方 `crafting_shapeless`：`mekanism:gauge_dropper` + `minecraft:cactus`；创造栏位置在 **tungstensteel casing（钨钢机壳）之后**。
- 实现：新建 `VoidGaugeDropperItem extends ItemGaugeDropper`，保证 Mekanism 的 `GuiTankGauge`/`GuiTankBar` 识别为 `ItemGaugeDropper`。优先提供接收即丢弃的 sink chemical/fluid capability；若替换继承能力风险过大，再退回保留原能力并在服务端清空内容。实现前用 10.7.19.85 字节码确认 capability/附件的实际注册点。
- 验收：化学槽/流体槽普通点击、Shift 点击、右键点击均销毁整罐；无复制、无残留、无辐射异常；创造栏位置正确；与普通 Gauge Dropper 同时存在时不串行为。

### 3-2 大型化学清洗机

- 【已拍板】新机器，**3×3×3** 结构/包围盒，控制器 + bounding 沿用现有大型异步阵列机制/几何；控制器的 capability 至少包含流体输入罐、化学品输入罐、化学品输出罐、能量。**2026-12-28 优化轮改为带容器物品槽**：液体容器输入/输出（参考原版化学清洗机 180,71/180,102）、化学品输出容器（152,56）、能量物品槽（152,14）；GUI 含能量页签、进度箭头（JEI 可点击）、WASHING 催化剂；端口固定为四口：左面正中液体输入、右面正中化学品输入、背面底部中心能量输入、正面底部中心化学品输出，其余面不暴露接口；六面占位贴图统一为 `machine_top_simple`。创造栏位于大型化学品异步处理阵列之后。
- 处理对象：Mekanism `washing`（`FluidChemicalToChemicalRecipe`，`MekanismRecipeType.WASHING`），即液体+化学品→化学品；不引入自定配方类型。当前本模组生成的 `processing_native/<ore>/slurry/clean.json` 示例是 1 mB dirty + 5 mB water → 1 mB clean。
- 【已拍板】数值照抄 MekMM 大型化学灌注器（`com.jerry.meklm.common.tile.machine.TileEntityLargeChemicalInfuser`）：能量 usage=100 J/t、storage=4,096,000 J；效率 `baseOperations = 4 × max(1, speed)`、`baselineMaxOperations = 2^speed`，上限取两者乘积（speed 16 时 4,194,304），由 Mekanism `CachedRecipe` 批量结算；**不使用 L/线程方案**；**不支持 STACK/堆叠升级**。
- 储罐：流体输入 5,000,000 mB、化学品输入 5,000,000 mB、化学品输出 10,000,000 mB；不新增容器物品槽。
- 【已拍板】配方：沿用 [large_chemical_asynchronous_processing_factory.json](../src/main/resources/data/mekanism_processing_line_extension/recipe/large_chemical_asynchronous_processing_factory.json) 的形状，仅把右侧 F 位的 `mekmm:ultimate_max_chemical_tank` 换成 `mekanism:ultimate_fluid_tank`，输出本机器。
- 【已拍板】不启用会缩放中间浆液消耗的化学品升级；按 0-3，中间体按配方原量（初版可不接受 CHEMICAL 升级）。
- 验收：3×3×3 外观/碰撞/相邻方块；dirty slurry+水→clean slurry 物料守恒；不同速度升级吞吐与 `4×max(1,speed)×2^speed` 公式一致且无 TPS 冻结；多台/管道/能量交互；与 MekMM 化学清洗工厂对比每线程缓存与持续吞吐；创造栏/配方/掉落/模型无缺失。

### 3-3 一体机通用模块（阶段 2 除外）

【已拍板，2026-12-28】模块数量与结构最终改为 **31 个**，删除全部 153 个阶段专用工厂模块：

| 类别 | 数量 | 说明 |
|---|---|---|
| 阶段 2 反质子 | 4 | `antiproton_synthesis_module_1..4`，保持不变 |
| 原型模块 | 9 | 现有 9 个单机/阶段模块，物品 ID 与配方不变；显示名改为「原型<type>模块」（如「化学溶解室模块」→「原型溶解模块」） |
| 通用单机模块 | 1 | 无等级，基础线程 1，覆盖除阶段 2 外全部阶段 |
| 通用升级版 | 17 | 映射工厂等级：基础 3/5/7/9、EM 11/13/15/17/19、MEKE 11/13/15/17、EME 12/14/16/18；覆盖除阶段 2 外全部阶段 |

- 删除 153 个 `<tier>_<stage>_module` 物品及其模型/贴图/语言/注册项，以及原有 153 条 A + 153 条 B 模块配方。旧存档中这 153 种物品及其模块槽内容失效，不做迁移。
- 9 个原型模块保留原单机机器配方（9 条 A 配方）和物品 ID；仅显示名按「原型<type>模块」修改。
- 【决定】**9 个原型模块无序合成 9 个通用单机模块**；无逆向配方。这是通用模块树的根，不提供旧的“9 个阶段模块 → 9 个同等级通用模块”转化（153 个阶段模块已删除）。
- 【决定】18 个通用模块 = 1 个通用单机模块 + 17 个等级升级版；通用单机模块是基础等级（基础线程 1）的根，17 个升级版通过 §3-4 的两条升级线获得。
- `IntegratedModuleSpec`：删除 `FACTORY` kind，保留 `SINGLE`、`ANTIPROTON`，新增 `UNIVERSAL`；UNIVERSAL 的 `stage` 不绑定单一阶段，`appliesTo(stage)` 仅排除阶段 2；UNIVERSAL 可带 tier（17 个）或不带 tier（通用单机 1 个）；`nameColor` 对带 tier 的通用模块沿用等级颜色，通用单机默认白色。
- 注册门控：基础等级通用模块始终注册；EM/MEKE/EME 通用模块沿用 `IntegratedModuleTier.isAvailable()` 来源模组门控。
- `IntegratedModules.ICON_ID` 不能再指向被删除的 `basic_leaching_module`，改指向保留的通用模块（实现时选择通用单机模块或基础通用模块）；“处理模块”创造栏保留，顺序默认为：通用单机 → 17 个等级通用（按等级顺序）→ 9 个原型（按阶段 1、3–10）→ 4 个反质子。
- 资源：9 个原型仅改语言名称；18 个通用模块新增模型/贴图/语言（复用模块等级 LED/颜色机制，但要有可区分的通用标识）；删除 153 个阶段工厂模块的生成资源。
- 配方计数验收：模块物品 **31**；模块配方 **48** = 9 原型 + 4 反质子 + 1 通用单机转化 + 17 一般升级线 + 17 安装器升级线（§3-4）。旧的 A/B 配方计数 166/153、319 总配方断言全部替换。§2-1 的 L/P_min/N_min 与阶段 2 口径不变。

### 3-4 通用模块的两条升级线

【已拍板，2026-12-28】17 个等级升级版同时有**一般升级线**和**安装器升级线**两条获取路径，产物相同、配料不同。

**安装器升级线（17 条，全部 shapeless）**

- 基础四级安装器确实存在（Mekanism 10.7.19.85 实测）：`mekanism:basic_tier_installer`（fromTier null）、`advanced_tier_installer`（BASIC→ADVANCED）、`elite_tier_installer`（ADVANCED→ELITE）、`ultimate_tier_installer`（ELITE→ULTIMATE）。
- 链路：
  - 通用单机 + `basic_tier_installer` → 基础通用
  - 基础 + `advanced_tier_installer` → 高级；高级 + `elite_tier_installer` → 精英；精英 + `ultimate_tier_installer` → 终极
  - 终极 + `evolvedmekanism:overclocked_tier_installer` → 超频 → 量子 → 致密 → 超阈限 → 创造（依次用 quantum/dense/multiversal/creative 安装器；EM 安装器 fromTier 已核对：ULTIMATE→OVERCLOCKED 起）
  - 终极 + `mekanism_extras:absolute_tier_installer` → 绝对 → 至尊 → 寰宇支配 → 悖论无限（依次用 supreme/cosmic/infinite 安装器）
  - 终极 + `emextras:absolute_overclocked_tier_installer` → **绝对超频** → 至尊量子 → 宇宙致密 → 无限多元（依次用 supreme_quantum/cosmic_dense/infinite_multiversal 安装器）。**EME 安装器线的起点按用户指定为 ULTIMATE → ABSOLUTE_OVERCLOCKED**。
- 每条都是“上一级通用 + 目标等级安装器”1:1 产出；安装器按合成材料消耗；附加源模组 loaded 条件；阶段 2 不参与。
- 说明：MEKE `absolute_tier_installer`、EMExtras `absolute_overclocked_tier_installer` 的 fromTier 为 null（游戏内右键机器升级不可用），但作为我们的合成材料不受影响；EME 一般线使用双前驱（见下）。

**一般升级线（17 条，shaped，照抄旧工厂升级配方）**

- 把旧模块配方 B 中的上一级阶段模块替换为通用模块，材料表、图案和源模组条件照抄：
  - 通用单机 → 基础 → 高级 → 精英 → 终极（basic/infused/reinforced/atomic 合金 + 电路 + 铁/锇/金/钻石）。
  - 终极 → 超频 → 量子 → 致密 → 超阈限 → 创造（EM 各级材料表；创造使用 creative 合金/电路 + 下界之星）。
  - 终极 → 绝对 → 至尊 → 寰宇支配 → 悖论无限（MEKE 各级材料表）；悖论无限沿用旧的 `IPJ` 特殊图案（钚/钋颗粒）。
  - EME 四条为双前驱配对（**不是** EME 内部逐级）：绝对+超频→绝对超频、至尊+量子→至尊量子、寰宇支配+致密→宇宙致密、悖论无限+超阈限→无限多元；材料表照抄旧 EME 模块 B（radiance/thermonuclear/shining/spectrum 合金 + 对应电路 + EM 侧合金 + 钢机壳）。
- 基础四级同时有 shaped 一般线和基础安装器线；EM/MEKE/EME 的 13 个等级同时有材料线和安装器线。
- 两条线合计 34 条升级配方（17 + 17）；通用模块配方总数 35 = 1 转化 + 17 一般 + 17 安装器（加上原型 9、反质子 4，共 48 条模块配方）。

### 3-5 GuideME 游戏内引导

- 【已拍板】独立 Guide 物品作为打开入口；GuideME 采用 **optional** 依赖（compileOnly / 软联动），缺少 GuideME 时物品不注册或隐藏，不阻塞模组加载/其它功能。
- 内容目录 `src/main/resources/assets/mekanism_processing_line_extension/guide/`；用户自己写 `index.md` 等页面。Guide ID 建议 `mekanism_processing_line_extension:guide`，folder `"guide"`；实现时按 GuideME 21.1.22 API 核对。
- 【已拍板】Guide 物品放主创造栏末尾，仅创造获取，不做合成配方（若后续需要配方由用户另行指定）。
- 接入代码与 GuideME 类引用隔离在客户端/软依赖类；不因内容未完成阻塞其它功能。

## 4. 实施顺序、验证与发布

建议依赖顺序（2026-12-28 更新）：

1. 依赖窗口已拍板后移并保持基线（不再等待）；§1-1 更名、§1 P0/P1 已实现，P2 热路径合并待做；
2. §2-2/§2-3（依赖 §2-1）；
3. §3 QoL：模块重构（§3-3/§3-4，31 模块 / 48 配方）、大型清洗机、虚空滴管、GuideME（彼此可并行，注意共享注册表/创造栏/语言/数据生成冲突）；
4. 完整构建、人工验收、版本发布。

验收/发布规则：

- 构建与资源：改完 Java 后先编译；改注册/物品/语言/配方后按项目流程运行 datagen，检查 `src/generated/resources`、模型、语言、配方数和条件；不能只改语言 key 不改生成资源。
- 用户人工验收优先，不扩大 selftest 自动化范围；只保留必要的最小诊断/日志。
- 只有用户确认功能后才把版本改为 `1.1.0`（`build.gradle.kts` 与 `neoforge.mods.toml` 同步）；版本变化后部署前把旧活动 jar 改名 `.disabled`，保留 `.bak`；不擅自打 tag、不 force push。
- 当前版本已按用户指令提升为 `1.1.0`；本轮已按用户指令 commit/push（未打 tag）。提交规则沿用现有安全推送脚本；不把 `build/`、`run/`、`logs/`、临时脚本/世界带进提交。
- README 保持极简，只在已有功能列表时短句补充；不要因本轮版本号或内部设计批量改写历史文档。
- 构建后默认部署到两个测试实例（WSQbeta、`1.21.1-NeoForge_21.1.268`）；部署前确认游戏未占用 jar，旧活动 jar 改名 `.disabled` 并保留 `.bak`，核对实例内大小/SHA。

## 5. 已确认决定与剩余实施项

已确认（2026-12-28，用户答复）：

- 兼容性：后移，保持当前基线（Mekanism 10.7.19.85 / MekanismGenerators 10.7.19.85 / MEKE 1.4.1 / EMExtras 1.2.2 / EM 1.3.0-fix3）；本轮不升级 Mekanism，不处理 MEKE 1.4.2 + EMExtras 1.2.2；1.1.0 不声称支持该冲突组合。
- §1 顺序：先做 §1；本轮已实现 §1-1 更名、§1 P0/P1（默认每机器 1024、服务器 4096 操作/tick，均可配置）和 P2 保守热路径收口；同节点批量合并未做，需在不改变下游优先调度/reservation 时机的前提下另行设计。
- 模块：31 个 = 4 反质子 + 9 原型 + 1 通用单机 + 17 通用升级版；删除 153 个阶段工厂模块及其配方/资源；9 原型 → 9 通用单机（无逆向）；没有旧的 9 阶段模块 → 通用转化。
- 通用升级：一般升级线 17 条（照抄工厂升级；EME 四条双前驱；基础四级 shaped）+ 安装器升级线 17 条（含基础四个 Mekanism 安装器；EME 安装器线根为 ULTIMATE→ABSOLUTE_OVERCLOCKED）；共 48 条模块配方。
- 订单队列：9 个真实物品 FIFO 槽；独立订单输入 IItemHandler/端口；容量 P_min 分档 × N_min；查看/取出未开始订单；无重排/跳过/取消；切目标前清空当前订单、plan/stageBatch 和全部内部缓冲；不混矿；阶段 2 不变。
- 虚空滴管：点击销毁该罐全部内容（dump 语义），支持化学品+流体，物品不存内容；配方 `mekanism:gauge_dropper` + `minecraft:cactus` shapeless；创造栏在钨钢机壳后。
- 大型化学清洗机：3×3×3；照抄 MekMM 大型化学灌注器能量/效率/5M/5M/10M 罐；无 L/线程、无 STACK；配方 = 大型异步阵列配方 F 位改 `mekanism:ultimate_fluid_tank`；创造栏在大型异步阵列后；不启用化学品升级缩放中间浆液。**2026-12-28 优化轮新增**：四个容器/能量物品槽、能量页签、进度/JEI、WASHING 催化剂、四固定端口、六面 `machine_top_simple` 占位贴图；液体容器槽仅加在 18 台浸出系列，其他工厂系列不加；一体机外部罐容量缩减时自动裁剪化学品/流体溢出（不裁剪物品槽）；所有机器界面加能量页签；浸出系列液体槽放在右侧页签区域且不拓宽 GUI；一体机订单/诊断隐藏能量物品槽；大型清洗机与大型异步阵列移除侧面/传输配置页签，本模组机器界面移除 Invtweaks 整理/堆叠按钮。
- GuideME：独立 Guide 物品、optional 依赖、内容目录 `assets/mekanism_processing_line_extension/guide/`、主创造栏末尾、仅创造获取、无合成配方；缺少 GuideME 时物品不注册或隐藏，不阻塞模组加载/其它功能。本轮实现为始终注册物品、仅在 GuideME 可用时加入主创造栏，点击时提供缺失提示。
- 实现顺序：§1 → §2-2/§2-3 → §3（模块重构/清洗机/滴管/GuideME 可并行）。
- 版本/推送：当前为 `1.1.0`；用户已确认完整功能并指示 bump/commit/push，本轮已执行该发布动作（未打 tag）。构建后默认部署两个测试实例。

本轮已完成（2026-12-28）：

1. §2-2 吞吐可视化面板；§2-3 9 槽 FIFO 订单队列。
2. §3-3/§3-4 模块重构（31 模块 / 48 条模块配方）。
3. §3-1 虚空量规滴管、§3-2 3×3×3 大型化学清洗机、§3-5 GuideME。
4. 完整 `compileJava` / `runData` / `build`，两个测试实例部署。
5. 用户验收机器功能后完成 2026-12-28 优化轮（7 项 UI/容量/贴图/端口修复），bump 1.1.0 并部署两个实例。
6. 用户验收 1.1.0 后反馈 3 项遗漏：显示名、JEI WASHING 催化剂、一体机正面端口；已在 1.1.0-fix 修复、部署并发布。

剩余实施项（非用户开放问题）：

1. §1 P2 的“同节点批量合并”未做（已完成保守热路径收口）；若验收要求继续，需要在不改变下游优先调度与中间体 reservation 时序的前提下单独设计。
2. 人工验收 1.1.0-fix 的 3 项修复；测试实例已部署但本轮未启动游戏/未跑 selftest。
3. 1.1.0 与 1.1.0-fix 发布动作均已按用户指令执行（版本号、commit、push；未打 tag）。

---

参考：原始取舍见用户 `1.1.0更新计划.md`；一体机最新机制见用户 `一体机方案改进.md`（本文件 §2-1 已按此替换）；M/R 语义、缓存设计取舍、兼容性历史和压缩提案背景见 `docs/future-update-plan.md`；1.0.0-fix1 的集成机物料守恒/化学品升级/发布复盘见技能项目状态文件与当前源码。
