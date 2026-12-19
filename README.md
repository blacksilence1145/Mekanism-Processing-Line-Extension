# 通用机械：倍矿产线（Mekanism: Processing Line Extension）

**版本 1.0.2**  
Minecraft 1.21.1 · NeoForge 21.1.266+ · Mekanism 10.7.19+

本模组是 Mekanism 的倍矿产线扩展：在原生五倍矿流程之外，拓展了一系列新的倍矿流程。默认最高可将 1 个矿石放大到 **3250 倍**产出（倍率可在配置中调整），并提供四套共 17 级工厂、三台单体机、55 种矿石定义，以及可选的 Mek-Energistics 样板自动化接入。

## 前置

| 模组 | 版本 | 说明 |
|---|---|---|
| Minecraft | 1.21.1 | 必需 |
| NeoForge | 21.1+（开发/测试：21.1.268） | 必需 |
| Mekanism | 10.7.19+ | 必需 |
| MekanismElements | 3.0+ | 必需；浸出配方使用 `mekanismelements:aqua_regia` 王水 |
| Mekanism Generators | 10.7.19+ | 运行期需要；提供氘氚燃料与仿星器配方中的聚变燃料 |
| MekMM | 1.4.2+ | 可选；安装后才会注册四套工厂系列与银矿浸出配方 |
| Mekanism Extras | 1.4.1+ | 可选；MEKE 等级与硅岩矿种 |
| EvolvedMekanism | 1.3.0+ | 可选；EM 等级 |
| EvolvedMekanismExtras | 1.2.2+ | 可选；EME 等级 |
| JEI | 19.x | 可选；配方页 |
| Mek-Energistics | 3.1.0+（含 4.0.0-beta1） | 可选；样板自动化 SPI 与公共 API |
| Invtweaks | 1.4.0+ | 可选；界面按钮兼容 |
| AllTheOres / AllTheModium | — | 可选；对应矿石按 `mod_loaded` 条件加载 |
| Ad Astra / Ad Astra Planets | — | 可选；戴斯、耐热金属、紫金与 23 种 Ad Astra Planets 矿 |
| Silent Gear / Undergarden / Occultism / Eternal Starlight / NeoVitae / Replication / Astral Sorcery / AnvilCraft / NeoECOAE / Modern Industrialization | — | 可选；35 种新增矿石的来源模组 |

缺少可选模组时本模组仍会正常启动，只注册当前可用的内容：

- 没有 **MekMM** 时不注册工厂，只保留三台单体机；
- 缺少 EM / MEKE / EME 时只注册对应可用的工厂等级；
- 矿石、中间产物与配方按各自来源模组的加载条件自动跳过。

## 功能

