package com.example.sypayy.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.sypayy.domain.ScriptCategory
import com.example.sypayy.domain.SubtitleLanguageOption
import com.example.sypayy.domain.TargetPlatform
import com.example.sypayy.ui.viewmodel.DirectorViewModel
import com.example.ui.theme.StudioBackground
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioError
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextSecondary
import com.example.ui.theme.StudioViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptStoryboardScreen(
    directorViewModel: DirectorViewModel,
    onBack: () -> Unit,
    onOpenCreatedProject: (String) -> Unit
) {
    val context = LocalContext.current
    val isBusy by directorViewModel.isBusy.collectAsStateWithLifecycle()
    val status by directorViewModel.statusMessage.collectAsStateWithLifecycle()
    val generatedScript by directorViewModel.generatedScript.collectAsStateWithLifecycle()
    val savedScripts by directorViewModel.savedScripts.collectAsStateWithLifecycle()
    val boardTitle by directorViewModel.storyboardTitle.collectAsStateWithLifecycle()
    val boardScenes by directorViewModel.storyboardScenes.collectAsStateWithLifecycle()
    val savedBoards by directorViewModel.savedStoryboards.collectAsStateWithLifecycle()
    val boardError by directorViewModel.storyboardError.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Script, 1 = Storyboard
    var topic by remember { mutableStateOf("Sunset Mountain Adventure") }
    var category by remember { mutableStateOf(ScriptCategory.YOUTUBE_SHORTS) }
    var language by remember { mutableStateOf(SubtitleLanguageOption.ENGLISH) }
    var durationSec by remember { mutableFloatStateOf(45f) }
    var sceneCount by remember { mutableFloatStateOf(4f) }
    var audience by remember { mutableStateOf("Travel & Creators") }
    var tone by remember { mutableStateOf("Inspiring & Energetic") }
    var exportAsJson by remember { mutableStateOf(false) }

    var pendingImageSceneId by remember { mutableStateOf<String?>(null) }
    val scenePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val targetId = pendingImageSceneId
        if (uri != null && targetId != null) {
            directorViewModel.attachReferenceImageToScene(targetId, uri)
        }
        pendingImageSceneId = null
    }

    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(if (exportAsJson) "application/json" else "text/markdown")
    ) { uri ->
        uri?.let {
            val content = directorViewModel.exportStoryboardText(exportAsJson)
            runCatching {
                context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { w -> w.write(content) }
            }
        }
    }

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = { Text("Script & Storyboard Studio") },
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text("AI Script Generator") },
                        modifier = Modifier.testTag("tab_script_generator")
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = { Text("Storyboard (${boardScenes.size})") },
                        modifier = Modifier.testTag("tab_storyboard_studio")
                    )
                }
            }

            status?.let { msg ->
                item { Text(msg, style = MaterialTheme.typography.bodySmall, color = StudioCyan) }
            }

            if (activeTab == 0) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = topic,
                                onValueChange = { topic = it },
                                label = { Text("Video Topic / Concept") },
                                modifier = Modifier.fillMaxWidth().testTag("script_topic_input")
                            )
                            Text("Script Category", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ScriptCategory.entries) { cat ->
                                    FilterChip(
                                        selected = category == cat,
                                        onClick = { category = cat },
                                        label = { Text(cat.label) }
                                    )
                                }
                            }
                            Text("Language", style = MaterialTheme.typography.labelMedium)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(SubtitleLanguageOption.entries) { lang ->
                                    FilterChip(
                                        selected = language == lang,
                                        onClick = { language = lang },
                                        label = { Text(lang.label) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = audience,
                                    onValueChange = { audience = it },
                                    label = { Text("Audience") },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = tone,
                                    onValueChange = { tone = it },
                                    label = { Text("Tone") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text("Duration: ${durationSec.toInt()}s • Scenes: ${sceneCount.toInt()}", style = MaterialTheme.typography.labelMedium)
                            Slider(value = durationSec, onValueChange = { durationSec = it }, valueRange = 15f..180f)
                            Slider(value = sceneCount, onValueChange = { sceneCount = it }, valueRange = 2f..10f)

                            Button(
                                onClick = {
                                    directorViewModel.generateScript(
                                        topic = topic,
                                        category = category,
                                        durationSec = durationSec.toInt(),
                                        language = language,
                                        audience = audience,
                                        tone = tone,
                                        sceneCount = sceneCount.toInt()
                                    )
                                },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_script_button")
                            ) {
                                Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Generate Structured Script")
                            }
                        }
                    }
                }

                if (isBusy) {
                    item { CircularProgressIndicator(color = StudioCyan) }
                }

                generatedScript?.let { script ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StudioSurface),
                            modifier = Modifier.fillMaxWidth().border(1.dp, StudioViolet, RoundedCornerShape(14.dp))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(script.videoTitle, style = MaterialTheme.typography.titleLarge)
                                Text("${script.category.label} • ${script.language.label} • ${script.tone}", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                                script.scenes.forEach { sc ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(StudioSurfaceElevated, RoundedCornerShape(10.dp))
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text("Scene ${sc.sceneNumber} (${sc.durationSec}s) • ${sc.cameraDirection}", style = MaterialTheme.typography.titleSmall)
                                        Text("Visual: ${sc.visualDescription}", style = MaterialTheme.typography.bodySmall)
                                        Text("Voice: ${sc.voiceDialogue}", style = MaterialTheme.typography.bodySmall, color = StudioCyan)
                                        Text("Sub: ${sc.subtitleText}", style = MaterialTheme.typography.labelSmall, color = StudioTextSecondary)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            directorViewModel.convertCurrentScriptToStoryboard()
                                            activeTab = 1
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("To Storyboard") }
                                    Button(
                                        onClick = {
                                            val plat = if (script.category == ScriptCategory.YOUTUBE_SHORTS) TargetPlatform.YOUTUBE_SHORTS else TargetPlatform.YOUTUBE
                                            directorViewModel.exportScriptAsTimelineProject(plat, onOpenCreatedProject)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                                        modifier = Modifier.weight(1f).testTag("export_script_project_button")
                                    ) {
                                        Icon(Icons.Default.MovieCreation, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("To Timeline")
                                    }
                                }
                            }
                        }
                    }
                }

                if (savedScripts.isNotEmpty()) {
                    item { Text("Saved Scripts (${savedScripts.size})", style = MaterialTheme.typography.titleMedium) }
                    items(savedScripts, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StudioSurface, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.videoTitle, style = MaterialTheme.typography.titleSmall)
                                Text("${item.category.label} • ${item.scenes.size} scenes", style = MaterialTheme.typography.labelSmall, color = StudioCyan)
                            }
                            OutlinedButton(onClick = { directorViewModel.selectSavedScript(item) }) { Text("Load") }
                            IconButton(onClick = { directorViewModel.deleteSavedScript(item.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete script", tint = StudioError)
                            }
                        }
                    }
                }
            } else {
                item {
                    OutlinedTextField(
                        value = boardTitle,
                        onValueChange = directorViewModel::setStoryboardTitle,
                        label = { Text("Storyboard Title") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = directorViewModel::addStoryboardScene,
                            colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Scene")
                        }
                        OutlinedButton(
                            onClick = directorViewModel::saveCurrentStoryboard,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                exportAsJson = false
                                exportDocLauncher.launch("${boardTitle.replace(" ", "_")}.md")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.SaveAs, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export .MD")
                        }
                        OutlinedButton(
                            onClick = {
                                exportAsJson = true
                                exportDocLauncher.launch("${boardTitle.replace(" ", "_")}.json")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.SaveAs, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export .JSON")
                        }
                    }
                }

                boardError?.let { err ->
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0x33EF4444))) {
                            Text(err, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = StudioError)
                        }
                    }
                }

                items(boardScenes, key = { it.id }) { sc ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioSurface),
                        modifier = Modifier.fillMaxWidth().border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Scene ${sc.sceneNumber} (${sc.durationSec}s)", style = MaterialTheme.typography.titleMedium, color = StudioCyan)
                                Row {
                                    IconButton(onClick = { directorViewModel.moveStoryboardScene(sc.id, -1) }) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { directorViewModel.moveStoryboardScene(sc.id, 1) }) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { directorViewModel.deleteStoryboardScene(sc.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete scene", tint = StudioError, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            sc.referenceImageUri?.let { uriStr ->
                                AsyncImage(
                                    model = uriStr,
                                    contentDescription = "Scene ${sc.sceneNumber} reference",
                                    modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(10.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }

                            OutlinedTextField(
                                value = sc.visualDescription,
                                onValueChange = { directorViewModel.updateStoryboardScene(sc.copy(visualDescription = it)) },
                                label = { Text("Visual Description") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = sc.cameraMovement,
                                onValueChange = { directorViewModel.updateStoryboardScene(sc.copy(cameraMovement = it)) },
                                label = { Text("Camera Movement") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = sc.dialogueOrNarration,
                                onValueChange = { directorViewModel.updateStoryboardScene(sc.copy(dialogueOrNarration = it)) },
                                label = { Text("Dialogue / Narration") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = sc.videoGenerationPrompt,
                                onValueChange = { directorViewModel.updateStoryboardScene(sc.copy(videoGenerationPrompt = it)) },
                                label = { Text("AI Image / Video Prompt") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        pendingImageSceneId = sc.id
                                        scenePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Attach Photo")
                                }
                                Button(
                                    onClick = { directorViewModel.generateStoryboardSceneImage(sc.id) },
                                    enabled = !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioViolet),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("AI Image")
                                }
                            }
                        }
                    }
                }

                if (savedBoards.isNotEmpty()) {
                    item { Text("Saved Storyboards (${savedBoards.size})", style = MaterialTheme.typography.titleMedium) }
                    items(savedBoards, key = { it.id }) { b ->
                        Row(
                            modifier = Modifier.fillMaxWidth().background(StudioSurface, RoundedCornerShape(10.dp)).padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${b.title} (${b.scenes.size} scenes)", modifier = Modifier.weight(1f))
                            OutlinedButton(onClick = { directorViewModel.loadSavedStoryboard(b) }) { Text("Load") }
                        }
                    }
                }
            }
        }
    }
}
