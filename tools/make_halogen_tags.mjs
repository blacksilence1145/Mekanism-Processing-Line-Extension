#!/usr/bin/env node
/**
 * 生成再处理/研磨中间体标签：每个矿 c:halogen_remaining_dusts/<ore> 与总标签
 * c:halogen_remaining_dusts。所有条目 required=false：再处理系数=0 时含卤矿物粉物品不注册，
 * 标签仍可正常加载。
 *
 * 用法：node tools/make_halogen_tags.mjs
 */
import fs from 'node:fs';
import path from 'node:path';

const source = fs.readFileSync('src/main/java/com/mppl/content/OreKind.java', 'utf8');
const ids = [...source.matchAll(/\b[A-Z_]+\(\s*"([a-z0-9_]+)"\s*,\s*0x[0-9A-Fa-f]{6}/g)].map((m) => m[1]);
if (ids.length < 50) {
    throw new Error(`unexpected ore count ${ids.length}`);
}
const root = path.resolve('src/main/resources/data/c/tags/item/halogen_remaining_dusts');
for (const id of ids) {
    const file = path.join(root, `${id}.json`);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, JSON.stringify({
        values: [{ id: `mekanism_processing_line_extension:halogen_remaining_${id}_dust`, required: false }],
    }, null, 2) + '\n');
}
const parent = path.resolve('src/main/resources/data/c/tags/item/halogen_remaining_dusts.json');
fs.writeFileSync(parent, JSON.stringify({
    values: ids.map((id) => ({
        id: `mekanism_processing_line_extension:halogen_remaining_${id}_dust`,
        required: false,
    })),
}, null, 2) + '\n');
console.log(`[tags] halogen_remaining_dusts: ${ids.length} ores`);
