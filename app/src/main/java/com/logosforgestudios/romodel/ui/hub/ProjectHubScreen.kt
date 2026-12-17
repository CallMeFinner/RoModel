package com.logosforgestudios.romodel.ui.hub

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.logosforgestudios.romodel.R
import com.logosforgestudios.romodel.ui.theme.isPcMotion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.logosforgestudios.romodel.engine.io.ProjectStorage
import com.logosforgestudios.romodel.engine.scene.ProjectMetadata
import com.logosforgestudios.romodel.engine.scene.StudioSettings
import com.logosforgestudios.romodel.engine.scene.ThemePreset
import com.logosforgestudios.romodel.engine.scene.UnitSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

private enum class HubFilter(val label: String) {
    ALL("All Projects"),
    RECENT("Recent")
}

private data class ProjectTemplateSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector
)

private val HUB_TEMPLATES: List<ProjectTemplateSpec> = listOf(
    ProjectTemplateSpec(
        id = "Blank",
        title = "Blank",
        subtitle = "Clean floor grid & studio key light",
        badge = "Empty",
        icon = Icons.Rounded.CropSquare
    ),
    ProjectTemplateSpec(
        id = "Studio Turntable",
        title = "Studio Turntable",
        subtitle = "Hero stage with 3-point lighting rig",
        badge = "Showcase",
        icon = Icons.Rounded.ViewInAr
    ),
    ProjectTemplateSpec(
        id = "R6 Character Stage",
        title = "R6 Character Stage",
        subtitle = "Articulated 6-part humanoid rig setup",
        badge = "Rigged",
        icon = Icons.Rounded.AccessibilityNew
    ),
    ProjectTemplateSpec(
        id = "Low-Poly Terrain",
        title = "Low-Poly Terrain",
        subtitle = "Sculptable heightfield landscape mesh",
        badge = "Sculpt",
        icon = Icons.Rounded.Landscape
    )
)

