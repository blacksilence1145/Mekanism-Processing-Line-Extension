# 一体化机原生速度与处理模块物品：任务交接

> 状态：**待实施**。当前版本 `1.0.0-release`，不要 bump 版本，不要在验收前 push。
>
> 当前代码：`e073f5a`。当前 jar：2,653,489 B，SHA-256 `9697DBC695CC8FD38F8AC4729B8243DDCA380A480F8A8DF3B17E17A695E1E00E`。
>
> 详细设计：`docs/integrated-ore-processing-system-design.md` §24。项目状态：`.../projects/mekanism-processing-line-extension.md` §7.130。

## 1. 目标与定位

- 一体机以**主动下单/小批量处理**为主：少量原矿投入后，各阶段应接近秒处理。
- 不要求单组模块追平持续吞吐产线；需要持续被动能力时，通过**模块槽内堆叠多个同类模块**或注册**高并行模块**扩展总并行。
- 本轮跳过全阶段吞吐对照审计；实现后由用户直接验收速度公式结果。
- 本轮不做：能耗对齐、端口持续吞吐、端口背压、每阶段新增槽位。
- 验收核心：
  - 相同模块、相同速度等级、小批量订单时，各阶段不慢于对应的单机；
  - 第 6 步洗涤不再出现污浊浆液长期满仓；
  - 堆叠多个模块或高并行模块时，总并行按模块数量线性增加。

## 2. 当前问题（已确认）

- 当前 WSQ 机器：16 级速度、16 级能量、8 级化学升级；外部模块均 p18；第 6 步为 `emextras:infinite_multiversal_washing_factory`。
- 当前污浊浆液约 `3,239,782 / 3,240,000 mB`，纯净浆液只有 `218 mB`。
- 集成机全局速度使用 `getTicks` 缩短阶段周期；第 6 步基准已是 1 tick，速度升级在这里被截断。
- 原生化学洗涤机与 EMExtras/MekMM 化学→化学高级工厂使用：
  - `requiredTicks = 1`
  - `baselineMaxOperations = 2^速度升级数`
- 因此第 6 步原生 p18 + 16 级速度应为名义 `18 × 2^16 = 1,179,648 mB/t`，当前一体机实际只有约 `18 mB/t`。
- 第 6 步变慢会让污浊罐满、上游阶段回压，表现为整个人工单/产线都慢。

## 3. 已确定的实现决策

### 3.1 速度公式

- 一体机的速度升级等级 `n` 继续作为全局速度等级。
- 模块只提供基础并行 `processes`；不再读取工厂方块、`Tier` 或 `ExtractingTier`。
- 速度档案 `IntegratedSpeedProfile`：
  - `GENERIC`：阶段 1/2/3/4/5/7/8/9/10，沿用 `MekanismUtils.getTicks`/`operationsPerTick` 通用模型；不要改成 `2^n`。
  - `WASHING_2N`：阶段 6 的所有洗涤来源（工厂模块和单个洗涤机方块）：
    - `requiredTicks = 1`
    - 每 tick 操作数 = `模块 processes × 槽内模块数量 × 2^n × 当前集成机堆叠倍数`
    - 一次操作仍为 `1 mB 脏浆液 + 5 mB 水 → 1 mB 纯净浆液`
- 基础并行计算公式：
  - `baseParallel = 单个模块 processes × 槽内模块数量`
  - 集成机自己的堆叠/`STACK` 升级仍在此之上统一相乘。
- `stageBatch` 必须在以下情况失效并重新计算：
  - 模块物品变化；
  - 模块数量变化；
  - 速度/堆叠升级变化。
- `stageBatch` 继续受可用物品、化学品、水、输出容量和整数上限限制。
- 不修改能耗公式、端口吞吐、配方产出/消耗量。

### 3.2 处理模块物品

- 模块槽不再接受**工厂方块**；改为接受新注册的模块物品。
- 仅工厂方块模块化：
  - 阶段 1/3/4：我方各级等离子化、高能反应、浸出工厂；
  - 阶段 5–10：各级溶解、洗涤、结晶、压射、提纯、粉碎工厂。
- 以下非工厂来源继续使用原方块，不强制模块化：
  - 单个洗涤机/溶解室/结晶器/压射室/提纯室/粉碎机；
  - 等离子化器、仿星器、浸出室；
  - 小型/大型反质子合成器。
