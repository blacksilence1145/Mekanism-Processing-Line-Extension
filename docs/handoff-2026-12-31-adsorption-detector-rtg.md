# 2026-12-31 错发会话改动汇总：吸附工厂 / 热电机 / 暗物质探测器 / 暗物质 ID

> 本文件由被误用的会话生成，供原会话知悉。  
> 改动项目：`D:\a\Documents\mekanism_processing_line_extension`  
> 版本号保持 `1.1.0-fix`，**未 commit、未 push**。  
> 已构建并部署到两个测试实例（WSQbeta、`1.21.1-NeoForge_21.1.268`）。

---

## 1. 需求与实现总览

本次来自用户的一次误发会话，共六项：

1. 吸附分离工厂的「自动平分」改为平分液体输入罐，不平分物品槽。
2. 吸附工厂的吸附剂物品设置为无法被自动化弹出/抽出。
3. 吸附工厂每个吸附剂物品槽容量提升至 256。
4. 每个线程只读取自己槽位的吸附剂。
5. 同位素热电机外部管道/储罐无法交互、疑似不接受放射性化学品。
6. 给吸附工厂补通用工厂 LED 灯条与警戒条贴图；给暗物质探测器加 JEI 界面；暗物质化学品 ID 改名。

已实现并构建。具体语义如下。

---

## 2. 吸附分离工厂

主文件：`src/main/java/com/mppl/content/tile/TileEntityLeachingFactory.java`

### 2.1 自动平分改为平分液体输入罐

- `onUpdateServer()` 中，`ADSORPTION` 系列走 `sortFluidTanks()`，其它系列仍走 `sortInventory()`（物品平分）。
- 新增 `sortFluidTanks()`（约 L791）：
  - 只在所有非空输入罐为**同一种液体**时执行；混有多种液体时保持原样，避免破坏每列“催化剂—液体”的对应关系。
  - 按总量均分：`base + 1` 给前 `remainder` 个罐，逐罐检查 `getCapacity()`。
  - 用 `FluidStack.copyWithAmount(...)` 保留流体组件，不丢 data components。
- 吸附系列输入罐的监听器（约 L533）会在液体变化时标记 `sortingNeeded = true`；吸附系列物品输入不再触发平分标记（约 L620 附近）。
- 自动平分开关仍然走既有 `GuiSortingTab` / `ToggleSortingPayload`，吸附工厂上显示、保存语义不变。

### 2.2 吸附剂不可弹出

- 吸附系列 `setupItemIOConfig(inputs, outputs, energySlot, false)`（约 L179），物品 INPUT 槽为只进不出；非吸附系列维持 `true`。
- 吸附系列 ejector 只允许 chemicals，且保留输入罐过滤：
  - `setOutputData(configComponent, TransmissionType.CHEMICAL)`
  - `setCanTankEject(tank -> tank != inputTank)`
  - 新增 `setCanEject(type -> type == TransmissionType.CHEMICAL)`（约 L161）

### 2.3 吸附剂槽容量固定 256

- `getInitialInventory()` 中吸附系列的 `capacityMultiplier` 从 `线程数 × 4` 改为固定 `4`（约 L641）：
  - `CapacityInputSlot` 基础 64，`64 × 4 = 256`。
  - 即每个吸附剂槽 256，不再随线程数放大。
- 注意：这是按本轮用户口径“每个物品槽容量提升至 256”实现；`docs/handoff-1.2.0.md` 此前记录的“槽容 = 线程数 × 256”已被本轮口径覆盖。

### 2.4 每线程只用自己的吸附剂

- `processAdsorption(i)` 原本就只读 `itemInputs[i]`、`fluidTanks[i]`、`outputTanks[i]`；本轮新增：
  - `operations = limitBy(operations, catalyst.getCount(), neededItems);`（约 L1390）
  - 即本线程每 tick 的并行操作数受**本槽吸附剂数量**限制；吸附剂不消耗，但数量会限制并行度，对齐 `AdsorptionCachedRecipe` 的 item 计数语义。
- 因此完整 STACK 256× 并行需要本槽至少有 256 个吸附剂（或按 `neededItems` 换算）。

### 2.5 吸附工厂模型

