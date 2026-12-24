"""Generate dense_<ore>_dust block textures from tools/dense_dust_template.png.

Each texture is the grayscale template multiplied channel-by-channel by the
corresponding OreKind.tint() color. Run from any directory:

    python tools/make_dense_dust_textures.py
"""

from pathlib import Path
import re

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "src/main/java/com/mppl/content/OreKind.java"
TEMPLATE = ROOT / "tools/dense_dust_template.png"
OUT_DIR = ROOT / "src/main/resources/assets/mekanism_processing_line_extension/textures/block"


def main() -> None:
    template = Image.open(TEMPLATE).convert("RGB")
    entries = re.findall(r'^\s*[A-Z0-9_]+\("([a-z0-9_]+)",\s*0x([0-9A-Fa-f]{6})',
                         SOURCE.read_text(encoding="utf-8"), re.M)
    if len(entries) != 56:
        raise SystemExit(f"expected 56 ore entries, got {len(entries)}")
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    for ore_id, hex_tint in entries:
        tint = tuple(int(hex_tint[i:i + 2], 16) for i in (0, 2, 4))
        out = Image.new("RGB", template.size)
        for y in range(template.height):
            for x in range(template.width):
                r, g, b = template.getpixel((x, y))
                out.putpixel((x, y), (tint[0] * r // 255, tint[1] * g // 255, tint[2] * b // 255))
        out.save(OUT_DIR / f"dense_{ore_id}_dust.png")
    print(f"generated {len(entries)} dense dust block textures")


if __name__ == "__main__":
    main()
