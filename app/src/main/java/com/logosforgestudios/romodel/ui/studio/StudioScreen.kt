package com.logosforgestudios.romodel.ui.studio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Exposure
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Grid4x4
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.logosforgestudios.romodel.engine.math.AABB
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.math.Vec4
import com.logosforgestudios.romodel.engine.mcp.RoModelMcpServer
import com.logosforgestudios.romodel.engine.mesh.PartPreset
import com.logosforgestudios.romodel.engine.mesh.ScalpPaintMode
import com.logosforgestudios.romodel.engine.render.ViewportRenderer
import com.logosforgestudios.romodel.engine.render.ViewportView
import com.logosforgestudios.romodel.engine.scene.GizmoTool
import com.logosforgestudios.romodel.engine.scene.InteractionMode
import com.logosforgestudios.romodel.engine.scene.SculptBrush
import com.logosforgestudios.romodel.engine.scene.ShadingMode
import com.logosforgestudios.romodel.engine.scene.StudioSettings
import com.logosforgestudios.romodel.engine.vfx.VfxBlendMode
import com.logosforgestudios.romodel.ui.theme.RoModelIcons
import com.logosforgestudios.romodel.ui.theme.isPcMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.tan

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    settings: StudioSettings = StudioSettings(),
    onSettingsChanged: (StudioSettings) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onBackToHub: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val panelSceneKey = state.scene.nodes.map { node ->
        listOf(
            node.id,
            node.name,
            node.type,
            node.parentId,
            node.transform,
            node.visible,
            node.locked,
            node.mesh?.vertexCount,
            node.mesh?.triangleCount,
            node.material,
            node.light,
            node.bone,
            node.metadata
        )
    }
    val panelStateKey = state.copy(
        scene = state.scene.copy(nodes = emptyList()),
        renderFps = 0,
        sceneVersion = 0
    ) to panelSceneKey
    val panelState = remember(panelStateKey) { state.copy(renderFps = 0) }
    val renderer = remember { ViewportRenderer() }
    var showAddDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showMcpDialog by remember { mutableStateOf(false) }
    var showVfxDialog by remember { mutableStateOf(false) }
    val compactWidth = LocalConfiguration.current.screenWidthDp < 600
    var showHierarchy by remember { mutableStateOf(!compactWidth) }
    var showJoystick by remember { mutableStateOf(true) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importModelFromUri(uri)
        }
    }

    LaunchedEffect(settings) {
        viewModel.applySettings(settings)
    }

    LaunchedEffect(Unit) {
        if (compactWidth) viewModel.setInspectorExpanded(false)
    }


    LaunchedEffect(state.statusMessage) {
        if (!state.statusMessage.isNullOrBlank()) {
            delay(3200L)
            viewModel.clearStatusMessage()
        }
    }

    val isEditMode = state.interactionMode == InteractionMode.EDIT_VERTEX ||
        state.interactionMode == InteractionMode.EDIT_EDGE ||
        state.interactionMode == InteractionMode.EDIT_FACE

    val sceneStats = remember(state.scene.nodes, state.sceneVersion) {
        var verts = 0
        var tris = 0
        for (node in state.scene.nodes) {
            if (node.visible && node.mesh != null) {
                verts += node.mesh.vertexCount
                tris += node.mesh.triangleCount
            }
        }
        verts to tris
    }

    val onFrameCamera: () -> Unit = {
        val scene = state.scene
        val selected = state.selectedNodeId?.let { id -> scene.findNode(id) }
        fun collectSubtree(rootId: String): List<com.logosforgestudios.romodel.engine.scene.SceneNode> {
            val result = ArrayList<com.logosforgestudios.romodel.engine.scene.SceneNode>()
            val queue = ArrayDeque<String>()
            queue.add(rootId)
            val visited = HashSet<String>()
            while (queue.isNotEmpty()) {
                val cid = queue.removeFirst()
                if (!visited.add(cid)) continue
                val n = scene.findNode(cid) ?: continue
                result.add(n)
                for (child in scene.getChildren(cid)) {
                    queue.add(child.id)
                }
            }
            return result
        }
        val targetNodes = if (selected != null) {
            collectSubtree(selected.id)
        } else {
            scene.nodes.filter { it.visible && it.type == com.logosforgestudios.romodel.engine.scene.NodeType.MESH }
        }
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        var foundBounds = false
        for (node in targetNodes) {
            val mesh = node.mesh ?: continue
            if (!node.visible || mesh.vertexCount <= 0) continue
            val localAabb = mesh.computeAABB()
            val world = scene.getWorldMatrix(node.id)
            val mn = localAabb.min
            val mx = localAabb.max
            val corners = arrayOf(
                Vec3(mn.x, mn.y, mn.z), Vec3(mx.x, mn.y, mn.z),
                Vec3(mx.x, mx.y, mn.z), Vec3(mn.x, mx.y, mn.z),
                Vec3(mn.x, mn.y, mx.z), Vec3(mx.x, mn.y, mx.z),
                Vec3(mx.x, mx.y, mx.z), Vec3(mn.x, mx.y, mx.z)
            )
            for (c in corners) {
                val wp = world.transformPoint(c)
                if (wp.x < minX) minX = wp.x
                if (wp.y < minY) minY = wp.y
                if (wp.z < minZ) minZ = wp.z
                if (wp.x > maxX) maxX = wp.x
                if (wp.y > maxY) maxY = wp.y
                if (wp.z > maxZ) maxZ = wp.z
                foundBounds = true
            }
        }
        if (foundBounds) {
            renderer.camera.frameAABB(AABB(Vec3(minX, minY, minZ), Vec3(maxX, maxY, maxZ)))
        } else if (selected != null) {
            val wp = scene.getWorldMatrix(selected.id).transformPoint(Vec3.ZERO)
            renderer.camera.frameAABB(AABB(wp - Vec3(0.6f, 0.6f, 0.6f), wp + Vec3(0.6f, 0.6f, 0.6f)))
        } else {
            renderer.camera.reset()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
        ) {
            val totalWidth = maxWidth
            val totalHeight = maxHeight
            val hierarchyWidth = (totalWidth * 0.26f).coerceIn(172.dp, 220.dp)
            val inspectorWidth = (totalWidth * 0.32f).coerceIn(216.dp, 280.dp)
            val timelineHeight = (totalHeight * 0.30f).coerceIn(124.dp, 156.dp)

            Column(modifier = Modifier.fillMaxSize()) {
                StudioTopBar(
                    projectName = state.scene.metadata.name,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    shadingMode = state.shadingMode,
                    showGrid = state.showGrid,
                    showTimeline = state.timelineExpanded,
                    showHierarchy = showHierarchy,
                    showInspector = state.inspectorExpanded,
                    vfxActive = state.vfxEmitters.isNotEmpty(),
                    mcpActive = state.mcpRunning || state.mcpRelayConnected,
                    onBackToHub = onBackToHub,
                    onUndo = { viewModel.undo() },
                    onRedo = { viewModel.redo() },
                    onSelectShading = { viewModel.setShadingMode(it) },
                    onOpenAddDialog = { showAddDialog = true },
                    onOpenVfxDialog = { showVfxDialog = true },
                    onImportModel = { importLauncher.launch(arrayOf("*/*")) },
                    onOpenExportDialog = { showExportDialog = true },
                    onSave = { viewModel.saveProject() },
                    onToggleGrid = { viewModel.toggleGrid() },
                    onOpenMcp = { showMcpDialog = true },
                    onOpenSettings = onOpenSettings,
                    onToggleTimeline = { viewModel.toggleTimeline() },
                    onToggleHierarchy = { showHierarchy = !showHierarchy },
                    onToggleInspector = { viewModel.toggleInspector() },
                    onShowTooltip = { viewModel.showTooltip(it) }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    AnimatedVisibility(
                        visible = showHierarchy,
                        enter = if (isPcMotion()) {
                            fadeIn(tween(90))
                        } else {
                            slideInHorizontally(
                                initialOffsetX = { -it },
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ) + fadeIn(tween(150))
                        },
                        exit = if (isPcMotion()) {
                            fadeOut(tween(70))
                        } else {
                            slideOutHorizontally(
                                targetOffsetX = { -it },
                                animationSpec = tween(180, easing = FastOutSlowInEasing)
                            ) + fadeOut(tween(140))
                        }
                    ) {
                        Surface(
                            modifier = Modifier
                                .width(hierarchyWidth)
                                .fillMaxHeight(),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 1.dp
                        ) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                HierarchyExplorerPanel(
                                    state = panelState,
                                    viewModel = viewModel,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                                VerticalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clipToBounds()
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        ) {
                            val vpWidth = maxWidth
                            val vpHeight = maxHeight
                            val compactHud = vpHeight < 340.dp || vpWidth < 520.dp
                            val joystickSize = if (compactHud) 84.dp else 100.dp
                            val joystickKnob = if (compactHud) 34.dp else 40.dp

                            ViewportView(
                                scene = state.scene,
                                selectedNodeId = state.selectedNodeId,
                                shadingMode = state.shadingMode,
                                interactionMode = state.interactionMode,
                                gizmoTool = state.gizmoTool,
                                showGrid = state.showGrid,
                                renderer = renderer,
                                settings = settings,
                                modifier = Modifier.fillMaxSize(),
                                onFpsUpdate = { viewModel.setRenderFps(it) },
                                onSelectNode = { viewModel.selectNode(it) },
                                onGizmoDrag = { axis, delta, _ ->
                                    viewModel.applyGizmoDelta(axis, delta)?.let { renderer.updateTransientScene(it) }
                                },
                                onGizmoDragEnd = {
                                    viewModel.commitGizmoDrag()?.let { renderer.updateScene(it) }
                                },
                                onSculptStrokeBatch = { _, worldHits -> viewModel.applySculptBatch(worldHits)?.let { renderer.updateScene(it) } },
                                onSculptStrokeEnd = { viewModel.commitSculptStroke() },
                                scalpSelectedFaces = state.scalpSelectedFaces,
                                scalpSelectionNodeId = state.scalpSelectionNodeId,
                                scalpPaintMode = state.scalpPaintMode,
                                brushRadius = if (state.interactionMode == InteractionMode.SCALP) state.scalpBrushRadius else state.sculptRadius
                            )

                            if (state.vfxEmitters.isNotEmpty()) {
                                VfxViewportOverlay(
                                    viewModel = viewModel,
                                    renderer = renderer,
                                    anyPlaying = state.vfxEmitters.any { it.isPlaying },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f, fill = false)
                                    ) {
                                        ModeSelectorPill(
                                            mode = state.interactionMode,
                                            onSelectMode = { viewModel.setInteractionMode(it) }
                                        )


                                        if (settings.showStatsOverlay && !compactHud) {
                                            ViewportStatsChip(
                                                fps = state.renderFps,
                                                vertexCount = sceneStats.first,
                                                triangleCount = sceneStats.second
                                            )
                                        }
                                    }

                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = !state.statusMessage.isNullOrBlank(),
                                        enter = if (isPcMotion()) {
                                            fadeIn(tween(90))
                                        } else {
                                            fadeIn(tween(160)) + slideInVertically { -it }
                                        },
                                        exit = if (isPcMotion()) {
                                            fadeOut(tween(70))
                                        } else {
                                            fadeOut(tween(180)) + slideOutVertically { -it }
                                        }
                                    ) {
                                        StatusToastPill(message = state.statusMessage.orEmpty())
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    FloatingToolRail(
                                        gizmoTool = state.gizmoTool,
                                        snapToGrid = state.snapToGrid,
                                        onSelectGizmo = { viewModel.setGizmoTool(it) },
                                        onToggleSnap = {
                                            onSettingsChanged(settings.copy(snapToGrid = !state.snapToGrid))
                                        },
                                        onShowTooltip = { viewModel.showTooltip(it) },
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .consumeSurfaceTouches()
                                    )

                                    FloatingCameraStrip(
                                        showGrid = state.showGrid,
                                        showJoystick = showJoystick,
                                        postFxActive = state.postProcessSelected ||
                                            (state.inspectorExpanded && state.activeTab == InspectorTab.POST_FX),
                                        onFrameCamera = onFrameCamera,
                                        onResetCamera = { renderer.camera.reset() },
                                        onToggleGrid = { viewModel.toggleGrid() },
                                        onToggleJoystick = { showJoystick = !showJoystick },
                                        onOpenPostFx = { viewModel.selectPostProcess() },
                                        onShowTooltip = { viewModel.showTooltip(it) },
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .consumeSurfaceTouches()
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = showJoystick,
                                        enter = fadeIn(tween(if (isPcMotion()) 90 else 150)),
                                        exit = fadeOut(tween(if (isPcMotion()) 70 else 150))
                                    ) {
                                        RobloxJoystick(
                                            size = joystickSize,
                                            knobSize = joystickKnob,
                                            showVerticalControls = true,
                                            onMoveFrame = { forward, strafe, vertical, dtSec ->
                                                renderer.camera.moveByJoystick(
                                                    forward = forward,
                                                    strafe = strafe,
                                                    vertical = vertical,
                                                    dtSec = dtSec
                                                )
                                            }
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .consumeSurfaceTouches(),
                                        contentAlignment = Alignment.BottomCenter
                                    ) {
                                        if (isEditMode) {
                                            EditModeActionBar(
                                                interactionMode = state.interactionMode,
                                                onSelectSubMode = { viewModel.setInteractionMode(it) },
                                                onMeshOp = { op -> viewModel.runMeshOp(op) },
                                                onShowTooltip = { viewModel.showTooltip(it) }
                                            )
                                        } else if (state.interactionMode == InteractionMode.SCALP) {
                                            ScalpQuickActionBar(
                                                paintMode = state.scalpPaintMode,
                                                subtract = state.scalpSubtract,
                                                blur = state.scalpBlur,
                                                brushRadius = state.scalpBrushRadius,
                                                selectedFaceCount = state.scalpSelectedFaces.size,
                                                partPreset = state.partPreset,
                                                partOffsetScale = state.partOffsetScale,
                                                onCyclePartPreset = {
                                                    val presets = PartPreset.entries
                                                    viewModel.setPartPreset(presets[(state.partPreset.ordinal + 1) % presets.size])
                                                },
                                                onPartOffsetScaleChange = { viewModel.setPartOffsetScale(it) },
                                                onSelectPaintMode = { viewModel.setScalpPaintMode(it) },
                                                onToggleSubtract = { viewModel.setScalpSubtract(!state.scalpSubtract) },
                                                onToggleBlur = { viewModel.setScalpBlur(!state.scalpBlur) },
                                                onBrushRadiusChange = { viewModel.setScalpBrushRadius(it) },
                                                onClear = { viewModel.clearScalpSelection() },
                                                onInvert = { viewModel.invertScalpSelection() },
                                                onSeparate = { viewModel.separateScalpSelection() }
                                            )
                                        } else if (state.interactionMode == InteractionMode.SCULPT) {
                                            SculptQuickActionBar(
                                                brush = state.sculptBrush,
                                                brushRadius = state.sculptRadius,
                                                brushStrength = state.sculptStrength,
                                                invert = state.sculptInvert,
                                                symmetryX = state.sculptSymmetryX,
                                                stabilize = state.sculptStabilize,
                                                lowPoly = (state.selectedNodeId?.let { id ->
                                                    state.scene.findNode(id)?.mesh?.vertexCount
                                                } ?: 0).let { it in 1 until 500 },
                                                onSelectBrush = { viewModel.setSculptBrush(it) },
                                                onBrushRadiusChange = { viewModel.setSculptRadius(it) },
                                                onBrushStrengthChange = { viewModel.setSculptStrength(it) },
                                                onSubdivide = { viewModel.subdivideSelectedForSculpt() },
                                                onToggleInvert = { viewModel.setSculptInvert(!state.sculptInvert) },
                                                onToggleSymmetryX = { viewModel.setSculptSymmetry(x = !state.sculptSymmetryX) },
                                                onToggleStabilize = { viewModel.setSculptStabilize(!state.sculptStabilize) },
                                                onUndo = { viewModel.undo() },
                                                onShowTooltip = { viewModel.showTooltip(it) }
                                            )
                                        } else {
                                            ObjectQuickActionBar(
                                                hasSelection = state.selectedNodeId != null,
                                                onDelete = { viewModel.deleteSelected() },
                                                onAdd = { showAddDialog = true },
                                                onDuplicate = { viewModel.duplicateSelected() },
                                                onShowTooltip = { viewModel.showTooltip(it) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.timelineExpanded,
                            enter = if (isPcMotion()) {
                                fadeIn(tween(90))
                            } else {
                                slideInVertically(
                                    initialOffsetY = { it },
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                ) + fadeIn(tween(150))
                            },
                            exit = if (isPcMotion()) {
                                fadeOut(tween(70))
                            } else {
                                slideOutVertically(
                                    targetOffsetY = { it },
                                    animationSpec = tween(180, easing = FastOutSlowInEasing)
                                ) + fadeOut(tween(140))
                            }
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(timelineHeight)
                                    .consumeSurfaceTouches(),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 2.dp,
                                shadowElevation = 6.dp
                            ) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    )
                                    TimelinePanel(
                                        state = state,
                                        viewModel = viewModel,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = state.inspectorExpanded,
                        enter = if (isPcMotion()) {
                            fadeIn(tween(90))
                        } else {
                            slideInHorizontally(
                                initialOffsetX = { it },
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            ) + fadeIn(tween(150))
                        },
                        exit = if (isPcMotion()) {
                            fadeOut(tween(70))
                        } else {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = tween(180, easing = FastOutSlowInEasing)
                            ) + fadeOut(tween(140))
                        }
                    ) {
                        Surface(
                            modifier = Modifier
                                .width(inspectorWidth)
                                .fillMaxHeight(),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 1.dp
                        ) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                VerticalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                )
                                InspectorPanel(
                                    state = panelState,
                                    viewModel = viewModel,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.loadErrorMessage?.let { errMsg ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissLoadError() },
            title = {
                Text(
                    text = "Project Load Error",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = errMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissLoadError()
                        onBackToHub()
                    }
                ) {
                    Text("Back to Hub")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissLoadError() }) {
                    Text("Dismiss")
                }
            }
        )
    }

    if (showAddDialog) {
        AddObjectDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { typeId -> viewModel.addPrimitive(typeId) },
            onAddCustomPart = { name, shape, width, height, depth, segments, wallThickness ->
                viewModel.addCustomPart(
                    name = name,
                    shape = shape,
                    width = width,
                    height = height,
                    depth = depth,
                    segments = segments,
                    wallThickness = wallThickness
                )
            }
        )
    }

    if (showExportDialog) {
        ExportRenderDialog(
            onDismiss = { showExportDialog = false },
            onExport = { formatId -> viewModel.exportSceneAsync(formatId) },
            onRenderPng = {
                renderer.requestRenderPng { bitmap ->
                    viewModel.saveRenderedBitmap(bitmap)
                }
            }
        )
    }

    if (showVfxDialog) {
        VfxStudioDialog(
            emitters = state.vfxEmitters,
            hasSelection = state.selectedNodeId != null,
            onSpawnPreset = { preset, attach ->
                viewModel.addVfxPreset(presetName = preset, attachToSelected = attach)
            },
            onTogglePlay = { viewModel.toggleVfxEmitterPlay(it) },
            onReplay = { viewModel.replayVfxEmitter(it) },
            onRemove = { viewModel.removeVfxEmitter(it) },
            onClearAll = { viewModel.clearAllVfx() },
            onDismiss = { showVfxDialog = false }
        )
    }

    if (showMcpDialog) {
        McpServerDialog(
            running = state.mcpRunning,
            localUrl = state.mcpUrl,
            relayBaseUrl = state.mcpRelayBaseUrl,
            relayConnected = state.mcpRelayConnected,
            publicUrl = state.mcpPublicUrl,
            requestCount = state.mcpRequestCount,
            lastAction = state.mcpLastAction,
            onToggleLocalServer = { viewModel.toggleMcpServer() },
            onToggleCloudRelay = { urlInput -> viewModel.toggleMcpCloudRelay(urlInput) },
            onRegenerateSession = { viewModel.regenerateMcpSessionCode() },
            onShowMessage = { viewModel.showTooltip(it) },
            onDismiss = { showMcpDialog = false }
        )
    }
}

@Composable
private fun VfxViewportOverlay(
    viewModel: StudioViewModel,
    renderer: ViewportRenderer,
    anyPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    var frameTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(viewModel, anyPlaying) {
        if (!anyPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { nowNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((nowNanos - lastNanos) / 1_000_000_000.0).toFloat()
                    viewModel.updateVfx(dtSec)
                }
                lastNanos = nowNanos
                frameTick++
            }
        }
    }

    Canvas(modifier = modifier) {
        @Suppress("UNUSED_VARIABLE")
        val tick = frameTick
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val cam = renderer.camera
        val aspect = w / h
        val vp = cam.getProjectionMatrix(aspect) * cam.getViewMatrix()
        val eye = cam.getEyePosition()
        val halfFovTan = tan((cam.fovDeg * 0.5f) * (PI / 180.0)).toFloat().coerceAtLeast(0.1f)
        val focalPx = (h * 0.5f) / halfFovTan

        for (emitter in viewModel.vfxManager.allEmitters()) {
            val isAdditive = emitter.template.blendMode == VfxBlendMode.ADDITIVE
            val isRain = emitter.template.name.equals("Rain", ignoreCase = true)
            val particles = emitter.particles
            for (i in 0 until particles.size) {
                val p = particles[i]
                val alpha = p.a.coerceIn(0f, 1f)
                if (alpha <= 0.01f || p.size <= 0.001f) continue

                val clip = vp * Vec4(p.position.x, p.position.y, p.position.z, 1f)
                if (clip.w <= 0.05f) continue
                val invW = 1f / clip.w
                val ndcX = clip.x * invW
                val ndcY = clip.y * invW
                if (ndcX < -1.3f || ndcX > 1.3f || ndcY < -1.3f || ndcY > 1.3f) continue

                val sx = (ndcX + 1f) * 0.5f * w
                val sy = (1f - ndcY) * 0.5f * h
                val dist = eye.distanceTo(p.position).coerceAtLeast(0.25f)
                val radiusPx = ((p.size * focalPx) / dist).coerceIn(1.5f, 96f)

                val r = p.r.coerceIn(0f, 1f)
                val g = p.g.coerceIn(0f, 1f)
                val b = p.b.coerceIn(0f, 1f)

                if (isRain) {
                    val streakLen = (radiusPx * 6.5f).coerceIn(8f, 42f)
                    drawLine(
                        color = Color(r, g, b, alpha * 0.85f),
                        start = Offset(sx, sy - streakLen * 0.5f),
                        end = Offset(sx - streakLen * 0.08f, sy + streakLen * 0.5f),
                        strokeWidth = radiusPx.coerceIn(1.2f, 3.0f),
                        cap = StrokeCap.Round
                    )
                } else if (isAdditive) {

                    drawCircle(
                        color = Color(r, g, b, alpha * 0.22f),
                        radius = radiusPx * 2.1f,
                        center = Offset(sx, sy)
                    )
                    drawCircle(
                        color = Color(r, g, b, alpha * 0.65f),
                        radius = radiusPx * 1.15f,
                        center = Offset(sx, sy)
                    )
                    drawCircle(
                        color = Color(
                            (r + 0.35f).coerceAtMost(1f),
                            (g + 0.35f).coerceAtMost(1f),
                            (b + 0.35f).coerceAtMost(1f),
                            alpha * 0.92f
                        ),
                        radius = radiusPx * 0.52f,
                        center = Offset(sx, sy)
                    )
                } else {

                    drawCircle(
                        color = Color(r, g, b, alpha * 0.26f),
                        radius = radiusPx * 1.45f,
                        center = Offset(sx, sy)
                    )
                    drawCircle(
                        color = Color(r, g, b, alpha * 0.55f),
                        radius = radiusPx * 0.85f,
                        center = Offset(sx, sy)
                    )
                }
            }
        }
    }
}

@Composable
private fun VfxStudioDialog(
    emitters: List<VfxEmitterSummary>,
    hasSelection: Boolean,
    onSpawnPreset: (preset: String, attachToSelected: Boolean) -> Unit,
    onTogglePlay: (String) -> Unit,
    onReplay: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var attachToSelected by remember { mutableStateOf(hasSelection) }
    val presets = listOf(
        Triple("fire", "Fire", "Warm rising flames + glow"),
        Triple("smoke", "Smoke", "Soft drifting smoke plume"),
        Triple("sparkle", "Sparkle", "Golden burst & falling sparks"),
        Triple("explosion", "Explosion", "150-particle radial blast"),
        Triple("rain", "Rain", "Wide overhead weather streaks")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Whatshot,
                contentDescription = "VFX Particle Studio",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "VFX Particle Studio",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Attach to Selected Object",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = attachToSelected && hasSelection,
                        enabled = hasSelection,
                        onCheckedChange = { attachToSelected = it }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { (id, title, desc) ->
                        Surface(
                            onClick = { onSpawnPreset(id, attachToSelected && hasSelection) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Spawn $title",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (emitters.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Active Emitters (${emitters.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(onClick = onClearAll) {
                            Text("Clear All", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    emitters.forEach { em ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = em.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (em.attachedNodeId != null) "Attached • ${if (em.isPlaying) "Playing" else "Paused"}" else if (em.isPlaying) "Playing" else "Paused",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onReplay(em.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Replay Burst",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onTogglePlay(em.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = if (em.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (em.isPlaying) "Pause" else "Play",
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onRemove(em.id) },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Remove",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun McpServerDialog(
    running: Boolean,
    localUrl: String,
    relayBaseUrl: String,
    relayConnected: Boolean,
    publicUrl: String,
    requestCount: Int,
    lastAction: String?,
    onToggleLocalServer: () -> Unit,
    onToggleCloudRelay: (String) -> Unit,
    onRegenerateSession: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var relayInput by remember(relayBaseUrl) { mutableStateOf(relayBaseUrl) }
    var showCustomRelay by remember { mutableStateOf(false) }
    val displayLocalUrl = localUrl.ifBlank {
        "http://${RoModelMcpServer.getLocalIpAddress()}:${RoModelMcpServer.DEFAULT_PORT}/mcp"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (relayConnected) Icons.Rounded.Cloud else Icons.Rounded.SmartToy,
                contentDescription = "RoModel MCP Server",
                tint = if (running || relayConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        title = {
            Text(
                text = "RoModel MCP AI Server",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (relayConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cloud AI Link (Claude & ChatGPT)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (relayConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (relayConnected) {
                                        "Live • Calls: $requestCount"
                                    } else {
                                        "Flip ON and paste link into Claude or ChatGPT"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = relayConnected,
                                onCheckedChange = { onToggleCloudRelay(relayInput) }
                            )
                        }

                        if (publicUrl.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "YOUR PRIVATE MCP URL",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = publicUrl,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(publicUrl))
                                        onShowMessage("Copied MCP URL for Claude / ChatGPT")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy URL")
                                }
                                OutlinedButton(
                                    onClick = onRegenerateSession
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "New Code",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("New")
                                }
                            }
                        }

                        TextButton(
                            onClick = { showCustomRelay = !showCustomRelay },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text(
                                text = if (showCustomRelay) "Hide Custom Relay Server" else "Advanced: Custom Relay Server",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }

                        if (showCustomRelay) {
                            OutlinedTextField(
                                value = relayInput,
                                onValueChange = { relayInput = it },
                                label = { Text("Relay Worker URL") },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }


                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Local Wi-Fi / ADB (Cursor / CLI)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (running) "Active • ${lastAction ?: "Ready"}" else "Port ${RoModelMcpServer.DEFAULT_PORT}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = running,
                                onCheckedChange = { onToggleLocalServer() }
                            )
                        }
                        Text(
                            text = displayLocalUrl,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                val config = RoModelMcpServer.buildClientConfigJson(displayLocalUrl)
                                clipboard.setText(AnnotatedString(config))
                                onShowMessage("Copied local MCP JSON config")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Local JSON Config")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StudioTooltipIconButton(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    enabled: Boolean = true,
    useSecondaryAccent: Boolean = false,
    tintOverride: Color? = null,
    containerOverride: Color? = null,
    sizeDp: Int = 34,
    iconSizeDp: Int = 18,
    onClick: () -> Unit,
    onShowTooltip: (String) -> Unit
) {
    val activeBg = when {
        containerOverride != null -> containerOverride
        useSecondaryAccent -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val activeFg = when {
        tintOverride != null -> tintOverride
        useSecondaryAccent -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val bg by animateColorAsState(
        targetValue = when {
            active -> activeBg
            containerOverride != null -> containerOverride
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(if (isPcMotion()) 70 else 300),
        label = "tipBtnBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
            active -> activeFg
            tintOverride != null -> tintOverride
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(if (isPcMotion()) 70 else 300),
        label = "tipBtnFg"
    )
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = bg,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(11.dp))
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = { onShowTooltip(label) }
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(iconSizeDp.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StudioTopBar(
    projectName: String,
    canUndo: Boolean,
    canRedo: Boolean,
    shadingMode: ShadingMode,
    showGrid: Boolean,
    showTimeline: Boolean,
    showHierarchy: Boolean,
    showInspector: Boolean,
    vfxActive: Boolean,
    mcpActive: Boolean,
    onBackToHub: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSelectShading: (ShadingMode) -> Unit,
    onOpenAddDialog: () -> Unit,
    onOpenVfxDialog: () -> Unit,
    onImportModel: () -> Unit,
    onOpenExportDialog: () -> Unit,
    onSave: () -> Unit,
    onToggleGrid: () -> Unit,
    onOpenMcp: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleTimeline: () -> Unit,
    onToggleHierarchy: () -> Unit,
    onToggleInspector: () -> Unit,
    onShowTooltip: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StudioTooltipIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    label = "Back to Hub",
                    containerOverride = Color.Transparent,
                    tintOverride = MaterialTheme.colorScheme.onSurface,
                    sizeDp = 34,
                    iconSizeDp = 20,
                    onClick = onBackToHub,
                    onShowTooltip = onShowTooltip
                )

                Text(
                    text = projectName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .widthIn(max = 160.dp)
                        .padding(end = 2.dp)
                )

                VerticalDivider(
                    modifier = Modifier.height(22.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )

                StudioTooltipIconButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = "Undo",
                    enabled = canUndo,
                    containerOverride = Color.Transparent,
                    tintOverride = MaterialTheme.colorScheme.onSurface,
                    iconSizeDp = 20,
                    onClick = onUndo,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    label = "Redo",
                    enabled = canRedo,
                    containerOverride = Color.Transparent,
                    tintOverride = MaterialTheme.colorScheme.onSurface,
                    iconSizeDp = 20,
                    onClick = onRedo,
                    onShowTooltip = onShowTooltip
                )

                VerticalDivider(
                    modifier = Modifier.height(22.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )


                ShadingSegmentedIcons(
                    selected = shadingMode,
                    onSelect = onSelectShading,
                    onShowTooltip = onShowTooltip
                )

                VerticalDivider(
                    modifier = Modifier.height(22.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )


                StudioTooltipIconButton(
                    icon = Icons.Rounded.Add,
                    label = "Add Object",
                    active = true,
                    iconSizeDp = 20,
                    onClick = onOpenAddDialog,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.Rounded.Whatshot,
                    label = "VFX Particles (Fire, Smoke, Sparkle, Explosion, Rain)",
                    active = vfxActive,
                    useSecondaryAccent = true,
                    iconSizeDp = 19,
                    onClick = onOpenVfxDialog,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.Rounded.FileUpload,
                    label = "Import 3D Model (.obj, .stl, .glb, .rbxm)",
                    tintOverride = MaterialTheme.colorScheme.primary,
                    iconSizeDp = 19,
                    onClick = onImportModel,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.Rounded.FileDownload,
                    label = "Export / Render",
                    tintOverride = MaterialTheme.colorScheme.secondary,
                    iconSizeDp = 19,
                    onClick = onOpenExportDialog,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.Rounded.Save,
                    label = "Save Project",
                    tintOverride = MaterialTheme.colorScheme.tertiary,
                    iconSizeDp = 19,
                    onClick = onSave,
                    onShowTooltip = onShowTooltip
                )

                VerticalDivider(
                    modifier = Modifier.height(22.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )


                StudioTooltipIconButton(
                    icon = if (showGrid) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                    label = "Toggle Grid",
                    active = showGrid,
                    iconSizeDp = 19,
                    onClick = onToggleGrid,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.Rounded.Timeline,
                    label = "Toggle Timeline",
                    active = showTimeline,
                    iconSizeDp = 19,
                    onClick = onToggleTimeline,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.Rounded.AccountTree,
                    label = "Toggle Hierarchy",
                    active = showHierarchy,
                    iconSizeDp = 19,
                    onClick = onToggleHierarchy,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.Rounded.Tune,
                    label = "Toggle Properties",
                    active = showInspector,
                    iconSizeDp = 19,
                    onClick = onToggleInspector,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.Rounded.SmartToy,
                    label = if (mcpActive) "MCP AI Server (Active)" else "MCP AI Server",
                    active = mcpActive,
                    useSecondaryAccent = true,
                    iconSizeDp = 19,
                    onClick = onOpenMcp,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.Rounded.Settings,
                    label = "Studio Settings",
                    iconSizeDp = 19,
                    onClick = onOpenSettings,
                    onShowTooltip = onShowTooltip
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        }
    }
}

private data class ShadingPillSpec(
    val mode: ShadingMode,
    val label: String,
    val icon: ImageVector
)

private val SHADING_PILLS = listOf(
    ShadingPillSpec(ShadingMode.PBR, "PBR Shaded", Icons.Rounded.AutoAwesome),
    ShadingPillSpec(ShadingMode.SOLID, "Solid Shaded", Icons.Rounded.ViewInAr),
    ShadingPillSpec(ShadingMode.MATCAP, "MatCap Clay", Icons.Rounded.Contrast),
    ShadingPillSpec(ShadingMode.WIREFRAME, "Wireframe", Icons.Rounded.Grid4x4)
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShadingSegmentedIcons(
    selected: ShadingMode,
    onSelect: (ShadingMode) -> Unit,
    onShowTooltip: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SHADING_PILLS.forEach { spec ->
                val isSelected = selected == spec.mode
                val bg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = tween(if (isPcMotion()) 70 else 300),
        label = "shadingPillBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(if (isPcMotion()) 70 else 300),
        label = "shadingPillFg"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .combinedClickable(
                            onClick = { onSelect(spec.mode) },
                            onLongClick = { onShowTooltip(spec.label) }
                        )
                ) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = spec.label,
                        tint = fg,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSelectorPill(
    mode: InteractionMode,
    onSelectMode: (InteractionMode) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    val (label, icon) = when (mode) {
        InteractionMode.OBJECT -> "Object" to Icons.Rounded.ViewInAr
        InteractionMode.EDIT_VERTEX,
        InteractionMode.EDIT_EDGE,
        InteractionMode.EDIT_FACE -> "Edit" to Icons.Rounded.Edit
        InteractionMode.SCULPT -> "Sculpt" to Icons.Rounded.Brush
        InteractionMode.SCALP -> "Part" to Icons.Rounded.ContentCut
        InteractionMode.POSE -> "Pose" to Icons.Rounded.AccessibilityNew
    }

    Surface(
        onClick = { showDialog = true },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(start = 9.dp, end = 7.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Icon(
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = "Switch Mode",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(16.dp)
            )
        }
    }

    if (showDialog) {
        val modes = listOf(
            Triple(InteractionMode.OBJECT, "Object Mode", "Select, move, rotate, scale, and arrange scene objects"),
            Triple(InteractionMode.EDIT_FACE, "Edit Mode", "Modify vertices, edges, and faces with extrude, bevel, and subdivide"),
            Triple(InteractionMode.SCULPT, "Sculpt Mode", "Sculpt meshes organically with Draw, Clay, Grab, Inflate, Pinch, Smooth & Symmetry"),
            Triple(InteractionMode.SCALP, "Part Mode", "Paint any region, separate it into your own part (scalp, shirt, armor, hat, mask, shoes), and paint a mask"),
            Triple(InteractionMode.POSE, "Pose Mode", "Animate and pose skeletal rigs and bones")
        )
        val icons = listOf(
            Icons.Rounded.ViewInAr,
            Icons.Rounded.Edit,
            Icons.Rounded.Brush,
            Icons.Rounded.ContentCut,
            Icons.Rounded.AccessibilityNew
        )
        AlertDialog(
            onDismissRequest = { showDialog = false },
            icon = {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Interaction Mode",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    modes.forEachIndexed { idx, (targetMode, title, desc) ->
                        val isSelected = when (targetMode) {
                            InteractionMode.EDIT_FACE -> mode == InteractionMode.EDIT_VERTEX ||
                                mode == InteractionMode.EDIT_EDGE ||
                                mode == InteractionMode.EDIT_FACE
                            else -> mode == targetMode
                        }
                        Surface(
                            onClick = {
                                showDialog = false
                                onSelectMode(targetMode)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = icons[idx],
                                    contentDescription = title,
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun FloatingToolRail(
    gizmoTool: GizmoTool,
    snapToGrid: Boolean,
    onSelectGizmo: (GizmoTool) -> Unit,
    onToggleSnap: () -> Unit,
    onShowTooltip: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FloatingRailIconButton(
                icon = Icons.Rounded.NearMe,
                contentDescription = "Select Tool",
                selected = gizmoTool == GizmoTool.SELECT,
                onClick = { onSelectGizmo(GizmoTool.SELECT) },
                onShowTooltip = onShowTooltip
            )
            FloatingRailIconButton(
                icon = RoModelIcons.GizmoMove,
                contentDescription = "Move Tool",
                selected = gizmoTool == GizmoTool.MOVE,
                onClick = { onSelectGizmo(GizmoTool.MOVE) },
                onShowTooltip = onShowTooltip
            )
            FloatingRailIconButton(
                icon = RoModelIcons.GizmoRotate,
                contentDescription = "Rotate Tool",
                selected = gizmoTool == GizmoTool.ROTATE,
                onClick = { onSelectGizmo(GizmoTool.ROTATE) },
                onShowTooltip = onShowTooltip
            )
            FloatingRailIconButton(
                icon = RoModelIcons.GizmoScale,
                contentDescription = "Scale Tool",
                selected = gizmoTool == GizmoTool.SCALE,
                onClick = { onSelectGizmo(GizmoTool.SCALE) },
                onShowTooltip = onShowTooltip
            )
            HorizontalDivider(
                modifier = Modifier
                    .width(24.dp)
                    .padding(vertical = 2.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            FloatingRailIconButton(
                icon = Icons.Rounded.GpsFixed,
                contentDescription = "Snap to Grid",
                selected = snapToGrid,
                useSecondaryAccent = true,
                onClick = onToggleSnap,
                onShowTooltip = onShowTooltip
            )
        }
    }
}

@Composable
private fun FloatingCameraStrip(
    showGrid: Boolean,
    showJoystick: Boolean,
    postFxActive: Boolean,
    onFrameCamera: () -> Unit,
    onResetCamera: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleJoystick: () -> Unit,
    onOpenPostFx: () -> Unit,
    onShowTooltip: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
        tonalElevation = 4.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FloatingRailIconButton(
                icon = Icons.Rounded.CenterFocusStrong,
                contentDescription = "Center / Frame Selected",
                selected = false,
                onClick = onFrameCamera,
                onShowTooltip = onShowTooltip
            )
            FloatingRailIconButton(
                icon = Icons.Rounded.RestartAlt,
                contentDescription = "Reset Camera",
                selected = false,
                onClick = onResetCamera,
                onShowTooltip = onShowTooltip
            )
            FloatingRailIconButton(
                icon = if (showGrid) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                contentDescription = "Toggle Floor Grid",
                selected = showGrid,
                onClick = onToggleGrid,
                onShowTooltip = onShowTooltip
            )
            FloatingRailIconButton(
                icon = Icons.Rounded.SportsEsports,
                contentDescription = "Toggle Movement Joystick",
                selected = showJoystick,
                onClick = onToggleJoystick,
                onShowTooltip = onShowTooltip
            )
            FloatingRailIconButton(
                icon = Icons.Rounded.AutoAwesome,
                contentDescription = "Post-Processing",
                selected = postFxActive,
                useSecondaryAccent = true,
                onClick = onOpenPostFx,
                onShowTooltip = onShowTooltip
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FloatingRailIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    useSecondaryAccent: Boolean = false,
    onClick: () -> Unit,
    onShowTooltip: (String) -> Unit
) {
    val activeBg = if (useSecondaryAccent) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val activeFg = if (useSecondaryAccent) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }

    val bg by animateColorAsState(
        targetValue = if (selected) activeBg else Color.Transparent,
        animationSpec = tween(if (isPcMotion()) 70 else 300),
        label = "floatingRailBg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) activeFg else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(if (isPcMotion()) 70 else 300),
        label = "floatingRailFg"
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { onShowTooltip(contentDescription) }
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ObjectQuickActionBar(
    hasSelection: Boolean,
    onDelete: () -> Unit,
    onAdd: () -> Unit,
    onDuplicate: () -> Unit,
    onShowTooltip: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.90f),
        tonalElevation = 6.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StudioTooltipIconButton(
                icon = Icons.Rounded.Delete,
                label = "Delete Selected",
                enabled = hasSelection,
                containerOverride = Color.Transparent,
                tintOverride = MaterialTheme.colorScheme.error,
                onClick = onDelete,
                onShowTooltip = onShowTooltip
            )
            StudioTooltipIconButton(
                icon = Icons.Rounded.Add,
                label = "Add Object",
                active = true,
                iconSizeDp = 19,
                onClick = onAdd,
                onShowTooltip = onShowTooltip
            )
            StudioTooltipIconButton(
                icon = Icons.Rounded.ContentCopy,
                label = "Duplicate Selected",
                enabled = hasSelection,
                containerOverride = Color.Transparent,
                tintOverride = MaterialTheme.colorScheme.onSurface,
                iconSizeDp = 17,
                onClick = onDuplicate,
                onShowTooltip = onShowTooltip
            )
        }
    }
}

@Composable
private fun ViewportStatsChip(
    fps: Int,
    vertexCount: Int,
    triangleCount: Int
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiary)
            )
            Text(
                text = "${fps} FPS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "•",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${formatCompactCount(vertexCount)} verts",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "•",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${formatCompactCount(triangleCount)} tris",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatusToastPill(message: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f),
        tonalElevation = 4.dp
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.inverseOnSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )
    }
}

private data class EditActionSpec(
    val opId: String,
    val label: String,
    val icon: ImageVector
)

private val EDIT_MODE_ACTIONS = listOf(
    EditActionSpec("extrude", "Extrude", RoModelIcons.Extrude),
    EditActionSpec("inset", "Inset Faces", RoModelIcons.Inset),
    EditActionSpec("subdivide", "Subdivide", RoModelIcons.Subdivide),
    EditActionSpec("bevel", "Bevel", RoModelIcons.Bevel),
    EditActionSpec("mirrorx", "Mirror X", RoModelIcons.Mirror),
    EditActionSpec("smooth", "Smooth Mesh", RoModelIcons.SmoothMesh)
)

@Composable
private fun EditModeActionBar(
    interactionMode: InteractionMode,
    onSelectSubMode: (InteractionMode) -> Unit,
    onMeshOp: (String) -> Unit,
    onShowTooltip: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        tonalElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val subModes = listOf(
                Triple(InteractionMode.EDIT_VERTEX, "Vertex Select", RoModelIcons.VertexMode),
                Triple(InteractionMode.EDIT_EDGE, "Edge Select", RoModelIcons.EdgeMode),
                Triple(InteractionMode.EDIT_FACE, "Face Select", RoModelIcons.FaceMode)
            )
            subModes.forEach { (subMode, label, icon) ->
                StudioTooltipIconButton(
                    icon = icon,
                    label = label,
                    active = interactionMode == subMode,
                    useSecondaryAccent = true,
                    sizeDp = 32,
                    iconSizeDp = 17,
                    onClick = { onSelectSubMode(subMode) },
                    onShowTooltip = onShowTooltip
                )
            }

            VerticalDivider(
                modifier = Modifier.height(20.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )

            EDIT_MODE_ACTIONS.forEach { action ->
                StudioTooltipIconButton(
                    icon = action.icon,
                    label = action.label,
                    active = false,
                    tintOverride = MaterialTheme.colorScheme.primary,
                    sizeDp = 32,
                    iconSizeDp = 17,
                    onClick = { onMeshOp(action.opId) },
                    onShowTooltip = onShowTooltip
                )
            }
        }
    }
}


@Composable
private fun ScalpQuickActionBar(
    paintMode: ScalpPaintMode,
    subtract: Boolean,
    blur: Boolean,
    brushRadius: Float,
    selectedFaceCount: Int,
    partPreset: PartPreset,
    partOffsetScale: Float,
    onCyclePartPreset: () -> Unit,
    onPartOffsetScaleChange: (Float) -> Unit,
    onSelectPaintMode: (ScalpPaintMode) -> Unit,
    onToggleSubtract: () -> Unit,
    onToggleBlur: () -> Unit,
    onBrushRadiusChange: (Float) -> Unit,
    onClear: () -> Unit,
    onInvert: () -> Unit,
    onSeparate: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
        tonalElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (paintMode == ScalpPaintMode.SELECT) {
                FilledTonalButton(onClick = { onSelectPaintMode(ScalpPaintMode.SELECT) }) {
                    Text("Select", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = { onSelectPaintMode(ScalpPaintMode.DENSITY) }) {
                    Text("Mask", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                TextButton(onClick = { onSelectPaintMode(ScalpPaintMode.SELECT) }) {
                    Text("Select", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(onClick = { onSelectPaintMode(ScalpPaintMode.DENSITY) }) {
                    Text("Mask", style = MaterialTheme.typography.labelMedium)
                }
            }
            TextButton(onClick = onToggleSubtract) {
                Text(if (subtract) "Subtract" else "Add", style = MaterialTheme.typography.labelMedium)
            }
            TextButton(onClick = onCyclePartPreset) {
                Text(partPreset.label, style = MaterialTheme.typography.labelMedium)
            }
            TextButton(onClick = { onPartOffsetScaleChange(partOffsetScale - 0.5f) }) {
                Text("Thick -", style = MaterialTheme.typography.labelMedium)
            }
            Text(
                text = String.format("%.1fx", partOffsetScale),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { onPartOffsetScaleChange(partOffsetScale + 0.5f) }) {
                Text("Thick +", style = MaterialTheme.typography.labelMedium)
            }
            if (paintMode == ScalpPaintMode.DENSITY) {
                TextButton(onClick = onToggleBlur) {
                    Text(if (blur) "Blur: On" else "Blur", style = MaterialTheme.typography.labelMedium)
                }
            }
            TextButton(onClick = { onBrushRadiusChange(brushRadius * 0.8f) }) {
                Text("Brush -", style = MaterialTheme.typography.labelMedium)
            }
            Text(
                text = String.format("%.2f", brushRadius),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { onBrushRadiusChange(brushRadius * 1.25f) }) {
                Text("Brush +", style = MaterialTheme.typography.labelMedium)
            }
            if (paintMode == ScalpPaintMode.SELECT) {
                Text(
                    text = "$selectedFaceCount faces",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onClear) {
                    Text("Clear", style = MaterialTheme.typography.labelMedium)
                }
                TextButton(onClick = onInvert) {
                    Text("Invert", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(onClick = onSeparate) {
                    Text("Separate ${partPreset.label}", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun SculptQuickActionBar(
    brush: SculptBrush,
    brushRadius: Float,
    brushStrength: Float,
    invert: Boolean,
    symmetryX: Boolean,
    stabilize: Boolean,
    lowPoly: Boolean,
    onSelectBrush: (SculptBrush) -> Unit,
    onBrushRadiusChange: (Float) -> Unit,
    onBrushStrengthChange: (Float) -> Unit,
    onSubdivide: () -> Unit,
    onToggleInvert: () -> Unit,
    onToggleSymmetryX: () -> Unit,
    onToggleStabilize: () -> Unit,
    onUndo: () -> Unit,
    onShowTooltip: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
        tonalElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SculptBrush.entries.forEach { entry ->
                    val label = entry.name.lowercase().replaceFirstChar { it.uppercase() }
                    if (entry == brush) {
                        FilledTonalButton(onClick = { onSelectBrush(entry) }) {
                            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    } else {
                        TextButton(onClick = { onSelectBrush(entry) }) {
                            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (lowPoly) {
                    FilledTonalButton(onClick = onSubdivide) {
                        Text("Subdivide for smooth sculpt", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
                TextButton(onClick = { onBrushRadiusChange(brushRadius * 0.8f) }) {
                    Text("Size -", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                Text(
                    text = String.format("%.2f", brushRadius),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                TextButton(onClick = { onBrushRadiusChange(brushRadius * 1.25f) }) {
                    Text("Size +", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                TextButton(onClick = { onBrushStrengthChange(brushStrength * 0.8f) }) {
                    Text("Str -", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                Text(
                    text = "${(brushStrength * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                TextButton(onClick = { onBrushStrengthChange(brushStrength * 1.25f) }) {
                    Text("Str +", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                TextButton(onClick = onToggleStabilize) {
                    Text(if (stabilize) "Steady: On" else "Steady", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                StudioTooltipIconButton(
                    icon = RoModelIcons.Subdivide,
                    label = "Subdivide Mesh (More Sculpt Detail)",
                    tintOverride = MaterialTheme.colorScheme.primary,
                    sizeDp = 34,
                    iconSizeDp = 18,
                    onClick = onSubdivide,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.Rounded.Exposure,
                    label = if (invert) "Invert Brush: Subtract (-)" else "Invert Brush: Add (+)",
                    active = invert,
                    useSecondaryAccent = true,
                    sizeDp = 34,
                    iconSizeDp = 18,
                    onClick = onToggleInvert,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = RoModelIcons.Mirror,
                    label = if (symmetryX) "X Symmetry: ON" else "X Symmetry: OFF",
                    active = symmetryX,
                    sizeDp = 34,
                    iconSizeDp = 18,
                    onClick = onToggleSymmetryX,
                    onShowTooltip = onShowTooltip
                )
                StudioTooltipIconButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    label = "Undo Sculpt Stroke",
                    sizeDp = 34,
                    iconSizeDp = 18,
                    onClick = onUndo,
                    onShowTooltip = onShowTooltip
                )
            }
        }
    }
}

private fun formatCompactCount(count: Int): String = when {
    count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000f)
    count >= 1_000 -> String.format("%.1fk", count / 1_000f)
    else -> count.toString()
}

private fun Modifier.consumeSurfaceTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            for (change in event.changes) {
                change.consume()
            }
        }
    }
}
