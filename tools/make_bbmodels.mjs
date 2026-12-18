#!/usr/bin/env node
/**
 * make_bbmodels — 生成机器/工厂的 Blockbench 工程（`.bbmodel`，Java Block 格式）。
 *
 * 几何 **逐字照抄 Mek 的工厂模型**（`mekanism:block/factory/smelting/base.json`，
 * "Made by CyanideX using Blockbench"），包括它的 cullface 分布 —— 这是「相邻方块透视」的正解：
 *
 *   front_panel 0..16 × 0..16 × 0..4      正面板
 *   base        0..16 × 0..4  × 5..16     底裙
 *   body        1..15 × 0..15 × 4..15     内胆（顶面 y=15 → 形成 1px 凹顶，这就是 Mek 的层次感）
 *   port        4..12 × 4..12 × 14.02..16.02  背面端口（超出方块 0.02）
 *   port_led    4..12 × 4..12 × 16.02        绿色自发光框（Mek 的 models/ports_led）
 *   stack1..4   四角柱（高到 y=16，凸起于凹顶）
 *   front_panel_led  6×1 薄片，z 0.01..1.01 —— 正面靠贴图第 0 行透明孔、顶部靠第 15 行透明孔透光
 *
 * 贴图索引：0=侧 1=正 2=顶 3=底 4=背 5=ports 6=ports_led 7=LED
 * `@` 前缀 = 直接引用其它模组的贴图 id（如 `@mekanism:block/models/ports_led`）。
 *
 * 用法：node tools/make_bbmodels.mjs
 */

import fs from 'node:fs';
import path from 'node:path';

const OUT_DIR = path.resolve('blockbench');

let uuidCounter = 0;
const uuid = () => {
    uuidCounter += 1;
    const n = uuidCounter.toString(16).padStart(12, '0');
    return `b0d7c1a2-${n.slice(0, 4)}-4a00-9000-${n}`;
};

function cube(name, from, to, tex, defaultTex = 0) {
    const faces = {};
    for (const dir of ['north', 'east', 'south', 'west', 'up', 'down']) {
        if (tex[dir] === null) {
            continue;
        }
        const index = tex[dir] !== undefined ? tex[dir] : defaultTex;
        const face = { uv: tex[`uv_${dir}`] || [0, 0, 16, 16], texture: index };
        if (tex[`rot_${dir}`]) {
            face.rotation = tex[`rot_${dir}`];
        }
        const cull = tex[`cull_${dir}`];
        if (cull === true) {
            face.cullface = dir;
        } else if (typeof cull === 'string') {
            face.cullface = cull;
        }
        faces[dir] = face;
    }
    return { name, from, to, origin: [8, 8, 8], faces, type: 'cube', uuid: uuid() };
}

function textures(names) {
    return names.map((name, index) => ({
        // `@` 开头的名字保持原样：转换器据此直接引用其它模组的贴图 id
        name,
        id: String(index),
        path: `${name}.png`,
        relative_path: `${name}.png`,
        folder: 'block',
        namespace: name.startsWith('@') ? name.slice(1).split(':')[0] : 'mekanism_processing_line_extension',
        width: 16,
        height: 16,
        uv_width: 16,
        uv_height: 16,
        particle: index === 0,
    }));
}

function project(name, textureNames, elements) {
    return {
        meta: { format_version: '4.10', model_format: 'java_block', box_uv: false },
        name,
        model_identifier: name,
        variable_placeholders: '',
        variable_placeholder_buttons: [],
        resolution: { width: 16, height: 16 },
        elements,
        outliner: elements.map((element) => element.uuid),
        textures: textures(textureNames),
        render_type: 'minecraft:cutout',
    };
}

/**
 * Mek 的工厂几何（9 件），textures 索引：
 * 0=侧 1=正 2=顶 3=底 4=背 5=ports 6=ports_led
 */
