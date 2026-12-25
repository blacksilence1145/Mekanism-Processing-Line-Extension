# 一体化机原生速度与处理模块物品：任务交接（已完成，待 commit/push）

> 状态：**已实施（含最终收尾：模块配方、钨/钴/钨钢粒、管理员级操作协议、GUI 文案、名称颜色/动画）并通过双环境冒烟**；管理员协议贴图/名称颜色最后微调按用户要求仅静态校验。**用户已确认全部功能无误**。版本保持 `1.0.0-release`，不 bump；本交接会话未执行 commit/push，等待用户回原会话提交和推送。
> 最终 jar：**3,072,077 B**，SHA-256 `E3D2F9A4D18E1BF2D7C3A5CC4D4462830C27E1CFD3A77AFFE4548FFFD70A8875`。
> 当前实现位于工作区（尚未提交）；详细规格见 `docs/integrated-ore-processing-system-design.md` §24/§25，项目状态见 `.../projects/mekanism-processing-line-extension.md` §7.132。

## 1. 最终口径（用户已确认）

- 一体机仍是主动下单/小批量处理机；每阶段只有 1 个模块槽，模块槽容量和模块最大堆叠都是 **64**，无配置项。
- **旧处理方式全部取消**：模块槽不再接受工厂方块、单机方块或反质子合成器方块；只接受新的“处理模块”物品。**不做旧存档自动迁移**，玩家手动清理旧机器。
- 模块**全部无条件注册**，完全脱离 `ExtractingTier`、工厂方块类、工厂等级枚举与来源模组可用性。
- 最终收尾已实现模块配方：166 条转换 a + 153 条升级 b，均为标准 `crafting_shaped`、忽略 NBT；管理员级操作协议无配方。
- T10/T20 已放弃；`2147483647` 并行模块未做，最终收尾改为注册基础并行 33,554,431 的管理员级操作协议（全 10 阶段通用、自适应速度档案）。
- 版本保持 `1.0.0-release`，不 bump；本交接会话不 commit/push，由用户回原会话执行。

## 2. 模块目录（167 个）

| 类别 | 数量 | 说明 |
|---|---:|---|
| 工厂模块 | 153 | 9 类工厂 × 17 级：阶段 1/3/4 为我方等离子化/高能反应/浸出，阶段 5–10 为溶解/洗涤/结晶/压射/提纯/粉碎；id `<tier>_<type>_module` |
| 单机模块 | 9 | 阶段 1/3/4/5/6/7/8/9/10 的单机各 1 个，并行 1 |
| 反质子合成模块 | 4 | 阶段 2 专用，名称“1/2/3/4级反质子合成模块”，并行 1/4/16/64 |
| 管理员级操作协议 | 1 | `endministrator_operation_protocol`，名称“管理员级操作协议 / Endministrator Operation Protocol”，并行 33,554,431，1–10 任意阶段通用，速度档案自适应，无配方 |

- 基础并行 = `模块 processes × 槽内数量`；工厂模块直接使用该等级 `processes`，不再乘 tier 系数；单机模块为 1；管理员协议为 33,554,431，多枚时仍按 int 上限截断。
- 管理员协议可放入任意阶段模块槽；速度档案“自适应”在第 6 步解析为 `WASHING_2N`，其余阶段解析为 `GENERIC`。
- 同槽只能叠同种模块，不能混放；模块自身无升级、能量、存储、内部槽位或方块实体。
- 名称颜色：工厂模块沿用工厂等级色；EME 四级与 MEKE 的 COSMIC / INFINITE 使用与工厂物品相同的实时颜色（EME 经 `EMExtraTier.getRgbSupplier()`，MEKE COSMIC/INFINITE 经 `AdvancedTier.getPackedColor()`/`TierColor`），持续闪烁；单机/反质子模块默认白色；管理员协议名称浅紫 `#FF55FF`（MEKE Creative Upgrade 的 Rarity.EPIC 显示色）。
- 悬浮提示显示：适用阶段、基础并行、速度档案。

## 3. 速度

- `IntegratedSpeedProfile.GENERIC`：阶段 1/2/3/4/5/7/8/9/10，沿用 `MekanismUtils.getTicks`/原版每 tick 操作数模型，不改成 `2^n`。
- `IntegratedSpeedProfile.ADAPTIVE`：仅管理员协议；按实际阶段解析为第 6 步 `WASHING_2N` 或其余阶段 `GENERIC`，提示文本显示“自适应 / Adaptive”。
- `IntegratedSpeedProfile.WASHING_2N`：阶段 6 的所有洗涤模块（工厂洗涤模块与化学清洗机模块）：
  - `requiredTicks = 1`；
  - 每 tick 操作数 = `processes × 槽内数量 × 2^速度升级数 × 集成机堆叠升级倍数`。
