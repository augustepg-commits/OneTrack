---
name: "OneStock Studio"
description: "A clean, technical Google AI Studio-inspired light-mode design system for OneStock enterprise inventory management."
---

## Overview

OneStock Studio brings the clarity, speed, and developer-grade precision of Google AI Studio to enterprise inventory management. The interface pairs crisp white workspaces and subtle tonal panels with geometric sans-serif typography and monospaced SKU telemetry, helping operations teams scan, filter, and adjust stock without visual clutter.

The visual direction is **Corporate / Modern** with a **Minimalism** bias: high-contrast light surfaces, hairline borders instead of heavy drop shadows, and restrained Google Blue (`#1A73E8` / `#005BBF`) reserved strictly for primary actions and active workspace states.

## Colors

The palette is anchored on Google Blue (`#1A73E8`) with full tonal separation across light and dark modes, keeping light mode (`#FFFFFF` / `#F9F9FF`) as the primary workspace polarity to match the OneStock light-mode brand identity.

- **Primary:** Used for primary action buttons (`Registrar entrada`, `Nuevo artículo`), active navigation pills, and focus rings.
- **Surfaces:** Layered neutral containers (`surface-container-lowest` `#FFFFFF` for the main table/canvas, `surface-container-low` `#F2F3FD` for the left navigation rail and right inspector panel).
- **Status:** Semantic colors (`success`, `warning`, `error`) are used strictly for stock availability badges and threshold alerts—never decoratively.

```yaml
colors:
  success: "#137333"
  on-success: "#FFFFFF"
  success-container: "#E6F4EA"
  on-success-container: "#0D652D"
  warning: "#B06000"
  on-warning: "#FFFFFF"
  warning-container: "#FEF7E0"
  on-warning-container: "#8D4D00"
  light:
    primary: "#005BBF"
    on-primary: "#FFFFFF"
    primary-container: "#1A73E8"
    on-primary-container: "#FFFFFF"
    secondary: "#475E8C"
    on-secondary: "#FFFFFF"
    secondary-container: "#D8E2FF"
    on-secondary-container: "#15305B"
    tertiary: "#9E4300"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#FFDBCB"
    on-tertiary-container: "#341100"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#93000A"
    background: "#F9F9FF"
    on-background: "#191C23"
    surface: "#F9F9FF"
    surface-dim: "#D8D9E3"
    surface-bright: "#FFFFFF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F2F3FD"
    surface-container: "#ECEDF7"
    surface-container-high: "#E6E8F2"
    surface-container-highest: "#E0E2EC"
    on-surface: "#191C23"
    surface-variant: "#DEE2F2"
    on-surface-variant: "#414754"
    outline: "#727785"
    outline-variant: "#C1C6D6"
    inverse-surface: "#2D3038"
    inverse-on-surface: "#EFF0FA"
    inverse-primary: "#ADC7FF"
  dark:
    primary: "#ADC7FF"
    on-primary: "#002E68"
    primary-container: "#1A73E8"
    on-primary-container: "#FFFFFF"
    secondary: "#AFC7FB"
    on-secondary: "#15305B"
    secondary-container: "#2E4673"
    on-secondary-container: "#D8E2FF"
    tertiary: "#FFB691"
    on-tertiary: "#552100"
    tertiary-container: "#783100"
    on-tertiary-container: "#FFDBCB"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#10131A"
    on-background: "#E0E2EC"
    surface: "#10131A"
    surface-dim: "#10131A"
    surface-bright: "#363941"
    surface-container-lowest: "#0B0E15"
    surface-container-low: "#191C23"
    surface-container: "#1D2027"
    surface-container-high: "#272A31"
    surface-container-highest: "#32353C"
    on-surface: "#E0E2EC"
    surface-variant: "#414754"
    on-surface-variant: "#C1C6D6"
    outline: "#8B909F"
    outline-variant: "#414754"
    inverse-surface: "#E0E2EC"
    inverse-on-surface: "#2D3038"
    inverse-primary: "#005BC0"
```

## Typography