- `src/main/java/com/mppl/datagen/MPPLBlockStateProvider.java`
  - 删除 `cubeAll("adsorption_factory", machine_top_simple)` 占位。
  - `ADSORPTION` 改用通用工厂模型路径：
    - inactive：`block/factory/<tier>`
    - active：`block/factory/active/<tier>`
- `src/main/java/com/mppl/datagen/MPPLItemModelProvider.java`
  - 吸附工厂物品模型父模型改为 `block/factory/<tier>`。
- 结果：复用通用工厂机身的警戒条正面贴图和按等级 LED 灯条；不再是 `machine_top_simple` 纯色占位。

---

## 3. 同位素热电机外部交互

文件：`src/main/java/com/mppl/content/tile/TileEntityRadioisotopeThermoelectricGenerator.java`

### 根因

热电机是两格高机器，由 `TwoHighBoundingHandler` 放置顶部 bounding block。`IBoundingBlock.isOffsetCapabilityDisabled` 默认返回 `true`，因此顶部的 bounding 方块不代理任何能力；外部管道只能从底部交互，看起来就像“完全无法交互/不接受化学品”。

### 修复

- 在 `TileEntityRadioisotopeThermoelectricGenerator` 覆盖 `isOffsetCapabilityDisabled`（约 L93）：
  - 对 `Capabilities.ITEM`、`Capabilities.CHEMICAL`、能量能力返回 `false`，让顶部 bounding 方块代理主方块的能力。
  - 其余能力仍禁用。
- 燃料过滤逻辑**未改**：仍排除 `mekanism:spent_nuclear_waste`，其余 `radioactivity > 0` 的化学品可燃烧。
- 侧面配置未改：相对朝向的 `LEFT` 面是废料输出，其余面是燃料输入。若手动测试时把燃料管接在左侧输出面，仍不会接收燃料，需要换面或在 GUI 侧配置里修改。

---

## 4. 暗物质探测器 JEI

新增文件：`src/main/java/com/mppl/client/jei/DarkMatterDetectorRecipeCategory.java`

- 自定义 JEI `RecipeType`：`mekanism_processing_line_extension:dark_matter_detector`。
- 显示内容：
  - 输入：高纯液态氙 `10,000 mB`（`TileEntityDarkMatterDetector.INPUT_AMOUNT`）
  - 输出：暗物质 `1 mB`（`TileEntityDarkMatterDetector.OUTPUT_AMOUNT`）
  - 信息屏：基础 600 tick、速度最多缩至 1/10、深度 y≤-50、末地 ×3、能耗（从 block 的 `AttributeEnergy` 取）
  - 右侧能量条、液体/化学品 gauge；布局部分照机器 GUI。
- 在 `src/main/java/com/mppl/client/jei/CEJeiPlugin.java` 注册：
  - `DARK_MATTER_DETECTOR_TYPE`（约 L59）
  - `registerCategories` 加入新分类（约 L175）
  - `registerRecipes` 注册一条合成展示（约 L209）
  - `registerRecipeCatalysts` 注册暗物质探测器方块（约 L241）
  - GUI 点击区：`GuiDarkMatterDetector` 屏幕区域 `(54, 23, 80, 41)`（约 L335）
- 语言键新增在 `MPPLLanguageProvider`：
  - `jei.mekanism_processing_line_extension.dark_matter_detector`
  - `.ticks` / `.speed` / `.depth` / `.end`
- **注意**：现有启动冒烟没有自动打开这个新 JEI 分类；只验证了客户端启动/既有 JEI 页面不报错。新页面排版需人工打开确认。

---

## 5. 暗物质化学品 ID 改名

- `src/main/java/com/mppl/registration/MPPLRegistration.java`（约 L946）：
  - 旧：`DARK_MATTER = CHEMICALS.register("dark_matter", 0xFF6A3D9A);`
  - 新：`DARK_MATTER = CHEMICALS.register("weakly_interacting_massive_particle", 0xFF6A3D9A);`
- `src/main/java/com/mppl/datagen/MPPLLanguageProvider.java`：
  - 化学名称键改为 `chemical.mekanism_processing_line_extension.weakly_interacting_massive_particle`
  - 显示文本保持“暗物质 / Dark Matter”