| 内容 | 说明 |
|---|---|
| **四套工厂系列** | 浸出（`leaching`）、高能反应（`cracking`）、等离子化（`plasma_ionizing`）、无限矿石再处理（`reprocessing`）；每套最多 17 级（Mek 4 级 + EM 5 级 + MEKE 4 级 + EME 4 级） |
| **三台单体机** | 化学浸出室、微缩托卡马克、微缩仿星器；没有 MekMM 时也可使用 |
| **吨位与升级** | 四套工厂的 17 级与 Mek / EM / MEKE / EME 安装器链对齐，支持等级安装器搬运能量、物品、化学品与进度；MEKE / EME 支持并行升级与创造升级 |
| **55 种矿石定义** | 原生 7 种、AllTheModium 3 种、Mekanism Extras 1 种、AllTheOres 6 种、Ad Astra 3 种、Ad Astra Planets 23 种，以及其它模组共 12 种；测试实例（未装 AllTheModium / Mekanism Extras）注册 51 种 |
| **完整矿石链** | 每种矿有 10 条本模组配方；38 种自注册 Mek 原生五倍链中间产物与配方，其余沿用来源模组链并由本模组做倍率覆写/去重；再处理配方随可用矿种启用 |
| **再处理工厂** | 污浊粉 + 1000 mB 气态海水 → 粉，输出数量由 `reprocessingMultiplier` 控制；兼容 MekanismElements 的原配方体系 |
| **化学品输入限制** | 仿星器/高能反应工厂只接受 stellarator 配方的化学品（当前为氘氚燃料）；托卡马克/等离子化工厂只接受 tokamak 配方的化学品（当前为反物质）；浸出/再处理按各自配方缓存校验 |
| **自动平分** | GUI 内提供「自动平分」标签页，按槽位平均分配矿词标签物品 |
| **JEI** | 浸出、等离子化、高能反应等配方页；槽位、化学/流体 gauge、进度箭头与悬停用量与机器 GUI 一致 |
| **KubeJS** | 支持 `event.custom` 自定义 `leaching`、`cracking` 与 `plasma_ionizing` 配方 |
| **Mek-Energistics** | 可选接入 Mek-Energistics 的 `IMePatternAutomationHost`（3.1.0+，含 4.0.0-beta1）；样板供应、被动合成、输出接口三张升级卡可用；开放 `com.mppl.api.v1` 公共 API |
| **Invtweaks 兼容** | 在本模组的机器 GUI 中，将 Invtweaks 的外部整理/堆叠按钮放到 GUI 右上角外侧，避免遮挡进度箭头 |
| **玩偶** | 创造栏内提供 `doll_658`–`doll_670` 共 13 个可含水静态玩偶 |

### 等级与升级链

工厂存在时（需要 MekMM），四套系列共用以下等级体系：

- **Mek**：basic → advanced → elite → ultimate
- **EvolvedMekanism**：ultimate → overclocked → quantum → dense → multiversal → creative
- **Mekanism Extras**：ultimate → absolute → supreme → cosmic → infinite
- **EvolvedMekanismExtras**：absolute_overclocked → supreme_quantum → cosmic_dense → infinite_multiversal

四套工厂（浸出、高能反应、等离子化、再处理）的 MEKE / EME 等级都支持并行升级（`upgrade_stack`，每级并行操作数 ×2，8 级为 256×）与创造升级（`upgrade_creative`，瞬间完成且不耗能）。安装堆叠升级后，每个处理列会按并行操作数批量消耗输入/能量并批量产出，提示框显示与 MEKE 工厂一致的「并行」倍率；创造升级不耗能。

### 处理流程与默认数值

```
1 原矿 + 5 mB 反物质          → 325 mB 等离子体（托卡马克，3250×）
1 mB 等离子体 + 1 萤石粉      → 1 个矿球
1 个矿球 + 300 mB 氘氚燃料    → 10 个残片（仿星器，10×）
1 个残片 + 200 熔岩 + 200 王水 → 1 个污浊晶体
1 个污浊晶体 + 200 硫酸       → 200 mB 污浊浆液（Mek 溶解/清洗/结晶链）
1 个原矿 + 200 熔岩 + 200 王水 → 25 个污浊晶体（浸出，25×）
```

粗矿与粗矿块按 2/3 规则配平：`3 粗矿 + 1 份催化剂 → 2×倍矿系数`，`1 粗矿块 + 2 份催化剂 → 6×倍矿系数`。所有倍率与数值都可在配置文件中调整。

| 机器 | 能耗（config 值，J/t，每列） | 储能（config 值，J） | 基础处理时间 |
|---|---|---|---|
| 浸出工厂（17 级） | `factoryUsage = 800`（恒定） | 并行数 × 320,000 J | 200 tick |
| 单体浸出室 | `singleChamberUsage = 200` | 320,000 J | 200 tick |
| 微缩托卡马克 / 微缩仿星器 | `reactorUsage = 800` | `reactorStorage = 1,280,000` J | 200 tick |
| 高能反应工厂 / 等离子化工厂 | `reactorUsage = 800`（恒定） | 并行数 × 1,280,000 J | 200 tick |
| 再处理工厂 | `reprocessingUsage = 500`（恒定） | 并行数 × 40,000 J | 200 tick |

