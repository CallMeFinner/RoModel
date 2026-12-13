#include <jni.h>

#include <algorithm>
#include <cmath>
#include <cstddef>
#include <cstdint>
#include <limits>
#include <string>
#include <cstdint>
#include <new>
#include <unordered_map>
#include <vector>

#ifdef __ANDROID__
#include <android/log.h>
#define ROMODEL_LOG_TAG "RoModelNative"
#define ROMODEL_LOGI(...) __android_log_print(ANDROID_LOG_INFO, ROMODEL_LOG_TAG, __VA_ARGS__)
#else
#define ROMODEL_LOGI(...) ((void)0)
#endif

namespace romodel {

struct Vec3 {
    float x;
    float y;
    float z;

    Vec3() : x(0.0f), y(0.0f), z(0.0f) {}
    Vec3(float x_, float y_, float z_) : x(x_), y(y_), z(z_) {}

    Vec3 operator+(const Vec3& o) const { return {x + o.x, y + o.y, z + o.z}; }
    Vec3 operator-(const Vec3& o) const { return {x - o.x, y - o.y, z - o.z}; }
    Vec3 operator*(float s) const { return {x * s, y * s, z * s}; }
    Vec3 operator/(float s) const { return {x / s, y / s, z / s}; }
    Vec3 operator-() const { return {-x, -y, -z}; }

    Vec3& operator+=(const Vec3& o) {
        x += o.x;
        y += o.y;
        z += o.z;
        return *this;
    }

    Vec3& operator-=(const Vec3& o) {
        x -= o.x;
        y -= o.y;
        z -= o.z;
        return *this;
    }
};

inline float dot(const Vec3& a, const Vec3& b) {
    return a.x * b.x + a.y * b.y + a.z * b.z;
}

inline Vec3 cross(const Vec3& a, const Vec3& b) {
    return {
        a.y * b.z - a.z * b.y,
        a.z * b.x - a.x * b.z,
        a.x * b.y - a.y * b.x
    };
}

inline float lengthSq(const Vec3& v) {
    return dot(v, v);
}

inline float length(const Vec3& v) {
    return std::sqrt(lengthSq(v));
}

inline Vec3 normalizeOrFallback(const Vec3& v, const Vec3& fallback = {0.0f, 1.0f, 0.0f}) {
    const float lenSq = lengthSq(v);
    if (lenSq <= 1e-12f) {
        return fallback;
    }
    const float invLen = 1.0f / std::sqrt(lenSq);
    return {v.x * invLen, v.y * invLen, v.z * invLen};
}

inline float clampf(float value, float lo, float hi) {
    return std::max(lo, std::min(hi, value));
}

// Smooth cubic falloff: 1 at u = 0, 0 at u = 1, zero slope at both ends.
inline float smoothCubicFalloff(float dist, float radius) {
    if (dist >= radius || radius <= 1e-6f) {
        return 0.0f;
    }
    const float u = clampf(dist / radius, 0.0f, 1.0f);
    return 1.0f - (u * u * (3.0f - 2.0f * u));
}

// Möller–Trumbore ray-triangle intersection (double-sided).
// Returns true on hit with outT >= 0.0f.
inline bool intersectRayTriangle(
    const Vec3& orig,
    const Vec3& dir,
    const Vec3& v0,
    const Vec3& v1,
    const Vec3& v2,
    float& outT
) {
    constexpr float kEpsilon = 1e-6f;
    const Vec3 edge1 = v1 - v0;
    const Vec3 edge2 = v2 - v0;
    const Vec3 pvec = cross(dir, edge2);
    const float det = dot(edge1, pvec);

    if (std::fabs(det) < kEpsilon) {
        return false;
    }

    const float invDet = 1.0f / det;
    const Vec3 tvec = orig - v0;
    const float u = dot(tvec, pvec) * invDet;
    if (u < -kEpsilon || u > 1.0f + kEpsilon) {
        return false;
    }

    const Vec3 qvec = cross(tvec, edge1);
    const float v = dot(dir, qvec) * invDet;
    if (v < -kEpsilon || (u + v) > 1.0f + kEpsilon) {
        return false;
    }

    const float t = dot(edge2, qvec) * invDet;
    if (t < 0.0f) {
        return false;
    }

    outT = t;
    return true;
}

inline const char* detectAbiName() {
#if defined(__aarch64__)
    return "arm64-v8a";
#elif defined(__arm__)
    return "armeabi-v7a";
#elif defined(__x86_64__)
    return "x86_64";
#elif defined(__i386__)
    return "x86";
#elif defined(__riscv)
    return "riscv64";
#else
    return "unknown-abi";
#endif
}

constexpr int kBrushGrab = 0;
constexpr int kBrushInflate = 1;
constexpr int kBrushSmooth = 2;
constexpr int kBrushCrease = 3;
constexpr int kBrushFlatten = 4;

}  // namespace romodel

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_logosforgestudios_romodel_nativebridge_NativeMeshEngine_nativeGetEngineInfo(
    JNIEnv* env,
    jobject /* thiz */
) {
    std::string info = "RoModel NativeMeshEngine C++17 | ABI=";
    info += romodel::detectAbiName();
    info += " | STD=";
    info += std::to_string(__cplusplus);
#if defined(__clang__)
    info += " | Compiler=Clang " + std::to_string(__clang_major__) + "." +
            std::to_string(__clang_minor__) + "." + std::to_string(__clang_patchlevel__);
#elif defined(__GNUC__)
    info += " | Compiler=GCC " + std::to_string(__GNUC__) + "." +
            std::to_string(__GNUC_MINOR__) + "." + std::to_string(__GNUC_PATCHLEVEL__);
#else
    info += " | Compiler=Unknown";
#endif
    info += " | Build=" __DATE__ " " __TIME__;

    ROMODEL_LOGI("%s", info.c_str());
    return env->NewStringUTF(info.c_str());
}

