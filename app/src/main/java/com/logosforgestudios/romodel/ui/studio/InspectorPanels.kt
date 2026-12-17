package com.logosforgestudios.romodel.ui.studio

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.Image
import androidx.compose.ui.platform.LocalContext
import com.logosforgestudios.romodel.engine.scene.MaterialAlphaMode
import com.logosforgestudios.romodel.engine.scene.MaterialMath
import com.logosforgestudios.romodel.engine.scene.MaterialPresetKind
import com.logosforgestudios.romodel.engine.scene.SculptFalloff
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Vignette
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.mesh.PartPreset
import com.logosforgestudios.romodel.engine.mesh.ScalpPaintMode
import com.logosforgestudios.romodel.engine.scene.EnvironmentPreset
import com.logosforgestudios.romodel.engine.scene.FilamentAoType
import com.logosforgestudios.romodel.engine.scene.FilamentBloomBlendMode
import com.logosforgestudios.romodel.engine.scene.FilamentQuality
import com.logosforgestudios.romodel.engine.scene.FilamentShadowType
import com.logosforgestudios.romodel.engine.scene.InteractionMode
import com.logosforgestudios.romodel.engine.scene.LightData
import com.logosforgestudios.romodel.engine.scene.LightKind
import com.logosforgestudios.romodel.engine.scene.MaterialData
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.engine.scene.PostProcessSettings
import com.logosforgestudios.romodel.engine.scene.SceneNode
import com.logosforgestudios.romodel.engine.scene.SculptBrush
import com.logosforgestudios.romodel.engine.scene.ShadingMode
import com.logosforgestudios.romodel.engine.scene.ToneMappingMode
import com.logosforgestudios.romodel.ui.theme.RoModelIcons
import com.logosforgestudios.romodel.ui.theme.isPcMotion
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ============================================================================
// 1. COMPACT LEFT HIERARCHY EXPLORER PANEL (ROOT POST-FX + TICK CHECKBOXES)
// ============================================================================

private data class FlattenedTreeNode(
    val node: SceneNode,
    val depth: Int,
    val hasChildren: Boolean,
    val childCount: Int
)

private fun buildHierarchyList(
    nodes: List<SceneNode>,
    expandedMap: Map<String, Boolean>,
    searchQuery: String
): List<FlattenedTreeNode> {
    if (nodes.isEmpty()) return emptyList()
    val byId = nodes.associateBy { it.id }
    val childrenMap = nodes.groupBy { node ->
        if (node.parentId != null && byId.containsKey(node.parentId)) node.parentId else null
    }
    val query = searchQuery.trim()
    val visibleSet: Set<String>? = if (query.isEmpty()) {
        null
    } else {
        val matching = HashSet<String>()
        for (node in nodes) {
            if (node.name.contains(query, ignoreCase = true) ||
                node.type.name.contains(query, ignoreCase = true)
            ) {
                var cur: SceneNode? = node
                val guard = HashSet<String>()
                while (cur != null && guard.add(cur.id)) {
                    matching.add(cur.id)
                    val pid = cur.parentId
                    cur = if (pid != null) byId[pid] else null
                }
            }
        }
        matching
    }

    val result = ArrayList<FlattenedTreeNode>(nodes.size)
    val visited = HashSet<String>(nodes.size)

    fun dfs(parentId: String?, depth: Int) {
        val children = childrenMap[parentId].orEmpty()
        for (child in children) {
            if (visibleSet != null && child.id !in visibleSet) continue
            if (visited.add(child.id)) {
                val directChildren = childrenMap[child.id].orEmpty()
                val visibleChildCount = if (visibleSet == null) {
                    directChildren.size
                } else {
                    directChildren.count { it.id in visibleSet }
                }
                result.add(
                    FlattenedTreeNode(
                        node = child,
                        depth = depth,
                        hasChildren = directChildren.isNotEmpty(),
                        childCount = directChildren.size
                    )
                )
                val isExpanded = if (visibleSet != null) {
                    visibleChildCount > 0
                } else {
                    expandedMap[child.id] ?: true
                }
                if (directChildren.isNotEmpty() && isExpanded) {
                    dfs(child.id, depth + 1)
                }
            }
        }
    }

    dfs(null, 0)
    for (node in nodes) {
        if (visibleSet != null && node.id !in visibleSet) continue
        if (visited.add(node.id)) {
            val directChildren = childrenMap[node.id].orEmpty()
            result.add(
                FlattenedTreeNode(
                    node = node,
                    depth = 0,
                    hasChildren = directChildren.isNotEmpty(),
                    childCount = directChildren.size
                )
            )
        }
    }
    return result
}

private fun collectDescendantIds(nodes: List<SceneNode>, rootId: String): Set<String> {
    val childrenMap = nodes.groupBy { it.parentId }
    val result = HashSet<String>()
    val queue = ArrayDeque<String>()
    queue.add(rootId)
    while (queue.isNotEmpty()) {
        val cur = queue.removeFirst()
        if (result.add(cur)) {
            childrenMap[cur].orEmpty().forEach { child -> queue.add(child.id) }
        }
    }
    return result
}

private fun nodeDisplayIcon(node: SceneNode, isExpanded: Boolean, hasChildren: Boolean): ImageVector =
    when (node.type) {
        NodeType.MESH -> Icons.Rounded.ViewInAr
        NodeType.LIGHT -> when (node.light?.kind) {
            LightKind.DIRECTIONAL -> Icons.Rounded.WbSunny
            LightKind.POINT -> Icons.Rounded.Lightbulb
            LightKind.SPOT -> Icons.Rounded.FlashlightOn
            LightKind.AREA -> Icons.Rounded.GridView
            LightKind.HEMISPHERE -> Icons.Rounded.Brightness6
            null -> Icons.Rounded.Lightbulb
        }
        NodeType.CAMERA -> Icons.Rounded.Videocam
        NodeType.BONE -> Icons.Rounded.LinearScale
        NodeType.EMPTY -> if (hasChildren && isExpanded) Icons.Rounded.FolderOpen else Icons.Rounded.Folder
    }

@Composable
fun HierarchyExplorerPanel(
    state: StudioUiState,
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    val nodes = state.scene.nodes
    val postProcess = state.scene.postProcess
    val expandedMap = remember { mutableStateMapOf<String, Boolean>() }
    var postProcessExpanded by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var renamingNode by remember { mutableStateOf<SceneNode?>(null) }
    var reparentingNode by remember { mutableStateOf<SceneNode?>(null) }

    val flattened = remember(nodes, expandedMap.toMap(), searchQuery) {
        buildHierarchyList(nodes, expandedMap, searchQuery)
    }

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Panel Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountTree,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Hierarchy",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "${nodes.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Compact Search Bar
            CompactSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // Scrollable Tree: Post-Processing Root -> All Scene Objects indented underneath
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // ROOT PARENT ROW: Post-Processing
                PostProcessRootRow(
                    enabled = postProcess.enabled,
                    selected = state.postProcessSelected,
                    expanded = postProcessExpanded,
                    onToggleExpand = { postProcessExpanded = !postProcessExpanded },
                    onSelect = { viewModel.selectPostProcess() },
                    onToggleEnabled = { checked ->
                        viewModel.updatePostProcess { it.copy(enabled = checked) }
                    }
                )

                // SCENE OBJECTS INDENTED UNDER POST-PROCESSING
                if (postProcessExpanded || searchQuery.isNotBlank()) {
                    if (flattened.isEmpty()) {
                        Text(
                            text = if (nodes.isEmpty()) "No objects in scene" else "No matches",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 24.dp, top = 8.dp, bottom = 4.dp)
                        )
                    } else {
                        flattened.forEach { entry ->
                            val node = entry.node
                            val isSelected = node.id == state.selectedNodeId && !state.postProcessSelected
                            val isExpanded = expandedMap[node.id] ?: true
                            CompactHierarchyNodeRow(
                                node = node,
                                depth = entry.depth,
                                hasChildren = entry.hasChildren,
                                isExpanded = isExpanded,
                                selected = isSelected,
                                onToggleExpand = { expandedMap[node.id] = !isExpanded },
                                onSelect = { viewModel.selectNode(node.id) },
                                onToggleVisibility = { viewModel.toggleVisibility(node.id) },
                                onAddChild = { typeId ->
                                    expandedMap[node.id] = true
                                    viewModel.addChildPrimitive(node.id, typeId)
                                },
                                onOpenRename = { renamingNode = node },
                                onOpenReparent = { reparentingNode = node },
                                onDuplicate = { viewModel.duplicateNode(node.id) },
                                onDelete = { viewModel.deleteNode(node.id) },
                            onShowTooltip = { viewModel.showTooltip(it) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Rename Dialog
    renamingNode?.let { target ->
        RenameNodeDialog(
            currentName = target.name,
            onDismiss = { renamingNode = null },
            onConfirm = { newName ->
                viewModel.renameNode(target.id, newName)
                renamingNode = null
            }
        )
    }

    // Reparent Dialog
    reparentingNode?.let { target ->
        val blockedIds = remember(nodes, target.id) { collectDescendantIds(nodes, target.id) }
        val validParents = remember(nodes, blockedIds) {
            nodes.filter { it.id !in blockedIds }
        }
        ReparentNodeDialog(
            node = target,
            validParents = validParents,
            onDismiss = { reparentingNode = null },
            onSelectParent = { newParentId ->
                if (newParentId != null) {
                    expandedMap[newParentId] = true
                }
                viewModel.reparentNode(target.id, newParentId)
                reparentingNode = null
            }
        )
    }
}

@Composable
private fun CompactSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier.height(30.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Filter...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(14.dp)
                        .clickable { onQueryChange("") }
                )
            }
        }
    }
}

@Composable
private fun CompactTickCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    contentDescription: String = "Toggle"
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable { onCheckedChange(!checked) },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (checked) accentColor else Color.Transparent)
                .border(
                    width = 1.5.dp,
                    color = if (checked) accentColor else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(4.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun PostProcessRootRow(
    enabled: Boolean,
    selected: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelect: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onSelect)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleExpand),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }

            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Post-Processing",
                tint = if (enabled) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                },
                modifier = Modifier.size(15.dp)
            )

            Text(
                text = "Post-Processing",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            CompactTickCheckbox(
                checked = enabled,
                onCheckedChange = onToggleEnabled,
                accentColor = MaterialTheme.colorScheme.tertiary,
                contentDescription = "Toggle Post-Processing"
            )
        }
    }
}

