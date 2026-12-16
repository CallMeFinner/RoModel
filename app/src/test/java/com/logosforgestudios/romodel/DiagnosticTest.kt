package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.io.ProjectStorage
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.mesh.MeshOperations
import com.logosforgestudios.romodel.engine.mesh.PartPreset
import com.logosforgestudios.romodel.engine.mesh.PrimitiveGenerator
import com.logosforgestudios.romodel.engine.mesh.ScalpTools
import com.logosforgestudios.romodel.engine.mesh.SculptTools
import com.logosforgestudios.romodel.engine.scene.MeshData
import com.logosforgestudios.romodel.engine.scene.ProjectMetadata
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.SculptBrush
import com.logosforgestudios.romodel.engine.scene.SculptFalloff
import com.logosforgestudios.romodel.engine.scene.StudioScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class DiagnosticTest {

    @Test
    fun diagnosticRepeatedAlternatingBrushesNeverTearWeldOrProduceNonFinite() {
        val cube = MeshOperations.subdivideSimple(PrimitiveGenerator.createCube(1f))
        val weldIds = SculptTools.weldGroupIds(cube.vertices)
        var mesh = cube
        repeat(3) { round ->
            for (brush in SculptBrush.entries) {
                mesh = MeshOperations.applySculptStroke(
                    mesh = mesh,
                    localHit = Vec3(0.3f - round * 0.1f, 0.25f, 0.5f),
                    brush = brush,
                    radius = 0.75f,
                    strength = 0.35f,
                    invert = round == 2,
                    dragDelta = Vec3(0.15f, -0.05f, 0.2f)
                )
                assertWelded(mesh, weldIds, "round $round brush $brush")
                assertAllFinite(mesh, "round $round brush $brush")
            }
        }
    }

    @Test
    fun diagnosticFullXyzSymmetryKeepsWeld() {
        val cube = MeshOperations.subdivideSimple(PrimitiveGenerator.createCube(1f))
        val weldIds = SculptTools.weldGroupIds(cube.vertices)
        for (brush in listOf(SculptBrush.CLAY, SculptBrush.GRAB, SculptBrush.SMOOTH, SculptBrush.INFLATE)) {
            val sculpted = MeshOperations.applySculptStroke(
                mesh = cube,
                localHit = Vec3(0.25f, 0.2f, 0.5f),
                brush = brush,
                radius = 0.55f,
                strength = 0.3f,
                symmetryX = true,
                symmetryY = true,
                symmetryZ = true,
                symmetryCenter = SculptTools.boundsCenter(cube),
                dragDelta = Vec3(0.1f, 0.1f, 0.1f)
            )
            assertWelded(sculpted, weldIds, "xyz symmetry brush $brush")
            assertAllFinite(sculpted, "xyz symmetry brush $brush")
        }
    }

    @Test
    fun diagnosticWeldGroupingQuantizationAndValueSyncModes() {
        val vertices = floatArrayOf(
            0f, 0f, 0f,
            0.00004f, 0f, 0f,
            0.00006f, 0f, 0f,
            1f, 0f, 0f
        )
        val ids = SculptTools.weldGroupIds(vertices)
        assertEquals("copies within 0.1mm quantization must share a weld group", ids[0], ids[1])
        assertTrue("vertex past quantization step must be its own group", ids[2] != ids[0])
        assertTrue("distant vertex must be its own group", ids[3] != ids[0])
        val maxValues = floatArrayOf(0.2f, 0.9f, 0.4f, 0.1f)
        SculptTools.syncCoincidentValues(vertices, maxValues, 1)
        assertEquals("add sync must take max across copies", 0.9f, maxValues[0], 0.0001f)
        assertEquals("add sync must write max to every copy", 0.9f, maxValues[1], 0.0001f)
        assertEquals("add sync must not touch other groups", 0.4f, maxValues[2], 0.0001f)
        val minValues = floatArrayOf(0.2f, 0.9f, 0.4f, 0.1f)
        SculptTools.syncCoincidentValues(vertices, minValues, -1)
        assertEquals("subtract sync must take min across copies", 0.2f, minValues[1], 0.0001f)
        val avgValues = floatArrayOf(0.2f, 0.8f, 0.4f, 0.1f)
        SculptTools.syncCoincidentValues(vertices, avgValues, 0)
        assertEquals("blur sync must average copies", 0.5f, avgValues[0], 0.0001f)
        assertEquals("blur sync must write average to every copy", 0.5f, avgValues[1], 0.0001f)
    }

    @Test
    fun diagnosticFrontFaceThresholdBoundaryAndDegenerateNormals() {
        val ref = Vec3(0f, 0f, 1f)
        val silhouetteX = sqrt(1f - 0.199f * 0.199f)
        assertTrue(
            "normal just inside -0.2 dot threshold must stay paintable at silhouette",
            SculptTools.isFrontFacing(silhouetteX, 0f, -0.199f, ref)
        )
        val boundaryX = sqrt(1f - 0.21f * 0.21f)
        assertTrue(
            "normal past -0.2 dot threshold must be treated as back-facing",
            !SculptTools.isFrontFacing(boundaryX, 0f, -0.21f, ref)
        )
        assertTrue(
            "zero normal must fail open instead of blocking the brush",
            SculptTools.isFrontFacing(0f, 0f, 0f, ref)
        )
        assertTrue(
            "non-finite normal must fail open instead of blocking the brush",
            SculptTools.isFrontFacing(Float.NaN, 0f, 0f, ref)
        )
        assertTrue(
            "zero reference normal must fail open instead of blocking the brush",
            SculptTools.isFrontFacing(0f, 0f, -1f, Vec3.ZERO)
        )
    }

    @Test
    fun diagnosticThinShellBackSideUntouchedByRepresentativeBrushes() {
        val mesh = thinShellMesh()
        for (brush in SculptBrush.entries) {
            val sculpted = MeshOperations.applySculptStroke(
                mesh = mesh,
                localHit = Vec3(0.5f, 0.5f, 0.05f),
                brush = brush,
                radius = 1.5f,
                strength = 0.3f,
                dragDelta = Vec3(0f, 0f, 0.2f)
            )
            for (v in 4 until 8) {
                for (axis in 0 until 3) {
                    assertEquals(
                        "brush $brush moved back-shell vertex $v axis $axis through the front face",
                        mesh.vertices[v * 3 + axis],
                        sculpted.vertices[v * 3 + axis],
                        0.00001f
                    )
                }
            }
        }
    }

    @Test
    fun diagnosticMaskPaintSubtractBlurSyncCoincidentCopies() {
        val mesh = coincidentPairMesh()
        val painted = ScalpTools.paintDensity(mesh, Vec3(0.5f, 0.33f, 0f), 2f, 1f, subtract = false)
        for (v in 0 until 3) {
            assertEquals(
                "painted mask diverged between coincident copies at vertex $v",
                painted.hairDensity!![v],
                painted.hairDensity!![v + 3],
                0.00001f
            )
        }
        val full = mesh.copy(hairDensity = FloatArray(6) { 1f })
        val erased = ScalpTools.paintDensity(full, Vec3(0.5f, 0.33f, 0f), 2f, 1f, subtract = true)
        for (v in 0 until 3) {
            assertEquals(
                "subtracted mask diverged between coincident copies at vertex $v",
                erased.hairDensity!![v],
                erased.hairDensity!![v + 3],
                0.00001f
            )
        }
        val spiked = mesh.copy(hairDensity = floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f))
        val blurred = ScalpTools.blurDensity(spiked, Vec3(0.5f, 0.33f, 0f), 2f, 1f)
        for (v in 0 until 3) {
            assertEquals(
                "blurred mask diverged between coincident copies at vertex $v",
                blurred.hairDensity!![v],
                blurred.hairDensity!![v + 3],
                0.00001f
            )
        }
    }

    @Test
    fun diagnosticDoubleSubdividePreservesMaskSizeRangeAndCopySync() {
        val cube = PrimitiveGenerator.createCube(1f)
        val masked = cube.copy(
            hairDensity = FloatArray(cube.vertexCount) { i -> (i % 5) / 4f }
        )
        val once = MeshOperations.subdivideSimple(masked)
        val twice = MeshOperations.subdivideSimple(once)
        assertEquals("double subdivide triangle count", masked.triangleCount * 16, twice.triangleCount)
        assertNotNull("mask lost after double subdivide", twice.hairDensity)
        assertEquals(
            "mask size must match vertex count after double subdivide",
            twice.vertexCount,
            twice.hairDensity!!.size
        )
        assertTrue(
            "mask values escaped 0..1 after double subdivide",
            twice.hairDensity!!.all { it.isFinite() && it in 0f..1f }
        )
        val weldIds = SculptTools.weldGroupIds(twice.vertices)
        for (v in 0 until twice.vertexCount) {
            assertEquals(
                "mask diverged between coincident copies after subdivide at vertex $v",
                twice.hairDensity!![weldIds[v]],
                twice.hairDensity!![v],
                0.00001f
            )
        }
    }

    @Test
    fun diagnosticMaskRoundTripsAfterPaintAndSubdivide() {
        val cube = MeshOperations.subdivideSimple(PrimitiveGenerator.createCube(1f))
        val painted = ScalpTools.paintDensity(cube, Vec3(0f, 0f, 0.5f), 0.8f, 1f, subtract = false)
        val scene = StudioScene(
            metadata = ProjectMetadata(id = "diagnostic_mask", name = "Diagnostic Mask"),
            nodes = listOf(SceneNode(id = "cube", name = "Cube", mesh = painted))
        )
        val restored = ProjectStorage.deserializeSceneFromJson(
            ProjectStorage.serializeSceneToJson(scene),
            fallbackId = "diagnostic_mask"
        )
        val restoredMesh = restored.nodes.first().mesh
        assertNotNull("mesh lost in project round-trip", restoredMesh)
        assertNotNull("mask lost in project round-trip", restoredMesh!!.hairDensity)
        assertEquals(
            "mask size changed in project round-trip",
            painted.hairDensity!!.size,
            restoredMesh.hairDensity!!.size
        )
        for (i in painted.hairDensity!!.indices) {
            assertEquals(
                "mask value $i changed in project round-trip",
                painted.hairDensity!![i],
                restoredMesh.hairDensity!![i],
                0.0001f
            )
        }
    }

    @Test
    fun diagnosticPartOffsetNonFiniteAndDegenerateInputsStayFinite() {
        assertEquals("NaN diagonal must give zero offset", 0f, ScalpTools.partOffset(Float.NaN, 1f), 0.0001f)
        assertEquals(
            "infinite diagonal must give zero offset",
            0f,
            ScalpTools.partOffset(Float.POSITIVE_INFINITY, 1f),
            0.0001f
        )
        assertEquals(
            "negative infinite diagonal must give zero offset",
            0f,
            ScalpTools.partOffset(Float.NEGATIVE_INFINITY, 1f),
            0.0001f
        )
        assertEquals("NaN scale must give zero offset", 0f, ScalpTools.partOffset(4f, Float.NaN), 0.0001f)
        assertEquals(
            "infinite scale must give zero offset",
            0f,
            ScalpTools.partOffset(4f, Float.POSITIVE_INFINITY),
            0.0001f
        )
        assertTrue("zero diagonal offset must stay finite", ScalpTools.partOffset(0f, 1f).isFinite())
        assertTrue("negative diagonal offset must stay finite", ScalpTools.partOffset(-4f, 1f).isFinite())
        assertTrue("negative scale offset must stay finite", ScalpTools.partOffset(4f, -2f).isFinite())
        assertEquals("negative scale must clamp to zero offset", 0f, ScalpTools.partOffset(4f, -2f), 0.0001f)
        for (preset in PartPreset.entries) {
            val offset = ScalpTools.partOffset(2f, preset.defaultOffsetScale)
            assertTrue("preset $preset offset must be finite and positive", offset.isFinite() && offset > 0f)
        }
    }

    @Test
    fun diagnosticBrushPresetsFiniteOrderedAndComplete() {
        val presets = SculptBrush.entries.associateWith { SculptTools.presetFor(it) }
        assertEquals("every brush must have a preset", SculptBrush.entries.size, presets.size)
        for ((brush, preset) in presets) {
            assertTrue("preset $brush radius must be finite and positive", preset.radius.isFinite() && preset.radius > 0f)
            assertTrue(
                "preset $brush strength must be finite and positive",
                preset.strength.isFinite() && preset.strength > 0f
            )
        }
        val largestRadius = presets.values.maxOf { it.radius }
        assertEquals("grab must keep the largest preset radius", largestRadius, presets.getValue(SculptBrush.GRAB).radius, 0.0001f)
        val smallestRadius = presets.values.minOf { it.radius }
        assertEquals(
            "crease must keep the smallest preset radius",
            smallestRadius,
            presets.getValue(SculptBrush.CREASE).radius,
            0.0001f
        )
        assertEquals(SculptFalloff.SHARP, presets.getValue(SculptBrush.PINCH).falloff)
        assertEquals(SculptFalloff.SHARP, presets.getValue(SculptBrush.CREASE).falloff)
        assertEquals(SculptFalloff.CONSTANT, presets.getValue(SculptBrush.FLATTEN).falloff)
    }

    @Test
    fun diagnosticCursorProjectionGuardsClampsAndMonotonicity() {
        assertEquals("zero radius cursor must be zero", 0f, SculptTools.projectedBrushRadiusPx(0f, 5f, 60f, 1000f), 0.0001f)
        assertEquals(
            "negative radius cursor must be zero",
            0f,
            SculptTools.projectedBrushRadiusPx(-1f, 5f, 60f, 1000f),
            0.0001f
        )
        assertEquals(
            "zero distance cursor must be zero instead of dividing by zero",
            0f,
            SculptTools.projectedBrushRadiusPx(1f, 0f, 60f, 1000f),
            0.0001f
        )
        assertEquals(
            "negative distance cursor must be zero",
            0f,
            SculptTools.projectedBrushRadiusPx(1f, -5f, 60f, 1000f),
            0.0001f
        )
        assertEquals(
            "zero viewport cursor must be zero",
            0f,
            SculptTools.projectedBrushRadiusPx(1f, 5f, 60f, 0f),
            0.0001f
        )
        assertEquals(
            "fov below range must clamp to 10 degrees",
            SculptTools.projectedBrushRadiusPx(1f, 5f, 10f, 1000f),
            SculptTools.projectedBrushRadiusPx(1f, 5f, 1f, 1000f),
            0.0001f
        )
        assertEquals(
            "fov above range must clamp to 120 degrees",
            SculptTools.projectedBrushRadiusPx(1f, 5f, 120f, 1000f),
            SculptTools.projectedBrushRadiusPx(1f, 5f, 999f, 1000f),
            0.0001f
        )
        val near = SculptTools.projectedBrushRadiusPx(0.5f, 2f, 60f, 1000f)
        val far = SculptTools.projectedBrushRadiusPx(0.5f, 8f, 60f, 1000f)
        assertTrue("cursor must shrink with distance: near=$near far=$far", near > far && far > 0f)
        val small = SculptTools.projectedBrushRadiusPx(0.25f, 4f, 60f, 1000f)
        val large = SculptTools.projectedBrushRadiusPx(1f, 4f, 60f, 1000f)
        assertTrue("cursor must grow with brush radius: small=$small large=$large", large > small)
        val huge = SculptTools.projectedBrushRadiusPx(1000f, 1f, 60f, 1000f)
        assertTrue("huge brush cursor projection must stay finite", huge.isFinite() && huge > 0f)
    }

    @Test
    fun diagnosticSeparatePartCountsIndicesAndFiniteOffset() {
        val cube = PrimitiveGenerator.createCube(1f)
        val allFaces = (0 until cube.triangleCount).toSet()
        val whole = ScalpTools.extractSubMesh(cube, allFaces, ScalpTools.partOffset(1.732f, 1f))
        assertNotNull("separating every face must produce a part", whole)
        assertEquals("separated part triangle count", cube.triangleCount, whole!!.triangleCount)
        assertTrue(
            "separated part indices must stay inside its vertex range",
            whole.indices.all { it in 0 until whole.vertexCount }
        )
        assertAllFinite(whole, "separated whole cube")
        val mixed = ScalpTools.extractSubMesh(cube, setOf(0, 1, 999, -1), 0.02f)
        assertNotNull("valid faces mixed with invalid ids must still separate", mixed)
        assertEquals("invalid face ids must be ignored on separate", 2, mixed!!.triangleCount)
        assertTrue(
            "mixed separate indices must stay inside its vertex range",
            mixed.indices.all { it in 0 until mixed.vertexCount }
        )
        for (preset in PartPreset.entries) {
            val offset = ScalpTools.partOffset(1.732f, preset.defaultOffsetScale)
            val part = ScalpTools.extractSubMesh(cube, setOf(0, 1), offset)
            assertNotNull("preset $preset separate must produce a part", part)
            assertAllFinite(part!!, "preset $preset separate")
            assertTrue(
                "preset $preset separated mask must start full",
                part.hairDensity!!.all { it == 1f }
            )
        }
    }

    private fun assertWelded(mesh: MeshData, weldIds: IntArray, label: String) {
        assertEquals("$label changed vertex count", weldIds.size, mesh.vertexCount)
        for (v in 0 until mesh.vertexCount) {
            val rep = weldIds[v]
            for (axis in 0 until 3) {
                assertEquals(
                    "$label tore vertex $v axis $axis from weld rep $rep",
                    mesh.vertices[rep * 3 + axis],
                    mesh.vertices[v * 3 + axis],
                    0.00001f
                )
            }
        }
    }

    private fun assertAllFinite(mesh: MeshData, label: String) {
        assertTrue("$label produced non-finite vertices", mesh.vertices.all { it.isFinite() })
        assertTrue("$label produced non-finite normals", mesh.normals.all { it.isFinite() })
    }

    private fun thinShellMesh(): MeshData = MeshData(
        vertices = floatArrayOf(
            0f, 0f, 0.05f, 1f, 0f, 0.05f, 1f, 1f, 0.05f, 0f, 1f, 0.05f,
            0f, 0f, -0.05f, 1f, 0f, -0.05f, 1f, 1f, -0.05f, 0f, 1f, -0.05f
        ),
        normals = floatArrayOf(
            0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f,
            0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f
        ),
        uvs = FloatArray(16),
        indices = intArrayOf(0, 1, 2, 0, 2, 3, 4, 6, 5, 4, 7, 6)
    )

    private fun coincidentPairMesh(): MeshData = MeshData(
        vertices = floatArrayOf(
            0f, 0f, 0f, 1f, 0f, 0f, 0.5f, 1f, 0f,
            0f, 0f, 0f, 1f, 0f, 0f, 0.5f, 1f, 0f
        ),
        normals = floatArrayOf(
            0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f,
            0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f
        ),
        uvs = FloatArray(12),
        indices = intArrayOf(0, 1, 2, 3, 5, 4)
    )
}
