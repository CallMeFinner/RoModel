# License, Asset Provenance & Trademark Audit — RO-Model

**Audit Date:** 2026-12-12  
**Branch:** `audit/deep-fix-run`  
**Scope:** Gradle dependencies, Android NDK native libraries, bundled Filament C++ libraries, shaders/algorithms, drawable/mipmap assets, and third-party trademarks.

## Summary Verdict

| Category | Status | Action Taken |
| --- | --- | --- |
| Direct Gradle Dependencies | **PASS** (Apache-2.0) | Documented in `THIRD_PARTY_NOTICES.md` & bundled in-app (`app/src/main/assets/THIRD_PARTY_NOTICES.md`) |
| Bundled Filament 1.69.5 Native Deps | **PASS** (Apache-2.0 / MIT / BSD-3-Clause / Zlib / Unlicense) | Documented all 13 bundled native deps (electing BSD-3-Clause for `zstd`) |
| NDK `libc++_shared.so` | **PASS** (Apache-2.0 WITH LLVM-exception) | Documented in `THIRD_PARTY_NOTICES.md` |
| Shader Algorithms (`GlShaders.kt`) | **FIXED** (MIT + CC0-1.0) | Added Benjamin Wrensch MIT attribution for Minimal AgX & Krzysztof Narkowicz CC0-1.0 attribution for ACES Filmic |
| Launcher Icon (`mipmap-*/ic_launcher.webp`) | **FIXED** (Replaced Blocker) | Removed unverified Ferris-crab composite `ic_launcher.webp` across all 5 densities; replaced with first-party adaptive icon (`mipmap-anydpi-v26/ic_launcher.xml` + `drawable/ic_launcher_foreground.xml` + `drawable/ic_launcher_background.xml`) and updated `ProjectHubScreen.kt` to `R.drawable.ic_romodel_launcher` |
| Trademarks (`Vulkan`, `Roblox`) | **FIXED** | Replaced trademarked Vulkan swooping-V glyph in `RoModelIcons.kt` with a generic GPU chip icon; added Khronos & Roblox non-affiliation notices to `THIRD_PARTY_NOTICES.md` and in-app Settings viewer |
| Strong Copyleft (GPL/AGPL) | **NONE DETECTED** | `zstd` inside Filament is dual-licensed BSD-3-Clause / GPL-2.0; distributed under BSD-3-Clause |

## Verified Sources
- AndroidX / Jetpack Compose: https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt
- Material Design Icons: https://github.com/google/material-design-icons/blob/master/LICENSE
- Google Filament 1.69.5: https://github.com/google/filament/blob/main/LICENSE
- Kotlin Standard Library: https://github.com/JetBrains/kotlin/blob/master/license/NOTICE.txt
- kotlinx.coroutines: https://github.com/Kotlin/kotlinx.coroutines/blob/master/LICENSE.txt
- LLVM libc++: https://llvm.org/LICENSE.txt
- Minimal AgX (Benjamin Wrensch, MIT): https://iolite-engine.com/blog_posts/minimal_agx_implementation
- ACES Filmic (Krzysztof Narkowicz, CC0-1.0): https://knarkowicz.wordpress.com/2016/01/06/aces-filmic-tone-mapping-curve/
- Khronos Trademark Guidelines: https://www.khronos.org/legal/trademarks/
