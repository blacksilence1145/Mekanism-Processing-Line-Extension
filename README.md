# 通用机械：倍矿产线（Mekanism: Processing Line Extension）

**版本 1.0.0-release**

Minecraft 1.21.1 · NeoForge 21.1.266+ · Mekanism 10.7.19+

本模组是 Mekanism 的倍矿产线扩展：在原生五倍矿流程之外，提供五套各最多 17 级的工厂（浸出、高能反应、等离子化、再处理、研磨）、五台单体机（化学浸出室、微缩托卡马克、微缩仿星器、化学品异步处理工厂、研磨机）、3×3×3 大型化学品异步处理工厂，以及 5×2×3 集成矿物处理系统。默认最高可将 1 个矿石放大到 **3250 倍**产出（倍率可在配置中调整）。化学品异步处理工厂在运行时展开 `chemical_infusing` 配方树并异步合成目标产物；砂叶可研磨成粉，与含卤矿物粉进一步制造致密粉方块，再经 Mek 富集仓富集成矿粉并倍矿；钨、钨钢与砂叶系列拥有独立的物品、中间产物和配方，钨钢采用 `tungstensteel` 命名并接入通用矿辞标签；浸出、仿星器、托卡马克、再处理机器与集成矿物处理系统支持化学品升级；集成机的 300×235 U 形链 GUI 提供机器槽原位切换、9×n 可滚动输出缓存、固定端口布局和统一的中英文物品描述。模组还提供可选的 Mystical Agriculture 作物联动、Mek-Energistics 样板自动化接入与 `com.mppl.api.v1` 公共 API。

## 前置

| 模组 | 版本 | 说明 |
|---|---|---|
| Minecraft | 1.21.1 | 必需 |
| NeoForge | 21.1+（开发/测试：21.1.268） | 必需 |
| Mekanism | 10.7.19+ | 必需 |
| MekanismElements | 3.0+ | 必需；浸出配方使用 `mekanismelements:aqua_regia` 王水 |
| Mekanism Generators | 10.7.19+ | 运行期需要；提供氘氚燃料与仿星器配方中的聚变燃料 |
| MekMM | 1.4.2+ | 必需；五套工厂系列与银矿浸出配方依赖它 |
| Mekanism Extras | 1.4.1+ | 可选；MEKE 等级与硅岩矿种 |
| EvolvedMekanism | 1.3.0+ | 可选；EM 等级 |
| EvolvedMekanismExtras | 1.2.2+ | 可选；EME 等级 |
| JEI | 19.x | 可选；配方页 |
| Mek-Energistics | 3.1.0+（含 4.0.0-beta1） | 可选；样板自动化 SPI 与公共 API |
| Invtweaks | 1.4.0+ | 可选；界面按钮兼容 |
| Mystical Agriculture | 8.0.30+ | 可选；安装后注册砂叶与钨作物、精华和种子（钨作物 4 级）；未安装时不加载联动的类 |
| AllTheOres / AllTheModium | — | 可选；对应矿石按 `mod_loaded` 条件加载 |
| AlmostUnified | — | 可选；统一本模组与其它模组的钨/材料配方冲突 |
| Ad Astra / Ad Astra Planets | — | 可选；戴斯、耐热金属、紫金与 23 种 Ad Astra Planets 矿 |
| Silent Gear / Undergarden / Occultism / Eternal Starlight / NeoVitae / Replication / Astral Sorcery / AnvilCraft / NeoECOAE / Modern Industrialization | — | 可选；35 种新增矿石的来源模组 |

**MekMM 是必需依赖**，缺少时游戏不会启动；工厂注册不依赖额外的 MekMM 存在性门限。其余可选依赖缺失时本模组仍会正常启动，只注册当前可用的内容：

- 缺少 EM / MEKE / EME 时只注册对应可用的工厂等级；
- 矿石、中间产物与配方按各自来源模组的加载条件自动跳过（钨系列例外，见下文）。

## 功能

