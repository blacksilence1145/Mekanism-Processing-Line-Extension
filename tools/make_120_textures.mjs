#!/usr/bin/env node
/**
 * 1.2.0 新增物品/方块贴图（16×16）。只生成新增资源，不覆盖现有工厂贴图。
 * 钨/钴/钨钢系列贴图由 tools/recolor_series_textures.py 生成，致密粉由
 * tools/make_dense_dust_textures.py 生成，砂叶粉/端口 LED/研磨机正面由
 * tools/make_120_followup_textures.py 生成；本脚本只保留砂叶本体/物品贴图。
 * 用法：node tools/make_120_textures.mjs
 */
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';

const ROOT = path.resolve('src/main/resources/assets/mekanism_processing_line_extension/textures');
const BLOCK = path.join(ROOT, 'block');
const ITEM = path.join(ROOT, 'item');

const CRC_TABLE = (() => {
    const table = new Int32Array(256);
    for (let n = 0; n < 256; n++) {
        let c = n;
        for (let k = 0; k < 8; k++) c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1;
        table[n] = c;
    }
    return table;
})();
const crc32 = (buf) => {
    let c = 0xFFFFFFFF;
    for (const byte of buf) c = CRC_TABLE[(c ^ byte) & 0xFF] ^ (c >>> 8);
    return (c ^ 0xFFFFFFFF) >>> 0;
};
const chunk = (type, data) => {
    const length = Buffer.alloc(4);
    length.writeUInt32BE(data.length);
    const body = Buffer.concat([Buffer.from(type, 'ascii'), data]);
    const crc = Buffer.alloc(4);
    crc.writeUInt32BE(crc32(body));
    return Buffer.concat([length, body, crc]);
};
function writePng(file, width, height, rgba) {
    const header = Buffer.alloc(13);
    header.writeUInt32BE(width, 0);
    header.writeUInt32BE(height, 4);
    header[8] = 8;
    header[9] = 6;
    const raw = Buffer.alloc((width * 4 + 1) * height);
    for (let y = 0; y < height; y++) {
        raw[y * (width * 4 + 1)] = 0;
        rgba.copy(raw, y * (width * 4 + 1) + 1, y * width * 4, (y + 1) * width * 4);
    }
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, Buffer.concat([
        Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]),
        chunk('IHDR', header),
        chunk('IDAT', zlib.deflateSync(raw, { level: 9 })),
        chunk('IEND', Buffer.alloc(0)),
    ]));
}

function hash(x, y, seed = 0) {
    let h = (x * 374761393 + y * 668265263 + seed * 2654435761) & 0xFFFFFFFF;
    h = (h ^ (h >>> 13)) * 1274126177;
    h = (h ^ (h >>> 16)) & 0xFFFFFFFF;
    return (h & 0xFFFF) / 0xFFFF;
}
const clamp = (v) => Math.max(0, Math.min(255, Math.round(v)));

class Canvas {
    constructor(seed = 1) {
        this.pixels = new Uint8Array(16 * 16 * 4);
        this.seed = seed;
    }
    set(x, y, color, alpha = 255) {
        if (x < 0 || y < 0 || x >= 16 || y >= 16) return;
        const i = (y * 16 + x) * 4;
        if (color === null) {
            this.pixels[i + 3] = 0;
            return;
        }
        this.pixels[i] = color[0];
        this.pixels[i + 1] = color[1];
        this.pixels[i + 2] = color[2];
        this.pixels[i + 3] = alpha;
    }
    fill(x1, y1, x2, y2, color, amount = 4) {
        for (let y = y1; y < y2; y++) {
            for (let x = x1; x < x2; x++) {
                const d = Math.round((hash(x, y, this.seed) - 0.5) * 2 * amount);
                this.set(x, y, [clamp(color[0] + d), clamp(color[1] + d), clamp(color[2] + d)]);
            }
        }
    }
    rect(x1, y1, x2, y2, color) {
        for (let y = y1; y < y2; y++) for (let x = x1; x < x2; x++) this.set(x, y, color);
    }
    blob(cx, cy, color, seed = 3) {
        const pattern = [
            [0, -1], [-1, 0], [0, 0], [1, 0], [0, 1],
            [-2, 0], [2, 0], [-1, -1], [1, 1],
        ];
        for (const [dx, dy] of pattern) {
            if (hash(cx + dx, cy + dy, seed) > 0.75) this.set(cx + dx, cy + dy, color);
        }
    }
    save(file) {
        writePng(file, 16, 16, Buffer.from(this.pixels));
        console.log(`[tex] ${file}`);
    }
}

