package com.gugu.reminder

import android.Manifest
import android.app.TimePickerDialog
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Bundle
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Light background → dark status-bar icons, regardless of system dark mode.
        val clear = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(clear, clear),
            navigationBarStyle = SystemBarStyle.light(clear, clear))
        Reminders.ensureChannel(this)
        DemoData.installIfRequested(this, intent)
        // Same accent as iOS (system blue) instead of Material's default purple.
        setContent { MaterialTheme(colorScheme = IosLikeColors) { GuguApp() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuguApp() {
    val context = LocalContext.current
    val repo = remember { TaskRepository(context) }
    val scope = rememberCoroutineScope()
    var tasks by remember { mutableStateOf(repo.load()) }
    var nickname by remember { mutableStateOf(repo.nickname) }
    var shuffle by remember { mutableIntStateOf(repo.stickerShuffle) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var editing by remember { mutableStateOf<HabitTask?>(null) }
    var isNew by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var streakTaskId by remember { mutableStateOf<String?>(null) }

    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) { askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); now = LocalDateTime.now() } }

    // Any change: save, refresh alarms and the widget.
    fun commit(update: () -> Unit) {
        update()
        tasks = repo.load()
        Reminders.reschedule(context)
        scope.launch { GuguWidget.refresh(context) }
    }

    // Pick up checks made on the widget while we were in the background.
    LifecycleResumeEffect(Unit) {
        tasks = repo.load(); shuffle = repo.stickerShuffle; now = LocalDateTime.now()
        Reminders.reschedule(context)
        scope.launch { GuguWidget.refresh(context) }
        onPauseOrDispose { }
    }

    val summary = DaySummary.make(tasks, now)
    val otherDays = tasks.filter { !it.isScheduled(now.toLocalDate()) }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                colors = TopAppBarDefaults.largeTopAppBarColors(containerColor = PageGrey, scrolledContainerColor = PageGrey),
                title = { Text("Bibu 监督", fontWeight = FontWeight.Black) },
                navigationIcon = {
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "设置") }
                },
                actions = {
                    IconButton(onClick = {
                        isNew = true
                        editing = HabitTask(name = "", emoji = "✅", hour = 20, minute = 0, weekdays = HabitTask.ALL_DAYS)
                    }) { Icon(Icons.Default.Add, "新任务") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                HeroCard(summary, nickname, now, shuffle,
                    onShuffle = {
                        repo.stickerShuffle = shuffle + 1
                        shuffle = repo.stickerShuffle
                        scope.launch { GuguWidget.refresh(context) }
                    },
                    onOpenStreak = { streakTaskId = (summary.focus ?: summary.today.firstOrNull() ?: tasks.firstOrNull())?.id })
            }
            item {
                Text("今天 · ${summary.doneCount}/${summary.today.size}",
                    style = MaterialTheme.typography.titleSmall, color = Color.Gray,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp))
            }
            if (summary.today.isEmpty()) item { Text("今天没有安排", color = Color.Gray) }
            items(summary.today, key = { it.id }) { task ->
                TaskRow(task, now, isToday = true,
                    onToggle = { commit { repo.toggle(task.id) } },
                    onClick = { isNew = false; editing = task },
                    onStreak = { streakTaskId = task.id })
            }
            if (otherDays.isNotEmpty()) {
                item {
                    Text("其他日子", style = MaterialTheme.typography.titleSmall, color = Color.Gray,
                        modifier = Modifier.padding(top = 8.dp, start = 4.dp))
                }
                items(otherDays, key = { it.id }) { task ->
                    TaskRow(task, now, isToday = false, onToggle = {}, onClick = { isNew = false; editing = task },
                        onStreak = { streakTaskId = task.id })
                }
            }
        }
    }

    editing?.let { task ->
        TaskEditor(task, isNew,
            onSave = { commit { repo.upsert(it) }; editing = null },
            onDelete = { commit { repo.delete(task.id) }; editing = null },
            onDismiss = { editing = null })
    }
    streakTaskId?.let { id ->
        StreakScreen(tasks, id, shuffle, onClose = { streakTaskId = null })
    }
    if (showSettings) {
        SettingsDialog(nickname, shuffle, summary,
            onSave = { name ->
                repo.nickname = name; nickname = name
                scope.launch { GuguWidget.refresh(context) }
                showSettings = false
            },
            onDismiss = { showSettings = false })
    }
}