处理速度只由速度升级决定（`ticks = 200 / 等级倍率`）；等级主要增加并行数。Mekanism 对外能量单位为 FE，配置值单位为 J（4 FE = 10 J）。

储罐容量（单位 mB，均可在 `[machines]` 中调整）：

- `singleChamberTankCapacity`（默认 10000）：单体浸出室的液体/化学品罐；浸出工厂 = 该值 × 并行数（MEKE / EME 为并行数²）；
- `tokamakTankCapacity` / `stellaratorTankCapacity`（默认 10000）：微缩托卡马克 / 微缩仿星器储罐；对应工厂按并行数放大（MEKE / EME 为并行数²）；
- `reprocessingTankCapacity`（默认 10000）：再处理工厂的储罐基准。

## 矿石覆盖

`OreKind` 共定义 55 种矿石，按来源模组条件注册：

- **Mekanism 原生**：iron、gold、osmium、copper、tin、lead、uranium
- **AllTheModium**：allthemodium、vibranium、unobtainium
- **Mekanism Extras**：naquadah
- **AllTheOres**：aluminum、iridium、nickel、platinum、silver、zinc
- **Ad Astra**：desh、calorite、ostrum
- **Ad Astra Planets（23 种）**：abyssium、albedon、aurorium、azurane、cassinium、chasmal、cordium、eonyx、ferrolith、helionite、igneum、mordrine、mosaicon、nitralis、nivalum、obscurex、pallorite、shardex、stormium、tempestine、tholinar、umbrite、vesperine
- **其它新增（12 种）**：antimony、azure_silver、cloggrum、crimson_iron、deepsilver、froststeel、hellforged、iesnium、replica、starmetal、titanium、tungsten

Ad Astra 与 Ad Astra Planets 矿种由本模组注册 Mek 原生五倍链中间产物；其余旧矿种沿用来源模组链。矿石、锭与中间产物的具体输出按 `general.recipeOutputPriority` 与当前倍矿配置解析。缺少来源模组时，对应矿种、中间产物和配方不会注册。

## 化学品与自动化

- **仿星器系列**：输入罐只接受 `stellarator` 配方实际使用的化学品（当前为 `mekanismgenerators:fusion_fuel` 氘氚燃料）；
- **托卡马克系列**：输入罐只接受 `tokamak` 配方实际使用的化学品（当前为 `mekanism:antimatter` 反物质）；
- 输入罐同时设置 `canInsert` 与静态 `validator`，管道、化学品容器槽与自动化注入都会拒绝错误化学品；化学品槽位跟随输入罐校验。

### Mek-Energistics（可选）

安装 Mek-Energistics 3.1.0+（4.0.0-beta1 亦可）时：

- 四套工厂系列与三台单体机通过 compat tile 实现 `IMePatternAutomationHost`，并自动注册样板供应器、被动合成、输出接口等升级卡；
- tile ticker 使用 Mekanism 标准的 `TileEntityMekanism.tickServer` 静态注入，AE 供电与样板 I/O 可正常工作；
- 提供 `com.mppl.api.v1` 公共 API：机器描述、host I/O、只读配方目录与配置快照；`MPPLMachineHost` 的忙碌查询为 `isMachineBusy()`（避免与 ME / AE2 的同名默认方法冲突）；
- 详见 [Mek-Energistics 桥接文档](docs/mekenergistics-bridge.md)。

Mek-Energistics 4.0.0-beta1 因性能原因移除了上游的 ME 工厂方块；本模组不依赖 ME 工厂，仍通过 SPI、API、tile 与兼容层接入，不受该变更影响。样板终端的一键编码、样板写入与过期样板检查属于 ME 侧桥接实现。

## KubeJS 自定义配方

