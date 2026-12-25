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
 * <p>这里显式列出 17 个工厂等级、9 个普通阶段、4 个反质子合成等级与 1 个管理员协议；
 * 这是完整规格目录，注册阶段会按 {@link IntegratedModuleSpec#isAvailable()} 过滤来源模组缺失的
 * EM / MEKE / EME 工厂模块。顺序就是“处理模块”创造栏的展示顺序：管理员协议最前，之后阶段 1..10，
 * 每阶段单机模块在前、工厂模块按等级展示顺序在后；第 2 阶段显示 1..4 级反质子合成模块。</p>
 */
public final class IntegratedModules {

    /** 创造栏图标使用的模块 id。 */
    public static final String ICON_ID = "basic_leaching_module";

    public static final List<IntegratedModuleSpec> ALL;
    public static final Map<String, IntegratedModuleSpec> BY_ID;

    static {
        List<IntegratedModuleSpec> specs = new ArrayList<>();
        // 管理员协议放在处理模块创造栏最前面，可在全部十个阶段通用。
        specs.add(new IntegratedModuleSpec(
                "endministrator_operation_protocol",
                IntegratedModuleStage.ALL_STAGES,
                33_554_431,
                IntegratedSpeedProfile.ADAPTIVE,
                IntegratedModuleKind.ADMIN,
                null,
                "管理员级操作协议",
                "Endministrator Operation Protocol"));
        for (IntegratedModuleStage stage : IntegratedModuleStage.values()) {
            if (stage == IntegratedModuleStage.ALL_STAGES) {
                continue;
            }
            if (stage == IntegratedModuleStage.ANTIPROTON_SYNTHESIS) {
                addAntiprotonModules(specs, stage);
                continue;
            }
            addSingleModule(specs, stage);
            for (IntegratedModuleTier tier : IntegratedModuleTier.values()) {
                String id = tier.id() + "_" + stage.id() + "_module";
                String zhName = tier.zhName() + stage.zhName() + "模块";
                String enName = tier.enName() + " " + stage.enName() + " Module";
                IntegratedSpeedProfile profile = stage == IntegratedModuleStage.WASHING
                        ? IntegratedSpeedProfile.WASHING_2N : IntegratedSpeedProfile.GENERIC;
                specs.add(new IntegratedModuleSpec(id, stage, tier.processes(), profile,
                        IntegratedModuleKind.FACTORY, tier, zhName, enName));
            }
        }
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

    private static void addSingleModule(List<IntegratedModuleSpec> specs, IntegratedModuleStage stage) {
        String id;
        String zhName;
        String enName;
        switch (stage) {
            case PLASMA_IONIZING -> {
                id = "miniature_tokamak_module";
                zhName = "微缩托卡马克模块";
                enName = "Miniature Tokamak Module";
            }
            case CRACKING -> {
                id = "miniature_stellarator_module";
                zhName = "微缩仿星器模块";
                enName = "Miniature Stellarator Module";
            }
            case LEACHING -> {
                id = "chemical_leaching_chamber_module";
                zhName = "化学浸出室模块";
                enName = "Chemical Leaching Chamber Module";
            }
            case DISSOLVING -> {
                id = "chemical_dissolution_chamber_module";
                zhName = "化学溶解室模块";
                enName = "Chemical Dissolution Chamber Module";
            }
            case WASHING -> {
                id = "chemical_washer_module";
                zhName = "化学清洗机模块";
                enName = "Chemical Washer Module";
            }
            case CRYSTALLIZING -> {
                id = "chemical_crystallizer_module";
                zhName = "化学结晶器模块";
                enName = "Chemical Crystallizer Module";
            }
            case INJECTING -> {
                id = "chemical_injection_chamber_module";
                zhName = "化学压射室模块";
                enName = "Chemical Injection Chamber Module";
            }
            case PURIFYING -> {
                id = "purification_chamber_module";
                zhName = "提纯仓模块";
                enName = "Purification Chamber Module";
            }
            case CRUSHING -> {
                id = "crusher_module";
                zhName = "粉碎机模块";
                enName = "Crusher Module";
            }
            default -> throw new IllegalStateException("No single module for stage " + stage);
        }
        IntegratedSpeedProfile profile = stage == IntegratedModuleStage.WASHING
                ? IntegratedSpeedProfile.WASHING_2N : IntegratedSpeedProfile.GENERIC;
        specs.add(new IntegratedModuleSpec(id, stage, 1, profile, IntegratedModuleKind.SINGLE,
                null, zhName, enName));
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
