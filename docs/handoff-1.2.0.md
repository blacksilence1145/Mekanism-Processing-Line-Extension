# 1.2.0 更新草案（技术补充版，部分事项已确认）

> 输入：`C:\Users\a\Desktop\1.2.0更新.md`。
> 确认记录：`C:\Users\a\Desktop\部分事项确认.md`（2026-12-30，已吸收）；`C:\Users\a\Desktop\第二批部分事项.md`（2026-12-30，已吸收）；2026-12-30 晚的第二批最终确认（`adsorptionMultiplier`、本模组新吸附剂、17 级工厂恢复、GUI 缺电时机、无合成配方等）及此前对话确认（异步默认 64/10 罐/启动阈值、L 箭头高亮、配置不迁移等）已并入正文。
> 基线：`1.1.0-fix`（commit `2fa8630`）；第一批已实现并构建部署，版本号仍为 `1.1.0-fix`，**未 commit/push**。
> 参考：`docs/handoff-1.1.0.md`、`docs/future-update-plan.md` §5、当前源码与 MekanismElements 3.0.30 字节码。
> 吸附剂/吸附网口径（2026-12-30 最终）：全部启用矿使用本模组新注册的每矿吸附剂（融合机：`1 普通吸附剂 + 64 含卤矿物粉`）；旧 MekanismElements 吸附剂可通用且其合成配方不改；新吸附剂放在每种矿的矿球前；`adsorptionMultiplier`（M_s）=0 不隐藏吸附剂；矿黑名单只取消本模组吸附剂；现有 MekanismElements 吸附分离器为 SINGLE，另做 **17 级吸附分离工厂**（不做新单体机，槽容=线程数×256）；新机器暂不加合成配方。低温吸附剂/Cryogenic Adsorbent 仍放主创造栏。

> **2026-12-31 追加需求（本日实现并部署，版本仍 1.1.0-fix，未 commit/push）**
> - 吸附分离工厂的「自动平分」改为平分**液体输入罐**，不再平分物品/吸附剂槽；只处理同一种液体，混液时保持原样。
> - 吸附剂槽的物品不允许被自动化/弹出；每槽容量固定 **256**（不再按“线程数 × 256”）；每个线程只读自己槽位的吸附剂，且本线程每 tick 操作数受该槽吸附剂数量限制（对应 `AdsorptionCachedRecipe` 的 item 计数语义）。
> - 17 级吸附工厂复用通用工厂机身模型（正面警戒条 + 按等级 LED 灯条），不再使用 `machine_top_simple` 占位。
> - 暗物质探测器新增 JEI 分类：高纯液态氙 10000 mB → 暗物质 1 mB，并显示基础耗时、y≤-50、末地 ×3、能耗。
> - 暗物质化学品 ID 改为 `mekanism_processing_line_extension:weakly_interacting_massive_particle`；显示名仍为“暗物质 / Dark Matter”，旧 `dark_matter` ID 废除、不迁移。
> - 同位素热电机端口固定在**下层主方块**：左面输入化学品、右面输出用尽核废料、正面/背面输出电力（其它面 NONE）；上层 bounding 不再代理能力。燃料过滤不变（仍排除用尽核废料），燃料罐显式使用 `ChemicalAttributeValidator.ALWAYS_ALLOW` 以接收带辐射属性的化学品。碰撞箱为两格高；缓存 1 GFE（=2,500,000,000 J）；电力自动弹出且最大输出 200 MFE/t；缓存满才停止发电，GUI 能量页签显示产出/最大输出/单位。详见 `docs/handoff-2026-12-31-adsorption-detector-rtg.md` §9-§11。
> - 完整改动汇总（含文件、行号、验证与部署记录）见 `docs/handoff-2026-12-31-adsorption-detector-rtg.md`。

本草案中：

- 【已拍板】表示用户本次确认或历次确认的结论；
- 【建议】表示技术上的推荐方案，尚未开工；
- 【待拍板】表示需要用户决定后才能写代码；
- 【风险】表示实现或兼容性风险。

## 0. 范围与分期（已拍板）

【已拍板】批次顺序：**先做遗留问题，再做新内容，最后做新工厂和压缩产线**。此前“§3-1 作为首批终点”的建议由本次分批覆盖。

| 批次 | 内容 | 说明 |
|---|---|---|
| 第一批：遗留问题 | 异步阵列直接换引擎、大型化学清洗机描述/输入罐、所有机器 GUI 缺电警告、一体机 L 箭头高亮（工作时满填充）、钨/钴化学品 ID、矿辞 config 反转、创造栏整理、中间产物贴图分类、兼容性基线冻结 | 异步引擎不保留旧存档兼容；用户将清除旧存档机器。旧 `oreDictionary` 键废除、不迁移。 |
| 第二批：新内容 | 发烟硫酸、海水提矿/本模组新吸附剂、17 级吸附分离工厂（现有吸附分离器为 SINGLE，不做新单体机）、先进海水泵、高纯氙/高纯液态氙与低温吸附剂、暗物质探测器、两格高放射性同位素热电机与锶-90/镅-241、**crackingRatio=0 联动扩展与通用 `plasma` 移除（§2-3）**；新机器暂不加合成配方 | 部分细节与数据在第二批开工前确认；新机器合成配方之后再加。 |
| 第三批：新工厂和压缩产线 | §3-1 引力合金/控制电路（作为第三批起点）→ §3-2 压缩体系 → §3-3 因果律工厂 | §3 其余细节在第三批开工前拍板；§3-2/§3-3 先保留本文的技术方案。 |
| 兼容性 | 当前 Mekanism 10.7.19.85 等基线不升级；用户先测试可选依赖 | 兼容性适配另排，不放在第一批功能中；`setCanTankEject` 等后续处理。 |

- `docs/handoff-1.1.0.md` 中遗留的 P2 同节点批量合并将由异步引擎重写覆盖；如不重写才需要单独做。
- 第一批实现、构建与部署记录见 §10；后续批次等待对应拍板。

## 1. §0 遗留问题

### 1-1 异步阵列：直接换引擎（已拍板）

【已拍板】

- **直接替换**当前 4-worker 通用计划引擎；不保留旧引擎，不要求旧存档机器数据兼容；用户会清除旧存档机器。
- 王水完整展开是最复杂的目标：**51 次操作、5 种中间化学品**。worker 容量默认 **64**（config 可调整）；实际启用数量按目标需要，王水默认启用 51 个 worker。
- 只做**最简配平**，不根据产量、升级或输入速率动态计算最优比，也不动态分配 worker；机器定位为“一条压缩的最小配平产线”。
- 中间产物储罐最多 **10 个**；当前王水使用 5 个。**“线程”界面显示十个中间产物储罐**。
- “线程”界面**不再显示 4 个 worker 的工作进度，只显示目前启用的 worker 数**。
- 大型/小型异步工厂的**所有配方**统一使用同一启动阈值：配方启动时，所有已启用的中间产物储罐都必须填充**超过**各自储罐容量的 **1/5**（>1/5）。最小配平下王水五罐吞吐相同，产线进程只会被输入速率卡住。

【技术补充】

1. **worker 数来源（更正）**：worker 数只由目标**化学品配方树/操作链的最简配平**决定，与矿石倍产线的 **M/R 系数无关**。此前文档写的“按当前配置的 M/R 系数展开配方”是错误表述，已删除；M/R 是倍矿产线的倍率配置，不是化学配方展开或 worker 数量的系数。
2. **容量与启用数**：worker 容量默认 **64**，由 config 控制（可调为 51 等其它值）；目标只启用需要的 worker 数，界面显示“当前启用数”，不显示每个 worker 的进度。worker 绑定固定配方/节点，不因升级或瞬时输入波动重算数量。
3. **批量结算**：每个启用 worker 使用 Mekanism `CachedRecipe`/`handleOutput(output, operations)` 的批量语义；worker 数固定，速度升级等预计只影响每个 worker 的批量处理能力，不从升级反推 worker 数。
4. **中间罐/启动阈值**：中间产物罐最多 10 个，王水当前 5 个；大型/小型异步工厂的所有配方统一规则：配方启动时，所有已启用的中间产物储罐都必须填充**超过各自储罐容量的 1/5**（>1/5）。该规则不限于王水五罐，也不区分第 1–5 个与第 6–10 个中间罐；没有已启用中间产物储罐的配方不触发该等待条件。按最小配平稳态运行，瓶颈来自输入速率。
5. **旧存档/旧引擎**：不需要旧 `workerNodes`/`workerProgress` 的 NBT 迁移，也不保留 4-worker 引擎作为回退；用户已确认可清除旧存档机器。
6. **性能边界**：当前单机/服务器操作预算（默认 `chemicalAsyncMaxOperationsPerTick=1024`、`chemicalAsyncServerMaxOperationsPerTick=4096`）不能因为换成批量结算就直接取消；51 个 worker × 批量操作仍可能造成 TPS 风险。需要把预算语义重定义为 batch/操作计数并保留服务器保护，这一点尚未由本次确认取消。

【实现前仍需细化】最简配平的数学算法与 worker 排序、目标配方需要超过容量时的处理、`CachedRecipe` 批量上限、能量扣费与服务器预算、10 个中间罐的界面布局/同步、目标切换/停止化学品重建。

### 1-2 大型化学清洗机描述与储罐

【已拍板/来自计划】要求：

- Shift+N 描述改成和 Mekanism 化学清洗机一样；
- 水和污浊浆液两个输入储罐从 5M 改成 10M；输出已为 10M，不变。

技术补充：

- 当前 stock 化学清洗机描述文本：
  - 中文：`一台能够处理未经处理的浆液，为结晶作准备的终极机器。`
  - 英文：`An ultimate machine that cleans unprocessed slurry and prepares it for crystallization.`
  - 建议把本模组 large washer 的 `description.mppl.large_chemical_washer` 改成上述原文（复制文本，不直接引用 mekanism 的翻译 key），避免以后上游改文案。
- 当前 `MPPLConfig` 默认：`largeChemicalWasherFluidTankCapacity=5,000,000`、`largeChemicalWasherChemicalInputTankCapacity=5,000,000`、`largeChemicalWasherOutputTankCapacity=10,000,000`。修改为两个 input 默认 10M 即可。
- 【已拍板】已有配置**不做自动迁移**：NeoForge 旧配置中的输入罐容量仍会保持旧值，新默认 10M 只对新安装/重新生成的配置生效。旧整合包需要手动把配置改为 10M（或重新生成配置）；实现时不自动把已存在的 5M 改成 10M。等离子旧值同理，见 §1-10。

### 1-3 所有机器 GUI 的输电条警告

【已拍板】要求“所有机器 GUI 都加缺电后的输电条警告元素”。

【2026-12-30 追加修正（优先级高于上面的旧描述）】警告时机改为：**只有机器存在需要处理的配方/工作、但没有足够能量时才显示**；没有配方、缺原料、待机、空转时即使能量为 0 也不显示。当前第一批已实现的警告会在“没电待机”时出现，需要按新时机一起修正；后续新机器初始实现也直接用此时机。异步阵列需同时满足“有可处理的当前工作”再按 worker 能量需求判断；只选目标但缺原料/未满足启动阈值不算有配方要处理。

【建议】对所有带 `GuiVerticalPowerBar`/`GuiHorizontalPowerBar` 的界面补 `.warning(WarningType.NOT_ENOUGH_ENERGY, ...)`。大型化学清洗机已在 1.1.0 加了 `NOT_ENOUGH_ENERGY`/`NOT_ENOUGH_ENERGY_REDUCED_RATE`，保留，但警告触发增加“有配方要处理且确实有工作”判断。

当前没有警告的机器 GUI：

- `GuiChemicalAsyncProcessor`
- `GuiIntegratedOreProcessor`
- `GuiLeachingFactory`（工厂条、单体研磨条、单体浸出条）
- `GuiMiniatureStellarator`
- `GuiPlasmaIonizer`

技术注意：