- 已重跑 datagen：
  - `zh_cn.json` / `en_us.json` 中新键存在、旧 `chemical....dark_matter` 键不存在。
- **旧 ID 已删除，无存档迁移**：含旧 `dark_matter` 的旧存档化学品会失效；这是按用户“旧 id 废除”要求处理的。

---

## 6. 文档同步

- `docs/handoff-1.2.0.md` 顶部已追加“2026-12-31 追加需求”块，记录本轮六项语义，供原会话后续开发避免沿用旧口径。
- 本文件 `docs/handoff-2026-12-31-adsorption-detector-rtg.md` 是完整改动汇总。

---

## 7. 验证记录

- `compileJava`：成功。
- `runData`：成功；生成了吸附工厂 blockstate/物品模型与语言文件。
- `build`：成功。
- 启动冒烟：在 WSQbeta 使用既有 `run-smoke.ps1` 跑完整 selftest：
  - 无新增崩溃报告。
  - 无本模组模型/贴图加载错误。
  - 既有 selftest 输出中仍出现 `ionizer FAIL`、`chemical async` 部分 PASS=false、`large` 部分 PASS=false、`stack batch FAIL` 等；这些代码本轮未改，未做改动前基线对比，原会话可复核是否既有问题。
  - 新 JEI 分类、吸附液体平分、热电机顶部能力代理均不在既有自动 selftest 覆盖范围内，需人工或后续补探测。
- 产物：
  - 文件：`build/libs/mekanism_processing_line_extension-1.1.0-fix.jar`
  - 大小：`3,233,535 B`
  - SHA-256：`FA311CC8E507958ABB7A8600ECFA0A505FE0F59725379D32D5F77D9C9EB4AE91`
- 部署：
  - `E:\安慕希\.minecraft\versions\WSQbeta\mods`
  - `E:\安慕希\.minecraft\versions\1.21.1-NeoForge_21.1.268\mods`
  - 两个实例都只保留一个活动 jar；旧活动 jar 已按时间戳备份（`.bak.20261231-*`）。
- 未变更版本号、未提交、未推送。

### 临时产物提示

- 为启动 WSQbeta 冒烟，在 `E:\安慕希\PCL\LatestLaunch-WSQbeta.bat` 创建了版本专属启动脚本（从 PCL 的 `LatestLaunch.bat` 替换实例路径得到）。
- 项目根目录新增了本次构建/冒烟日志（如 `smoke-adsorption.log`、`build-adsorption*.log`、`datagen-adsorption*.log`），未清理。

---

## 8. 原会话接手时建议先确认

1. 吸附工厂“每槽 256”是否确实要覆盖 handoff 里“线程数 × 256”的旧口径。
2. 吸附液体平分只在单液体时执行是否符合预期；如果要支持多液体各自平分，需要再决定是否按列重新分配液体类型。
3. 热电机实际测试面：左侧为废料输出，其余面为燃料输入；顶部能力代理修复后应从顶部/底部都能接管道。
4. 暗物质 ID 改名后旧存档不迁移是否为预期。
5. 新 JEI 页面人工打开确认排版（尤其能量文本、速度提示、末地提示与 gauge）。
6. 如要发布，按原会话规则确认版本号并执行 commit/push；本轮没有做这些动作。

## 9. 原会话后续修复：热电机不接受放射性化学品的真正原因

