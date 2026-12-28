#!/usr/bin/env python3
"""Regenerate the Void Gauge Dropper texture from Mekanism's gauge_dropper.png.

The stock Mekanism texture is extracted from the Mekanism jar, its RGB channels are
inverted (alpha is preserved), and the result is written to the addon's item texture.
This keeps the icon visually identical in shape to Mekanism's gauge dropper but with
the black/white values reversed.

Usage:
    python tools/make_void_gauge_dropper_texture.py [path/to/Mekanism-1.21.1-*.jar]
"""

from __future__ import annotations

import io
import sys
import zipfile
from pathlib import Path

from PIL import Image, ImageOps

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "src/main/resources/assets/mekanism_processing_line_extension/textures/item/void_gauge_dropper.png"
STOCK_PATH = "assets/mekanism/textures/item/gauge_dropper.png"


def find_jar() -> Path:
    if len(sys.argv) > 1:
        jar = Path(sys.argv[1])
        if not jar.is_file():
            raise SystemExit(f"Mekanism jar not found: {jar}")
        return jar
    candidates = []
    for mods_dir in (
        Path(r"E:\安慕希\.minecraft\versions\WSQbeta\mods"),
        Path(r"E:\安慕希\.minecraft\versions\1.21.1-NeoForge_21.1.268\mods"),
    ):
        if mods_dir.is_dir():
            candidates.extend(mods_dir.glob("*Mekanism-1.21.1*.jar"))
    if not candidates:
        raise SystemExit("Pass the Mekanism jar path as the first argument.")
    return candidates[0]


def main() -> None:
    jar = find_jar()
    with zipfile.ZipFile(jar) as zf:
        stock = zf.read(STOCK_PATH)
    image = Image.open(io.BytesIO(stock)).convert("RGBA")
    red, green, blue, alpha = image.split()
    inverted = ImageOps.invert(Image.merge("RGB", (red, green, blue)))
    result = Image.merge("RGBA", (*inverted.split(), alpha))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    result.save(OUT)
    print(f"wrote {OUT} from {jar.name} ({result.width}x{result.height})")


if __name__ == "__main__":
    main()