- 这些 tile 多数不是 `TileEntityRecipeMachine`，没有现成的 `getWarningCheck(RecipeError)`；需要为每类机器提供轻量级的 `energyShortage()` supplier（或 tile 上的 helper）。
- 异步阵列按 worker 数扣能，警告条件应在“有可处理的当前工作”时判断 `energy < usage × 当前活跃 worker 数`，不要用固定使用量；缺原料或未满足启动阈值时不得触发。
- 一体机的能量条属于 `chainElements`，在订单/诊断视图隐藏时，警告也随 bar 一起隐藏。
- 未来新增机器（暗物质探测器、同位素热电机、17 级吸附分离工厂、先进海水泵、视界压缩/解压机、因果律工厂）应把新时机的警告纳入初始实现；吸附分离器的 SINGLE 直接使用 MekanismElements 现有机器，不新增单体机。
- 若同时补 `NOT_ENOUGH_ENERGY_REDUCED_RATE`，必须确认机器确实有“低电降低速率”语义；多数机器是直接停机，不应错误显示该警告。

### 1-4 一体机 L 型箭头显示（已拍板）

代码核对结果：

- 一体机各阶段箭头已经使用 `GuiProgress`，进度来自 `getStageProgressPercent`（0–100），不是静态背景图。
- 第 6 步（L 形）使用 `ProgressType.INSTALLING` 和重着色贴图；但 `requiredTicks()` 对 `WASHING_2N` 固定返回 1。服务端处理时每个 tick 都完成整个 `stageBatch`，随后把 `stageProgress`/`stageBatch` 归零；`updateProgressDisplay()` 在 `stageBatch <= 0` 时把百分比设回 0。因此该 L 箭头在正常高速运行中基本永远采样到 0，表现为不填充。

【已拍板】采用最简单的显示方案：

- **阶段工作时 L 箭头高亮，并全程满填充**；非工作状态不填充。
- 不按真实百分比填充，不拆成多 tick 子步骤，也不做脉动/动画；本次只改 L 型箭头，其它阶段保持现有渲染。
- 不改变洗涤 1 tick 语义；保持 JEI 点击区、催化剂 bar、警告与原位置不变。

### 1-5 钨/钴化学品 ID 调整（已拍板）

【已拍板】

- 只改两个**化学品** ID：`enriched_tungsten` → `tungsten`、`enriched_cobalt` → `cobalt`，与显示名同步；
- **物品 ID 不改**：`enriched_tungsten`/`enriched_cobalt` 物品仍保留；
- **旧化学品 ID 删除**，不做兼容别名、不做数据迁移。用户说明没有旧化学品残留，可直接接受旧存档/旧机器清理。

【技术实现点】

- 注册字段/`DeferredChemical` 使用新 ID；旧 ID 从注册表移除。
- 同步修改化学语言 key、静态配方（`chemical_conversion/tungsten_from_*.json`、`cobalt_from_*.json`、`metallurgic_infusing/tungstensteel_dust_from_*.json` 等）、`MPPLClientEvents` 中旧 ID 检查，以及任何引用了旧化学品 ID 的生成器/文档。
- 物品标签、物品 ID、创造栏中的 `enriched_*` 物品不变；物品到化学品的转换配方输出改为新 ID。
- 不需要 DataFixer/旧 ID 重定向。

### 1-6 矿辞 config 反转（已拍板）

【已拍板】

- **旧键 `general.oreDictionary` 直接废除、不做数据迁移**；旧配置中的该键不再读取。
- 新配置采用**矿物黑名单**（默认空）和**模组黑名单**（默认 `adastraplanets`）；建议键名 `oreBlacklist`、`modOreBlacklist`（键名可按项目风格最终确定，但旧 `oreDictionary` 不再保留）。
- 启用门控规则：某矿的 **ore id 被直接写入矿物黑名单**，或 **其所有来源模组都被写入模组黑名单** 时，不启用；两个条件满足其一即禁用。否则启用（再叠加实际模组加载/可用性检查）。
- 示例：钨矿单独写进矿物黑名单→禁用；钨的所有来源模组（`neoecoae`、`modern_industrialization`、本模组）都被写入模组黑名单→禁用；只要有一个来源模组未被列入，模组黑名单条件不成立。
- `adastraplanets` 来源的 23 个矿在默认模组黑名单下全部不启用；`ad_astra` 的 3 个矿不受影响。旧的默认 56 项白名单不再存在。

【技术实现点/风险】

- 需要为 `OreKind` 明确实现一个**来源模组集合**：外部来源模组 + 自保底来源。钨的例子要求来源集合包含 `neoecoae`、`modern_industrialization` 和本模组；当前 `OreKind.TUNGSTEN.requiredMods()` 为空，仅记录本模组保底锭提供者，不能直接满足该例，需要补齐来源元数据。
- **不能无条件把本模组加入每个矿的来源集合**，否则默认 `adastraplanets` 黑名单下这些矿仍有本模组未列入，会错误地保持启用；本模组只应在它实际提供矿石/保底来源的矿（如钨的自保底）中出现。
- 来源集合不能简单按“空集合=全部被列入”处理；否则无外部来源记录的基础矿可能被误关。无来源记录时应按实际原版/基础来源明确建模，或按未禁用处理。
- 所有注册、配方条件、JEI/创造栏隐藏、吸附网隐藏继续共用 `isOreEnabled`；黑名单生效时机需要与 early config/注册顺序一致。
- 因为不迁移，旧自定义白名单会直接失效，整合包作者需要改新键；这是用户已选择的破坏性配置变更。

### 1-7 创造栏整理（按建议执行）

【已拍板/按建议】

- 保留现有 `more_intermediates` 页签 id 作为“原版中间产物”页签，显示标题改为**“更多中间产物（原版）”**；内容为 `ownNativeIntermediates()` 的 clump/shard/native crystal/dirty_dust/dust，并纳入钨/钴的原生中间产物。
- 新建“更多中间产物”页签（建议 id `ore_intermediates`）：**本模组新增每矿吸附剂，放在对应矿的矿球之前**；其后按矿分组放球、残片、污浊晶体、含卤粉、致密粉。旧 MekanismElements 吸附剂不迁入本模组页签。
- 主创造栏移除这些中间产物的遍历；钨/钴的原生中间产物先前手动放主栏的条目也移入“更多中间产物（原版）”，主栏保留物品/机器/材料/指南等。
- 低温吸附剂/Cryogenic Adsorbent 是另一物品，仍放主创造栏；不要与海水提取用的吸附剂/吸附网混淆。
- 新页签继续遵守 `isOreEnabled`、`crackingRatio`、`grindingRatio` 等现有可见性语义；`adsorptionMultiplier=0` 时本模组吸附剂仍注册且**不隐藏**，仅关闭海水配方。
- 创造栏顺序确定为：每个矿组内**新吸附剂 → 矿球 → 残片 → 污浊晶体 → 含卤粉 → 致密粉**；旧 MekanismElements 吸附剂不进入本模组新页签。

### 1-8 中间产物贴图目录（按建议执行）

【已拍板/按建议】

- 中间产物 **item 贴图**统一分类到 `assets/<modid>/textures/item/intermediate/<阶段>/`，例如：
  - `pellet/`、`fragment/`、`dirty_crystal/`、`halogen_dust/`；
  - `clump/`、`shard/`、`crystal/`、`dirty_dust/`、`dust/`；
  - 新增吸附网/压缩物贴图从一开始也放对应分类目录。
- 本轮只迁移 item 贴图；**致密粉的方块贴图仍在 `textures/block/dense_<ore>_dust.png`，暂不移动**。原因是它是 block 贴图/方块模型的一部分，和 item 贴图分类不是同一件事；若用户要连 block 贴图一起迁移，另行确认。
- 需要同步更新 `MPPLItemModelProvider` 的贴图路径、生成器脚本（`make_dense_dust_textures.py`、`make_halogen_dust_textures.py`、`recolor_series_textures.py` 等）和生成后的 item model JSON。物品注册 ID 不变，运行时不改变模型/贴图语义。
- 现有 `textures/item/module/` 是“像模块一样”的目标样式，不移动模块贴图。

### 1-9 兼容性基线

【已拍板/用户计划】本轮不处理兼容性升级；先由用户测试 meke/evolved/eme 等可选依赖，后续再考虑把基线全部替换为最新版本。

技术补充：

- 当前 Mekanism 基线为 10.7.19.85；用户报告 10.7.20.86 将 `setCanTankEject(Predicate)` 拆分。当前代码至少有 4 处调用：
  - `TileEntityChemicalAsyncProcessor`
  - `TileEntityLargeChemicalWasher`
  - `TileEntityLeachingFactory`
  - `TileEntityPlasmaIonizer`
- 目前没有拿到 10.7.20.86 的 jar，无法确认拆分后的新签名；等用户测试后，先 `javap` 再适配，不凭记忆改。
- 可选依赖测试至少应区分“缺少对应模组”和“安装最新版本”两套环境；当前 `mekmm` 与 `mekanismelements` 是 required，MEKE/EME 等是可选等级线。不要把兼容性测试和 1.2.0 功能改动混成一个不可回滚的基线升级。
- 当前 `neoforge.mods.toml` 对 Mekanism/MEKMM/MekanismElements 的版本范围是开放下限（如 `[10.7.19,)`），未来上游更新可能直接触发未适配 API。建议至少记录“已测试基线”，并考虑暂时收紧上界；这是兼容性阶段再拍板的事项。

---

### 1-10 最终倍率公式与 plasmaIonizingMultiplier（本次确认）

【已拍板】

- `plasmaIonizingMultiplier` 默认值改为 **325**。
- 不再要求它是 `crackingRatio`（R_c）的整数倍；自动向下取整到合法值的功能可以删除。
- 保留 M 与 R_c 的 **0 值互锁**（任一为 0 时两者按 0/关闭相关配方）。
- 最终矿物产出公式：**入口 M 值 × 产线中出现的所有 R 值**；一般 M 表示基本产出倍率，R 表示产出增幅比率；等离子线较为特殊，要额外乘 R_c。
- 示例：等离子线使用发烟硫酸并经过末端额外线时，按 M=325、R_c=10、R_o=2、R_r=10、R_g=2：`325 × 10 × 2 × 10 × 2 = 130000` 倍。
- 默认值 sanity check：325 × R_c(10) = 3250，仍是原等离子线默认最终倍率；示例因再加入 R_o/R_r/R_g 才得到 130000。
- 按示例理解，该例从等离子入口进入，所以入口 M 是 `plasmaIonizingMultiplier`；示例中出现的发烟硫酸因子是 R_o（污浊晶体溶解），不额外乘 M_o。`M_o` 是使用发烟硫酸直接溶解原矿时的入口 M，见 §2-1。

【技术实现点/风险】

- 当前 `MPPLConfig.plasmaIonizingMultiplier()` 会按 R_c 做整除/取整，`plasmaPerOre()` 返回 `M/R_c`；为满足新公式，等离子每原矿的基础产出应直接按 M 处理，不能继续除 R_c。需要改动 `MPPLConfig` 的校验/取整逻辑、`RecipeScaling`、生成配方的缩放、配置注释/语言和现有自检/文档期望。
- 【已拍板】已有配置**不做自动迁移**：旧配置文件中若仍保存 `plasmaIonizingMultiplier=3250`，新公式下会变成默认新值的 10 倍产出；新安装/重新生成的配置得到 325。旧整合包需手动调整该值；实现不自动修改已有配置值。
- `M_o`/`R_o` 的默认值和新语义见 §2-1；`M_s` 见 §2-2；这些新系数与 M/R_c 的互锁保持独立。

## 2. §1 倍矿产线更新

### 2-1 发烟硫酸/Oleum（已确认）

【已拍板】

- 新化学品 `oleum`；标准化学灌注配方：`1 mB sulfuric_acid + 2 mB sulfur_trioxide -> 1 mB oleum`。
- 发烟硫酸可替代溶解步骤的硫酸；现有硫酸路线保留，oleum 作为新增路线。
- 新系数配置键（2026-12-30 第二批文件改名）：`M_o` = `oleumDissolvingMultiplier`（原名 `oleumMultiplier`）默认 **10**，沿用 `dissolvingMultiplier` 语义，表示用发烟硫酸溶解原矿时产出的污浊浆液份数；`R_o` = `oleumDissolvingRatio`（原名 `oleumRatio`）默认 **2**，表示一个污浊晶体被发烟硫酸溶解产出的浆液份数。
- 用户明确：**200 mB 污浊浆液相当于一份污浊粉**；`R_o` 不是“200 mB 的倍数”，也不是直接输出 mB 数，就是份数。
- `M_o`、`R_o`、`M_s` 相互独立，并与现有 `R_g`/`R_r` 不互锁。
- `M_o=0` 或 `R_o=0` 仅取消对应的 oleum 配方注册；`oleum` 本身仍注册，且它**不属于中间产物**，不做创造栏/JEI 隐藏。
- 原先“R_g/R_r 一方为 0 则另一方为 0，关闭整条额外线”的描述改为**关闭产线末端额外线**；该联动不扩及 `M_o`/`R_o`/`M_s` 的新路线。按此表述，R_g/R_r 仍保留原有零值联动，只是影响范围限定在末端额外线。
- 新路线不新增机器；oleum 合成继续使用 `mekanism:chemical_infusing`。

