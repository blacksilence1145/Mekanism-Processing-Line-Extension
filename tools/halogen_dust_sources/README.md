# Halogen dust placeholder sources

These 17 PNGs are the dirty-dust source textures for ores that do not ship a
local `dirty_dust_<ore>.png` in this repository. They are used only by
`tools/make_halogen_dust_textures.py` to generate placeholder
`halogen_remaining_<ore>_dust` item textures. The generated textures replace
the shared 47-pixel gray dust layer with white.

| Ores | Source |
|---|---|
| iron, gold, copper, tin, lead, osmium, uranium | Mekanism 10.7.19.85 (`dirty_dust_<ore>.png`) |
| allthemodium, vibranium, unobtainium | AllTheModium 3.2.1 (`dirty_<ore>_dust.png`) |
| naquadah | Mekanism Extras 1.4.1 (`dirty_dust_naquadah.png`) |
| aluminum, iridium, nickel, platinum, silver, zinc | AllTheOres 3.2.0 (`dirty_<ore>_dust.png`) |

The other 39 ores use the local `dirty_dust_<ore>.png` textures in
`src/main/resources/assets/mekanism_processing_line_extension/textures/item`.