@Composable
private fun CompactHierarchyNodeRow(
    node: SceneNode,
    depth: Int,
    hasChildren: Boolean,
    isExpanded: Boolean,
    selected: Boolean,
    onToggleExpand: () -> Unit,
    onSelect: () -> Unit,
    onToggleVisibility: () -> Unit,
    onAddChild: (String) -> Unit,
    onOpenRename: () -> Unit,
    onOpenReparent: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onShowTooltip: (String) -> Unit = {}
) {
    val typeIcon = nodeDisplayIcon(node, isExpanded, hasChildren)
    val indentDp = ((depth + 1).coerceAtMost(6) * 12).dp
    var addChildMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentDp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
            } else {
                Color.Transparent
            },
            border = if (selected) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
            } else {
                null
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onSelect)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (hasChildren) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .clickable(onClick = onToggleExpand),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                            contentDescription = if (isExpanded) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Icon(
                    imageVector = typeIcon,
                    contentDescription = node.type.name,
                    tint = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else if (node.type == NodeType.LIGHT) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    modifier = Modifier.size(14.dp)
                )

                Text(
                    text = node.name,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (node.visible) {
                        if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (node.locked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Locked",
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.75f),
                        modifier = Modifier.size(12.dp)
                    )
                }

                CompactTickCheckbox(
                    checked = node.visible,
                    onCheckedChange = { onToggleVisibility() },
                    accentColor = MaterialTheme.colorScheme.primary,
                    contentDescription = if (node.visible) "Hide ${node.name}" else "Show ${node.name}"
                )
            }
        }

        // Compact inline action strip ONLY for the currently selected node (+, Rename, Reparent, Copy, Del)
        if (selected) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 1.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    MiniActionPill(
                        label = "+",
                        onClick = { addChildMenuExpanded = true }
                    )
                    DropdownMenu(
                        expanded = addChildMenuExpanded,
                        onDismissRequest = { addChildMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Cube", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = {
                                Icon(Icons.Rounded.ViewInAr, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            onClick = {
                                addChildMenuExpanded = false
                                onAddChild("Cube")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Wedge", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Category, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            onClick = {
                                addChildMenuExpanded = false
                                onAddChild("Wedge")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Point Light", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            onClick = {
                                addChildMenuExpanded = false
                                onAddChild("PointLight")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Empty Group", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            onClick = {
                                addChildMenuExpanded = false
                                onAddChild("Empty")
                            }
                        )
                    }
                }

                MiniActionIconPill(
                    icon = Icons.Rounded.Edit,
                    label = "Rename",
                    onClick = onOpenRename,
                    onShowTooltip = onShowTooltip,
                    modifier = Modifier.weight(1f)
                )
                MiniActionIconPill(
                    icon = Icons.Rounded.AccountTree,
                    label = "Reparent",
                    onClick = onOpenReparent,
                    onShowTooltip = onShowTooltip,
                    modifier = Modifier.weight(1f)
                )
                MiniActionIconPill(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Duplicate",
                    onClick = onDuplicate,
                    onShowTooltip = onShowTooltip,
                    modifier = Modifier.weight(1f)
                )
                MiniActionIconPill(
                    icon = Icons.Rounded.Delete,
                    label = "Delete",
                    destructive = true,
                    onClick = onDelete,
                    onShowTooltip = onShowTooltip,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MiniActionIconPill(
    icon: ImageVector,
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit,
    onShowTooltip: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (destructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = if (destructive) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = bg,
        modifier = modifier
            .height(24.dp)
            .clip(RoundedCornerShape(7.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { onShowTooltip(label) }
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun MiniActionPill(
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (destructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = if (destructive) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = bg,
        modifier = modifier.height(22.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1
            )
        }
    }
}

// ============================================================================
// 2. UNIFIED COLLAPSIBLE RIGHT PROPERTIES PANEL (NO HORIZONTAL TAB BAR!)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InspectorPanel(
    state: StudioUiState,
    viewModel: StudioViewModel,
    modifier: Modifier = Modifier
) {
    val selectedNode = remember(state.scene.nodes, state.selectedNodeId, state.sceneVersion) {
        state.selectedNodeId?.let { id -> state.scene.findNode(id) }
    }
    var renamingNode by remember { mutableStateOf<SceneNode?>(null) }
    var reparentingNode by remember { mutableStateOf<SceneNode?>(null) }

    val subtitleLabel = when {
        state.postProcessSelected -> "Post-Processing"
        selectedNode != null -> selectedNode.name
        else -> "No Selection"
    }

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Unified Properties Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (state.postProcessSelected) Icons.Rounded.AutoAwesome else Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = if (state.postProcessSelected) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Properties",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = subtitleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (state.postProcessSelected) {
                    Switch(
                        checked = state.scene.postProcess.enabled,
                        onCheckedChange = { enabled ->
                            viewModel.updatePostProcess { it.copy(enabled = enabled) }
                        }
                    )
                }
                IconButton(
                    onClick = { viewModel.setInspectorExpanded(false) },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Properties",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            val inspectorScrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(inspectorScrollState)
                    .padding(start = 8.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    state.postProcessSelected -> {
                        PostProcessAccordionContent(
                            postProcess = state.scene.postProcess,
                            onUpdatePostProcess = { transform -> viewModel.updatePostProcess(transform) },
                            onApplyEnvironmentPreset = { preset -> viewModel.applyEnvironmentPreset(preset) }
                        )
                    }

                    state.interactionMode == InteractionMode.SCALP -> {
                        CollapsibleSection(
                            title = "Part Tools",
                            icon = Icons.Rounded.Brush,
                            initiallyExpanded = true,
                            autoExpandTrigger = true
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Make your own model part: 1. Pick a preset (Scalp, Shirt, Armor, Hat, Mask, Shoes, Custom). 2. Paint Select over that region. 3. Set Thickness, then Separate. 4. Paint Mask where hair, scatter, or detail should go (red = strong, blue = weak).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(
                                        selected = state.scalpPaintMode == ScalpPaintMode.SELECT,
                                        onClick = { viewModel.setScalpPaintMode(ScalpPaintMode.SELECT) },
                                        label = { Text("Select") }
                                    )
                                    FilterChip(
                                        selected = state.scalpPaintMode == ScalpPaintMode.DENSITY,
                                        onClick = { viewModel.setScalpPaintMode(ScalpPaintMode.DENSITY) },
                                        label = { Text("Mask") }
                                    )
                                    FilterChip(
                                        selected = state.scalpSubtract,
                                        onClick = { viewModel.setScalpSubtract(!state.scalpSubtract) },
                                        label = { Text("Subtract") }
                                    )
                                    if (state.scalpPaintMode == ScalpPaintMode.DENSITY) {
                                        FilterChip(
                                            selected = state.scalpBlur,
                                            onClick = { viewModel.setScalpBlur(!state.scalpBlur) },
                                            label = { Text("Blur") }
                                        )
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PartPreset.entries.forEach { preset ->
                                        FilterChip(
                                            selected = state.partPreset == preset,
                                            onClick = { viewModel.setPartPreset(preset) },
                                            label = { Text(preset.label) }
                                        )
                                    }
                                }
                                LabeledCompactSlider(
                                    label = "Thickness",
                                    value = state.partOffsetScale,
                                    valueRange = 0f..8f,
                                    valueText = String.format("%.1fx", state.partOffsetScale),
                                    onValueChange = { viewModel.setPartOffsetScale(it) }
                                )
                                LabeledCompactSlider(
                                    label = "Brush Radius",
                                    value = state.scalpBrushRadius,
                                    valueRange = 0.03f..3.0f,
                                    valueText = String.format("%.2f", state.scalpBrushRadius),
                                    onValueChange = { viewModel.setScalpBrushRadius(it) }
                                )
                                Text(
                                    text = "${state.scalpSelectedFaces.size} faces selected",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { viewModel.clearScalpSelection() }) {
                                        Text("Clear")
                                    }
                                    TextButton(onClick = { viewModel.invertScalpSelection() }) {
                                        Text("Invert")
                                    }
                                    FilledTonalButton(onClick = { viewModel.separateScalpSelection() }) {
                                        Text("Separate ${state.partPreset.label}")
                                    }
                                }
                            }
                        }
                    }

                    state.interactionMode == InteractionMode.SCULPT -> {
                        CollapsibleSection(
                            title = "Sculpt Studio",
                            icon = Icons.Rounded.Brush,
                            initiallyExpanded = true,
                            autoExpandTrigger = true
                        ) {
                            SculptSectionContent(
                                selectedNode = selectedNode,
                                activeBrush = state.sculptBrush,
                                brushRadius = state.sculptRadius,
                                brushStrength = state.sculptStrength,
                                invert = state.sculptInvert,
                                symmetryX = state.sculptSymmetryX,
                                symmetryY = state.sculptSymmetryY,
                                symmetryZ = state.sculptSymmetryZ,
                                falloff = state.sculptFalloff,
                                stabilize = state.sculptStabilize,
                                onSelectBrush = { viewModel.setSculptBrush(it) },
                                onChangeRadius = { viewModel.setSculptRadius(it) },
                                onChangeStrength = { viewModel.setSculptStrength(it) },
                                onToggleInvert = { viewModel.setSculptInvert(it) },
                                onToggleSymmetryX = { viewModel.setSculptSymmetry(x = it) },
                                onToggleSymmetryY = { viewModel.setSculptSymmetry(y = it) },
                                onToggleSymmetryZ = { viewModel.setSculptSymmetry(z = it) },
                                onSelectFalloff = { viewModel.setSculptFalloff(it) },
                                onToggleStabilize = { viewModel.setSculptStabilize(it) },
                                onSubdivideForSculpt = { viewModel.subdivideSelectedForSculpt() }
                            )
                        }
                        if (selectedNode != null && selectedNode.type == NodeType.MESH) {
                            CollapsibleSection(
                                title = "Material (StandardMaterial3D)",
                                icon = Icons.Rounded.Palette,
                                initiallyExpanded = false
                            ) {
                                MaterialSectionContent(
                                    selectedNode = selectedNode,
                                    isWireframeMode = state.shadingMode == ShadingMode.WIREFRAME,
                                    onUpdateMaterial = { transform -> viewModel.updateMaterial(transform) },
                                    onToggleWireframeOverlay = { enabled ->
                                        viewModel.setShadingMode(
                                            if (enabled) ShadingMode.WIREFRAME else ShadingMode.PBR
                                        )
                                    }
                                )
                            }
                        }
                    }

                    selectedNode != null -> {
                        // 1. Transform
                        CollapsibleSection(
                            title = "Transform",
                            icon = Icons.Rounded.Tune,
                            initiallyExpanded = true
                        ) {
                            TransformSectionContent(
                                selectedNode = selectedNode,
                                onUpdatePosition = { pos, undo ->
                                    viewModel.updateTransform(pos = pos, pushUndo = undo)
                                },
                                onUpdateRotation = { rot, undo ->
                                    viewModel.updateTransform(rotDeg = rot, pushUndo = undo)
                                },
                                onUpdateScale = { scl, undo ->
                                    viewModel.updateTransform(scale = scl, pushUndo = undo)
                                },
                                onResetTransform = {
                                    viewModel.updateTransform(
                                        pos = Vec3.ZERO,
                                        rotDeg = Vec3.ZERO,
                                        scale = Vec3.ONE,
                                        pushUndo = true
                                    )
                                },
                                onMeshOp = { op -> viewModel.runMeshOp(op) }
                            )
                        }

                        // 2. Dynamic type-specific section — ONLY what belongs to this node!
                        when (selectedNode.type) {
                            NodeType.LIGHT -> {
                                selectedNode.light?.let { lightData ->
                                    CollapsibleSection(
                                        title = "Light & Shadows",
                                        icon = Icons.Rounded.Lightbulb,
                                        initiallyExpanded = true
                                    ) {
                                        LightSectionContent(
                                            node = selectedNode,
                                            light = lightData,
                                            onUpdateLight = { transform -> viewModel.updateSelectedLight(transform) }
                                        )
                                    }
                                }
                            }
                            NodeType.MESH -> {
                                CollapsibleSection(
                                    title = "Material (StandardMaterial3D)",
                                    icon = Icons.Rounded.Palette,
                                    initiallyExpanded = true
                                ) {
                                    MaterialSectionContent(
                                        selectedNode = selectedNode,
                                        isWireframeMode = state.shadingMode == ShadingMode.WIREFRAME,
                                        onUpdateMaterial = { transform -> viewModel.updateMaterial(transform) },
                                        onToggleWireframeOverlay = { enabled ->
                                            viewModel.setShadingMode(
                                                if (enabled) ShadingMode.WIREFRAME else ShadingMode.PBR
                                            )
                                        }
                                    )
                                }
                                val hasBones = state.scene.nodes.any { it.type == NodeType.BONE }
                                if (state.interactionMode == InteractionMode.POSE || (hasBones && selectedNode.mesh?.weights?.isNotEmpty() == true)) {
                                    CollapsibleSection(
                                        title = "Rigging & Skinning",
                                        icon = Icons.Rounded.AccessibilityNew,
                                        initiallyExpanded = state.interactionMode == InteractionMode.POSE
                                    ) {
                                        RigSectionContent(
                                            nodes = state.scene.nodes,
                                            selectedNodeId = state.selectedNodeId,
                                            onSelectBone = { viewModel.selectNode(it) },
                                            onAddBone = { viewModel.addPrimitive("Bone") },
                                            onAddR6Rig = { viewModel.addPrimitive("R6Rig") },
                                            onAddR15Rig = { viewModel.addPrimitive("R15Rig") },
                                            onAutoBindWeights = { viewModel.autoBindSelectedRig() }
                                        )
                                    }
                                }
                            }
                            NodeType.BONE -> {
                                CollapsibleSection(
                                    title = "Rigging & Bones",
                                    icon = Icons.Rounded.AccessibilityNew,
                                    initiallyExpanded = true
                                ) {
                                    RigSectionContent(
                                        nodes = state.scene.nodes,
                                        selectedNodeId = state.selectedNodeId,
                                        onSelectBone = { viewModel.selectNode(it) },
                                        onAddBone = { viewModel.addPrimitive("Bone") },
                                        onAddR6Rig = { viewModel.addPrimitive("R6Rig") },
                                        onAddR15Rig = { viewModel.addPrimitive("R15Rig") },
                                        onAutoBindWeights = { viewModel.autoBindSelectedRig() }
                                    )
                                }
                            }
                            NodeType.CAMERA -> {
                                CollapsibleSection(
                                    title = "Camera",
                                    icon = Icons.Rounded.Videocam,
                                    initiallyExpanded = true
                                ) {
                                    Text(
                                        text = "Scene camera anchor. Position and rotate this node to frame shots, or use the right viewport strip to center and reset the active view.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            NodeType.EMPTY -> {
                                val hasChildBones = state.scene.nodes.any {
                                    it.parentId == selectedNode.id && it.type == NodeType.BONE
                                }
                                if (hasChildBones || state.interactionMode == InteractionMode.POSE) {
                                    CollapsibleSection(
                                        title = "Rigging & Bones",
                                        icon = Icons.Rounded.AccessibilityNew,
                                        initiallyExpanded = true
                                    ) {
                                        RigSectionContent(
                                            nodes = state.scene.nodes,
                                            selectedNodeId = state.selectedNodeId,
                                            onSelectBone = { viewModel.selectNode(it) },
                                            onAddBone = { viewModel.addPrimitive("Bone") },
                                            onAddR6Rig = { viewModel.addPrimitive("R6Rig") },
                                            onAddR15Rig = { viewModel.addPrimitive("R15Rig") },
                                            onAutoBindWeights = { viewModel.autoBindSelectedRig() }
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Node Actions
                        CollapsibleSection(
                            title = "Node Actions",
                            icon = Icons.Rounded.Build,
                            initiallyExpanded = false
                        ) {
                            ObjectActionsSectionContent(
                                node = selectedNode,
                                onRename = { renamingNode = selectedNode },
                                onReparent = { reparentingNode = selectedNode },
                                onDuplicate = { viewModel.duplicateNode(selectedNode.id) },
                                onToggleLock = { viewModel.toggleLock(selectedNode.id) },
                                onDelete = { viewModel.deleteNode(selectedNode.id) }
                            )
                        }
                    }

                    else -> {
                        EmptyInspectorCard(
                            "Select an object in the viewport or Hierarchy, or tap Post-Processing to edit global render effects."
                        )
                    }
                }
            }
            InspectorScrollbar(
                scrollState = inspectorScrollState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(end = 3.dp, top = 8.dp, bottom = 8.dp)
                    .width(4.dp)
            )
            }
        }
    }

    renamingNode?.let { target ->
        RenameNodeDialog(
            currentName = target.name,
            onDismiss = { renamingNode = null },
            onConfirm = { newName ->
                viewModel.renameNode(target.id, newName)
                renamingNode = null
            }
        )
    }

    reparentingNode?.let { target ->
        val blockedIds = remember(state.scene.nodes, target.id) {
            collectDescendantIds(state.scene.nodes, target.id)
        }
        val validParents = remember(state.scene.nodes, blockedIds) {
            state.scene.nodes.filter { it.id !in blockedIds }
        }
        ReparentNodeDialog(
            node = target,
            validParents = validParents,
            onDismiss = { reparentingNode = null },
            onSelectParent = { newParentId ->
                viewModel.reparentNode(target.id, newParentId)
                reparentingNode = null
            }
        )
    }
}

@Composable
private fun InspectorScrollbar(
    scrollState: ScrollState,
    modifier: Modifier = Modifier
) {
    val thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f)
    Canvas(modifier = modifier) {
        val maxScroll = scrollState.maxValue
        if (maxScroll <= 0 || size.height <= 0f) return@Canvas
        val viewportFraction = (size.height / (size.height + maxScroll)).coerceIn(0.08f, 1f)
        val thumbHeight = size.height * viewportFraction
        val thumbTravel = size.height - thumbHeight
        val thumbTop = thumbTravel * (scrollState.value.toFloat() / maxScroll.toFloat()).coerceIn(0f, 1f)
        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = CornerRadius(size.width / 2f, size.width / 2f)
        )
        drawRoundRect(
            color = thumbColor,
            topLeft = Offset(0f, thumbTop),
            size = Size(size.width, thumbHeight),
            cornerRadius = CornerRadius(size.width / 2f, size.width / 2f)
        )
    }
}

@Composable
private fun CollapsibleSection(
    title: String,
    icon: ImageVector,
    initiallyExpanded: Boolean = true,
    autoExpandTrigger: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    LaunchedEffect(autoExpandTrigger) {
        if (autoExpandTrigger) {
            expanded = true
        }
    }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(if (isPcMotion()) 90 else 180),
        label = "collapsibleChevron"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(18.dp)
                        .rotate(chevronRotation)
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(if (isPcMotion()) 100 else 180)) +
                    fadeIn(tween(if (isPcMotion()) 80 else 150)),
                exit = shrinkVertically(tween(if (isPcMotion()) 80 else 160)) +
                    fadeOut(tween(if (isPcMotion()) 60 else 120))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content
                )
            }
        }
    }
}