【技术落点】

- `MPPLNewOreRecipeProvider` 当前生成两类溶解数据：原矿/粗矿/粗矿块 + 硫酸 → 污浊浆液（`scale=dissolving`），以及污浊晶体 + 硫酸 → 200 mB 污浊浆液（`ourSlurry`）。oleum 路线应作为**新增配方**生成对应的两类变体，不与现有硫酸配方冲突；`MekRecipeOverrides` 只负责现有原版配方的改写/移除。
- 新的 oleum 原矿溶解配方使用 `M_o` 控制污浊浆液份数（每份 200 mB 语境）；污浊晶体 + oleum 使用 `R_o` 控制浆液份数。实现时必须把 `M_o` 与 `R_o` 的“份数”换算统一到当前配方输出单位，不能把 `R_o` 误当作 mB 输出量。
- `M_o` 是选择“oleum 溶解原矿”入口时的 M；`R_o` 是 oleum 溶解污浊晶体的 R 因子；不要与等离子入口 M 混淆。示例见 §1-10。
- 配方 ID、JEI 显示和 0 值条件应按 M_o/R_o 独立判断；oleum 灌注配方不因系数为 0 而取消注册。
- 配方缓存/匹配需验证硫酸与 oleum 两条路线并存时的选择稳定性，以及新配方在全部启用矿上的污浊浆液输出 ID 存在。

【待确认/实现细节】新 oleum 配方的 recipe 命名/输出化学 ID 逐矿核对；旧配置文件中若存在旧 oleum 系数（原文未给）按新默认值加载；现有 R_g/R_r 联动范围的代码/文案更新。

### 2-2 MekanismElements 海水吸附联动（第二批，2026-12-30 最新口径）

【已拍板/本次文件明确】

- **全部启用矿使用本模组新注册的每矿吸附剂**。新吸附剂为融合机（Combiner，`mekanism:combining`）配方：`1 个普通吸附剂（mekanismelements:high_performance_adsorbent）+ 64 个该矿含卤矿物粉 -> 1 个本模组对应矿吸附剂`。64 个含卤粉沿用前次确认（本次只重述“合成用普通吸附剂”）。
- 普通吸附剂配方不改；MekanismElements 现有 per-ore 吸附剂的合成配方全部不改。**旧吸附剂可通用**：同一矿的旧 MekanismElements 吸附剂与本模组新吸附剂都可作为海水配方催化剂。
- 海水吸附配方：`1000 mB seawater + 本模组或对应旧吸附剂（催化剂，不消耗） -> M_s × 200 mB 污浊浆液`；移除旧 dirty 矿石海水吸附配方；非矿石 beryllium/iodine/nitrogen 的吸附配方保留。
- `M_s` = `adsorptionMultiplier`（2026-12-30 最终改名，原 `separatingMultiplier` / `seawaterMultiplier`；与吸附配方类型 `adsorption` 对齐），默认 **4**；`M_s` 与 `M_o`/`R_o` 独立，不与 `R_g`/`R_r` 互锁。
- `M_s=0` 只取消对应的海水→污浊浆液配方；**本模组及旧吸附剂仍保留且不隐藏**。
- 矿物被黑名单禁用后，取消注册对应本模组吸附剂；旧 MekanismElements 物品不归本模组注册/移除。
- **恢复 17 级吸附分离工厂**；不新增单体机，以 MekanismElements 现有吸附分离器作为 SINGLE。此前已确认的“工厂吸附网槽位容量 = 当前线程数 ×256”继续沿用；工厂仍需处理 `AdsorptionCachedRecipe` 的 item 数量计数语义。新吸附工厂机器本身暂不加合成配方（用户后续再加）。
- 新吸附剂放入“更多中间产物”页签，位置为**每种矿的矿球之前**（不再全部集中栏首）；旧 MekanismElements 物品不迁入本模组页签。
- **先进海水泵保留在第二批**：储罐容量暂定 **50M**，储能与大型异步工厂一致（当前默认 `largeChemicalAsyncStorage = 4,096,000 J`）；其余性能数据“套用大型机器和小型机器之间的关系”具体参照哪组机器待确认。新机器暂不加合成配方。
- 原 `high_performance_adsorbent*` 物品及其配方全保留；本模组新吸附剂由融合机配方生成。

【已解决的前次冲突】

- 用户最终选择**全部改用本模组新增每矿吸附剂**：旧 MekanismElements 吸附剂通用，但其合成配方全部不改；新吸附剂放对应矿矿球前。旧物/新物作为海水配方催化剂互换。MekanismElements 现有 per-ore 吸附剂只有 8 种、不覆盖全部启动矿的问题，由本模组新增物品解决。
- 恢复 **17 级吸附分离工厂**；不做新单体机，现有 MekanismElements 吸附分离器就是 SINGLE；此前槽容量/线程规则恢复。
- 非矿石吸附配方保留；旧矿石 dirty 海水吸附配方移除；旧吸附剂合成配方不改。先进海水泵保留在第二批。

【现状与 API（字节码/文件核对）】

- `mekanismelements` 是 required 依赖（3.0.30）。现有配方类型为 `mekanismelements:adsorption`；现有 10 条海水吸附配方包括 7 条 dirty 海水配方，以及 beryllium/iodine/nitrogen 非污浊浆液配方。现有 dirty 配方是 `50 mB seawater + 1 high_performance_adsorbent_<ore> -> 400 mB dirty_<ore>`，本模组将移除/替换矿石 dirty 配方；非矿石配方保留。
- 现有普通与 per-ore 高性能吸附剂物品共 9 个模型条目：1 个普通 + 8 个矿物。旧 per-ore 物品保留且合成配方不改，可作为同矿新海水配方的兼容催化剂。
- `AdsorptionCachedRecipe.useResources` 只消耗液体；item input 不是按操作消耗的，**但** `calculateOperationsCanSupport` 仍把 item 数量计入可用操作数。因此“不消耗”不等于“无限并行”。本模组 17 级工厂必须按已确认的“吸附剂槽位容量 = 当前线程数 ×256”实现并验证；现有 MekanismElements 单机仍按原限制。
- 现有 `MekRecipeOverrides.transform(Map<ResourceLocation, JsonElement>)` 位于 `RecipeManager.apply` 前，可扩展目标模式来移除/改写 `mekanismelements` 的矿石海水吸附配方；旧吸附剂合成配方不改，不需要为它们写覆写。
- 现有 MekanismElements 吸附分离器继续作为 SINGLE；本模组只新增 17 级吸附分离工厂，不新增单体机。

【实现要点（待开工后落地）】

1. **旧海水配方清理**：移除原 7 条 dirty 矿石海水吸附配方；beryllium/iodine/nitrogen 非矿石吸附配方保留；旧 per-ore 吸附剂合成配方不改。
2. **新吸附剂**：为全部启用矿注册本模组每矿吸附剂；融合机配方 `1 普通吸附剂 + 64 该矿含卤矿物粉 -> 1 本模组对应矿吸附剂`。旧/新吸附剂均可作为同矿海水配方催化剂；旧 MekanismElements 物品不注册/不迁移。矿石黑名单禁用时只取消注册本模组新吸附剂。
3. **海水配方**：`1000 mB seawater + 本模组或旧对应矿吸附剂（催化剂，不消耗） -> M_s × 200 mB 污浊浆液`；输出使用 `ore.dirtySlurryId()`；对当前启用集合逐一检查目标污浊浆液化学 ID 是否存在，不存在时不能生成死配方；产物进入现有下游链，不要额外重复乘 `dissolvingMultiplier`/`leachingMultiplier`。
4. **17 级吸附分离工厂**：以 MekanismElements 现有吸附分离器为 SINGLE，另做 17 个工厂档位；吸附剂槽容量 = 当前线程数 ×256，注意 `AdsorptionCachedRecipe` 的 item 数量限制与 MEKE/EME 堆叠升级实测；工厂机器暂不加合成配方。
5. **创造栏/可见性**：新吸附剂进新“更多中间产物”页签，位于每种矿的矿球前；`M_s=0` 时不隐藏新/旧吸附剂；矿物黑名单只取消本模组新吸附剂注册。
6. **先进海水泵**：保留原海泵，另注册高级版本；储罐 50M、储能 = 大型异步工厂（4,096,000 J）；性能数据沿用哪组“大型机器/小型机器关系”待确认；机器暂不加合成配方。

【待确认（本节）】先进海水泵“大型机器和小型机器之间的关系”具体参照哪组、50M 是哪一个罐；与吸附剂相关的其余事项已明确。

### 2-3 crackingRatio=0 的追加联动与通用等离子体移除（第二批追加）

【已拍板/用户追加】

- 现有规则：`crackingRatio`（R_c）为 0 时禁用矿球→残片配方并隐藏残片；R_c=0 时还会因 0 值互锁使 `plasmaIonizingMultiplier` 按 0 生效。
- 第二批在该基础上**追加**：
  1. 禁用**等离子体→矿球**的配方（`processing/pellet/<ore>`，Mekanism 核合成）。
  2. 禁用**残片→污浊晶体**的配方（`processing/crystal_from_fragment/<ore>`，浸出）。
  3. 隐藏**矿球**物品（创造栏/JEI）。
  4. 隐藏对应的**矿种等离子体化学品** `<ore>_plasma`（JEI/化学品查看器；化学品没有创造栏）。
  5. **污浊晶体不隐藏**，保持可见。
  6. 删除当前通用、无矿种归属的化学品 `mekanism_processing_line_extension:plasma`。
- 以上只针对 R_c=0 的联动；R_c 恢复非 0 时应恢复相关配方与显示。通用 `plasma` 的删除是永久的，不属于 R_c 联动。
- 当前识别：`MPPLRegistration` 中有通用 `PLASMA` 注册，语言文件有 `chemical...plasma`；当前源码/数据包中未发现它被配方或物品引用（删除前仍需最终全量检索）。删除时要清理注册、语言、可能的 JEI/API 引用。旧存档若仍存有该化学品会失效；用户未要求迁移。

【实现要点】

- `MPPLNewOreRecipeProvider` 中 `plasmaIonizing` 已带 `scale=plasma_ionizing` 条件；当前 `pellet` 和 `crystal_from_fragment` 没有倍率条件，第二批需要为它们补上 R_c>0 的配方条件（可复用 `scale_enabled` 条件并明确其语义），不能改变它们的输入/输出数量。
- 新“更多中间产物”页签当前无条件显示矿球：需增加 `showPellets = crackingRatio > 0`；残片仍用 `showFragments`；污浊晶体不变。
- JEI 的 `CEJeiPlugin.refreshHiddenItems` 当前只隐藏物品 type；需要追加矿球物品，并把各矿 `<ore>_plasma` 作为**化学品 ingredient** 隐藏/恢复（Mekanism JEI 化学类型）。通用 `plasma` 删除后无需再隐藏。
- 配置/语言中的“R_c=0 时等离子→矿球和矿球不受影响”“pellets and plasma → pellet unaffected”等注释必须同步改为新口径；`MPPLConfig` 的 `plasmaIonizingMultiplier`/`crackingRatio` 注释与语言 tooltip 需要一起更新。
- 需要验证 0 值互锁：M=0 或 R_c=0 时，等离子、矿球、残片、残片→污浊晶体相关配方/显示的最终组合符合上述口径；dirty crystal 仍显示。
- 通用 `plasma` 删除后，检查是否有外部模组、KubeJS 或旧存档仍引用；当前仓库内无引用。

【已确认】各矿 `<ore>_plasma` 化学品全部隐藏；等离子体目前没有任何化学灌注配方；异步阵列不会有相关变体，因此不需要调整目标列表。通用 `plasma` 删除后的旧存档迁移未要求。

## 3. §2 新机器（第二批）

