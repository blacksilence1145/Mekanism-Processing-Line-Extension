#!/usr/bin/env node
/**
 * make_factory_models — 生成 17 级工厂模型（**照 Mek 的做法：neoforge:composite**）。
 *
 * 每级 = composite：
 *   base      → `mppl:block/factory/body`（所有等级共用机身）
 *   front_led → `mppl:block/factory/led/<tier>`（单个 6×1×1 薄片，只有贴图与 UV 行不同）
 *
 * LED 薄片放在**方块内部**（Mek 的原位置），靠正面贴图第 0 行、顶面贴图第 15 行的透明孔透光 ——
 * 这样正面和顶面都能看到等级色，观感与 Mek 一致。
 *
 * 用法：node tools/make_factory_models.mjs
 */

import fs from 'node:fs';
import path from 'node:path';

const MODID = 'mekanism_processing_line_extension';
const OUT = path.resolve(`src/main/resources/assets/${MODID}/models/block/factory`);
const BODY_MODEL = `${MODID}:block/factory/body`;

/** 等级 -> [LED 贴图（不含扩展名）, UV 行] */
const TIERS = [
    ['basic', 'led/mek', 0],
    ['advanced', 'led/mek', 1],
    ['elite', 'led/mek', 2],
    ['ultimate', 'led/mek', 3],
    ['overclocked', 'led/em', 0],
    ['absolute', 'led/mek_extras', 0],
    ['absolute_overclocked', 'led/emextras', 0],
    ['quantum', 'led/em', 1],
    ['supreme', 'led/mek_extras', 1],
    ['supreme_quantum', 'led/emextras_supreme_quantum', 1],
    ['dense', 'led/em', 2],
    ['cosmic', 'led/mek_extras_cosmic', 2],
    ['cosmic_dense', 'led/emextras_cosmic_dense', 2],
    ['multiversal', 'led/em', 3],
    ['infinite', 'led/mek_extras_infinite', 3],
    ['infinite_multiversal', 'led/emextras_infinite_multiversal', 3],
    ['creative', 'led/em', 4],
    // ADMINISTRATOR/ENDMINISTRATOR 暂用灰色占位 LED 贴图与第 0 行。
    ['administrator', 'led/administrator', 0],
    ['pending_endministrator', 'led/pending_endministrator', 0],
];

/** Mek 原样的等级标识薄片：6×1×1，位于方块内部（z 0.01..1.01 / y 14.99..15.99） */
function ledModel(row, texture) {
    return {
        textures: { led: `${MODID}:block/${texture}` },
        elements: [
            {
                name: 'front_panel_led',
                from: [4.98, 14.99, 0.01],
                to: [11.02, 15.99, 1.01],
                faces: {
                    north: { uv: [0, row, 6, row + 1], texture: '#led', cullface: 'north' },
                    up: { uv: [0, row, 6, row + 1], rotation: 180, texture: '#led', cullface: 'up' },
                },
            },
        ],
    };
}

function writeJson(relative, value) {
    const target = path.join(OUT, relative);
    fs.mkdirSync(path.dirname(target), { recursive: true });
    fs.writeFileSync(target, `${JSON.stringify(value, null, 2)}\n`, 'utf8');
}

for (const [tier, texture, row] of TIERS) {
    for (const active of [false, true]) {
        const led = ledModel(row, texture);
        if (active) {
            led.elements[0].neoforge_data = { block_light: 15, sky_light: 15 };
        }
        writeJson(`led/${active ? 'active/' : ''}${tier}.json`, led);
        writeJson(`${active ? 'active/' : ''}${tier}.json`, {
            loader: 'neoforge:composite',
            parent: 'block/block',
            textures: { particle: `${MODID}:block/factory_front` },
            item_render_order: ['base', 'front_led'],
            children: {
                base: { parent: BODY_MODEL },
                front_led: { parent: `${MODID}:block/factory/led/${active ? 'active/' : ''}${tier}` },
            },
        });
    }
}

console.log(`[factory] ${TIERS.length} 级 -> ${OUT}（composite：body + led/<tier>）`);
