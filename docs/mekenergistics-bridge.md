# Mek-Energistics 适配与公共 API 参考实现（3.1.0+ / 4.0.0-beta1）

本文件是交给 Mek-Energistics（ME）作者的上游桥接参考说明。Mek-Energistics 4.0.0-beta1 因性能原因移除了上游 ME 工厂方块（下大单时会明显降低 TPS）；本模组不依赖 ME 工厂，只通过 `IMePatternAutomationHost` SPI 接入，因此该移除不影响本模组的兼容性。本模组负责：

- 实现 `com.beipuo.mekenergistics.api.upgrade.IMePatternAutomationHost`（通过仅在 ME 存在时加载的 compat tile 子类）；
- 在 `@Mod` 构造阶段用方块 ID 调 `MePatternAutomation.registerBlock(...)`；
- 把四种工厂系列和三台单体机的 I/O 暴露给 ME 的样板自动化 SPI；
- 发布 `com.mppl.api.v1` 公共 API（机器描述、I/O host、配方目录、配置快照），供 ME 做一键编码 / 样板终端接入。

`mekenergistics` 在本模组 `neoforge.mods.toml` 中是 **optional** 依赖（`[3.1.0,)`）；当前兼容 3.1.0+ 与 4.0.0-beta1 的 SPI。ME 不存在时本模组仍加载，ME compat 类和 `IMePatternAutomationHost` 不会被加载。

## 本模组已经完成的 ME SPI 接入

- 四种工厂系列（浸出 / 高能反应 / 等离子化 / 再处理）以及微缩托卡马克、微缩星形器、单体浸出室的 tile 在 ME 存在时使用 compat 子类实现 `IMePatternAutomationHost`。
- 方块 ID 注册：`MePatternAutomation.registerBlock(ResourceLocation)`，在 `MPPLMod` 构造阶段执行（早于 ME capability 注册）。
- 修正了我们原来的自定义 ticker：现在走 Mekanism 静态 `TileEntityMekanism.tickServer(level, pos, state, tile)`，ME 的样板 I/O 和 AE 供电注入才会执行。
- 声明 I/O：
  - 浸出：物品每列输入/输出；`fluidTank` 流体输入；`inputTank` 化学品输入。
  - 高能反应：物品每列输入/输出；`inputTank` 化学品输入；`extraSlot`（燃料容器）标记为 manual-only。
  - 等离子化：物品每列输入、无物品输出；`inputTank` 化学品输入；`outputTanks[]` 每列化学品输出。
  - 再处理：物品每列输入/输出；`inputTank` 化学品输入。
  - 三台单体机同样实现；工厂 `meGroupParallelItemInputs=true`，单机 false。
- 冒烟自检（ME 存在）验证过：71 个方块 ID 注册、所放置的 7 台探针 tile 全部 `host=true,target=true,cards=true,patternSlots=72`。

## 公共 API（`com.mppl.api.v1`）

主要类型：

- `MPPLApi`：入口与版本（`API_VERSION = 1`）。
- `MachineSeries`：`LEACHING`、`STELLARATOR`、`TOKAMAK`、`REPROCESSING`。
- `MachineDescriptor`：已注册机器的 `blockId`、系列、`tierId`、`single`、`processes`。
- `MPPLMachineHost`：无 AE 类型的机器 I/O 接口（item/fluid/chemical inputs/outputs、manual/persistent、energy、groupParallel、`isMachineBusy()`）。注意：忙碌方法不能叫 `isBusy()`，否则会和 ME 混入的 `MeAeMachine.isBusy`、AE2 的 `ICraftingProvider.isBusy` 组成三个同名默认方法，AE2 下单后调用时会抛 `IncompatibleClassChangeError`。
- `MPPLRecipeCatalog` / `MPPLRecipeEntry` / `MPPLRecipeIngredient` / `MPPLRecipeStack` / `MPPLRecipeStackType`。

常用调用：

```java
List<MachineDescriptor> machines = MPPLApi.machines();
Optional<MPPLRecipeEntry> entry = ...;
String snapshot = MPPLApi.recipeSnapshotId();

// 服务器端（推荐；无参 recipes() 使用当前服务器，无服务器时返回空列表）
List<MPPLRecipeEntry> recipes = MPPLApi.recipes(server.getRecipeManager(), server.registryAccess());
```

`MPPLRecipeEntry` 字段：

- `id`：配方 ID；
- `targetId`：逻辑目标（见下）；
- `recipeType`：实际 RecipeType ID；
- `inputs`：`MPPLRecipeIngredient` 列表；每个 ingredient 有 `type`、`amount`、`alternatives`（tag 输入已展开为具体选项，`primary()` 是按本模组 `general.recipeOutputPriority` 排序后的首选）；物品/流体/化学品的 `id` 都是注册名，amount 对物品是数量、对流体/化学品是 mB；
- `outputs`：`MPPLRecipeStack` 列表（输出数量已按当前配置缩放、tag 输出已按优先级解析为具体物品）；
- `snapshotId`：构建时的配置快照。

目录覆盖本模组命名空间下所有 `processing/`、`processing_native/`、`infinity_ore_reprocessing/` 配方，即：

- 四种本模组机器的配方；
- 链条中的 `mekanism:dissolution`（浆液）与 `mekanism:nucleosynthesizing`（球）配方；
- 新矿种（Ad Astra）由本模组生成的全部 21 条原生 Mek 配方（含 washing、smelting/blasting）；
- 旧 17 矿在原 `MekRecipeOverrides` 下保留下来的原生覆写配方。