> 计划要求：本节新增机器几何先用完整方块占位，贴图统一 `machine_top_simple`；具体 GUI/贴图按现有界面模式实现。吸附配方由 MekanismElements 现有吸附分离器（SINGLE）和本模组 17 级吸附分离工厂处理（不新增单体机）；暗物质探测器仍为单方块，同位素热电机改为两格高；新机器暂不加合成配方。具体数值/结构见各小节。

### 3-1 高纯氙/高纯液态氙与低温吸附剂

【已拍板/2026-12-30 文件更新】

- 新化学品“高纯氙”（建议 ID `high_purity_xenon`）与新流体“高纯液态氙”（建议 ID `high_purity_liquid_xenon`）。
- 高纯氙生产：`1000 mB mekanismelements:xenon 液态氙 -> 100 mB 高纯氙`；吸附分离器是**流体输入、化学品输出**。配方类型为 adsorption，可由现有 MekanismElements 吸附分离器（SINGLE）以及本模组 17 级吸附分离工厂处理；不新增专用单体机/工厂。
- 高纯氙是**化学品**；高纯液态氙流体要注册，后续用于暗物质探测器；气液转换配方保留（此前已定，本文件确认继续）。
- 催化剂是 **低温吸附剂/Cryogenic Adsorbent**（英文统一用 Adsorbent，不用 Absorbent），不消耗；按此前口径放**主创造栏**。
- Cryogenic Adsorbent 的合成配方为融合机（Combiner）：`1 个普通高性能吸附剂（high_performance_adsorbent）+ 64 个蓝冰 -> 低温吸附剂`；用户已确认“吸附剂”指普通吸附剂。
- 使用现有吸附分离器和 17 级工厂时继续注意 `AdsorptionCachedRecipe` 的 item 数量操作限制；它不消耗 Cryogenic Adsorbent 不代表可以无限并行。

【实现细节（无需再拍板）】高纯液态氙的完整流体注册（`FluidType`、源/流动流体、液体方块、桶物品、贴图/模型/语言）、气液转换配方；高纯氙化学品/流体的建议 ID 与中英文名由实现侧拟定。现有吸附机/工厂的操作时间、能量、催化剂数量限制按现有 `AdsorptionCachedRecipe`/工厂槽容量语义处理。

### 3-2 暗物质探测器/Dark Matter Detector

- 按计划为仅单体机，一个流体入口、一个化学品出口；只在极低 y 值（< -50）工作；`10000 mB high_purity_liquid_xenon -> 1 mB dark_matter`；末地中产量 ×3。
- 结构上建议自定义 tile/配方条件（低 y、维度倍率），并注册新化学品 `dark_matter`。
- 2026-12-30 用户决定（占位）：储能耗能都设得很高（参考 MekanismGenerators 聚变反应堆约 400 MFE/t 产能、工业涡轮几十 MFE/t 产能）；产量很低；**不装速度升级时约 30 秒产 1 mB**，八级速度升级为十倍速率（即约 3 秒产 1 mB，按此理解）。
- GUI 参考 MekanismElements 的海水泵：把流体桶槽移到升级、安全性和红石控制页签所在的 GUI 侧边；流体 gauge（蓝色）旁边放装暗物质的化学品 gauge（红色），两者之间显示能耗、是否位于 `y ≤ -50` 等信息。
- 能量、每 tick 速率、每操作时间等数值由开发侧拟定占位；有流体容器槽（按上述 GUI 布局）；机器暂不加合成配方。
- 新机器纳入“所有机器 GUI 缺电警告”，且按 §1-3 的新时机（有配方要处理但没电才显示）。
- 命名歧义：此前文件和正文称“暗物质探测器”；2026-12-30 回复中写作“反物质探测器”，是否改用“反物质探测器”待确认。

### 3-3 两格高同位素热电机/Radioisotope Thermoelectric Generator

- 2026-12-30 用户决定：改为**两格高**机器（结构参考 Mekanism 同位素离心机）；技术参考燃气发电机。
- 侧面配置：配置的是**下层方块的六个面**；顶部面显示的是自己的上层方块（不是相邻方块），其他面正常显示相邻方块。
- 默认储能上限 **200 MFE**，燃料消耗默认 **50 mB/t**，储罐上限默认 **10000 mB**；被破坏会导致辐射泄露；`产能速度 = <放射性数值> MFE/t`，放射性单位 `mSv/h`，例如投入 Mekanism 钚（20 mSv/h）得到 20 MFE/t。以上均为占位临时数值。
- 新增两种放射性化学品：**锶-90**、**镅-241**。由 MekanismElements 的锶（`mekanismelements:strontium`）和镅（`mekanismelements:americium`）放入同位素离心机（`mekanism:centrifuging`）产出：`10 mB 锶 -> 1 mB 锶-90`、`10 mB 镅 -> 1 mB 镅-241`；放射性分别为 **30 mSv/h** 和 **200 mSv/h**。
- 辐射泄露规则参考 Mekanism 中含放射性化学品的方块被破坏后的泄露规则；不再另定一套。
- 新发电机与同位素离心机需按两格高结构/侧面配置语义实现：下层为控制器、上层为自身上半块；拆毁任一格触发对应的辐射泄露。
- 除下述“用尽核废料”语义外，沿用此前“可用所有放射性化学品发电”的规则；新增锶-90/镅-241 也是可接受燃料。
- 新机器（发电机）暂不加合成配方，之后再加。
- 语义歧义待确认：用户写“排出用尽核废料”。这可能是“排除 `mekanism:spent_nuclear_waste` 作为燃料”，也可能是“燃烧后把用尽的核废料作为副产物排出”；二者相反。

【实现细节（无需再拍板）】新放射性化学品 ID/中英文名由实现侧拟定；两格高结构成型/拆毁判定、输出罐/废料排出接口（若确认需要）、GUI、模型、输出/储能单位换算按现有 Mekanism 方式实现；若发电机需要废料输出，则需按最终语义增加对应能力。数值均为占位，若实现中需要调值再记录。

## 4. §3-1 材料（第三批起点，命名已确认）

【已拍板】

- 只有一种新合金：**引力合金/Gravity Alloy**；“电磁屏蔽合金”是旧名字残留，不再作为独立材料。
- 配方：`1 × Mekanism 原子合金 + 80 mB 暗物质 -> 1 × 引力合金`（具体配方类型建议冶金灌注；待第三批开工前确认）。
- 控制电路只保留 **事件视界控制电路/Event Horizon Control Circuit**；反演对称控制电路已按 2026-12-31 决定删除。事件视界电路配方为有序配方：中间一个终极控制电路、两边各一个引力合金，位于 3×3 第二行。
- §3-1 属于第三批的起点，不再是第一批/第二批的终点；它依赖第二批完成的暗物质。

【技术建议】

- 引力合金、两种电路分别使用独立物品 ID 和贴图；引力合金的配方作为 §3-2/§3-3 的共同前置材料。
- 两种电路不要只是同图案换颜色：建议至少在材料表或形状上有可辨识差异；具体方案由用户拍板。
- §3-1 其余细节（配方类型、数量、是否为 shaped、材料表、语言/创造栏归属）全部在第三批开工前确认，不在本轮开工。

【已消歧】“引力合金 vs 电磁屏蔽合金”的二选一已结束：只有引力合金。

## 5. §3-2 全新压缩物品处理体系（第三批，开工前拍板）

> 【阶段】本节的压缩数量/组件/机器实现均为第三批内容；以下为技术建议，开工前仍需与 §3-3 一并拍板。

> `docs/future-update-plan.md` §5 已有详细提案；本节是该提案与新计划的合并建议。两者有重合处，应先合并成唯一规格，避免后续实现两套压缩组件。

### 5-1 建议默认模型（仍待拍板）

- 采用 **按中间物种类注册通用压缩物品**，不按矿注册；组件记录：
  - `base_item`：权威基础物品 ID；
  - `count`：内含基础物品数量（不是产出倍率）；
  - `ore`：矿种/矿辞元数据（用于提示/过滤/兼容，不替代 base_item）；
  - `schema`：版本号；
- 第一版可压缩的类型参考 §5：矿球、残片、污浊晶体、晶体、碎片、碎块、污浊粉；是否把含卤粉/致密粉/其他新中间产物纳入需按完整链拍板。
- 数据组件用 `DataComponentType` + Codec/StreamCodec；校验非法 base_item、count 超限、ore 不匹配、schema 不支持。
- 物品图标/译名按中间物种类固定，tooltip 动态显示“基础物品名 × 数量（矿种）”；`ItemStack` 堆叠数不冒充内含份数。
- 压缩机/解压机（计划中的黑洞/白洞视界）只接受白名单中间物；解压必须校验组件，保证不丢料、不把非法组件变成任意物品。

### 5-2 压缩数量：机器内可调 vs config 固定配方

【建议】选 **固定/配置因子 + 组件记录实际 count**，不选“机器内任意调节压缩数量”。

理由：

- 自动化/配方匹配/解压/创造栏/JEI 的语义更稳定；玩家不需要逐机配置压缩比；
- 压缩数量不是收益倍率，固定因子更符合“统一份数语义”；
- 若配置改变，已有组件的 count 仍以组件为准，解压/下游按实际 count 工作；新压缩按新配置生成。

【注意】这与 `future-update-plan.md` §5.3 原先“第一版倾向从输入实际数量推导”不同；用户新计划倾向固定/config，建议把 §5.3 也更新为统一口径。固定因子应有上下限和配置项，例如每阶段压缩份数、最大份数；具体数值待定。

### 5-3 压缩机/解压机与巨大缓存

- 黑洞视界压缩机/白洞视界解压机最终拍板为**两台独立机器**（2026-12-31）；机器合成配方使用事件视界控制电路，具体材料/产出/是否需要安装器留到收尾批次。
- “物品缓存容量极大”未给具体容量/方式。建议：
  - 先明确需要的容量量级和输入/输出形状；
  - 不要让超大库存全量同步到客户端（显示/网络性能风险）；
  - 可用多槽大堆叠/内部计数/可升级缓存，但必须纳入每 tick 操作预算与右键取出/管道兼容设计；
  - 机器必须保留读档、输入不足、输出空间不足时不丢料的语义。
- 连接倍矿产线与压缩线的“桥”需要明确：压缩/解压只处理允许的基础物品，不能把任意物品压缩或把压缩物无校验解压。

### 5-4 配方/能量/性能

- 压缩/解压本身应有能量/时间成本；不应免费。
- 组件物品是普通物品，外部旧式管道/过滤器可能无法区分组件；需要说明哪些自动化系统能区分、是否要求先解压。
- 高 count 物品不得成为绕过每 tick 工作预算的漏洞；L2 阶段机必须仍按 N 份核算资源/能量/预算。

---

## 6. §3-3 因果律工厂与数据组件（技术解释，第三批）

> 【阶段】本文只做技术解释；因果律工厂属于第三批，相关取舍在第三批开工前拍板。

### 6-1 工厂范围与现状

计划：因果律工厂映射现有 `ExtractingTier.SINGLE`（不枚举新等级），涵盖除等离子工厂/反质子合成器之外的 11 类：

| 类型 | 当前本模组是否已有对应单机/工厂代码 | 备注 |
|---|---|---|
| 高能反应/Cracking | 有（`FactorySeries.STELLARATOR`，以及单机） | 可复用配方适配 |
| 浸出/Leaching | 有（`MACHINE_ITEMS`/`FactorySeries.LEACHING`） | 可复用 |
| 溶解/Dissolving | 无（Mekanism 原生机制） | 需新建机器/配方适配 |
| 清洗/Washing | 无（仅大型清洗机，不是配方工厂） | 需新建机器/配方适配 |
| 结晶/Crystallizing | 无 | 需新建机器/配方适配 |
| 压射/Injecting | 无 | 需新建机器/配方适配 |
| 净化/Purifying | 无 | 需新建机器/配方适配 |
| 粉碎/Crushing | 无 | 需新建机器/配方适配 |
| 再处理/Reprocessing | 有（`FactorySeries.REPROCESSING`） | 可复用 |
| 研磨/Grinding | 有（`FactorySeries.GRINDING`） | 可复用 |
| 富集/Enriching | 无 | 需新建机器/配方适配 |

也就是说：4 类有现成项目代码，7 类需要新建“因果律”机器/配方处理。它们都从普通单体机升级得到、无工厂安装器、不是 17 级工厂；需要确认“普通单体机”具体是 Mekanism 原版单机还是本模组对应单机，以及方块配方中心物品。