```js
ServerEvents.recipes(event => {
  event.custom({
    type: 'mekanism_processing_line_extension:leaching',
    fluid_input:    { amount: 200, tag: 'minecraft:lava' },
    chemical_input: { amount: 200, chemical: 'mekanismelements:aqua_regia' },
    item_input:     { count: 1, tag: 'mekanism_processing_line_extension:fragments/copper' },
    output:         { id: 'mekanism_processing_line_extension:dirty_copper_crystal', count: 1 }
  }).id('kubejs:my_leaching_recipe')
})
```

`leaching` 用于浸出系列，`cracking` 用于高能反应（仿星器）系列，`plasma_ionizing` 用于等离子化（托卡马克）系列。

本模组的残片使用私有标签 `mekanism_processing_line_extension:fragments/<ore>`，不会与 NeoVitae 等其他模组的 `c:fragments/<material>` 交叉消耗。

## 配置

配置文件：`config/mekanism_processing_line_extension-common.toml`。

| 键 | 默认值 | 说明 |
|---|---|---|
| `machines.baseTicks` | 200 | 基础处理时间（tick）；速度升级在此基础上加速 |
| `machines.factoryUsage` | 800 | 浸出工厂每 tick 能耗（J/t，所有等级相同，每列） |
| `machines.singleChamberUsage` | 200 | 单体浸出室每 tick 能耗（J/t） |
| `machines.machineStorage` | 320000 | 储能基准（J）；单体浸出室 = 该值，浸出工厂 = 并行数 × 该值 |
| `machines.singleChamberTankCapacity` | 10000 | 单体浸出室储罐容量（mB） |
| `machines.tokamakTankCapacity` | 10000 | 微缩托卡马克储罐容量（mB） |
| `machines.stellaratorTankCapacity` | 10000 | 微缩仿星器储罐容量（mB） |
| `machines.reactorUsage` | 800 | 微缩托卡马克 / 微缩仿星器及其工厂每 tick 能耗（J/t） |
| `machines.reactorStorage` | 1280000 | 微缩托卡马克 / 微缩仿星器储能（J）；对应工厂 = 并行数 × 该值 |
| `machines.reprocessingUsage` | 500 | 再处理工厂每 tick 能耗（J/t） |
| `machines.reprocessingStorage` | 40000 | 再处理工厂储能基准（J）；工厂 = 并行数 × 该值 |
| `machines.reprocessingTankCapacity` | 10000 | 再处理工厂储罐容量基准（mB） |
| `general.oreDictionary` | 全部 55 种矿（`iron`、`copper`、`desh` 等） | 矿物辞典：只有列表中的矿石 id 会注册整套倍矿配方与全部中间产物；列表外的矿不注册本模组的配方和中间产物。修改后需重启游戏 |
| `general.recipeOutputPriority` | `["minecraft","kubejs","alltheores","neoecoae","modern_industrialization"]` | 标签输出配方的物品命名空间优先级；靠前优先，本模组固定最后 |
| `multipliers.reprocessingMultiplier` | 10 | 1 污浊粉 → 多少份粉 |
| `multipliers.tokamakMultiplier` | 3250 | 托卡马克倍矿系数；需为 `stellaratorRatio` 的整数倍，否则向下取整 |
| `multipliers.stellaratorRatio` | 10 | 仿星器高能反应系数（1 矿球 → 多少残片） |
| `multipliers.leachingMultiplier` | 25 | 浸出倍矿系数（1 原矿 → 多少污浊晶体） |
| `multipliers.enrichmentMultiplier` | 2 | Mek 富集仓倍矿系数 |
| `multipliers.purificationMultiplier` | 3 | Mek 提纯仓倍矿系数 |
| `multipliers.injectionMultiplier` | 4 | Mek 化学压射室倍矿系数 |
| `multipliers.dissolutionMultiplier` | 5 | Mek 化学溶解室倍矿系数 |

数值在运行期读取；修改数值类配置后请重新加载配置或重进世界，倍矿配方才会按新数值重建；`general.oreDictionary` 在注册阶段读取，修改后必须重启游戏。游戏内可通过「模组列表 → 本模组 → Config」打开 NeoForge 的 `ConfigurationScreen` 配置界面。

