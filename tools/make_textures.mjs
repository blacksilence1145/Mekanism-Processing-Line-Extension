#!/usr/bin/env node
/**
 * make_textures — 程序化生成机器贴图（16×16）。
 *
 * 本轮改动：**加入灰色噪点**，贴近 Mek 原版贴图的质感。
 * 参考 `smelting_factory_*.png` 的实测分布：同一块面板不是单一灰，而是
 * 一串相邻灰阶（例如侧面 #24/#1D/#22/#21/#33/#25）随机分布 —— 也就是「抖动噪点」。
 *
 * 但仍保持本模组原来的**主色调与版面**不变（尤其 front 面只轻微处理），
 * 做法：把原来的纯色填充换成「基准色 ± 少量灰阶抖动」，结构元素（缝、铆钉、警戒条、端口、LED 孔）照旧。
 *
 * 用法：node tools/make_textures.mjs
 */

import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';

const OUT = path.resolve('src/main/resources/assets/mekanism_processing_line_extension/textures/block');

// ---------------------------------------------------------------- 极简 PNG 编码
const CRC_TABLE = (() => {
    const table = new Int32Array(256);
    for (let n = 0; n < 256; n++) {
        let c = n;
        for (let k = 0; k < 8; k++) {
            c = c & 1 ? 0xEDB88320 ^ (c >>> 1) : c >>> 1;
        }
        table[n] = c;
    }
    return table;
})();

const crc32 = (buf) => {
    let c = 0xFFFFFFFF;
    for (const byte of buf) {
        c = CRC_TABLE[(c ^ byte) & 0xFF] ^ (c >>> 8);
    }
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

// ---------------------------------------------------------------- 调色板（主色调不变）
const C = {
    D1: [0x1D, 0x1D, 0x1D],
    D3: [0x31, 0x31, 0x31],
    M1: [0x4E, 0x4E, 0x4E],
    M2: [0x58, 0x58, 0x58],
    L1: [0x6F, 0x6F, 0x6F],
    L2: [0x8B, 0x8B, 0x8B],
    Y: [0xCA, 0xA8, 0x4E],
    SIDE: [0x3A, 0x3A, 0x3A],
    TEAL: [0x3F, 0xBF, 0xC0],
    PLASMA: [0xB9, 0x4E, 0xC4],
    STEL: [0x2C, 0xDE, 0xDF],
};

/** 确定性噪声 0..1（同一坐标永远同一值，保证贴图可复现） */
function noise(x, y, seed = 0) {
    let h = (x * 374761393 + y * 668265263 + seed * 2654435761) & 0xFFFFFFFF;
    h = (h ^ (h >>> 13)) * 1274126177;
    h = (h ^ (h >>> 16)) & 0xFFFFFFFF;
    return (h & 0xFFFF) / 0xFFFF;
}

class Canvas {
    constructor(size = 16, seed = 1) {
        this.size = size;
        this.seed = seed;
        this.pixels = new Uint8Array(size * size * 4);
    }

    set(x, y, color) {
        if (x < 0 || y < 0 || x >= this.size || y >= this.size) {
            return;
        }
        const i = (y * this.size + x) * 4;
        if (color === null) {
            this.pixels[i + 3] = 0;
            return;
        }
        this.pixels[i] = color[0];
        this.pixels[i + 1] = color[1];
        this.pixels[i + 2] = color[2];
        this.pixels[i + 3] = 255;
    }

    /** 带灰色噪点的填充：基准色 ± amount（逐像素抖动，模拟 Mek 的多灰阶面板） */
    fill(x1, y1, x2, y2, color, amount = 4) {
        for (let y = y1; y < y2; y++) {
            for (let x = x1; x < x2; x++) {
                const n = noise(x, y, this.seed);
                const delta = Math.round((n - 0.5) * 2 * amount);
                this.set(x, y, [
                    Math.max(0, Math.min(255, color[0] + delta)),
                    Math.max(0, Math.min(255, color[1] + delta)),
                    Math.max(0, Math.min(255, color[2] + delta)),
                ]);
            }
        }
    }

    /** 纯色（用于缝、铆钉、警戒条等结构元素，不加噪点以免糊掉） */
    solid(x1, y1, x2, y2, color) {
        for (let y = y1; y < y2; y++) {
            for (let x = x1; x < x2; x++) {
                this.set(x, y, color);
            }
        }
    }

    clear(x1, y1, x2, y2) {
        for (let y = y1; y < y2; y++) {
            for (let x = x1; x < x2; x++) {
                this.set(x, y, null);
            }
        }
    }

    hazard(y, x1 = 0, x2 = 16) {
        for (let x = x1; x < x2; x++) {
            this.set(x, y, (x + y) % 2 === 0 ? C.Y : C.D1);
        }
    }

    save(file) {
        writePng(path.join(OUT, file), this.size, this.size, Buffer.from(this.pixels));
        console.log(`[tex] ${file}`);
    }
}

/** 通用金属面板：基准色 + 噪点 + 深缝 + 亮边 + 铆钉 */
function panel(c, base = C.SIDE, amount = 5) {
    c.fill(0, 0, 16, 16, base, amount);
    c.solid(0, 0, 16, 1, C.D3);
    c.solid(0, 15, 16, 16, C.D3);
    c.solid(0, 0, 1, 16, C.D3);
    c.solid(15, 0, 16, 16, C.D3);
    c.fill(1, 1, 15, 2, C.L1, 3);
    for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13]]) {
        c.set(x, y, C.L2);
    }
}