### 6-2 数据组件 vs 分矿注册（下游能否处理）

- 当前原料品配方匹配（`Ingredient`）对 `ItemStack` 通常只比较物品，不检查组件；Mekanism 的原版机器/工厂不能凭组件读取压缩数量/矿种。因此这些因果律工厂必须是**自己读取组件并展开份数**的机器。
- 优点：7 个左右通用压缩物品 + 组件，避免 56 矿 × 多阶段海量物品/模型/配方；与现有 §5 结论一致。
- 风险：自定义配方匹配/JEI/自动化/存档；外部机器不识别组件；数据组件需要稳定 schema 与验证。
- 结论：只要我们控制的因果律工厂能按组件解包，数据组件路线可行；但必须先在**一个阶段**（建议浸出或一个简单物品阶段）做原型，验证配方、组件、JEI、存档、输出、L2 预算，再扩展到 11 类。若原型失败再考虑分矿注册压缩物品。

### 6-3 化学品压缩（A/B/C）

计划给出的备选：

- A：注册同样有数据组件的污浊/纯净浆液；
- B：不注册压缩化学品；压缩污浊晶体在新工厂中产出真实数量的污浊浆液，新清洗工厂有极大缓存、单次操作量提高等；
- C：溶解/清洗/结晶三合一，跳过化学清洗步骤。

技术判断：

- **A 不能直接按 Mekanism 化学品实现**：当前 `ChemicalStack` 只有 chemical + amount，没有物品级 DataComponent；给每种矿/每个数量注册化学品的路线会爆炸且与 Mekanism 化学品语义不兼容。除非 A 实际指“用新的通用物品容器保存压缩浆液”，那属于另一种物品化方案，需另设计输入/输出/解压，不能直接套用物品组件语义。
- **B 是较稳妥的降级方案**：保留化学清洗/结晶的实际化学品步骤，只压缩固体、用大容量罐/批量操作吸收化工步骤。需要明确“真实数量”的换算（例如压缩污浊晶体 count N → 200N mB dirty slurry）、罐容量上限、每 tick 预算和输出空间检查。
- **C 最省事**但会改变产线结构和 JEI/配方语义（不再有化学生产阶段）；仅作为 B 也不行时的最后备选，不建议优先。
- 建议采用 B；A 不做；C 只在 B 因容量/性能不可行时再讨论。

### 6-4 系数 R 与产物表达

计划：有系数 R 的机器，倍增中间产物可以“组件内 count 翻 R 倍”或“产出 R 个 count 不变的压缩物”；用户倾向后者。

【建议】第一版采用 **产出 R 个同 count 压缩物**（每个压缩物组件 count 不变）：

- 物料总量 = 原 count × R，数学上与逐份处理一致；
- 避免单个组件 count 乘 R 的溢出与显示复杂；
- 需要处理输出槽数量/拆分、R 很大时的输出空间，以及 JEI/工具提示显示；
- 必须确认 R 机器具体对应哪些阶段（再处理/研磨等）及 R=0/禁用语义。

### 6-5 关于“映射 SINGLE/不枚举新等级”

- 【建议】不要把因果律工厂塞进现有 17 级 `ExtractingTier` 的 `MACHINE_ITEMS`/`FACTORY_MACHINES` 表；它们不是等级工厂。
- 可以复用 `SINGLE` 的并行数、能量/槽位基础参数，但方块 ID/名称应为“因果律<type>工厂”，无安装器、无 17 级升级链。
- 若使用统一 `CausalityProcess` 类型 + 独立 `TileEntityCausalityFactory`，可减少 11 套重复代码；这仍需为 7 类原生 Mekanism 配方实现处理适配。
- 因果律工厂“不接受原矿/粗矿/粗矿块”的过滤必须在所有对应阶段一致实现；普通矿仍由原单机/工厂处理，二者不要冲突。
- 因果律工厂应当只处理压缩中间产物，不能接受原矿/粗矿/粗矿块；需要确认对应阶段原生单机/工厂仍保留原有矿物输入路线。
- 因果律工厂是否也接受普通中间物、还是只接受压缩中间物，需明确；建议只接受压缩物或提供明确控件，避免普通物品与压缩物混用。

### 6-6 这条线的风险

- 工作量最大：11 类新/改造工厂、组件配方/JEI、缓存、存档、输出/升级/能量/预算；
- 物品化/压缩化会改变玩家理解的产线结构；必须明确 JEI/配方语义和“压缩数量不是倍率”；
- §3-2/§3-3 属于第三批，风险高于 §3-1 材料；应先完成 §3-1 并在第三批开工前拍板组件/份数/工厂取舍，尤其是 7 类原生机器的处理适配。

---

## 7. 实现前需定与后续拍板

### 第一批用户侧待拍板项（已清零）

**已清零。** 第一批的核心方向、worker 默认容量（64，可配置）、10 个中间罐/线程界面、所有配方启动阈值、L 箭头高亮方式、已有配置值不迁移、化学 ID、矿辞黑名单等均已确认。

### 第一批内或第一批完成后要处理的实现问题（非用户决策）

1. **异步新引擎**：最小配平算法与 worker 排序、默认 worker 容量 64 的 config 可调范围、按目标启用数量、10 个中间产物储罐、线程界面布局/同步、`CachedRecipe` 批量上限、能量扣费与服务器/单机预算的新语义；用户已确认核心方向（直接换引擎、最小配平、王水 51 worker、中间罐最多 10 个、界面只显示启用 worker 数）及大/小异步工厂所有配方的启动阈值统一为所有已启用中间产物储罐填充 >1/5。这些属于实现细化。
2. **矿辞来源元数据**：为每个矿确定“来源模组集合”（尤其是钨示例的 `neoecoae`、`modern_industrialization`、本模组）；基础矿/自保底矿的来源集合与空集合处理；新 key 的最终命名。规则本身已确认（直接矿物黑名单或所有来源模组命中模组黑名单时禁用），这里只需要落地数据。

### 第一批完成后、第二批开工前要拍板

3. **先进海水泵的数据参照**：“套用大型机器和小型机器之间的关系”具体指哪一组（大型/小型异步工厂、大型/小型化学清洗机，或其它）仍不明确；储罐 50M、储能 = 大型异步工厂（4,096,000 J）已记。储罐 50M 指哪一个罐（海水/输出）也请一并明确。
4. **发电机“排出用尽核废料”**：是“排除 `mekanism:spent_nuclear_waste` 作为燃料”，还是“燃烧后把用尽的核废料作为副产物排出”？两者语义相反。
5. **暗物质探测器名称**：此前文件称“暗物质探测器”，本次回复称“反物质探测器”；是否改名待确认。其余 GUI/速率/输出内容已明确。
6. **默认实现事项（如无异议按默认）**：17 级吸附分离工厂的具体能量/罐容量/吞吐未给数值，拟沿用现有 17 级工厂线关系；吸附配方（含高纯氙）按 adsorption 类型统一由 SINGLE 与工厂处理。新机器均暂不加合成配方。
7. **本模组新吸附剂细节**：ID/中英文名由实现侧拟定；融合机配方沿用此前 `1 普通吸附剂 + 64 该矿含卤矿物粉`（本次未重述数量）。如数量要改请明确。

### 第二批追加任务（已确认，待实现）

- **crackingRatio=0 联动扩展**（详见 §2-3）：追加禁用 `processing/pellet/<ore>` 与 `processing/crystal_from_fragment/<ore>`；隐藏矿球与各矿 `<ore>_plasma` 化学品（污浊晶体不隐藏）；删除通用 `mekanism_processing_line_extension:plasma`，同步清理注册/语言/引用，并更新 R_c 相关配置注释与 tooltip。
- 该任务属于第二批，不再作为独立拍板项；实现前只需按 §2-3 确认通用 plasma 全量引用和 JEI 化学品隐藏 API。

### 第三批开工前要拍板

9. **§3-1 其余**：两种控制电路图案/材料表/数量/是否 shaped、引力合金配方类型及最终 ID、材料/创造栏归属。
10. **§3-2 压缩体系**：固定/config 压缩因子数值与最大份数、组件 schema 字段、黑洞/白洞机器单/双模式、巨大缓存量级、配方获取。
11. **§3-3 因果律工厂**：数据组件 vs 分矿注册、A/B/C 选择、各阶段压缩物输入/输出映射、R 的产物表达、7 类新机器实现范围与从 SINGLE 升级的来源/配方。

### 可以实现时再定（不阻塞当前方向）

- 新页签新 id 的最终命名、压缩物品后续归属哪个创造栏；
- 新机器的 GUI 布局、占位贴图具体美术；
- 其它未列出的数值与美术细节。

## 8. 建议验证/验收点（未来实现时）

1. **异步**：直接替换引擎后，王水完整展开为 51 次操作/51 个启用 worker；worker 容量默认 64、config 可调；大型/小型异步工厂所有配方在启动时均需所有已启用中间产物储罐填充 >1/5；验证按目标启用数量、MSPT/TPS、总操作数、产出/原料守恒、输入速率瓶颈、10 个中间罐界面、只显示启用 worker 数（不显示 4 个 worker 进度）、服务器/单机预算；旧存档机器清除后无残留加载问题。
2. **倍率公式**：`plasmaIonizingMultiplier` 默认 325、非整数倍 R_c、0 值互锁、无向下取整；示例按 M/R 配置计算；已有配置值不做自动迁移。第二批追加：R_c=0 时禁用 `processing/pellet` 与 `processing/crystal_from_fragment`，隐藏矿球与各矿 `<ore>_plasma`（污浊晶体不隐藏），删除通用 `mekanism_processing_line_extension:plasma`。
3. **发烟硫酸**：`M_o=10`、`R_o=2` 的独立配置；任一为 0 只取消各自配方；oleum 仍注册且不被隐藏；硫酸路线不变；JEI/配方缓存/JEI 选择正确；200 mB/份换算与物料守恒。
4. **海水/吸附剂**：所有启用矿的本模组新吸附剂注册与融合机配方（1 普通吸附剂 +64 含卤粉）；旧 MekanismElements 吸附剂配方不改且可与新吸附剂通用；旧 dirty 矿石海水配方移除、非矿石吸附配方保留；`adsorptionMultiplier`（M_s）独立、0 值只取消海水配方且吸附剂不隐藏；矿黑名单只取消本模组吸附剂；现有吸附分离器为 SINGLE、17 级工厂槽容量 `threads ×256` 与 `AdsorptionCachedRecipe` item 数量限制实测；新机器暂无合成配方；先进海水泵 50M 储罐、储能同大型异步工厂，性能关系按最终确认。
5. **矿石 config**：旧 `oreDictionary` 不再读取；新矿物/模组黑名单默认值；直接黑名单禁用与“所有来源模组都命中”禁用；钨例和 adastraplanets 23 矿；JEI/创造栏/注册/配方一致；不再执行旧白名单迁移，旧配置值也不自动迁移。
6. **化学 ID**：物品 ID 不变，化学品新旧 ID 只在预期位置变化；旧 ID 不再注册、无迁移；语言/配方/JEI 更新完整。
7. **UI/资源**：所有现有 GUI 的缺电警告改为“有配方/工作可处理但没电才显示”，验证待机/缺原料/空转不触发；L 箭头工作时高亮满填充；创造栏中每矿新吸附剂位于矿球前；item 贴图分类后无缺图/重复；大型清洗机描述/罐容量；新机器同样遵守新警告时机。
8. **新机器/新内容（第二批）**：17 级吸附分离工厂（现有吸附分离器为 SINGLE，含 MEKE/EME 堆叠升级）、先进海水泵、高纯氙/高纯液态氙与低温吸附剂、暗物质探测器（GUI 参考海水泵、桶槽侧置、蓝/红双 gauge）、两格高发电机与新放射性化学品（锶-90/镅-241，离心 10mB→1mB）、GUI/能量/缓存/JEI/存档；两格结构、侧面配置、辐射泄露、高纯液体注册与气液转换；新机器暂无合成配方；占位模型/贴图无缺失。
9. **第三批**：§3-1 材料/电路；压缩组件 schema/非法数据/往返守恒；L2 按 N 份的资源/能量/时间/预算；R 总份数；因果律工厂 11 类型映射与不接受原矿/粗矿/粗矿块；大 count 不冻结 TPS。
10. **兼容性**：当前 1.2.0 不升级 Mekanism 基线；可选依赖测试另排；未来 10.7.20.86 的 `setCanTankEject` 适配另开任务。
11. 用户人工验收优先；本轮草案未要求扩写 selftest 或启动游戏。

