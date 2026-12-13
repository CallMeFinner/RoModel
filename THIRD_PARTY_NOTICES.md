# Third-Party Software Notices & Trademark Disclaimers — RO-Model

RO-Model is built by LogosForge Studios. This document lists third-party open-source libraries, shader algorithms, and trademark notices bundled with or referenced by RO-Model.

## Trademark Disclaimers

- **Roblox** is a registered trademark of Roblox Corporation. RO-Model is an independent 3D modeling tool and is not affiliated with, endorsed by, sponsored by, or approved by Roblox Corporation.
- **Vulkan** and the Vulkan logo are registered trademarks of the Khronos Group Inc.
- **OpenGL** and **OpenGL ES** are registered trademarks of Hewlett Packard Enterprise used under license by Khronos.
- **Android** and **Google** are trademarks of Google LLC.

## Direct Open-Source Dependencies

### AndroidX & Jetpack Compose
- **Artifacts:** `androidx.compose:compose-bom:2024.12.01`, `androidx.core:core-ktx:1.15.0`, `androidx.activity:activity-compose:1.9.3`, `androidx.lifecycle:lifecycle-*:2.8.7`, `androidx.compose.material3`, `androidx.compose.material:material-icons-extended`
- **License:** Apache License 2.0
- **Source:** https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt
- **Material Icons:** https://github.com/google/material-design-icons/blob/master/LICENSE

### Google Filament (1.69.5)
- **Artifacts:** `com.google.android.filament:filament-android:1.69.5`, `gltfio-android:1.69.5`, `filament-utils-android:1.69.5`
- **License:** Apache License 2.0
- **Source:** https://github.com/google/filament/blob/main/LICENSE

#### Native Libraries Bundled Inside Google Filament
- **Google Draco:** Apache License 2.0 — https://github.com/google/draco
- **cgltf:** MIT License — https://github.com/jkuhlmann/cgltf
- **jsmn:** MIT License — https://github.com/zserge/jsmn/blob/master/LICENSE
- **meshoptimizer:** MIT License — https://github.com/zeux/meshoptimizer/blob/master/LICENSE.md
- **Zstandard (zstd):** Dual-licensed BSD-3-Clause / GPL-2.0 (distributed under BSD-3-Clause) — https://github.com/facebook/zstd/blob/dev/LICENSE
- **Basis Universal:** Apache License 2.0 + NOTICE — https://github.com/binomialLLC/basis_universal
- **stb:** MIT OR Unlicense — https://github.com/nothings/stb/blob/master/LICENSE
- **MikkTSpace:** Zlib License — https://github.com/mmikk/MikkTSpace
- **VulkanMemoryAllocator (VMA):** MIT License — https://github.com/GPUOpen-LibrariesAndSDKs/VulkanMemoryAllocator/blob/master/LICENSE.txt
- **Tessil robin-map:** MIT License — https://github.com/Tessil/robin-map/blob/master/LICENSE
- **SMOL-V:** Unlicense OR MIT — https://github.com/aras-p/smol-v
- **Abseil C++:** Apache License 2.0 — https://github.com/abseil/abseil-cpp/blob/master/LICENSE
- **zlib:** Zlib License — https://github.com/madler/zlib

### Kotlin & Coroutines
- **Kotlin Standard Library (`2.0.21`):** Apache License 2.0 + NOTICE — https://github.com/JetBrains/kotlin/blob/master/license/NOTICE.txt
- **kotlinx-coroutines-android (`1.9.0`):** Apache License 2.0 — https://github.com/Kotlin/kotlinx.coroutines/blob/master/LICENSE.txt

### Android NDK Runtime
- **LLVM `libc++` (`libc++_shared.so`):** Apache License 2.0 WITH LLVM-exception — https://llvm.org/LICENSE.txt

## Shader & Algorithm Attributions

### Minimal AgX Tone Mapping (`GlShaders.kt`)
- **Author:** Copyright (c) 2024 Missing Deadlines (Benjamin Wrensch)
- **License:** MIT License
- **Reference:** https://iolite-engine.com/blog_posts/minimal_agx_implementation
- Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, subject to the MIT License notice and warranty disclaimer.

### ACES Filmic Tone Mapping Curve (`GlShaders.kt`)
- **Author:** Krzysztof Narkowicz
- **License:** CC0-1.0 (Public Domain)
- **Reference:** https://knarkowicz.wordpress.com/2016/01/06/aces-filmic-tone-mapping-curve/
