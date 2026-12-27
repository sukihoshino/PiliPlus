# PiliPlus Native UI Style Guide

Two explicit visual targets are maintained by the persistent page-style switch.

## miuix — Native Miuix

Reference: Xiaomi's official HyperOS 4 design overview:
- https://hyperos.mi.com/
- https://www.mi.com/global/event/2026/hyperos-2026/

Design pillars:
- Use the components and design tokens from [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix) as the source of truth; do not imitate the library with custom gradients or hand-built controls.
- Environment-aware color: use Miuix Monet/system tones through `MiuixTheme` rather than fixed brand colors.
- Use Miuix `GlassTopAppBar`, `GlassNavigationBar`, `Scaffold`, `Card`, and preference components for the corresponding roles.
- Keep navigation interaction inside `GlassNavigationBar`; do not attach a second pointer/drag detector to the same bar. The component owns press feedback, pointer-following preview, release selection, cancellation and indicator settling.
- Record the opaque page with `.layerBackdrop(backdrop)` and keep the glass navigation bar outside the recorded layer so it samples the actual page content.
- Keep content immersive with consistent page gutters, Miuix surface colors and grouped preference rows.

Implementation:
- `PiliPlusCard` delegates to Miuix `Card`; keep page cards and preference rows on the library's native surfaces.
- `GlassTopAppBar` and `GlassNavigationBar` sample the same page `Backdrop`; the navigation component stays outside the recorded page layer.
- Do not reimplement the navigation indicator or its gesture state locally. Use the official component defaults for press fill, press scale, drag preview and spring settling.
- Keep scrollable pages at least 112 dp of trailing content padding so the final item can be brought above the floating navigation bar.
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
