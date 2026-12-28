#!/usr/bin/env python3
"""Generate the 31 integrated-machine processing-module item textures.

The two 16x16 body templates under tools/module_sources are reference upgrade
icons supplied for this project.  The generator clears their central green
symbol and draws a compact pixel Roman numeral for the processing stage.

Layout conventions (16x16):
  * top LED bars: x=5..10, y=1..2 (6x2)
  * central stage numeral: green #3AFE9A, 5px tall, visual centre around y=9
  * factory modules: dark body, top row = exact factory LED row,
    bottom row = that row darkened; name colour follows the factory tier
  * single-machine modules: dark body, default orange-yellow LED, stage numeral
  * stage-2 antiproton modules: white body; level 1 keeps the default orange
    LED, levels 2/3/4 use the three custom LED colours below; stage numeral II
  * EME four tiers + MEKE COSMIC/INFINITE: animated 16xN module textures with
    the same animation metadata as the factory LED strip

Note: EMExtras' own ABSOLUTE_OVERCLOCKED factory LED is a static 16x16 texture
at 1.2.2.  Per user request that tier is included in the six animated module
tiers; it gets a small 4-frame brightness pulse derived from its static row.

Run from the project root:
  python tools/make_integrated_module_textures.py
"""

from pathlib import Path
import json

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
TEMPLATE_DIR = ROOT / "tools" / "module_sources"
LED_DIR = ROOT / "src/main/resources/assets/mekanism_processing_line_extension/textures/block/led"
OUT_DIR = ROOT / "src/main/resources/assets/mekanism_processing_line_extension/textures/item/module"
PREVIEW_DIR = ROOT / "run/screenshots"

DARK_TEMPLATE = TEMPLATE_DIR / "template_dark.png"
WHITE_TEMPLATE = TEMPLATE_DIR / "template_white.png"

GREEN = (58, 254, 154, 255)
# MekanismExtras upgrade_creative: bright purple C with a 20% purple drop shadow.
ADMIN_PURPLE = (168, 50, 251, 255)
ADMIN_SHADOW_ALPHA = 0.20
CLEAR_FALLBACK = {
    "dark": (58, 58, 58, 255),
    "white": (208, 208, 208, 255),
}

# A compact 1px-stroke Roman font.  I is a 5px vertical line (not a single dot)
# and is only one pixel wide so VIII fits inside the 9px central panel.
GLYPHS = {
    "I": ["1", "1", "1", "1", "1"],
    "V": ["101", "101", "101", "101", "010"],
    "X": ["101", "101", "010", "101", "101"],
}
ROMAN = {
    1: "I", 2: "II", 3: "III", 4: "IV", 5: "V",
    6: "VI", 7: "VII", 8: "VIII", 9: "IX", 10: "X",
}

# 5x5 pixel "U" used by every universal module (substitutes the stage Roman numeral).
UNIVERSAL_U = [
    "10001",
    "10001",
    "10001",
    "10001",
    "01110",
]

# 8x8 symmetric pixel capital omega for the administrator protocol.  The glyph
# is 8px wide so a 4px top bar can be exactly centred with 2px on each side;
# the main glyph is centred on the same 7.5px axis as the 6px top LED, and its
# down-right shadow fills x=4..12 (the 9px inner panel).
OMEGA = [
    "  ####  ",
    " #    # ",
    "#      #",
    "#      #",
    "#      #",
    "#      #",
    "#      #",
    "##    ##",
]