| 内容 | 说明 |
|---|---|
| **五套工厂系列** | 浸出（`leaching`）、高能反应（`cracking`）、等离子化（`plasma_ionizing`）、无限矿石再处理（`reprocessing`）、研磨（`grinding`）；每套最多 17 级（Mek 4 级 + EM 5 级 + MEKE 4 级 + EME 4 级） |
| **五台单体机** | 化学浸出室、微缩托卡马克、微缩仿星器、化学品异步处理工厂、研磨机 |
| **化学品异步处理工厂** | 10 个输入罐 + 5 个内部中间体罐 + 1 个输出罐 + 1 个额外化学品储罐槽；运行时展开全部 `mekanism:chemical_infusing` 配方树，用 4 个并行虚拟灌注进程真正异步执行；玩家显式选择目标/停点变体；输入罐与中间体罐按所选变体分配；同一标签下全是叶子的候选化学品会折叠成一个通用输入罐/方案；界面删除单一进度箭头，提供进程/中间体面板；几何/碰撞采用 MekMM 液化工厂并集形状（四朝向） |
| **大型化学品异步处理工厂** | 3×3×3 控制器+26 个不可见 bounding block；碰撞/选择形状为两格高（3×3×2），顶层仍是不可见/待补正式模型；背面 6 个、左右两侧底部各 2 个、正面底部中心 1 个化学品口，共 10 个通用化学品输入面；正面底部中心 1 个输出面；左右两侧底部中间各 1 个输电口；控制器自身也暴露同一批化学品/能量能力（供 Jade 与贴近控制器的管道使用），固定端口仍保留；内部复用单体的 10 输入罐、5 中间体罐、4 个异步进程与同一套目标/变体逻辑；当前占位模型仍只覆盖 3×3×2，顶层正式模型待补（标准 BlockElement 的 y 上限为 32），端口以 6×6 发光 LED 环标示，物品栏/手持视图按 MEKMM 大型机器比例缩小；能耗 100 J/t/活跃进程、储能 4,096,000 J、输入/中间体罐 5,000,000 mB、输出罐 10,000,000 mB（对应 MekMM 大型化学灌注器） |
| **集成矿物处理系统** | 5×2×3，控制器在正面底层中心；10 个真实机器槽驱动完整 10 阶段链，支持 1-10、4-10、5-10、8-10、9-10 五条原矿入口路线；每个槽接受对应工序单体机与 17 级工厂（1/3/4 为我方三线工厂；2 保持 Mekanism 单反质子合成器或 MekMM 大型反质子合成器（1/64 并行）；5-10 为 Mek/MekMM/EM/MEKE/EME 对应工厂族），模块基础并行取该等级 `processes`、不额外乘 tier 系数，不读取模块自身升级/能量/储能；洗涤阶段按 Mekanism 洗涤配方原始的 1 tick / 1 mB 计时（不再套用 200 tick），工厂并行数真实作用于每次 1 mB 洗涤操作，因此不会出现“并行升级无效”的假象；氟石粉输入按 `#c:dusts/fluorite` 标签计料，支持 AllTheOres 等任意同标签变体；一体机的速度/并行/创造/化学/能量升级统一作用于全部阶段（化学品升级按原版效率公式降低化学消耗）；正面为矿石输入与污浊矿粉输出，背面 10 个端口（按背面视角上层从左到右：化学品、电力、化学品、氟石粉物品、化学品；下层：化学品、流体、化学品、流体、化学品；共 6 化学、2 流体、1 氟石粉物品、1 能量），共 12 个固定端口，控制器自身也暴露同一批外部储罐/能量与物品输入输出（Jade 可读取全部储罐与能量），固定端口仍保留；6 个中间物品槽只读，3 个内部罐、6 个外部化学品罐与 2 个外部流体罐的容量均为 3,240,000 mB；U 形链的矿石输入、氟石粉输入、6 个中间物品缓存和末端成品槽容量均为 32768，9×n 输出缓存每槽容量为 4096；GUI（300×235）为紧凑 U 形链：上排矿石输入 + 缓存 1–5，下排从左到右为绿色输电口、单个成品槽、缓存 9–6；下排 6–10 相对上排左错半格并整体上移；箭头为 5 个向右、5→6 用按阶段进度填充的 `ProgressType.INSTALLING`、下排 4 个向左；横向箭头为 `SMALL_RIGHT`/`SMALL_LEFT`（槽与箭头常规间隙 2–3px），阶段 2–10 整体右移 4px，使 1 号等离子体 gauge 与 stage2 箭头之间留出 4px，不再粘连；L 箭头贴图采用与它们相同的浅灰/白/黄配色，竖段对齐上方缓存 gauge 中线，横臂与下排横向箭头水平对齐；输电条固定在最右侧，与 stage5 gauge 留 6px，GUI 右侧保留边距；点击“机器/Machines”按钮时，仅把阶段 1–10 的产物槽（含三个化学品缓存 gauge 和末端单个成品槽）原位替换成对应机器槽，箭头、催化剂 bar、矿输入、氟石粉、输电口和 9×n 输出缓存都继续显示，空槽加号和未启用灰显保留；不显示头部矿物名称/倍矿系数/状态文字，也不显示“物品栏”标签（标题保留），9×n 缓存与玩家物品栏之间只留基本间距；催化剂统一为工厂底部同款无边框/无刻度 bar（原色填充）：水平 30×3，按对应进度箭头水平居中并放在箭头上方（顶部 y=29，第 4 步王水/熔岩两条仍以上下 y=24/29 叠放），底部 HCl/O₂ 条也从缓存下方移到对应箭头上方 y=70；第 2 步氟石粉物品槽移到 1–2 号缓存之间的箭头上方；第 6 步水单独改为 4×30 竖直流体 bar，放在 L 箭头右侧；化学品中间缓存仍是链中 gauge；未启用阶段原位灰显；非输出物品槽与链中化学品 gauge 红框、绿色输电口保持绿色、仅成品输出槽蓝框；输出区为 9×n 蓝色输出缓存区（位于主区与玩家物品栏之间，固定显示两行，支持滚轮和右侧可拖动纵向滑块滚动，n 默认 6、范围 6–1024，每槽 4096；n=6 时共 54 格），外加 U 形链末端 1 个蓝色成品单槽（容量 32768），总输出槽 **9n+1**；粉碎进程先填末端单槽再填 9×n 区；物品输出口与 ME item outputs 暴露全部 9n+1 个槽；基础能耗 15,000 J/t、储能 10,240,000,000 J；当前以六面 `machine_top_simple` 占位模型 + BER 绘制 5×2×3 机身和 6×6 自发光 LED 端口（物品铜色、流体蓝色、化学品黄色、能量绿色），正式分体模型待补；机器物品带内容物时 Shift 详情可正常回读物品/流体/化学品/能量（兼容 Mek-Energistics 的 72 个样板槽）；带内容物的一体机重新放置后若目标选择丢失，会从内部等离子体/浆液/中间物品恢复同一矿物的目标并继续处理；量筒滴管对每个催化剂 bar / 缓存 gauge 使用各自真实罐索引，不再统一吸出反物质；玩家滴管可通过空方向视图抽出内部缓存，但不可注入，带方向的外部自动化视图保持只读 |
| **砂叶与研磨倍矿** | 砂叶花可自然生成于平原/向日葵平原/深岩洞穴/滴水石洞穴，带 `minecraft:flowers` / `c:flowers` 等标签；砂叶可粉碎成砂叶粉；研磨机/研磨工厂以 1 份**含卤\<矿物\>粉** + 1 份砂叶粉产出 `grindingMultiplier` 份致密粉 `dense_<ore>_dust`；致密粉使用下落方块行为与沙子方块属性，可用 `c:dense_dusts` 物品/方块标签和 `c:dense_dusts/<ore>` 子标签识别，**不再烧炼成锭**，而是进入 Mek 富集仓 1:1 富集为对应 `c:dusts/<ore>` 矿粉；贴图由 `dense_dust.png` 模板按 `OreKind.tint()` 着色；`grindingMultiplier=0` 时只取消研磨配方，致密粉方块仍注册；单机/工厂 GUI 与 JEI 参考融合机，几何照抄 MekMM 压模工厂 |
| **吨位与升级** | 五套工厂的 17 级与 Mek / EM / MEKE / EME 安装器链对齐，支持等级安装器搬运能量、物品、化学品与进度；MEKE / EME 支持并行升级与创造升级；浸出室/浸出工厂、微缩仿星器/仿星器工厂、微缩托卡马克/托卡马克工厂、我方再处理工厂与集成矿物处理系统均支持化学品升级（`upgrade_chemical`），并沿用 Mekanism 原版化学品效率公式；MekanismElements 的再处理单体机不做强制兼容 |
| **56 种矿石定义** | 原生 7 种、AllTheModium 3 种、Mekanism Extras 1 种、AllTheOres 6 种、Ad Astra 3 种、Ad Astra Planets 23 种、其它模组 12 种，以及本模组钴；实际注册数量随来源模组加载情况变化 |
| **完整矿石链** | 每种矿有 10 条本模组配方；自注册矿种有自己的 Mek 原生五倍链中间产物与配方，其余沿用来源模组链并由本模组做倍率覆写/去重；再处理配方随可用矿种启用。钨系列物品、中间产物和处理配方始终注册（无论其它模组是否也注册钨），配方冲突交给 AlmostUnified；钨矿世界生成仍仅在缺少 AnvilCraft / NeoECOAE 时启用。本模组新增钴系列，物品与钨系列基础物品一一对应，并注册钴矿/深层钴矿世界生成、矿辞和标准矿石链。`enriched_tungsten`（物品显示名“富集钨”，化学品显示名“钨”）、`tungstensteel_block` 与 `tungstensteel_casing` 始终注册 |
| **再处理工厂** | 污浊粉 + 1000 mB 气态海水 → **含卤\<矿物\>粉**（如含卤铁粉），输出数量由 `reprocessingMultiplier` 控制；兼容 MekanismElements 的原配方体系；`reprocessingMultiplier=0` 时不注册所有再处理配方及含卤矿物粉物品 |
| **化学品输入限制** | 仿星器/高能反应工厂只接受 stellarator 配方的化学品（当前为氘氚燃料）；托卡马克/等离子化工厂只接受 tokamak 配方的化学品（当前为反物质）；浸出/再处理按各自配方缓存校验；异步处理工厂按当前目标/变体分配输入与中间体罐，输入罐只接受分到的化学品 |
| **自动平分** | GUI 内提供「自动平分」标签页，按槽位平均分配矿词标签物品 |
| **JEI** | 浸出、等离子化、高能反应、化学品异步处理、研磨等配方页；其它机器的槽位、化学/流体 gauge 与进度箭头和机器 GUI 一致；异步处理页展示内部方案的叶子/产量/操作数/层数，标签分组合并为一个输入 |
| **KubeJS** | 支持 `event.custom` 自定义 `leaching`、`cracking` 与 `plasma_ionizing` 配方；KubeJS 写入的 `mekanism:chemical_infusing` 配方会被异步处理工厂自动识别 |
| **神秘农业联动（可选）** | 安装 Mystical Agriculture 时注册砂叶与钨作物、对应的精华与种子（MA 命名空间）；砂叶种子材料使用 `c:dusts/sandleaf`，钨种子材料使用 `c:ingots/tungsten`；钨作物为 4 级、使用 ingot 模板与钨色；此外提供 8 钨精华 → 8 钨锭、8 砂叶精华 → 16 砂叶的环形配方；未安装时不加载兼容类 |
| **Mek-Energistics** | 可选接入 Mek-Energistics 的 `IMePatternAutomationHost`（3.1.0+，含 4.0.0-beta1）；全部工厂系列、单体机、研磨机、化学品异步处理工厂、大型异步工厂与集成矿物处理系统均接入 SPI；样板供应、被动合成、输出接口三张升级卡可用；开放 `com.mppl.api.v1` 公共 API |
| **Invtweaks 兼容** | 在本模组的机器 GUI 中，将 Invtweaks 的外部整理/堆叠按钮放到 GUI 右上角外侧，避免遮挡进度箭头；集成矿物处理系统 GUI 直接移除这两个外部按钮，不与链上的箭头重叠 |
| **物品描述** | 五套分级工厂、化学浸出室、微缩托卡马克、微缩仿星器、研磨机、化学品异步/大型异步工厂、集成矿物处理系统与钨钢机壳均提供中英文 Shift+N 描述 |
| **模组 Logo** | 暂以基础浸出工厂正面贴图（含顶部 LED 灯条）作为占位 logo |
| **玩偶** | 创造栏内提供 `doll_658`–`doll_670` 共 13 个可含水静态玩偶 |