// ============================================================================
// 3. POST-PROCESSING COLLAPSIBLE SECTIONS (100% FILAMENT 1.69.5 PIPELINE)
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> CompactChoiceChips(
    label: String,
    options: List<Pair<T, String>>,
    selectedValue: T,
    enabled: Boolean = true,
    useSecondaryContainer: Boolean = true,
    onSelect: (T) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            }
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            options.forEach { (value, text) ->
                val selected = selectedValue == value
                FilterChip(
                    selected = selected,
                    enabled = enabled,
                    onClick = { onSelect(value) },
                    label = { Text(text, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (useSecondaryContainer) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        selectedLabelColor = if (useSecondaryContainer) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        }
                    ),
                    modifier = Modifier.height(26.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostProcessAccordionContent(
    postProcess: PostProcessSettings,
    onUpdatePostProcess: ((PostProcessSettings) -> PostProcessSettings) -> Unit,
    onApplyEnvironmentPreset: (EnvironmentPreset) -> Unit
) {
    val envPresets = remember {
        listOf(
            EnvironmentPreset.STUDIO_NEUTRAL to "Studio Neutral",
            EnvironmentPreset.SUNSET_WARM to "Sunset Warm",
            EnvironmentPreset.CYBERPUNK_NEON to "Cyberpunk Neon",
            EnvironmentPreset.NIGHT_MOON to "Night Moon",
            EnvironmentPreset.OVERCAST_SOFT to "Overcast Soft"
        )
    }
    val toneMappers = remember {
        listOf(
            ToneMappingMode.ACES_FILMIC to "ACES Filmic",
            ToneMappingMode.AGX to "AgX",
            ToneMappingMode.FILMIC to "Filmic",
            ToneMappingMode.PBR_NEUTRAL to "PBR Neutral",
            ToneMappingMode.GT7 to "GT7",
            ToneMappingMode.GENERIC to "Generic",
            ToneMappingMode.LINEAR to "Linear"
        )
    }
    val qualityLevels = remember {
        listOf(
            FilamentQuality.LOW to "Low",
            FilamentQuality.MEDIUM to "Medium",
            FilamentQuality.HIGH to "High",
            FilamentQuality.ULTRA to "Ultra"
        )
    }
    val bloomBlendModes = remember {
        listOf(
            FilamentBloomBlendMode.ADD to "ADD",
            FilamentBloomBlendMode.INTERPOLATE to "INTERPOLATE"
        )
    }
    val aoTypes = remember {
        listOf(
            FilamentAoType.SAO to "SAO",
            FilamentAoType.GTAO to "GTAO"
        )
    }
    val aoResolutions = remember {
        listOf(
            0.5f to "0.5x Half",
            1.0f to "1.0x Full"
        )
    }
    val shadowTypes = remember {
        listOf(
            FilamentShadowType.PCF to "PCF",
            FilamentShadowType.VSM to "VSM",
            FilamentShadowType.DPCF to "DPCF",
            FilamentShadowType.PCSS to "PCSS"
        )
    }
    val msaaCounts = remember {
        listOf(
            2 to "2x",
            4 to "4x"
        )
    }

    // 1. Environment & Sky (expanded by default)
    CollapsibleSection(
        title = "Environment & Sky",
        icon = Icons.Rounded.Public,
        initiallyExpanded = true
    ) {
        CompactChoiceChips(
            label = "Environment Preset",
            options = envPresets,
            selectedValue = postProcess.environmentPreset,
            useSecondaryContainer = false,
            onSelect = onApplyEnvironmentPreset
        )
        LabeledCompactSlider(
            label = "Ambient IBL Intensity",
            value = postProcess.ambientIntensity.coerceIn(0f, 3.0f),
            valueRange = 0f..3.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.ambientIntensity),
            onValueChange = { v -> onUpdatePostProcess { it.copy(ambientIntensity = v) } }
        )
        CompactSwitchRow(
            label = "Show Skybox",
            checked = postProcess.showSkybox,
            enabled = true,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(showSkybox = checked) } }
        )
    }

    // 2. Tone Mapping & Color Grading (expanded by default)
    CollapsibleSection(
        title = "Tone Mapping & Color Grading",
        icon = Icons.Rounded.ColorLens,
        initiallyExpanded = true
    ) {
        CompactChoiceChips(
            label = "Tone Mapper",
            options = toneMappers,
            selectedValue = postProcess.toneMapping,
            enabled = postProcess.enabled,
            onSelect = { mode -> onUpdatePostProcess { it.copy(toneMapping = mode) } }
        )
        CompactChoiceChips(
            label = "Color Grading Quality",
            options = qualityLevels,
            selectedValue = postProcess.colorGradingQuality,
            enabled = postProcess.enabled,
            onSelect = { q -> onUpdatePostProcess { it.copy(colorGradingQuality = q) } }
        )
        LabeledCompactSlider(
            label = "Exposure",
            value = postProcess.exposure.coerceIn(0.2f, 3.0f),
            valueRange = 0.2f..3.0f,
            valueText = String.format(Locale.US, "%.2f EV", postProcess.exposure),
            enabled = postProcess.enabled,
            onValueChange = { v -> onUpdatePostProcess { it.copy(exposure = v) } }
        )
        LabeledCompactSlider(
            label = "Contrast",
            value = postProcess.contrast.coerceIn(0.5f, 1.8f),
            valueRange = 0.5f..1.8f,
            valueText = String.format(Locale.US, "%.2f", postProcess.contrast),
            enabled = postProcess.enabled,
            onValueChange = { v -> onUpdatePostProcess { it.copy(contrast = v) } }
        )
        LabeledCompactSlider(
            label = "Saturation",
            value = postProcess.saturation.coerceIn(0.0f, 2.0f),
            valueRange = 0.0f..2.0f,
            valueText = "${(postProcess.saturation * 100).roundToInt()}%",
            enabled = postProcess.enabled,
            onValueChange = { v -> onUpdatePostProcess { it.copy(saturation = v) } }
        )
        LabeledCompactSlider(
            label = "Vibrance",
            value = postProcess.vibrance.coerceIn(0.0f, 2.0f),
            valueRange = 0.0f..2.0f,
            valueText = "${(postProcess.vibrance * 100).roundToInt()}%",
            enabled = postProcess.enabled,
            onValueChange = { v -> onUpdatePostProcess { it.copy(vibrance = v) } }
        )
        LabeledCompactSlider(
            label = "White Balance Temperature",
            value = postProcess.temperature.coerceIn(-1.0f, 1.0f),
            valueRange = -1.0f..1.0f,
            valueText = String.format(Locale.US, "%+.2f", postProcess.temperature),
            enabled = postProcess.enabled,
            onValueChange = { v -> onUpdatePostProcess { it.copy(temperature = v) } }
        )
        LabeledCompactSlider(
            label = "White Balance Tint",
            value = postProcess.tint.coerceIn(-1.0f, 1.0f),
            valueRange = -1.0f..1.0f,
            valueText = String.format(Locale.US, "%+.2f", postProcess.tint),
            enabled = postProcess.enabled,
            onValueChange = { v -> onUpdatePostProcess { it.copy(tint = v) } }
        )
        LabeledCompactSlider(
            label = "Night Adaptation",
            value = postProcess.nightAdaptation.coerceIn(0.0f, 1.0f),
            valueRange = 0.0f..1.0f,
            valueText = "${(postProcess.nightAdaptation * 100).roundToInt()}%",
            enabled = postProcess.enabled,
            onValueChange = { v -> onUpdatePostProcess { it.copy(nightAdaptation = v) } }
        )
        CompactSwitchRow(
            label = "Luminance Scaling",
            checked = postProcess.luminanceScaling,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(luminanceScaling = checked) } }
        )
        CompactSwitchRow(
            label = "Gamut Mapping",
            checked = postProcess.gamutMapping,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(gamutMapping = checked) } }
        )
    }

    // 3. Bloom & Lens Flare (collapsed by default)
    CollapsibleSection(
        title = "Bloom & Lens Flare",
        icon = Icons.Rounded.AutoAwesome,
        initiallyExpanded = false
    ) {
        val bloomActive = postProcess.enabled && postProcess.bloomEnabled
        val flareActive = bloomActive && postProcess.bloomLensFlare

        CompactSwitchRow(
            label = "Bloom Enabled",
            checked = postProcess.bloomEnabled,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(bloomEnabled = checked) } }
        )
        LabeledCompactSlider(
            label = "Strength",
            value = postProcess.bloomStrength.coerceIn(0f, 1.2f),
            valueRange = 0f..1.2f,
            valueText = String.format(Locale.US, "%.2f", postProcess.bloomStrength),
            enabled = bloomActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(bloomStrength = v) } }
        )
        CompactSwitchRow(
            label = "Highlight Threshold",
            checked = postProcess.bloomThreshold,
            enabled = bloomActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(bloomThreshold = checked) } }
        )
        LabeledCompactSlider(
            label = "Highlight",
            value = postProcess.bloomHighlight.coerceIn(10f, 2000f),
            valueRange = 10f..2000f,
            valueText = String.format(Locale.US, "%.0f", postProcess.bloomHighlight),
            enabled = bloomActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(bloomHighlight = v) } }
        )
        LabeledCompactSlider(
            label = "Levels",
            value = postProcess.bloomLevels.coerceIn(3, 11).toFloat(),
            valueRange = 3f..11f,
            valueText = "${postProcess.bloomLevels}",
            enabled = bloomActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(bloomLevels = v.roundToInt().coerceIn(3, 11)) } }
        )
        LabeledCompactSlider(
            label = "Resolution",
            value = postProcess.bloomResolution.coerceIn(180, 720).toFloat(),
            valueRange = 180f..720f,
            valueText = "${postProcess.bloomResolution} px",
            enabled = bloomActive,
            onValueChange = { v ->
                val snapped = ((v / 20f).roundToInt() * 20).coerceIn(180, 720)
                onUpdatePostProcess { it.copy(bloomResolution = snapped) }
            }
        )
        CompactChoiceChips(
            label = "Bloom Quality",
            options = qualityLevels,
            selectedValue = postProcess.bloomQuality,
            enabled = bloomActive,
            onSelect = { q -> onUpdatePostProcess { it.copy(bloomQuality = q) } }
        )
        CompactChoiceChips(
            label = "Blend Mode",
            options = bloomBlendModes,
            selectedValue = postProcess.bloomBlendMode,
            enabled = bloomActive,
            onSelect = { mode -> onUpdatePostProcess { it.copy(bloomBlendMode = mode) } }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        CompactSwitchRow(
            label = "Lens Flare",
            checked = postProcess.bloomLensFlare,
            enabled = bloomActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(bloomLensFlare = checked) } }
        )
        CompactSwitchRow(
            label = "Starburst",
            checked = postProcess.bloomStarburst,
            enabled = flareActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(bloomStarburst = checked) } }
        )
        LabeledCompactSlider(
            label = "Chromatic Aberration",
            value = postProcess.bloomChromaticAberration.coerceIn(0f, 0.05f),
            valueRange = 0f..0.05f,
            valueText = String.format(Locale.US, "%.3f", postProcess.bloomChromaticAberration),
            enabled = flareActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(bloomChromaticAberration = v) } }
        )
        LabeledCompactSlider(
            label = "Ghost Count",
            value = postProcess.bloomGhostCount.coerceIn(0, 8).toFloat(),
            valueRange = 0f..8f,
            valueText = "${postProcess.bloomGhostCount}",
            enabled = flareActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(bloomGhostCount = v.roundToInt().coerceIn(0, 8)) } }
        )
        LabeledCompactSlider(
            label = "Halo Radius",
            value = postProcess.bloomHaloRadius.coerceIn(0.05f, 1.0f),
            valueRange = 0.05f..1.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.bloomHaloRadius),
            enabled = flareActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(bloomHaloRadius = v) } }
        )
        LabeledCompactSlider(
            label = "Halo Thickness",
            value = postProcess.bloomHaloThickness.coerceIn(0.01f, 0.5f),
            valueRange = 0.01f..0.5f,
            valueText = String.format(Locale.US, "%.2f", postProcess.bloomHaloThickness),
            enabled = flareActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(bloomHaloThickness = v) } }
        )
    }

    // 4. Ambient Occlusion (SSAO / GTAO) (collapsed by default)
    CollapsibleSection(
        title = "Ambient Occlusion (SSAO / GTAO)",
        icon = Icons.Rounded.BlurOn,
        initiallyExpanded = false
    ) {
        val aoActive = postProcess.enabled && postProcess.ssaoEnabled
        val selectedAoRes = if (postProcess.ssaoResolution >= 0.75f) 1.0f else 0.5f

        CompactSwitchRow(
            label = "Ambient Occlusion Enabled",
            checked = postProcess.ssaoEnabled,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(ssaoEnabled = checked) } }
        )
        CompactChoiceChips(
            label = "AO Type",
            options = aoTypes,
            selectedValue = postProcess.aoType,
            enabled = aoActive,
            onSelect = { type -> onUpdatePostProcess { it.copy(aoType = type) } }
        )
        CompactChoiceChips(
            label = "Quality",
            options = qualityLevels,
            selectedValue = postProcess.ssaoQuality,
            enabled = aoActive,
            onSelect = { q -> onUpdatePostProcess { it.copy(ssaoQuality = q) } }
        )
        CompactChoiceChips(
            label = "Low-Pass Filter",
            options = qualityLevels,
            selectedValue = postProcess.ssaoLowPassFilter,
            enabled = aoActive,
            onSelect = { q -> onUpdatePostProcess { it.copy(ssaoLowPassFilter = q) } }
        )
        CompactChoiceChips(
            label = "Upsampling",
            options = qualityLevels,
            selectedValue = postProcess.ssaoUpsampling,
            enabled = aoActive,
            onSelect = { q -> onUpdatePostProcess { it.copy(ssaoUpsampling = q) } }
        )
        LabeledCompactSlider(
            label = "Radius",
            value = postProcess.ssaoRadius.coerceIn(0.05f, 1.5f),
            valueRange = 0.05f..1.5f,
            valueText = String.format(Locale.US, "%.2f m", postProcess.ssaoRadius),
            enabled = aoActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(ssaoRadius = v) } }
        )
        LabeledCompactSlider(
            label = "Intensity",
            value = postProcess.ssaoIntensity.coerceIn(0f, 2.0f),
            valueRange = 0f..2.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.ssaoIntensity),
            enabled = aoActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(ssaoIntensity = v) } }
        )
        LabeledCompactSlider(
            label = "Power",
            value = postProcess.ssaoPower.coerceIn(0.2f, 4.0f),
            valueRange = 0.2f..4.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.ssaoPower),
            enabled = aoActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(ssaoPower = v) } }
        )
        LabeledCompactSlider(
            label = "Bias",
            value = postProcess.ssaoBias.coerceIn(0.001f, 0.08f),
            valueRange = 0.001f..0.08f,
            valueText = String.format(Locale.US, "%.3f", postProcess.ssaoBias),
            enabled = aoActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(ssaoBias = v) } }
        )
        LabeledCompactSlider(
            label = "Bilateral Threshold",
            value = postProcess.ssaoBilateralThreshold.coerceIn(0.01f, 0.5f),
            valueRange = 0.01f..0.5f,
            valueText = String.format(Locale.US, "%.2f", postProcess.ssaoBilateralThreshold),
            enabled = aoActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(ssaoBilateralThreshold = v) } }
        )
        LabeledCompactSlider(
            label = "Min Horizon Angle",
            value = postProcess.ssaoMinHorizonAngleRad.coerceIn(0.0f, 0.5f),
            valueRange = 0.0f..0.5f,
            valueText = String.format(Locale.US, "%.2f rad", postProcess.ssaoMinHorizonAngleRad),
            enabled = aoActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(ssaoMinHorizonAngleRad = v) } }
        )
        CompactChoiceChips(
            label = "Resolution",
            options = aoResolutions,
            selectedValue = selectedAoRes,
            enabled = aoActive,
            onSelect = { res -> onUpdatePostProcess { it.copy(ssaoResolution = res) } }
        )
        CompactSwitchRow(
            label = "Bent Normals",
            checked = postProcess.ssaoBentNormals,
            enabled = aoActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(ssaoBentNormals = checked) } }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        CompactSwitchRow(
            label = "SSCT Contact Shadows",
            checked = postProcess.ssctEnabled,
            enabled = aoActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(ssctEnabled = checked) } }
        )
        LabeledCompactSlider(
            label = "SSCT Intensity",
            value = postProcess.ssctIntensity.coerceIn(0f, 2.0f),
            valueRange = 0f..2.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.ssctIntensity),
            enabled = aoActive && postProcess.ssctEnabled,
            onValueChange = { v -> onUpdatePostProcess { it.copy(ssctIntensity = v) } }
        )
    }

    // 5. Depth of Field (DOF) (collapsed by default)
    CollapsibleSection(
        title = "Depth of Field (DOF)",
        icon = Icons.Rounded.Videocam,
        initiallyExpanded = false
    ) {
        val dofActive = postProcess.enabled && postProcess.dofEnabled

        CompactSwitchRow(
            label = "DOF Enabled",
            checked = postProcess.dofEnabled,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(dofEnabled = checked) } }
        )
        LabeledCompactSlider(
            label = "CoC Scale",
            value = postProcess.dofCocScale.coerceIn(0.1f, 4.0f),
            valueRange = 0.1f..4.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.dofCocScale),
            enabled = dofActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(dofCocScale = v) } }
        )
        LabeledCompactSlider(
            label = "Max Aperture Diameter",
            value = postProcess.dofMaxApertureDiameter.coerceIn(0.001f, 0.05f),
            valueRange = 0.001f..0.05f,
            valueText = String.format(Locale.US, "%.3f m", postProcess.dofMaxApertureDiameter),
            enabled = dofActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(dofMaxApertureDiameter = v) } }
        )
        CompactSwitchRow(
            label = "Native Resolution",
            checked = postProcess.dofNativeResolution,
            enabled = dofActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(dofNativeResolution = checked) } }
        )
    }

    // 6. Screen-Space Reflections (SSR) (collapsed by default)
    CollapsibleSection(
        title = "Screen-Space Reflections (SSR)",
        icon = Icons.Rounded.AutoFixHigh,
        initiallyExpanded = false
    ) {
        val ssrActive = postProcess.enabled && postProcess.ssrEnabled

        CompactSwitchRow(
            label = "SSR Enabled",
            checked = postProcess.ssrEnabled,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(ssrEnabled = checked) } }
        )
        LabeledCompactSlider(
            label = "Thickness",
            value = postProcess.ssrThickness.coerceIn(0.01f, 1.0f),
            valueRange = 0.01f..1.0f,
            valueText = String.format(Locale.US, "%.2f m", postProcess.ssrThickness),
            enabled = ssrActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(ssrThickness = v) } }
        )
        LabeledCompactSlider(
            label = "Bias",
            value = postProcess.ssrBias.coerceIn(0.001f, 0.1f),
            valueRange = 0.001f..0.1f,
            valueText = String.format(Locale.US, "%.3f", postProcess.ssrBias),
            enabled = ssrActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(ssrBias = v) } }
        )
        LabeledCompactSlider(
            label = "Max Distance",
            value = postProcess.ssrMaxDistance.coerceIn(1.0f, 30.0f),
            valueRange = 1.0f..30.0f,
            valueText = String.format(Locale.US, "%.1f m", postProcess.ssrMaxDistance),
            enabled = ssrActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(ssrMaxDistance = v) } }
        )
        LabeledCompactSlider(
            label = "Stride",
            value = postProcess.ssrStride.coerceIn(1.0f, 8.0f),
            valueRange = 1.0f..8.0f,
            valueText = String.format(Locale.US, "%.1f px", postProcess.ssrStride),
            enabled = ssrActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(ssrStride = v) } }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        CompactSwitchRow(
            label = "Screen-Space Refraction",
            checked = postProcess.screenSpaceRefraction,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(screenSpaceRefraction = checked) } }
        )
    }

    // 7. Shadows (Filament) (collapsed by default)
    CollapsibleSection(
        title = "Shadows (Filament)",
        icon = RoModelIcons.ShadowMap,
        initiallyExpanded = false
    ) {
        val shadowsActive = postProcess.shadowingEnabled

        CompactSwitchRow(
            label = "Shadowing Enabled",
            checked = postProcess.shadowingEnabled,
            enabled = true,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(shadowingEnabled = checked) } }
        )
        CompactChoiceChips(
            label = "Shadow Type",
            options = shadowTypes,
            selectedValue = postProcess.shadowType,
            enabled = shadowsActive,
            onSelect = { type -> onUpdatePostProcess { it.copy(shadowType = type) } }
        )
        LabeledCompactSlider(
            label = "Soft Shadow Penumbra Scale",
            value = postProcess.softShadowPenumbraScale.coerceIn(0.1f, 5.0f),
            valueRange = 0.1f..5.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.softShadowPenumbraScale),
            enabled = shadowsActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(softShadowPenumbraScale = v) } }
        )
        LabeledCompactSlider(
            label = "Penumbra Ratio Scale",
            value = postProcess.softShadowPenumbraRatioScale.coerceIn(0.1f, 5.0f),
            valueRange = 0.1f..5.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.softShadowPenumbraRatioScale),
            enabled = shadowsActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(softShadowPenumbraRatioScale = v) } }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        LabeledCompactSlider(
            label = "VSM Light Bleed Reduction",
            value = postProcess.vsmLightBleedReduction.coerceIn(0.0f, 1.0f),
            valueRange = 0.0f..1.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.vsmLightBleedReduction),
            enabled = shadowsActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(vsmLightBleedReduction = v) } }
        )
        LabeledCompactSlider(
            label = "VSM Anisotropy",
            value = postProcess.vsmAnisotropy.coerceIn(0, 8).toFloat(),
            valueRange = 0f..8f,
            valueText = "${postProcess.vsmAnisotropy}x",
            enabled = shadowsActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(vsmAnisotropy = v.roundToInt().coerceIn(0, 8)) } }
        )
        CompactSwitchRow(
            label = "VSM Mipmapping",
            checked = postProcess.vsmMipmapping,
            enabled = shadowsActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(vsmMipmapping = checked) } }
        )
        CompactSwitchRow(
            label = "VSM High Precision",
            checked = postProcess.vsmHighPrecision,
            enabled = shadowsActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(vsmHighPrecision = checked) } }
        )
    }

    // 8. Vignette & Fog (collapsed by default)
    CollapsibleSection(
        title = "Vignette & Fog",
        icon = Icons.Rounded.Vignette,
        initiallyExpanded = false
    ) {
        val vignetteActive = postProcess.enabled && postProcess.vignetteEnabled
        val fogActive = postProcess.enabled && postProcess.fogEnabled

        CompactSwitchRow(
            label = "Vignette Enabled",
            checked = postProcess.vignetteEnabled,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(vignetteEnabled = checked) } }
        )
        LabeledCompactSlider(
            label = "Strength",
            value = postProcess.vignetteStrength.coerceIn(0f, 1.0f),
            valueRange = 0f..1.0f,
            valueText = "${(postProcess.vignetteStrength * 100).roundToInt()}%",
            enabled = vignetteActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(vignetteStrength = v) } }
        )
        LabeledCompactSlider(
            label = "MidPoint",
            value = postProcess.vignetteMidPoint.coerceIn(0f, 1.0f),
            valueRange = 0f..1.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.vignetteMidPoint),
            enabled = vignetteActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(vignetteMidPoint = v) } }
        )
        LabeledCompactSlider(
            label = "Roundness",
            value = postProcess.vignetteRoundness.coerceIn(0f, 1.0f),
            valueRange = 0f..1.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.vignetteRoundness),
            enabled = vignetteActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(vignetteRoundness = v) } }
        )
        LabeledCompactSlider(
            label = "Feather",
            value = postProcess.vignetteFeather.coerceIn(0.05f, 1.0f),
            valueRange = 0.05f..1.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.vignetteFeather),
            enabled = vignetteActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(vignetteFeather = v) } }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        CompactSwitchRow(
            label = "Fog Enabled",
            checked = postProcess.fogEnabled,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(fogEnabled = checked) } }
        )
        LabeledCompactSlider(
            label = "Density",
            value = postProcess.fogDensity.coerceIn(0f, 0.3f),
            valueRange = 0f..0.3f,
            valueText = String.format(Locale.US, "%.3f", postProcess.fogDensity),
            enabled = fogActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(fogDensity = v) } }
        )
        LabeledCompactSlider(
            label = "Start Distance",
            value = postProcess.fogDistance.coerceIn(0f, 30f),
            valueRange = 0f..30f,
            valueText = String.format(Locale.US, "%.1f m", postProcess.fogDistance),
            enabled = fogActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(fogDistance = v) } }
        )
        LabeledCompactSlider(
            label = "CutOff Distance",
            value = postProcess.fogCutOffDistance.coerceIn(10f, 2000f),
            valueRange = 10f..2000f,
            valueText = String.format(Locale.US, "%.0f m", postProcess.fogCutOffDistance),
            enabled = fogActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(fogCutOffDistance = v) } }
        )
        LabeledCompactSlider(
            label = "Height",
            value = postProcess.fogHeight.coerceIn(-10f, 20f),
            valueRange = -10f..20f,
            valueText = String.format(Locale.US, "%.1f m", postProcess.fogHeight),
            enabled = fogActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(fogHeight = v) } }
        )
        LabeledCompactSlider(
            label = "Height Falloff",
            value = postProcess.fogHeightFalloff.coerceIn(0.05f, 5.0f),
            valueRange = 0.05f..5.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.fogHeightFalloff),
            enabled = fogActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(fogHeightFalloff = v) } }
        )
        LabeledCompactSlider(
            label = "Max Opacity",
            value = postProcess.fogMaxOpacity.coerceIn(0f, 1.0f),
            valueRange = 0f..1.0f,
            valueText = "${(postProcess.fogMaxOpacity * 100).roundToInt()}%",
            enabled = fogActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(fogMaxOpacity = v) } }
        )
        CompactSwitchRow(
            label = "Fog Color From IBL",
            checked = postProcess.fogColorFromIbl,
            enabled = fogActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(fogColorFromIbl = checked) } }
        )
        LabeledCompactSlider(
            label = "In-Scattering Start",
            value = postProcess.fogInScatteringStart.coerceIn(0f, 50f),
            valueRange = 0f..50f,
            valueText = String.format(Locale.US, "%.1f m", postProcess.fogInScatteringStart),
            enabled = fogActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(fogInScatteringStart = v) } }
        )
        LabeledCompactSlider(
            label = "In-Scattering Size",
            value = postProcess.fogInScatteringSize.coerceIn(-1.0f, 5.0f),
            valueRange = -1.0f..5.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.fogInScatteringSize),
            enabled = fogActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(fogInScatteringSize = v) } }
        )
    }

    // 9. Anti-Aliasing & Pipeline (collapsed by default)
    CollapsibleSection(
        title = "Anti-Aliasing & Pipeline",
        icon = Icons.Rounded.HighQuality,
        initiallyExpanded = false
    ) {
        val msaaActive = postProcess.enabled && postProcess.msaaEnabled
        val taaActive = postProcess.enabled && postProcess.taaEnabled
        val selectedMsaa = if (postProcess.msaaSampleCount <= 2) 2 else 4

        CompactChoiceChips(
            label = "HDR Buffer Quality",
            options = qualityLevels,
            selectedValue = postProcess.hdrQuality,
            enabled = true,
            onSelect = { q -> onUpdatePostProcess { it.copy(hdrQuality = q) } }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        CompactSwitchRow(
            label = "FXAA Anti-Aliasing",
            checked = postProcess.fxaaEnabled,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(fxaaEnabled = checked) } }
        )
        CompactSwitchRow(
            label = "MSAA",
            checked = postProcess.msaaEnabled,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(msaaEnabled = checked) } }
        )
        CompactChoiceChips(
            label = "MSAA Sample Count",
            options = msaaCounts,
            selectedValue = selectedMsaa,
            enabled = msaaActive,
            onSelect = { count -> onUpdatePostProcess { it.copy(msaaSampleCount = count) } }
        )
        CompactSwitchRow(
            label = "MSAA Custom Resolve",
            checked = postProcess.msaaCustomResolve,
            enabled = msaaActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(msaaCustomResolve = checked) } }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        CompactSwitchRow(
            label = "TAA (Temporal AA)",
            checked = postProcess.taaEnabled,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(taaEnabled = checked) } }
        )
        LabeledCompactSlider(
            label = "TAA Feedback",
            value = postProcess.taaFeedback.coerceIn(0.01f, 0.5f),
            valueRange = 0.01f..0.5f,
            valueText = String.format(Locale.US, "%.2f", postProcess.taaFeedback),
            enabled = taaActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(taaFeedback = v) } }
        )
        LabeledCompactSlider(
            label = "TAA Sharpness",
            value = postProcess.taaSharpness.coerceIn(0.0f, 1.0f),
            valueRange = 0.0f..1.0f,
            valueText = String.format(Locale.US, "%.2f", postProcess.taaSharpness),
            enabled = taaActive,
            onValueChange = { v -> onUpdatePostProcess { it.copy(taaSharpness = v) } }
        )
        CompactSwitchRow(
            label = "Prevent Flickering",
            checked = postProcess.taaPreventFlickering,
            enabled = taaActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(taaPreventFlickering = checked) } }
        )
        CompactSwitchRow(
            label = "History Reprojection",
            checked = postProcess.taaHistoryReprojection,
            enabled = taaActive,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(taaHistoryReprojection = checked) } }
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        CompactSwitchRow(
            label = "Temporal Dithering",
            checked = postProcess.ditheringEnabled,
            enabled = postProcess.enabled,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(ditheringEnabled = checked) } }
        )
        CompactSwitchRow(
            label = "Guard Band",
            checked = postProcess.guardBandEnabled,
            enabled = true,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(guardBandEnabled = checked) } }
        )
        CompactSwitchRow(
            label = "Frustum Culling",
            checked = postProcess.frustumCullingEnabled,
            enabled = true,
            onCheckedChange = { checked -> onUpdatePostProcess { it.copy(frustumCullingEnabled = checked) } }
        )
    }
}

