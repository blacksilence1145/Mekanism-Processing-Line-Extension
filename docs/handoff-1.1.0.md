# 1.1.0 更新任务交接（规划与实现规格）

> 输入：`C:\Users\a\Desktop\1.1.0更新计划.md`（用户取舍后的 1.1.0 范围）+ `docs/future-update-plan.md`（技术补充）+ `C:\Users\a\Desktop\一体机方案改进.md`（§2-1 权威口径）。
> 基线：`1.0.0-fix1`，commit `6c8980b`；当前版本 **`1.0.2`**。
> 状态：**§2-1 已按《一体机方案改进.md》实现并完成用户人工验收**；验收后补充外部试剂储罐再加 `N_min`。已通过 compileJava/build，jar 为 `build/libs/mekanism_processing_line_extension-1.0.2.jar`（3,074,470 B，SHA-256 `53A69ACFF08B9D8CDF1E2CCCB4ECA62FE9A41049DA997F6ED834A6778FF3E137`），已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268` 两个实例。版本号已 bump 到 `1.0.2`；按用户要求暂不 push，后续与 1.1.0 一起推送。§1、§2-2、§2-3 与 §3 仍按后续实施。
> 协作约定：用户人工验收优先，非必要不扩写 selftest；用户明确版本号和 push 指令后再执行发布动作。
> 范围外：用户本次未选择的“通用压缩物品/压缩缓存”仍留在 `docs/future-update-plan.md` §5 作为后续提案，**1.1.0 不做**；不要在本轮重新引入。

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

【待确认】1.1.0 的兼容性窗口必须单独拍板，不能顺手把全部依赖一起升级。

- 当前已知可用全环境（WSQbeta）：Mekanism 10.7.19.85、MekanismGenerators 10.7.19.85、MEKE 1.4.1、EMExtras 1.2.2、EvolvedMekanism 1.3.0-fix3。
- 已知问题：MEKE 1.4.2 把方法名改成了 `mekextras$...`，EMExtras 1.2.2 仍引用旧的 `mekanism_Extras$...`，组合会出严重兼容问题；该冲突在当前模组源码中不直接引用，属于上游组合阻断。当前全环境仍停留在 MEKE 1.4.1 + EMExtras 1.2.2。
- 用户提到 Mekanism / MekanismGenerators 已更新；必须**单独**先验证新 Mekanism/Generators，再验证 MEKE 1.4.2，最后规划 EMExtras。不要三项一起升。
- 建议测试矩阵：
  1. Mekanism-only，无 MEKE/EM/EMExtras；
  2. Mekanism + MEKE（分别测 1.4.1 / 1.4.2）；
  3. 全环境：MEKE 1.4.1 + EMExtras 1.2.2（当前已知可用）；
  4. 若上游仍无修复，1.1.0 对外只声明已知可用组合，不声称支持 MEKE 1.4.2 + EMExtras 1.2.2。
- 1.1.0 的新功能依赖 STACK 升级、Tier Installer 和 GuideME 可选联动；新增依赖要有可选/缺失保护，缺模组时不能崩。
- GuideME 当前不在项目 `libs`/构建依赖中；实例已有 `guideme-21.1.22.jar`。若要接入，需明确是 optional dependency 还是 compile-time 硬依赖（建议 optional）。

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

【推荐 MVP，部分待确认】本题范围较大且用户原计划未指定提交方式，先给一套可落地的最小方案：

- **订单存储**：在一体机内增加小型 FIFO 订单区（建议 9 个订单槽；是否额外增加/可配置由用户确认）。每个订单槽存**真实物品栈**（原矿/粗矿/粗矿块，沿用现有目标识别与配方缩放规则）；一个槽的一叠就是一张订单，数量取槽内数量。
- **执行**：第一张非空订单作为当前目标；当前订单的 item 消耗完、无 plan/stageBatch、所有内部缓冲清空后，才按 FIFO 推进到下一张。切换目标期间绝不混矿/混中间体；当前订单未清空时不得启动不同目标。
- **模块**：沿用现有“模块放一次、对所有非阶段 2 矿石通用”的模型。目标切换不改变模块/等级/L；因此不需要为订单做模块重装。阶段 2 不在本轮改动。
- **锁定/防丢**：订单槽内容进入 `hasBuffers`/模块锁策略（至少禁止在队列非空且会改变缓存/线程时拆装模块），但“目标完成判定”要区分“订单队列”与“流水线内部缓冲”，否则永远切换不了。机器被拆除时订单物品按现有掉落逻辑保留，不得吞物品。
- **自动化**：现有矿物输入端口只接当前输入槽；订单槽需要明确暴露方式。推荐新增独立的订单输入 IItemHandler/端口，或让现有输入端口按明确规则填订单区；不能靠“玩家手动把不同矿石塞进当前输入槽”来伪装队列。具体端口/能力暴露方式需确认。
- **容量**：新增订单槽是机器物品槽，需明确是否沿用 2-1 的 P_min 档位容量/是否受 N_min 加成；它是共享订单区还是机器额外缓存，需用户确认后实现，不能默默给天文数字容量。
- **UI**：在现有 GUI 增加“订单”页/按钮显示队列、顺序和当前订单；主视图仍只有一个线程视图。至少支持查看/取出未开始订单；是否支持拖拽重排、批量设定数量、跳过当前订单需要用户确认（跳过当前订单必须先把内部残留处理完/安全排空，不能直接换目标）。
- **替代实现**：另一种是“只存目标类型+数量（ghost order），实际矿石仍由外部输入”，好处是订单可设大数量、无新物品槽容量；坏处是自动化物流复杂、玩家需要持续匹配供料。若用户选择此方案，需补订单添加/数量编辑/供料匹配的 UI 与 API。
- **实现前待确认**：订单槽数量/容量、自动化入口、是否实物品 vs ghost、是否需要优先级/重排、订单能否取消。

## 3. QoL

### 3-1 Void Gauge Dropper（虚空滴管）

- 物品行为：与 Mekanism Gauge Dropper 类似的交互，但吸入的化学品/流体直接销毁，不长期保存。必须让 Mekanism 的 `GuiTankGauge`/`GuiTankBar` 识别为 `ItemGaugeDropper`（现有 GUI 通过 `instanceof ItemGaugeDropper` 分派 FILL/DRAIN/DUMP 动作），因此**必须继承/继承等效的 ItemGaugeDropper 类型**，不建议另起普通 Item。
- 技术实现建议：
  1. 新建 `VoidGaugeDropperItem extends ItemGaugeDropper`；
  2. 先查清 10.7.19.85 中 ItemGaugeDropper 的化学品/流体 capability 附件注册方式；最优是提供一个**接收即丢弃的 sink chemical/fluid capability**，这样普通点击（FILL_DROPPER）直接销毁，且不会真正存储。
  3. 若替换/覆盖继承来的 capability 风险过大，可退而求其次：继承后保留原能力，并在服务端每 tick/transfer 后清空该类物品的化学/流体内容。该方案必须保证填装→清空不跨 tick 留下可见内容、物品被丢在地上/放在别的容器里也不会长期保住内容。
  4. Shift+点击罐子原本就会走 DUMP_TANK（排空整个罐）；new item 不应破坏这个语义。普通点击/右键的交互结果按用户最终期望确认：是“只把所吸的一份销毁”还是“一次点击排空整罐”。
- 贴图/模型/语言、创造栏位置：位于 **tungstensteel casing（钨钢机壳）之后**；需要改创造栏物品注册顺序与 item model/lang。
- 配方：`mekanism:gauge_dropper` + `minecraft:cactus`，`crafting_shapeless`。确认是否支持流体；用户写“化学品”，建议同时支持化学品/流体并在 tooltip 说明，若只销毁化学品则只提供 chemicals sink。
- 验收：在 Mekanism 化学槽/流体槽上普通点击、Shift 点击、右键点击；化学品/流体被销毁且不复制；物品无残留/无辐射异常；创造栏位置；与普通 Gauge Dropper 同时存在时 GUI 点击行为不串。

### 3-2 大型化学清洗机

- 新机器，用户明确要求 **3×3×3 结构/包围盒**；用于下游解决 MekMM 化学清洗工厂“每线程输入输出缓存过低”的问题；创造栏位置在大型化学品异步处理阵列之后。
- 处理对象：Mekanism `washing` 配方类型（`FluidChemicalToChemicalRecipe`，`MekanismRecipeType.WASHING`），即液体+化学品→化学品的清洗配方；不引入自定配方类型。当前本模组生成的 `processing_native/<ore>/slurry/clean.json` 示例是 1 mB dirty + 5 mB water → 1 mB clean，没有物品输入/输出。
- 结构/能力建议：
  - 3×3×3 外壳，控制器 + 包围块沿用项目大型异步阵列的 bounding 机制/几何方式；控制器位置和端口按现有大型机器规范，不要另造一套。
  - 控制器的 capability：至少水/液体输入罐、化学品输入罐、化学品输出罐、能量；无需物品输入/输出槽（配方为 fluid+chemical→chemical）。
  - 端口：明确至少一个 fluid input、一个 chemical input、一个 chemical output 和能量入口；具体朝向在实现前按模型和现有端口体系确认。
  - GUI：可复用/仿照化学清洗机/大型机器的输入罐、输出罐、进度、能量和升级槽；支持 dump。
  - 配方合成表用户写“待定”，未给出前/后不要凭空定；机器注册、创造栏、掉落/模型/语言可先做，配方等确认。
- 速度/线程数值【待确认】：
  - 用户指出洗涤已有 `2^n` 特殊速度公式；若再套“小机器→大机器”的基础吞吐倍数，数值可能过高/带来性能问题，所以具体线程数和基础吞吐待定。
  - 建议实现为配置/常量占位：固定线程数 `L`，每线程速度按 `2^speedUpgrades`，**初版不要再额外叠加**通用“大型倍率”（例如大型异步阵列的 `4 × speed` 基础操作数），除非数据审计证明需要。
  - `L`、每 tick 实际工作预算、合成配方/造价、能量消耗都必须在 MR/化学计量不变量下实测后定；防止 2^n 直接让单机循环冻结。
  - 洗涤机的输入化学品（污浊浆液）属于中间产物时，化学品升级不得减少其消耗（见 0-3）；建议该机器不启用会缩放中间浆液消耗的化学品升级，或用与 0-3 相同的“external only”逻辑（机器需能区分来源，最简单的选择是不接受化学品升级对配方输入的缩放）。此点需用户确认。
- 验收：3×3×3 外观/碰撞/相邻方块；输入 dirty slurry+水输出 clean slurry 的物料守恒；不同速度升级下吞吐与 2^n 公式一致且不触发 TPS 崩溃；多台机器/管道/能量交互；与 MekMM 化学清洗工厂对比每线程缓存与持续吞吐；创造栏/配方/掉落/模型无缺失。

### 3-3 一体机通用模块（阶段 2 除外）

- 【决定/待确认】建议先注册 **每个现有工厂等级 1 个通用工厂模块**（17 个等级：BASE 3/5/7/9 + EM + MEKE + EME 各线）；每个通用模块：
  - 可通过 `IntegratedModuleSpec` 新 kind（例如 `UNIVERSAL`）加专用“全阶段（除阶段 2）”表示；`appliesTo(stage)` 排除阶段 2。管理员协议已被删除，不再作为全阶段模块保留。
  - 在任意非阶段 2 模块槽可放；阶段 2 仍只接受反质子合成模块。
  - 速度档案需按实际槽位自适应：第 6 步 `WASHING_2N`，其余 `GENERIC`（复用 `IntegratedSpeedProfile.ADAPTIVE`/解析函数）。
  - 线程/并行、等级名称颜色、可注册时机门控与对应工厂等级一致；不绑定 `ExtractingTier` 方块体系。
  - 工具提示阶段显示“全部阶段（第二阶段除外）”，基础线程显示每模块线程数，速度显示“自适应”；需新增各 tier 名称、模型、贴图、创造栏条目。
  - 注册时机：EM/MEKE/EME 等级沿用现有的模组可用性门控；源模组不在时不注册对应等级物品/模型/配方。
- 等级范围：建议只做**工厂等级线**的 17 个通用模块；单机模块（9 个）没有等级概念，是否也要对应“通用单机模块”【待确认】。用户原话“一一映射目前的模块等级体系”暂按等级线理解。
- 转化配方：对每个等级，输入该等级的九个阶段专用模块各 1（阶段 1、3、4、5、6、7、8、9、10），`crafting_shapeless` 输出 **9 个同等级通用模块**（原始 1:1 总量保持）；仍需按等级添加源模组条件。阶段 2 反质子模块不参与。
- 创造栏：所有通用模块放在最前方（管理员协议已删除）；按等级顺序排列。通用模块不能替代阶段 2 的反质子合成模块。
- 资产：需要为 17 个等级生成通用模块图标/模型/语言（可复用现有模块贴图生成脚本的等级 LED/颜色机制，但要有可区分的通用标识）；检查物品注册数/模型/创造栏顺序。
- 与原模块/配方的关系：现有 9×17 阶段专用工厂模块及 319 条模块配方保留不变；本轮是新增，不是替换；`MPPLModuleRecipeProvider` 的计数断言要随新增通用/升级配方更新。

### 3-4 通用模块与 Tier Installer 的无序升级配方

- 安装器 ID 现有：
  - EM（EvolvedMekanism）：`overclocked_tier_installer`、`quantum_tier_installer`、`dense_tier_installer`、`multiversal_tier_installer`、`creative_tier_installer`；
  - MEKE：`absolute_tier_installer`、`supreme_tier_installer`、`cosmic_tier_installer`、`infinite_tier_installer`；
  - EMExtras：`absolute_overclocked_tier_installer`、`supreme_quantum_tier_installer`、`cosmic_dense_tier_installer`、`infinite_multiversal_tier_installer`。
- 【建议范围，待确认】先为**通用模块**增加“低一级通用模块 + 目标等级安装器 → 高一级通用模块”的 shapeless 配方；阶段专用模块继续使用现有 shaped 升级配方。原因：通用模块必须有自身等级升级回路；为九个阶段专用模块再重复上百条安装器配方收益有限。如果用户原意是**所有一体机模块（阶段专用+通用）**都能用安装器升级，则可按同一生成器扩展（配方数会增加：目标等级 13 × 各模块种类；阶段 2 全排除），需用户确认后再纳入。
- 等级链（前驱 → 目标，使用目标和前驱模块的级别；具体安装器 source 映射需在实现时以安装器类/配方/上游 `getFromTier/getToTier` 核对）：
  - EM：ULTIMATE → OVERCLOCKED → QUANTUM → DENSE → MULTIVERSAL → CREATIVE；
  - MEKE：ULTIMATE → ABSOLUTE → SUPREME → COSMIC → INFINITE；
  - EMExtras：ABSOLUTE_OVERCLOCKED → SUPREME_QUANTUM → COSMIC_DENSE → INFINITE_MULTIVERSAL；第一条 EME 链的前驱要按安装器/上游语义核对（当前模块 shaped 配方同时依赖 MEKE/EM 两侧前驱，不能直接假设）。
  - 对 `fromTier == null` 的安装器（MEKE ABSOLUTE、EMExtras ABSOLUTE_OVERCLOCKED 等）按上游实际行为确定前驱；不要硬编码一个凭猜测的等级。
- 配方形式：`minecraft:crafting_shapeless`，输入 = 上一级通用模块 + 目标等级对应安装器，输出 = 目标等级通用模块（数量 1）；附加源模组 loaded 条件。基础等级没有安装器，保持转化/原有升级方式。
- 阶段 2 不参与；管理员协议已删除。安装器是否消耗、是否支持从多个低等级升级由配方语义（1 个前驱）决定；若需要“任意低等级 + 安装器”，需另行明确规定/多条配方。
- 验收：每条升级链可合成、输出正确等级/颜色/线程；安装器 ID 不存在时不生成对应配方；阶段 2 不可放通用模块；安装器升级不改变 STACK/线程/缓存规则；与现有 shaped 升级配方同时存在时不冲突。

### 3-5 GuideME 游戏内引导

- 用户自己写内容；我们只提供接入、入口和文件位置。GuideME 21.1.22 已在测试实例中，但项目当前没有该依赖。
- 接入建议：
  - 在构建中加入 GuideME 的 compileOnly 版本（并确认测试实例 runtime）；`neoforge.mods.toml` 对 `guideme` 做 optional 依赖/软联动，缺 GuideME 时不能影响模组加载。
  - 客户端 setup 中按 GuideME API 构建 Guide，例如 `Guide.builder(<modid>:guide).folder("guide").startPage(...).build()`；GuideME 的 `folder()` 约定对应 `assets/<modid>/<folder>/`（参照 AE2 的 `ae2guide` 用法），内容目录建议 `src/main/resources/assets/mekanism_processing_line_extension/guide/`，用户放 `index.md` 和后续页面。
  - 需要一个打开入口：建议新增一个 guide 物品（可注册在创造栏），其 `use`/右键由 GuideME 客户端 API 打开对应 Guide；缺 GuideME 时该物品不注册或被隐藏。也可在机器 GUI 加帮助按钮。具体是物品还是 GUI 按钮/快捷键【待确认】；用户只写了内容自写，未给入口。
  - 集成代码与 GuideME 类引用要隔离（客户端/软依赖类），避免无 GuideME 时 common 类加载失败。
  - 物品模型/语言/创造栏位置/配方（若需要获取方式）待用户指定；内容文件不含在本次代码规划内。
  - 不因引导内容未完成而阻塞其它功能合并；可先提供目录占位和空 guide 连接。

## 4. 实施顺序、验证与发布

建议依赖顺序：

1. 先处理 0-4 依赖窗口与 2-1.2/2-1.5 的待确认口径；
2. 异步阵列更名 + 性能预算（§1，可独立验收）；
3. 一体机线程/缓存改造及数据迁移（§2-1，后续面板/队列的基础）；
4. 吞吐面板、订单队列（§2-2/2-3，依赖 2-1）；
5. QoL：虚空滴管、通用模块/安装器、大型清洗机、GuideME（彼此可并行，但注意共享注册表/创造栏/语言/数据生成冲突）；
6. 完整构建、人工验收、版本发布。

验收/发布规则：

- 构建与资源：改完 Java 后先编译；改注册/物品/语言/配方后按项目流程运行 datagen，检查 `src/generated/resources`、模型、语言、配方数和条件；不能只改语言 key 不改生成资源。
- 测试环境至少覆盖：Mekanism-only、已知全环境、以及可选的 MEKE 1.4.2 单独环境；大型性能测试用 `useless_mod`。
- 用户人工验收优先，不扩大 selftest 自动化范围；只保留必要的最小诊断/日志。
- 只有用户确认功能后才把版本改为 `1.1.0`（`build.gradle.kts` 与 `neoforge.mods.toml` 同步）；版本变化后部署前把旧活动 jar 改名 `.disabled`，保留 `.bak`；不擅自打 tag、不 force push。
- commit/push 由用户指定，规则沿用现有安全推送脚本；不把 `build/`、`run/`、`logs/`、临时脚本/世界带进提交。
- README 保持极简，只在已有功能列表时短句补充；不要因本轮版本号或内部设计批量改写历史文档。

## 5. 已确认决定与剩余开放项

已确认（2026-12-28，用户答复）：

- `P_a` 就是 `P_min`；内部中间储罐使用 `10000 × P_min²`，外部试剂储罐再乘 `N_min`（用户验收后补充，匹配外部试剂 L 消耗）。
- 外部试剂（含氟石粉等物品形式试剂）消耗乘 L；内部中间产物不乘 L。
- 阶段 2 不参与 P_min/N_min，基础并行 N_min 只作用于其余阶段；阶段 2 的反质子合成模块逻辑保持原样。
- 管理员级操作协议彻底删除注册（不再改成普通物品），旧存档内容不做迁移；后续不计划加回。
- 吞吐可视化面板和矿物订单队列仍保留在范围内（见 2-2/2-3）。

剩余开放项：

1. **订单队列**：实物品订单槽 vs ghost 目标+数量；槽数/容量；自动化入口；是否允许重排/取消/切换目标。（2-3）
2. **通用模块与安装器范围**：单机模块是否也需要通用版本；Tier Installer 配方只做通用模块，还是阶段专用模块也要扩展；EMExtras 第一条链的前驱映射。（3-3、3-4）
3. **大型化学清洗机**：线程数/基础吞吐/能量/造价/端口朝向/合成配方；是否允许化学品升级，或完全禁止它对中间浆液的缩放；初版是否完全不叠加“大型机器倍率”。（3-2）
4. **虚空滴管**：普通点击是“销毁吸入的一份”还是“排空整个罐”；是否同时销毁流体；sink capability 还是自动清空；入口配方是否确认。（3-1）
5. **GuideME 打开入口**：独立 guide 物品还是机器 GUI 帮助按钮；配方/创造栏位置；依赖是否 optional。（3-5）
6. **兼容性支持窗口**：1.1.0 是否仍以 MEKE 1.4.1 + EMExtras 1.2.2 为全环境口径；MEKE 1.4.2/EMExtras 冲突是否留到后续版本；是否单独验证新版 Mekanism/MekanismGenerators。（0-4）

---

参考：原始取舍见用户 `1.1.0更新计划.md`；一体机最新机制见用户 `一体机方案改进.md`（本文件 §2-1 已按此替换）；M/R 语义、缓存设计取舍、兼容性历史和压缩提案背景见 `docs/future-update-plan.md`；1.0.0-fix1 的集成机物料守恒/化学品升级/发布复盘见技能项目状态文件与当前源码。