### 等级与升级链

工厂（MekMM 为必需依赖），五套系列共用以下等级体系：

- **Mek**：basic → advanced → elite → ultimate
- **EvolvedMekanism**：ultimate → overclocked → quantum → dense → multiversal → creative
- **Mekanism Extras**：ultimate → absolute → supreme → cosmic → infinite
- **EvolvedMekanismExtras**：absolute_overclocked → supreme_quantum → cosmic_dense → infinite_multiversal

五套工厂（浸出、高能反应、等离子化、再处理、研磨）的 MEKE / EME 等级都支持并行升级（`upgrade_stack`，每级并行操作数 ×2，8 级为 256×）与创造升级（`upgrade_creative`，瞬间完成且不耗能）。安装堆叠升级后，每个处理列会按并行操作数批量消耗输入/能量并批量产出，提示框显示与 MEKE 工厂一致的「并行」倍率；创造升级不耗能。

前四套工厂（浸出、高能反应、等离子化、再处理）的 GUI 使用统一紧凑布局：底部流体/化学品横条在最后一列左侧收尾，DUMP 移到最右物品输出槽下方（等离子化工厂没有物品输出槽时放在最右输出 gauge 下方），竖直电量条贴到最右列右侧（4px 间隙）。7 列以上的宽工厂使用紧凑布局；3/5 列工厂保持 176px 标准宽度和原列位置。研磨工厂使用融合机风格的界面，没有底部流体/化学品横条，额外砂叶粉槽位于左下（8,65）；工厂 GUI 高度为 184、玩家物品栏从 y=102 开始，在输出行（y=65）与物品栏之间留出空隙；单体研磨机仍为 166 高。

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
| 研磨工厂（17 级） | `factoryUsage = 800`（恒定） | 并行数 × 320,000 J | 200 tick |
| 单体研磨机 | `grinderUsage = 50`（对齐 Mekanism 融合机） | `grinderStorage = 40,000` J | 200 tick |
| 微缩托卡马克 / 微缩仿星器 | `reactorUsage = 800` | `reactorStorage = 1,280,000` J | 200 tick |
| 高能反应工厂 / 等离子化工厂 | `reactorUsage = 800`（恒定） | 并行数 × 1,280,000 J | 200 tick |
| 再处理工厂 | `reprocessingUsage = 500`（恒定） | 并行数 × 40,000 J | 200 tick |
| 化学品异步处理工厂 | `chemicalAsyncUsage = 800`（每个活跃虚拟进程） | 1,280,000 J | 每次等效灌注操作 `chemicalAsyncTicksPerOperation = 1` tick |
| 大型化学品异步处理工厂 | `largeChemicalAsyncUsage = 100`（每个活跃虚拟进程，对齐 MekMM 大型化学灌注器） | `largeChemicalAsyncStorage = 4,096,000` J | 同上；固定 4 个虚拟进程，无速度升级时处理速度为小型的 4 倍，速度升级按 `largeChemicalAsyncSpeedMultiplier × max(1,n) × 2^n` 放大（8 次升级为 8192 倍，默认 `largeChemicalAsyncSpeedMultiplier = 4.0`） |