@Composable
private fun HeroCard(summary: DaySummary, nickname: String, now: LocalDateTime, shuffle: Int,
                     onShuffle: () -> Unit, onOpenStreak: () -> Unit) {
    val context = LocalContext.current
    val mood = summary.mood
    val day = now.toLocalDate()
    val message = GuiltCopy.line(mood, summary.focus ?: summary.today.firstOrNull(), summary.streak, nickname,
        status = summary.focus?.streakStatus(day), seed = day.toString() + mood.key)
    val sticker = Stickers.pick(context, mood, Stickers.daySeed(day, shuffle))

    Column(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(mood.background.copy(alpha = 0.85f), mood.background)),
                RoundedCornerShape(28.dp))
            .padding(vertical = 18.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth()) {
            MoodPicture(mood, sticker, Modifier.size(170.dp).align(Alignment.Center))
            if (sticker != null) { // shuffling only makes sense with a sticker pack
                IconButton(onClick = onShuffle, modifier = Modifier.align(Alignment.TopEnd)
                    .background(Color.White.copy(alpha = 0.25f), CircleShape)) {
                    Icon(Icons.Default.Refresh, "换一张", tint = mood.foreground)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(message, color = mood.foreground, fontSize = 19.sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("🔥 ${summary.streak} 天 · Bibu ${mood.label}  ›", color = mood.foreground,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.background(Color.White.copy(alpha = 0.22f), CircleShape)
                .clickable(onClick = onOpenStreak).padding(horizontal = 14.dp, vertical = 7.dp))
    }
}

/** The animated sticker if there is one, otherwise Bibu drawn for this mood. */
@Composable
internal fun MoodPicture(mood: Mood, stickerPath: String?, modifier: Modifier) {
    if (stickerPath != null) {
        AnimatedSticker(stickerPath, modifier)
    } else {
        val bitmap = remember(mood) { Mascot.render(mood, 480).asImageBitmap() }
        Image(bitmap, contentDescription = "Bibu ${mood.label}", modifier = modifier)
    }
}

/** Plays an animated WebP from assets; decoded once per file. */
@Composable
private fun AnimatedSticker(path: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val drawable = remember(path) { Stickers.animated(context, path) }
    AndroidView(
        modifier = modifier,
        factory = { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
        update = { view ->
            if (view.drawable !== drawable) {
                view.setImageDrawable(drawable)
                (drawable as? AnimatedImageDrawable)?.apply { repeatCount = AnimatedImageDrawable.REPEAT_INFINITE; start() }
            }
        },
    )
}

@Composable
private fun TaskRow(task: HabitTask, now: LocalDateTime, isToday: Boolean, onToggle: () -> Unit, onClick: () -> Unit,
                    onStreak: () -> Unit) {
    val done = task.isDone(now.toLocalDate())
    val mood = task.mood(now)
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(task.emoji, fontSize = 26.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(task.name, fontWeight = FontWeight.Medium,
                    textDecoration = if (done) TextDecoration.LineThrough else null)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${task.timeText} · ${task.weekdayText}", fontSize = 12.sp, color = Color.Gray)
                    if (mood != null && mood > Mood.CHILL) {
                        Spacer(Modifier.width(6.dp))
                        Text(mood.label, fontSize = 11.sp, color = mood.background,
                            modifier = Modifier.background(mood.background.copy(alpha = 0.15f), CircleShape)
                                .padding(horizontal = 6.dp))
                    }
                }
            }
            Text("🔥 ${task.streak(now.toLocalDate())}", color = Color(0xFFF2903F),
                modifier = Modifier.background(Color(0x1FF2903F), CircleShape).clickable(onClick = onStreak)
                    .padding(horizontal = 8.dp, vertical = 4.dp))
            if (isToday) {
                CircleCheck(done, onToggle)
            }
        }
    }
}