// ---------------------------------------------------------------- 侧面
{
    const c = new Canvas(16, 11);
    panel(c);
    c.solid(7, 2, 9, 14, C.D3);
    c.fill(2, 6, 7, 7, C.M1, 4);
    c.fill(9, 6, 15, 7, C.M1, 4);
    c.fill(2, 10, 7, 11, C.M1, 4);
    c.fill(9, 10, 15, 11, C.M1, 4);
    c.save('machine_side.png');

    const f = new Canvas(16, 12);
    panel(f);
    f.solid(7, 2, 9, 14, C.D3);
    f.fill(9, 6, 15, 7, C.M1, 5);
    f.hazard(10, 0, 4);
    f.hazard(11, 0, 4);
    f.save('factory_side.png');
}

// ---------------------------------------------------------------- 顶面
{
    const c = new Canvas(16, 21);
    panel(c, C.D3, 4);
    c.fill(2, 2, 14, 14, C.M1, 6);
    c.fill(3, 3, 13, 13, C.M2, 5);
    // 四角加强筋（参考 smelting_factory_top：角上四块更暗的矩形）
    for (const [x, y] of [[1, 1], [11, 1], [1, 7], [11, 7]]) {
        c.fill(x, y, x + 4, y + 3, C.L1, 4);
        c.solid(x, y, x + 4, y + 1, C.L2);
        c.solid(x, y + 3, x + 4, y + 4, C.D1);
    }
    // 中央接缝 + 凹槽
    c.solid(7, 2, 8, 14, C.D1);
    c.solid(6, 6, 10, 10, C.D3);
    c.solid(7, 7, 9, 9, C.D1);
    c.save('machine_top.png');

    const f = new Canvas(16, 22);
    panel(f, C.D3, 4);
    f.fill(2, 2, 14, 14, C.M1, 5);
    f.fill(3, 3, 13, 13, C.M1, 5);
    // 四角加强筋
    for (const [x, y] of [[1, 1], [11, 1], [1, 7], [11, 7]]) {
        f.fill(x, y, x + 4, y + 3, C.L1, 4);
        f.solid(x, y, x + 4, y + 1, C.L2);
        f.solid(x, y + 3, x + 4, y + 4, C.D1);
    }
    f.solid(7, 2, 8, 14, C.D1);
    f.fill(5, 5, 11, 11, C.M2, 5);
    f.solid(6, 6, 10, 10, C.D3);
    f.solid(7, 7, 9, 9, C.D1);
    f.clear(5, 15, 11, 16);   // 顶面第 15 行透光孔（LED 的 up 面）
    f.save('factory_top.png');
}