处理速度由速度升级决定（`ticks = 200 / 等级倍率`）；等级主要增加并行数。化学品异步工厂的速度升级按 Mek 化学灌注器的缓存配方规则计算（见下方“速度升级与批量合并”），不是 `ticks = 200 / 等级倍率`；能量仍沿用 Mekanism 原版公式，不使用线性功率改写。Mekanism 对外能量单位为 FE，配置值单位为 J（4 FE = 10 J）。

储罐容量（单位 mB，均可在 `[machines]` 中调整）：

- `singleChamberTankCapacity`（默认 10000）：单体浸出室的液体/化学品罐；浸出工厂 = 该值 × 并行数（MEKE / EME 为并行数²）；
- `tokamakTankCapacity` / `stellaratorTankCapacity`（默认 10000）：微缩托卡马克 / 微缩仿星器储罐；对应工厂按并行数放大（MEKE / EME 为并行数²）；
- `reprocessingTankCapacity`（默认 10000）：再处理工厂的储罐基准；
- `chemicalAsyncTankCapacity`（默认 10000）：单体化学品异步处理工厂每个输入/中间体/输出罐的容量；
- `largeChemicalAsyncInputTankCapacity`（默认 5000000）与 `largeChemicalAsyncOutputTankCapacity`（默认 10000000）：大型异步工厂的输入/中间体罐与输出罐容量（对齐 MekMM 大型化学灌注器）。

### 化学品异步处理工厂

`chemical_asynchronous_processing_factory` 是本模组的单体机器（不是 MekMM 的工厂方块）；3×3×3 的 `large_chemical_asynchronous_processing_factory` 复用同一套核心逻辑：

- **结构**：10 个化学品输入罐 + 5 个**内部中间体罐** + 1 个输出化学品罐 + 能量 + 1 个额外化学品储罐物品槽。中间体罐不暴露为可抽取/注入接口，只在机器内部参与配方节点流转，并以只读视图供 Jade 显示；输出罐只由内部写入、可被管道/弹出器抽出。输入罐默认只进不出（侧配置 INPUT）。额外槽位于 GUI 左下 (7,55)，放入 Mekanism 化学品储罐（包括创造储罐）后每 tick 自动把当前变体允许、且有对应输入罐的化学品抽入机器。
- **外观/碰撞**：模型几何改用 MekMM 液化工厂（Liquifying Factory），正面保留本模组 9 端口贴图；顶面改用无强化筋的 `machine_top_simple`，侧面/底面/背面/内部按新几何重新映射。方块通过 `withCustomShape` 注册与几何一致的并集碰撞/遮挡形状（背面端口凸出 0.02），四个朝向分别旋转；修复了完整方块形状导致的相邻方块面被错误剔除。
- **输入罐分配**：选定目标/停点变体后，按该变体的叶子原料合集逐个占用罐位（一种化学品独占一个罐）。同一标签下如果所有候选都是叶子，缓存层把它们折叠成一个通用输入罐/一个方案（代表取按 ID 排序的第一个候选），任意候选均可灌入该罐；因此 `c:nitrogen` 在同时有 MekanismElements 与 EvolvedMekanism 氮时只占一个罐、一个方案。候选中有可继续生产的化学品时仍按子方案展开。空闲罐不接受任何化学品；鼠标悬停显示「输入: 化学品」、「任意 <标签/候选>」或「空闲（不接受化学品）」。超上限的变体会被缓存层跳过。
- **配方来源**：运行时扫描所有已加载的 `mekanism:chemical_infusing` 配方（包括其他模组和 KubeJS 写入的），递归展开并缓存方案；不写固定配方 JSON。`/reload` 或数据包/KubeJS 配方变化后重建计划缓存，并清空机器的目标（见下）。
- **目标/停点变体**：必须由玩家用机器 GUI 的「目标」按钮在列表里显式选择，不会自动选择。缓存把“停点集合”分组为可见变体，而不是生成全部上下游冗余组合；王水 5 个中间体的 32 个原始停点子集去重为 10 个有效组。停点组内仍可能有多个生产者子方案，机器自动选择可执行的那个。停点会改变最小整数批，所以不同停点组的每批产量/操作数不必相同（例如停在硝酸是 1 mB / 4 次，停在硝酸+氯化氢是 1 mB / 1 次，完整展开是 8 mB / 51 次）。两个氮源折叠在同一个标签输入方案中，不各自占罐。
- **异步执行**：机器有 4 个固定虚拟灌注进程，仍是通用进程池而非逐节点固定进程。每个进程在执行方向上从目标向下游到叶子领取可执行节点，节点真正消费输入、把产物写入内部中间体罐，直到最终节点写入输出。所有进程共享同一组中间体罐与预算；输出容量按整批预留，防止并发超填。只有叶子原料足够、输出空间足够、中间体罐为空时才会开始新批。输入在操作开始时扣除；能量按每个活跃进程每 tick 计费，速度升级按标准机制加速。
- **速度升级与批量合并**：速度升级严格按 Mek 化学灌注器的缓存配方规则计算操作倍率。设实际安装的速度升级数为 `n`：小型异步工厂 `S = 2^n`；大型异步工厂 `S = largeChemicalAsyncSpeedMultiplier × max(1, n) × 2^n`，其中 `largeChemicalAsyncSpeedMultiplier` 默认 `4.0`（对应 MekMM 大型化学灌注器的 `baseOperations` 常数）。王水全展开基础批为 8 mB / 51 次操作：无速度升级时小型 `S=1`、大型 `S=4`；标准 8 次速度升级时小型 `S=256`、大型 `S=8192`（与 MekMM 大型化学灌注器相对单个未升级小型的 8192 倍一致）；`useless_mod` 的 16 次升级时大型 `S=4×16×2^16=4,194,304`。一次作业合并的基础批数 `B = clamp(ceil(S), 1, 4194304)`，实际 `B` 再受输入原料库存、输出罐空间与整数溢出限制；资源不足时自动按可执行批数启动，不等待凑满。每个节点的操作数、叶子需求、中间体流量与目标产出都乘以 `B`，因此这是多批合并而非无代价增产。这样高速度下 4 个进程不再因 5 层依赖而空转，处理吞吐随上述 `S` 提升；能量消耗仍按 Mekanism 原版 `MachineEnergyContainer` 公式（满速需要足够电力或能量升级）。超过 16 次速度升级或修改 `largeChemicalAsyncSpeedMultiplier` 后，操作/批量倍率也会继续生效，但封顶为 4,194,304。进程面板底部在“进程 x/4”下一行显示当前作业的 `批量×B`；目标选择界面把方案数值标为“基础每批”。
- **最小批**：用精确有理数展开，并按“每个内部灌注节点的操作次数都是整数”取最小整数批；例如 8 mB 王水 = 6 氮 + 42 氢气 + 24 氯 + 21 氧气 + 4 水蒸气，共 51 次等效灌注操作、5 层、5 个中间体。`chemicalAsyncTicksPerOperation` 控制每次等效操作的基础 tick。
- **大型机器**：`large_chemical_asynchronous_processing_factory` 是 3×3×3 结构，控制器在底面中心，其余 26 格由 `AttributeHasBounding` 自动生成；顶层为纯结构层，现有端口仍位于下两层（当前占位模型只画到 3×3×2，正式顶层模型待补）。背面 3×2 六个、左右两面底部各两个、正面底部中心一个化学品输入面，共 10 个输入面；正面底部中心一个输出面；左右两面底部中间各一个输电口。控制器自身也暴露化学品/能量能力，外部可通过控制器外壳或固定端口访问；背面底角同时是背面/侧面的输入面。无速度升级时处理速度为小型的 4 倍（`largeChemicalAsyncSpeedMultiplier = 4.0`，对应 MekMM 大型化学灌注器 `baseOperations` 常数）；8 次标准速度升级时速度倍率为 `4×8×2^8 = 8192`，基础批合并份数同倍率。所有输入面通用，每个输入面都能向当前变体允许的任意输入罐投料，不做固定端口→罐映射。数值对齐 MekMM 大型化学灌注器：`largeChemicalAsyncUsage = 100` J/t/活跃进程、`largeChemicalAsyncStorage = 4,096,000` J、输入/中间体罐 5,000,000 mB、输出罐 10,000,000 mB；固定 4 个虚拟进程。
- **界面**：主界面显示 10 个输入罐、额外化学品储罐槽和目标/变体文字；「进程」按钮切到同容器面板，显示 5 个中间体罐 + 4 个进程行（当前节点产物、状态、节点进度条）+ 运行中进程数。界面不显示单一进度箭头；目标文字/按钮、Dump、能量条和升级页签保留；「目标」按钮打开目标/停点变体列表。大型版本复用同一界面，但隐藏侧面配置页签。
- **Dump**：清空全部输入罐与内部中间体罐并复位当前进程/批次；目标与所选变体保留，输出罐保留。未选目标时也可用 Dump 清罐。
- **`/reload`**：暂停当前批次（复位进程，保留输入/中间体/输出罐内化学品），目标/变体置为无，之后需要玩家重新选择；`/reload` 后下一 tick 重建运行时计划缓存。
- **JEI**：分类「化学品异步处理」中每条配方一个内部方案，显示叶子输入 gauge、输出 gauge、每批产量、总操作数、层数、原料种类与配方节点数。当前 JEI 仍逐条展示内部方案（含停点组的子方案），选择界面才按停点组聚合；标签分组合并后条目数减少，但不同停点子方案仍可能在 JEI 中分别展示。
- **Mek-Energistics**：单体与大型异步工厂均已接入 `IMePatternAutomationHost`，暴露 10 个化学品输入罐、输出罐、能量容器与手动额外储罐槽，可安装样板供应/被动合成/输出接口升级卡。
- **暂未实现**：可配置 K、停点/禁用目标白名单配置、KubeJS 自定义一步配方（只自动识别 `chemical_infusing`）；公共 API 目录尚未把这台机器的异步方案作为独立机器条目暴露（ME SPI 已接入）。