JNIEXPORT jboolean JNICALL
Java_com_logosforgestudios_romodel_nativebridge_NativeMeshEngine_nativeSelfTest(
    JNIEnv* /* env */,
    jobject /* thiz */
) {
    using romodel::Vec3;
    using romodel::intersectRayTriangle;

    const Vec3 v0(-1.0f, -1.0f, 0.0f);
    const Vec3 v1(1.0f, -1.0f, 0.0f);
    const Vec3 v2(0.0f, 1.0f, 0.0f);

    // 1. Direct center hit expected at t = 5.0
    float hitT = -1.0f;
    const bool hitCenter = intersectRayTriangle(
        Vec3(0.0f, 0.0f, 5.0f),
        Vec3(0.0f, 0.0f, -1.0f),
        v0, v1, v2,
        hitT
    );
    if (!hitCenter || std::fabs(hitT - 5.0f) > 1e-4f) {
        return JNI_FALSE;
    }

    // 2. Ray missing triangle outside bounds
    float missT = -1.0f;
    const bool hitMiss = intersectRayTriangle(
        Vec3(2.5f, 2.5f, 5.0f),
        Vec3(0.0f, 0.0f, -1.0f),
        v0, v1, v2,
        missT
    );
    if (hitMiss) {
        return JNI_FALSE;
    }

    // 3. Ray pointing away from triangle must not hit
    float backT = -1.0f;
    const bool hitBehind = intersectRayTriangle(
        Vec3(0.0f, 0.0f, 5.0f),
        Vec3(0.0f, 0.0f, 1.0f),
        v0, v1, v2,
        backT
    );
    if (hitBehind) {
        return JNI_FALSE;
    }

    // 4. Angled ray hitting interior point (0.25, -0.25, 0.0) from (0.25, -0.25, 3.0)
    float angledT = -1.0f;
    const Vec3 origin(0.25f, -0.25f, 3.0f);
    const Vec3 dir = romodel::normalizeOrFallback(Vec3(0.0f, 0.0f, -1.0f));
    const bool hitInterior = intersectRayTriangle(origin, dir, v0, v1, v2, angledT);
    if (!hitInterior || std::fabs(angledT - 3.0f) > 1e-4f) {
        return JNI_FALSE;
    }

    return JNI_TRUE;
}