## 9. 与现有文档的关系

- `docs/handoff-1.1.0.md`：1.1.0/1.1.0-fix 已完成状态与遗留的 P2 同节点批量合并；本草案不重复其实现历史。
- `docs/future-update-plan.md` §5：压缩中间产物提案的现有详细版本；本草案 §5/§6 采用其“通用压缩物 + 组件、L1/L2、化学品第一版不物品化”的主干，并补充与最新 1.2.0 计划的差异：
  - 新计划更明确地要做 11 类因果律工厂；
  - 用户倾向压缩数量固定/config 而非实际输入推导；
  - 用户提出 B/C 化学品降级方案和 R 产物方案。
  - 建议在正式开工前把 §5 与本草案合并，防止两份规格写出不同组件字段或份数语义。
- 第一批已实现并构建部署；版本号仍为 `1.1.0-fix`，未 commit/push；剩余批次待后续拍板，见 §7。

## 10. 第一批实现记录（2026-12-30）

- 异步阵列已改为固定 worker 最小配平产线：默认容量 64（config 可调）、王水启用 51 个 worker、中间产物罐 10 个、线程界面显示 10 个中间罐且只显示当前启用 worker 数。配方启动阈值按每个 worker 所消耗的中间产物罐检查（严格 >1/5 容量）；只消耗叶子原料的上游配方不等待中间罐，避免初始空罐死锁。
- 同时完成：大型化学清洗机 stock 描述/两个输入罐 10M 默认值（旧配置不迁移）、所有现有机器 GUI 缺电警告、一体机 L 箭头工作时满填充、钨/钴化学品新 ID（旧 ID 删除）、矿物/模组黑名单（旧 oreDictionary 废除、不迁移）、新“更多中间产物”创造栏与原版页签、中间产物 item 贴图分类、等离子基础倍率 325 及最终倍率公式。
- 构建产物：`build/libs/mekanism_processing_line_extension-1.1.0-fix.jar`，2,873,731 B，SHA-256 `55CAE67D5ADAAC81F202FB42CBCE7D71D71619377C2A74A978754F25FCF0A585`；已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`（旧活动 jar 改名为 `.jar.bak`）。版本号仍为 `1.1.0-fix`，未 commit/push；未启动游戏/未跑 selftest，等待人工验收。
- 2026-12-30 后续发现/确认：现有 GUI 的缺电警告会在“没电待机”时出现；后续按 §1-3 的新口径改为“有配方/工作要处理但缺电才显示”，第一批已部署 jar 尚未包含此修正。


## 11. 第二批实现记录（2026-12-30）

- **发烟硫酸**：注册化学品 `mekanism_processing_line_extension:oleum`；化学灌注 `1 mB sulfuric_acid + 2 mB sulfur_trioxide -> 1 mB oleum`；新增 `M_o`/`R_o` 配置项（`oleumDissolvingMultiplier` 默认 10、`oleumDissolvingRatio` 默认 2）。原矿/粗矿/粗矿块/污浊晶体 oleum 配方使用自定义 `tag_dissolution` 配方并分别使用 `oleum_dissolving`/`oleum_ratio` 缩放；原硫酸路线保留。`M_o`/`R_o` 为 0 只取消各自配方，oleum 仍注册。
- **海水吸附与吸附剂**：新增全部本模组矿的新吸附剂（ID `adsorbent_<ore>`，贴图 `item/intermediate/adsorbent/`），融合机 `1 high_performance_adsorbent + 64 含卤粉 -> 1 adsorbent_<ore>`；每个矿的 `adsorbents/<ore>` 物品标签同时包含本模组新吸附剂与对应旧 MekanismElements 吸附剂。移除旧 `mekanismelements:adsorption/dirty_*` 7 条海水配方，保留 beryllium/iodine/nitrogen；新增 `adsorption/seawater/<ore>`，基础输出 200 mB，`MekRecipeOverrides` 在运行时按 `adsorptionMultiplier` 缩放到 200×M_s mB。`M_s=0` 只移除海水配方，吸附剂不隐藏。吸附剂合成配方放在每种矿的矿球之前；矿黑名单只取消本模组吸附剂注册。
- **17 级吸附分离工厂**：`FactorySeries.ADSORPTION` 加入全部工厂注册/创造栏/方括号模型/战利品/语言/JEI 催化剂循环；现有 MekanismElements 吸附分离器为 SINGLE，不新增单体。`TileEntityLeachingFactory` 增加 ADSORPTION 分支：N 个催化剂槽、每槽容量 `N×256`（实现为 `CapacityInputSlot.at(N×4)`）、共享海水/污浊浆液罐、催化剂不消耗、支持 MEKE/EME STACK 与速度/能量/消音升级；工厂无合成配方。GUI 有液体/化学品横条与进度箭头。
- **先进海水泵**：`advanced_seawater_pump`，单输出海水罐 50,000,000 mB、储能 4,096,000 J、50 J/t；以基准海泵 19 tick 为周期，每次操作基准产量 **2,000 mB**，并享受速度升级产量倍率 `2^已安装速度升级数`（8 级速度时 256×，单次 **512,000 mB**），保留水源与维度/生物群系检查；复用 MekanismElements 海泵模型占位，无合成配方；GUI 加入海泵同款 `inner_screen`，显示电量与海水储量。
- **高纯氙路线**：新增化学品 `high_purity_xenon`、流体 `high_purity_liquid_xenon` 与桶；`1000 mB mekanismelements:xenon + cryogenic_adsorbent -> 100 mB high_purity_xenon` 吸附配方；保留 gas/liquid rotary 配方；`cryogenic_adsorbent` 主创造栏，融合机配方 `1 high_performance_adsorbent + 64 blue ice`。
- **暗物质探测器**：单方块 `dark_matter_detector`；10,000 mB 高纯液态氙 -> 1 mB dark_matter，`y≤-50`，末地输出×3；无速度升级 600 tick，8 级速度升级约 10×（中间级线性）；占位能耗 20 MFE/t、储能 200 MFE；GUI 参考海泵，蓝液 gauge + 红化学品 gauge，中间显示能耗/y 条件/末地加成，桶槽位于 GUI 侧边；无合成配方。
- **同位素热电机**：两格高 `radioisotope_thermoelectric_generator`，上层为 Mekanism bounding block；输入全部放射性化学品（排除 spent_nuclear_waste），50 mB/t 燃烧，输出 `radioactivity(mSv/h)` 数值对应的 MFE/t（换算 `radioactivity × 2.5e9 J/t`），副产 spent_nuclear_waste 50 mB/t 进入 GUI 废料罐；储能 200 MFE；使用 Mekanism 的 `blockRemoved` 辐射倾倒语义；无合成配方。
- **新放射性化学品**：`strontium_90`/`americium_241`，放射性数据 0.03/0.2 Sv/h（即 30/200 mSv/h）；离心配方 `10 mB mekanismelements:strontium -> 1 mB strontium_90` 与 `10 mB americium -> 1 mB americium_241`。
- **R_c=0 联动**：生成/条件层为 `processing/pellet` 与 `processing/crystal_from_fragment` 增加 `cracking` 条件；JEI 在 R_c=0 时隐藏矿球、残片和每矿等离子体（不隐藏污浊晶体）；创造栏相应隐藏；通用 `mekanism_processing_line_extension:plasma` 化学品注册及语言键已删除。
- **缺电警告**：工厂、等离子化器、仿星器、一体机、先进泵、暗物质探测器改为只在“有可处理配方/工作但能量不足”时显示；用 `SyncableBoolean` 同步到客户端，避免只按能量判定的待机误报；异步机身维持按启用 worker 数判定。大型清洗机使用原版 recipe error 检查。
- **第三批物品起点**：注册 `gravity_alloy`、`event_horizon_control_circuit`、`inversion_symmetry_control_circuit`；使用提供的 32 帧动画贴图并生成 item model；只入创造栏、无配方。冷冻吸附剂/Cryogenic Adsorbent 也在主创造栏。**2026-12-31 更新：反演对称控制电路已删除，事件视界控制电路已换新贴图并加入配方。**
- **验证**：`compileJava` 与 `runData` 通过；资源静态校验 4063 个 JSON 全部可解析，0 个本模组 blockstate 引用的缺失模型、0 个本模组 item model 缺失贴图；最终 `build` 成功。未启动游戏、未新增或运行 selftest，等待人工验收。新机器均无合成配方，版本号仍为 `1.1.0-fix`，未 commit/push。
- **构建/部署**：`build/libs/mekanism_processing_line_extension-1.1.0-fix.jar`，3,220,541 B，SHA-256 `B8F446AC502456CCC1D81C1091B022B7796545C0C6BFBB8A3BD0C30BAED5AA72`；已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`，旧活动 jar（SHA 55CAE67D...A585）改名为 `.jar.bak`，原 `.bak` 轮换为 `.jar.bak.old`，两个实例均只有一个活动本模组 jar。

- **打开创造栏崩溃修复（20:41 与 20:46 两次报告）**：崩溃栈为 `DynamicFluidContainerModel.bake -> Material.sprite -> TextureAtlas.getSprite` NPE。`MekanismFluidType` 只保存了 still/flowing 贴图字段，并不自动向 NeoForge 提供 `IClientFluidTypeExtensions`；本模组的 `FluidDeferredRegister` 没有像 Mekanism 自身那样调用 `ClientRegistrationUtil.registerFluidExtensions`，导致 `IClientFluidTypeExtensions.of(fluid).getStillTexture()` 返回 null，桶物品模型在创造栏渲染时崩溃。第一次只补 `texture(...)` 的构建（D532...）无效；最终在 `MPPLClientEvents.ClientExtensions` 中为中国\该流体注册 `registerFluidExtensions`，同时注册 `registerBucketColorHandler`。重新构建为 3,221,631 B、SHA-256 `B8F37E054226A85D047939B6571E0A0EF1EAACE33D3A8E8760D3C1C3EBFAF0C4` 并重新部署；原 D532... 活动 jar 改名为 `.jar.bak`，B8F4... 第二批次活动 jar 备份为 `.jar.bak.b8f4`，第一批可用 jar 仍为 `.jar.bak.first-batch`。

- **海水吸附输入按 tick 语义修正（2026-12-30 21:42 反馈）**：核对 MekanismElements 3.0.30 后确认，`AdsorptionSeparatorRecipeCategory` 会把配方 fluid_input 的 1000 mB 乘以 `BASE_TICKS_REQUIRED=20` 显示，即 JEI 的 20,000 mB 是**一次 20 tick 操作的总消耗**；参考吸附分离器按 1000 mB/t 消耗，单次操作 20,000 mB，产出 800 mB 污浊浆液（M_s=4）。此前本模组吸附工厂只在操作完成时扣 1000 mB，属于 20 倍少扣，且继承了全局 200 tick 周期。已改为 ADSORPTION 使用 20 tick 基准（受速度/堆叠升级影响），每个工作 tick 按当前并行数扣 1000 mB/操作，完成时产出；与 JEI 和 MekanismElements 参考机一致。硫酸溶解的 `per_tick_usage=true` 同理：JEI 按 100 tick 显示总消耗（化学输入×100），不是显示 bug。重新构建为 3,221,696 B、SHA-256 `D4D89C0E9983138F3B5F67B08A6458EDAF99BEADDC1A5234CED17071CAA716A5` 并部署；原 B8F37... 活动 jar 改名为 `.jar.bak`，D532... 备份为 `.jar.bak.d532`。

- **吸附流体输入最终口径（2026-12-30 21:52）**：用户明确想要“单次操作总消耗 1000 mB 海水”，因此把海水配方 `fluid_input` 从 1000 mB/t 改为 **50 mB/t**（20 tick 操作总消耗 1000 mB）；本模组吸附工厂按食谱 per-tick 扣除，现已同参考机/JEI 一致。为避免同样的 20 倍误解，高纯氙配方也同步改为 50 mB/t（20 tick 总消耗 1000 mB，产出 100 mB 高纯氙）。JEI 现在会显示 1000 mB 海水 → 800 mB 浆液（默认 M_s=4）。重新构建为 3,221,759 B、SHA-256 `69ACA109AB8791C117E34DBBBC1AF2B97B4A49BF774905707EAF389B0F57C135` 并部署到两个实例；上一版 D4D89... 活动 jar 改为 `.jar.bak`。

