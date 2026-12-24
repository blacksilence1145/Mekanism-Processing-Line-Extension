#!/usr/bin/env node
/**
 * 生成 1.2.0 的致密粉物品标签（每个矿 c:dense_dusts/<ore> 与总标签 c:dense_dusts）。
 * 所有条目 required=false：倍率=0 时致密粉物品不注册，标签仍可正常加载。
 * 用法：node tools/make_120_tags.mjs
 */
import fs from 'node:fs';
import path from 'node:path';

const source = fs.readFileSync('src/main/java/com/mppl/content/OreKind.java', 'utf8');
const ids = [...source.matchAll(/\b[A-Z_]+\(\s*"([a-z0-9_]+)"\s*,\s*0x[0-9A-Fa-f]{6}/g)].map((m) => m[1]);
if (ids.length < 50) {
    throw new Error(`unexpected ore count ${ids.length}`);
}
const root = path.resolve('src/main/resources/data/c/tags/item');
for (const id of ids) {
    const file = path.join(root, 'dense_dusts', `${id}.json`);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, JSON.stringify({
        values: [{ id: `mekanism_processing_line_extension:dense_dust_${id}`, required: false }],
    }, null, 2) + '\n');
}
fs.mkdirSync(root, { recursive: true });
fs.writeFileSync(path.join(root, 'dense_dusts.json'), JSON.stringify({
    values: ids.map((id) => ({
        id: `mekanism_processing_line_extension:dense_dust_${id}`,
        required: false,
    })),
}, null, 2) + '\n');
console.log(`[tags] dense_dusts: ${ids.length} ores`);