- **现象**：上一轮虽然修复了顶部 bounding 方块能力代理，热电机仍不接受放射性化学品；同时观察到 Mekanism 原生大多数机器也拒绝，只有同位素离心机、加压反应室等少数机器接受。
- **根因**：Mekanism 的 `ChemicalAttributeValidator` 默认实现会对 `needsValidation()` 为真的化学品属性进行校验；放射性化学品的 `ChemicalAttributes.Radiation` 在开启辐射时 `needsValidation()` 返回 true，因此被默认校验器拒绝。这就是为什么大部分只使用默认校验器的机器不接受放射性化学品。参考机器 `TileEntityIsotopicCentrifuge` 与 `TileEntityPressurizedReactionChamber` 在创建输入罐时显式传入 `ChemicalAttributeValidator.ALWAYS_ALLOW`。
- **本模组问题**：`TileEntityRadioisotopeThermoelectricGenerator.getInitialChemicalTanks` 的燃料罐使用 `BasicChemicalTank.create(capacity, canExtract, canInsert, validator, listener)`，其内部把 attributeValidator 传成 null，最终走 `IChemicalTank` 的默认校验器，放射性燃料因此在 `insert`/`isValid` 阶段被拒绝；上一轮的顶部能力代理修复并没有解决这一层校验。
- **修复**：燃料罐改为 6 参重载，显式传入 `ChemicalAttributeValidator.ALWAYS_ALLOW`。废料输出罐使用的 `BasicChemicalTank.output(...)` 本身已经是 `ALWAYS_ALLOW`；燃料过滤仍保持“放射性 > 0 且不是 spent_nuclear_waste”。
- **验证/交付**：`compileJava`、`build` 成功；未启动游戏、未跑 selftest。最终 jar `build/libs/mekanism_processing_line_extension-1.1.0-fix.jar`，3,233,602 B，SHA-256 `6FC28495E72EC9EF536E83B4B4FD7763EEB0129798AD19305591F798B46C8E71`；已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`，上一版活动 jar（FA311CC8...AE91）改名为 `.jar.bak`，并额外保留 `.jar.bak.20261231-5`。版本号仍 `1.1.0-fix`，未 commit/push。

## 10. 原会话后续修复：热电机固定端口、页面与占位模型

- **端口固定在下层主方块**：化学输入固定为左侧 `LEFT`，用尽核废料输出固定为右侧 `RIGHT`；电力输出固定为正面 `FRONT` 与背面 `BACK`；其余面（含上/下）为 `NONE`。
- **上层 bounding 不再代理能力**：按用户澄清“面是下层方块的面，不是上层 bounding 方块的面”，删除上一轮的 `isOffsetCapabilityDisabled` 覆写，恢复 `IBoundingBlock` 默认行为；因此只有下层主方块暴露化学/能量端口，上层 bounding 不再提供额外交互面。下层端口能力继续由主方块自身的 side config 控制。
- **去掉侧面配置页签**：`GuiRadioisotopeGenerator` 在 `addGuiElements` 中移除 `GuiSideConfigurationTab` 与 `GuiTransporterConfigTab`（与大型化学清洗机/大型异步阵列相同的固定端口处理）；升级、安全等其它页签保留。
- **模型**：删除复用 `mekanism:block/isotopic_centrifuge` 的模型引用，新增 `assets/mekanism_processing_line_extension/models/block/radioisotope_thermoelectric_generator.json`：
  - 下层 + 上层为 16×32×16 的 `machine_top_simple` 占位方块（保持两格高外观，上层 bounding 本身仍不渲染）。
  - 仅下层四个侧面加 8×8 自发光 LED 口：左/右面用 `port_led_chemical`，正/背面用 `port_led_energy`，带 `block_light/sky_light=15`。
  - 物品模型父级改为新占位模型；blockstate 由 datagen 重新生成。
- **验证/交付**：`compileJava`、`runData`、`build` 成功；未启动游戏、未跑 selftest。最终 jar `build/libs/mekanism_processing_line_extension-1.1.0-fix.jar`，3,234,542 B，SHA-256 `5512D0C85AC04AEA4ED54A2918840F9C135301AEE808D34E71B4DD089E83AF93`（首次模型构建 E345C350...8891 后把占位立方体侧面的 UV 从 0..32 改回 0..16，与项目大型占位方块一致）；已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`。上一版活动 jar（E345C350...8891）改名为 `.jar.bak`，并额外保留 `.jar.bak.20261231-7`。版本号仍 `1.1.0-fix`，未 commit/push。

## 11. 原会话后续修复：热电机碰撞箱、1GFE 缓存、自动弹出与输出显示