## 12. GUI 修正记录（2026-12-30）

- **侧边储罐槽底板**：大型化学清洗机、暗物质探测器、浸出工厂/单体浸出机的侧边流体容器槽统一补上 Mekanism `GuiSideHolder` 九宫格侧板（26×57，`TAB_CHEMICAL_WASHER` 配色）；大型清洗机原有向下箭头保留，暗物质探测器新增同名向下箭头（imageWidth+8, 90）。
- **吸附分离工厂 GUI/储罐重构**：
  - 每个线程独立一个液体输入罐和一个化学品输出罐。基础容量取配置 `adsorptionFactoryTankCapacity`（默认 10,000 mB），按现有工厂罐容量公式 `基础值 × 线程数` 计算，MEKE/EME 为 `基础值 × 线程数²`；容器注册的 fluid/chemical 罐数量均改为线程数。
  - 工厂每线程一个吸附剂物品槽，位于化学品输出 gauge 正上方（y=61，x 与输出 gauge 对齐）；催化剂槽容量沿用 `线程数 × 256`。
  - GUI 按清洗工厂风格改为每线程一列：红色小号液体输入 gauge（y=13）、向下进度箭头（y=41）、催化剂槽（y=61）、蓝色小号化学品输出 gauge（y=79）。底部原有两条共享横条移除；保留 DUMP，位置随界面加高移到 y=107。工厂 GUI 高度改为 212，玩家物品栏顶部改为 130。
  - `processAdsorption` 改为按线程读取自己的液体罐/输出罐/催化剂槽，维持 per-tick 液体扣除、20 tick 基础周期、完成时产出；dump 清空全部线程罐。
- **暗物质探测器 GUI**：改为海水泵布局：流体输入 gauge (6,13) 与化学品输出 gauge (28,13) 并排，中间 `inner_screen` (54,23,80,41) 显示能耗、y≤-50 状态与末地加成；能量槽 (143,35) 与竖直电量条 (164,15) 在右侧；删除原 progress 箭头。原侧边桶槽保留并补底板和箭头。
- **同位素热电机 GUI**：改为燃气发电机主布局：燃料容器槽 (17,35)、充电槽 (143,35)、竖直电量条 (164,15)、能量页签，标题/物品栏与消耗速度文本同位置；中间 wide gauge 改为两个并排 medium gauge（左燃料、右用尽核废料），无 progress 箭头。废料罐仍通过化学品输出面/管道抽取；原侧边废料容器槽随布局复制移除。新增语言键 `gui.mppl.generator.energy_stored`、`gui.mppl.generator.fuel_rate`。
- **验证/交付**：`compileJava`、`runData`（更新中英文语言）、`build` 均成功；未启动游戏、未新增/运行 selftest。最终 jar `build/libs/mekanism_processing_line_extension-1.1.0-fix.jar`，3,223,618 B，SHA-256 `B49B8AA42AF113D2C1950CB9C03FD292BEF4DE604E498B7A9B55B6C6C256E236`（中间构建 4B7E.../9D4C.../2B32... 分别用于探测器内屏默认格式和中文消耗速度恢复；最后一次单独 `build` 强制 `processResources` 刷新，避免 `runData build` 同一次调用中资源任务先于数据生成运行导致 jar 仍带旧语言）。已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`；上一版活动 jar（SHA 2B32D326...FA2E）改名为 `.jar.bak`，9D4C556B...4D41 保留为 `.jar.bak.9d4c`，4B7E5713...B920D 为 `.jar.bak.4b7e`，69ACA109...C135 为 `.jar.bak.69ac`，更早的 `.bak` 保留为 `.jar.bak.before-gui`，两个实例均只有一个活动本模组 jar。版本号仍为 `1.1.0-fix`，未 commit/push。

- **吸附分离工厂 GUI 微调（2026-12-30 23:42）**：删除吸附工厂 DUMP 按钮；催化剂物品槽整体移到流体输入 gauge 上方（y=13），流体输入 gauge 下移到 y=31；每列向下箭头移到两排 gauge 之间 y=59，并按 gauge 中心横向居中（x+5）；化学品输出 gauge 保持 y=79。吸附工厂 GUI 高度由 212 缩到 202，玩家物品栏顶部由 130 上移到 120，界面底部与物品栏间距缩短。JEI 吸附箭头点击区同步改为 y=59、x+5；其余工厂系列箭头保持 y=41/x+4。重新 `build` 为 3,223,844 B，SHA-256 `BA0775B8FBB09BC5792E6ECCBABEF4A8FE35ADD53F34ACB97A694660BA838AE1`，已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`；上一版活动 jar（B49B8AA4...E236）改名为 `.jar.bak`，2B32... 备份为 `.jar.bak.b49b`。版本号仍 `1.1.0-fix`，未 commit/push；未启动游戏/未跑 selftest。

- **吸附分离工厂槽位对齐与行距（2026-12-30 23:50）**：将每列 fluid/chemical gauge 的 x 改为与 `Slot.x` 相同（原先 +1），使 16px gauge 中心与 18px 物品槽框中心都落在 `slotX+8`；箭头改为 `slotX+4` 居中。催化剂槽保持 y=13，fluid gauge 下移到 y=33、箭头 y=64、chemical gauge y=87，三处行间距增加到 3px；GUI 高度 210、玩家物品栏顶部 128、电量条高度 96。JEI 吸附箭头点击区同步为 y=64/x+4。重新构建为 3,223,868 B，SHA-256 `9BD149448FB59A9264D6A1F6C589153B51665F1FD2E3EBD029C1A7C6273B200E`，已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`；上一版活动 jar（BA0775B8...8AE1）改名为 `.jar.bak`，更早的 B49B... 保留为 `.jar.bak.b49b2`。版本号仍 `1.1.0-fix`，未 commit/push；未启动游戏/未跑 selftest。

## 13. 第三批材料与配方落地（2026-12-31）

- **反演对称控制电路删除**：移除 `inversion_symmetry_control_circuit` 的注册、语言、物品模型、贴图/mcmeta 与创造栏条目；只保留事件视界控制电路。
- **事件视界控制电路**：换用用户提供的新 32 帧动画贴图；配方为有序配方（`minecraft:crafting_shaped`）：`终极控制电路`居中、左右各一个`引力合金`，JSON 图案为空白第一/第三行、`GUG` 在第二行。注意原版有序配方会裁掉上下空行，实际匹配为 1×3 横排（放在第二行可合成，第一/第三行也可合成）。
- **引力合金**：冶金灌注配方 `1 原子合金 + 80 mB 暗物质 -> 1 引力合金`；暗物质使用当前化学 ID `mekanism_processing_line_extension:weakly_interacting_massive_particle`。
- **新强化幽匿链**：
  - 新化学品 `sculk_matter`（幽匿物质，`#2F8F78`）。
  - 新物品 `enriched_sculk_cluster`（富集幽匿团块）：`mekanism:enriching`，`1 回响碎片 -> 1 富集幽匿团块`。
  - `mekanism:oxidizing`，`1 富集幽匿团块 -> 200 mB 幽匿物质`（按用户澄清不再走锇压缩机；采用物品→化学品的化学氧化机路线）。
  - 新物品 `refined_sculk_ingot`（强化幽匿锭）：`mekanism:compressing`，`1 钨钢锭 + 200 mB 幽匿物质 -> 1 强化幽匿锭`。
  - 新物品贴图为按 MC 回响碎片的深色+亮斑风格重绘的临时贴图（墨绿色底、亮青色斑点）；待用户提供正式美术后可替换。
- **第三批开工进展（2026-12-31）**：§3-2 压缩体系已落地；§3-3 已先落地富集与 smelting 两个因果律工厂；其余因果工厂（含 Cracking/Leaching/Reprocessing/Grinding 四类走本模组单体机）和 B 化学品方案仍待做。第二批和第三批新机器合成配方均留到收尾批次；机器数据用占位值，管道组件识别落地后再测。
- **构建/部署（§3-1 材料阶段）**：`compileJava`、`runData`、`build` 成功；未启动游戏、未跑 selftest。§3-1 材料版 jar 为 3,239,544 B，SHA-256 `4B938DF23661E108AADC3F1BD0BE5642EFC9A330988002040B2016E040E7CFDF`；已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`。§3-2/§3-3 开工后的最终 jar 见第 14 节。版本号仍 `1.1.0-fix`，未 commit/push。

## 14. 第三批开工落地：§3-2 压缩体系 + §3-3 富集/熔炼因果工厂（2026-12-31）

### 14-1 §3-2 压缩数据与物品
- 新增数据组件 `mekanism_processing_line_extension:compressed_data`，字段 `base_item`（ResourceLocation）、`count`（int）、`ore`（String）、`schema`（int，当前 1）；使用 Codec + StreamCodec。压缩物品类型仍是一套通用物品；具体矿种与基础物品在组件里。
- 实际注册 **10 类压缩物品**（比原 handoff 的 9 类多出 `compressed_dust`，因为富集/熔炼因果工厂需要压缩粉作为输入/产物）：`compressed_pellet`、`compressed_fragment`、`compressed_dirty_crystal`、`compressed_crystal`、`compressed_shard`、`compressed_clump`、`compressed_dirty_dust`、`compressed_dust`、`compressed_halogen_dust`、`compressed_dense_dust`。覆盖全部可用矿中间产物，含含卤粉和致密粉。
- 物品 tooltip 动态显示“基础物品 × 内含数量（矿种）”；主创造栏放一套 10 个占位压缩物品（组件 count 取当前全局压缩数量，基础物品取该类型第一个可用矿）。
- 全局配置：`machines.compressionAmount`，默认 10000，范围 1..2147483647。

### 14-2 §3-2 黑洞压缩机 / 白洞解压机
- 两台简单机器：`black_hole_compressor`（输入中间产物，达到压缩数量后消耗该数量，产出 1 个带组件压缩物品）与 `white_hole_decompressor`（消耗 1 个压缩物品，产出组件记录的 count 个基础物品）。
- 单物品输入/输出；压缩机输入槽与解压机输出槽容量实时跟随 `compressionAmount`；不暴露普通 64 堆叠上限（使用精确容量槽并关闭 `obeyStackLimit`）。大数量内部扣料使用直接 `setStack`，避免 `extractItem` 的 64 上限。
- 机器能耗/储能占位：2,500,000 J/t（1,000,000 FE/t）与 2,500,000,000 J（1,000,000,000 FE）；基准 20 tick，不随压缩数量变化；速度升级仍按 Mekanism 缩短 tick。两机 GUI 参考 Mekanism 单体富集仓（1 输入、1 输出、能量槽、上箭头+进度条、能量条/能量页签）。
- 只用 `machine_top_simple` 占位方块模型；无安装器；无机器合成配方；无额外 LED 灯条。

### 14-3 §3-3 已落地因果工厂
- **`causal_enriching_factory`（因果律富集工厂）**：先落富集阶段。只接受压缩污浊粉/压缩致密粉，按单机 1:1 富集映射输出同 count、同矿种的压缩粉；单线程；无等级安装器；只接受压缩物品。GUI 沿用富集仓布局；输入/输出沿用单机对应槽位。
- **`causal_smelting_factory`（因果律熔炼工厂）**：只接受压缩粉，输出组件记录数量的对应主金属锭（`OreKind.primaryIngotItem()`）；单线程；GUI 沿用 Mekanism 轻型熔炼机布局；输出槽使用足够容纳大数量的精确容量槽。
- **`causal_grinding_factory`（因果律研磨工厂）**：先落地 R 阶段。主输入为压缩含卤粉，额外输入为原版砂叶粉（每条目 1 个，按组件 count 扣 N 个），按 `grindingRatio`（R）输出 **R 个 count 不变、矿种相同的压缩致密粉**；单线程；GUI 沿用本模组单体研磨机（上箭头 + 盒状进度条 + 能量条）；输入/输出槽容量覆盖大 count；R=0 时直接不处理。
- **`causal_reprocessing_factory`（因果律再处理工厂）**：B 化学品方案 + R 阶段。主输入为压缩污浊粉，化学品罐存真实化学品（非压缩化学品，带化学品槽与化学品 gauge，罐容量 2,147,483,647,000 mB 覆盖到全局压缩上限）；按再处理配方每 item 的化学品量 × 组件 count 扣料，输出 **R 个 count 不变、矿种相同的压缩含卤粉**（R 取配方输出数量，即 `reprocessingRatio`）；GUI 复制单体再处理机布局（输入槽、化学品 gauge、化学槽、输出槽、能量槽、LARGE_RIGHT 进度箭头）；输出槽支持大 R；单线程。
- 四个工厂占位能耗同 2,500,000 J/t、2,500,000,000 J，基准 200 tick；均支持速度/能量/（有化学品阶段的）化学品/消音升级，但没有等级安装器。它们共用一套自定义黑底白/白底黑交替 LED 灯条（`block/led/causality`，16×32 两帧动画、5 tick 帧间隔）与 machine_top_simple 占位机身。
- 四个工厂只提供方块/物品/容器/屏幕，**都还没有机器合成配方**。因果律工厂的普通配方也留到后续；B 化学品方案与 R 输出已先在再处理/研磨工厂验证；其余类型（Cracking/Leaching 等；用户已明确 Cracking/Leaching/Reprocessing/Grinding 走本模组单体机）尚未落地。

### 14-4 构建/部署
- `compileJava`、`runData`、`build` 分步成功；未启动游戏、未跑 selftest。最终 jar `build/libs/mekanism_processing_line_extension-1.1.0-fix.jar`，3,336,135 B，SHA-256 `2760948CE0809CC8EE04E05356E861BC8C86844FFE14FF7614A12B5AF1DB1371`；已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`。上一版活动 jar（0DF71880...36D77F）改名为 `.jar.bak`，并额外保留 `.jar.bak.20261231-14`。版本号仍 `1.1.0-fix`，未 commit/push。

