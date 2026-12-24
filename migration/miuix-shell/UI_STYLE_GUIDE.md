# PiliPlus Miuix UI Guide

This is the shared visual and layout guide for the native migration shell.

## Reference

The visual direction is informed by the Miuix implementation in SukiSU-Nova:

- Home layout: https://github.com/SukiSU-Nova/SukiSU-Nova/blob/main/manager/app/src/main/java/com/sukisu/nova/ui/screen/home/HomeMiuix.kt
- Miuix bottom navigation: https://github.com/SukiSU-Nova/SukiSU-Nova/blob/main/manager/app/src/main/java/com/sukisu/nova/ui/component/bottombar/BottomBarMiuix.kt
- Miuix app cards: https://github.com/SukiSU-Nova/SukiSU-Nova/blob/main/manager/app/src/main/java/com/sukisu/nova/ui/component/miuix/AppCard.kt

This project uses its own PiliPlus components and the public Miuix APIs; it does not copy SukiSU-Nova business UI or implementation source.

## Design rules

- Use a Miuix system/Monet palette. Avoid hard-coded brand colors unless a feature needs a semantic status color.
- Use 12 dp horizontal page gutters and a 12 dp vertical rhythm between major sections.
- Prefer one prominent hero/status card followed by compact grouped cards.
- Default card content padding is 16 dp; hero content uses 20 dp.
- Use subtle surface-container changes to establish grouping instead of heavy borders.
- Use Miuix GlassTopAppBar with the page LayerBackdrop and progressive blur for the top chrome.
- Use Miuix GlassNavigationBar as a floating glass capsule. Keep `defaultWindowInsetsPadding = true`: Miuix owns the bottom floating gap and navigation-bar safe area, as well as its animated sliding selection indicator.
- Miuix Glass components provide runtime glass rendering and a surface-container fallback on devices where the runtime shader is unavailable.
- Bottom navigation has four destinations: Home, Dynamic, Following, and Profile.
- Keep UI, domain, and data concerns separate. Screens must not own network or persistence code.

## Shared components

- PiliPlusCard: common card radius, padding, and Miuix color defaults.
- PiliPlusSectionTitle: section heading and optional supporting text.
- PiliPlusInfoRow: a compact icon/title/summary row for grouped card content.
- PiliPlusUiTokens: shared page, card, hero, and dock spacing values.

## Migration convention

When adding a screen, first compose its structure from the shared components. Add feature-specific styling only when the Miuix system tokens cannot express the required state. Keep placeholder copy explicit until the relevant business feature is actually migrated.