- **碰撞箱两格高**：`MPPLRegistration` 新增 `GENERATOR_BOXES = {{0,0,0,16,32,16}}` / `GENERATOR_SHAPES`，热电机主方块 `withCustomShape` 改为 `GENERATOR_SHAPES`，使主方块碰撞/选择范围覆盖下层 + 上层（模型同为 0..32 高）。
- **缓存提升至 1 GFE**：Mekanism 内部能量单位为 J；1 FE = 2.5 J，1 GFE = 1,000,000,000 FE = **2,500,000,000 J**。`TileEntityRadioisotopeThermoelectricGenerator.ENERGY_STORAGE` 与 `MPPLRegistration` 的 generator `withEnergyConfig` 存储均改为 `2,500,000,000L`。
- **自动弹出电力**：
  - 根因：`ConfigInfo.ejecting` 默认 false；仅调用 `ejectorComponent.setOutputData(ENERGY)` / `setCanEject` 不会触发自动输出，所以此前只能被管道主动抽出。
  - 修复：在固定能量端口配置后调用 `energyInfo.setEjecting(true)`；`TileComponentEjector` 的能量弹出速率由 `Long.MAX_VALUE` 改为 `MAX_OUTPUT`（200 MFE/t = 500,000,000 J/t）。
- **缓存满了才停止**：`onUpdateServer` 不再用“剩余空间不足一个 tick 产量”来停机；仅当 `energyContainer` 剩余空间 <= 0 时停机，否则继续燃烧并将产量按实际可容纳量插入（`insert` 返回的余量用于计算实际产出；空间不足时多余产出丢弃，符合“满了才停”的语义）。
- **最大输出 200 MFE/t**：新增 `MAX_OUTPUT = 500,000,000L J/t`，`getProductionRate(Chemical)` 结果封顶；GUI 能量页签信息由“储能/产能 + 自动单位行”改为“产出/最大输出 + 自动单位行”：产出使用 `getEnergyUsed()`（实际写入量），最大输出使用 `MAX_OUTPUT`（显示 200 MFE/t）。新增语言键 `gui.mppl.generator.output` / `gui.mppl.generator.max_output`。
- **验证/交付**：`compileJava`、`runData`、`build` 成功；未启动游戏、未跑 selftest。最终 jar `build/libs/mekanism_processing_line_extension-1.1.0-fix.jar`，3,234,836 B，SHA-256 `20BC52009655FB3F6D46E523E6C1453BA7A00078A2B079F8A1AD130CBAF84DFA`；已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`。上一版活动 jar（5512D0C8...AF93）改名为 `.jar.bak`，并额外保留 `.jar.bak.20261231-8`。版本号仍 `1.1.0-fix`，未 commit/push。

## 12. 原会话后续修改：先进海水泵产量、速度加成与显示屏

- **储罐容量**：先进海水泵输出罐保持/确认 50,000,000 mB（`TileEntityAdvancedSeawaterPump.TANK_CAPACITY` 与容器注册均为 50M）。 
- **初始单次产量**：`OUTPUT_AMOUNT` 从 800 提高到 **2,000 mB/次操作**。
- **速度升级产量倍率**：每次操作的产量改为 `2,000 × 2^(已安装速度升级数)`；速度升级仍同时按 `MekanismUtils.getTicks(..., 19)` 缩短操作时间。8 级速度时 `2^8 = 256`，单次产量 **512,000 mB**。实现为 `getOutputAmount()`，按 `upgradeComponent.getUpgrades(Upgrade.SPEED)` 动态计算；容量检查、插入都使用该动态产量。
- **GUI**：`GuiAdvancedSeawaterPump` 在 (54,23,80,41) 加入与 MekanismElements 海泵相同的 `GuiInnerScreen`，显示 `EnergyDisplay`（当前/最大电量）与海水储量（`MekanismLang.GENERIC_STORED_MB` / `NO_FLUID`），黑底绿字、默认格式。
- **验证/交付**：`compileJava`、`build` 成功；未启动游戏、未跑 selftest。最终 jar `build/libs/mekanism_processing_line_extension-1.1.0-fix.jar`，3,235,658 B，SHA-256 `5B0786F19A253D2DF1800F6F658D431FB2D07D152FB39E65450FEBCC54A3CC2E`；已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`。上一版活动 jar（20BC5200...4DFA）改名为 `.jar.bak`，并额外保留 `.jar.bak.20261231-9`。版本号仍 `1.1.0-fix`，未 commit/push。
