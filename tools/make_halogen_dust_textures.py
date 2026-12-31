#!/usr/bin/env python3
"""Generate placeholder textures for the halogen-containing ore dusts.

The textures are based on each ore's dirty dust texture.  Mekanism's dirty
dusts share a 47-pixel gray base layer; this script replaces gray pixels with
white (the temporary "halogen remaining" placeholder) and guarantees the same
47-position white layer even when an external source texture has a different
gray-pixel count.  Existing local dirty dust textures are used first; the
missing source textures are in tools/halogen_dust_sources.

Run from the repository root:
    python tools/make_halogen_dust_textures.py
"""
from __future__ import annotations

import re
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
MODID = "mekanism_processing_line_extension"
ASSETS = ROOT / "src/main/resources/assets" / MODID
TEXTURES = ASSETS / "textures/item"
DIRTY_DUST_DIR = TEXTURES / "intermediate" / "dirty_dust"
HALOGEN_DIR = TEXTURES / "intermediate" / "halogen_dust"
SOURCES = ROOT / "tools/halogen_dust_sources"
MEKANISM = ROOT / "libs/Mekanism-1.21.1-10.7.19.85.jar"


def jar_image(jar: Path, name: str) -> Image.Image:
    with zipfile.ZipFile(jar) as archive:
        data = archive.read(name)
    import io
    return Image.open(io.BytesIO(data)).convert("RGBA")


def main() -> None:
    reference = jar_image(MEKANISM, "assets/mekanism/textures/item/dirty_dust_osmium.png")
    gray_mask = {
        (x, y)
        for y in range(16)
        for x in range(16)
        if reference.getpixel((x, y))[3] > 0
        and reference.getpixel((x, y))[0] == reference.getpixel((x, y))[1] == reference.getpixel((x, y))[2]
    }
    if len(gray_mask) != 47:
        raise SystemExit(f"expected 47 gray base pixels, got {len(gray_mask)}")

    ore_source = (ROOT / "src/main/java/com/mppl/content/OreKind.java").read_text(encoding="utf-8")
    ids = re.findall(r'^\s*[A-Z0-9_]+\("([a-z0-9_]+)",\s*0x[0-9A-Fa-f]{6}', ore_source, re.M)
    if len(ids) != 56:
        raise SystemExit(f"expected 56 ores, got {len(ids)}")

    DIRTY_DUST_DIR.mkdir(parents=True, exist_ok=True)
    HALOGEN_DIR.mkdir(parents=True, exist_ok=True)
    for ore in ids:
        local = DIRTY_DUST_DIR / f"dirty_dust_{ore}.png"
        source = local if local.exists() else SOURCES / f"{ore}.png"
        if not source.exists():
            raise SystemExit(f"missing dirty dust source for {ore}: {source}")
        image = Image.open(source).convert("RGBA")
        if image.size != (16, 16):
            raise SystemExit(f"unexpected texture size for {ore}: {image.size}")
        pixels = image.load()
        gray_before = sum(
            1
            for y in range(16)
            for x in range(16)
            if pixels[x, y][3] > 0
            and pixels[x, y][0] == pixels[x, y][1] == pixels[x, y][2]
        )
        # Replace the shared 47-pixel gray dust layer with white.  External
        # source textures may have extra gray shading; only this shared layer
        # is the placeholder layer being replaced.
        for x, y in gray_mask:
            r, g, b, a = pixels[x, y]
            pixels[x, y] = (255, 255, 255, a if a > 0 else 255)
        white_after = sum(
            1
            for y in range(16)
            for x in range(16)
            if pixels[x, y][3] > 0 and pixels[x, y][:3] == (255, 255, 255)
        )
        out_path = HALOGEN_DIR / f"halogen_remaining_{ore}_dust.png"
        image.save(out_path)
        print(f"[tex] {out_path.relative_to(ROOT)} gray_before={gray_before} white_after={white_after}")


if __name__ == "__main__":
    main()