@Composable
private fun TaskEditor(task: HabitTask, isNew: Boolean, onSave: (HabitTask) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(task.name) }
    var emoji by remember { mutableStateOf(task.emoji) }
    var hour by remember { mutableIntStateOf(task.hour) }
    var minute by remember { mutableIntStateOf(task.minute) }
    var days by remember { mutableStateOf(task.weekdays) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "新任务" else "编辑任务") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(emoji, { emoji = it.takeLast(2) }, Modifier.width(64.dp), singleLine = true)
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(name, { name = it }, placeholder = { Text("比如：背单词、跑步") }, singleLine = true)
                }
                OutlinedButton(onClick = {
                    TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
                }) { Text("提醒时间 %02d:%02d".format(hour, minute)) }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..7).forEach { d ->
                        val on = d in days
                        Box(
                            Modifier.size(34.dp).background(if (on) MaterialTheme.colorScheme.primary else Color(0x22000000), CircleShape)
                                .clickable { days = if (on) days - d else days + d },
                            contentAlignment = Alignment.Center,
                        ) { Text(HabitTask.DAY_NAMES[d - 1], color = if (on) Color.White else Color.Black) }
                    }
                }
                Text("到点提醒，1 小时、3 小时后各追一次，23:00 最后一次。做完就不吵你。",
                    fontSize = 12.sp, color = Color.Gray)
                if (!isNew) {
                    TextButton(onClick = onDelete) { Text("删除这个任务", color = Color(0xFFE5534B)) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && days.isNotEmpty(), onClick = {
                onSave(task.copy(name = name.trim(), emoji = emoji.ifBlank { "✅" }, hour = hour, minute = minute, weekdays = days))
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun SettingsDialog(nickname: String, shuffle: Int, summary: DaySummary, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(nickname) }
    var sent by remember { mutableStateOf(false) }
    val day = LocalDateTime.now().toLocalDate()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("设置") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Bibu 怎么叫你") }, singleLine = true)
                OutlinedButton(onClick = {
                    val task = summary.focus ?: summary.today.firstOrNull() ?: TaskRepository(context).load().firstOrNull()
                    if (task != null) Reminders.notify(context, task, Mood.PANIC, test = true)
                    sent = true
                }) { Text(if (sent) "已发送，下拉通知栏看看" else "发一条测试通知") }
                Text("七种状态", fontWeight = FontWeight.SemiBold)
                LazyVerticalGrid(GridCells.Fixed(3), Modifier.height(330.dp), // 3 rows: all seven moods
                    verticalArrangement = Arrangement.spacedBy(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Mood.entries.size) { i ->
                        val mood = Mood.entries[i]
                        Column(Modifier.background(mood.background, RoundedCornerShape(14.dp)).padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            MoodPicture(mood, Stickers.pick(context, mood, Stickers.daySeed(day, shuffle)),
                                Modifier.size(64.dp))
                            Text(mood.label, color = mood.foreground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name.trim()) }) { Text("完成") } },
    )
}

/** iOS system blue / green, so both apps share one accent and one "done" colour. */
internal val AccentBlue = Color(0xFF007AFF)
/** iOS grouped background: neutral grey page, white cards. */
internal val PageGrey = Color(0xFFF2F2F7)

/**
 * Neutral colours like the iOS app. Material's defaults tint every surface (page, dialogs,
 * sheets) with the primary colour, which gave Android a lavender cast.
 */
internal val IosLikeColors = lightColorScheme(
    primary = AccentBlue, onPrimary = Color.White, secondary = AccentBlue, onSecondary = Color.White,
    primaryContainer = Color(0xFFE5F0FF), onPrimaryContainer = AccentBlue,
    background = PageGrey, onBackground = Color.Black,
    surface = PageGrey, onSurface = Color.Black, surfaceTint = Color.Transparent,
    surfaceVariant = Color(0xFFE5E5EA), onSurfaceVariant = Color(0xFF8A8A8E),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White, surfaceContainerHighest = Color.White,
    outline = Color(0xFFC7C7CC), outlineVariant = Color(0xFFE5E5EA),
)
private val DoneGreen = Color(0xFF34C759)

/** Round check like the iOS app: grey ring when open, solid green with a tick when done. */
@Composable
private fun CircleCheck(done: Boolean, onToggle: () -> Unit) {
    Box(
        Modifier.padding(start = 8.dp).size(28.dp).clip(CircleShape)
            .then(if (done) Modifier.background(DoneGreen) else Modifier.border(2.dp, Color(0xFFC7C7CC), CircleShape))
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        if (done) Icon(Icons.Default.Check, contentDescription = "已完成", tint = Color.White, modifier = Modifier.size(18.dp))
    }
}