TIERS = [
    # id, processes, family, LED source file, LED row inside each 16x16 frame
    ("basic", 3, "BASE", "mek", 0),
    ("advanced", 5, "BASE", "mek", 1),
    ("elite", 7, "BASE", "mek", 2),
    ("ultimate", 9, "BASE", "mek", 3),
    ("overclocked", 11, "EM", "em", 0),
    ("quantum", 13, "EM", "em", 1),
    ("dense", 15, "EM", "em", 2),
    ("multiversal", 17, "EM", "em", 3),
    ("creative", 19, "EM", "em", 4),
    ("absolute", 11, "MEKE", "mek_extras", 0),
    ("supreme", 13, "MEKE", "mek_extras", 1),
    ("cosmic", 15, "MEKE", "mek_extras_cosmic", 2),
    ("infinite", 17, "MEKE", "mek_extras_infinite", 3),
    ("absolute_overclocked", 12, "EME", "emextras", 0),
    ("supreme_quantum", 14, "EME", "emextras_supreme_quantum", 1),
    ("cosmic_dense", 16, "EME", "emextras_cosmic_dense", 2),
    ("infinite_multiversal", 18, "EME", "emextras_infinite_multiversal", 3),
]

# Exactly these six tiers should animate all of their factory-stage module icons.
ANIMATED_TIERS = {
    "absolute_overclocked",
    "supreme_quantum",
    "cosmic_dense",
    "infinite_multiversal",
    "cosmic",
    "infinite",
}
ABSOLUTE_OVERCLOCKED_PULSE = [1.00, 0.80, 0.60, 0.80]

FACTORY_STAGES = [
    # stage, type id, Chinese suffix, English suffix
    (1, "plasma_ionizing", "等离子化", "Plasma Ionizing"),
    (3, "cracking", "高能反应", "Cracking"),
    (4, "leaching", "浸出", "Leaching"),
    (5, "dissolving", "溶解", "Dissolving"),
    (6, "washing", "洗涤", "Washing"),
    (7, "crystallizing", "结晶", "Crystallizing"),
    (8, "injecting", "压射", "Injecting"),
    (9, "purifying", "提纯", "Purifying"),
    (10, "crushing", "粉碎", "Crushing"),
]

SINGLES = {
    1: "miniature_tokamak_module",
    3: "miniature_stellarator_module",
    4: "chemical_leaching_chamber_module",
    5: "chemical_dissolution_chamber_module",
    6: "chemical_washer_module",
    7: "chemical_crystallizer_module",
    8: "chemical_injection_chamber_module",
    9: "purification_chamber_module",
    10: "crusher_module",
}

STAGE2_IDS = {level: f"antiproton_synthesis_module_{level}" for level in range(1, 5)}

# The three custom stage-2 LED bases.  They are deliberately more blue / violet /
# rose than every existing factory LED row.
STAGE2_CUSTOM_LEDS = {
    2: (74, 158, 255),   # cobalt blue  -> 2级 / p4
    3: (155, 108, 255),  # blue-violet  -> 3级 / p16
    4: (255, 79, 139),   # rose         -> 4级 / p64
}

# Relative brightness of the supplied 16x16 icon's top 6x2 orange strip,
# normalised to its brightest pixel.  Keeps the custom LEDs in the same visual
# style (two bright columns per pair, darker lower row).
CUSTOM_PATTERN = [
    [0.98, 0.68, 0.99, 0.69, 1.00, 0.72],
    [0.81, 0.49, 0.78, 0.49, 0.86, 0.51],
]


def load(path):
    return Image.open(path).convert("RGBA")


def scale_pixel(pixel, factor):
    r, g, b, a = pixel
    return (max(0, min(255, round(r * factor))),
            max(0, min(255, round(g * factor))),
            max(0, min(255, round(b * factor))),
            a)


def clear_central_symbol(image, kind):
    """Remove the reference green glyph, preserving the surrounding panel."""
    panel = CLEAR_FALLBACK[kind]
    original = image.copy()
    green_mask = set()
    for y in range(5, 13):
        for x in range(4, 13):
            r, g, b, a = original.getpixel((x, y))
            if a > 0 and g > r + 8 and g > b + 8:
                green_mask.add((x, y))
    for (x, y) in green_mask:
        replacement = None
        for nx in list(range(x - 1, 3, -1)) + list(range(x + 1, 13)):
            if 4 <= nx <= 12 and (nx, y) not in green_mask:
                pixel = original.getpixel((nx, y))
                if pixel[3] > 0:
                    replacement = pixel
                    break
        image.putpixel((x, y), replacement or panel)


