package com.gugu.reminder

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

private val Orange = Color(0xFFF2903F)
private val StreakBrush = Brush.linearGradient(listOf(Color(0xFFF4C542), Orange, Color(0xFFE5534B)))
private val PageBg = Color(0xFFF2F2F7)
private val CardBg = Color.White
private val Secondary = Color(0xFF8A8A8E)
private val Tertiary = Color(0xFFC7C7CC)

/** Streak calendar for one task, full screen. Mirrors ios/Gugu/StreakView.swift. */
@Composable
fun StreakScreen(tasks: List<HabitTask>, initialTaskId: String, shuffle: Int, onClose: () -> Unit) {
    // A full page over the home screen (not a dialog, which would dim the status bar).
    BackHandler(onBack = onClose)
    run {
        var taskId by remember { mutableStateOf(initialTaskId) }
        val task = tasks.firstOrNull { it.id == taskId } ?: tasks.firstOrNull() ?: return@run
        val now = remember { LocalDateTime.now() }
        val today = now.toLocalDate()
        var month by remember { mutableStateOf(YearMonth.from(today)) }
        val history = remember(task) { StreakHistory(task, today) }
        val status = remember(task) { task.streakStatus(today) }

        Surface(Modifier.fillMaxSize(), color = PageBg) {
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Text("连续记录", Modifier.align(Alignment.Center), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    TextButton(onClick = onClose, Modifier.align(Alignment.CenterEnd)) {
                        Text("完成", fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                }
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (tasks.size > 1) TaskChips(tasks, taskId) { taskId = it; month = YearMonth.from(today) }
                    HeaderCard(task, status, task.mood(now) ?: Mood.CHILL, shuffle, today)
                    MonthHeader(month, canBack = month > YearMonth.from(task.createdAt), canForward = month < YearMonth.from(today)) {
                        month = month.plusMonths(it.toLong())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(history.count(DayMark.DONE, month), "本月完成", Mood.HAPPY.background, Modifier.weight(1f)) {
                            Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                        StatTile(history.count(DayMark.REPAIRED, month), "冰冻保住", Color(0xFF5BB6E3), Modifier.weight(1f)) {
                            Text("❄", fontSize = 13.sp, color = Color.White)
                        }
                        StatTile(history.best, "最长纪录", Mood.NUDGE.background, Modifier.weight(1f)) {
                            Text("🏆", fontSize = 11.sp)
                        }
                    }
                    AnimatedContent(month, label = "month") { m -> CalendarCard(history, m, today) }
                    GoalCard(status.streak)
                }
            }
        }
    }
}

@Composable
private fun TaskChips(tasks: List<HabitTask>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        tasks.forEach { t ->
            val on = t.id == selected
            Text(
                "${t.emoji} ${t.name}",
                Modifier.background(if (on) Color.Black else CardBg, CircleShape).clickable { onSelect(t.id) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                color = if (on) Color.White else Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
            )
        }
    }
}

@Composable
private fun HeaderCard(task: HabitTask, status: StreakStatus, mood: Mood, shuffle: Int, today: LocalDate) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Row(
        Modifier.fillMaxWidth().background(CardBg, RoundedCornerShape(28.dp)).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("${task.emoji} ${task.name}", color = Secondary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(
                "${status.streak}", fontSize = 76.sp, fontWeight = FontWeight.Black, lineHeight = 80.sp, fontFamily = RoundedNumbers,
                style = LocalTextStyle.current.copy(brush = StreakBrush),
            )
            Text(if (status.streak > 0) "天连续" else "还没开始连续", color = Orange, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
            Text(statusLine(task, status, today), color = Secondary, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Box(Modifier.size(148.dp).background(mood.background.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
            MoodPicture(mood, Stickers.pick(context, mood, Stickers.daySeed(today, shuffle)), Modifier.size(124.dp))
        }
    }
}

private fun statusLine(task: HabitTask, status: StreakStatus, today: LocalDate) = when {
    task.isDone(today) -> "今天已完成，Bibu 满意。"
    status.isBroken -> if (status.lost > 1) "上一段 ${status.lost} 天断掉了。今天重新开始。" else "今天重新开始。"
    status.hasMissed -> "鸽了 ${status.missesInARow} 天，还剩 ${status.daysLeft} 天可以补救。"
    !task.isScheduled(today) -> "今天休息。"
    else -> "今天还没做，${task.timeText} 到点。"
}

@Composable
private fun MonthHeader(month: YearMonth, canBack: Boolean, canForward: Boolean, onShift: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${month.year}年${month.monthValue}月", fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
        MonthButton(Icons.AutoMirrored.Filled.KeyboardArrowLeft, canBack) { onShift(-1) }
        Spacer(Modifier.width(4.dp))
        MonthButton(Icons.AutoMirrored.Filled.KeyboardArrowRight, canForward) { onShift(1) }
    }
}

@Composable
private fun MonthButton(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).alpha(if (enabled) 1f else 0.3f).background(CardBg, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.Black) }
}

@Composable
private fun StatTile(value: Int, label: String, tint: Color, modifier: Modifier, icon: @Composable () -> Unit) {
    Column(modifier.background(CardBg, RoundedCornerShape(20.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(24.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) { icon() }
        Text("$value", fontWeight = FontWeight.Bold, fontSize = 22.sp, fontFamily = RoundedNumbers)
        Text(label, color = Secondary, fontSize = 12.sp)
    }
}

// MARK: - Calendar

/** Live streak in light orange with today in deep orange, grace days frozen in ice,
 *  breaking days crossed in red, old streaks greyed out. Same palette as iOS. */
private object Cal {
    val deep = Orange
    val liveBand = Color(0xFFFDE3CC)
    val liveText = Color(0xFFD9721F)
    val oldBand = Color(0xFFE9E9EE)
    val oldText = Color(0xFF5E5E63)
    val iceTop = Color(0xFFEAF7FF)
    val iceBottom = Color(0xFFBFE6FA)
    val iceEdge = Color(0xFF8ACDEE)
    val cross = Color(0xFFE5534B)
}

private data class Caps(val left: Boolean, val right: Boolean) {
    fun shape(r: Dp) = RoundedCornerShape(
        topStart = if (left) r else 0.dp, bottomStart = if (left) r else 0.dp,
        topEnd = if (right) r else 0.dp, bottomEnd = if (right) r else 0.dp,
    )
}

/** Rounded ends where a run (band or ice) starts/stops, including at the edges of each week row. */
private fun caps(day: LocalDate, column: Int, inRun: (LocalDate) -> Boolean): Caps? {
    if (!inRun(day)) return null
    val prev = day.minusDays(1); val next = day.plusDays(1)
    return Caps(left = column == 0 || prev.month != day.month || !inRun(prev),
                right = column == 6 || next.month != day.month || !inRun(next))
}

@Composable
private fun CalendarCard(history: StreakHistory, month: YearMonth, today: LocalDate) {
    val grid = history.monthGrid(month)
    Column(
        Modifier.fillMaxWidth().background(CardBg, RoundedCornerShape(28.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, color = Secondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        grid.chunked(7).forEach { week ->
            Row {
                (0 until 7).forEach { col ->
                    val day = week.getOrNull(col)
                    Box(Modifier.weight(1f).height(40.dp)) {
                        if (day != null) DayCell(history, day, col, today)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically) {
            Legend("连续中") { Box(Modifier.size(16.dp, 10.dp).background(Cal.liveBand, CircleShape)) }
            Legend("今天") { Box(Modifier.size(10.dp).background(Cal.deep, CircleShape)) }
            Legend("冰冻") { IceCube(Modifier.size(15.dp)) }
            Legend("断掉") { BrushCross(Modifier.size(12.dp)) }
            Legend("以前") { Box(Modifier.size(16.dp, 10.dp).background(Cal.oldBand, CircleShape)) }
        }
    }
}

@Composable
private fun Legend(text: String, swatch: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        swatch(); Spacer(Modifier.width(4.dp)); Text(text, fontSize = 11.sp, color = Secondary)
    }
}

@Composable
private fun BoxScope.DayCell(history: StreakHistory, day: LocalDate, column: Int, today: LocalDate) {
    val mark = history.mark(day)
    val band = caps(day, column) { history.inBand(it) }
    val ice = if (history.isIce(day)) caps(day, column) { history.isIce(it) } else null
    val live = history.inCurrentRun(day)
    val isToday = day == today
    val doneToday = isToday && live && mark != DayMark.TODAY

    if (band != null) {
        Box(Modifier.fillMaxSize().padding(start = if (band.left) 3.dp else 0.dp, end = if (band.right) 3.dp else 0.dp)
            .background(if (live) Cal.liveBand else Cal.oldBand, band.shape(20.dp)))
    }
    // Lift the cube so the date (kept level with its neighbours) sits in its front face.
    val cube = Modifier.align(Alignment.Center).offset(y = (-5).dp).size(40.dp)
    if (ice != null) IceCube(cube, dashed = mark == DayMark.AT_RISK, part = IcePart.BACK)
    if (isToday) {
        val ring = Modifier.align(Alignment.Center).size(36.dp)
        when {
            doneToday -> Box(ring.background(Cal.deep, CircleShape))
            live -> Box(ring.border(2.5.dp, Cal.deep, CircleShape))
            else -> Box(ring.border(2.dp, Color.Black, CircleShape))
        }
    }
    val textColor = when {
        doneToday -> Color.White
        mark == DayMark.REPAIRED || mark == DayMark.AT_RISK -> if (live) Cal.liveText else Cal.oldText // same as its band
        mark == DayMark.BROKE || mark == DayMark.MISSED -> Secondary
        mark == DayMark.TODAY -> Color.Black
        mark == DayMark.DONE -> if (band == null) Color.Black else if (live) Cal.liveText else Cal.oldText
        mark == DayMark.OFF && band != null -> if (live) Cal.liveText.copy(alpha = 0.5f) else Cal.oldText.copy(alpha = 0.45f)
        else -> Tertiary
    }
    val weight = when (mark) {
        DayMark.DONE, DayMark.TODAY -> FontWeight.Bold
        DayMark.REPAIRED, DayMark.AT_RISK -> FontWeight.Bold // same as its done neighbours
        DayMark.BROKE -> FontWeight.SemiBold
        else -> FontWeight.Normal
    }
    Text("${day.dayOfMonth}", Modifier.align(Alignment.Center), color = textColor, fontWeight = weight, fontSize = 16.sp,
        fontFamily = RoundedNumbers)
    // Frosted front of the cube over the date: same number as its neighbours, sealed in ice.
    if (ice != null) IceCube(cube, dashed = mark == DayMark.AT_RISK, part = IcePart.FRONT)
    if (mark == DayMark.BROKE) BrushCross(Modifier.align(Alignment.Center).size(26.dp), Cal.cross.copy(alpha = 0.88f))
    if (mark == DayMark.MISSED) {
        Box(Modifier.align(Alignment.Center).offset(y = 13.dp).size(4.dp).background(Secondary.copy(alpha = 0.5f), CircleShape))
    }
}

// MARK: - Goal

@Composable
private fun GoalCard(streak: Int) {
    val goal = StreakGoals.next(streak)
    val previous = StreakGoals.previous(goal)
    val progress = ((streak - previous).toFloat() / maxOf(1, goal - previous)).coerceIn(0f, 1f)
    Column(
        Modifier.fillMaxWidth().background(CardBg, RoundedCornerShape(24.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("下一个目标", fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
            Text("再 ${goal - streak} 天到 $goal 天", color = Orange, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        Box(Modifier.fillMaxWidth().height(14.dp).background(Color(0xFFEDEDF0), CircleShape)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceAtLeast(0.04f)).background(StreakBrush, CircleShape))
        }
        Row {
            StreakGoals.milestones.take(6).forEach { m ->
                val reached = streak >= m
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🔥", fontSize = if (m == goal) 18.sp else 15.sp, modifier = Modifier.alpha(if (reached) 1f else 0.25f))
                    Text("$m", fontWeight = FontWeight.Bold, fontSize = 12.sp, fontFamily = RoundedNumbers, color = if (reached) Color.Black else Tertiary)
                }
            }
        }
    }
}