function ore(file, base, fleck, dark) {
    const c = new Canvas(file.length);
    for (let y = 0; y < 16; y++) {
        for (let x = 0; x < 16; x++) {
            const n = hash(x, y, 5);
            const d = Math.round((n - 0.5) * 26);
            c.set(x, y, [clamp(base[0] + d), clamp(base[1] + d), clamp(base[2] + d)]);
        }
    }
    for (let i = 0; i < 18; i++) {
        const x = Math.floor(hash(i, 1, file.length) * 16);
        const y = Math.floor(hash(i, 2, file.length) * 16);
        c.set(x, y, fleck);
        if (hash(i, 3, 9) > 0.45) c.set(x + 1, y, fleck);
        if (hash(i, 4, 9) > 0.65) c.set(x, y + 1, dark);
    }
    c.save(path.join(BLOCK, `${file}.png`));
}

function itemDust(file, base, highlight) {
    const c = new Canvas(7);
    // 开口向上的粉堆轮廓
    const rows = [
        [6, 10], [5, 11], [4, 12], [3, 13], [2, 14], [1, 14], [0, 15],
    ];
    for (let y = 4; y < 15; y++) {
        const spread = Math.floor((y - 4) * 0.45) + 1;
        const left = Math.max(3, 8 - spread);
        const right = Math.min(13, 8 + spread);
        for (let x = left; x < right; x++) {
            const n = hash(x, y, 31);
            const d = Math.round((n - 0.5) * 30);
            c.set(x, y, [clamp(base[0] + d), clamp(base[1] + d), clamp(base[2] + d)]);
        }
    }
    for (let i = 0; i < 6; i++) {
        c.set(4 + i, 7 + (i % 3), highlight);
    }
    // 底部深色轮廓
    for (let x = 2; x < 14; x++) c.set(x, 14, [base[0] - 35, base[1] - 35, base[2] - 35]);
    c.save(path.join(ITEM, `${file}.png`));
}

function itemIngot(file, base, light) {
    const c = new Canvas(11);
    for (let y = 0; y < 16; y++) {
        for (let x = 0; x < 16; x++) {
            const inBody = (x >= 2 && x <= 13 && y >= 5 && y <= 10)
                || (x >= 3 && x <= 14 && y >= 11 && y <= 12);
            if (!inBody) continue;
            const d = Math.round((hash(x, y, 17) - 0.5) * 18);
            c.set(x, y, [clamp(base[0] + d), clamp(base[1] + d), clamp(base[2] + d)]);
        }
    }
    for (let x = 3; x <= 12; x++) c.set(x, 5, light);
    for (let x = 3; x <= 13; x++) c.set(x, 12, [base[0] - 30, base[1] - 30, base[2] - 30]);
    for (let x = 3; x <= 11; x++) c.set(x, 6, [clamp(base[0] + 18), clamp(base[1] + 18), clamp(base[2] + 18)]);
    c.save(path.join(ITEM, `${file}.png`));
}

function itemCasing(file, base, light, dark) {
    const c = new Canvas(23);
    for (let y = 2; y <= 13; y++) {
        for (let x = 2; x <= 13; x++) {
            const edge = x === 2 || x === 13 || y === 2 || y === 13;
            const inner = x >= 5 && x <= 10 && y >= 5 && y <= 10;
            if (edge) c.set(x, y, dark);
            else if (inner) c.set(x, y, y === 5 || x === 5 ? light : base);
            else {
                const d = Math.round((hash(x, y, 41) - 0.5) * 16);
                c.set(x, y, [clamp(base[0] + d), clamp(base[1] + d), clamp(base[2] + d)]);
            }
        }
    }
    for (let x = 3; x <= 12; x++) c.set(x, 3, light);
    for (let y = 3; y <= 12; y++) c.set(3, y, [base[0] + 12, base[1] + 12, base[2] + 12]);
    c.save(path.join(ITEM, `${file}.png`));
}

function sandleafFlower(file, toBlock) {
    const c = new Canvas(5);
    // 茎和叶
    for (let y = 8; y < 16; y++) c.set(8, y, [70, 122, 55]);
    c.set(7, 11, [82, 142, 60]);
    c.set(6, 12, [82, 142, 60]);
    c.set(9, 13, [82, 142, 60]);
    c.set(10, 14, [82, 142, 60]);
    // 花头：沙色花瓣 + 浅色高光
    const petals = [
        [8, 3], [7, 4], [8, 4], [9, 4], [6, 5], [7, 5], [8, 5], [9, 5], [10, 5],
        [7, 6], [8, 6], [9, 6], [8, 7],
    ];
    for (const [x, y] of petals) c.set(x, y, [208, 180, 116]);
    for (const [x, y] of [[8, 4], [8, 5], [8, 6]]) c.set(x, y, [235, 216, 160]);
    for (const [x, y] of [[7, 4], [9, 4], [6, 5], [10, 5]]) c.set(x, y, [182, 148, 92]);
    c.save(path.join(toBlock ? BLOCK : ITEM, `${file}.png`));
}

// ---------------------------------------------------------------- 方块 / 物品
sandleafFlower('sandleaf', true);
sandleafFlower('sandleaf', false);
