# RO-Model Deep Fix Run — Progress Log

**Branch:** `audit/deep-fix-run` (branched from `origin/main` at `b560fcf`)  
**Status:** Complete — All 8 planned fix commits implemented, compiled, unit-tested, and NDK-built locally; ready for on-device QA.

## Completed Commits

1. **`c4a2239`** — `chore: initialize engineering run tracking docs (AGENT_RULES, PROGRESS, BUGS, DECISIONS)`
2. **`4f691b6`** — `fix(persistence): atomic saves, corrupt-file guard, PostProcess/VFX persistence & undo coalescing`
   - Atomic temp-file + `fsync` + rename saves, corrupt-file guard with `loadErrorMessage`, `sanitizeId` path-traversal protection, PostProcess + VFX emitter persistence, UndoManager deep copies & slider coalescing.
   - **Verification:** `TESTED` (`ProjectStorageAndUndoTest` — 5 JUnit tests passed).
3. **`f0c5dad`** — `fix(security,native): harden MCP server/TLS, Vulkan 2-strike guard, CrashLogger, and JNI/smooth-brush O(K)`
   - Loopback default `127.0.0.1`, removed `CORS: *`, Origin validation, Bearer auth for non-loopback, bounded HTTP/WS reads, HTTPS hostname verification, `AtomicInteger` request counters, 2-strike `VulkanSafetyGuard` with `.commit()`, thread-safe `CrashLogger`, JNI `std::bad_alloc` + `ExceptionCheck()`, O(K) spatial-hash smooth brush.
   - **Verification:** `TESTED` (`McpAndSafetyGuardTest` + `:app:externalNativeBuildDebug` across `arm64-v8a`, `armeabi-v7a`, `x86_64`).
4. **`ec18f9c`** — `fix(importer): bounded reads, GLB/RobloxMeshV2 overflow checks, OBJ/STL/XML parser fixes`
   - 64MB read cap, vertex/triangle/index limits, OBJ inline `#` stripping & resolved `(vi,ti,ni)` keys, binary STL padding detection, GLB `Long` overflow checks, binary `<roblox!` detection, nested `<Item>` stack, RobloxMeshV2 validation.
   - **Verification:** `TESTED` (`ModelImporterSafetyTest` — 6 JUnit tests passed).
5. **`f6004a2`** — `fix(input,camera): strict per-pointer touch ownership, joystick isolation, and NaN/aspect camera guards`
   - Pure-Compose `ViewportPointerEngine` with strict `changedToDown && !isConsumed` pointer ownership, smooth 2→1 re-anchoring, sculpt 2-finger nav handoff, `RobloxJoystick` cancel/lifecycle reset + `JoystickCameraMath` pitch sign fix, `OrbitCamera` `isFinite()` & aspect-ratio framing guards.
   - **Verification:** `TESTED` (`ViewportTouchAndCameraTest` — 6 JUnit tests passed); on-device multitouch feel `UNVERIFIED` until tested on phone.
6. **`96f2e6c`** — `fix(ui,layout): zero-overlap studio HUD, safe-area/cutout/IME insets, scrollable hub sidebar & crash log viewer`
   - 3-band `BoxWithConstraints` non-overlapping Studio HUD, `TimelinePanel` docked outside viewport, responsive Hierarchy/Properties/Joystick sizing, `WindowInsets.safeDrawing` + `imePadding()` across all screens, compact scrollable `ProjectHubScreen` sidebar with pinned single Settings footer, `SetupScreen` scrollable rail + `BackHandler`, Crash Logs viewer in Settings, dead `SettingsDialog` removed.
   - **Verification:** Build/compile `TESTED`; visual spacing across physical phone densities/cutouts `UNVERIFIED` until tested on phone.
7. **`019b39d`** — `fix(theme,viewport): dark neutral Blender-style charcoal theme, solid Filament skybox, readable grid & full vertex hash`
   - Default `STUDIO_DARK` neutral charcoal palette (`#1D1F23`/`#282A2E`), solid neutral `Skybox.Builder().color(...)` + `clearOptions` when `showSkybox = false` (keeping softbox IBL for model reflections), `vignetteEnabled = false` default, widened high-contrast neutral grid + X/Z axes, composite `envCubemapCache` key, full `mesh.vertices.contentHashCode()` in `computeStructureSignature`.
   - **Verification:** Build/compile `TESTED`; on-device GPU visual tone & grid contrast `UNVERIFIED` until tested on phone.