function mekFactoryShell() {
    // 逐面照抄 Mek 的 smelting/base.json（含它会省略的面与 cullface 位置）
    return [
        // 与 Mek 完全一致的正面板（z 0..4）。模型里的缝一律保留，
        // 由方块的 AttributeCustomShape（精确并集）保证「缝里看到的是邻块贴图而不是虚空」。
        cube('front_panel', [0, 0, 0], [16, 16, 4], {
            north: 1, cull_north: true,
            east: 0, cull_east: true, uv_east: [4, 0, 0, 16],
            west: 0, cull_west: true, uv_west: [0, 0, 4, 16],
            up: 2, cull_up: true, uv_up: [0, 12, 16, 16], rot_up: 180,
            down: 3, cull_down: true, uv_down: [0, 0, 16, 4], rot_down: 180,
            south: 4, uv_south: [0, 0, 16, 16],
        }),
        cube('base', [0, 0, 5], [16, 4, 16], {
            north: 0, uv_north: [0, 12, 16, 16],
            east: 0, cull_east: true, uv_east: [16, 12, 5, 16],
            west: 0, cull_west: true, uv_west: [5, 12, 16, 16],
            south: 4, cull_south: true, uv_south: [0, 12, 16, 16],
            up: 2, uv_up: [0, 0, 16, 11],
            down: 3, cull_down: true, uv_down: [0, 5, 16, 16], rot_down: 180,
        }),
        // 内胆：Mek 没有 north 面（藏在正面板后面），down 带 cullface
        cube('body', [1, 0, 4], [15, 15, 15], {
            north: null,
            east: 0, uv_east: [15, 1, 4, 16],
            south: 2, uv_south: [1, 1, 15, 16],
            west: 0, uv_west: [4, 1, 15, 16],
            up: 2, uv_up: [1, 1, 15, 12], rot_up: 180,
            down: 3, cull_down: true, uv_down: [1, 4, 15, 15], rot_down: 180,
        }),
        // 背面端口：Mek 让端口超出方块 0.02，且 east/west/down 的 cullface 都标 south
        cube('port', [4, 4, 14.02], [12, 12, 16.02], {
            east: 5, cull_east: 'south', uv_east: [7, 0, 9, 8],
            south: 5, cull_south: true, uv_south: [0, 0, 8, 8],
            west: 5, cull_west: 'south', uv_west: [7, 0, 9, 8],
            up: 5, uv_up: [0, 7, 8, 9],
            down: 5, cull_down: 'south', uv_down: [0, 7, 8, 9],
            north: null,
        }, 5),
        cube('port_led', [4, 4, 16.02], [12, 12, 16.02], {
            south: 6, cull_south: true, uv_south: [8, 8, 16, 16],
            north: null, east: null, west: null, up: null, down: null,
        }, 6),
        // 四根角柱：Mek 没有 down 面（底面由 base 覆盖），其余按 Mek
        cube('stack1', [11, 4, 5], [16, 16, 10], {
            north: 0, uv_north: [5, 0, 10, 12],
            east: 0, cull_east: true, uv_east: [11, 0, 16, 12],
            south: 0, uv_south: [5, 0, 10, 12],
            west: 0, uv_west: [5, 0, 10, 12],
            up: 2, cull_up: true, uv_up: [11, 6, 16, 11],
            down: null,
        }),
        cube('stack2', [0, 4, 5], [5, 16, 10], {
            north: 0, uv_north: [5, 0, 10, 12],
            east: 0, uv_east: [5, 0, 10, 12],
            south: 0, uv_south: [5, 0, 10, 12],
            west: 0, cull_west: true, uv_west: [5, 0, 10, 12],
            up: 2, cull_up: true, uv_up: [11, 6, 16, 11],
            down: null,
        }),
        cube('stack3', [11, 4, 11], [16, 16, 16], {
            north: 0, uv_north: [11, 0, 16, 12],
            east: 0, cull_east: true, uv_east: [5, 0, 10, 12],
            south: 0, cull_south: true, uv_south: [16, 0, 11, 12],
            west: 0, uv_west: [11, 0, 16, 12],
            up: 2, cull_up: true, uv_up: [11, 0, 16, 5],
            down: null,
        }),
        cube('stack4', [0, 4, 11], [5, 16, 16], {
            north: 0, uv_north: [11, 0, 16, 12],
            east: 0, uv_east: [11, 0, 16, 12],
            south: 0, cull_south: true, uv_south: [11, 0, 16, 12],
            west: 0, cull_west: true, uv_west: [11, 0, 16, 12],
            up: 2, cull_up: true, uv_up: [11, 0, 16, 5],
            down: null,
        }),
    ];
}
/** Mek 的等级标识薄片：6×1×1，正面 + 顶面两个面，UV 行 = 等级序号 */
function tierLed(row = 1, ledTex = 7) {
    return cube('front_panel_led', [4.98, 14.99, 0.01], [11.02, 15.99, 1.01], {
        north: ledTex, uv_north: [0, row, 6, row + 1],
        up: ledTex, uv_up: [0, row, 6, row + 1], rot_up: 180,
        south: null, east: null, west: null, down: null,
    }, ledTex);
}

const PORTS = '@mekanism:block/models/ports';
const PORTS_LED = '@mekanism:block/models/ports_led';

const designs = [];

/** 单体机：Mek 几何 + 端口，无警戒条、无等级灯 */
function chamber(name, frontTex) {
    designs.push(project(name,
        ['machine_side', frontTex, 'machine_top', 'machine_bottom', 'machine_back', PORTS, PORTS_LED],
        mekFactoryShell()));
}
chamber('chamber_a_front_window', 'machine_front_chamber');
chamber('chamber_b_tokamak', 'machine_front_tokamak');
chamber('chamber_b_stellarator', 'machine_front_stellarator');

/** 工厂机身（无 LED，供 composite 复用） */
const FACTORY_TEX = ['factory_side', 'factory_front', 'factory_top', 'machine_bottom', 'machine_back', PORTS, PORTS_LED];
designs.push(project('factory_body', FACTORY_TEX, mekFactoryShell()));
/** 工厂展示件（含第 1 级 LED，方便在 Blockbench 里看效果） */
designs.push(project('factory_casing_led', [...FACTORY_TEX, 'led/mek'],
    [...mekFactoryShell(), tierLed(1, 7)]));

fs.mkdirSync(OUT_DIR, { recursive: true });
for (const design of designs) {
    fs.writeFileSync(path.join(OUT_DIR, `${design.name}.bbmodel`), `${JSON.stringify(design, null, 2)}\n`, 'utf8');
    console.log(`[bbmodel] ${design.name}: 元素 ${design.elements.length} 个, 贴图 ${design.textures.length} 张`);
}
console.log(`共 ${designs.length} 个 -> ${OUT_DIR}`);