### 研磨机、致密粉与砂叶

- **机器**：单体 `grinder` 与 17 级 `grinding_factory`。研磨工厂与其他工厂系列一样属于 MekMM 工厂体系（MekMM 为必需依赖）。单机与工厂几何均照抄 MekMM 压模工厂（15 个元素盒），并注册随朝向旋转的并集碰撞形状。单体研磨机正面使用独立贴图（金色研磨轮，无警戒线），顶面使用 `machine_top_simple`，侧面/背面改用无警戒线的单体机贴图；研磨工厂顶面使用 `factory_top_simple`。
- **配方类型**：本模组自定义 `mekanism_processing_line_extension:grinding`。字段为 `main_input`（`c:halogen_remaining_dusts/<ore>` 含卤矿物粉，数量 1）、`extra_input`（`c:dusts/sandleaf`，数量 1）与 `output`（`dense_<ore>_dust`，基础数量 1）。配方 JSON 的 `output` 是基础产出；运行时/界面按 `multipliers.grindingMultiplier` 放大。研磨配方额外带有 `scale_enabled = reprocessing` 条件，因此再处理系数为 0 时它们也随含卤矿物粉一起不可用。
- **产出与致密粉**：每次研磨消耗 1 份含卤矿物粉与 1 份砂叶粉，产出 `grindingMultiplier` 份致密粉。致密粉有 `c:dense_dusts/<ore>` 标签；**所有致密粉烧炼/高炉成锭配方已删除**，改为在 Mek 富集仓中以 1 份致密粉 1:1 富集为对应 `c:dusts/<ore>` 矿粉（再按普通矿粉流程使用）。工厂同一时刻只有一份共享砂叶粉槽；多列并发结算时按槽内实际剩余砂叶粉数量封顶。致密粉是下落方块，使用沙子属性、无沙子标签；贴图由 `dense_dust.png` 模板按 `OreKind.tint()` 着色，保留 `c:dense_dusts` 物品标签并带有同名方块标签。
- **含卤矿物粉**：每个矿种新增 `halogen_remaining_<ore>_dust`（如 `halogen_remaining_iron_dust`），中文名「含卤\<矿物\>粉」（如含卤铁粉），父标签 `c:halogen_remaining_dusts`，子标签 `c:halogen_remaining_dusts/<ore>`。再处理工厂产出该物品，研磨机以该物品为输入；`reprocessingMultiplier=0` 时该物品与所有再处理配方一起不注册。贴图暂用各矿污浊粉贴图，将共享的 47 个灰色像素层替换为白色作为占位。创造栏中每种矿物的含卤粉排在其致密粉之前。
- **再处理**：1 污浊粉 + 1000 mB 气态海水 → `reprocessingMultiplier` 份含卤矿物粉；基础 7 矿由覆写 MekanismElements 配方实现，其它矿注入 `mekanism_processing_line_extension:infinity_ore_reprocessing` 同类型配方。系数为 0 时不注册所有再处理配方及含卤矿物粉物品。
- **GUI/JEI**：单机参考 Mekanism 融合机 GUI（能量槽、主输入、额外输入、输出、上箭头、`ProgressType.BAR` 盒状进度条）；工厂使用回箭头（`ProgressType.DOWN`），额外输入槽共享并位于 (8,65)。工厂 GUI 高度 184、玩家物品栏从 y=102 开始，在输出行与物品栏之间留出空隙。JEI 分类 144×54，布局参考融合机：两个物品输入槽、一个输出槽、能量槽、上箭头、盒状进度条；槽位使用 Mekanism 的 input/extra/output/power 槽位贴图，物品热区落在槽框内 1px，右侧绘制 6×54 能量条并在能量槽叠加闪电 overlay，输出数量按当前倍率显示。
- **砂叶**：`sandleaf` 是可放置的花，没有种子；注册 `minecraft:flowers`、`minecraft:small_flowers`、`c:flowers` 等方块/物品标签，以及平原/向日葵平原/深岩洞穴/滴水石洞穴的世界生成。`sandleaf_dust` 由砂叶通过 `mekanism:crushing` 获得，并带 `c:dusts/sandleaf` 标签；其贴图使用 Mekanism `bio_fuel` 物品贴图换色为砂叶金色。其它模组的种植机/蜜蜂等可读取花标签；安装 Mystical Agriculture 时另注册砂叶作物、精华与种子。
- **开关**：`multipliers.grindingMultiplier = 0` 时不注册研磨配方，但致密粉方块、方块物品、标签与模型仍始终注册，JEI 研磨分类为空；该值在注册阶段读取，0 与正数之间切换必须重启游戏。`multipliers.reprocessingMultiplier = 0` 时不注册含卤矿物粉物品及所有再处理配方（依赖其物品的研磨配方同时不加载）。上限为 `Long.MAX_VALUE`，默认 2 / 10。
- **单体数值**：单体研磨机能耗 `grinderUsage = 50` J/t、储能 `grinderStorage = 40,000` J，与 Mekanism 融合机一致；基础处理时间仍为 200 tick。

