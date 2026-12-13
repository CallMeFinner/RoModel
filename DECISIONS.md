# RO-Model Engineering Decisions Log

## DEC-001: Branch & Verification Strategy
- **Context**: All work must happen on a new branch with small commits, no force-push, no history rewrites, and no releases.
- **Decision**: Work on branch `audit/deep-fix-run` created from `origin/main` (`b560fcf`). Install Gradle 8.11.1 + Android SDK 35 + NDK 26.3.11579264 + CMake 3.22.1 locally in `$HOME` to run real `./gradlew testDebugUnitTest assembleDebug` and `assembleRelease` builds locally in the VM.

## DEC-002: Preserve Team Member Features
- **Context**: Recent team commits (`851149d..b560fcf`) added `RobloxJoystick`, `ModelImporter`, `CrashLogger`, `VulkanSafetyGuard`, `RoModelMcpServer` + Cloud WebSocket Relay, `VfxManager` wiring, and `AnimationEngine` immutability fixes.
- **Decision**: Retain every added feature; fix layout overlap, touch isolation, lifecycle/crash/memory/security issues, and theme consistency without deleting features.

## DEC-003: Pure-Compose Per-PointerId Viewport Touch Isolation
- **Context**: `AndroidView` (`PointerInteropFilter`) forwards unsplit window-wide `MotionEvent`s to `SurfaceView.setOnTouchListener`, leaking pointers owned by Compose overlays (`RobloxJoystick`, `HoldButton`, rails, panels) into `ViewportTouchController`, causing joystick + 1 camera finger to trigger `TWO_FINGER_NAV` (pinch zoom + pan).
- **Decision**: Remove `SurfaceView.setOnTouchListener` and handle 3D viewport gestures in a pure Compose `pointerInput` layer stacked directly above `AndroidView` and below HUD overlays. Filter `!change.isConsumed` and maintain a strict `LinkedHashMap<PointerId, Offset>` enrolling pointers ONLY when `change.changedToDown() && !change.isConsumed` on the viewport layer.

## DEC-004: Blender-Inspired Neutral Dark Viewport & Decoupled IBL
- **Context**: `FilamentViewportHost` reused the bright linear IBL softbox cubemap as the visible `Skybox` at `intensity(22_000/35_000)` with `showSkybox = true`, `clearOptions` unset, `vignetteEnabled = true` forced by all presets (`midPoint = 0.5`), and a `0.0075f` floor grid missing `"KHR_materials_unlit"` in `extensionsUsed`.
- **Decision**: Default `themePreset = ThemePreset.STUDIO_DARK`, `showSkybox = false`, `vignetteEnabled = false`, and `backgroundColor = #282A2E`. Use `Skybox.Builder().color(r, g, b, 1f)` + `filamentRenderer.clearOptions` for the neutral charcoal backdrop while keeping the studio cubemap strictly for `IndirectLight` IBL. Set `usesUnlit = true` when `includeStudioGrid = true` and thicken grid lines for crisp readability.

## DEC-005: Launcher Icon Provenance Remediation
- **Context**: `app/src/main/res/mipmap-*/ic_launcher.webp` depicts Ferris the Crab composited with a wireframe/grid/gizmo with unknown provenance (`UNKNOWN_NOT_CLEARED`). `ProjectHubScreen.kt:500` also calls `painterResource(R.mipmap.ic_launcher)` which would crash on an `<adaptive-icon>` XML.
- **Decision**: Update `ProjectHubScreen.kt:500` to `painterResource(R.drawable.ic_romodel_launcher)`, remove the unverified `mipmap-*/ic_launcher.webp` files, and provide a clean first-party adaptive launcher icon (`mipmap-anydpi-v26/ic_launcher.xml` + foreground/background drawables derived from `ic_romodel_launcher.xml`).

## DEC-006: Skeptic Scope Boundaries (Deferred Items)
- **Context**: Independent Skeptic review verified that full GPU LBS skeletal skinning, full sub-element Edit Mode ray-picking, and Filament async `Renderer.readPixels` PNG capture require on-device GPU visual verification.
- **Decision**: Fix all verified critical/high crashes, data loss, security, touch isolation, layout/overlap/inset, theme/grid, core tool (`autoBindSelectedRig`, `snapToGrid`, `KnifeTool` winding, `VfxEmitter` resume/pause, `loadProject` stale state), and license compliance issues in this run. Document deferred items honestly as `UNVERIFIED` / `DEFERRED` in `BUGS.md` and the final report.