OneStock Studio uses **Alata** for geometric, approachable section headings, **Instrument Sans** for crisp UI labels and dense inventory tables, and **Spline Sans Mono** for SKUs, barcodes, warehouse bin codes, and numeric telemetry. All numeric figures in tables and KPIs use `tabular-nums` for vertical alignment.

```yaml
typography:
  display-lg:
    fontFamily: "Alata"
    fontSize: 36px
    fontWeight: 400
    lineHeight: 44px
    letterSpacing: -0.5px
  display-lg-mobile:
    fontFamily: "Alata"
    fontSize: 28px
    fontWeight: 400
    lineHeight: 34px
    letterSpacing: -0.25px
  headline-lg:
    fontFamily: "Alata"
    fontSize: 24px
    fontWeight: 400
    lineHeight: 32px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Alata"
    fontSize: 20px
    fontWeight: 400
    lineHeight: 28px
    letterSpacing: 0px
  title-lg:
    fontFamily: "Instrument Sans"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 26px
    letterSpacing: 0px
  title-md:
    fontFamily: "Instrument Sans"
    fontSize: 15px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  body-md:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  body-sm:
    fontFamily: "Instrument Sans"
    fontSize: 12px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0.1px
  label-lg:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Instrument Sans"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.2px
  label-sm:
    fontFamily: "Instrument Sans"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 14px
    letterSpacing: 0.3px
  mono-md:
    fontFamily: "Spline Sans Mono"
    fontSize: 13px
    fontWeight: 500
    lineHeight: 18px
    letterSpacing: 0px
  mono-sm:
    fontFamily: "Spline Sans Mono"
    fontSize: 11px
    fontWeight: 400
    lineHeight: 16px
    letterSpacing: 0px
```

## Layout & Spacing

The desktop workspace mirrors Google AI Studio's three-zone studio shell: a compact `240px` left navigation rail, a fluid central workspace (`surface-container-lowest` `#FFFFFF` with `1px` `outline-variant` framing) for the inventory command bar, KPI strip, and stock table, and a `320px` right-hand **Inspector / Run Settings** panel for quick item adjustments, AI stock insights, and warehouse thresholds. Below `1024px`, the sidebars collapse into drawers and multi-column KPI rows stack cleanly.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 32px
  page-margin: 20px
```

## Elevation & Depth

OneStock Studio relies on **tonal layers** and **low-contrast hairline outlines** (`1px solid outline-variant`) rather than drop shadows. The main workspace sits on `surface-container-lowest` (`#FFFFFF`) framed against `surface` (`#F9F9FF`) and `surface-container-low` (`#F2F3FD`) side panels. Backdrop blur and glassmorphism are avoided so tables and dense SKU codes remain razor-sharp.

## Shapes

The shape language pairs crisp technical cards (`12px`) with Google-style pill buttons and status chips (`9999px`) and compact `8px` inputs and table action controls.

```yaml
rounded:
  xs: 4px
  sm: 8px
  DEFAULT: 12px
  md: 12px
  lg: 16px
  xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Interactions are immediate and mechanical, matching a high-frequency operational tool. Hover and selection transitions settle in `100ms`, while drawers and detail panels enter smoothly over `200ms` with deceleration. Nothing loops or animates purely for decoration, and `prefers-reduced-motion` is respected.

```yaml
motion:
  state-change:
    duration: 100ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 200ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone of voice:** Direct, operational, and clear in Spanish (`Stock disponible`, `Stock bajo`, `Sin existencias`). Avoid marketing buzzwords.
- **Capitalisation:** Sentence case across all headings, navigation items, buttons, and table headers (`Registrar entrada`, `Código SKU`).
- **Button and action labels:** Verb + object (`Registrar movimiento`, `Exportar CSV`, `Ajustar stock`), never generic `OK` or `Enviar`.
- **Numbers and units:** Use `tabular-nums` and consistent Spanish formatting (`1,240 uds`, `SKU-4821`, `Hace 12 min`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Badge** → `@components/badge.html` — `badge-numeric`, `badge-dot`
- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`
- **Table** → `@components/table.html` — `table-standard`, `table-interactive`, `table-selectable`
