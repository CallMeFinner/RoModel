# RO-Model Engineering Decisions Log

## DEC-001: Pure-Compose Per-Pointer Touch Ownership (`ViewportPointerEngine`)
- **Context:** Mixing Android `SurfaceView.setOnTouchListener` with Jetpack Compose `pointerInput` overlays (`RobloxJoystick`) leaked joystick touches into viewport pinch-zoom detection.
- **Decision:** Route all viewport touch events through a Compose `pointerInput` modifier backed by a pure-Kotlin `ViewportPointerEngine` that strictly enrolls only `changedToDown && !isConsumed` pointer IDs into `ownedPointers`, cleanly ignoring pointers owned by any sibling overlay.
- **Consequence:** Eliminates BUG-003 structurally and enables deterministic JUnit testing (`ViewportTouchAndCameraTest`).

## DEC-002: Docked Timeline + 3-Band Non-Overlapping Studio HUD
- **Context:** Floating `FloatingToolRail`, `FloatingCameraStrip`, `RobloxJoystick`, bottom action bars, and `TimelinePanel` collided on landscape phones.
- **Decision:** Dock `TimelinePanel` outside the viewport `Box` in the center column, and organize viewport HUD controls into a 3-band `Column` (`Top` status/mode -> `weight(1f)` left/right scrollable rails -> `Bottom` `Row(RobloxJoystick, ActionBar)`).
- **Consequence:** Overlap between rails, joystick, elevation buttons, action bar, and timeline is structurally impossible at any viewport size.

## DEC-003: Solid Charcoal Filament Skybox + Preserved Softbox IBL
- **Context:** Default `showSkybox = true` drew the bright 35,000-intensity softbox cubemap directly behind models; setting `filamentScene.skybox = null` without clearing causes ghosting in Filament `1.69.5`.
- **Decision:** Default `showSkybox = false` and `vignetteEnabled = false`, binding a solid neutral charcoal `Skybox.Builder().color(...)` + `filamentRenderer.clearOptions` (`#282A2E` sRGB converted to linear) while retaining the studio softbox cubemap for `IndirectLight` IBL reflections.
- **Consequence:** Calm Blender-like neutral charcoal viewport with zero ghosting and crisp PBR/Solid model shading.

## DEC-004: First-Party Adaptive Icon & Generic GPU Glyph
- **Context:** `mipmap-*/ic_launcher.webp` contained an unverified composite graphic, and `RoModelIcons.Vulkan` drew the trademarked Khronos Vulkan stylized V + arc.
- **Decision:** Replace with a first-party adaptive icon derived from `ic_romodel_launcher.xml` (updating `ProjectHubScreen.kt` to `R.drawable.ic_romodel_launcher` so Compose `painterResource` never loads an `<adaptive-icon>`), replace `RoModelIcons.Vulkan` with a generic GPU chip icon, and ship `THIRD_PARTY_NOTICES.md` in-app under Settings.