JNIEXPORT jfloatArray JNICALL
Java_com_logosforgestudios_romodel_nativebridge_NativeMeshEngine_nativeRecomputeNormals(
    JNIEnv* env,
    jobject /* thiz */,
    jfloatArray verticesArr,
    jintArray indicesArr
) {
    if (verticesArr == nullptr || indicesArr == nullptr) {
        return env->NewFloatArray(0);
    }

    const jsize vertLen = env->GetArrayLength(verticesArr);
    const jsize idxLen = env->GetArrayLength(indicesArr);

    if (vertLen < 3 || (vertLen % 3) != 0) {
        return env->NewFloatArray(0);
    }

    jfloat* verts = env->GetFloatArrayElements(verticesArr, nullptr);
    jint* indices = env->GetIntArrayElements(indicesArr, nullptr);
    if (verts == nullptr || indices == nullptr) {
        if (verts != nullptr) env->ReleaseFloatArrayElements(verticesArr, verts, JNI_ABORT);
        if (indices != nullptr) env->ReleaseIntArrayElements(indicesArr, indices, JNI_ABORT);
        return env->NewFloatArray(0);
    }

    const std::size_t vertexCount = static_cast<std::size_t>(vertLen / 3);
    std::vector<float> normals;
    try {
        normals.assign(static_cast<std::size_t>(vertLen), 0.0f);
    } catch (const std::bad_alloc&) {
        env->ReleaseFloatArrayElements(verticesArr, verts, JNI_ABORT);
        env->ReleaseIntArrayElements(indicesArr, indices, JNI_ABORT);
        return env->NewFloatArray(0);
    }

    // Cross product of triangle edges has magnitude 2 * area, giving exact area weighting.
    for (jsize i = 0; i + 2 < idxLen; i += 3) {
        const jint i0 = indices[i];
        const jint i1 = indices[i + 1];
        const jint i2 = indices[i + 2];

        if (i0 < 0 || i1 < 0 || i2 < 0 ||
            static_cast<std::size_t>(i0) >= vertexCount ||
            static_cast<std::size_t>(i1) >= vertexCount ||
            static_cast<std::size_t>(i2) >= vertexCount) {
            continue;
        }

        const std::size_t o0 = static_cast<std::size_t>(i0) * 3;
        const std::size_t o1 = static_cast<std::size_t>(i1) * 3;
        const std::size_t o2 = static_cast<std::size_t>(i2) * 3;

        const romodel::Vec3 v0(verts[o0], verts[o0 + 1], verts[o0 + 2]);
        const romodel::Vec3 v1(verts[o1], verts[o1 + 1], verts[o1 + 2]);
        const romodel::Vec3 v2(verts[o2], verts[o2 + 1], verts[o2 + 2]);

        const romodel::Vec3 weightedNormal = romodel::cross(v1 - v0, v2 - v0);

        normals[o0] += weightedNormal.x;
        normals[o0 + 1] += weightedNormal.y;
        normals[o0 + 2] += weightedNormal.z;

        normals[o1] += weightedNormal.x;
        normals[o1 + 1] += weightedNormal.y;
        normals[o1 + 2] += weightedNormal.z;

        normals[o2] += weightedNormal.x;
        normals[o2 + 1] += weightedNormal.y;
        normals[o2 + 2] += weightedNormal.z;
    }

    for (std::size_t v = 0; v < vertexCount; ++v) {
        const std::size_t o = v * 3;
        const romodel::Vec3 n = romodel::normalizeOrFallback(
            romodel::Vec3(normals[o], normals[o + 1], normals[o + 2]),
            romodel::Vec3(0.0f, 1.0f, 0.0f)
        );
        normals[o] = n.x;
        normals[o + 1] = n.y;
        normals[o + 2] = n.z;
    }

    env->ReleaseFloatArrayElements(verticesArr, verts, JNI_ABORT);
    env->ReleaseIntArrayElements(indicesArr, indices, JNI_ABORT);

    if (env->ExceptionCheck()) {
        return nullptr;
    }
    jfloatArray outArr = env->NewFloatArray(vertLen);
    if (outArr != nullptr && !env->ExceptionCheck()) {
        env->SetFloatArrayRegion(outArr, 0, vertLen, normals.data());
    }
    return outArr;
}

