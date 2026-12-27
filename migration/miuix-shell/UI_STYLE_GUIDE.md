# PiliPlus Native UI Style Guide

Two explicit visual targets are maintained by the persistent page-style switch.

## miuix — Xiaomi HyperOS 4

Reference: Xiaomi's official HyperOS 4 design overview:
- https://hyperos.mi.com/
- https://www.mi.com/global/event/2026/hyperos-2026/

Design pillars:
- Soft Light Glass: translucent layers with restrained highlights, adapting to light/dark theme and ambient palette.
- Environment-aware color: use Miuix Monet/system tones rather than fixed brand colors.
- Light and depth: subtle gradient illumination, soft shadows, and thin glass rims; avoid hard outlines.
- Fluid interaction: tap and selection states should react immediately; transitions should remain lightweight.
- Floating framework: the top glass app bar and bottom glass navigation dock share a page Backdrop.
- Mobile hierarchy: content remains immersive, with concise section headings and grouped preference cards.

Implementation:
- `HyperOsGlassCard` is the reusable soft-light surface for Miuix home and settings.
- Miuix theme colors are the source of adaptive tints; do not hard-code Xiaomi brand colors.
- Use the actual Miuix Glass components for backdrop blur and the dock rather than blurring text or content layers.
- Record the page layer with `.layerBackdrop(backdrop)` and place the dock as a sibling overlay above the Scaffold so it samples live page content, not a flat surface.
- Build the dock from three independently sampled layers: the background capsule, an off-screen tab-content backdrop, and the selected refraction lens. Keep the selected lens outside the tab layer so it refracts both the page and the tab icons.
- Use Miuix backdrop blur/vibrancy, a 24 dp convex capsule refraction, a separate dispersive selection lens, dual-source specular highlights driven by device tilt, touch-position glow, and velocity-aware spring deformation.
- Keep scrollable pages at least 112 dp of trailing content padding so the final item can be brought above the floating dock.
- Keep content readable in both dark and light themes. Translucency is never a substitute for contrast.

## material — Native Android 17

References:
- https://developer.android.com/develop/ui/compose/designsystems/material3
- https://blog.google/products-and-platforms/platforms/android/material-3-expressive-android-wearos-launch/
- https://android-developers.googleblog.com/2026/06/Android-17.html

Design pillars:
- Material 3 Expressive: dynamic color, expressive shape scale, high-clarity typography and semantic color roles.
- Familiar native structure: Material top chrome, Material cards, and Material NavigationBar.
- Responsive motion: rely on Material component interaction and spring-based transitions; keep motion purposeful.
- System integration: support wallpaper-derived dynamic color and light/dark system appearance.
- Adaptive layouts: preserve readable gutters and grouped content as screens widen.

## Shared rules

- Keep the two modes visibly distinct; do not simply recolor one widget tree.
- Keep original PiliPlus setting categories and local persistence behavior.
- Do not imply a setting has been functionally migrated if it only stores a local preference.
- Prefer platform components and shared spacing tokens over custom drawing where possible.


Reference implementation: [SukiSU Nova v3.0.0](https://github.com/SukiSU-Nova/SukiSU-Nova/releases/tag/v3.0.0), especially its floating dock, backdrop composition, and Miuix navigation motion. PiliPlus uses an independently integrated implementation adapted to its own tab and settings state model.

## Android system back navigation

- Use AndroidX `BackHandler` for navigation destinations that only need to perform a back action; use `PredictiveBackHandler` only when rendering custom progress-driven transitions.
- The app shell handles the outer destination stack: settings → previously selected tab, or a non-home tab → home.
- `SettingsScreen` provides a nested handler for its category detail route. Compose dispatches the innermost enabled handler first, so a side-edge gesture returns from a category to the settings list before leaving settings.
- Keep the activity opted into Android's back-invoked callback via `android:enableOnBackInvokedCallback="true"`.


## Predictive back transitions

- Keep the root home destination unhandled so Android can render its system back-to-home animation.
- Use `PredictiveBackHandler` for in-app destinations and collect every `BackEventCompat.progress` value; do not replace it with `BackHandler` when a progress-following animation is required.
- On completion, seek the transition to its end and pop the route. On cancellation, animate progress back to zero in a `NonCancellable` context, then rethrow cancellation.
- Miuix uses a softer HyperOS-style parallax slide: the active page follows the finger with restrained scale, rounded clipping, and a floating edge shadow while the parent page is progressively revealed.
- Material uses a more pronounced native expressive reveal: the parent page grows from a smaller scale while the foreground page translates and scales down with a shorter, clearer easing profile.
- Apply the same style-specific transition to nested Settings category pages; the settings list is the revealed parent layer.
- The swipe direction is derived from `BackEventCompat.swipeEdge`, so both left-edge and right-edge navigation gestures move in the correct direction.