- 批次仍受输入物品、化学品、水、输出槽/罐容量与整数上限约束。p18 + 16 级速度名义 `18×2^16 = 1,179,648 mB/t`；3,240,000 mB 水/纯净罐将单批限制到 **648,000 mB/t**，但仍远高于原先约 18 mB/t。
- `stageBatch` 在模块物品/数量或速度/堆叠/化学品/创造升级变化时失效并重算；速度/堆叠组合乘法饱和处理，最终并行按 int 上限截断。

## 4. 贴图与创造栏

- 167 张模块贴图（113 张静态 16×16 + 54 张动画 16×N），生成脚本 `tools/make_integrated_module_textures.py`，模板在 `tools/module_sources`。管理员协议与其他深色模块同底板、白色 6×2 灯条、紫色 Ω（`#A832FB`，8×8 对称，顶部横条 4px 居中、占 y=5..12，右下 20% 紫色虚影）。
- 常规模块顶部 6×2 灯条位于 `x=5..10, y=1..2`；中央绿色阶段罗马数字 `I..X`，`I` 为 5px 竖线，所有数字以 (8,9) 为中心居中；管理员协议用 8×8 对称紫色 Ω（顶部横条 4px 居中、带右下虚影）。
- 工厂模块：深色底板；顶部为该等级工厂 LED 色条，**上排原色、下排加深色**；EME 四级与 MEKE COSMIC/INFINITE 共六个等级使用与工厂 LED 同步的 `.mcmeta` 动画（54 张覆盖全部 9 个工厂阶段），其余等级静态首帧。EMExtras 1.2.2 的 ABSOLUTE_OVERCLOCKED 工厂 LED 上游静态，按六个等级的要求补了 4 帧明暗脉冲。
- 单机模块：深色底板；顶部默认橙黄色 6×2 静态灯条。
- 反质子系列：**仅阶段 2 使用白色底板**；1 级默认橙黄，2/3/4 级分别使用蓝、蓝紫、玫红静态灯条；中央统一 `II`。
- 独立创造栏“处理模块”，图标 `basic_leaching_module`，管理员协议在最前，之后按阶段排序；已内置 166 条转换配方 + 153 条升级配方，管理员协议无配方。
- 预览：`shots/integrated-modules-atlas.png`（167 个首帧总览）、`shots/admin-module.png`（管理员协议放大）、`shots/integrated-module-animation-frames.png`（六个动画等级逐帧）、`shots/integrated-module-button.png`（“模块/Modules”按钮）、`shots/integrated-module-gui.png`（WSQ 模块视图）、`shots/nuggets.png`（钨/钴/钨钢粒）。

## 5. 验证证据

- **WSQbeta**：`integrated module acceptance PASS=true modules=167 factory=153 singles=9 antiproton=4 admin=1 accepted=166 parallel4x=166 adminStages=10/10 adminParallel=10/10 adminConfig=true adminFirst=true maxStack=167 unplaceable=167 profiles=true colors=true registered=true stage2=4/4 slotLimit=true accept64=true noMix=true legacyRejected=5/5`。
- **WSQbeta**：`integrated module name colors PASS=true checked=6 matched=6`；`module recipes and nuggets PASS=true a=166/166 b=153/153 em=true meke=true eme=true`；`integrated washing speed PASS=true ... endministrator_operation_protocol(p=33554431,batch=648000,expected=648000,ticks=1,ok=true)`。
- **WSQbeta**：`integrated result route=5-10 ... output=alltheores:dirty_copper_dust x15 slots=55 ... PASS=true`；21 个客户端 probe 全部通过，GUI 主视图按钮为“模块”；无本模组模型/贴图加载错误、无新增崩溃。
- **第二实例**（无 EvolvedMekanism/EMExtras）：同一验收 `modules=167`；名称颜色 `checked=2 matched=2`；`module recipes and nuggets PASS=true a=85/85 b=72/72 em=false meke=true eme=false`；管理员协议洗涤速度 PASS；无模型/贴图/崩溃。
- 静态核对：模块 a 166 个、b 153 个 JSON，图案/中心/合金/P/Q/条件逐项审计 0 错误；管理员协议 a/b 均无配方；jar 内 167 张模块贴图（113 静态 + 54 动画，后者带 54 个 `.mcmeta`）、167 个物品模型、6 条粒转换配方与 `c:nuggets` 父子标签齐全。
- 临时测试世界已删除，原存档未动；管理员协议贴图/名称颜色微调按用户要求**只做静态校验，未启动游戏、未跑冒烟**。最终 jar 3,072,077 B / `E3D2F9A4...` 已部署到 `WSQbeta` 与 `1.21.1-NeoForge_21.1.268`；与上一版 3,072,087 B / `0292E7AE...` 逐项对比仅 `endministrator_operation_protocol.png` 变化（改为 8×8 对称，顶部横条 4px 居中）；当前 `.bak` 为上一版。双环境冒烟通过的是更早的功能基线（功能等价 jar 3,071,697 B）。本交接会话未 commit、未 push。