## 矿石覆盖

`OreKind` 共定义 56 种矿石，按来源模组条件注册：

- **Mekanism 原生**：iron、gold、osmium、copper、tin、lead、uranium
- **AllTheModium**：allthemodium、vibranium、unobtainium
- **Mekanism Extras**：naquadah
- **AllTheOres**：aluminum、iridium、nickel、platinum、silver、zinc
- **Ad Astra**：desh、calorite、ostrum
- **Ad Astra Planets（23 种）**：abyssium、albedon、aurorium、azurane、cassinium、chasmal、cordium、eonyx、ferrolith、helionite、igneum、mordrine、mosaicon、nitralis、nivalum、obscurex、pallorite、shardex、stormium、tempestine、tholinar、umbrite、vesperine
- **其它（12 种）**：antimony、azure_silver、cloggrum、crimson_iron、deepsilver、froststeel、hellforged、iesnium、replica、starmetal、titanium、tungsten
- **本模组钴**：cobalt（物品与钨系列基础物品一一对应；生成钴矿/深层钴矿，并加入对应 `c:` 矿辞）

Ad Astra 与 Ad Astra Planets 矿种由本模组注册 Mek 原生五倍链中间产物；其余旧矿种沿用来源模组链。矿石、锭与中间产物的具体输出按 `general.recipeOutputPriority` 与当前倍矿配置解析。缺少来源模组时，对应矿种、中间产物和配方不会注册。

**钨的特殊处理**：`tungsten` 的钨系列物品、中间产物与处理配方**始终注册**，即使安装了提供外部钨的 AnvilCraft / NeoECOAE 也不会跳过：包括 `tungsten_ore` / `deepslate_tungsten_ore`、`raw_tungsten`、`raw_tungsten_block`、`tungsten_block`、`tungsten_ingot`、脏钨晶体、矿球、残片、污浊浆液，以及 Mek 原生五项 `crystal_tungsten` / `clump_tungsten` / `shard_tungsten` / `dirty_dust_tungsten` / `dust_tungsten`。这些物品与外部模组的钨物品发生配方冲突时，由 **AlmostUnified** 处理，本模组不根据外部模组加载状态删除自己的配方。钨矿世界生成只在未加载 AnvilCraft / NeoECOAE 时启用（`biome_modifier/tungsten.json` 与 configured_feature 条件），因此外部钨源存在时不会重复生成钨矿。`c:ores/tungsten`、`c:raw_materials/tungsten`、`c:ingots/tungsten`、`c:dusts/tungsten`、`c:storage_blocks/tungsten` 等子标签同时包含本模组与外部物品，并带有 `c:ores` / `c:raw_materials` / `c:ingots` / `c:dusts` / `c:storage_blocks` 父标签以及 `mekanism:enriched` 父标签；`tungstensteel_dust`、`sandleaf_dust` 也属于 `c:dusts` 父标签。钨钢粉、砂叶粉的父标签可用。本模组钨矿掉落由方块逻辑直接产生（普通、时运、精准采集），不依赖静态战利品表；钨钢系列 ID、英文名与矿辞统一为 `tungstensteel_*` / `Tungstensteel ...` / `c:.../tungstensteel`，不提供旧 ID 与标签；`tungstensteel_casing` 是方块物品，并带 Shift+N 描述。钨系列物品/方块贴图以 Mekanism 锇系列模板换色为紫褐/深紫色，矿石只重染矿脉像素、保留石头/深板岩底材；富集钨使用同一紫色调；钨钢系列改为银灰色（使用钢/锇模板换色），钨钢机壳颜色比钢制机壳更亮。

**钴系列**：`cobalt` 与钨系列的基础物品一一对应（钴矿/深层钴矿、粗钴块、粗钴、钴锭、钴块、富集钴、Mek 原生五项与 dirty crystal/pellet/fragment 等），贴图由同一套钨系列模板换成深蓝色。世界生成数值照搬钨矿（Mekanism osmium ore 的 upper/middle/small 配置），但只检测 `cobalt` 的 ore_enabled，不复制钨针对 AnvilCraft / NeoECOAE 的来源禁用条件；钴矿与深层钴矿使用钻石镐（`minecraft:needs_diamond_tool`），钴块系列按钨系列对应等级。`c:ores/cobalt`、`c:raw_materials/cobalt`、`c:ingots/cobalt`、`c:dusts/cobalt`、`c:storage_blocks/cobalt` 等子标签与父标签、原生中间产物标签均已补齐；创造栏中钴系列位于钨系列和钨钢系列之间。钴同时按标准新矿种自动生成 10 条本模组配方、Mek 原生链与无限矿石再处理配方，锭→粉粉碎机配方为 1:1。钴的化学品沿用已注册的 `enriched_cobalt`（显示名「钴 / Cobalt」，与钨的 `enriched_tungsten` 对应）：1 钴粉（`#c:dusts/cobalt`）→ 10 mB 钴，1 富集钴 → 80 mB 钴。

