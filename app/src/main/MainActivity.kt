package com.clipforge.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.UUID

private val Ink = Color(0xFF0B0D12)
private val Panel = Color(0xFF171A21)
private val Panel2 = Color(0xFF20242D)
private val Cyan = Color(0xFF18C6DB)
private val Muted = Color(0xFF9BA3B2)
private val White = Color(0xFFF4F6FA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Cyan,
                    secondary = Color(0xFF7BDDE8),
                    background = Ink,
                    surface = Panel,
                    onPrimary = Ink,
                    onBackground = White,
                    onSurface = White
                )
            ) {
                ClipForgeApp()
            }
        }
    }
}

private enum class Page { HOME, PICKER, EDITOR }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClipForgeApp() {
    val context = LocalContext.current
    var projects by remember { mutableStateOf(ProjectStore.load(context)) }
    var page by remember { mutableStateOf(Page.HOME) }
    var editingProject by remember { mutableStateOf<ClipProject?>(null) }
    var pendingFilter by remember { mutableStateOf<ActivityResultContracts.PickVisualMedia.VisualMediaType>(ActivityResultContracts.PickVisualMedia.ImageAndVideo) }

    fun persist(next: List<ClipProject>) {
        projects = next.sortedByDescending { it.updatedAt }
        ProjectStore.save(context, projects)
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(30)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val clips = uris.map { createMediaClip(context, it) }
            val newProject = ClipProject(
                name = "Project ${projects.size + 1}",
                clips = clips
            )
            persist(listOf(newProject) + projects)
            editingProject = newProject
            page = Page.EDITOR
        }
    }

    fun openMediaPicker(filter: ActivityResultContracts.PickVisualMedia.VisualMediaType) {
        pendingFilter = filter
        page = Page.PICKER
    }

    when (page) {
        Page.HOME -> HomeScreen(
            projects = projects,
            onNewProject = { openMediaPicker(ActivityResultContracts.PickVisualMedia.ImageAndVideo) },
            onEditPhoto = { openMediaPicker(ActivityResultContracts.PickVisualMedia.ImageOnly) },
            onOpenProject = { editingProject = it; page = Page.EDITOR },
            onRename = { target, newName ->
                persist(projects.map { if (it.id == target.id) it.copy(name = newName, updatedAt = System.currentTimeMillis()) else it })
            },
            onDelete = { target -> persist(projects.filterNot { it.id == target.id }) },
            onDuplicate = { target ->
                val copy = target.copy(
                    id = UUID.randomUUID().toString(),
                    name = "${target.name} copy",
                    clips = target.clips.map { it.copy(id = UUID.randomUUID().toString()) },
                    updatedAt = System.currentTimeMillis()
                )
                persist(listOf(copy) + projects)
            }
        )
        Page.PICKER -> PickerScreen(
            initialFilter = pendingFilter,
            onBack = { page = Page.HOME },
            onChoose = { filter ->
                pendingFilter = filter
                mediaPicker.launch(PickVisualMediaRequest(filter))
            }
        )
        Page.EDITOR -> {
            val project = editingProject
            if (project == null) {
                page = Page.HOME
            } else {
                EditorScreen(
                    project = project,
                    onBack = { page = Page.HOME; editingProject = null },
                    onProjectChanged = { changed ->
                        editingProject = changed
                        persist(projects.map { if (it.id == changed.id) changed else it })
                    }
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    projects: List<ClipProject>,
    onNewProject: () -> Unit,
    onEditPhoto: () -> Unit,
    onOpenProject: (ClipProject) -> Unit,
    onRename: (ClipProject, String) -> Unit,
    onDelete: (ClipProject) -> Unit,
    onDuplicate: (ClipProject) -> Unit
) {
    var renameTarget by remember { mutableStateOf<ClipProject?>(null) }
    var deleteTarget by remember { mutableStateOf<ClipProject?>(null) }
    var renameText by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().background(Color(0xFFF8FBFC)).windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("◉", color = Color(0xFF11151C), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("CLIPFORGE", color = Color(0xFF202832), fontWeight = FontWeight.Black, letterSpacing = 1.8.sp)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { }) { Icon(Icons.Default.Search, null, tint = Color(0xFF202832)) }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeActionCard(
                title = "New project",
                symbol = "+",
                modifier = Modifier.weight(1.55f).height(142.dp),
                onClick = onNewProject
            )
            HomeActionCard(
                title = "Edit photo",
                symbol = "▧",
                modifier = Modifier.weight(1f).height(142.dp),
                onClick = onEditPhoto
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            HomeShortcut("AutoCut", "▣", disabled = true)
            HomeShortcut("Retouch", "✧", disabled = true)
            HomeShortcut("Auto captions", "CC", disabled = true)
            HomeShortcut("Remove BG", "◌", disabled = true)
        }

        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 20.dp, top = 6.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Projects", color = Color(0xFF161B22), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("${projects.size} saved", color = Color(0xFF7E8792), fontSize = 12.sp)
        }

        if (projects.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(bottom = 70.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("▤", color = Color(0xFF9AA4AD), fontSize = 38.sp)
                    Text("Your projects will appear here", color = Color(0xFF747D87), fontSize = 14.sp)
                    Text("Create a project to start editing offline.", color = Color(0xFF9AA4AD), fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(projects, key = { it.id }) { project ->
                    ProjectRow(
                        project = project,
                        onOpen = { onOpenProject(project) },
                        onRename = { renameText = project.name; renameTarget = project },
                        onDelete = { deleteTarget = project },
                        onDuplicate = { onDuplicate(project) }
                    )
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename project") },
            text = {
                TextField(value = renameText, onValueChange = { renameText = it }, singleLine = true, label = { Text("Project name") })
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameText.isNotBlank()) onRename(target, renameText.trim())
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete project?") },
            text = { Text("${target.name} will be removed from this device.") },
            confirmButton = {
                TextButton(onClick = { onDelete(target); deleteTarget = null }) { Text("Delete", color = Color(0xFFFF6B6B)) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun HomeActionCard(title: String, symbol: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF9DE4F5)
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(symbol, fontSize = 36.sp, color = Color(0xFF0A2632), fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(title, color = Color(0xFF071C28), fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        }
    }
}

@Composable
private fun HomeShortcut(title: String, symbol: String, disabled: Boolean) {
    Column(
        Modifier.width(74.dp).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(symbol, color = if (disabled) Color(0xFF899198) else Color(0xFF202832), fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(title, color = Color(0xFF555F68), fontSize = 10.sp, maxLines = 2)
    }
}

@Composable
private fun ProjectRow(
    project: ClipProject,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
            .clickable(onClick = onOpen).padding(9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(86.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF15191E)),
            contentAlignment = Alignment.Center
        ) {
            val imageCount = project.clips.count { it.isImage }
            Text(if (imageCount == project.clips.size) "▧" else "▶", color = Cyan, fontSize = 27.sp)
            Text("${project.clips.size} items", color = Color.White, fontSize = 9.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(project.name, color = Color(0xFF1C2229), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            Text(java.text.SimpleDateFormat("dd/MM/yyyy  HH:mm", java.util.Locale.getDefault()).format(java.util.Date(project.updatedAt)), color = Color(0xFF8D969E), fontSize = 11.sp)
            Spacer(Modifier.height(4.dp))
            Text("${formatDuration(project.durationMs)}   ·   ${project.clips.size} clips", color = Color(0xFF8D969E), fontSize = 11.sp)
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Project options", tint = Color(0xFF9BA3AA))
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(text = { Text("Rename") }, onClick = { menuExpanded = false; onRename() })
                DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menuExpanded = false; onDuplicate() })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menuExpanded = false; onDelete() })
            }
        }
    }
}

@Composable
private fun PickerScreen(
    initialFilter: ActivityResultContracts.PickVisualMedia.VisualMediaType,
    onBack: () -> Unit,
    onChoose: (ActivityResultContracts.PickVisualMedia.VisualMediaType) -> Unit
) {
    var selected by remember(initialFilter) { mutableIntStateOf(if (initialFilter == ActivityResultContracts.PickVisualMedia.ImageOnly) 1 else if (initialFilter == ActivityResultContracts.PickVisualMedia.VideoOnly) 0 else 2) }
    Column(Modifier.fillMaxSize().background(Ink).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.Close, null, tint = White) }
            Text("New project", color = White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PickerTab("Videos", selected == 0, Modifier.weight(1f)) { selected = 0 }
            PickerTab("Photos", selected == 1, Modifier.weight(1f)) { selected = 1 }
            PickerTab("All", selected == 2, Modifier.weight(1f)) { selected = 2 }
        }
        Spacer(Modifier.height(20.dp))
        Surface(Modifier.fillMaxWidth().weight(1f), color = Panel, shape = RoundedCornerShape(18.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(if (selected == 1) Icons.Default.Image else Icons.Default.Movie, null, tint = Cyan, modifier = Modifier.size(54.dp))
                Spacer(Modifier.height(12.dp))
                Text(if (selected == 0) "Choose videos" else if (selected == 1) "Choose photos" else "Choose videos and photos", color = White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                Spacer(Modifier.height(6.dp))
                Text("Your device's media picker will open. Selected files stay on this device.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        val filter = when (selected) {
                            0 -> ActivityResultContracts.PickVisualMedia.VideoOnly
                            1 -> ActivityResultContracts.PickVisualMedia.ImageOnly
                            else -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
                        }
                        onChoose(filter)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Ink)
                ) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(7.dp))
                    Text("Open media library")
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Multiple selection is supported. Photos are added as 5-second clips by default.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun PickerTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(42.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Cyan else Panel2
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = if (selected) Ink else White, fontWeight = FontWeight.SemiBold)
        }
    }
}

private val toolGroups = listOf("Edit", "Audio", "Text", "Effects", "Overlay", "Captions", "Filters", "Adjust", "Draw", "Text template")
private val toolsByGroup = mapOf(
    "Edit" to listOf("Split", "Volume", "Animations", "Effects", "Delete", "Speed", "Beats", "Crop", "Duplicate", "Replace", "Overlay", "Adjust", "Filters", "Retouch", "Remove BG", "Eye contact", "Relight", "Opacity", "Motion blur", "Transform", "Auto reframe", "Stabilize", "Extract audio", "Isolate voice", "Reduce noise", "Audio effects", "Enhance voice", "Freeze", "Reverse", "Mask", "Unlink"),
    "Audio" to listOf("Extract", "Sounds", "Sound FX", "Record", "Text to audio", "Copyright"),
    "Text" to listOf("Add text", "Auto Captions", "Stickers", "Draw", "Text template", "Text to audio", "Auto lyrics"),
    "Effects" to listOf("Video effects", "Body effects", "Photo effects"),
    "Overlay" to listOf("Add overlay", "Opacity", "Mask", "Transform"),
    "Captions" to listOf("Enter captions", "Auto Captions", "Caption templates", "Auto lyrics", "Import captions"),
    "Filters" to listOf("Original", "Mono", "Warm", "Cool", "Vintage"),
    "Adjust" to listOf("Brightness", "Contrast", "Saturation", "Brilliance", "Sharpen", "Clarity", "HSL", "Graphs", "Color wheel", "Highlights", "Shadows", "Whites", "Blacks", "Temp", "Hue", "Fade", "Vignette", "Grain"),
    "Draw" to listOf("Pen", "Marker", "Arrow", "Shape", "Eraser"),
    "Text template" to listOf("Templates", "Fonts", "Styles", "Effects", "Animations", "Bubbles", "Apply to all texts")
)
private val aiOrOnlineTools = setOf(
    "AutoCut", "Retouch", "Remove BG", "Eye contact", "Relight", "Auto reframe",
    "Isolate voice", "Reduce noise", "Enhance voice", "Text to audio", "Copyright",
    "Auto Captions", "Auto lyrics", "Body effects", "AI effects"
)

@OptIn(UnstableApi::class)
@Composable
private fun EditorScreen(
    project: ClipProject,
    onBack: () -> Unit,
    onProjectChanged: (ClipProject) -> Unit
) {
    val context = LocalContext.current
    var projectState by remember(project.id) { mutableStateOf(project) }
    var clips by remember(project.id) { mutableStateOf(project.clips) }
    var selectedClipId by remember(project.id) { mutableStateOf(project.clips.firstOrNull()?.id) }
    var group by remember { mutableStateOf("Edit") }
    var zoom by remember { mutableFloatStateOf(1f) }
    var positionMs by remember { mutableLongStateOf(project.clips.firstOrNull()?.startMs ?: 0L) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var sliderValue by remember { mutableFloatStateOf(1f) }
    var brightnessValue by remember { mutableFloatStateOf(0f) }
    var contrastValue by remember { mutableFloatStateOf(1f) }
    var saturationValue by remember { mutableFloatStateOf(1f) }
    var textValue by remember { mutableStateOf("") }
    var exporting by remember { mutableStateOf(false) }
    var undoStack by remember { mutableStateOf<List<List<MediaClip>>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<List<MediaClip>>>(emptyList()) }
    var exportQuality by remember { mutableStateOf("720P") }
    var qualityMenu by remember { mutableStateOf(false) }

    val selectedClip = clips.firstOrNull { it.id == selectedClipId } ?: clips.firstOrNull()
    val player = remember(project.id) { ExoPlayer.Builder(context).build() }
    DisposableEffect(player) { onDispose { player.release() } }

    fun saveProject(nextClips: List<MediaClip> = clips, nextProject: ClipProject = projectState) {
        clips = nextClips
        projectState = nextProject.copy(clips = nextClips, updatedAt = System.currentTimeMillis())
        onProjectChanged(projectState)
    }

    fun commitClips(next: List<MediaClip>) {
        undoStack = undoStack + listOf(clips)
        redoStack = emptyList()
        saveProject(next)
    }

    LaunchedEffect(selectedClip?.id, selectedClip?.uri, selectedClip?.startMs, selectedClip?.muted, selectedClip?.volume, selectedClip?.speed) {
        val clip = selectedClip
        if (clip != null && !clip.isImage) {
            player.pause()
            player.setMediaItem(MediaItem.fromUri(Uri.parse(clip.uri)))
            player.prepare()
            player.seekTo(clip.startMs)
            player.volume = if (clip.muted) 0f else clip.volume
            player.playbackParameters = PlaybackParameters(clip.speed)
            positionMs = clip.startMs
        } else {
            player.pause()
            player.clearMediaItems()
            positionMs = clip?.startMs ?: 0L
        }
    }

    LaunchedEffect(player, selectedClip?.id) {
        while (true) {
            if (player.isPlaying) positionMs = player.currentPosition
            delay(120)
        }
    }

    val replacePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val target = selectedClip
        if (uri != null && target != null) {
            val replacement = createMediaClip(context, uri).copy(id = target.id)
            commitClips(clips.map { if (it.id == target.id) replacement else it })
        }
    }

    Column(Modifier.fillMaxSize().background(Ink).windowInsetsPadding(WindowInsets.navigationBars)) {
        Row(
            Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { player.pause(); onBack() }) { Icon(Icons.Default.Close, null, tint = White) }
            Spacer(Modifier.weight(1f))
            Box {
                TextButtonLike(exportQuality, onClick = { qualityMenu = true })
                DropdownMenu(expanded = qualityMenu, onDismissRequest = { qualityMenu = false }) {
                    listOf("480P", "720P", "1080P").forEach { q ->
                        DropdownMenuItem(text = { Text(q) }, onClick = { exportQuality = q; qualityMenu = false })
                    }
                }
            }
            Button(
                onClick = {
                    exporting = true
                    exportProject(context, projectState.copy(clips = clips),
                        onComplete = { uri ->
                            exporting = false
                            Toast.makeText(context, "Saved to Movies/ClipForge", Toast.LENGTH_LONG).show()
                        },
                        onError = { message ->
                            exporting = false
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        }
                    )
                },
                enabled = !exporting && clips.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Ink)
            ) {
                Icon(Icons.Default.SaveAlt, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (exporting) "Exporting" else "Export")
            }
        }

        PlayerPreview(
            player = player,
            clip = selectedClip,
            textLayers = projectState.textLayers,
            modifier = Modifier.fillMaxWidth().weight(0.40f)
        )

        Row(
            Modifier.fillMaxWidth().height(46.dp).background(Color(0xFF11141A)).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SmallAction("↶", "Undo", enabled = undoStack.isNotEmpty()) {
                    if (undoStack.isNotEmpty()) {
                        val previous = undoStack.last()
                        redoStack = redoStack + listOf(clips)
                        undoStack = undoStack.dropLast(1)
                        saveProject(previous)
                    }
                }
                SmallAction("↷", "Redo", enabled = redoStack.isNotEmpty()) {
                    if (redoStack.isNotEmpty()) {
                        val next = redoStack.last()
                        undoStack = undoStack + listOf(clips)
                        redoStack = redoStack.dropLast(1)
                        saveProject(next)
                    }
                }
            }
            SmallAction(if (player.isPlaying) "Ⅱ" else "▶", if (player.isPlaying) "Pause" else "Play", enabled = selectedClip?.isImage == false) {
                if (player.isPlaying) player.pause() else player.play()
            }
            SmallAction("◇", "Keyframe", enabled = false) { }
            SmallAction("▱", "Layer", enabled = true) { group = "Overlay" }
            SmallAction("−", "Zoom", enabled = true) { zoom = (zoom * 0.8f).coerceIn(0.55f, 3f) }
            SmallAction("+", "Zoom", enabled = true) { zoom = (zoom * 1.25f).coerceIn(0.55f, 3f) }
        }

        Column(
            Modifier.fillMaxWidth().weight(0.36f).background(Color(0xFF101319))
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoomChange, _ ->
                        zoom = (zoom * zoomChange).coerceIn(0.55f, 3.5f)
                    }
                }
                .verticalScroll(rememberScrollState()).padding(vertical = 8.dp)
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${formatDuration(positionMs)} / ${formatDuration(projectState.durationMs)}", color = Muted, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("Pinch to zoom timeline  ·  ${"%.1f".format(zoom)}×", color = Muted, fontSize = 10.sp)
            }
            Slider(
                value = (positionMs.coerceAtLeast(0L).toFloat()),
                onValueChange = { value ->
                    positionMs = value.toLong()
                    if (selectedClip?.isImage == false) player.seekTo(positionMs)
                },
                valueRange = 0f..((selectedClip?.sourceDurationMs ?: 5_000L).coerceAtLeast(1L).toFloat()),
                modifier = Modifier.fillMaxWidth().height(27.dp).padding(horizontal = 8.dp)
            )
            TimelineTrack("Video", Modifier, accent = Cyan) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    clips.forEach { clip ->
                        TimelineClip(
                            clip = clip,
                            selected = clip.id == selectedClip?.id,
                            zoom = zoom,
                            onClick = { selectedClipId = clip.id; positionMs = clip.startMs }
                        )
                    }
                    Surface(
                        Modifier.width((70 * zoom).dp).height(49.dp).clickable { replacePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                        color = Panel2, shape = RoundedCornerShape(8.dp)
                    ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, null, tint = Muted) } }
                }
            }
            TimelineTrack("Audio", Modifier, accent = Color(0xFF8AA6FF)) {
                Surface(Modifier.fillMaxWidth().height(35.dp), color = Color(0xFF20283A), shape = RoundedCornerShape(7.dp)) {
                    Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
                        Text("+ Add audio", color = Color(0xFF9EB1E9), fontSize = 12.sp)
                    }
                }
            }
            TimelineTrack("Text", Modifier, accent = Color(0xFFFFD27B)) {
                Surface(Modifier.fillMaxWidth().height(35.dp), color = Color(0xFF332B1B), shape = RoundedCornerShape(7.dp)) {
                    Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
                        Text(if (projectState.textLayers.isEmpty()) "+ Add text" else projectState.textLayers.joinToString("  ·  "), color = Color(0xFFE9CA8C), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        Column(Modifier.fillMaxWidth().height(142.dp).background(Color(0xFF0D1015))) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                toolGroups.forEach { item ->
                    val active = group == item
                    Surface(
                        Modifier.clip(RoundedCornerShape(18.dp)).clickable { group = item }.padding(0.dp),
                        color = if (active) Cyan else Panel2,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text(item, Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = if (active) Ink else White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                toolsByGroup[group].orEmpty().forEach { tool ->
                    val disabled = tool in aiOrOnlineTools
                    ToolItem(tool, disabled = disabled) {
                        when (tool) {
                            "Split" -> {
                                val clip = selectedClip
                                if (clip != null && positionMs > clip.startMs && positionMs < clip.endMs) {
                                    val second = clip.copy(id = UUID.randomUUID().toString(), startMs = positionMs)
                                    val index = clips.indexOfFirst { it.id == clip.id }
                                    val next = clips.toMutableList().apply {
                                        this[index] = clip.copy(endMs = positionMs)
                                        add(index + 1, second)
                                    }
                                    commitClips(next)
                                    selectedClipId = second.id
                                    positionMs = second.startMs
                                } else {
                                    Toast.makeText(context, "Move the playhead inside the selected clip to split it.", Toast.LENGTH_SHORT).show()
                                }
                            }
                            "Volume" -> { sliderValue = selectedClip?.volume ?: 1f; dialog = "Volume" }
                            "Speed" -> { sliderValue = selectedClip?.speed ?: 1f; dialog = "Speed" }
                            "Opacity" -> { sliderValue = selectedClip?.opacity ?: 1f; dialog = "Opacity" }
                            "Delete" -> selectedClip?.let { clip -> commitClips(clips.filterNot { it.id == clip.id }); selectedClipId = clips.firstOrNull { it.id != clip.id }?.id }
                            "Duplicate" -> selectedClip?.let { clip ->
                                val copy = clip.copy(id = UUID.randomUUID().toString())
                                val index = clips.indexOfFirst { it.id == clip.id }
                                commitClips(clips.toMutableList().apply { add(index + 1, copy) })
                                selectedClipId = copy.id
                            }
                            "Replace" -> replacePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                            "Crop" -> dialog = "Crop"
                            "Adjust", "Brightness", "Contrast", "Saturation" -> {
                                brightnessValue = selectedClip?.brightness ?: 0f
                                contrastValue = selectedClip?.contrast ?: 1f
                                saturationValue = selectedClip?.saturation ?: 1f
                                dialog = "Adjust"
                            }
                            "Filters", "Original", "Mono", "Warm", "Cool", "Vintage" -> {
                                if (tool == "Filters") dialog = "Filters" else selectedClip?.let { clip -> commitClips(clips.map { if (it.id == clip.id) it.copy(filter = tool) else it }) }
                            }
                            "Add text", "Enter captions", "Stickers", "Add overlay" -> { textValue = ""; dialog = "Add text" }
                            "Extract audio", "Extract" -> Toast.makeText(context, "Audio extraction is queued for a later offline module.", Toast.LENGTH_SHORT).show()
                            "Freeze" -> Toast.makeText(context, "Frame capture for freeze clips is planned for a later build.", Toast.LENGTH_SHORT).show()
                            "Transform" -> dialog = "Transform"
                            "Apply to all texts" -> Toast.makeText(context, "Text template settings will apply to added text layers in a later build.", Toast.LENGTH_SHORT).show()
                            else -> Toast.makeText(context, "$tool is not wired in this first offline build yet.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    if (dialog == "Volume" || dialog == "Speed" || dialog == "Opacity") {
        val currentTool = dialog!!
        val range = when (currentTool) {
            "Speed" -> 0.25f..4f
            "Opacity" -> 0f..1f
            else -> 0f..1f
        }
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(currentTool) },
            text = {
                Column {
                    Text(when (currentTool) {
                        "Speed" -> "${"%.2f".format(sliderValue)}×"
                        "Opacity" -> "${(sliderValue * 100).toInt()}%"
                        else -> "${(sliderValue * 100).toInt()}%"
                    }, color = Cyan)
                    Slider(value = sliderValue.coerceIn(range.start, range.endInclusive), onValueChange = { sliderValue = it }, valueRange = range)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedClip?.let { clip ->
                        val changed = clips.map {
                            if (it.id != clip.id) it else when (currentTool) {
                                "Speed" -> it.copy(speed = sliderValue)
                                "Opacity" -> it.copy(opacity = sliderValue)
                                else -> it.copy(volume = sliderValue, muted = sliderValue <= 0f)
                            }
                        }
                        commitClips(changed)
                    }
                    dialog = null
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } }
        )
    }

    if (dialog == "Crop") {
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Crop / aspect ratio") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Original", "9:16", "16:9", "1:1", "4:5").forEach { ratio ->
                        TextButton(onClick = {
                            selectedClip?.let { clip -> commitClips(clips.map { if (it.id == clip.id) it.copy(crop = ratio) else it }) }
                            projectState = projectState.copy(aspectRatio = ratio, updatedAt = System.currentTimeMillis())
                            onProjectChanged(projectState)
                            dialog = null
                        }) { Text(ratio, color = if (projectState.aspectRatio == ratio) Cyan else White) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Done") } }
        )
    }

    if (dialog == "Filters") {
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Filters") },
            text = {
                Column {
                    listOf("Original", "Mono", "Warm", "Cool", "Vintage").forEach { filter ->
                        TextButton(onClick = {
                            selectedClip?.let { clip -> commitClips(clips.map { if (it.id == clip.id) it.copy(filter = filter) else it }) }
                            dialog = null
                        }) { Text(filter) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Close") } }
        )
    }

    if (dialog == "Adjust") {
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Adjust") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Brightness  ${"%.2f".format(brightnessValue)}", color = Muted, fontSize = 12.sp)
                    Slider(value = brightnessValue, onValueChange = { brightnessValue = it }, valueRange = -1f..1f)
                    Text("Contrast  ${"%.2f".format(contrastValue)}", color = Muted, fontSize = 12.sp)
                    Slider(value = contrastValue, onValueChange = { contrastValue = it }, valueRange = 0f..2f)
                    Text("Saturation  ${"%.2f".format(saturationValue)}", color = Muted, fontSize = 12.sp)
                    Slider(value = saturationValue, onValueChange = { saturationValue = it }, valueRange = 0f..2f)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedClip?.let { clip -> commitClips(clips.map { if (it.id == clip.id) it.copy(brightness = brightnessValue, contrast = contrastValue, saturation = saturationValue) else it }) }
                    dialog = null
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } }
        )
    }

    if (dialog == "Add text") {
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Add text layer") },
            text = { TextField(value = textValue, onValueChange = { textValue = it }, label = { Text("Text") }) },
            confirmButton = {
                TextButton(onClick = {
                    if (textValue.isNotBlank()) {
                        projectState = projectState.copy(textLayers = projectState.textLayers + textValue.trim(), updatedAt = System.currentTimeMillis())
                        onProjectChanged(projectState)
                    }
                    dialog = null
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } }
        )
    }

    if (dialog == "Transform") {
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Transform") },
            text = { Text("Transform controls are reserved in this build. Crop ratio, clip order and position are editable offline.") },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun PlayerPreview(
    player: ExoPlayer,
    clip: MediaClip?,
    textLayers: List<String>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(clip?.uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(clip?.uri, clip?.isImage) {
        bitmap = null
        if (clip?.isImage == true) {
            bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(clip.uri))?.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
        }
    }
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        when {
            clip == null -> Text("Select media to begin", color = Muted)
            clip.isImage && bitmap != null -> Image(bitmap!!.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
            clip.isImage -> Text("Loading photo…", color = Muted)
            else -> AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        this.player = player
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                    }
                },
                update = { it.player = player }
            )
        }
        if (textLayers.isNotEmpty()) {
            Text(
                text = textLayers.last(),
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.32f), RoundedCornerShape(8.dp)).padding(8.dp)
            )
        }
        if (clip != null) {
            Text("${clip.crop}  ·  ${clip.filter}", color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
        }
    }
}

@Composable
private fun TimelineTrack(label: String, modifier: Modifier, accent: Color, content: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = accent, fontSize = 10.sp, modifier = Modifier.width(48.dp))
        Box(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun TimelineClip(clip: MediaClip, selected: Boolean, zoom: Float, onClick: () -> Unit) {
    Surface(
        Modifier.width((88f * zoom).coerceIn(55f, 240f).dp).height(49.dp)
            .border(if (selected) 2.dp else 0.dp, if (selected) Cyan else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = if (clip.isImage) Color(0xFF51422E) else Color(0xFF203B49),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 5.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(if (clip.isImage) "▧ ${clip.name}" else "▶ ${clip.name}", color = White, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(formatDuration(clip.durationMs), color = Color(0xFFC8D5DD), fontSize = 9.sp)
        }
    }
}

@Composable
private fun SmallAction(symbol: String, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 4.dp).clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(symbol, color = if (enabled) White else Color(0xFF656C76), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Text(label, color = if (enabled) Muted else Color(0xFF656C76), fontSize = 8.sp)
    }
}

@Composable
private fun ToolItem(tool: String, disabled: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.width(62.dp).clip(RoundedCornerShape(10.dp))
            .clickable(enabled = !disabled, onClick = onClick)
            .background(if (disabled) Color(0xFF15181E) else Panel)
            .padding(vertical = 8.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(toolGlyph(tool), color = if (disabled) Color(0xFF515963) else Cyan, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp))
        Text(tool, color = if (disabled) Color(0xFF69727D) else White, fontSize = 9.sp, maxLines = 2, lineHeight = 10.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (disabled) Text("AI", color = Color(0xFF69727D), fontSize = 7.sp)
    }
}

private fun toolGlyph(tool: String): String = when (tool) {
    "Split" -> "✂"
    "Volume", "Audio" -> "◖))"
    "Delete" -> "⌫"
    "Speed" -> "↗"
    "Duplicate" -> "▣"
    "Crop" -> "⌗"
    "Add text", "Enter captions" -> "T"
    "Filters", "Mono", "Warm", "Cool", "Vintage" -> "◐"
    "Adjust", "Brightness", "Contrast", "Saturation" -> "☷"
    "Overlay", "Add overlay" -> "▧"
    "Effects", "Video effects", "Photo effects" -> "✧"
    else -> "○"
}

@Composable
private fun TextButtonLike(label: String, onClick: () -> Unit) {
    Surface(Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick), color = Panel2, shape = RoundedCornerShape(10.dp)) {
        Text(label + "  ▾", Modifier.padding(horizontal = 13.dp, vertical = 9.dp), color = White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
