#!/usr/bin/env python3
"""Recolor the tungsten series and build the cobalt series.

Tungsten becomes dark purple-brown, tungstensteel becomes silver-gray, and
cobalt is generated from the same source art with a deep-blue palette.  The
original pink tungsten intermediate textures are kept in tools/series_sources
so this script remains deterministic when rerun.
"""
from __future__ import annotations

import io
import shutil
import zipfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/mekanism_processing_line_extension"
TEXTURES = ASSETS / "textures"
BLOCK = TEXTURES / "block"
ITEM = TEXTURES / "item"
SOURCES = ROOT / "tools/series_sources"
MEKANISM = ROOT / "libs/Mekanism-1.21.1-10.7.19.85.jar"
MEKANISM_EXTRAS = ROOT / "libs/mekanism_extras.jar"

TUNGSTEN_RAMP = [
    (28, 17, 25), (43, 27, 36), (60, 38, 49), (80, 50, 64),
    (104, 65, 82), (132, 86, 104), (162, 108, 126), (198, 140, 158),
    (236, 210, 218),
]
TUNGSTEN_STEEL_RAMP = [
    (52, 53, 56), (70, 72, 76), (90, 92, 97), (112, 114, 120),
    (136, 138, 144), (162, 164, 170), (190, 192, 198), (218, 219, 223),
    (245, 245, 248),
]
COBALT_RAMP = [
    (10, 16, 32), (16, 26, 48), (22, 37, 66), (30, 50, 86),
    (40, 66, 110), (54, 85, 138), (76, 108, 168), (112, 144, 200),
    (208, 224, 244),
]

# Intermediate item textures are recolored from their original tungsten art.
INTERMEDIATE = {
    "pellet": ("tungsten_pellet", "cobalt_pellet"),
    "fragment": ("tungsten_fragment", "cobalt_fragment"),
    "dirty_crystal": ("dirty_tungsten_crystal", "dirty_cobalt_crystal"),
    "crystal": ("crystal_tungsten", "crystal_cobalt"),
    "clump": ("clump_tungsten", "clump_cobalt"),
    "shard": ("shard_tungsten", "shard_cobalt"),
    "dirty_dust": ("dirty_dust_tungsten", "dirty_dust_cobalt"),
    "dust": ("dust_tungsten", "dust_cobalt"),
}


def jar_image(jar: Path, name: str) -> Image.Image:
    with zipfile.ZipFile(jar) as archive:
        data = archive.read(name)
    return Image.open(io.BytesIO(data)).convert("RGBA")


def luminance(pixel: tuple[int, int, int, int]) -> float:
    r, g, b, _ = pixel
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def recolor(src: Image.Image, ramp: list[tuple[int, int, int]], mask=None) -> Image.Image:
    """Quantize source luminance into a target ramp while keeping alpha."""
    out = Image.new("RGBA", src.size, (0, 0, 0, 0))
    source = src.load()
    target = out.load()
    last = len(ramp) - 1
    for y in range(src.height):
        for x in range(src.width):
            r, g, b, a = source[x, y]
            if a == 0:
                continue
            if mask is not None and not mask(r, g, b):
                target[x, y] = (r, g, b, a)
                continue
            index = round(luminance((r, g, b, a)) / 255.0 * last)
            index = max(0, min(last, index))
            target[x, y] = (*ramp[index], a)
    return out


def save(relative: str, image: Image.Image) -> None:
    path = ASSETS / relative
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)
    print(f"[tex] {path.relative_to(ROOT)}")


