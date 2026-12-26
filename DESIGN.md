# Design System — Obsidian Graphite & Signal Emerald (`Reroute v1.0`)

## 1. Visual Direction
Minimal, tactile dark instrument interface built around deep obsidian-graphite surfaces, smoked carbon cards, and crisp signal-emerald accents. Zero bundled background videos, zero heavy blur soup, high legibility across all screen densities.

## 2. Atmosphere & Zero-Video GPU Backdrop (`CinematicVideoBgView.java`)
- **Graphite Mesh (default):** Android 13+ AGSL (`RuntimeShader`) subtle brushed-slate and signal-emerald ambient flow reacting gently to device tilt, with multi-layer Canvas gradient + 64×64 micro-grain fallback on API 30–32.
- **Carbon Glow:** Warm charcoal obsidian with understated seafoam and amber rim accents.
- **Slate Matte:** Zero-animation deep graphite surface (`#090B0E`), also activated automatically when Android Battery Saver is on.

## 3. Palette & Contrast
- **Canvas Base:** `#090B0E` (Obsidian Graphite)
- **Elevated Surfaces / Cards:** `#11161C` -> `#0C1015` with `#1EFFFFFF` dividers and `#3034D399` rim highlights
- **Primary Accent:** Signal Emerald `#10B981` / `#34D399` and Luminous Mint `#6EE7B7`
- **Primary Text:** `#F3F6F8` (>14:1 contrast on `#090B0E`), Secondary `#A8B7C2` (>8:1), Tertiary `#81919D` (>5:1)
- **Primary CTA:** Mint-Frost `#ECFDF5` with deep `#062019` ink

## 4. Typography (`AppTypography.java`)
- **Manrope** (`400 / 500 / 600 / 700`) for display headlines, card titles, body copy, and controls.
- **JetBrains Mono** (`500 / 600`, tabular numerals `tnum`) for wattage, voltage, current, latency, and diagnostics.

## 5. Adaptive Vector Icon
Minimalist geometric **reroute diversion arrow** (S-curve branching upward from a muted baseline node into a luminous `#34D399` + `#F3F6F8` chevron) over deep obsidian graphite, with full Android 13+ themed monochrome support.