def draw_universal(image):
    """Centre the 5x5 universal glyph in the same inner panel as the stage numerals."""
    draw = ImageDraw.Draw(image)
    x0 = 4 + (9 - len(UNIVERSAL_U[0])) // 2
    y0 = 7
    for row, line in enumerate(UNIVERSAL_U):
        for col, on in enumerate(line):
            if on == "1":
                draw.point((x0 + col, y0 + row), fill=GREEN)


def draw_roman(image, stage):
    word = ROMAN[stage]
    glyphs = [GLYPHS[ch] for ch in word]
    width = sum(len(g[0]) for g in glyphs) + (len(glyphs) - 1)
    if width > 9:
        raise ValueError(f"Roman numeral {word} is too wide ({width}px) for the 9px panel")
    # Centre the whole numeral in the 9px inner panel (x=4..12, centre 8).
    x = 4 + (9 - width) // 2
    y0 = 7
    draw = ImageDraw.Draw(image)
    for glyph in glyphs:
        for row, line in enumerate(glyph):
            for col, on in enumerate(line):
                if on == "1":
                    draw.point((x + col, y0 + row), fill=GREEN)
        x += len(glyph[0]) + 1


def blend_pixel(image, x, y, color, alpha):
    """Blend a colour over an opaque body pixel; transparent pixels are untouched."""
    if not (0 <= x < image.width and 0 <= y < image.height):
        return
    r, g, b, a = image.getpixel((x, y))
    if a == 0:
        return
    image.putpixel((x, y), (
        round(r + (color[0] - r) * alpha),
        round(g + (color[1] - g) * alpha),
        round(b + (color[2] - b) * alpha),
        a,
    ))


def draw_omega(image):
    """Draw the purple Ω and its down-right drop shadow in the 9x8 inner panel."""
    x0 = 4 + (9 - len(OMEGA[0])) // 2
    y0 = 5
    # Shadow first, offset by one pixel; the main glyph is drawn on top.
    for row, line in enumerate(OMEGA):
        for col, on in enumerate(line):
            if on == "#":
                blend_pixel(image, x0 + col + 1, y0 + row + 1,
                            ADMIN_PURPLE, ADMIN_SHADOW_ALPHA)
    draw = ImageDraw.Draw(image)
    for row, line in enumerate(OMEGA):
        for col, on in enumerate(line):
            if on == "#":
                draw.point((x0 + col, y0 + row), fill=ADMIN_PURPLE)


def build_admin_base():
    # Same dark body as every other dark module; only the central glyph changes.
    base = load(DARK_TEMPLATE)
    clear_central_symbol(base, "dark")
    draw_omega(base)
    return base


def set_top_leds(image, strip):
    if len(strip) != 2 or any(len(row) != 6 for row in strip):
        raise ValueError("LED strip must be 6x2")
    for row in range(2):
        for col in range(6):
            image.putpixel((5 + col, 1 + row), strip[row][col])


def tier_source_frame_count(tier):
    _, _, _, source, _ = tier
    sheet = load(LED_DIR / f"{source}.png")
    if sheet.width != 16 or sheet.height % 16 != 0:
        raise ValueError(f"LED source {source}.png is not 16xN")
    return sheet.height // 16


def tier_led_strip_frame(tier, frame):
    _, _, _, source, row = tier
    sheet = load(LED_DIR / f"{source}.png")
    frame_count = sheet.height // 16
    if frame < 0 or frame >= frame_count:
        raise ValueError(f"LED source {source}.png has no frame {frame}")
    y = frame * 16 + row
    if y >= sheet.height:
        raise ValueError(f"{source}.png has no row {row} in frame {frame}")
    top = [sheet.getpixel((col, y)) for col in range(6)]
    bottom = [scale_pixel(pixel, 0.55) for pixel in top]
    return [top, bottom]