// ============================================================================
// 4. TRANSFORM SECTION (UNLIMITED NUMERIC INPUT + RELATIVE OFFSET SCRUB + LOCK)
// ============================================================================

private data class QuickMeshOp(
    val opId: String,
    val label: String
)

private val QUICK_MESH_OPS = listOf(
    QuickMeshOp("extrude", "Extrude"),
    QuickMeshOp("inset", "Inset"),
    QuickMeshOp("subdivide", "Subdivide"),
    QuickMeshOp("bevel", "Bevel"),
    QuickMeshOp("flipnormals", "Flip"),
    QuickMeshOp("mirrorx", "Mirror X"),
    QuickMeshOp("arrayx", "Array X"),
    QuickMeshOp("uvbox", "UV Box")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransformSectionContent(
    selectedNode: SceneNode,
    onUpdatePosition: (Vec3, Boolean) -> Unit,
    onUpdateRotation: (Vec3, Boolean) -> Unit,
    onUpdateScale: (Vec3, Boolean) -> Unit,
    onResetTransform: () -> Unit,
    onMeshOp: (String) -> Unit
) {
    val t = selectedNode.transform
    val enabled = !selectedNode.locked
    var uniformScale by remember(selectedNode.id) { mutableStateOf(false) }

    // Top Action Bar: Uniform Scale Lock + Reset Transform
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = { uniformScale = !uniformScale },
            shape = RoundedCornerShape(10.dp),
            color = if (uniformScale) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            border = BorderStroke(
                1.dp,
                if (uniformScale) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                }
            ),
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (uniformScale) Icons.Rounded.Link else Icons.Rounded.LinkOff,
                    contentDescription = "Uniform Scale Lock",
                    tint = if (uniformScale) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (uniformScale) "Uniform Lock" else "Free Scale",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (uniformScale) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1
                )
            }
        }

        FilledTonalButton(
            onClick = onResetTransform,
            enabled = enabled,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
            modifier = Modifier.height(30.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = "Reset Transform",
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text("Reset", style = MaterialTheme.typography.labelSmall)
        }
    }

    // Position (Unlimited numeric + offset scrub)
    UnlimitedTransformGroup(
        title = "Position",
        vec = t.position,
        nudgeStep = 0.25f,
        baseScrubDelta = 2.0f,
        minValue = null,
        enabled = enabled,
        onChange = { next, pushUndo -> onUpdatePosition(next, pushUndo) }
    )

    // Rotation (Unlimited degrees + offset scrub)
    UnlimitedTransformGroup(
        title = "Rotation (°)",
        vec = t.rotationDeg,
        nudgeStep = 5.0f,
        baseScrubDelta = 45.0f,
        minValue = null,
        enabled = enabled,
        onChange = { next, pushUndo -> onUpdateRotation(next, pushUndo) }
    )

    // Scale (Unlimited upper bound! Relative offset scrub + uniform lock)
    UnlimitedTransformGroup(
        title = if (uniformScale) "Scale (Uniform)" else "Scale",
        vec = t.scale,
        nudgeStep = 0.1f,
        baseScrubDelta = 1.0f,
        minValue = 0.001f,
        proportionalScrub = true,
        enabled = enabled,
        onChange = { next, pushUndo ->
            if (uniformScale) {
                val cur = t.scale
                val ratio = when {
                    abs(next.x - cur.x) > 1e-5f -> if (abs(cur.x) > 1e-4f) next.x / cur.x else next.x
                    abs(next.y - cur.y) > 1e-5f -> if (abs(cur.y) > 1e-4f) next.y / cur.y else next.y
                    abs(next.z - cur.z) > 1e-5f -> if (abs(cur.z) > 1e-4f) next.z / cur.z else next.z
                    else -> 1f
                }
                val scaled = Vec3(
                    x = (cur.x * ratio).coerceAtLeast(0.001f),
                    y = (cur.y * ratio).coerceAtLeast(0.001f),
                    z = (cur.z * ratio).coerceAtLeast(0.001f)
                )
                onUpdateScale(scaled, pushUndo)
            } else {
                onUpdateScale(next, pushUndo)
            }
        }
    )

    if (selectedNode.mesh != null) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        Text(
            text = "Mesh Modeling",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            QUICK_MESH_OPS.forEach { op ->
                FilledTonalButton(
                    onClick = { onMeshOp(op.opId) },
                    enabled = enabled,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier.height(28.dp)
                ) {
                    Text(
                        text = op.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun UnlimitedTransformGroup(
    title: String,
    vec: Vec3,
    nudgeStep: Float,
    baseScrubDelta: Float,
    minValue: Float?,
    proportionalScrub: Boolean = false,
    enabled: Boolean,
    onChange: (Vec3, Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            UnlimitedAxisRow(
                axis = "X",
                axisColor = Color(0xFFFF6B6B),
                value = vec.x,
                nudgeStep = nudgeStep,
                baseScrubDelta = baseScrubDelta,
                minValue = minValue,
                proportionalScrub = proportionalScrub,
                enabled = enabled,
                onValueChange = { nextX, pushUndo -> onChange(Vec3(nextX, vec.y, vec.z), pushUndo) }
            )
            UnlimitedAxisRow(
                axis = "Y",
                axisColor = Color(0xFF69DB7C),
                value = vec.y,
                nudgeStep = nudgeStep,
                baseScrubDelta = baseScrubDelta,
                minValue = minValue,
                proportionalScrub = proportionalScrub,
                enabled = enabled,
                onValueChange = { nextY, pushUndo -> onChange(Vec3(vec.x, nextY, vec.z), pushUndo) }
            )
            UnlimitedAxisRow(
                axis = "Z",
                axisColor = Color(0xFF4DABF7),
                value = vec.z,
                nudgeStep = nudgeStep,
                baseScrubDelta = baseScrubDelta,
                minValue = minValue,
                proportionalScrub = proportionalScrub,
                enabled = enabled,
                onValueChange = { nextZ, pushUndo -> onChange(Vec3(vec.x, vec.y, nextZ), pushUndo) }
            )
        }
    }
}

private fun formatEditableFloat(value: Float): String {
    val cleaned = if (abs(value) < 1e-4f) 0f else value
    val formatted = String.format(Locale.US, "%.2f", cleaned)
    return if (formatted.endsWith(".00")) {
        formatted.dropLast(3)
    } else if (formatted.endsWith("0") && formatted.contains(".")) {
        formatted.dropLast(1)
    } else {
        formatted
    }
}

@Composable
private fun UnlimitedAxisRow(
    axis: String,
    axisColor: Color,
    value: Float,
    nudgeStep: Float,
    baseScrubDelta: Float,
    minValue: Float?,
    proportionalScrub: Boolean,
    enabled: Boolean,
    onValueChange: (Float, Boolean) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var textValue by remember { mutableStateOf(formatEditableFloat(value)) }
    var isFocused by remember { mutableStateOf(false) }

    // Relative offset scrub state (-1f..1f centered at 0f, snaps back on release)
    var scrubOffset by remember { mutableFloatStateOf(0f) }
    var dragStartValue by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(value, isFocused) {
        if (!isFocused) {
            textValue = formatEditableFloat(value)
        }
    }

    fun sanitize(v: Float): Float = if (minValue != null) v.coerceAtLeast(minValue) else v

    fun commitTypedValue() {
        val parsed = textValue.trim().replace(',', '.').toFloatOrNull()
        if (parsed != null && parsed.isFinite()) {
            val safe = sanitize(parsed)
            textValue = formatEditableFloat(safe)
            if (abs(safe - value) > 1e-5f) {
                onValueChange(safe, true)
            }
        } else {
            textValue = formatEditableFloat(value)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Axis Badge
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(axisColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = axis,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = axisColor
                )
            }

            // Minus Nudge Button
            Surface(
                onClick = {
                    val step = if (proportionalScrub) max(nudgeStep, abs(value) * 0.1f) else nudgeStep
                    onValueChange(sanitize(value - step), true)
                },
                enabled = enabled,
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease $axis",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }

            // Editable Unlimited Numeric Input Pill
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.75f),
                border = BorderStroke(
                    width = if (isFocused) 1.5.dp else 1.dp,
                    color = if (isFocused) axisColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp)
                ) {
                    BasicTextField(
                        value = textValue,
                        onValueChange = { textValue = it },
                        enabled = enabled,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelSmall.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(axisColor),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                commitTypedValue()
                                focusManager.clearFocus()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                if (isFocused && !focusState.isFocused) {
                                    commitTypedValue()
                                }
                                isFocused = focusState.isFocused
                            }
                    )
                }
            }

            // Plus Nudge Button
            Surface(
                onClick = {
                    val step = if (proportionalScrub) max(nudgeStep, abs(value) * 0.1f) else nudgeStep
                    onValueChange(sanitize(value + step), true)
                },
                enabled = enabled,
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(24.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase $axis",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        // Centered Relative Offset Scrub Slider (-1..1 -> snaps back to 0 on release, no upper cap!)
        Slider(
            value = scrubOffset,
            onValueChange = { offset ->
                val anchor = dragStartValue ?: value.also { dragStartValue = it }
                scrubOffset = offset
                val dynamicRange = if (proportionalScrub) {
                    max(baseScrubDelta, abs(anchor) * 0.5f)
                } else {
                    baseScrubDelta
                }
                val candidate = sanitize(anchor + offset * dynamicRange)
                onValueChange(candidate, false)
            },
            onValueChangeFinished = {
                val anchor = dragStartValue
                if (anchor != null) {
                    val dynamicRange = if (proportionalScrub) {
                        max(baseScrubDelta, abs(anchor) * 0.5f)
                    } else {
                        baseScrubDelta
                    }
                    val finalVal = sanitize(anchor + scrubOffset * dynamicRange)
                    onValueChange(finalVal, true)
                }
                scrubOffset = 0f
                dragStartValue = null
            },
            valueRange = -1f..1f,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = axisColor,
                activeTrackColor = axisColor.copy(alpha = 0.65f),
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
        )
    }
}

// ============================================================================
// 5. MATERIAL & LIGHT SECTIONS
// ============================================================================

private val MATERIAL_SWATCHES: List<FloatArray> = listOf(
    floatArrayOf(0.84f, 0.86f, 0.90f, 1.0f),
    floatArrayOf(0.95f, 0.34f, 0.34f, 1.0f),
    floatArrayOf(0.98f, 0.65f, 0.22f, 1.0f),
    floatArrayOf(0.96f, 0.84f, 0.28f, 1.0f),
    floatArrayOf(0.32f, 0.82f, 0.56f, 1.0f),
    floatArrayOf(0.24f, 0.78f, 0.88f, 1.0f),
    floatArrayOf(0.35f, 0.54f, 0.96f, 1.0f),
    floatArrayOf(0.68f, 0.44f, 0.96f, 1.0f),
    floatArrayOf(0.92f, 0.44f, 0.74f, 1.0f),
    floatArrayOf(0.56f, 0.40f, 0.28f, 1.0f),
    floatArrayOf(0.24f, 0.26f, 0.31f, 1.0f),
    floatArrayOf(0.08f, 0.09f, 0.11f, 1.0f)
)

private val LIGHT_COLOR_SWATCHES: List<FloatArray> = listOf(
    floatArrayOf(1.00f, 1.00f, 1.00f),
    floatArrayOf(1.00f, 0.95f, 0.84f),
    floatArrayOf(1.00f, 0.78f, 0.50f),
    floatArrayOf(1.00f, 0.52f, 0.30f),
    floatArrayOf(0.76f, 0.88f, 1.00f),
    floatArrayOf(0.32f, 0.84f, 1.00f),
    floatArrayOf(0.94f, 0.36f, 0.86f),
    floatArrayOf(0.45f, 0.96f, 0.62f)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaterialSectionContent(
    selectedNode: SceneNode,
    isWireframeMode: Boolean,
    onUpdateMaterial: ((MaterialData) -> MaterialData) -> Unit,
    onToggleWireframeOverlay: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val mat = selectedNode.material.sanitized()
    if (selectedNode.locked) {
        Text(
            text = "Locked — unlock this node to edit its material",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error
        )
    }
    val baseColor = Color(
        red = mat.baseColor.getOrElse(0) { 0.8f }.coerceIn(0f, 1f),
        green = mat.baseColor.getOrElse(1) { 0.8f }.coerceIn(0f, 1f),
        blue = mat.baseColor.getOrElse(2) { 0.8f }.coerceIn(0f, 1f),
        alpha = 1f
    )
    var activeTextureSlot by remember { mutableStateOf<String?>(null) }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val slot = activeTextureSlot
        if (uri != null && slot != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val uriStr = uri.toString()
            onUpdateMaterial { cur ->
                when (slot) {
                    "albedo" -> cur.copy(albedoTextureUri = uriStr)
                    "normal" -> cur.copy(normalTextureUri = uriStr)
                    "roughness" -> cur.copy(roughnessTextureUri = uriStr, roughness = 1f)
                    "metallic" -> cur.copy(metallicTextureUri = uriStr, metallic = 1f)
                    "ao" -> cur.copy(aoTextureUri = uriStr)
                    "emissive" -> cur.copy(emissiveTextureUri = uriStr)
                    else -> cur
                }
            }
        }
        activeTextureSlot = null
    }

    fun pickTexture(slot: String) {
        activeTextureSlot = slot
        imagePicker.launch(arrayOf("image/*"))
    }

    Text(
        text = "Material Presets",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val presets = listOf(
        "Plastic" to MaterialPresetKind.PLASTIC,
        "Metal" to MaterialPresetKind.METAL,
        "Glass" to MaterialPresetKind.GLASS,
        "Clay" to MaterialPresetKind.CLAY,
        "Neon" to MaterialPresetKind.NEON
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        presets.forEach { (label, preset) ->
            Surface(
                enabled = !selectedNode.locked,
                onClick = { onUpdateMaterial { m -> MaterialMath.applyPreset(m, preset) } },
                shape = RoundedCornerShape(9.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    if (MaterialMath.matchesPreset(mat, preset)) 2.dp else 1.dp,
                    if (MaterialMath.matchesPreset(mat, preset)) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    }
                )
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

    // 1. Transparency & Shading (Godot StandardMaterial3D)
    CompactChoiceChips(
        label = "Transparency / Alpha Mode",
        options = listOf(
            MaterialAlphaMode.OPAQUE to "Opaque",
            MaterialAlphaMode.MASK to "Scissor",
            MaterialAlphaMode.BLEND to "Blend"
        ),
        selectedValue = mat.alphaMode,
        enabled = !selectedNode.locked,
        onSelect = { mode ->
            onUpdateMaterial { cur ->
                if (mode == MaterialAlphaMode.OPAQUE) {
                    cur.copy(
                        alphaMode = mode,
                        opacity = 1f,
                        baseColor = floatArrayOf(
                            cur.baseColor.getOrElse(0) { 0.8f },
                            cur.baseColor.getOrElse(1) { 0.8f },
                            cur.baseColor.getOrElse(2) { 0.8f },
                            1f
                        )
                    )
                } else {
                    cur.copy(alphaMode = mode)
                }
            }
        }
    )
    run {
        LabeledCompactSlider(
            label = "Alpha / Opacity",
            value = mat.opacity,
            valueRange = 0f..1f,
            valueText = "${(mat.opacity * 100).roundToInt()}%",
        enabled = !selectedNode.locked,
            onValueChange = { op ->
                onUpdateMaterial { cur ->
                    cur.copy(
                        opacity = op,
                        alphaMode = if (op < 0.999f && cur.alphaMode == MaterialAlphaMode.OPAQUE) MaterialAlphaMode.BLEND else cur.alphaMode
                    )
                }
            }
        )
    }
    if (mat.alphaMode == MaterialAlphaMode.MASK) {
        LabeledCompactSlider(
            label = "Alpha Scissor Threshold",
            value = mat.alphaCutoff,
            valueRange = 0.01f..0.99f,
            valueText = String.format("%.2f", mat.alphaCutoff),
        enabled = !selectedNode.locked,
            onValueChange = { cut -> onUpdateMaterial { it.copy(alphaCutoff = cut) } }
        )
    }
    CompactSwitchRow(
        label = "Double-Sided (No Cull)",
        checked = mat.doubleSided,
        enabled = !selectedNode.locked,
        onCheckedChange = { ds -> onUpdateMaterial { it.copy(doubleSided = ds) } }
    )
    CompactSwitchRow(
        label = "Unshaded (Shadeless)",
        checked = mat.unshaded,
        enabled = !selectedNode.locked,
        onCheckedChange = { u -> onUpdateMaterial { it.copy(unshaded = u) } }
    )
    CompactSwitchRow(
        label = "Cast Shadows",
        checked = mat.castShadows,
        enabled = !selectedNode.locked,
        onCheckedChange = { cs -> onUpdateMaterial { it.copy(castShadows = cs) } }
    )
    CompactSwitchRow(
        label = "Receive Shadows",
        checked = mat.receiveShadows,
        enabled = !selectedNode.locked,
        onCheckedChange = { rs -> onUpdateMaterial { it.copy(receiveShadows = rs) } }
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

    // 2. Albedo (Color + Custom Image Texture)
    Text(
        text = "Albedo",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(baseColor)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(6.dp))
        )
        Text(
            text = "Base Color",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = String.format(
                "#%02X%02X%02X",
                (mat.baseColor.getOrElse(0) { 0.8f } * 255).roundToInt().coerceIn(0, 255),
                (mat.baseColor.getOrElse(1) { 0.8f } * 255).roundToInt().coerceIn(0, 255),
                (mat.baseColor.getOrElse(2) { 0.8f } * 255).roundToInt().coerceIn(0, 255)
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MATERIAL_SWATCHES.forEach { rgb ->
            val swatchColor = Color(rgb[0], rgb[1], rgb[2], 1f)
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), CircleShape)
                    .clickable(enabled = !selectedNode.locked) {
                        onUpdateMaterial { cur ->
                            cur.copy(baseColor = floatArrayOf(rgb[0], rgb[1], rgb[2], cur.baseColor.getOrElse(3) { 1f }))
                        }
                    }
            )
        }
    }
    val curHue = remember(mat.baseColor.contentHashCode()) {
        rgbToHue(mat.baseColor.getOrElse(0) { 0.8f }, mat.baseColor.getOrElse(1) { 0.8f }, mat.baseColor.getOrElse(2) { 0.8f })
    }
    LabeledCompactSlider(
        label = "Hue",
        value = curHue,
        valueRange = 0f..360f,
        valueText = "${curHue.roundToInt()}°",
        enabled = !selectedNode.locked,
        onValueChange = { hue ->
            val shifted = MaterialMath.hueShift(mat.baseColor, hue)
            val r = shifted[0]
            val g = shifted[1]
            val b = shifted[2]
            onUpdateMaterial { cur ->
                cur.copy(baseColor = floatArrayOf(r, g, b, cur.baseColor.getOrElse(3) { 1f }))
            }
        }
    )
    val curSaturation = rgbSaturation(
        mat.baseColor.getOrElse(0) { 0.8f },
        mat.baseColor.getOrElse(1) { 0.8f },
        mat.baseColor.getOrElse(2) { 0.8f }
    )
    LabeledCompactSlider(
        label = "Saturation",
        value = curSaturation,
        valueRange = 0f..1f,
        valueText = "${(curSaturation * 100).roundToInt()}%",
        enabled = !selectedNode.locked,
        onValueChange = { saturation ->
            onUpdateMaterial { cur ->
                val hue = rgbToHue(
                    cur.baseColor.getOrElse(0) { 0.8f },
                    cur.baseColor.getOrElse(1) { 0.8f },
                    cur.baseColor.getOrElse(2) { 0.8f }
                )
                val value = maxOf(
                    cur.baseColor.getOrElse(0) { 0.8f },
                    cur.baseColor.getOrElse(1) { 0.8f },
                    cur.baseColor.getOrElse(2) { 0.8f }
                )
                val (r, g, b) = hsvToRgb(hue, saturation, value)
                cur.copy(baseColor = floatArrayOf(r, g, b, cur.baseColor.getOrElse(3) { 1f }))
            }
        }
    )
    val curValue = maxOf(
        mat.baseColor.getOrElse(0) { 0.8f },
        mat.baseColor.getOrElse(1) { 0.8f },
        mat.baseColor.getOrElse(2) { 0.8f }
    )
    LabeledCompactSlider(
        label = "Value",
        value = curValue,
        valueRange = 0f..1f,
        valueText = "${(curValue * 100).roundToInt()}%",
        enabled = !selectedNode.locked,
        onValueChange = { value ->
            onUpdateMaterial { cur ->
                val hue = rgbToHue(
                    cur.baseColor.getOrElse(0) { 0.8f },
                    cur.baseColor.getOrElse(1) { 0.8f },
                    cur.baseColor.getOrElse(2) { 0.8f }
                )
                val saturation = rgbSaturation(
                    cur.baseColor.getOrElse(0) { 0.8f },
                    cur.baseColor.getOrElse(1) { 0.8f },
                    cur.baseColor.getOrElse(2) { 0.8f }
                )
                val (r, g, b) = hsvToRgb(hue, saturation, value)
                cur.copy(baseColor = floatArrayOf(r, g, b, cur.baseColor.getOrElse(3) { 1f }))
            }
        }
    )
    TextureSlotRow(
        enabled = !selectedNode.locked,
        label = "Albedo Texture",
        uri = mat.albedoTextureUri,
        onPick = { pickTexture("albedo") },
        onClear = { onUpdateMaterial { it.copy(albedoTextureUri = null) } }
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

    // 3. Metallic & Roughness
    Text(
        text = "Metallic & Roughness",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
    LabeledCompactSlider(
        label = "Metallic",
        value = mat.metallic,
        valueRange = 0f..1f,
        valueText = "${(mat.metallic * 100).roundToInt()}%",
        enabled = !selectedNode.locked,
        onValueChange = { m -> onUpdateMaterial { it.copy(metallic = m) } }
    )
    TextureSlotRow(
        enabled = !selectedNode.locked,
        label = "Metallic Map",
        uri = mat.metallicTextureUri,
        onPick = { pickTexture("metallic") },
        onClear = { onUpdateMaterial { it.copy(metallicTextureUri = null) } }
    )
    LabeledCompactSlider(
        label = "Roughness",
        value = mat.roughness,
        valueRange = 0.02f..1f,
        valueText = "${(mat.roughness * 100).roundToInt()}%",
        enabled = !selectedNode.locked,
        onValueChange = { r -> onUpdateMaterial { it.copy(roughness = r) } }
    )
    TextureSlotRow(
        enabled = !selectedNode.locked,
        label = "Roughness Map",
        uri = mat.roughnessTextureUri,
        onPick = { pickTexture("roughness") },
        onClear = { onUpdateMaterial { it.copy(roughnessTextureUri = null) } }
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

    // 4. Normal Map & Ambient Occlusion (AO)
    Text(
        text = "Normal & Ambient Occlusion",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
    TextureSlotRow(
        enabled = !selectedNode.locked,
        label = "Normal Map",
        uri = mat.normalTextureUri,
        onPick = { pickTexture("normal") },
        onClear = { onUpdateMaterial { it.copy(normalTextureUri = null) } }
    )
    if (!mat.normalTextureUri.isNullOrBlank()) {
        LabeledCompactSlider(
            label = "Normal Scale",
            value = mat.normalScale,
            valueRange = 0f..3f,
            valueText = String.format("%.2f", mat.normalScale),
        enabled = !selectedNode.locked,
            onValueChange = { ns -> onUpdateMaterial { it.copy(normalScale = ns) } }
        )
    }
    TextureSlotRow(
        enabled = !selectedNode.locked,
        label = "AO Texture",
        uri = mat.aoTextureUri,
        onPick = { pickTexture("ao") },
        onClear = { onUpdateMaterial { it.copy(aoTextureUri = null) } }
    )
    if (!mat.aoTextureUri.isNullOrBlank()) {
        LabeledCompactSlider(
            label = "AO Strength",
            value = mat.aoStrength,
            valueRange = 0f..1f,
            valueText = "${(mat.aoStrength * 100).roundToInt()}%",
        enabled = !selectedNode.locked,
            onValueChange = { ao -> onUpdateMaterial { it.copy(aoStrength = ao) } }
        )
    }

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

    // 5. Emission
    Text(
        text = "Emission",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MATERIAL_SWATCHES.forEach { rgb ->
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(rgb[0], rgb[1], rgb[2], 1f))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), CircleShape)
                    .clickable(enabled = !selectedNode.locked) {
                        onUpdateMaterial { cur ->
                            cur.copy(emissiveColor = floatArrayOf(rgb[0], rgb[1], rgb[2]))
                        }
                    }
            )
        }
    }
    LabeledCompactSlider(
        label = "Emission Energy",
        value = mat.emissiveStrength,
        valueRange = 0f..8f,
        valueText = String.format("%.2f", mat.emissiveStrength),
        enabled = !selectedNode.locked,
        onValueChange = { e ->
            onUpdateMaterial { cur ->
                val hasColor = cur.emissiveColor.any { it > 0.01f }
                val eCol = if (hasColor) cur.emissiveColor else floatArrayOf(
                    cur.baseColor.getOrElse(0) { 1f },
                    cur.baseColor.getOrElse(1) { 1f },
                    cur.baseColor.getOrElse(2) { 1f }
                )
                cur.copy(emissiveStrength = e, emissiveColor = eCol)
            }
        }
    )
    TextureSlotRow(
        enabled = !selectedNode.locked,
        label = "Emission Texture",
        uri = mat.emissiveTextureUri,
        onPick = { pickTexture("emissive") },
        onClear = { onUpdateMaterial { it.copy(emissiveTextureUri = null) } }
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

    // 6. UV1 Tiling & Offset
    Text(
        text = "UV1 Scale & Offset",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
    LabeledCompactSlider(
        label = "UV Scale X",
        value = mat.uvScaleX,
        valueRange = 0.1f..12f,
        valueText = String.format("%.1fx", mat.uvScaleX),
        enabled = !selectedNode.locked,
        onValueChange = { sx -> onUpdateMaterial { it.copy(uvScaleX = sx) } }
    )
    LabeledCompactSlider(
        label = "UV Scale Y",
        value = mat.uvScaleY,
        valueRange = 0.1f..12f,
        valueText = String.format("%.1fx", mat.uvScaleY),
        enabled = !selectedNode.locked,
        onValueChange = { sy -> onUpdateMaterial { it.copy(uvScaleY = sy) } }
    )
    LabeledCompactSlider(
        label = "UV Offset X",
        value = mat.uvOffsetX,
        valueRange = -2f..2f,
        valueText = String.format("%.2f", mat.uvOffsetX),
        enabled = !selectedNode.locked,
        onValueChange = { ox -> onUpdateMaterial { it.copy(uvOffsetX = ox) } }
    )
    LabeledCompactSlider(
        label = "UV Offset Y",
        value = mat.uvOffsetY,
        valueRange = -2f..2f,
        valueText = String.format("%.2f", mat.uvOffsetY),
        enabled = !selectedNode.locked,
        onValueChange = { oy -> onUpdateMaterial { it.copy(uvOffsetY = oy) } }
    )

    CompactSwitchRow(
        label = "Wireframe Shading",
        checked = isWireframeMode,
        onCheckedChange = onToggleWireframeOverlay
    )
}

@Composable
private fun TextureSlotRow(
    label: String,
    uri: String?,
    enabled: Boolean = true,
    onPick: () -> Unit,
    onClear: () -> Unit
) {
    val hasImage = !uri.isNullOrBlank()
    val context = LocalContext.current
    var readable by remember(uri) { mutableStateOf<Boolean?>(null) }
    androidx.compose.runtime.LaunchedEffect(uri) {
        readable = if (uri.isNullOrBlank()) {
            null
        } else {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(android.net.Uri.parse(uri))?.use { true } ?: false
                }.getOrDefault(false)
            }
        }
    }
    val shortName = remember(uri) {
        if (uri.isNullOrBlank()) "None"
        else uri.substringAfterLast('/').substringAfterLast(':').take(16)
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            if (hasImage) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onPick)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = if (hasImage) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = label,
                        tint = if (hasImage) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = when {
                        !hasImage -> "Tap to load image..."
                        readable == false -> "Cannot read: $shortName"
                        else -> shortName
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = when {
                        readable == false -> MaterialTheme.colorScheme.error
                        hasImage -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (hasImage) {
                Surface(
                    enabled = enabled,
                    onClick = onClear,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear $label",
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LightSectionContent(
    node: SceneNode,
    light: LightData,
    onUpdateLight: ((LightData) -> LightData) -> Unit
) {
    val lr = light.color.getOrElse(0) { 1f }.coerceIn(0f, 1f)
    val lg = light.color.getOrElse(1) { 0.98f }.coerceIn(0f, 1f)
    val lb = light.color.getOrElse(2) { 0.94f }.coerceIn(0f, 1f)
    val lightKinds = remember {
        listOf(
            LightKind.DIRECTIONAL to "Directional",
            LightKind.POINT to "Point",
            LightKind.SPOT to "Spot",
            LightKind.AREA to "Area",
            LightKind.HEMISPHERE to "Hemisphere"
        )
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        lightKinds.forEach { (kind, label) ->
            FilterChip(
                selected = light.kind == kind,
                enabled = !node.locked,
                onClick = { onUpdateLight { it.copy(kind = kind) } },
                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                ),
                modifier = Modifier.height(28.dp)
            )
        }
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        LIGHT_COLOR_SWATCHES.forEach { swatch ->
            val isMatch = abs(lr - swatch[0]) < 0.03f &&
                abs(lg - swatch[1]) < 0.03f &&
                abs(lb - swatch[2]) < 0.03f
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(swatch[0], swatch[1], swatch[2], 1f))
                    .border(
                        width = if (isMatch) 2.5.dp else 1.dp,
                        color = if (isMatch) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        shape = CircleShape
                    )
                    .clickable(enabled = !node.locked) {
                        onUpdateLight { cur ->
                            cur.copy(color = floatArrayOf(swatch[0], swatch[1], swatch[2]))
                        }
                    }
            )
        }
    }

    LabeledCompactSlider(
        label = "Red",
        value = lr,
        valueRange = 0f..1f,
        valueText = "${(lr * 255).roundToInt()}",
        accentColor = Color(0xFFFF6B6B),
        enabled = !node.locked,
        onValueChange = { nr -> onUpdateLight { cur -> cur.copy(color = floatArrayOf(nr, lg, lb)) } }
    )
    LabeledCompactSlider(
        label = "Green",
        value = lg,
        valueRange = 0f..1f,
        valueText = "${(lg * 255).roundToInt()}",
        accentColor = Color(0xFF69DB7C),
        enabled = !node.locked,
        onValueChange = { ng -> onUpdateLight { cur -> cur.copy(color = floatArrayOf(lr, ng, lb)) } }
    )
    LabeledCompactSlider(
        label = "Blue",
        value = lb,
        valueRange = 0f..1f,
        valueText = "${(lb * 255).roundToInt()}",
        accentColor = Color(0xFF4DABF7),
        enabled = !node.locked,
        onValueChange = { nb -> onUpdateLight { cur -> cur.copy(color = floatArrayOf(lr, lg, nb)) } }
    )

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

    LabeledCompactSlider(
        label = "Intensity",
        value = light.intensity.coerceIn(0.1f, 20.0f),
        valueRange = 0.1f..20.0f,
        valueText = String.format(Locale.US, "%.2f", light.intensity),
        enabled = !node.locked,
        onValueChange = { v -> onUpdateLight { it.copy(intensity = v) } }
    )
    LabeledCompactSlider(
        label = "Range",
        value = light.range.coerceIn(1.0f, 100.0f),
        valueRange = 1.0f..100.0f,
        valueText = String.format(Locale.US, "%.1f m", light.range),
        enabled = !node.locked,
        onValueChange = { v -> onUpdateLight { it.copy(range = v) } }
    )

    if (light.kind == LightKind.SPOT || light.kind == LightKind.AREA) {
        LabeledCompactSlider(
            label = "Inner Cone",
            value = light.spotInnerAngleDeg.coerceIn(1f, 85f),
            valueRange = 1f..85f,
            valueText = "${light.spotInnerAngleDeg.roundToInt()}°",
            enabled = !node.locked,
            onValueChange = { inner ->
                onUpdateLight { cur ->
                    cur.copy(
                        spotInnerAngleDeg = inner,
                        spotOuterAngleDeg = max(cur.spotOuterAngleDeg, inner + 1f).coerceAtMost(90f)
                    )
                }
            }
        )
        LabeledCompactSlider(
            label = "Outer Cone",
            value = light.spotOuterAngleDeg.coerceIn(5f, 90f),
            valueRange = 5f..90f,
            valueText = "${light.spotOuterAngleDeg.roundToInt()}°",
            enabled = !node.locked,
            onValueChange = { outer ->
                onUpdateLight { cur ->
                    cur.copy(
                        spotOuterAngleDeg = outer,
                        spotInnerAngleDeg = min(cur.spotInnerAngleDeg, outer - 1f).coerceAtLeast(1f)
                    )
                }
            }
        )
    }

    CompactSwitchRow(
        label = "Cast Shadows",
        checked = light.castShadows,
        enabled = !node.locked,
        onCheckedChange = { cast -> onUpdateLight { it.copy(castShadows = cast) } }
    )
    if (light.castShadows && light.kind != LightKind.HEMISPHERE && light.kind != LightKind.POINT) {
        LabeledCompactSlider(
            label = "Shadow Bias",
            value = light.shadowBias,
            valueRange = 0.0001f..0.01f,
            valueText = String.format("%.4f", light.shadowBias),
            enabled = !node.locked,
            onValueChange = { b -> onUpdateLight { it.copy(shadowBias = b) } }
        )
        LabeledCompactSlider(
            label = "Shadow Normal Bias",
            value = light.shadowNormalBias,
            valueRange = 0.0f..2.0f,
            valueText = String.format("%.2f", light.shadowNormalBias),
            enabled = !node.locked,
            onValueChange = { nb -> onUpdateLight { it.copy(shadowNormalBias = nb) } }
        )
        if (light.kind == LightKind.DIRECTIONAL) {
            LabeledCompactSlider(
                label = "Shadow Distance",
                value = light.shadowFar,
                valueRange = 8f..100f,
                valueText = "${light.shadowFar.roundToInt()} m",
                enabled = !node.locked,
                onValueChange = { sf -> onUpdateLight { it.copy(shadowFar = sf) } }
            )
        }
    }
}

// ============================================================================
// 6. SCULPT, RIGGING & OBJECT ACTIONS SECTIONS
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SculptSectionContent(
    selectedNode: SceneNode?,
    activeBrush: SculptBrush,
    brushRadius: Float,
    brushStrength: Float,
    invert: Boolean,
    symmetryX: Boolean,
    symmetryY: Boolean,
    symmetryZ: Boolean,
    falloff: SculptFalloff,
    stabilize: Boolean,
    onSelectBrush: (SculptBrush) -> Unit,
    onChangeRadius: (Float) -> Unit,
    onChangeStrength: (Float) -> Unit,
    onToggleInvert: (Boolean) -> Unit,
    onToggleSymmetryX: (Boolean) -> Unit,
    onToggleSymmetryY: (Boolean) -> Unit,
    onToggleSymmetryZ: (Boolean) -> Unit,
    onSelectFalloff: (SculptFalloff) -> Unit,
    onToggleStabilize: (Boolean) -> Unit,
    onSubdivideForSculpt: () -> Unit
) {
    val mesh = selectedNode?.mesh
    if (selectedNode == null || mesh == null) {
        Text(
            text = "Tap any mesh in the viewport or Hierarchy to sculpt. Tip: use Subdivide below to add detail to low-poly shapes.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = selectedNode.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${mesh.vertexCount} verts • ${mesh.triangleCount} tris",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (mesh.vertexCount < 150) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = onSubdivideForSculpt,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp)
                ) {
                    Text("Subdivide", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    CompactChoiceChips(
        label = "Brushes",
        options = listOf(
            SculptBrush.DRAW to "Draw",
            SculptBrush.CLAY to "Clay",
            SculptBrush.GRAB to "Grab",
            SculptBrush.INFLATE to "Inflate",
            SculptBrush.PINCH to "Pinch",
            SculptBrush.SMOOTH to "Smooth",
            SculptBrush.CREASE to "Crease",
            SculptBrush.FLATTEN to "Flatten"
        ),
        selectedValue = activeBrush,
        onSelect = onSelectBrush
    )

    LabeledCompactSlider(
        label = "Brush Radius",
        value = brushRadius,
        valueRange = 0.05f..3.5f,
        valueText = String.format("%.2f m", brushRadius),
        onValueChange = onChangeRadius
    )
    LabeledCompactSlider(
        label = "Brush Strength",
        value = brushStrength,
        valueRange = 0.02f..1.5f,
        valueText = "${(brushStrength * 100).roundToInt()}%",
        onValueChange = onChangeStrength
    )

    CompactSwitchRow(
        label = "Invert / Subtract (-)",
        checked = invert,
        onCheckedChange = onToggleInvert
    )

    CompactSwitchRow(
        label = "Steady Stroke (stabilize)",
        checked = stabilize,
        onCheckedChange = onToggleStabilize
    )

    CompactChoiceChips(
        label = "Falloff Curve",
        options = listOf(
            SculptFalloff.SMOOTH to "Smooth",
            SculptFalloff.SHARP to "Sharp",
            SculptFalloff.CONSTANT to "Constant"
        ),
        selectedValue = falloff,
        onSelect = onSelectFalloff
    )

    Text(
        text = "Mirror Symmetry (around mesh center)",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            Triple("X", symmetryX, onToggleSymmetryX),
            Triple("Y", symmetryY, onToggleSymmetryY),
            Triple("Z", symmetryZ, onToggleSymmetryZ)
        ).forEach { (axis, enabled, onToggle) ->
            Surface(
                onClick = { onToggle(!enabled) },
                shape = RoundedCornerShape(10.dp),
                color = if (enabled) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    1.dp,
                    if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = axis,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun RigSectionContent(
    nodes: List<SceneNode>,
    selectedNodeId: String?,
    onSelectBone: (String) -> Unit,
    onAddBone: () -> Unit,
    onAddR6Rig: () -> Unit,
    onAddR15Rig: () -> Unit,
    onAutoBindWeights: () -> Unit
) {
    val bones = remember(nodes) { nodes.filter { it.type == NodeType.BONE } }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        FilledTonalButton(
            onClick = onAddBone,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(2.dp))
            Text("Bone", style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        FilledTonalButton(
            onClick = onAddR6Rig,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
        ) {
            Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(2.dp))
            Text("R6", style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        FilledTonalButton(
            onClick = onAddR15Rig,
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
        ) {
            Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(2.dp))
            Text("R15", style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }

    Button(
        onClick = onAutoBindWeights,
        enabled = bones.isNotEmpty(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
    ) {
        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text("Auto-Bind Weights", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }

    if (bones.isEmpty()) {
        Text(
            text = "No bones yet. Add a Bone or R6/R15 preset.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            bones.forEach { bone ->
                val selected = bone.id == selectedNodeId
                Surface(
                    onClick = { onSelectBone(bone.id) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LinearScale,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = bone.name,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val len = bone.bone?.length ?: 0.5f
                        Text(
                            text = String.format(Locale.US, "%.2fm", len),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ObjectActionsSectionContent(
    node: SceneNode,
    onRename: () -> Unit,
    onReparent: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleLock: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilledTonalButton(
            onClick = onRename,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
        ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Rename", style = MaterialTheme.typography.labelSmall)
        }
        FilledTonalButton(
            onClick = onReparent,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
        ) {
            Icon(Icons.Rounded.DriveFileMove, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Reparent", style = MaterialTheme.typography.labelSmall)
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilledTonalButton(
            onClick = onDuplicate,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
        ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Duplicate", style = MaterialTheme.typography.labelSmall)
        }
        FilledTonalButton(
            onClick = onToggleLock,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
        ) {
            Icon(
                imageVector = if (node.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(if (node.locked) "Unlock" else "Lock", style = MaterialTheme.typography.labelSmall)
        }
    }
    Button(
        onClick = onDelete,
        enabled = !node.locked,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
    ) {
        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text("Delete Object", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
    }
}

// ============================================================================
// 7. DIALOGS & SHARED HELPERS
// ============================================================================

@Composable
private fun RenameNodeDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var draft by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Rename Object",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                label = { Text("Object Name") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(draft.trim()) },
                enabled = draft.isNotBlank()
            ) {
                Text("Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ReparentNodeDialog(
    node: SceneNode,
    validParents: List<SceneNode>,
    onDismiss: () -> Unit,
    onSelectParent: (String?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Reparent \"${node.name}\"",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val isAtRoot = node.parentId == null
                Surface(
                    onClick = { onSelectParent(null) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isAtRoot) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountTree,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Scene Root",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (isAtRoot) {
                            Text(
                                text = "Current",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                validParents.forEach { candidate ->
                    val isCurrentParent = node.parentId == candidate.id
                    Surface(
                        onClick = { onSelectParent(candidate.id) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCurrentParent) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = nodeDisplayIcon(candidate, isExpanded = false, hasChildren = false),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = candidate.name,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isCurrentParent) {
                                Text(
                                    text = "Current",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun CompactSwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            },
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun EmptyInspectorCard(message: String) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun LabeledCompactSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueText: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
        )
    }
}

private fun rgbToHue(r: Float, g: Float, b: Float): Float {
    val maxVal = max(r, max(g, b))
    val minVal = min(r, min(g, b))
    val delta = maxVal - minVal
    if (delta < 1e-5f) return 0f
    val rawHue = when (maxVal) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }
    return if (rawHue < 0f) rawHue + 360f else rawHue
}

private fun rgbSaturation(r: Float, g: Float, b: Float): Float {
    val maxVal = max(r, max(g, b))
    val minVal = min(r, min(g, b))
    return if (maxVal < 1e-5f) 0f else (maxVal - minVal) / maxVal
}

private fun hsvToRgb(h: Float, s: Float, v: Float): Triple<Float, Float, Float> {
    val hue = ((h % 360f) + 360f) % 360f
    val c = v * s
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Triple(
        (r1 + m).coerceIn(0f, 1f),
        (g1 + m).coerceIn(0f, 1f),
        (b1 + m).coerceIn(0f, 1f)
    )
}
