package com.mppl.content.module;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/**
 * 处理模块的完整目录。
 *
 * <p>2026-12-28 起目录固定为 31 个模块：4 个反质子合成模块、9 个原型模块、
 * 1 个通用单机模块和 17 个带工厂等级的通用模块。旧的 153 个各阶段专用工厂模块已删除。
 * 顺序就是“处理模块”创造栏的展示顺序：通用单机 → 17 个等级通用 → 9 个原型 → 4 个反质子。
 * 注册阶段会按 {@link IntegratedModuleSpec#isAvailable()} 过滤来源模组缺失的 EM / MEKE / EME 通用模块。</p>
 */
public final class IntegratedModules {

    /** 创造栏图标使用的模块 id。 */
    public static final String ICON_ID = "basic_universal_module";
    /** 无等级、基础线程数为 1 的通用单机模块 id；9 个原型模块转化到它。 */
    public static final String UNIVERSAL_SINGLE_ID = "universal_single_module";

    public static final List<IntegratedModuleSpec> ALL;
    public static final Map<String, IntegratedModuleSpec> BY_ID;

    static {
        List<IntegratedModuleSpec> specs = new ArrayList<>();
        specs.add(new IntegratedModuleSpec(
                UNIVERSAL_SINGLE_ID,
                null,
                1,
                IntegratedSpeedProfile.ADAPTIVE,
                IntegratedModuleKind.UNIVERSAL,
                null,
                "通用单机模块",
                "Universal Single-Thread Module"));
        for (IntegratedModuleTier tier : IntegratedModuleTier.values()) {
            specs.add(new IntegratedModuleSpec(
                    universalModuleId(tier),
                    null,
                    tier.processes(),
                    IntegratedSpeedProfile.ADAPTIVE,
                    IntegratedModuleKind.UNIVERSAL,
                    tier,
                    tier.zhName() + "通用模块",
                    tier.enName() + " Universal Module"));
        }
        for (IntegratedModuleStage stage : IntegratedModuleStage.values()) {
            if (stage != IntegratedModuleStage.ANTIPROTON_SYNTHESIS) {
                addPrototypeModule(specs, stage);
            }
        }
        addAntiprotonModules(specs, IntegratedModuleStage.ANTIPROTON_SYNTHESIS);
        ALL = List.copyOf(specs);
        Map<String, IntegratedModuleSpec> byId = new LinkedHashMap<>();
        for (IntegratedModuleSpec spec : ALL) {
            if (byId.put(spec.id(), spec) != null) {
                throw new IllegalStateException("Duplicate integrated module id: " + spec.id());
            }
        }
        BY_ID = Collections.unmodifiableMap(byId);
    }

    private IntegratedModules() {
    }

    /** 带等级通用模块的物品 id，例如 basic_universal_module。 */
    public static String universalModuleId(IntegratedModuleTier tier) {
        return tier.id() + "_universal_module";
    }

    private static void addAntiprotonModules(List<IntegratedModuleSpec> specs, IntegratedModuleStage stage) {
        int[] processes = {1, 4, 16, 64};
        for (int i = 0; i < processes.length; i++) {
            int level = i + 1;
            specs.add(new IntegratedModuleSpec(
                    "antiproton_synthesis_module_" + level,
                    stage,
                    processes[i],
                    IntegratedSpeedProfile.GENERIC,
                    IntegratedModuleKind.ANTIPROTON,
                    null,
                    level + "级反质子合成模块",
                    "Tier " + level + " Antiproton Synthesis Module"));
        }
    }

    private static void addPrototypeModule(List<IntegratedModuleSpec> specs, IntegratedModuleStage stage) {
        String id = switch (stage) {
            case PLASMA_IONIZING -> "miniature_tokamak_module";
            case CRACKING -> "miniature_stellarator_module";
            case LEACHING -> "chemical_leaching_chamber_module";
            case DISSOLVING -> "chemical_dissolution_chamber_module";
            case WASHING -> "chemical_washer_module";
            case CRYSTALLIZING -> "chemical_crystallizer_module";
            case INJECTING -> "chemical_injection_chamber_module";
            case PURIFYING -> "purification_chamber_module";
            case CRUSHING -> "crusher_module";
            default -> throw new IllegalStateException("No prototype module for stage " + stage);
        };
        IntegratedSpeedProfile profile = stage == IntegratedModuleStage.WASHING
                ? IntegratedSpeedProfile.WASHING_2N : IntegratedSpeedProfile.GENERIC;
        specs.add(new IntegratedModuleSpec(
                id,
                stage,
                1,
                profile,
                IntegratedModuleKind.SINGLE,
                null,
                "原型" + stage.zhName() + "模块",
                "Prototype " + stage.enName() + " Module"));
    }

    public static List<IntegratedModuleSpec> all() {
        return ALL;
    }

    public static @Nullable IntegratedModuleSpec byId(String id) {
        return id == null ? null : BY_ID.get(id);
    }

    public static List<IntegratedModuleSpec> forStage(int stageNumber) {
        return ALL.stream().filter(spec -> spec.appliesTo(stageNumber)).toList();
    }
}