def tier_led_strip(tier):
    return tier_led_strip_frame(tier, 0)


def custom_led_strip(base):
    strip = []
    for factors in CUSTOM_PATTERN:
        row = []
        for factor in factors:
            row.append((round(base[0] * factor), round(base[1] * factor),
                        round(base[2] * factor), 255))
        strip.append(row)
    return strip


def absolute_overclocked_pulse_strips(tier):
    """Upstream ABSOLUTE_OVERCLOCKED factory LED is static; make a subtle pulse."""
    base = tier_led_strip(tier)
    strips = []
    for factor in ABSOLUTE_OVERCLOCKED_PULSE:
        top = [scale_pixel(pixel, factor) for pixel in base[0]]
        bottom = [scale_pixel(pixel, factor) for pixel in base[1]]
        strips.append([top, bottom])
    return strips


def animation_data(tier):
    """Return (frame strips, exact mcmeta text) for one of the six animated tiers."""
    tier_id = tier[0]
    if tier_id not in ANIMATED_TIERS:
        return None
    if tier_id == "absolute_overclocked":
        metadata = {
            "animation": {
                "frametime": 4,
                "interpolate": True,
                "frames": [0, 1, 2, 3],
            }
        }
        return absolute_overclocked_pulse_strips(tier), json.dumps(metadata, indent=2) + "\n"

    _, _, _, source, _ = tier
    mcmeta_path = LED_DIR / f"{source}.png.mcmeta"
    if not mcmeta_path.exists():
        raise ValueError(f"Animated LED source {source}.png has no mcmeta")
    frame_count = tier_source_frame_count(tier)
    strips = [tier_led_strip_frame(tier, frame) for frame in range(frame_count)]
    return strips, mcmeta_path.read_text(encoding="utf-8")


def module_specs():
    """Return (module id, stage, kind, tier tuple or None, antiproton level or None).

    Final 2026-12-28 layout (31 items): 1 universal single, 17 tiered universal,
    9 prototype (former single-machine) modules, and 4 antiproton-synthesis modules.
    Universal modules use stage 0 because they are not bound to a single stage.
    """
    specs = [("universal_single_module", 0, "universal", None, None)]
    for tier in TIERS:
        specs.append((f"{tier[0]}_universal_module", 0, "universal", tier, None))
    for stage, _, _, _ in FACTORY_STAGES:
        specs.append((SINGLES[stage], stage, "single", None, None))
    for level in range(1, 5):
        specs.append((STAGE2_IDS[level], 2, "antiproton", None, level))
    return specs


def build_base(stage, kind):
    if kind == "antiproton":
        template = load(WHITE_TEMPLATE)
        clear_central_symbol(template, "white")
    else:
        template = load(DARK_TEMPLATE)
        clear_central_symbol(template, "dark")
    if kind == "universal":
        draw_universal(template)
    else:
        draw_roman(template, stage)
    return template


def build_texture(stage, kind, tier, antiproton_level):
    """Return (frames, mcmeta text or None). Each frame is 16x16."""
    base = build_base(stage, kind)

    if kind == "universal" and tier is not None:
        animation = animation_data(tier)
        if animation is not None:
            strips, metadata = animation
            frames = []
            for strip in strips:
                frame = base.copy()
                set_top_leds(frame, strip)
                frames.append(frame)
            return frames, metadata
        frame = base.copy()
        set_top_leds(frame, tier_led_strip(tier))
        return [frame], None

    if kind == "antiproton" and antiproton_level in STAGE2_CUSTOM_LEDS:
        frame = base.copy()
        set_top_leds(frame, custom_led_strip(STAGE2_CUSTOM_LEDS[antiproton_level]))
        return [frame], None

    # Prototype modules, the universal single module, and the first antiproton level
    # keep the template's orange LED.
    return [base], None