## 6. 改动文件

- 新代码：`content/module/IntegratedModuleKind`、`IntegratedModuleSpec`、`IntegratedModuleStage`、`IntegratedModuleTier`、`IntegratedModules`、`IntegratedSpeedProfile`；`content/item/IntegratedModuleItem`；`datagen/MPPLModuleRecipeProvider`。
- 改造：`TileEntityIntegratedOreProcessor`（模块校验/并行/速度档案/批次失效/槽容量）、`MPPLRegistration`（模块/管理员协议/粒注册与创造栏）、`MPPLCommonEvents`（模块/洗涤/配方数量/粒标签自检）、`MPPLClientEvents`（probe20 模块图标种子）、`MPPLItemModelProvider`（管理员/粒模型）、`MPPLLanguageProvider`（模块/管理员/粒/“模块”按钮/自适应文案）、`MPPLDataGenerators`（注册模块配方生成器）。
- 生成资源：`src/generated/resources` 下 319 条模块配方（166 a + 153 b）、管理员协议/粒模型与中英文名称、167 个模块模型/名称；jar 内 167 张模块贴图（113 静态 + 54 动画/54 `.mcmeta`）。
- 静态资源：管理员协议与粒贴图、`tools/make_integrated_module_textures.py`、`tools/make_nugget_textures.py`、`tools/nugget_sources/nugget_silver.png`、`tools/module_sources/upgrade_creative.png`；`c:nuggets` 父/子标签与 6 条无序配方。
- 文档/预览：`README.md`、`mods.toml` description、设计稿 §24/§25、本交接文档；`shots/` 下管理员、粒、模块总览、按钮和模块视图截图。

## 7. 遗留 / 手动验收点

- 自动探针**未打开**“处理模块”创造栏本身；建议进游戏确认创造栏排列、标题和名称提示。模块注册、模型、语言、机器视图图标和名称颜色数据已验证。
- 模块配方已实现（166 a + 153 b）；管理员协议无配方。
- `2147483647` 并行模块未做；最终收尾注册了 33,554,431 并行的管理员协议；T10/T20 已放弃。
- EMExtras 1.2.2 的 ABSOLUTE_OVERCLOCKED 工厂 LED 上游为静态；模块贴图按“六个动画等级”的要求补了 4 帧明暗脉冲，如要严格跟随工厂可改回静态。
- WSQ 日志仍有与本次无关的 `dense_*` 未注册矿石战利品表旧错误（测试环境缺对应矿石来源模组时出现），模块相关日志无该问题。
- 用户手动清理旧存档中的旧工厂/单机方块后，重新放入处理模块即可；不会自动转换。

## 8. 交给 commit/push 会话的现场状态

- **仓库**：`D:\a\Documents\mekanism_processing_line_extension`；分支 `main`，HEAD `d62de61`；截至交接时工作区有 **209** 个未提交条目（源码、生成资源、文档、工具、预览均包含）。本轮没有 commit、没有 push。
- **版本**：保持 `1.0.0-release`，不要 bump。
- **最终 jar**：`build/libs/mekanism_processing_line_extension-1.0.0-release.jar`，**3,072,077 B**，SHA-256 `E3D2F9A4D18E1BF2D7C3A5CC4D4462830C27E1CFD3A77AFFE4548FFFD70A8875`；已部署 WSQbeta 与 `1.21.1-NeoForge_21.1.268`，两处当前哈希一致；当前 `.bak` 为上一版 3,072,087 B。
- **建议提交**：在原始会话执行 `git add -A`，把本轮所有工作区改动一起提交（本轮与上一轮是同一个未提交基线，不要只提交交接文档），commit message 建议：`release: 1.0.0-release 收尾处理模块配方、粒与管理员协议`；随后 push 当前 `main`。提交前先确认没有游戏/构建进程占用目录。
- **不要提交**：`build/`、`run/`、`logs/`、`*.log`、测试世界、实例里的 `.jar`/`.bak`；这些均不在本次交接待提交清单内。`.cache` 已恢复为 HEAD 版本（工作区 `.cache` 无改动）。
- **验证状态**：双环境冒烟通过的是上一功能基线 jar 3,071,697 B（`integrated module acceptance` 167 模块/管理员 10 阶段、`module recipes and nuggets` a=166/166 b=153/153、第二实例 a=85/85 b=72/72、21 个客户端 probe）。之后仅改动管理员协议贴图/名称颜色/模组描述，用户明确要求只做静态校验；最终 jar 未再启动游戏。用户已确认最终一切无误。
- **最终确认后**：本次不再改代码/版本/资源；后续如需调整，另起一轮。
