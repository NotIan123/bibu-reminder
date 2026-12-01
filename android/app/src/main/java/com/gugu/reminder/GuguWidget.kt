package com.gugu.reminder

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import java.time.LocalDateTime

private val TaskIdKey = ActionParameters.Key<String>("taskId")

/** Everything the widget shows, computed once per update. */
private data class WidgetState(
    val summary: DaySummary,
    val message: String,
    val sticker: android.graphics.Bitmap?,
    val now: LocalDateTime,
)

class GuguWidget : GlanceAppWidget() {
    // Layout follows the size the user stretched it to.
    override val sizeMode = SizeMode.Responsive(
        setOf(SMALL, WIDE, TALL)
    )

    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            // Reading the version subscribes this composition to refresh(); without a
            // tracked state change Glance keeps showing the previous frame.
            val version = currentState(VersionKey) ?: 0
            val state = remember(version) { loadState(context) }
            WidgetContent(state)
        }
    }

    private fun loadState(context: Context): WidgetState {
        val repo = TaskRepository(context)
        val now = LocalDateTime.now()
        val s = DaySummary.make(repo.load(), now)
        val message = GuiltCopy.line(
            s.mood, s.focus ?: s.today.firstOrNull(), s.streak, repo.nickname,
            missedLastTime = s.focus?.missedLastTime(now.toLocalDate()) ?: false,
            seed = now.toLocalDate().toString() + s.mood.key,
        )
        val sticker = Stickers.pick(context, s.mood, Stickers.daySeed(now.toLocalDate(), repo.stickerShuffle))
            ?.let { Stickers.firstFrame(context, it, 260) }
        return WidgetState(s, message, sticker, now)
    }

    companion object {
        private val VersionKey = intPreferencesKey("version")

        /** Redraw every placed widget with fresh data (tasks, mood, sticker). */
        suspend fun refresh(context: Context) {
            val widget = GuguWidget()
            GlanceAppWidgetManager(context).getGlanceIds(GuguWidget::class.java).forEach { id ->
                updateAppWidgetState(context, id) { prefs -> prefs[VersionKey] = (prefs[VersionKey] ?: 0) + 1 }
                widget.update(context, id)
            }
        }

        val SMALL = DpSize(110.dp, 110.dp)
        val WIDE = DpSize(250.dp, 110.dp)
        val TALL = DpSize(250.dp, 250.dp)
    }
}

class GuguWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GuguWidget()
}

/** The check button on the widget: toggles today's completion without opening the app. */
class ToggleTaskAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TaskIdKey] ?: return
        TaskRepository(context).toggle(id)
        Reminders.reschedule(context)
        GuguWidget.refresh(context)
    }
}

@Composable
private fun WidgetContent(state: WidgetState) {
    val size = LocalSize.current
    val mood = state.summary.mood
    val fg = ColorProvider(mood.foreground)
    Box(
        modifier = GlanceModifier.fillMaxSize().background(mood.background).cornerRadius(24.dp)
            .padding(12.dp).clickable(actionStartActivity<MainActivity>()),
    ) {
        when {
            size.width < GuguWidget.WIDE.width -> SmallLayout(state, fg)
            size.height < GuguWidget.TALL.height -> WideLayout(state, fg, maxTasks = 2)
            else -> TallLayout(state, fg)
        }
    }
}

@Composable
private fun Sticker(state: WidgetState, sizeDp: Int) {
    if (state.sticker != null) {
        Image(ImageProvider(state.sticker), contentDescription = "今天的表情包",
            modifier = GlanceModifier.size(sizeDp.dp))
    }
}

@Composable
private fun Streak(streak: Int, fg: ColorProvider, fontSize: Int = 20) {
    Text("🔥 $streak", style = TextStyle(color = fg, fontSize = fontSize.sp, fontWeight = FontWeight.Bold))
}

@Composable
private fun SmallLayout(state: WidgetState, fg: ColorProvider) {
    Column(GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically) {
        Sticker(state, 64)
        Streak(state.summary.streak, fg, 16)
        Text(state.message, maxLines = 2,
            style = TextStyle(color = fg, fontSize = 11.sp, fontWeight = FontWeight.Bold))
    }
}

@Composable
private fun WideLayout(state: WidgetState, fg: ColorProvider, maxTasks: Int) {
    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = GlanceModifier.width(96.dp)) {
            Sticker(state, 84)
            Streak(state.summary.streak, fg)
        }
        Spacer(GlanceModifier.width(10.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(state.message, maxLines = 2,
                style = TextStyle(color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.height(6.dp))
            TaskRows(state, fg, maxTasks)
        }
    }
}

@Composable
private fun TallLayout(state: WidgetState, fg: ColorProvider) {
    Column(GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Sticker(state, 110)
            Spacer(GlanceModifier.width(8.dp))
            Streak(state.summary.streak, fg, 24)
        }
        Text(state.message, maxLines = 3,
            style = TextStyle(color = fg, fontSize = 15.sp, fontWeight = FontWeight.Bold))
        Spacer(GlanceModifier.height(8.dp))
        TaskRows(state, fg, maxTasks = 5)
    }
}

@Composable
private fun TaskRows(state: WidgetState, fg: ColorProvider, maxTasks: Int) {
    val today = state.summary.today
    if (today.isEmpty()) {
        Text("今天没有安排", style = TextStyle(color = fg, fontSize = 12.sp))
        return
    }
    today.take(maxTasks).forEach { task ->
        val done = task.isDone(state.now.toLocalDate())
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                .background(Color.White.copy(alpha = if (done) 0.12f else 0.25f)).cornerRadius(16.dp)
                .clickable(actionRunCallback<ToggleTaskAction>(actionParametersOf(TaskIdKey to task.id))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (done) "✅" else "⭕", style = TextStyle(fontSize = 14.sp))
            Spacer(GlanceModifier.width(6.dp))
            Text("${task.emoji} ${task.name}", maxLines = 1, modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(color = fg, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None))
            Text(task.timeText, style = TextStyle(color = fg, fontSize = 11.sp))
        }
        Spacer(GlanceModifier.height(4.dp))
    }
}
