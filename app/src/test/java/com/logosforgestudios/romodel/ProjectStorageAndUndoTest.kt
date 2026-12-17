package com.logosforgestudios.romodel

import com.logosforgestudios.romodel.engine.io.ProjectLoadResult
import com.logosforgestudios.romodel.engine.io.ProjectStorage
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.EnvironmentPreset
import com.logosforgestudios.romodel.engine.scene.FilamentQuality
import com.logosforgestudios.romodel.engine.scene.PostProcessSettings
import com.logosforgestudios.romodel.engine.scene.ProjectMetadata
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.StudioScene
import com.logosforgestudios.romodel.engine.scene.ToneMappingMode
import com.logosforgestudios.romodel.engine.scene.Transform
import com.logosforgestudios.romodel.engine.scene.VfxEmitterRecord
import com.logosforgestudios.romodel.engine.undo.UndoManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ProjectStorageAndUndoTest {

    @Test
    fun serializeRoundTripPreservesPostProcessAndVfxEmitters() {
        val pp = PostProcessSettings(
            enabled = true,
            ambientIntensity = 1.45f,
            environmentPreset = EnvironmentPreset.CYBERPUNK_NEON,
            showSkybox = false,
            toneMapping = ToneMappingMode.FILMIC,
            exposure = 1.35f,
            bloomEnabled = true,
            bloomStrength = 0.42f,
            vignetteEnabled = false,
            fogEnabled = true,
            fogDensity = 0.25f,
            fogColor = floatArrayOf(0.1f, 0.2f, 0.3f),
            hdrQuality = FilamentQuality.HIGH
        )
        val emitters = listOf(
            VfxEmitterRecord(
                id = "vfx-1",
                presetName = "Fire",
                position = Vec3(1.5f, 2.0f, -3.5f),
                attachedNodeId = "node-1",
                isPlaying = true
            ),
            VfxEmitterRecord(
                id = "vfx-2",
                presetName = "Rain",
                position = Vec3(0f, 5.5f, 0f),
                attachedNodeId = null,
                isPlaying = false
            )
        )
        val scene = StudioScene(
            metadata = ProjectMetadata(id = "proj_roundtrip", name = "Test Scene"),
            nodes = listOf(
                SceneNode(
                    id = "node-1",
                    name = "HeroCube",
                    transform = Transform(position = Vec3(2f, 3f, 4f))
                )
            ),
            activeClipId = "clip-1",
            ambientColor = floatArrayOf(0.25f, 0.30f, 0.35f),
            backgroundColor = floatArrayOf(0.16f, 0.17f, 0.19f),
            postProcess = pp,
            vfxEmitters = emitters
        )

        val json = ProjectStorage.serializeSceneToJson(scene)
        val restored = ProjectStorage.deserializeSceneFromJson(json, fallbackId = "proj_roundtrip")

        assertEquals("Test Scene", restored.metadata.name)
        assertEquals(EnvironmentPreset.CYBERPUNK_NEON, restored.postProcess.environmentPreset)
        assertFalse(restored.postProcess.showSkybox)
        assertEquals(ToneMappingMode.FILMIC, restored.postProcess.toneMapping)
        assertEquals(1.35f, restored.postProcess.exposure, 1e-4f)
        assertEquals(0.42f, restored.postProcess.bloomStrength, 1e-4f)
        assertFalse(restored.postProcess.vignetteEnabled)
        assertTrue(restored.postProcess.fogEnabled)
        assertEquals(FilamentQuality.HIGH, restored.postProcess.hdrQuality)
        assertEquals(2, restored.vfxEmitters.size)
        assertEquals("Fire", restored.vfxEmitters[0].presetName)
        assertEquals("node-1", restored.vfxEmitters[0].attachedNodeId)
        assertTrue(restored.vfxEmitters[0].isPlaying)
        assertEquals("Rain", restored.vfxEmitters[1].presetName)
        assertFalse(restored.vfxEmitters[1].isPlaying)
    }

    @Test
    fun corruptFileReturnsCorruptResultWithoutThrowing() {
        val dir = Files.createTempDirectory("romodel_corrupt_test").toFile()
        try {
            val file = File(dir, "broken.romodel")
            ProjectStorage.writeTextAtomically(file, "{not valid json!!!")
            val result = ProjectStorage.loadProjectFromFile(file, "broken")
            assertTrue(result is ProjectLoadResult.Corrupt)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun emptyObjectAndFutureSchemaFilesReturnCorruptResult() {
        val dir = Files.createTempDirectory("romodel_invalid_scene_test").toFile()
        try {
            val emptyFile = File(dir, "empty.romodel")
            ProjectStorage.writeTextAtomically(emptyFile, "{}")
            assertTrue(ProjectStorage.loadProjectFromFile(emptyFile, "empty") is ProjectLoadResult.Corrupt)

            val futureFile = File(dir, "future.romodel")
            ProjectStorage.writeTextAtomically(
                futureFile,
                "{\"format\":\"romodel_scene\",\"schemaVersion\":99," +
                    "\"metadata\":{\"id\":\"future\",\"schemaVersion\":99},\"nodes\":[]}"
            )
            assertTrue(ProjectStorage.loadProjectFromFile(futureFile, "future") is ProjectLoadResult.Corrupt)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun deserializeRejectsMissingOrInvalidSceneEnvelope() {
        assertDeserializeFails("{}")
        assertDeserializeFails(
            "{\"format\":\"other_scene\",\"schemaVersion\":2," +
                "\"metadata\":{\"schemaVersion\":2},\"nodes\":[]}"
        )
        assertDeserializeFails(
            "{\"format\":\"romodel_scene\",\"schemaVersion\":2," +
                "\"metadata\":{\"schemaVersion\":2}}"
        )
        assertDeserializeFails(
            "{\"format\":\"romodel_scene\",\"schemaVersion\":2,\"nodes\":[]}"
        )
        assertDeserializeFails(
            "{\"format\":\"romodel_scene\",\"metadata\":{\"schemaVersion\":99},\"nodes\":[]}"
        )
        assertDeserializeFails(
            "{\"format\":\"romodel_scene\",\"schemaVersion\":\"2\"," +
                "\"metadata\":{\"schemaVersion\":2},\"nodes\":[]}"
        )
        assertDeserializeFails(
            "{\"format\":\"romodel_scene\",\"schemaVersion\":0," +
                "\"metadata\":{\"schemaVersion\":0},\"nodes\":[]}"
        )
    }

    @Test
    fun deserializeAcceptsLegacyFormatAndBlankNodeList() {
        val scene = StudioScene(
            metadata = ProjectMetadata(id = "legacy_format", name = "Legacy Format"),
            nodes = emptyList()
        )
        val legacyJson = ProjectStorage.serializeSceneToJson(scene)
            .replace("\"romodel_scene\"", "\"rublend_scene\"")
        val restored = ProjectStorage.deserializeSceneFromJson(legacyJson, fallbackId = "legacy_format")
        assertEquals("Legacy Format", restored.metadata.name)
        assertEquals(0, restored.nodes.size)
    }

    private fun assertDeserializeFails(json: String) {
        var failed = false
        try {
            ProjectStorage.deserializeSceneFromJson(json, fallbackId = "invalid")
        } catch (_: IllegalArgumentException) {
            failed = true
        }
        assertTrue("expected deserialize to reject: $json", failed)
    }

    @Test
    fun sanitizeIdBlocksPathTraversal() {
        val sanitized = ProjectStorage.sanitizeId("../../etc/passwd")
        assertFalse(sanitized.contains(".."))
        assertFalse(sanitized.contains("/"))
        assertFalse(sanitized.contains("\\"))
    }

    @Test
    fun undoManagerRestoresPostProcessBackgroundVfxAndRespectsLimit() {
        val undo = UndoManager(initialMaxSteps = 6)
        val base = StudioScene(
            metadata = ProjectMetadata(id = "u1", name = "UndoTest"),
            backgroundColor = floatArrayOf(0.1f, 0.1f, 0.1f),
            postProcess = PostProcessSettings(exposure = 1.0f),
            vfxEmitters = emptyList()
        )
        undo.pushSnapshot("Edit Post-FX", base)
        val edited = base.copy(
            backgroundColor = floatArrayOf(0.5f, 0.5f, 0.5f),
            postProcess = PostProcessSettings(exposure = 2.0f),
            vfxEmitters = listOf(VfxEmitterRecord("e1", "Fire"))
        )

        val restored = undo.undo(edited)
        assertNotNull(restored)
        assertEquals(1.0f, restored!!.postProcess.exposure, 1e-4f)
        assertEquals(0.1f, restored.backgroundColor[0], 1e-4f)
        assertEquals(0, restored.vfxEmitters.size)

        val redone = undo.redo(restored)
        assertNotNull(redone)
        assertEquals(2.0f, redone!!.postProcess.exposure, 1e-4f)
        assertEquals(1, redone.vfxEmitters.size)

        undo.setMaxSteps(5)
        for (i in 1..8) {
            undo.pushSnapshot("Step $i", base)
        }
        var count = 0
        var cur = base
        while (undo.canUndo) {
            cur = undo.undo(cur) ?: break
            count++
        }
        assertEquals(5, count)
    }

    @Test
    fun undoManagerCoalescesRapidSliderChanges() {
        val undo = UndoManager()
        val s1 = StudioScene(postProcess = PostProcessSettings(exposure = 1.0f))
        val s2 = StudioScene(postProcess = PostProcessSettings(exposure = 1.2f))
        val s3 = StudioScene(postProcess = PostProcessSettings(exposure = 1.5f))

        undo.pushSnapshot("Edit Post-FX", s1, coalesceWindowMs = 1000L)
        undo.pushSnapshot("Edit Post-FX", s2, coalesceWindowMs = 1000L)
        undo.pushSnapshot("Edit Post-FX", s3, coalesceWindowMs = 1000L)

        val undone = undo.undo(StudioScene(postProcess = PostProcessSettings(exposure = 1.8f)))
        assertNotNull(undone)
        assertEquals(1.0f, undone!!.postProcess.exposure, 1e-4f)
        assertFalse(undo.canUndo)
    }
}