@Composable
fun ProjectHubScreen(
    settings: StudioSettings,
    onOpenProject: (String) -> Unit,
    onSettingsChanged: (StudioSettings) -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var projects by remember { mutableStateOf<List<ProjectMetadata>>(emptyList()) }
    var isLoadingProjects by remember { mutableStateOf(true) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var activeFilter by remember { mutableStateOf(HubFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    var createDialogTemplate by remember { mutableStateOf<String?>(null) }
    var pendingDeleteProject by remember { mutableStateOf<ProjectMetadata?>(null) }

    LaunchedEffect(refreshTrigger) {
        isLoadingProjects = true
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                ProjectStorage.listProjects(context)
                    .sortedByDescending { it.modifiedAtEpochMs }
            }
        }
        loaded.onSuccess { list ->
            projects = list
        }.onFailure { err ->
            snackbarHostState.showSnackbar("Failed to load projects: ${err.message ?: "I/O error"}")
        }
        isLoadingProjects = false
    }

    val recentThresholdMs = remember(refreshTrigger) {
        System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
    }

    val recentCount = remember(projects, recentThresholdMs) {
        projects.count { it.modifiedAtEpochMs >= recentThresholdMs }
    }

    val filteredProjects = remember(projects, activeFilter, searchQuery, recentThresholdMs) {
        val base = when (activeFilter) {
            HubFilter.ALL -> projects
            HubFilter.RECENT -> {
                val withinWeek = projects.filter { it.modifiedAtEpochMs >= recentThresholdMs }
                if (withinWeek.isNotEmpty()) withinWeek else projects.take(8)
            }
        }
        val query = searchQuery.trim()
        if (query.isEmpty()) {
            base
        } else {
            base.filter { summary ->
                summary.name.contains(query, ignoreCase = true) ||
                    summary.unitSystem.name.contains(query, ignoreCase = true)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            val sidebarWidth = (maxWidth * 0.27f).coerceIn(184.dp, 224.dp)
            Row(modifier = Modifier.fillMaxSize()) {
                StudioBrandSidebar(
                    sidebarWidth = sidebarWidth,
                    projectCount = projects.size,
                    recentCount = recentCount,
                    activeFilter = activeFilter,
                    settings = settings,
                    onFilterSelected = { activeFilter = it },
                    onNewProjectClick = { createDialogTemplate = "Blank" },
                    onCycleTheme = {
                        val nextPreset = when (settings.themePreset) {
                            ThemePreset.DYNAMIC_MATERIAL_YOU -> ThemePreset.STUDIO_DARK
                            ThemePreset.STUDIO_DARK -> ThemePreset.AMOLED_DARK
                            ThemePreset.AMOLED_DARK -> ThemePreset.DESKTOP
                            ThemePreset.DESKTOP -> ThemePreset.PRO_STUDIO
                            ThemePreset.PRO_STUDIO -> ThemePreset.DYNAMIC_MATERIAL_YOU
                        }
                        onSettingsChanged(settings.copy(themePreset = nextPreset))
                    },
                    onToggleUnitSystem = {
                        val nextUnit = if (settings.unitSystem == UnitSystem.METERS) {
                            UnitSystem.STUDS
                        } else {
                            UnitSystem.METERS
                        }
                        onSettingsChanged(settings.copy(unitSystem = nextUnit))
                    },
                    onOpenSettings = onOpenSettings
                )

            VerticalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 22.dp, vertical = 14.dp)
            ) {

                HubTopHeader(
                    activeFilter = activeFilter,
                    visibleCount = filteredProjects.size,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it }
                )

                Spacer(modifier = Modifier.height(10.dp))


                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 244.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp)
                ) {
                    item(
                        key = "quick_start_templates_section",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Quick-Start Templates",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            TemplateCarousel(
                                templates = HUB_TEMPLATES,
                                onTemplateClick = { spec ->
                                    createDialogTemplate = spec.id
                                }
                            )
                        }
                    }

                    item(
                        key = "saved_projects_header",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (activeFilter == HubFilter.ALL) "Saved Projects (.romodel)" else "Recently Edited (.romodel)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${filteredProjects.size} shown",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isLoadingProjects && projects.isEmpty()) {
                        item(
                            key = "hub_loading_state",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 180.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    } else if (filteredProjects.isEmpty()) {
                        item(
                            key = "hub_empty_state",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            HubEmptyState(
                                hasAnyProjects = projects.isNotEmpty(),
                                searchQuery = searchQuery,
                                onClearSearch = {
                                    searchQuery = ""
                                    activeFilter = HubFilter.ALL
                                },
                                onCreateProject = { createDialogTemplate = "Blank" },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 240.dp)
                            )
                        }
                    } else {
                        items(
                            items = filteredProjects,
                            key = { it.id }
                        ) { project ->
                            ProjectCard(
                                project = project,
                                modifier = Modifier,
                                onOpen = { onOpenProject(project.id) },
                                onDuplicate = {
                                    scope.launch {
                                        val duplicatedName = withContext(Dispatchers.IO) {
                                            val source = ProjectStorage.loadProject(context, project.id)
                                                ?: return@withContext null
                                            val now = System.currentTimeMillis()
                                            val copyName = "${source.metadata.name} Copy"
                                            val duplicated = source.deepCopy().copy(
                                                metadata = source.metadata.copy(
                                                    id = UUID.randomUUID().toString(),
                                                    name = copyName,
                                                    createdAtEpochMs = now,
                                                    modifiedAtEpochMs = now
                                                )
                                            )
                                            ProjectStorage.saveProject(context, duplicated)
                                            copyName
                                        }
                                        if (duplicatedName != null) {
                                            refreshTrigger++
                                            snackbarHostState.showSnackbar("Duplicated as \"$duplicatedName\"")
                                        }
                                    }
                                },
                                onDelete = { pendingDeleteProject = project }
                            )
                        }
                    }
                }
            }
            }
        }
    }

    createDialogTemplate?.let { initialTemplate ->
        CreateProjectDialog(
            initialTemplate = initialTemplate,
            defaultUnitSystem = settings.unitSystem,
            existingCount = projects.size,
            onDismiss = { createDialogTemplate = null },
            onConfirmCreate = { projectName, templateName, unitSystem ->
                createDialogTemplate = null
                scope.launch {
                    val created = withContext(Dispatchers.IO) {
                        runCatching {
                            val scene = ProjectStorage.createProjectFromTemplate(
                                context = context,
                                name = projectName,
                                template = templateName,
                                unitSystem = unitSystem
                            )
                            scene.metadata.id
                        }
                    }
                    created.onSuccess { createdId ->
                        refreshTrigger++
                        onOpenProject(createdId)
                    }.onFailure { err ->
                        snackbarHostState.showSnackbar("Could not create project: ${err.message ?: "I/O error"}")
                    }
                }
            }
        )
    }

    pendingDeleteProject?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProject = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(
                    text = "Delete Project?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "\"${target.name}\" and its .romodel scene data will be permanently removed from this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = target
                        pendingDeleteProject = null
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                ProjectStorage.deleteProject(context, toDelete.id)
                            }
                            refreshTrigger++
                            snackbarHostState.showSnackbar("Deleted \"${toDelete.name}\"")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProject = null }) {
                    Text("Cancel")
                }
            }
        )
    }

}