8. **`c23bbf4`** — `fix(tools,vfx): cyclic KnifeTool clipping, RiggingEngine auto-bind return, gizmo snapping, VFX resume & idle gating`
   - Cyclic Sutherland–Hodgman `KnifeTool` triangle splitting, `RiggingEngine.autoBindWeights` return value wired in `StudioViewModel`, accumulated `applyGizmoDelta` grid/angle snapping, `selectPostProcess` clears gizmo selection, `SCULPT` auto-selects mesh, `VfxEmitter.resume()` preserves particles, `VfxViewportOverlay` gates frame loop on active emitters.
   - **Verification:** `TESTED` (`EditorToolsAndKnifeTest` — 3 JUnit tests passed).
9. **Commit 8 (this commit)** — `chore(licenses,docs): first-party adaptive icon, trademark fixes, third-party notices viewer & final audit docs`
   - Replaced unverified `mipmap-*/ic_launcher.webp` with first-party adaptive icon (`mipmap-anydpi-v26/ic_launcher.xml` + scaled foreground/background) and updated `ProjectHubScreen` to `R.drawable.ic_romodel_launcher`.
   - Swapped `RoModelIcons.Vulkan` for generic GPU chip glyph.
   - Added `LICENSES_AUDIT.md`, `THIRD_PARTY_NOTICES.md`, `app/src/main/assets/THIRD_PARTY_NOTICES.md`, and in-app Settings viewer.
   - **Verification:** Full `:app:testDebugUnitTest` + `:app:assembleDebug` + zero-Kotlin-comment check across all modified `.kt` files.

## Scalp Tools Phase 1 (branch `feature/scalp-tools`, on top of viewport drag fix)

- New Scalp interaction mode: brush face selection (add/subtract, clear, invert, orange highlight from the rendered-frame overlay snapshot), Separate Scalp into a new normal-offset node with remapped sub-mesh, and per-vertex hair density painting (add/subtract/blur, color overlay) persisted as `hairDensity` in project JSON and included in undo deep copies.
- Scalp/sculpt strokes coalesce at 12ms with remainder flush on release and stroke interpolation, reusing the viewport drag fix approach.
- **Verification:** `UNVERIFIED` — unit tests added (`ScalpToolsTest`, scalp coalescing in `ViewportTouchAndCameraTest`) but build/tests not run (no JDK/SDK/`gradlew` in the authoring environment); on-device behavior `UNVERIFIED` until CI compiles and kaizen retests on phone. Hair generation, flatten-to-UV, and texture baking are later phases.

## Part Tools generalization (branch `feature/scalp-tools`, local only)
- Scalp Mode generalized to Part Mode: presets Scalp/Shirt/Armor/Hat/Mask/Shoes/Custom set node name and `romodel.role=part` + `romodel.partType` metadata (legacy `romodel.role=scalp` still recognized), adjustable Thickness offset (0-8x, preset defaults, Scalp unchanged at 1x), Density renamed Mask in UI (persisted `hairDensity` field unchanged).
- Dedicated Android **Part Tools** button in the viewport top-left HUD beside the mode pill (48dp touch target, active highlight, tap again exits to Object Mode); opens the inspector Part Tools section on >=600dp widths and relies on the bottom Part action bar on narrow portrait phones. Inspector tab/section renamed Part Tools.
- **Verification:** `UNVERIFIED` - preset/offset/metadata unit tests added to `ScalpToolsTest` but build/tests not run (no JDK/SDK/`gradlew` in the authoring environment); on-device behavior `UNVERIFIED`.

## Digital sculpting improvements (branch `feature/scalp-tools`, local only)
- Existing sculpt already had 8 brushes (Draw/Clay/Grab/Inflate/Pinch/Smooth/Crease/Flatten), falloff curves, invert, XYZ symmetry, radius/strength sliders, subdivide, one undo per stroke, 12ms coalescing.
- Added: dedicated **Sculpt** button under Part Tools in the viewport HUD (48dp, toggle, opens Sculpt Studio on wide screens); phone action bar now has brush cycle, Size -/+, Strength -/+, Steady toggle (scrollable); stroke dab interpolation (spacing 0.25x radius, capped 24/12/6 dabs by vertex count) so fast strokes do not gap, with per-dab strength scaling except Grab; Steady Stroke stabilization (default on); mirror symmetry now around mesh bounds center instead of local origin, so separated parts mirror correctly.
- **Verification:** `UNVERIFIED` - `SculptToolsTest` unit tests added (dabs, stabilization, falloff, dab strength, bounds-center symmetry, mask preservation) but build/tests not run (no JDK/SDK/`gradlew` in the authoring environment); on-device feel/FPS `UNVERIFIED`.
- Compact HUD fix from phone screenshot: Part/Sculpt buttons are now a single 36dp row beside the mode pill (Part label shortened, min 64dp wide, 16dp icon, labelSmall) instead of stacked 48dp x 116dp pills crowding the FPS chip and viewport. UNVERIFIED on device.

