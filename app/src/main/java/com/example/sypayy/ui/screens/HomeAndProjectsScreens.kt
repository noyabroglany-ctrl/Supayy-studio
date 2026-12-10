package com.example.sypayy.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.sypayy.ai.AiProviderType
import com.example.sypayy.ai.ProviderStatus
import com.example.sypayy.data.ProjectSummary
import com.example.sypayy.data.StudioTemplate
import com.example.sypayy.data.TemplateCatalog
import com.example.sypayy.domain.AspectRatioPreset
import com.example.sypayy.domain.ExportedVideoRecord
import com.example.sypayy.domain.ResolutionPreset
import com.example.sypayy.ui.viewmodel.HomeTab
import com.example.sypayy.ui.viewmodel.HomeViewModel
import com.example.sypayy.ui.viewmodel.SettingsViewModel
import com.example.sypayy.utils.StorageUtils
import com.example.sypayy.utils.TimeFormatters
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    homeViewModel: HomeViewModel,
    onOpenNewProject: () -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenProjectsLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAiDirector: () -> Unit = {},
    onOpenStoryboard: () -> Unit = {},
    onOpenThumbnailStudio: () -> Unit = {}
) {
    val projects by homeViewModel.projects.collectAsStateWithLifecycle()
    val exports by homeViewModel.exportedVideos.collectAsStateWithLifecycle()
    val customTemplates by homeViewModel.customTemplates.collectAsStateWithLifecycle()
    val prefs by homeViewModel.preferences.collectAsStateWithLifecycle()
    val searchQuery by homeViewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedTab by homeViewModel.selectedTab.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var renameTarget by remember { mutableStateOf<ProjectSummary?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ProjectSummary?>(null) }
    var previewTemplate by remember { mutableStateOf<StudioTemplate?>(null) }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            homeViewModel.importBackupFromUri(it) { restoredId ->
                onOpenProject(restoredId)
            }
        }
    }

    val latestProject = projects.firstOrNull { it.id == prefs.lastOpenedProjectId } ?: projects.firstOrNull()

    Scaffold(
        containerColor = StudioBackground,
        bottomBar = {
            NavigationBar(
                containerColor = StudioSurface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                NavigationBarItem(
                    selected = true,
                    onClick = { homeViewModel.setTab(HomeTab.RECENT) },
                    icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                    label = { Text("Studio") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = StudioViolet,
                        selectedTextColor = StudioViolet,
                        indicatorColor = Color(0x338B5CF6)
                    )
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onOpenProjectsLibrary,
                    icon = { Icon(Icons.Default.Folder, contentDescription = "Projects Library") },
                    label = { Text("Projects") }
                )
                NavigationBarItem(
                    selected = selectedTab == HomeTab.TEMPLATES,
                    onClick = { homeViewModel.setTab(HomeTab.TEMPLATES) },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = "Templates") },
                    label = { Text("Templates") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onOpenSettings,
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                    label = { Text("Settings") }
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header + Profile
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_sypayy_foreground_1796829168622),
                            contentDescription = "Sypayy Studio icon",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Sypayy Studio",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Pro Mobile Video Editor",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioTextSecondary
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(StudioSurface)
                            .border(1.dp, StudioBorder, RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(StudioViolet, StudioCyan))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = prefs.editorProfileName.take(1).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = prefs.editorProfileName,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Hero Studio Banner + New Project CTA
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, StudioBorder, RoundedCornerShape(20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_hero_1796829170554),
                        contentDescription = "Sypayy Studio Workspace",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xE6101014), Color(0x99101014), Color(0x33101014))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "CREATE CINEMA CUTS",
                                style = MaterialTheme.typography.labelMedium,
                                color = StudioCyan
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Multi-Track Studio",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = "Hardware MediaCodec • 60 FPS • Offline Ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioTextSecondary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onOpenNewProject,
                                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("new_project_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New Project")
                            }
                            if (latestProject != null) {
                                OutlinedButton(
                                    onClick = { onOpenProject(latestProject.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("continue_editing_button")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Continue", maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = { restoreJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Restore", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Phase 8 AI Director, Script/Storyboard & 1280x720 Thumbnail Studio Shortcuts
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0x288B5CF6)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(166.dp)
                                .border(1.dp, StudioViolet, RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenAiDirector)
                                .testTag("open_ai_director_card")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = "AI Director", tint = StudioCyan, modifier = Modifier.size(18.dp))
                                    Text("AI Director", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    "Smart clip analysis & auto montage planner",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioTextSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StudioSurface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(166.dp)
                                .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenStoryboard)
                                .testTag("open_storyboard_card")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Edit, contentDescription = "Scripts & Storyboard", tint = StudioViolet, modifier = Modifier.size(18.dp))
                                    Text("Scripts & Boards", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    "AI scriptwriter, scene cards & Markdown export",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioTextSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StudioSurface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .width(166.dp)
                                .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
                                .clickable(onClick = onOpenThumbnailStudio)
                                .testTag("open_thumbnail_studio_card")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.AspectRatio, contentDescription = "Thumbnail Studio", tint = StudioCyan, modifier = Modifier.size(18.dp))
                                    Text("1280×720 Thumb", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    "Design PNG/JPEG YouTube covers & stickers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioTextSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = homeViewModel::setSearchQuery,
                    placeholder = { Text("Search projects, drafts, or exports...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = StudioSurface,
                        unfocusedContainerColor = StudioSurface,
                        focusedBorderColor = StudioViolet,
                        unfocusedBorderColor = StudioBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                )
            }

            // Category Tabs
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(HomeTab.entries) { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { homeViewModel.setTab(tab) },
                            label = { Text(tab.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioViolet,
                                selectedLabelColor = Color.White,
                                containerColor = StudioSurface
                            )
                        )
                    }
                }
            }

            // Tab Content
            when (selectedTab) {
                HomeTab.TEMPLATES -> {
                    val allTemplates = customTemplates + TemplateCatalog.templates
                    items(allTemplates, key = { it.id }) { tpl ->
                        TemplateCard(
                            template = tpl,
                            onPreview = { previewTemplate = tpl },
                            onDeleteCustom = if (tpl.isCustom) {
                                { homeViewModel.deleteCustomTemplate(tpl.id) }
                            } else null,
                            onUseTemplate = {
                                homeViewModel.createNewProject(
                                    name = tpl.title,
                                    aspectRatio = tpl.aspectRatio,
                                    fps = tpl.fps,
                                    template = tpl,
                                    onCreated = onOpenProject
                                )
                            }
                        )
                    }
                }
                HomeTab.MY_VIDEOS -> {
                    if (exports.isEmpty()) {
                        item {
                            EmptyStudioState(
                                title = "No Exported Videos Yet",
                                subtitle = "Export an MP4 from any timeline and it will appear here for instant playback & sharing.",
                                actionLabel = "Start a Project",
                                onAction = onOpenNewProject
                            )
                        }
                    } else {
                        items(exports, key = { it.id }) { export ->
                            ExportedVideoCard(
                                record = export,
                                onPlay = {
                                    val file = File(export.filePath)
                                    if (file.exists()) {
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            file
                                        )
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(uri, "video/mp4")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        runCatching { context.startActivity(intent) }
                                    }
                                },
                                onShare = {
                                    val file = File(export.filePath)
                                    if (file.exists()) {
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            file
                                        )
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "video/mp4"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share Exported Video"))
                                    }
                                },
                                onDelete = { homeViewModel.deleteExport(export.id, export.filePath) }
                            )
                        }
                    }
                }
                else -> {
                    if (projects.isEmpty()) {
                        item {
                            EmptyStudioState(
                                title = "Your Studio Workspace is Ready",
                                subtitle = "Create a new video project or pick a cinematic template to start editing.",
                                actionLabel = "Create New Project",
                                onAction = onOpenNewProject
                            )
                        }
                    } else {
                        items(projects, key = { it.id }) { project ->
                            ProjectSummaryCard(
                                project = project,
                                onOpen = { onOpenProject(project.id) },
                                onRename = {
                                    renameTarget = project
                                    renameText = project.name
                                },
                                onDuplicate = { homeViewModel.duplicateProject(project.id) },
                                onDelete = { deleteTarget = project }
                            )
                        }
                    }
                }
            }
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = StudioSurface,
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Project Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    renameTarget?.let { homeViewModel.renameProject(it.id, renameText) }
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = StudioSurface,
            title = { Text("Delete Project?") },
            text = { Text("Delete \"${deleteTarget?.name}\"? This removes the timeline and project metadata permanently.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StudioError),
                    onClick = {
                        deleteTarget?.let { homeViewModel.deleteProject(it.id) }
                        deleteTarget = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (previewTemplate != null) {
        val tpl = previewTemplate!!
        AlertDialog(
            onDismissRequest = { previewTemplate = null },
            containerColor = StudioSurface,
            title = { Text("${tpl.title} • ${tpl.category}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tpl.subtitle, style = MaterialTheme.typography.bodySmall, color = StudioCyan)
                    Text("Starter Title: \"${tpl.starterTitle}\"", style = MaterialTheme.typography.bodySmall)
                    Text("Animation: ${tpl.starterAnimation.label} • Font: ${tpl.starterFont.label}", style = MaterialTheme.typography.bodySmall)
                    Text("Filter Grade: ${tpl.defaultFilter.label} • Stickers: ${tpl.starterStickers.size}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                    onClick = {
                        previewTemplate = null
                        homeViewModel.createNewProject(
                            name = tpl.title,
                            aspectRatio = tpl.aspectRatio,
                            fps = tpl.fps,
                            template = tpl,
                            onCreated = onOpenProject
                        )
                    }
                ) { Text("Create & Edit Media") }
            },
            dismissButton = {
                TextButton(onClick = { previewTemplate = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun ProjectSummaryCard(
    project: ProjectSummary,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateStr = remember(project.updatedAtMs) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(project.updatedAtMs))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("project_card_${project.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (project.thumbnailPath != null && File(project.thumbnailPath).exists()) {
                    AsyncImage(
                        model = File(project.thumbnailPath),
                        contentDescription = project.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(
                        Icons.Default.Movie,
                        contentDescription = null,
                        tint = StudioViolet,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = TimeFormatters.formatMsCompact(project.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioCyan
                    )
                    Text(
                        text = project.aspectRatioLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioTextSecondary
                    )
                    if (project.isDraft) {
                        Text(
                            text = "DRAFT",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioViolet
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Updated $dateStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioTextSecondary
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Project options")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Open in Editor") },
                        leadingIcon = { Icon(Icons.Default.PlayArrow, null) },
                        onClick = { menuExpanded = false; onOpen() }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                        onClick = { menuExpanded = false; onDuplicate() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = StudioError) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = StudioError) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
fun TemplateCard(
    template: StudioTemplate,
    onPreview: () -> Unit = {},
    onDeleteCustom: (() -> Unit)? = null,
    onUseTemplate: () -> Unit
) {
    val resId = if (template.isCinematicCover) {
        R.drawable.img_template_cinematic_1796829171165
    } else {
        R.drawable.img_template_vlog_1796829170623
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onPreview)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = resId),
                contentDescription = template.title,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("${template.title} • ${template.category}", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(template.subtitle, style = MaterialTheme.typography.bodySmall, color = StudioTextSecondary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onUseTemplate,
                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Use Template")
                    }
                    OutlinedButton(
                        onClick = onPreview,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Preview")
                    }
                    if (onDeleteCustom != null) {
                        IconButton(onClick = onDeleteCustom) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete custom template", tint = StudioError)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ExportedVideoCard(
    record: ExportedVideoRecord,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioSurfaceElevated)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Play video", tint = StudioCyan)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(record.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${record.resolutionLabel} • ${record.frameRate} FPS • ${StorageUtils.formatFileSize(record.fileSizeBytes)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioCyan
                )
                Text(
                    TimeFormatters.formatMsCompact(record.durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioTextSecondary
                )
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Default.Share, contentDescription = "Share exported video")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete exported video", tint = StudioError)
            }
        }
    }
}

@Composable
fun EmptyStudioState(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(StudioSurface)
            .border(1.dp, StudioBorder, RoundedCornerShape(18.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = StudioViolet, modifier = Modifier.size(44.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = StudioTextSecondary)
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(containerColor = StudioViolet)
        ) {
            Text(actionLabel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewProjectScreen(
    homeViewModel: HomeViewModel,
    onBack: () -> Unit,
    onProjectCreated: (String) -> Unit
) {
    val prefs by homeViewModel.preferences.collectAsStateWithLifecycle()
    var projectName by remember { mutableStateOf("Sypayy Cut ${SimpleDateFormat("HH:mm", Locale.US).format(Date())}") }
    var aspect by remember(prefs.defaultAspectRatio) { mutableStateOf(prefs.defaultAspectRatio) }
    var fps by remember(prefs.defaultFps) { mutableIntStateOf(prefs.defaultFps) }
    var selectedTemplate by remember { mutableStateOf<StudioTemplate?>(null) }

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text("New Project") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioSurface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_project_name_input")
                )
            }

            item {
                Text("Aspect Ratio", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AspectRatioPreset.entries) { ratio ->
                        FilterChip(
                            selected = aspect == ratio,
                            onClick = { aspect = ratio },
                            leadingIcon = { Icon(Icons.Default.AspectRatio, null, modifier = Modifier.size(16.dp)) },
                            label = { Text(ratio.label) }
                        )
                    }
                }
            }

            item {
                Text("Frame Rate (FPS)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 25, 30, 50, 60).forEach { value ->
                        FilterChip(
                            selected = fps == value,
                            onClick = { fps = value },
                            label = { Text("$value") }
                        )
                    }
                }
            }

            item {
                Text("Optional Starter Template", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        FilterChip(
                            selected = selectedTemplate == null,
                            onClick = { selectedTemplate = null },
                            label = { Text("Blank Timeline") }
                        )
                    }
                    items(TemplateCatalog.templates) { tpl ->
                        FilterChip(
                            selected = selectedTemplate?.id == tpl.id,
                            onClick = {
                                selectedTemplate = tpl
                                aspect = tpl.aspectRatio
                                fps = tpl.fps
                            },
                            label = { Text(tpl.title) }
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        homeViewModel.createNewProject(
                            name = projectName,
                            aspectRatio = aspect,
                            fps = fps,
                            template = selectedTemplate,
                            onCreated = onProjectCreated
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("create_project_confirm_button")
                ) {
                    Text("Create Project & Open Timeline")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectsLibraryScreen(
    homeViewModel: HomeViewModel,
    onBack: () -> Unit,
    onOpenProject: (String) -> Unit
) {
    val projects by homeViewModel.projects.collectAsStateWithLifecycle()
    val exports by homeViewModel.exportedVideos.collectAsStateWithLifecycle()
    var showExports by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text("Projects & Media Library") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioSurface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = !showExports,
                    onClick = { showExports = false },
                    label = { Text("Projects (${projects.size})") }
                )
                FilterChip(
                    selected = showExports,
                    onClick = { showExports = true },
                    label = { Text("My Videos (${exports.size})") }
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!showExports) {
                    items(projects, key = { it.id }) { p ->
                        ProjectSummaryCard(
                            project = p,
                            onOpen = { onOpenProject(p.id) },
                            onRename = {},
                            onDuplicate = { homeViewModel.duplicateProject(p.id) },
                            onDelete = { homeViewModel.deleteProject(p.id) }
                        )
                    }
                } else {
                    items(exports, key = { it.id }) { exp ->
                        ExportedVideoCard(
                            record = exp,
                            onPlay = {
                                val file = File(exp.filePath)
                                if (file.exists()) {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val i = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, "video/mp4")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(i) }
                                }
                            },
                            onShare = {
                                val file = File(exp.filePath)
                                if (file.exists()) {
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    val s = Intent(Intent.ACTION_SEND).apply {
                                        type = "video/mp4"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(s, "Share MP4"))
                                }
                            },
                            onDelete = { homeViewModel.deleteExport(exp.id, exp.filePath) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    val prefs by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val providerHealth by settingsViewModel.providerHealth.collectAsStateWithLifecycle()
    val cacheBytes by settingsViewModel.cacheSizeBytes.collectAsStateWithLifecycle()
    var profileInput by remember(prefs.editorProfileName) { mutableStateOf(prefs.editorProfileName) }

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text("Studio Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioSurface)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("Creator Profile", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = profileInput,
                        onValueChange = { profileInput = it },
                        label = { Text("Studio Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { settingsViewModel.setProfileName(profileInput) }) {
                        Text("Save")
                    }
                }
            }

            item {
                HorizontalDivider(color = StudioBorder)
                Spacer(modifier = Modifier.height(12.dp))
                Text("Default Export Resolution", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ResolutionPreset.entries) { res ->
                        FilterChip(
                            selected = prefs.defaultResolution == res,
                            onClick = { settingsViewModel.setDefaultResolution(res) },
                            label = { Text(res.label) }
                        )
                    }
                }
            }

            item {
                Text("Default Frame Rate", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 25, 30, 50, 60).forEach { fps ->
                        FilterChip(
                            selected = prefs.defaultFps == fps,
                            onClick = { settingsViewModel.setDefaultFps(fps) },
                            label = { Text("$fps FPS") }
                        )
                    }
                }
            }

            item {
                HorizontalDivider(color = StudioBorder)
                SettingsToggleRow(
                    title = "Autosave & Project Recovery",
                    subtitle = "Automatically persist timeline edits to Room database",
                    checked = prefs.autosaveEnabled,
                    onCheckedChange = settingsViewModel::setAutosave
                )
                SettingsToggleRow(
                    title = "Snap Playhead to Clip Boundaries",
                    subtitle = "Magnetic snapping when scrubbing or placing items",
                    checked = prefs.snapToBoundaries,
                    onCheckedChange = settingsViewModel::setSnapToBoundaries
                )
                SettingsToggleRow(
                    title = "Proxy Preview (3–4 GB RAM Optimization)",
                    subtitle = "Uses 720p preview proxy while keeping full resolution on export",
                    checked = prefs.proxyPreviewForLowRam,
                    onCheckedChange = settingsViewModel::setProxyPreview
                )
                SettingsToggleRow(
                    title = "Hardware Acceleration (MediaCodec)",
                    subtitle = "Use device hardware encoders & OpenGL shaders when supported",
                    checked = prefs.hardwareAccelerationEnabled,
                    onCheckedChange = settingsViewModel::setHardwareAccel
                )
                SettingsToggleRow(
                    title = "Optional AI Assistant (Firebase AI Logic)",
                    subtitle = "Basic editor works 100% offline with zero API keys. Enable to query Gemini when online.",
                    checked = prefs.aiAssistantEnabled,
                    onCheckedChange = settingsViewModel::setAiAssistantEnabled
                )
                SettingsToggleRow(
                    title = "Prefer Offline / Local AI Mode Only",
                    subtitle = "Pause cloud Gemini requests and use on-device analysis, TTS & offline templates only.",
                    checked = prefs.preferOfflineAi,
                    onCheckedChange = settingsViewModel::setPreferOfflineAi
                )
            }

            item {
                HorizontalDivider(color = StudioBorder)
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("AI Provider Diagnostics", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = settingsViewModel::refreshProviderHealth) {
                                Text("Refresh")
                            }
                        }
                        providerHealth.forEach { h ->
                            val statusColor = when (h.status) {
                                ProviderStatus.CONNECTED -> Color(0xFF10B981)
                                ProviderStatus.OFFLINE -> Color(0xFFF59E0B)
                                ProviderStatus.UNCONFIGURED -> StudioTextSecondary
                                ProviderStatus.ERROR -> StudioError
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioSurfaceElevated)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(h.type.label, style = MaterialTheme.typography.labelLarge)
                                    Text(h.status.label, style = MaterialTheme.typography.labelSmall, color = statusColor)
                                }
                                Text(h.statusDetail, style = MaterialTheme.typography.bodySmall, color = StudioTextSecondary)
                                if (h.usage.requestCount > 0) {
                                    Text(
                                        "Requests: ${h.usage.requestCount} • Last latency: ${h.usage.lastLatencyMs} ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioCyan
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                HorizontalDivider(color = StudioBorder)
                Spacer(modifier = Modifier.height(10.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioSurface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Storage & Privacy", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Free internal storage: ${StorageUtils.formatFileSize(settingsViewModel.availableStorageBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioCyan
                        )
                        Text(
                            "Thumbnail cache: ${StorageUtils.formatFileSize(cacheBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioTextSecondary
                        )
                        Text(
                            "All video projects and personal media stay locally on your device. Nothing is uploaded automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioTextSecondary
                        )
                        OutlinedButton(onClick = settingsViewModel::clearCache) {
                            Icon(Icons.Default.CleaningServices, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Thumbnail Cache")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = StudioTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = StudioViolet)
        )
    }
}
