package com.logosforgestudios.romodel.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChangeHistory
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CropDin
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Hexagon
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellular4Bar
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.logosforgestudios.romodel.engine.scene.RenderEngine
import com.logosforgestudios.romodel.engine.scene.StudioSettings
import com.logosforgestudios.romodel.engine.scene.ThemePreset
import com.logosforgestudios.romodel.engine.scene.UnitSystem
import java.util.Locale
import kotlin.math.roundToInt

private enum class ObjectCategory(val label: String) {
    ALL("All"),
    PRIMITIVES("Primitives"),
    CUSTOM_PARTS("Custom Parts"),
    LIGHTS("Lights"),
    RIGS("Rigs")
}

private data class AddableObjectSpec(
    val typeId: String,
    val displayName: String,
    val subtitle: String,
    val category: ObjectCategory,
    val icon: ImageVector
)

private val ADDABLE_OBJECTS: List<AddableObjectSpec> = listOf(

    AddableObjectSpec("Cube", "Cube", "6-face box mesh", ObjectCategory.PRIMITIVES, Icons.Rounded.ViewInAr),
    AddableObjectSpec("UVSphere", "UV Sphere", "Lat/lon quad sphere", ObjectCategory.PRIMITIVES, Icons.Rounded.Public),
    AddableObjectSpec("IcoSphere", "Ico Sphere", "Geodesic tri sphere", ObjectCategory.PRIMITIVES, Icons.Rounded.Hexagon),
    AddableObjectSpec("Cylinder", "Cylinder", "Capped circular prism", ObjectCategory.PRIMITIVES, Icons.Rounded.RadioButtonChecked),
    AddableObjectSpec("Cone", "Cone", "Tapered circular mesh", ObjectCategory.PRIMITIVES, Icons.Rounded.ChangeHistory),
    AddableObjectSpec("Torus", "Torus", "Procedural ring mesh", ObjectCategory.PRIMITIVES, Icons.Rounded.DonutLarge),
    AddableObjectSpec("Plane", "Plane", "Subdivided ground quad", ObjectCategory.PRIMITIVES, Icons.Rounded.CropSquare),
    AddableObjectSpec("Capsule", "Capsule", "Hemisphere-capped pill", ObjectCategory.PRIMITIVES, Icons.Rounded.Medication),
    AddableObjectSpec("Pyramid", "Pyramid", "4-sided tapered mesh", ObjectCategory.PRIMITIVES, Icons.Rounded.Category),
    AddableObjectSpec("Terrain", "Terrain", "Procedural heightfield", ObjectCategory.PRIMITIVES, Icons.Rounded.Landscape),

    AddableObjectSpec("Wedge", "Wedge", "Sloped Ramp", ObjectCategory.CUSTOM_PARTS, Icons.Rounded.SignalCellular4Bar),
    AddableObjectSpec("CornerWedge", "Corner Wedge", "Corner Ramp", ObjectCategory.CUSTOM_PARTS, Icons.Rounded.ChangeHistory),
    AddableObjectSpec("Arch", "Arch", "Curved Archway", ObjectCategory.CUSTOM_PARTS, Icons.Rounded.Architecture),
    AddableObjectSpec("Stairs", "Stairs", "Stepped Staircase", ObjectCategory.CUSTOM_PARTS, Icons.Rounded.Stairs),
    AddableObjectSpec("Pipe", "Pipe", "Hollow Tube", ObjectCategory.CUSTOM_PARTS, Icons.Rounded.DonutLarge),
    AddableObjectSpec("Gear", "Gear", "Toothed Gear", ObjectCategory.CUSTOM_PARTS, Icons.Rounded.Settings),
    AddableObjectSpec("HollowBox", "Hollow Box", "Room / Frame", ObjectCategory.CUSTOM_PARTS, Icons.Rounded.CropDin),
    AddableObjectSpec("EmptyGroup", "Empty Group", "Hierarchy Folder", ObjectCategory.CUSTOM_PARTS, Icons.Rounded.FolderOpen),
    AddableObjectSpec("Camera", "Camera", "Scene Camera", ObjectCategory.CUSTOM_PARTS, Icons.Rounded.Videocam),

    AddableObjectSpec("DirectionalLight", "Directional Light", "Sun Light", ObjectCategory.LIGHTS, Icons.Rounded.WbSunny),
    AddableObjectSpec("PointLight", "Point Light", "Omni Bulb", ObjectCategory.LIGHTS, Icons.Rounded.Lightbulb),
    AddableObjectSpec("SpotLight", "Spot Light", "Spot Cone", ObjectCategory.LIGHTS, Icons.Rounded.FlashlightOn),
    AddableObjectSpec("AreaLight", "Area Light", "Studio Softbox", ObjectCategory.LIGHTS, Icons.Rounded.LightMode),
    AddableObjectSpec("HemisphereLight", "Hemisphere Light", "Sky/Ground Dome", ObjectCategory.LIGHTS, Icons.Rounded.WbTwilight),

    AddableObjectSpec("Bone", "Bone", "Single skeletal joint", ObjectCategory.RIGS, Icons.Rounded.LinearScale),
    AddableObjectSpec("R6Rig", "R6 Rig", "6-part classic rig", ObjectCategory.RIGS, Icons.Rounded.Person),
    AddableObjectSpec("R15Rig", "R15 Rig", "15-part articulated rig", ObjectCategory.RIGS, Icons.Rounded.AccessibilityNew)
)