@Composable
private fun StudioBrandSidebar(
    sidebarWidth: androidx.compose.ui.unit.Dp,
    projectCount: Int,
    recentCount: Int,
    activeFilter: HubFilter,
    settings: StudioSettings,
    onFilterSelected: (HubFilter) -> Unit,
    onNewProjectClick: () -> Unit,
    onCycleTheme: () -> Unit,
    onToggleUnitSystem: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .width(sidebarWidth)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shadowElevation = 2.dp,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_romodel_launcher),
                            contentDescription = "RoModel",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RoModel",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (projectCount == 1) "1 saved scene" else "$projectCount saved scenes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                ExtendedFloatingActionButton(
                    onClick = onNewProjectClick,
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    text = {
                        Text(
                            text = "New Project",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "WORKSPACE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                )

                NavigationDrawerItem(
                    label = {
                        Text(
                            text = "All",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (activeFilter == HubFilter.ALL) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    selected = activeFilter == HubFilter.ALL,
                    onClick = { onFilterSelected(HubFilter.ALL) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    badge = {
                        Text(
                            text = projectCount.toString(),
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        unselectedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier.height(38.dp)
                )

                Spacer(modifier = Modifier.height(2.dp))

                NavigationDrawerItem(
                    label = {
                        Text(
                            text = "Recent",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (activeFilter == HubFilter.RECENT) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    selected = activeFilter == HubFilter.RECENT,
                    onClick = { onFilterSelected(HubFilter.RECENT) },
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    badge = {
                        Text(
                            text = recentCount.toString(),
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        unselectedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier.height(38.dp)
                )

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleUnitSystem)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Straighten,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(17.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Default Units",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = formatUnitLabel(settings.unitSystem),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val (themeIcon, themeLabel) = when (settings.themePreset) {
                    ThemePreset.DYNAMIC_MATERIAL_YOU -> Icons.Rounded.Palette to "Material You"
                    ThemePreset.STUDIO_DARK -> Icons.Rounded.DarkMode to "Studio Dark"
                    ThemePreset.AMOLED_DARK -> Icons.Rounded.Contrast to "AMOLED Dark"
                    ThemePreset.DESKTOP -> Icons.Rounded.Contrast to "Desktop"
                    ThemePreset.PRO_STUDIO -> Icons.Rounded.DesktopWindows to "Pro Studio"
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onCycleTheme)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = themeIcon,
                                    contentDescription = "Toggle Theme",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Theme",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = themeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenSettings)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Studio Settings",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Studio Settings",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HubTopHeader(
    activeFilter: HubFilter,
    visibleCount: Int,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = activeFilter.label,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = if (visibleCount == 1) {
                    "1 3D scene ready to open"
                } else {
                    "$visibleCount 3D scenes ready to open"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = "Search projects...",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                AnimatedVisibility(
                    visible = searchQuery.isNotEmpty(),
                    enter = fadeIn(tween(if (isPcMotion()) 90 else 300)),
                    exit = fadeOut(tween(if (isPcMotion()) 70 else 300))
                ) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            ),
            modifier = Modifier.widthIn(min = 160.dp, max = 280.dp)
        )
    }
}

@Composable
private fun TemplateCarousel(
    templates: List<ProjectTemplateSpec>,
    onTemplateClick: (ProjectTemplateSpec) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(
            items = templates,
            key = { it.id }
        ) { spec ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .width(216.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onTemplateClick(spec) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = spec.title,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(21.dp)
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
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = spec.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectCard(
    project: ProjectMetadata,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    val accentColor = remember(project.id, primaryColor, secondaryColor, tertiaryColor) {
        when (abs(project.id.hashCode()) % 3) {
            0 -> primaryColor
            1 -> secondaryColor
            else -> tertiaryColor
        }
    }

    Card(
        onClick = onOpen,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                accentColor.copy(alpha = 0.24f),
                                surfaceHigh
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        )
                    )
                    val step = 22.dp.toPx()
                    val gridColor = accentColor.copy(alpha = 0.14f)
                    var x = step
                    while (x < size.width) {
                        drawLine(
                            color = gridColor,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1f
                        )
                        x += step
                    }
                    var y = step
                    while (y < size.height) {
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1f
                        )
                        y += step
                    }
                }


                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 14.dp)
                        .size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ViewInAr,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }


                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        text = formatUnitBadge(project.unitSystem),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Category,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (project.objectCount == 1) "1 object" else "${project.objectCount} objects",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = formatRelativeTime(project.modifiedAtEpochMs),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = ".romodel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = onDuplicate,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Duplicate ${project.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete ${project.name}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HubEmptyState(
    hasAnyProjects: Boolean,
    searchQuery: String,
    onClearSearch: () -> Unit,
    onCreateProject: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (hasAnyProjects) Icons.Rounded.Search else Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = if (hasAnyProjects) {
                    "No matching projects"
                } else {
                    "Create your first 3D scene"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (hasAnyProjects && searchQuery.isNotBlank()) {
                    "No saved .romodel projects matched \"$searchQuery\"."
                } else if (hasAnyProjects) {
                    "No recently modified scenes found."
                } else {
                    "Pick a quick-start template above or launch a new studio scene to begin modeling, sculpting, and animating."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (hasAnyProjects) {
                FilledTonalButton(onClick = onClearSearch) {
                    Text("Show All Projects")
                }
            } else {
                Button(onClick = onCreateProject) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Project")
                }
            }
        }
    }
}

@Composable
private fun CreateProjectDialog(
    initialTemplate: String,
    defaultUnitSystem: UnitSystem,
    existingCount: Int,
    onDismiss: () -> Unit,
    onConfirmCreate: (projectName: String, templateName: String, unitSystem: UnitSystem) -> Unit
) {
    var selectedTemplate by remember(initialTemplate) { mutableStateOf(initialTemplate) }
    var projectName by remember(initialTemplate, existingCount) {
        mutableStateOf("$initialTemplate ${existingCount + 1}")
    }
    var selectedUnitSystem by remember(defaultUnitSystem) { mutableStateOf(defaultUnitSystem) }

    val trimmedName = projectName.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.ViewInAr,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "New 3D Project",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
            ) {
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Template",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HUB_TEMPLATES.chunked(2).forEach { rowSpecs ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            rowSpecs.forEach { spec ->
                                val selected = selectedTemplate == spec.id
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val previousDefault = "$selectedTemplate ${existingCount + 1}"
                                        selectedTemplate = spec.id
                                        if (projectName == previousDefault || projectName.isBlank()) {
                                            projectName = "${spec.id} ${existingCount + 1}"
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = spec.title,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = spec.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Unit System",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    UnitSystem.entries.forEach { unit ->
                        FilterChip(
                            selected = selectedUnitSystem == unit,
                            onClick = { selectedUnitSystem = unit },
                            label = { Text(formatUnitLabel(unit)) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (trimmedName.isNotEmpty()) {
                        onConfirmCreate(trimmedName, selectedTemplate, selectedUnitSystem)
                    }
                },
                enabled = trimmedName.isNotEmpty()
            ) {
                Text("Create & Open")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatUnitLabel(unitSystem: UnitSystem): String = when (unitSystem) {
    UnitSystem.METERS -> "Meters (m)"
    UnitSystem.STUDS -> "Studs (st)"
}

private fun formatUnitBadge(unitSystem: UnitSystem): String = when (unitSystem) {
    UnitSystem.METERS -> "METERS"
    UnitSystem.STUDS -> "STUDS"
}

private fun formatRelativeTime(epochMs: Long): String {
    if (epochMs <= 0L) return "Unknown"
    val diffMs = (System.currentTimeMillis() - epochMs).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 1L -> "Just now"
        minutes < 60L -> "${minutes}m ago"
        hours < 24L -> "${hours}h ago"
        days < 7L -> "${days}d ago"
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(epochMs))
    }
}