JNIEXPORT jfloat JNICALL
Java_com_logosforgestudios_romodel_nativebridge_NativeMeshEngine_nativeRaycastMesh(
    JNIEnv* env,
    jobject /* thiz */,
    jfloatArray rayOriginArr,
    jfloatArray rayDirArr,
    jfloatArray verticesArr,
    jintArray indicesArr
) {
    if (rayOriginArr == nullptr || rayDirArr == nullptr ||
        verticesArr == nullptr || indicesArr == nullptr) {
        return -1.0f;
    }

    const jsize originLen = env->GetArrayLength(rayOriginArr);
    const jsize dirLen = env->GetArrayLength(rayDirArr);
    const jsize vertLen = env->GetArrayLength(verticesArr);
    const jsize idxLen = env->GetArrayLength(indicesArr);

    if (originLen < 3 || dirLen < 3 || vertLen < 9 || (vertLen % 3) != 0 || idxLen < 3) {
        return -1.0f;
    }

    jfloat* originPtr = env->GetFloatArrayElements(rayOriginArr, nullptr);
    jfloat* dirPtr = env->GetFloatArrayElements(rayDirArr, nullptr);
    jfloat* verts = env->GetFloatArrayElements(verticesArr, nullptr);
    jint* indices = env->GetIntArrayElements(indicesArr, nullptr);

    if (originPtr == nullptr || dirPtr == nullptr || verts == nullptr || indices == nullptr) {
        if (originPtr != nullptr) env->ReleaseFloatArrayElements(rayOriginArr, originPtr, JNI_ABORT);
        if (dirPtr != nullptr) env->ReleaseFloatArrayElements(rayDirArr, dirPtr, JNI_ABORT);
        if (verts != nullptr) env->ReleaseFloatArrayElements(verticesArr, verts, JNI_ABORT);
        if (indices != nullptr) env->ReleaseIntArrayElements(indicesArr, indices, JNI_ABORT);
        return -1.0f;
    }

    const romodel::Vec3 rayOrigin(originPtr[0], originPtr[1], originPtr[2]);
    const romodel::Vec3 rawDir(dirPtr[0], dirPtr[1], dirPtr[2]);
    const float rawDirLenSq = romodel::lengthSq(rawDir);

    float closestT = std::numeric_limits<float>::max();
    bool hasHit = false;

    if (rawDirLenSq > 1e-12f) {
        const romodel::Vec3 rayDir = rawDir * (1.0f / std::sqrt(rawDirLenSq));
        const std::size_t vertexCount = static_cast<std::size_t>(vertLen / 3);

        for (jsize i = 0; i + 2 < idxLen; i += 3) {
            const jint i0 = indices[i];
            const jint i1 = indices[i + 1];
            const jint i2 = indices[i + 2];

            if (i0 < 0 || i1 < 0 || i2 < 0 ||
                static_cast<std::size_t>(i0) >= vertexCount ||
                static_cast<std::size_t>(i1) >= vertexCount ||
                static_cast<std::size_t>(i2) >= vertexCount) {
                continue;
            }

            const std::size_t o0 = static_cast<std::size_t>(i0) * 3;
            const std::size_t o1 = static_cast<std::size_t>(i1) * 3;
            const std::size_t o2 = static_cast<std::size_t>(i2) * 3;

            const romodel::Vec3 v0(verts[o0], verts[o0 + 1], verts[o0 + 2]);
            const romodel::Vec3 v1(verts[o1], verts[o1 + 1], verts[o1 + 2]);
            const romodel::Vec3 v2(verts[o2], verts[o2 + 1], verts[o2 + 2]);

            float hitT = 0.0f;
            if (romodel::intersectRayTriangle(rayOrigin, rayDir, v0, v1, v2, hitT)) {
                if (hitT >= 0.0f && hitT < closestT) {
                    closestT = hitT;
                    hasHit = true;
                }
            }
        }
    }

    env->ReleaseFloatArrayElements(rayOriginArr, originPtr, JNI_ABORT);
    env->ReleaseFloatArrayElements(rayDirArr, dirPtr, JNI_ABORT);
    env->ReleaseFloatArrayElements(verticesArr, verts, JNI_ABORT);
    env->ReleaseIntArrayElements(indicesArr, indices, JNI_ABORT);

    return hasHit ? closestT : -1.0f;
}