def make_preview(all_modules, output_path):
    """A 18x10 contact sheet (3x nearest-neighbour) using the first frame."""
    scale = 3
    cell = 16 * scale
    cols = 8
    rows = 4
    sheet = Image.new("RGBA", (cols * cell, rows * cell), (24, 24, 24, 255))
    for index, (_, image) in enumerate(all_modules):
        row = index // cols
        col = index % cols
        if row >= rows:
            break
        first_frame = image.crop((0, 0, 16, 16))
        scaled = first_frame.resize((cell, cell), Image.Resampling.NEAREST)
        sheet.paste(scaled, (col * cell, row * cell), scaled)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(output_path)
    return output_path


def make_animation_preview(by_id, output_path):
    """Show all frames of one washing module for each of the six animated tiers."""
    ids = [
        "absolute_overclocked_universal_module",
        "supreme_quantum_universal_module",
        "cosmic_dense_universal_module",
        "infinite_multiversal_universal_module",
        "cosmic_universal_module",
        "infinite_universal_module",
    ]
    scale = 3
    cell = 16 * scale
    max_frames = 8
    label_width = 300
    sheet = Image.new("RGBA", (max_frames * cell + label_width, len(ids) * cell),
                      (24, 24, 24, 255))
    draw = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.load_default()
    except Exception:
        font = None
    for row, module_id in enumerate(ids):
        image = by_id[module_id]
        frame_count = image.height // 16
        for frame in range(min(frame_count, max_frames)):
            crop = image.crop((0, frame * 16, 16, (frame + 1) * 16))
            scaled = crop.resize((cell, cell), Image.Resampling.NEAREST)
            sheet.paste(scaled, (frame * cell, row * cell), scaled)
        if font is not None:
            draw.text((max_frames * cell + 8, row * cell + 18), module_id,
                      fill=(230, 230, 230, 255), font=font)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(output_path)
    return output_path


def main():
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    # Remove stale animation metadata before regenerating.
    for stale in OUT_DIR.glob("*.png.mcmeta"):
        stale.unlink()

    built = []
    by_id = {}
    animated = 0
    for module_id, stage, kind, tier, antiproton_level in module_specs():
        frames, metadata = build_texture(stage, kind, tier, antiproton_level)
        if len(frames) == 1:
            image = frames[0]
        else:
            image = Image.new("RGBA", (16, 16 * len(frames)), (0, 0, 0, 0))
            for index, frame in enumerate(frames):
                image.paste(frame, (0, index * 16))
        output = OUT_DIR / f"{module_id}.png"
        image.save(output)
        if metadata:
            output.with_name(output.name + ".mcmeta").write_text(metadata, encoding="utf-8")
            animated += 1
        built.append((module_id, image))
        by_id[module_id] = image

    # Final 2026-12-28 layout: 1 universal single + 17 tiered universal + 9 prototypes + 4 antiproton.
    if len(built) != 31:
        raise ValueError(f"Expected 31 module textures, got {len(built)}")
    if animated != 6:
        raise ValueError(f"Expected 6 animated universal textures, got {animated}")
    ids = [module_id for module_id, _ in built]
    if len(set(ids)) != len(ids):
        raise ValueError("Duplicate module texture ids")

    # Remove the deleted factory-stage textures and any other stale module assets.
    expected_files = {f"{module_id}.png" for module_id in ids}
    expected_files |= {f"{module_id}.png.mcmeta" for module_id in ids
                       if (OUT_DIR / f"{module_id}.png.mcmeta").exists()}
    for stale in list(OUT_DIR.glob("*.png")) + list(OUT_DIR.glob("*.png.mcmeta")):
        if stale.name not in expected_files:
            stale.unlink()

    preview = make_preview(built, PREVIEW_DIR / "integrated-modules-atlas.png")
    animation_preview = make_animation_preview(by_id,
                                               PREVIEW_DIR / "integrated-module-animation-frames.png")
    print(f"generated {len(built)} textures ({animated} animated) in {OUT_DIR}")
    print(f"preview {preview}")
    print(f"animation preview {animation_preview}")


if __name__ == "__main__":
    main()