2026-12-18 新实例（51 种矿）自检统计为 **1443 条**，target 分布：浸出 204、高能反应 51、等离子化 153、再处理 51、purifying 173、enriching 173、injecting 173、dissolution 186、nucleosynthesizing 51、crystallizing 38、crushing 76、washing 38、smelting 38、blasting 38。旧 WSQbeta 实例（20 种矿、ME 存在时）此前为 367 条。

### targetId 约定

- 本模组机器系列：`mekanism_processing_line_extension:leaching`、`...:stellarator`、`...:tokamak`、`...:reprocessing`（即 `MPPLApi.targetId(series)`）。
- 原生链：`mekanism:purifying`、`mekanism:enriching`、`mekanism:injecting`、`mekanism:crushing`、`mekanism:crystallizing`、`mekanism:dissolution`、`mekanism:washing`、`mekanism:nucleosynthesizing`、`minecraft:smelting`、`minecraft:blasting`。

## 配置快照与旧样板失效

`MPPLApi.recipeSnapshotId()` 是配方相关配置（leaching/stellarator/tokamak/enrichment/purification/injection/dissolution/reprocessing 系数和 `recipeOutputPriority`）的 SHA-256 快照。配置变化后，旧快照不再等于当前快照。

本模组提供不依赖 AE2 的 NBT 辅助方法：

```java
// 编码样板时把当前快照写入样板自己的 tag（具体挂在哪个 NBT/组件由 ME 的样板格式决定）
MPPLApi.writePatternSnapshot(patternTag);

// 读取样板 tag 时校验
if (!MPPLApi.isPatternSnapshotCurrent(patternTag)) {
    // 旧样板：拒绝推入、标记为过期；由 ME 侧决定 UI 与清理策略
}
```

约定 NBT 键为 `MPPLApi.PATTERN_SNAPSHOT_KEY`（`"MPPLRecipeSnapshot"`）。

**要求**：ME 侧应在样板编码时写入快照，并在样板被读取/推入/显示时校验；一旦 `isRecipeSnapshotCurrent` 为 false，该样板即视为无效样板，不能再作为配方原料推入机器。配置改变后，ME 侧的配方目录缓存也应以 `MPPLApi.recipeSnapshotId()` 为 key 失效并重新服务端获取。仅靠本模组无法修改 ME 样板物品的 NBT，因此这个失效检查必须在上游 bridge 内落实。

## ME 侧一键编码参考流程

1. 服务器端获取：

   ```java
   String snapshot = MPPLApi.recipeSnapshotId();
   var entries = MPPLApi.recipes(server.getRecipeManager(), server.registryAccess());
   ```

   按 `targetId` 分组发送到客户端，缓存时以 `snapshot` 为版本键；快照变了就重建。

2. 在 ME 的自定义样板/配方终端中列出条目。用户点击“一键编码”后：

   - 将 `MPPLRecipeEntry.inputs` 的每个 ingredient 映射为 AE 的物品/流体/化学品 key；`alternatives` 可按 ME 的样板格式展开（若样板格式只支持单一输入则用 `primary()`）；
   - 将 `outputs` 映射为 AE 输出；
   - 使用 ME 现有的 AE2 样板创建 API 生成样板（物品槽/流体槽/化学品槽的具体转换、以及 `targetId` 到机器/终端的 UI 分组由 ME 决定）；
   - 用 `MPPLApi.writePatternSnapshot(...)` 把 `snapshot` 写进样板数据。

3. 读取/显示/推入样板时：

   ```java
   if (!MPPLApi.isPatternSnapshotCurrent(patternTag)) {
       // 无效样板：拒绝 push，并在终端标记/清空
   }
   ```

4. 快照匹配时，样板输入/输出即为编码时的配置快照，机器仍按当前配方处理。

### 注意

- 我们无法在本模组内完成 AE 样板物品写入和终端 UI（那需要 AE2/ME 内部类）；本模组提供的是 **SPI/机内 I/O + 公共 API + 配方目录 + 快照语义**。ME 侧的样板创建/终端挂接和过期样板处理是上游工作。
- `MPPLApi.recipes()` 无参版本只在服务器线程/当前服务器存在时有效；客户端 UI 应通过 ME 自己的网络同步使用服务端列表，或调用带 `RecipeManager`/`HolderLookup.Provider` 的重载。
- 配方条目中的 tag 输入提供了 `alternatives`；一键编码的默认输入建议使用 `primary()`，需要支持多代表物品时再展开 `alternatives`。
- 当配置改变导致 `snapshotId` 变化时，旧样板应立即失效；本模组不会自动改写 ME 的样板物品，因此需要上游检查 `isRecipeSnapshotCurrent`。

参考骨架见 [MPPLPatternBridgeReference.java](reference/MPPLPatternBridgeReference.java)。

## 上游 ME 工厂（4.0.0-beta1 已移除）

Mek-Energistics 4.0.0-beta1 因性能原因移除了上游的 ME 工厂方块：在 3.1.0 中这些工厂通过 `CompatMachineCatalog`、`MeMekanismMachine` 等代码提供，4.0.0-beta1 起不再存在。此变更不影响本模组——我们的兼容层只依赖 `IMePatternAutomationHost` SPI 与升级卡注入，不依赖 ME 工厂方块。`MPPLApi.machines()` / `MachineDescriptor` / 配方目录仍可供 ME 或其它桥接方读取机器与配方信息。