**钨/钴相关配方与创造栏**：
- 化学品显示名：`mekanism_processing_line_extension:enriched_tungsten` 的化学品中英文显示名为「钨 / Tungsten」（注册 ID 仍为 `enriched_tungsten`）；物品 `enriched_tungsten` 显示为「富集钨 / Enriched Tungsten」。
- 化学品转化：1 钨粉（`#c:dusts/tungsten`）→ 10 mB 钨；1 富集钨 → 80 mB 钨。
- 富集：1 钨粉 → 1 富集钨。
- 钨钢系列配方：1 钨钢粉（`#c:dusts/tungstensteel`）烧炼 → 1 钨钢锭；1 钨钢锭（`#c:ingots/tungstensteel`）粉碎 → 1 钨钢粉；灌注 1 钨粉（`#c:dusts/tungsten`）+ 10 mB 钴 → 1 钨钢粉，灌注 1 钴粉（`#c:dusts/cobalt`）+ 10 mB 钨 → 1 钨钢粉。
- 工作台配方：九合一（9 钨锭/钴锭/粗钨/粗钴/钨钢锭 → 对应块）；逆向无序（1 钨块/钴块/粗钨块/粗钴块/钨钢块 → 9 对应锭/粗矿/锭）；4 钨钢锭 + 4 精炼黑曜石锭 + 1 钢制机壳 → 1 钨钢机壳；4 钨钢块 + 1 QIO 驱动器阵列 + 2 超质量 QIO 驱动器 + 1 Robit + 1 终极感应元件 → 1 集成矿物处理系统。使用钨钢机壳合成的单体机配方（化学浸出室、微缩托卡马克、微缩仿星器、化学品异步处理工厂）保留。
- 创造栏：钨系列、钴系列、钨钢系列（`tungstensteel_dust/ingot/block/casing`）与砂叶系列位于主创造栏最前、化学浸出室之前；钴系列位于钨系列与钨钢系列之间。钨和钴的五项 Mek 原生中间产物位于主栏（`itemGroup`），紧跟在各自富集金属之后，顺序均为「晶体 → 碎块 → 碎片 → 污浊粉 → 粉」；其它矿种的中间产物位于「中间产物」栏。
- 单体研磨机能耗/储能对齐 Mekanism 融合机（50 J/t、40,000 J）；大型异步工厂能耗/储能/储罐容量对齐 MekMM 大型化学灌注器（100 J/t/活跃进程、4,096,000 J、5,000,000/10,000,000 mB）；`grindingMultiplier` 上限放宽到 `Long.MAX_VALUE`，默认仍为 2。

## 化学品与自动化

- **仿星器系列**：输入罐只接受 `stellarator` 配方实际使用的化学品（当前为 `mekanismgenerators:fusion_fuel` 氘氚燃料）；
- **托卡马克系列**：输入罐只接受 `tokamak` 配方实际使用的化学品（当前为 `mekanism:antimatter` 反物质）；
- 输入罐同时设置 `canInsert` 与静态 `validator`，管道、化学品容器槽与自动化注入都会拒绝错误化学品；化学品槽位跟随输入罐校验。
- **Jade 与控制器外壳访问**：大型异步处理工厂和集成矿物处理系统的固定端口之外，控制器外壳也提供化学品/能量能力（集成机还包括物品/流体）；Jade 可读取能量与全部储罐，集成机的内部化学品罐和大型异步工厂的中间体罐只以只读视图显示；外部自动化不能注入/抽出这些内部罐，但玩家可用量筒滴管通过空方向视图抽出集成机的内部缓存（仍不可注入）。集成机内部化学品罐会随容器同步回写客户端真实内部罐，gauge 非空但比例极低时至少显示 1px，精确 mB 数以悬浮提示为准。大型异步工厂隐藏侧面配置页签，小型保持不变；两台异步工厂的额外储罐槽都接受创造化学品储罐。

### Mek-Energistics（可选）

安装 Mek-Energistics 3.1.0+（4.0.0-beta1 亦可）时：