## Inspector Scroll Fix (feature/scalp-tools, UNVERIFIED)

- Removed `consumeSurfaceTouches()` from Hierarchy/Inspector side panels (Row siblings, not viewport overlays) so panel scroll/slider gestures no longer compete with an ancestor consuming every pointer change.
- FPS state isolation: panels receive `panelState` with `renderFps` zeroed, so render-FPS updates no longer recompose the whole inspector; `setRenderFps` threshold raised to 2.
- Inspector gains a visible scrollbar thumb (draw-phase only, no recomposition per scroll frame), right scroll gutter, extra bottom padding, and a Close button in the Properties header.
- Verification: static only (diff --check, brace balance, zero added comments). Build/device UNVERIFIED.

## Sculpt UX: remove redundant HUD buttons, brush types bar (feature/scalp-tools, UNVERIFIED)
- Removed Part/Sculpt HUD buttons (mode pill already enters Part/Sculpt modes); FPS chip now sits beside the mode pill. Inspector sections and bottom action bars unchanged.
- Sculpt bottom bar: all 8 brush types directly tappable in a scrollable chip row (no cycling), Size/Strength/Steady/icons in a second scrollable row; bar constrained to available width so controls no longer clip off-screen with panels open. Same width constraint applied to Part bar.
- Per-brush presets: selecting a brush applies sensible radius/strength/falloff (Clay soft build-up, Crease/Pinch sharp, Grab large, Flatten constant), still adjustable after.
- Low-poly hint: selected mesh under 500 verts shows a "Subdivide for smooth sculpt" button in the sculpt bar.
- Verification: static only (diff --check, brace balance, zero added comments, preset/low-poly unit tests added). Build/device UNVERIFIED. Brush radius cursor circle not added (overlay-invasive; noted as future work).

## Top-3 sculpt/part fixes: brush cursor, front-face limit, mask-preserving subdivide (feature/scalp-tools, UNVERIFIED)
- Brush circle cursor: white/dark double-ring + teal center dot in the viewport while sculpting or part/mask painting (touch and hover), radius projected from local brush radius via node world scale, camera distance/FOV; draw-phase overlay state so cursor moves do not recompose the Studio screen; hides on release, no-hit, cancel, two-finger nav, and mode switch.
- Front-face limit (always on, no toggle): sculpt passes, part face-select, mask paint/blur only affect vertices/faces whose normal dot with the nearest-vertex reference normal is > -0.2 (about 102 degrees), so the back side of thin shells is untouched while curved silhouettes still paint; symmetry passes compute their own mirrored reference; Smooth neighbor averaging is filtered too.
- Subdivide preserves mask: midpoint vertices get averaged `hairDensity` (clamped 0-1) in both plain and smooth subdivision; no-mask meshes stay mask-free; undo/persistence unchanged.
- Verification: static only (diff --check, brace balance, zero added comments, compile-risk read-through); unit tests added for front-face predicate, cursor projection math, thin-shell sculpt/part exclusion, and mask midpoint interpolation. Build/tests/device UNVERIFIED.

## Sculpt mesh tearing fix: weld-aware brushes (feature/scalp-tools, UNVERIFIED)
- Root cause: primitives/subdivide keep coincident vertex copies per face (split normals/UVs; subdivided cube 24 -> 54 verts). Sculpt moved/filtered copies independently (per-copy front-face limit, Inflate/Crease per-copy normals, Smooth per-copy adjacency), so shared corners split into cracks/spikes on device.
- Fix: sculpt passes operate once per coincident-position weld group (quantized 1e-4) and sync all copies to the group result after every pass, including symmetry passes. Front-face decision is per group (any copy facing), Inflate/Crease use the group average normal, Smooth adjacency is per group. Split normals/UVs preserved; vertices are not merged.
- Displacement tempering: Draw/Clay/Inflate/Crease displacement now scales with brush radius (strength x radius x 0.5, capped at 0.15 x radius per pass) instead of absolute meters per dab event, so small-radius Clay no longer spikes.
- Mask consistency: density paint/blur and subdivide density output sync coincident copies (max on add, min on subtract, average on blur/subdivide).
- Verification: static only (diff --check, brace balance, zero added comments, compile-risk read-through); unit tests added (all 8 brushes on subdivided cube keep weld, repeated Inflate at cube edge, symmetry Clay weld). Build/tests/device UNVERIFIED. Already-torn meshes do not heal; undo or start from a fresh mesh.