- 新模块系统必须独立于 `ExtractingTier` 和工厂方块类：
  - `IntegratedModuleSpec` 至少含：逻辑 id、阶段、`processes`、`speedProfile`、显示信息、旧工厂方块迁移映射。
  - 模块只是物品，没有升级、能量、槽位、存储或方块实体，也不能作为方块放置。
  - 基础模块按当前已接受工厂的 tier/type 一对一注册，建议 ID：
    - `<tier>_<type>_module`
    - 例：`basic_washing_module`、`infinite_multiversal_washing_module`
  - 以后可以通过注册模块直接指定任意 `processes`，不需要存在对应工厂方块。
- 集成机读取模块规格，不再读取工厂方块；`baseParallelForModule` 返回 `processes × stack count`。

### 3.3 模块槽容量与堆叠

- 每阶段仍只有一个模块槽，不增加槽位。
- 模块槽容量从当前 1 提高到首版默认 **64**；模块物品最大堆叠数同步为 64（后续可考虑做成配置）。
- 同槽只能堆叠同一种模块；不能同槽混放不同模块。
- 总基础并行 = `processes × 槽内数量`。
- 超过 64 个模块的等效并行通过注册更高 `processes` 的模块实现。
- 同阶段同时混放多种模块、多个独立模块槽，本轮不做。

### 3.4 旧存档迁移

- 旧一体机模块槽中的工厂方块（如 `emextras:infinite_multiversal_washing_factory`）在读取/首次 tick 时原位转换成对应模块物品。
- 迁移保留机器状态：目标选择、内部缓存、能量、流体、化学品、输出槽。
- 单机方块保持原样；未知/无法映射物品留在原槽并记录警告，不静默丢弃。
- 旧工厂方块自带的升级/能量本来就不参与集成机；转换不返还方块。

## 4. 待确认事项

实现前需要用户确认以下事项；未确认前不要擅自锁定：

1. 模块的获取方式：是否做“对应工厂方块 → 对应模块”的无序转换，还是单独配方/仅创造模式。
2. 模块槽容量首版默认 64 是否接受；是否需要配置项。
3. 当前按“每阶段 1 个模块槽、槽内只能堆叠同一种模块”设计；若需要同阶段多个独立槽或同槽混放不同模块，需要先调整设计。
4. 模块加入哪个创造栏、模型/中文名/工具提示的具体资产方案。
5. 是否需要把单机/反质子合成器也做成模块（当前设计保持原方块，不做）。

## 5. 涉及文件

- `src/main/java/com/mppl/registration/MPPLRegistration.java`：模块物品注册。
- 新模块类/规格/注册表（建议独立于 `ExtractingTier`）。
- `src/main/java/com/mppl/content/tile/TileEntityIntegratedOreProcessor.java`：
  - 模块校验、模块并行、速度档案、`stageBatch` 失效、旧方块迁移、`baseParallelForModule`。
- `src/main/java/com/mppl/recipe/integrated/IntegratedOrePlan.java`：洗涤基准/阶段速度对接。
- `src/main/java/com/mppl/MPPLCommonEvents.java`：模块验收、洗涤吞吐和堆叠模块自检。
- `src/main/java/com/mppl/client/GuiIntegratedOreProcessor.java`：如需要模块槽 tooltip。
- datagen：模块物品模型、语言、创造栏；视确认结果补配方。
- `README.md` 与 `docs/integrated-ore-processing-system-design.md`。

## 6. 验收建议

- 迁移当前 WSQ 存档的一体机：模块槽显示新模块；污浊罐不再满仓；第 6 步按 `WASHING_2N` 运行。
- 在阶段 6 放入多个同类模块（例如 4 个 p18），确认基础并行按 `processes × 数量` 生效且槽容量可到 64。
- 注册一个任意 `processes` 的测试模块（例如 p99），确认不依赖 `ExtractingTier`/工厂方块也能生效。
- 阶段 1/3/4、5、7–10 的 `GENERIC` 速度不受 `2^n` 逻辑影响。
- 旧存档迁移后目标/缓存/能量/端口行为无回归；无新增崩溃/模型语言缺失。
- 不测能耗与持续端口吞吐；不 bump 版本、不 push。

## 7. 当前状态速记

- 代码/最终 jar：`e073f5a`，2,653,489 B，哈希 `9697DBC6...`；已部署 WSQbeta 与第二实例。
- 设计文档提交：`4f277b7`、`d39eed6`。
- 当前工作区干净；**未 push**，等待实施与最终验收。