## 15. 第三批修正（2026-12-31 20:40）

- **放射性**：`strontium_90` 与 `americium_241` 的 data map 移到 Mekanism 命名空间路径 `data/mekanism/data_maps/mekanism/chemical/chemical_attribute_radioactivity.json`（此前放在本模组命名空间，导致未加载）。值保持 `0.03` 与 `0.2` Sv/h，即 30 mSv/h 与 200 mSv/h（1 Sv/h = 1000 mSv/h）。
- **压缩锭**：新增 `compressed_ingot`；富集/研磨/再处理/熔炼的压缩物品映射补充 ingot。熔炼因果工厂现在把压缩粉熔炼为 `compressed_ingot`（count 不变），解压机可接受压缩锭并还原主金属锭；压缩机也接受可映射的金属锭。
- **压缩物品贴图**：采用用户提供的 `compressed_intermediate` 资源（16×512、2 tick 帧间隔动画）。`compressed_halogen_dust` 重命名为 `compressed_halogen_remaining_dust`；`compressed_dense_dust` 改为方块（方块物品），贴图使用其方块面 `block/compressed_dense_dust.png`，带方块状态/模型/掉落表。
- **Shift 详情**：压缩物品使用 Mekanism 的 `MekKeyHandler` / `MekanismKeyHandler.detailsKey`，未按详情键显示 `MekanismLang.HOLD_FOR_DETAILS`，按下后只显示 `MekanismLang.ITEM_AMOUNT`（压缩数量）和矿辞两行。
- **机器命名**：
  - `black_hole_compressor` → `black_hole_horizon_compressor`，名称 Black Hole Horizon Compressor / 黑洞视界压缩机。
  - `white_hole_decompressor` → `white_hole_horizon_decompressor`，名称 White Hole Horizon Decompressor / 白洞视界解压机。
  - 因果律工厂统一由 `causal_*` 改为 `casuality_*`；类名/字段/资源名同步改为 `Casuality` / `CASUALITY`。旧 ID 全部废除，不做迁移。
- **十二台因果工厂映射与 GUI 参考**：当前已实现 12 台：富集、熔炼、研磨、再处理、高能反应（cracking）、粉碎（crashing）、提纯（purifying）、压射（injecting）、浸出（leaching）、溶解（dissolving）、清洗（washing）、结晶（crystallizing）。
  - cracking：压缩矿球 + 真实高能反应燃料 -> R 个 count 不变的压缩残片；GUI 复制微缩仿星器（化学品 gauge 31,14、进度 77,39、能量槽 7,14、输入 55,34、化学槽 7,55、输出 113,34）。
  - crashing：压缩碎块 -> 同 count 压缩污浊粉；GUI 复制 Mekanism 粉碎机（上箭头 68,38、进度 86,38、能量条 164,16）。
  - purifying：压缩碎片 + 真实氧气 -> 同 count 压缩碎块；GUI 复制 Mekanism 提纯仓（输入 17,17、化学槽 64,53、输出 116,35、能量槽 39,35、进度 86,38、化学品横条 68,36/6×12、电量条 164,16）。
  - injecting：压缩晶体 + 真实氯化氢 -> 同 count 压缩碎片；GUI 同提纯仓布局。
  - leaching：压缩残片 + 真实化学品 + 真实液体 -> 同 count 压缩污浊晶体；GUI 复制本模组单体浸出室（能量槽 7,14、液体 gauge 31,14、化学品 gauge 54,14、输入 77,34、输出 135,34、进度 99,39、电量条 160,18、侧置液体容器槽）。
  - dissolving：压缩污浊晶体 + 真实硫酸 -> 真实数量的污浊浆液；B 化学品方案；GUI 复制 Mekanism 化学溶解室（输入 gauge 7,4、输出 gauge 131,13、进度 64,40、横向电量条 115,75、输入槽 28,36、化学槽 8,65/152,55、能量槽 152,14）。
  - washing：真实污浊浆液 + 真实水 -> 等量真实纯净浆液；B 化学品方案；每批固定 `200 × compressionAmount` mB（占位，对应一个压缩污浊晶体的产量），避免逐 mB 操作；GUI 复制 Mekanism 化学清洗机（液体 gauge 7,13、输入 gauge 28,13、输出 gauge 131,13、进度 64,39、横向电量条 115,75、侧置液体槽、化学槽 152,56、能量槽 152,14）。
  - crystallizing：真实纯净浆液 -> 一个 count 不变的压缩晶体（压缩数量 batch，占位）；B 化学品方案；GUI 复制 Mekanism 化学结晶器（化学品 gauge 7,4、进度 53,61、竖电量条 157,23、化学品槽 5,65、输出 129,57、能量槽 152,5，并保留原生结晶器信息窗口 31,13/115×42）。
- **GUI 槽位修正（2026-12-31 21:12）**：按原单机源码校正：压缩机/解压机、因果律富集/熔炼/粉碎/提纯/压射的物品输入槽由 `(17,17)` 改为 `(64,17)`（右移）；结晶工厂的化学品输入槽由 `(5,65)` 改为 `(8,65)`。其余已实现的 cracking/leaching/dissolving/washing/grinding 等槽位与源码一致。
- **结晶工厂标题修正（2026-12-31 21:15）**：结晶工厂标题不再用能量槽 x 做 `renderTitleTextWithOffset`（该偏移把标题可用宽度压到约 24px），改用完整 GUI 宽度居中绘制，避免“因果律结晶工厂”滚动显示。
- **侧配置 / 传输速率 / 容量修正（2026-12-31 21:36）**：
  - 根因：`TileComponentConfig.setupInputConfig(TransmissionType, ...)` 会把该传输类型的 `canEject` 置为 false；之前对压缩机/解压机、富集、熔炼额外调用 `setupInputConfig(ITEM, ...)`，把物品自动弹出关掉了。已移除这些多余调用，保留 `setupItemIOConfig` 创建的 INPUT/OUTPUT/INPUT_OUTPUT/ENERGY 槽配置，并显式 `setEjecting(true)`。
  - 自定义机器物品没有原生 `SIDE_CONFIG` data component；所有 12 台因果律工厂和压缩机/解压机现在通过 `MPPLSideConfig.applyDefaultItemSides` 显式套用原生 electric-machine 的物品面默认布局：除 BACK=ENERGY、RIGHT=OUTPUT 外其余面均为 INPUT，然后打开 item `setEjecting(true)`。
  - 物品槽缓存：压缩机与解压机的输入/输出物品槽都改用容量 `Integer.MAX_VALUE`（2147483647）的精确容量槽；压缩数量配置仍只决定单次处理量。
  - 自动弹出速率：Mekanism 默认 `general.chemicalAutoEjectRate` / `fluidAutoEjectRate` 均为 1024 mB/t，上限分别为 `Long.MAX_VALUE` / `Integer.MAX_VALUE`。所有因果律工厂及压缩机的 `TileComponentEjector` 改为 chemical=`Long.MAX_VALUE`、fluid=`Integer.MAX_VALUE`，避免长批次化学品被 1024 mB/t 卡住。
  - 储罐容量：Mekanism `BasicFluidTank` 容量类型为 int（上限 `Integer.MAX_VALUE`）；`BasicChemicalTank` 容量类型为 long（上限 `Long.MAX_VALUE`）。所有 B 化学品方案机器的化学品罐容量改为 `Long.MAX_VALUE`，液体罐沿用 `Integer.MAX_VALUE`。
- **当前构建**：`compileJava`、`runData`、`build` 成功；jar `build/libs/mekanism_processing_line_extension-1.1.0-fix.jar`，3,479,423 B，SHA-256 `55AFB97118EBEBD4E6F5BB1D2C9131CFCD47593020A7D54E4FB6CC7A57FB9B40`；已部署到 WSQbeta 与 `1.21.1-NeoForge_21.1.268`（旧活动 jar 保留为 `.jar.bak` 与 `.jar.bak.20261231-27`）。未启动游戏、未跑 selftest，版本仍 `1.1.0-fix`，未 commit/push。本行记录的是 1.2.0 发布前的第三批验收状态。

## 16. 1.2.0-fix 发布

- **版本**：`build.gradle.kts` 与 `neoforge.mods.toml` 同步升为 `1.2.0-fix`。
- **12 台因果律工厂配方**：以富集工厂配方为统一骨架，`A/B/C/G/H/I` 为引力合金 / 事件视界控制电路，`D/F` 为精炼幽匿锭，中心 `E` 改为对应单体机：
  - cracking → `mekanism_processing_line_extension:miniature_stellarator`
  - leaching → `mekanism_processing_line_extension:chemical_leaching_chamber`
  - dissolving → `mekanism:chemical_dissolution_chamber`
  - washing → `mekanism:chemical_washer`
  - crystallizing → `mekanism:chemical_crystallizer`
  - injecting → `mekanism:chemical_injection_chamber`
  - purifying → `mekanism:purification_chamber`
  - crashing → `mekanism:crusher`
  - reprocessing → `mekanismelements:infinity_ore_reprocessing`（带 `mekanismelements` 加载条件）
  - grinding → `mekanism_processing_line_extension:grinder`
  - enriching → `mekanism:enrichment_chamber`
  - smelting → `mekanism:energized_smelter`
- **其他 6 个机器配方**：`black_hole_horizon_compressor`、`white_hole_horizon_decompressor`、`radioisotope_thermoelectric_generator`（带 `mekanismgenerators` 条件）、`advanced_seawater_pump`（带 `mekanismelements` 条件）、`dark_matter_detector`，以及富集工厂示范配方，均已按用户提供的 KubeJS 3×3 形状落地。
- **创造栏**：
  - 主创造栏的压缩中间产物统一使用 `iron` 矿辞作为展示代表（`CompressionCatalog.displayStack` 固定 `OreKind.IRON`，缺 iron 时才回退 `firstTarget`）；
  - 12 台因果律工厂在创造栏中的顺序改为：cracking → leaching → dissolving → washing → crystallizing → injecting → purifying → crashing → reprocessing → grinding → enriching → smelting。
- **最终构建**：`compileJava`、`build` 成功；jar `build/libs/mekanism_processing_line_extension-1.2.0-fix.jar`，3,488,247 B，SHA-256 `A125DAFF0A291F31C48C4FF5F64D497B5C1C2269AB031F43DDC2DFE1F27D9EEB`。静态检查确认 jar 内 12 个因果律工厂配方齐全、中心单体机正确、`neoforge.mods.toml` 版本为 `1.2.0-fix`。未启动游戏、未跑 selftest。
- **发布动作**：按要求 bump `1.2.0-fix` 并 commit/push；此节在提交前写入。