// ---------------------------------------------------------------- 底面
{
    const c = new Canvas(16, 31);
    panel(c, C.D3, 5);
    for (let x = 2; x < 14; x += 3) {
        c.solid(x, 2, x + 1, 14, C.D1);
    }
    c.solid(2, 7, 14, 9, C.D1);
    c.save('machine_bottom.png');
}

// ---------------------------------------------------------------- 背面（能量口）
{
    const c = new Canvas(16, 41);
    panel(c, C.M2, 5);
    c.fill(3, 3, 13, 13, C.D3, 5);
    c.fill(4, 4, 12, 12, C.M1, 6);
    c.fill(5, 5, 11, 11, C.L1, 5);
    c.solid(6, 6, 10, 10, C.D3);
    c.solid(7, 7, 9, 9, C.D1);
    for (const [x, y] of [[4, 4], [11, 4], [4, 11], [11, 11]]) {
        c.set(x, y, C.Y);
    }
    c.hazard(10);
    c.save('machine_back.png');
}

/** 单体机正面底：无警戒条、无 LED 孔；噪点比工厂轻（front 面「不做大改」） */
function chamberFront(c) {
    panel(c, C.M1, 4);
    c.fill(1, 1, 15, 10, C.M2, 4);
    c.fill(2, 2, 14, 9, C.L1, 4);
    c.fill(1, 12, 15, 15, C.D3, 4);
    c.fill(2, 12, 14, 13, C.M1, 3);
    c.solid(3, 14, 13, 15, C.D1);
}

{
    const c = new Canvas(16, 51);
    chamberFront(c);
    c.fill(3, 2, 13, 9, C.D3, 3);
    c.fill(4, 3, 12, 8, C.L2, 3);
    c.fill(5, 4, 11, 7, C.TEAL, 6);
    c.fill(6, 5, 8, 6, [0x7F, 0xE3, 0xE0], 4);
    c.fill(9, 6, 10, 8, C.D3, 3);
    c.save('machine_front_chamber.png');
}

{
    const c = new Canvas(16, 52);
    chamberFront(c);
    const ring = [[5, 2, 11, 3], [4, 3, 5, 9], [11, 3, 12, 9], [5, 8, 11, 9]];
    c.fill(3, 2, 13, 9, C.D3, 3);
    for (const [x1, y1, x2, y2] of ring) {
        c.fill(x1, y1, x2, y2, C.L2, 4);
    }
    c.fill(5, 3, 11, 6, C.D3, 3);
    c.fill(6, 5, 10, 6, C.PLASMA, 8);
    c.fill(7, 6, 9, 8, C.M1, 4);
    c.save('machine_front_tokamak.png');
}

{
    const c = new Canvas(16, 53);
    chamberFront(c);
    c.fill(3, 2, 13, 9, C.D3, 3);
    const spiral = [[4, 3, 9, 4], [8, 4, 10, 5], [8, 5, 12, 6], [6, 6, 10, 7], [5, 7, 7, 8], [5, 8, 11, 9]];
    for (const [x1, y1, x2, y2] of spiral) {
        c.fill(x1, y1, x2, y2, C.L2, 4);
    }
    c.fill(5, 4, 7, 5, C.STEL, 8);
    c.fill(10, 8, 12, 9, C.STEL, 8);
    c.save('machine_front_stellarator.png');
}

// ---------------------------------------------------------------- 工厂正面（端口 + 警戒条 + LED 孔）
{
    const c = new Canvas(16, 61);
    panel(c, C.M1, 5);
    c.fill(1, 1, 15, 10, C.L1, 5);
    c.fill(2, 2, 14, 9, C.M2, 5);
    c.fill(4, 3, 12, 9, C.M1, 5);
    c.fill(5, 4, 11, 8, C.D3, 5);
    c.fill(6, 5, 10, 7, C.M2, 4);
    c.hazard(10);
    c.hazard(11);
    c.fill(1, 12, 15, 15, C.D3, 5);
    c.fill(2, 12, 14, 13, C.M1, 4);
    c.clear(5, 0, 11, 1);   // 正面第 0 行透光孔（LED 的 north 面）
    c.save('factory_front.png');
}

console.log('完成');