def base_series(ore: str, ramp: list[tuple[int, int, int]], include_ore: bool = True) -> None:
    """Generate the common cubic blocks and base items from Mekanism templates."""
    save(f"textures/item/raw_{ore}.png",
         recolor(jar_image(MEKANISM, "assets/mekanism/textures/item/raw_osmium.png"), ramp))
    save(f"textures/item/{ore}_ingot.png",
         recolor(jar_image(MEKANISM, "assets/mekanism/textures/item/ingot_osmium.png"), ramp))
    save(f"textures/item/enriched_{ore}.png",
         recolor(jar_image(MEKANISM_EXTRAS, "assets/mekanism_extras/textures/item/enriched_osmium.png"),
                 ramp))
    save(f"textures/block/raw_{ore}_block.png",
         recolor(jar_image(MEKANISM, "assets/mekanism/textures/block/block_raw_osmium.png"), ramp))
    save(f"textures/block/{ore}_block.png",
         recolor(jar_image(MEKANISM, "assets/mekanism/textures/block/block_osmium.png"), ramp))
    if include_ore:
        ore_mask = lambda r, g, b: max(r, g, b) - min(r, g, b) > 12
        save(f"textures/block/{ore}_ore.png",
             recolor(jar_image(MEKANISM, "assets/mekanism/textures/block/osmium_ore.png"),
                     ramp, ore_mask))
        save(f"textures/block/deepslate_{ore}_ore.png",
             recolor(jar_image(MEKANISM, "assets/mekanism/textures/block/deepslate_osmium_ore.png"),
                     ramp, ore_mask))


def apply_dirty_dust_gray_base(image: Image.Image) -> Image.Image:
    """Restore the gray dust base shared by Mekanism's dirty dust textures.

    The original tungsten intermediate source was a recolored pink texture and
    lacked this layer.  All other dirty dusts carry the same 47 gray pixels
    (including the four bright highlights on the lower sides), so overlay the
    base from Mekanism's osmium dirty dust while keeping the metal-colored dust
    pixels.
    """
    reference = jar_image(MEKANISM, "assets/mekanism/textures/item/dirty_dust_osmium.png")
    out = image.copy()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = reference.getpixel((x, y))
            if a > 0 and r == g == b:
                out.putpixel((x, y), (r, g, b, a))
    return out


def generate_intermediate_outputs(ramp: list[tuple[int, int, int]], tungsten: bool) -> None:
    """Recolor the saved source art for both metal series."""
    for file_suffix, names in INTERMEDIATE.items():
        source_name, cobalt_name = names
        src = Image.open(SOURCES / f"{source_name}.png").convert("RGBA")
        out_name = source_name if tungsten else cobalt_name
        out = recolor(src, ramp)
        if file_suffix == "dirty_dust":
            out = apply_dirty_dust_gray_base(out)
        save(f"textures/item/intermediate/{file_suffix}/{out_name}.png", out)


def main() -> None:
    # Base items and blocks.
    base_series("tungsten", TUNGSTEN_RAMP)
    base_series("cobalt", COBALT_RAMP)
    save("textures/item/tungstensteel_dust.png",
         recolor(jar_image(MEKANISM, "assets/mekanism/textures/item/dust_steel.png"), TUNGSTEN_STEEL_RAMP))
    save("textures/item/tungstensteel_ingot.png",
         recolor(jar_image(MEKANISM, "assets/mekanism/textures/item/ingot_steel.png"), TUNGSTEN_STEEL_RAMP))
    save("textures/block/tungstensteel_block.png",
         recolor(jar_image(MEKANISM, "assets/mekanism/textures/block/block_osmium.png"),
                 TUNGSTEN_STEEL_RAMP))
    save("textures/block/tungstensteel_casing.png",
         recolor(jar_image(MEKANISM, "assets/mekanism/textures/block/steel_casing.png"),
                 TUNGSTEN_STEEL_RAMP))

    # Intermediate item textures: tungsten and cobalt from the saved pink sources.
    generate_intermediate_outputs(TUNGSTEN_RAMP, tungsten=True)
    generate_intermediate_outputs(COBALT_RAMP, tungsten=False)
    fragment_dir = ITEM / "intermediate" / "fragment"
    fragment_dir.mkdir(parents=True, exist_ok=True)
    for name in ("tungsten_fragment", "cobalt_fragment"):
        shutil.copyfile(SOURCES / "tungsten_fragment.png.mcmeta",
                        fragment_dir / f"{name}.png.mcmeta")
        print(f"[tex] {fragment_dir / (name + '.png.mcmeta')}")


if __name__ == "__main__":
    main()
