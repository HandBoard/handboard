# Design Language — "Recto"

The design system for this Android launcher. A calm, tablet-scale home built from
**proportion, material, and restraint** — not copied icons or layouts. Deep teal
surfaces with a single confident terracotta accent.

## Identity

Three ideas drive every surface:

1. **Spatial organization** — items hold stable positions; users build physical memory.
2. **Adaptive surfaces** — panels respond to wallpaper and system appearance over a consistent material.
3. **Intentional motion** — movement shows where things come from and go, and never gets in the way.

Base aesthetic: a deep **teal/graphite** material in dark, a clean near-white in light,
with one warm **terracotta** accent in both.

---

## Foundations (source of truth: `Design.kt`)

### Color — semantic tokens (§5.4)
Every token resolves for the active appearance (light / dark / system).

| Token | Dark | Light | Use |
|---|---|---|---|
| `BG` | `#0D191D` | `#FFFFFF` | App / settings background |
| `BG_ELEV` | `#13262C` | `#F2F6F6` | Sidebar / elevated surface |
| `CARD` | `#17343C` | `#FFFFFF` | Grouped card / field surface |
| `CARD_PRESSED` | `#21454F` | `#E6EEEF` | Pressed row |
| `SEPARATOR` | `#22FFFFFF` | `#14000000` | Hairline / surface border |
| `TEXT` | `#F0F5F5` | `#12191D` | Primary text |
| `TEXT_2` | `#A9BABE` | `#4A5960` | Secondary text |
| `TEXT_3` | `#7E9499` | `#8A979C` | Tertiary / hints |
| `ACCENT` | `#FFA38C` | `#A32410` | Accent — Recto terracotta |
| `ACCENT_DIM` | `#33FFA38C` | `#1AA32410` | Accent tint |
| `FOCUS` | = `ACCENT` | = `ACCENT` | Focus ring |
| `ERROR` | `#FF6B6B` | `#C0311A` | Destructive |
| `SUCCESS` | `#7FD6A1` | `#2E7D5B` | Success |
| `SCRIM` | `#F20D191D` | `#F2FFFFFF` | Full-screen overlay scrim |
| `PILL` | `#F217343C` | `#F217343C` | Snackbar / floating pill |

Home surfaces sit over the wallpaper and are appearance-independent:
`DOCK_FILL #59173C44`, `DOCK_STROKE #33B5CBD0`, `ON_WALLPAPER #FFFFFF` (with shadow).

### Type scale (sp) (§5.2)
| Role | Token | Size |
|---|---|---|
| Display | `T_LARGE_TITLE` | 32 |
| Title | `T_TITLE` | 24 |
| Section | `T_HEADLINE` | 18 |
| Body | `T_BODY` | 16 |
| Supporting | `T_SUB` | 14 |
| App label | `T_CAPTION` | 12 |

Letter-spacing: titles `-0.015`, bold labels `-0.006`. Section headers use `+0.08`.

### Spacing scale (dp) (§5.3)
`S1 4 · S2 8 · S3 12 · S4 16 · S5 24 · S6 32 · S7 48 · S8 64`

### Radius (dp)
`R_SM 14 · R_MD 20 · R_LG 28 · R_PILL 999`

### Motion (§6)
- Press feedback: scale to `0.90` over ~90ms, ease back over ~130ms (`addPressFeedback`,
  skipped when the system animator scale is 0 / reduce-motion).
- Small transitions 150–200ms; surface transitions 220–320ms.

### Materials
- **Opaque**: settings surfaces (`BG`, `CARD`).
- **Translucent**: home surfaces over wallpaper (dock `DOCK_FILL` + hairline `DOCK_STROKE`).
- **Scrim**: solid `SCRIM` behind the App Library and overlay sheets.

---

## Appearance (§7)
`Prefs.appearance` ∈ {system, light, dark}; default **dark**. `Design.applyConfig()` reads
the system night state, `Design.mode` selects the resolver. Activities apply the mode in
`onCreate`; `MainActivity` recreates when the effective light/dark state changes so every
baked view picks up the new palette. `SettingsActivity.applyBars()` matches status/nav bar
color and icon contrast to the mode.

## Notes
- No widgets: the home is a pure paged app grid + dock, by product decision.
- Dock is a bottom shelf in portrait, a side bar in landscape (`layout-land/`).