- 全部机器通过 compat tile 实现 `IMePatternAutomationHost` 并注册到 ME SPI：五套工厂系列（浸出、高能反应、等离子化、再处理、研磨）、化学浸出室、微缩托卡马克、微缩仿星器、单体研磨机、化学品异步处理工厂与 3×3×3 大型异步处理工厂；自动注册样板供应器、被动合成、输出接口等升级卡；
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
| `machines.grinderUsage` | 50 | 单体研磨机每 tick 能耗（J/t，对齐 Mekanism 融合机） |
| `machines.grinderStorage` | 40000 | 单体研磨机储能（J，对齐 Mekanism 融合机） |
| `machines.machineStorage` | 320000 | 储能基准（J）；单体浸出室 = 该值，浸出工厂 = 并行数 × 该值 |
| `machines.singleChamberTankCapacity` | 10000 | 单体浸出室储罐容量（mB） |
| `machines.tokamakTankCapacity` | 10000 | 微缩托卡马克储罐容量（mB） |
| `machines.stellaratorTankCapacity` | 10000 | 微缩仿星器储罐容量（mB） |
| `machines.reactorUsage` | 800 | 微缩托卡马克 / 微缩仿星器及其工厂每 tick 能耗（J/t） |
| `machines.reactorStorage` | 1280000 | 微缩托卡马克 / 微缩仿星器储能（J）；对应工厂 = 并行数 × 该值 |
| `machines.reprocessingUsage` | 500 | 再处理工厂每 tick 能耗（J/t） |
| `machines.reprocessingStorage` | 40000 | 再处理工厂储能基准（J）；工厂 = 并行数 × 该值 |
| `machines.reprocessingTankCapacity` | 10000 | 再处理工厂储罐容量基准（mB） |
| `machines.chemicalAsyncUsage` | 800 | 化学品异步处理工厂每个活跃虚拟灌注进程每 tick 能耗（J/t） |
| `machines.chemicalAsyncStorage` | 1280000 | 化学品异步处理工厂储能（J） |
| `machines.chemicalAsyncTankCapacity` | 10000 | 单体化学品异步处理工厂每个输入/中间体/输出罐的容量（mB） |
| `machines.largeChemicalAsyncUsage` | 100 | 大型异步工厂每个活跃虚拟进程每 tick 能耗（J/t，对齐 MekMM 大型化学灌注器） |
| `machines.largeChemicalAsyncStorage` | 4096000 | 大型异步工厂储能（J，对齐 MekMM 大型化学灌注器） |
| `machines.largeChemicalAsyncInputTankCapacity` | 5000000 | 大型异步工厂输入/中间体罐容量（mB） |
| `machines.largeChemicalAsyncOutputTankCapacity` | 10000000 | 大型异步工厂输出罐容量（mB） |
| `machines.largeChemicalAsyncSpeedMultiplier` | 4.0 | 大型异步工厂的 `baseOperations` 常数；大型速度倍率 = 该值 × max(1,速度升级数) × 2^速度升级数，默认 4.0。无升级时为小型的 4 倍，8 次升级时为 8192 倍 |
| `machines.integratedOreProcessingUsage` | 15000 | 集成矿物处理系统固定基础能耗（J/t） |
| `machines.integratedOreProcessingStorage` | 10240000000 | 集成矿物处理系统固定基础储能（J） |
| `machines.integratedOreOutputRows` | 6 | 集成机 9×n 蓝色输出缓存区的行数 n（范围 6–1024；GUI 每次显示 2 行，可用滚轮或右侧纵向滑块滚动）；修改后需重进世界，缩小 n 会丢弃超出范围的槽内物品 |
| `machines.chemicalAsyncTicksPerOperation` | 1 | 每次等效灌注操作的基础 tick（速度升级会加速） |
| `machines.chemicalAsyncMaxDepth` | 16 | 展开 `chemical_infusing` 配方树的深度上限 |
| `machines.chemicalAsyncMaxOpsPerBatch` | 100000 | 单批总操作数上限，同时也是最小批输出（mB）上限 |
| `machines.chemicalAsyncMaxInputChemicals` | 10 | 方案叶子原料种类上限（实际会取 min(配置, 10)） |
| `machines.chemicalAsyncVariantLimit` | 16 | 每个目标最多保留的停点变体/内部方案数 |
| `machines.chemicalAsyncMaxNodesPerPlan` | 128 | 单个方案最多包含的灌注配方节点数 |
| `general.oreDictionary` | 全部 56 种矿（`iron`、`copper`、`desh`、`cobalt` 等） | 矿物辞典：只有列表中的矿石 id 会注册整套倍矿配方与全部中间产物；列表外的矿不注册本模组的配方和中间产物。旧版默认 55 种列表会自动补入 `cobalt`；自定义删矿列表保持原样。修改后需重启游戏 |
| `general.recipeOutputPriority` | `["minecraft","kubejs","alltheores","neoecoae","modern_industrialization"]` | 标签输出配方的物品命名空间优先级；靠前优先，本模组固定最后 |
| `multipliers.grindingMultiplier` | 2 | 每次研磨产出多少份致密粉（范围 0–`Long.MAX_VALUE`）；0 时只关闭研磨配方，致密粉方块照常注册；0 与正数之间切换需重启 |
| `multipliers.reprocessingMultiplier` | 10 | 1 污浊粉 → 多少份含卤矿物粉；0 时含卤矿物粉物品与所有再处理配方不注册（需重启） |
| `multipliers.tokamakMultiplier` | 3250 | 托卡马克倍矿系数；需为 `stellaratorRatio` 的整数倍，否则向下取整 |
| `multipliers.stellaratorRatio` | 10 | 仿星器高能反应系数（1 矿球 → 多少残片） |
| `multipliers.leachingMultiplier` | 25 | 浸出倍矿系数（1 原矿 → 多少污浊晶体） |
| `multipliers.enrichmentMultiplier` | 2 | Mek 富集仓倍矿系数 |
| `multipliers.purificationMultiplier` | 3 | Mek 提纯仓倍矿系数 |
| `multipliers.injectionMultiplier` | 4 | Mek 化学压射室倍矿系数 |
| `multipliers.dissolutionMultiplier` | 5 | Mek 化学溶解室倍矿系数 |

数值在运行期读取；修改数值类配置后请重新加载配置或重进世界，倍矿配方才会按新数值重建；`general.oreDictionary`、`multipliers.grindingMultiplier` 与 `multipliers.reprocessingMultiplier` 在注册阶段读取，修改后必须重启游戏（`reprocessingMultiplier` 的 0 与非 0 切换会改变含卤矿物粉物品及联动的研磨配方是否注册，致密粉方块本身始终注册）。化学品异步处理工厂的展开上限/能耗/储罐容量与大型工厂的 `largeChemicalAsyncSpeedMultiplier` 在配置重载或 `/reload` 后按新值重建计划；`/reload` 会按设计清空机器目标并保留罐内化学品。游戏内可通过「模组列表 → 本模组 → Config」打开 NeoForge 的 `ConfigurationScreen` 配置界面。

> `[machines]` 与 `[multipliers]` 的数值上限统一为 `Long.MAX_VALUE`（9223372036854775807）。其中 `baseTicks` 虽以 long 保存，但 tick 调度内部仍为 int 范围，超过 2147483647 的部分按 `Integer.MAX_VALUE` 处理。

### 系数为 0 与矿物辞典

- 任一 `multipliers.*` 系数设为 0 时，对应机器的原矿 / 粗矿 / 粗矿块配方不注册，避免生成产出为 0 的配方；其它机器的中间产物配方（如 `from_shard`、`from_crystal`、富集/压射/提纯/溶解的中间产物转换）仍保留。
- 高能反应（仿星器）与再处理机器没有原矿输入配方，它们的配方产出全部由对应系数控制；系数为 0 时这两种机器的配方整体不注册。再处理系数为 0 时含卤矿物粉物品也不注册，且依赖这些物品的研磨配方不加载。托卡马克系数为 0 时，高能反应系数会自动按 0 处理（配置里的原值不改写），因此整条等离子体 / 高能链关闭。
- `grindingMultiplier` 为 0 时，研磨配方不注册，致密粉方块和 `c:dense_dusts` 标签仍注册，研磨机/研磨工厂仍可放置但不会工作；JEI 研磨分类为空。致密粉的烧炼/高炉配方已全部删除，统一由 Mek 富集仓 1:1 富集成矿粉。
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
libs/MysticalAgriculture-1.21.1-8.0.30.jar
libs/patchouli-1.21.1-93-NEOFORGE.jar
```

其中 `MysticalAgriculture-1.21.1-8.0.30.jar` 只用于编译可选的 `compat/mysticalagriculture` 插件；运行时未安装神秘农业不会加载该兼容类。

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

`run-smoke.ps1` 会依次完成：构建 → 部署到测试实例 → 启动游戏 → 服务端自检（配方、倍率、物品/化学品 I/O、掉落、升级与 ME SPI）→ 客户端 GUI/JEI 探针与截图 → 检查本模组模型/贴图加载错误 → 汇总崩溃报告。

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
  compat/mysticalagriculture/    神秘农业可选作物注册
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