JNIEXPORT jfloatArray JNICALL
Java_com_logosforgestudios_romodel_nativebridge_NativeMeshEngine_nativeApplySculptBrush(
    JNIEnv* env,
    jobject /* thiz */,
    jfloatArray verticesArr,
    jfloatArray normalsArr,
    jfloatArray hitPosArr,
    jint brushType,
    jfloat radius,
    jfloat strength
) {
    if (verticesArr == nullptr || normalsArr == nullptr || hitPosArr == nullptr) {
        return env->NewFloatArray(0);
    }

    const jsize vertLen = env->GetArrayLength(verticesArr);
    const jsize normLen = env->GetArrayLength(normalsArr);
    const jsize hitLen = env->GetArrayLength(hitPosArr);

    if (vertLen < 3 || (vertLen % 3) != 0 || normLen < vertLen || hitLen < 3) {
        return env->NewFloatArray(0);
    }

    jfloat* verts = env->GetFloatArrayElements(verticesArr, nullptr);
    jfloat* norms = env->GetFloatArrayElements(normalsArr, nullptr);
    jfloat* hitPtr = env->GetFloatArrayElements(hitPosArr, nullptr);

    if (verts == nullptr || norms == nullptr || hitPtr == nullptr) {
        if (verts != nullptr) env->ReleaseFloatArrayElements(verticesArr, verts, JNI_ABORT);
        if (norms != nullptr) env->ReleaseFloatArrayElements(normalsArr, norms, JNI_ABORT);
        if (hitPtr != nullptr) env->ReleaseFloatArrayElements(hitPosArr, hitPtr, JNI_ABORT);
        return env->NewFloatArray(0);
    }

    const std::size_t vertexCount = static_cast<std::size_t>(vertLen / 3);
    std::vector<float> result;
    try {
        result.assign(verts, verts + vertLen);
    } catch (const std::bad_alloc&) {
        env->ReleaseFloatArrayElements(verticesArr, verts, JNI_ABORT);
        env->ReleaseFloatArrayElements(normalsArr, norms, JNI_ABORT);
        env->ReleaseFloatArrayElements(hitPosArr, hitPtr, JNI_ABORT);
        return env->NewFloatArray(0);
    }

    if (radius > 1e-6f && std::fabs(strength) > 1e-7f) {
        const romodel::Vec3 hitPos(hitPtr[0], hitPtr[1], hitPtr[2]);
        const float radiusSq = radius * radius;

        // Gather affected vertices and their smooth cubic falloff weights.
        std::vector<std::size_t> affectedIndices;
        std::vector<float> affectedWeights;
        affectedIndices.reserve(vertexCount / 4 + 16);
        affectedWeights.reserve(vertexCount / 4 + 16);

        romodel::Vec3 weightedPosSum(0.0f, 0.0f, 0.0f);
        romodel::Vec3 weightedNormSum(0.0f, 0.0f, 0.0f);
        float totalWeight = 0.0f;

        for (std::size_t v = 0; v < vertexCount; ++v) {
            const std::size_t o = v * 3;
            const romodel::Vec3 pos(verts[o], verts[o + 1], verts[o + 2]);
            const float dSq = romodel::lengthSq(pos - hitPos);
            if (dSq >= radiusSq) {
                continue;
            }
            const float dist = std::sqrt(dSq);
            const float w = romodel::smoothCubicFalloff(dist, radius);
            if (w <= 0.0f) {
                continue;
            }

            affectedIndices.push_back(v);
            affectedWeights.push_back(w);

            const romodel::Vec3 n(norms[o], norms[o + 1], norms[o + 2]);
            weightedPosSum += pos * w;
            weightedNormSum += n * w;
            totalWeight += w;
        }

        if (!affectedIndices.empty() && totalWeight > 1e-6f) {
            const romodel::Vec3 planeCenter = weightedPosSum / totalWeight;
            const romodel::Vec3 avgNormal = romodel::normalizeOrFallback(
                weightedNormSum,
                romodel::Vec3(0.0f, 1.0f, 0.0f)
            );

            const std::size_t affectedCount = affectedIndices.size();

            switch (brushType) {
                case romodel::kBrushGrab: {
                    for (std::size_t i = 0; i < affectedCount; ++i) {
                        const std::size_t o = affectedIndices[i] * 3;
                        const float delta = strength * affectedWeights[i];
                        result[o] += avgNormal.x * delta;
                        result[o + 1] += avgNormal.y * delta;
                        result[o + 2] += avgNormal.z * delta;
                    }
                    break;
                }

                case romodel::kBrushInflate: {
                    for (std::size_t i = 0; i < affectedCount; ++i) {
                        const std::size_t o = affectedIndices[i] * 3;
                        const romodel::Vec3 n = romodel::normalizeOrFallback(
                            romodel::Vec3(norms[o], norms[o + 1], norms[o + 2]),
                            avgNormal
                        );
                        const float delta = strength * affectedWeights[i];
                        result[o] += n.x * delta;
                        result[o + 1] += n.y * delta;
                        result[o + 2] += n.z * delta;
                    }
                    break;
                }

                case romodel::kBrushSmooth: {
                    const float neighborRadius = std::max(radius * 0.65f, 1e-4f);
                    const float neighborRadiusSq = neighborRadius * neighborRadius;
                    const float invCell = 1.0f / neighborRadius;

                    auto cellKey = [](int64_t cx, int64_t cy, int64_t cz) -> uint64_t {
                        return (static_cast<uint64_t>(cx) * 73856093ULL) ^
                               (static_cast<uint64_t>(cy) * 19349663ULL) ^
                               (static_cast<uint64_t>(cz) * 83492791ULL);
                    };

                    std::unordered_map<uint64_t, std::vector<std::size_t>> grid;
                    grid.reserve(affectedCount);
                    for (std::size_t i = 0; i < affectedCount; ++i) {
                        const std::size_t oi = affectedIndices[i] * 3;
                        const int64_t cx = static_cast<int64_t>(std::floor(verts[oi] * invCell));
                        const int64_t cy = static_cast<int64_t>(std::floor(verts[oi + 1] * invCell));
                        const int64_t cz = static_cast<int64_t>(std::floor(verts[oi + 2] * invCell));
                        grid[cellKey(cx, cy, cz)].push_back(i);
                    }

                    for (std::size_t i = 0; i < affectedCount; ++i) {
                        const std::size_t vi = affectedIndices[i];
                        const std::size_t oi = vi * 3;
                        const romodel::Vec3 pi(verts[oi], verts[oi + 1], verts[oi + 2]);
                        const int64_t cx = static_cast<int64_t>(std::floor(pi.x * invCell));
                        const int64_t cy = static_cast<int64_t>(std::floor(pi.y * invCell));
                        const int64_t cz = static_cast<int64_t>(std::floor(pi.z * invCell));

                        romodel::Vec3 avgPos(0.0f, 0.0f, 0.0f);
                        float nWeightSum = 0.0f;

                        for (int64_t dx = -1; dx <= 1; ++dx) {
                            for (int64_t dy = -1; dy <= 1; ++dy) {
                                for (int64_t dz = -1; dz <= 1; ++dz) {
                                    auto it = grid.find(cellKey(cx + dx, cy + dy, cz + dz));
                                    if (it == grid.end()) continue;
                                    for (const std::size_t j : it->second) {
                                        if (i == j) continue;
                                        const std::size_t oj = affectedIndices[j] * 3;
                                        const romodel::Vec3 pj(verts[oj], verts[oj + 1], verts[oj + 2]);
                                        const float dSq = romodel::lengthSq(pj - pi);
                                        if (dSq < neighborRadiusSq) {
                                            const float nw = romodel::smoothCubicFalloff(
                                                std::sqrt(dSq),
                                                neighborRadius
                                            );
                                            avgPos += pj * nw;
                                            nWeightSum += nw;
                                        }
                                    }
                                }
                            }
                        }

                        const romodel::Vec3 target =
                            (nWeightSum > 1e-6f) ? (avgPos / nWeightSum) : planeCenter;
                        const float blend = romodel::clampf(
                            std::fabs(strength) * affectedWeights[i],
                            0.0f,
                            1.0f
                        );
                        const romodel::Vec3 smoothed = pi + (target - pi) * blend;
                        result[oi] = smoothed.x;
                        result[oi + 1] = smoothed.y;
                        result[oi + 2] = smoothed.z;
                    }
                    break;
                }

                case romodel::kBrushCrease: {
                    for (std::size_t i = 0; i < affectedCount; ++i) {
                        const std::size_t o = affectedIndices[i] * 3;
                        const float w = affectedWeights[i];
                        const romodel::Vec3 pos(verts[o], verts[o + 1], verts[o + 2]);
                        const romodel::Vec3 n = romodel::normalizeOrFallback(
                            romodel::Vec3(norms[o], norms[o + 1], norms[o + 2]),
                            avgNormal
                        );

                        // Pinch tangentially toward brush center and carve along inward normal.
                        const romodel::Vec3 toCenter = hitPos - pos;
                        const romodel::Vec3 tangentPinch = toCenter - n * romodel::dot(toCenter, n);
                        const float pinchFactor = romodel::clampf(strength * w * 0.35f, -0.5f, 0.5f);
                        const romodel::Vec3 updated =
                            pos + tangentPinch * pinchFactor - n * (strength * w * 0.5f);

                        result[o] = updated.x;
                        result[o + 1] = updated.y;
                        result[o + 2] = updated.z;
                    }
                    break;
                }

                case romodel::kBrushFlatten: {
                    for (std::size_t i = 0; i < affectedCount; ++i) {
                        const std::size_t o = affectedIndices[i] * 3;
                        const romodel::Vec3 pos(verts[o], verts[o + 1], verts[o + 2]);
                        const float signedDist = romodel::dot(pos - planeCenter, avgNormal);
                        const float factor = romodel::clampf(
                            std::fabs(strength) * affectedWeights[i],
                            0.0f,
                            1.0f
                        );
                        const romodel::Vec3 flattened = pos - avgNormal * (signedDist * factor);
                        result[o] = flattened.x;
                        result[o + 1] = flattened.y;
                        result[o + 2] = flattened.z;
                    }
                    break;
                }

                default:
                    break;
            }
        }
    }

    env->ReleaseFloatArrayElements(verticesArr, verts, JNI_ABORT);
    env->ReleaseFloatArrayElements(normalsArr, norms, JNI_ABORT);
    env->ReleaseFloatArrayElements(hitPosArr, hitPtr, JNI_ABORT);

    if (env->ExceptionCheck()) {
        return nullptr;
    }
    jfloatArray outArr = env->NewFloatArray(vertLen);
    if (outArr != nullptr && !env->ExceptionCheck()) {
        env->SetFloatArrayRegion(outArr, 0, vertLen, result.data());
    }
    return outArr;
}

}  // extern "C"