private val CUSTOM_BUILDER_SHAPES: List<String> = listOf(
    "Box",
    "Wedge",
    "CornerWedge",
    "Arch",
    "Stairs",
    "Pipe",
    "Gear",
    "HollowBox",
    "Cylinder",
    "Sphere"
)

@Composable
fun AddObjectDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit,
    onAddCustomPart: (
        name: String,
        shape: String,
        width: Float,
        height: Float,
        depth: Float,
        segments: Int,
        wallThickness: Float
    ) -> Unit = { _, _, _, _, _, _, _ -> }
) {
    var selectedCategory by remember { mutableStateOf(ObjectCategory.ALL) }
    var isCustomBuilderMode by remember { mutableStateOf(false) }

    val filteredItems = remember(selectedCategory) {
        if (selectedCategory == ObjectCategory.ALL) {
            ADDABLE_OBJECTS
        } else {
            ADDABLE_OBJECTS.filter { it.category == selectedCategory }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .heightIn(max = 390.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isCustomBuilderMode) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isCustomBuilderMode) Icons.Rounded.Build else Icons.Rounded.AddBox,
                                    contentDescription = null,
                                    tint = if (isCustomBuilderMode) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = if (isCustomBuilderMode) "Custom Part Builder" else "Add Scene Object",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isCustomBuilderMode) {
                                    "Configure exact dimensions, segments, and wall thickness"
                                } else {
                                    "Insert primitives, custom architectural parts, lights, or rigs"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))


                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ObjectCategory.entries.forEach { category ->
                        val selected = !isCustomBuilderMode && selectedCategory == category
                        FilterChip(
                            selected = selected,
                            onClick = {
                                isCustomBuilderMode = false
                                selectedCategory = category
                            },
                            label = {
                                Text(
                                    text = category.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.height(30.dp)
                        )
                    }

                    FilterChip(
                        selected = isCustomBuilderMode,
                        onClick = { isCustomBuilderMode = !isCustomBuilderMode },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Custom Builder",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        modifier = Modifier.height(30.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(10.dp))

                if (isCustomBuilderMode) {
                    CustomPartBuilderSection(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        onCreatePart = { name, shape, width, height, depth, segments, wallThickness ->
                            onAddCustomPart(name, shape, width, height, depth, segments, wallThickness)
                            onDismiss()
                        }
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 152.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 4.dp)
                    ) {
                        items(filteredItems, key = { it.typeId }) { item ->
                            AddObjectCard(
                                spec = item,
                                onClick = {
                                    onAdd(item.typeId)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomPartBuilderSection(
    modifier: Modifier = Modifier,
    onCreatePart: (
        name: String,
        shape: String,
        width: Float,
        height: Float,
        depth: Float,
        segments: Int,
        wallThickness: Float
    ) -> Unit
) {
    var selectedShape by remember { mutableStateOf("Box") }
    var partName by remember { mutableStateOf("Custom Box") }
    var width by remember { mutableFloatStateOf(1.5f) }
    var height by remember { mutableFloatStateOf(1.2f) }
    var depth by remember { mutableFloatStateOf(1.5f) }
    var segments by remember { mutableIntStateOf(16) }
    var wallThickness by remember { mutableFloatStateOf(0.15f) }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        Text(
            text = "Base Shape",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CUSTOM_BUILDER_SHAPES.forEach { shape ->
                val selected = selectedShape == shape
                FilterChip(
                    selected = selected,
                    onClick = {
                        val prevAutoName = "Custom $selectedShape"
                        selectedShape = shape
                        if (partName == prevAutoName || partName.isBlank()) {
                            partName = "Custom $shape"
                        }
                    },
                    label = {
                        Text(
                            text = shape,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier.height(30.dp)
                )
            }
        }


        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = partName,
                    onValueChange = { partName = it },
                    label = { Text("Part Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                CompactSliderRow(
                    label = "Width (X)",
                    valueText = String.format(Locale.US, "%.2f", width),
                    value = width,
                    valueRange = 0.2f..6.0f,
                    onValueChange = { width = it }
                )

                CompactSliderRow(
                    label = "Height (Y)",
                    valueText = String.format(Locale.US, "%.2f", height),
                    value = height,
                    valueRange = 0.2f..6.0f,
                    onValueChange = { height = it }
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactSliderRow(
                    label = "Depth (Z)",
                    valueText = String.format(Locale.US, "%.2f", depth),
                    value = depth,
                    valueRange = 0.2f..6.0f,
                    onValueChange = { depth = it }
                )

                CompactSliderRow(
                    label = "Segments",
                    valueText = segments.toString(),
                    value = segments.toFloat(),
                    valueRange = 4f..36f,
                    onValueChange = { segments = it.roundToInt().coerceIn(4, 36) }
                )

                CompactSliderRow(
                    label = "Wall Thickness",
                    valueText = String.format(Locale.US, "%.2f", wallThickness),
                    value = wallThickness,
                    valueRange = 0.05f..0.6f,
                    onValueChange = { wallThickness = it }
                )
            }
        }


        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    selectedShape = "Box"
                    partName = "Custom Box"
                    width = 1.5f
                    height = 1.2f
                    depth = 1.5f
                    segments = 16
                    wallThickness = 0.15f
                }
            ) {
                Text("Reset")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val resolvedName = partName.trim().ifEmpty { "Custom $selectedShape" }
                    onCreatePart(
                        resolvedName,
                        selectedShape,
                        width,
                        height,
                        depth,
                        segments,
                        wallThickness
                    )
                },
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddBox,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Create Part")
            }
        }
    }
}

@Composable
private fun CompactSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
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
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        )
    }
}

@Composable
private fun AddObjectCard(
    spec: AddableObjectSpec,
    onClick: () -> Unit
) {
    val badgeColor = when (spec.category) {
        ObjectCategory.PRIMITIVES -> MaterialTheme.colorScheme.primaryContainer
        ObjectCategory.CUSTOM_PARTS -> MaterialTheme.colorScheme.secondaryContainer
        ObjectCategory.LIGHTS -> MaterialTheme.colorScheme.tertiaryContainer
        ObjectCategory.RIGS -> MaterialTheme.colorScheme.secondaryContainer
        ObjectCategory.ALL -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeTint = when (spec.category) {
        ObjectCategory.PRIMITIVES -> MaterialTheme.colorScheme.onPrimaryContainer
        ObjectCategory.CUSTOM_PARTS -> MaterialTheme.colorScheme.onSecondaryContainer
        ObjectCategory.LIGHTS -> MaterialTheme.colorScheme.onTertiaryContainer
        ObjectCategory.RIGS -> MaterialTheme.colorScheme.onSecondaryContainer
        ObjectCategory.ALL -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = badgeColor,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = spec.displayName,
                        tint = badgeTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private data class OutlineSwatchSpec(
    val hex: Long,
    val label: String
)

private val OUTLINE_SWATCHES: List<OutlineSwatchSpec> = listOf(
    OutlineSwatchSpec(0xFF4DA3FFL, "Blue"),
    OutlineSwatchSpec(0xFF26C6DAL, "Cyan"),
    OutlineSwatchSpec(0xFF4ADE80L, "Mint"),
    OutlineSwatchSpec(0xFFA78BFAL, "Violet"),
    OutlineSwatchSpec(0xFFF8FAFCL, "White")
)

private val FPS_OPTIONS: List<Pair<Int, String>> = listOf(
    0 to "Unlimited (Max Hz)",
    120 to "120 FPS",
    90 to "90 FPS",
    60 to "60 FPS"
)

private data class ExportFormatSpec(
    val formatId: String,
    val extension: String,
    val title: String,
    val description: String,
    val icon: ImageVector
)

private val EXPORT_FORMATS: List<ExportFormatSpec> = listOf(
    ExportFormatSpec(
        formatId = "obj",
        extension = ".OBJ",
        title = "Wavefront OBJ",
        description = "Universal geometry & UVs",
        icon = Icons.Rounded.ViewInAr
    ),
    ExportFormatSpec(
        formatId = "stl",
        extension = ".STL",
        title = "Binary STL",
        description = "3D printing & CAD triangles",
        icon = Icons.Rounded.Print
    ),
    ExportFormatSpec(
        formatId = "glb",
        extension = ".GLB",
        title = "glTF Binary",
        description = "PBR materials & scene hierarchy",
        icon = Icons.Rounded.AutoAwesomeMosaic
    ),
    ExportFormatSpec(
        formatId = "rbxmx",
        extension = ".RBXMX",
        title = "RuStudio / Roblox XML",
        description = "Direct Model XML for RuStudio & Roblox",
        icon = Icons.Rounded.Code
    ),
    ExportFormatSpec(
        formatId = "rbxm",
        extension = ".RBXM",
        title = "Roblox Binary Model",
        description = "Binary Model for Roblox Studio",
        icon = Icons.Rounded.Code
    )
)

@Composable
fun ExportRenderDialog(
    onDismiss: () -> Unit,
    onExport: (String) -> Unit,
    onRenderPng: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .heightIn(max = 360.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .verticalScroll(rememberScrollState())
            ) {

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.FileDownload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Export & Viewport Render",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Save scene geometry to disk or capture a GLES3 PNG snapshot",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))


                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Render PNG from GLES3 Viewport",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Captures the active camera framebuffer directly to PNG",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Button(
                            onClick = {
                                onRenderPng()
                                onDismiss()
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Render PNG")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "3D Scene Export Formats",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(8.dp))


                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EXPORT_FORMATS.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { spec ->
                                ExportFormatCard(
                                    spec = spec,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        onExport(spec.formatId)
                                        onDismiss()
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportFormatCard(
    spec: ExportFormatSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = spec.title,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = spec.extension,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = spec.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(
                onClick = onClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(30.dp)
            ) {
                Text("Export", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