### 系数为 0 与矿物辞典

- 任一 `multipliers.*` 系数设为 0 时，对应机器的原矿 / 粗矿 / 粗矿块配方不注册，避免生成产出为 0 的配方；其它机器的中间产物配方（如 `from_shard`、`from_crystal`、富集/压射/提纯/溶解的中间产物转换）仍保留。
- 高能反应（仿星器）与再处理机器没有原矿输入配方，它们的配方产出全部由对应系数控制；系数为 0 时这两种机器的配方整体不注册。托卡马克系数为 0 时，高能反应系数会自动按 0 处理（配置里的原值不改写），因此整条等离子体 / 高能链关闭。
- 矿物辞典外的矿石不仅不注册本模组配方，也不注册本模组添加的物品/化学品中间产物；来源模组自身的物品和配方（如果存在）不受影响。`recipeOutputPriority` / 系数仍可在运行期通过配置重载生效（矿石辞典除外）。

## 构建

需要 JDK 21 与 Gradle 8.10+。第三方依赖 jar 因各自许可原因不随仓库分发，请将对应版本的 jar 放入 `libs/`：

```text
libs/Mekanism-1.21.1-10.7.19.85.jar
libs/MekanismGenerators-1.21.1-10.7.19.85.jar
libs/MekanismElements-1.21.1-3.0.30-NeoForge.jar
libs/mekmm-1.21.1-1.4.2.jar
libs/evolvedmekanism-1.21.1-1.3.0-fix3.jar
libs/igleelib.jar
libs/mekanism_extras.jar
libs/emextras.jar
libs/jei-1.21.1-neoforge-19.70.0.469.jar
libs/mekenergistics-3.1.0.jar
libs/patchouli-1.21.1-93-NEOFORGE.jar
```

```bash
gradle build
gradle runData
```

如果开发机无法访问 `maven.neoforged.net`，可以使用仓库内的 `mirror.init.gradle`：

```bash
gradle --init-script mirror.init.gradle build
```

`runData` 会重新生成 `src/generated/resources` 下的配方、模型、方块状态与语言文件。生成结果已加入主资源集，`.cache/**` 不会打进 jar。

## 自动化冒烟测试

`run-smoke.ps1` 会依次完成：构建 → 部署到测试实例 → 启动游戏 → 服务端自检（配方、倍率、物品/化学品 I/O、掉落、升级与 ME SPI）→ 客户端 GUI/JEI 探针与截图 → 汇总崩溃报告。

```powershell
$env:MPPL_INSTANCE = '<整合包实例目录>'   # 含 mods/logs 的版本目录
$env:MPPL_LAUNCHER = '<启动脚本.bat>'      # 可选，PCL 启动脚本
$env:GRADLE_EXE    = '<gradle.bat>'        # 可选
pwsh -File .\run-smoke.ps1 -World '<测试世界>'
```

## 目录结构

```text
src/main/java/com/mppl/          模组源码
  api/v1/                        公共 API（机器描述、host I/O、配方目录、快照）
  compat/mekenergistics/         Mek-Energistics 可选兼容层
  content/                       方块、tile、矿石与工厂系列
  client/                        GUI、JEI 与客户端事件
  datagen/                       数据生成
  recipe/                        配方类型、缓存与 Mek 配方覆写
  registration/                  方块、物品、tile、容器注册
src/main/resources/              静态资源与手写资源
src/generated/resources/         runData 生成的资源
docs/                            设计文档与 ME 桥接说明
tools/                           贴图/模型生成脚本
blockbench/                      .bbmodel 源文件
shots/                           截图
run-smoke.ps1                    自动化冒烟脚本
mirror.init.gradle               国内镜像初始化脚本
```

## 许可

本项目使用 MIT 许可，详见 [LICENSE](LICENSE)。Mekanism 及其附属模组的素材与代码版权归各自作者所有；本仓库不包含其 jar 文件。
