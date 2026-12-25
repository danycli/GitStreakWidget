package com.danycli.gitstreakwidget.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.danycli.gitstreakwidget.FetchError
import com.danycli.gitstreakwidget.GitWidget
import com.danycli.gitstreakwidget.R
import com.danycli.gitstreakwidget.StreakData
import com.danycli.gitstreakwidget.StreakState
import com.danycli.gitstreakwidget.ui.theme.Amber
import com.danycli.gitstreakwidget.ui.theme.Danger
import com.danycli.gitstreakwidget.ui.theme.GraphLevels
import com.danycli.gitstreakwidget.ui.theme.Green
import com.danycli.gitstreakwidget.ui.theme.GreenButton
import com.danycli.gitstreakwidget.ui.theme.Surface
import com.danycli.gitstreakwidget.ui.theme.TextMuted
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(state: StreakState, onRefresh: () -> Unit, onEditAccount: () -> Unit) {
    // Ticks, so the time left, "5 min ago" and the day itself stay right while the app is open.
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(20_000)
        }
    }
    // The spinner at the top belongs to a pull. Refreshes that start by themselves stay quiet.
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(state.isSyncing) { if (!state.isSyncing) pulled = false }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text("@${state.username}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                },
                actions = {
                    IconButton(onClick = onEditAccount) {
                        Icon(Icons.Default.AccountCircle, stringResource(R.string.account_edit), tint = TextMuted)
                    }
                }
            )
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = pulled,
            onRefresh = { pulled = true; onRefresh() },
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val data = state.data
                StreakCard(state, now)
                if (data != null) {
                    StatsRow(data, now.toLocalDate())
                    GraphCard(data, now.toLocalDate())
                }
                AddWidgetCard()
                RefreshRow(state, onRefresh)
            }
        }
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(Surface, RoundedCornerShape(16.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun StreakCard(state: StreakState, now: LocalDateTime) {
    val today = now.toLocalDate()
    val data = state.data
    val committed = data?.committedOn(today) == true
    val streak = data?.streakAsOf(today)

    Panel {
        Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    streak?.let { NumberFormat.getInstance().format(it) } ?: "–",
                    fontSize = 72.sp,
                    lineHeight = 76.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    pluralStringResource(R.plurals.day_streak, streak ?: 0),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextMuted
                )
            }
            // Lit once today counts, like on the widget.
            Image(
                painterResource(R.drawable.ic_fire_mascot),
                contentDescription = null,
                alpha = if (committed) 1f else 0.35f,
                modifier = Modifier.size(104.dp)
            )
        }
        Spacer(Modifier.height(16.dp))
        val status = when {
            data == null -> stringResource(state.error?.message ?: R.string.status_loading)
            committed -> data.contributionsOn(today).let { pluralStringResource(R.plurals.contributions_today, it, it) }
            streak == 0 -> stringResource(R.string.status_start_streak)
            else -> stringResource(R.string.status_keep_streak)
        }
        Text(
            status,
            style = MaterialTheme.typography.titleMedium,
            color = when {
                committed -> Green
                data == null && state.error != null -> Danger
                else -> Amber
            }
        )
        if (data != null) {
            Text(
                if (committed) stringResource(R.string.streak_safe) else timeLeft(now),
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun timeLeft(now: LocalDateTime): String {
    val left = Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMinutes().toInt()
    return if (left >= 60) {
        stringResource(R.string.time_left, left / 60, left % 60)
    } else {
        stringResource(R.string.time_left_minutes, left)
    }
}

@Composable
private fun StatsRow(data: StreakData, today: LocalDate) {
    val from = graphStart(today)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Stat(R.string.stat_longest, remember(data) { data.longestStreak() }, Modifier.weight(1f))
        Stat(R.string.stat_total, remember(data, from) { data.totalSince(from) }, Modifier.weight(1f))
        Stat(R.string.stat_active, remember(data, from) { data.activeDaysSince(from) }, Modifier.weight(1f))
    }
}

@Composable
private fun Stat(label: Int, value: Int, modifier: Modifier) {
    Column(
        modifier
            .background(Surface, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {}
    ) {
        Text(
            NumberFormat.getInstance().format(value),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = TextMuted, maxLines = 1)
    }
}

@Composable
private fun GraphCard(data: StreakData, today: LocalDate) {
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    Panel {
        Text(stringResource(R.string.graph_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        ContributionGraph(data, today, selected, onSelect = { selected = if (selected == it) null else it })
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                selected?.let {
                    val count = data.contributionsOn(it)
                    stringResource(
                        R.string.graph_day,
                        it.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
                        pluralStringResource(R.plurals.contributions, count, count)
                    )
                } ?: stringResource(R.string.graph_hint),
                style = MaterialTheme.typography.bodySmall,
                color = if (selected == null) TextMuted else Color.Unspecified,
                modifier = Modifier.weight(1f)
            )
            Text(stringResource(R.string.graph_less), style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Spacer(Modifier.size(4.dp))
            GraphLevels.forEach {
                Box(Modifier.padding(horizontal = 1.dp).size(10.dp).background(it, RoundedCornerShape(2.dp)))
            }
            Spacer(Modifier.size(4.dp))
            Text(stringResource(R.string.graph_more), style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
    }
}

/** Shown until the widget is on the home screen. */
@Composable
private fun AddWidgetCard() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var placed by remember { mutableStateOf(GitWidget.isPlaced(context)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_START) {
                placed = GitWidget.isPlaced(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    if (placed) return

    val canPin = remember { AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported }
    Panel {
        Text(stringResource(R.string.widget_add_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(if (canPin) R.string.widget_add_body else R.string.widget_add_manual),
            style = MaterialTheme.typography.bodyMedium,
            color = TextMuted
        )
        if (canPin) {
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { pinWidget(context) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GreenButton, contentColor = Color.White)
            ) { Text(stringResource(R.string.widget_add_button)) }
        }
    }
}

private fun pinWidget(context: Context) {
    AppWidgetManager.getInstance(context)
        .requestPinAppWidget(ComponentName(context, GitWidget::class.java), null, null)
}

/** How old the numbers are and, if the last refresh failed, why. */
@Composable
private fun RefreshRow(state: StreakState, onRefresh: () -> Unit) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            state.error?.let {
                Text(stringResource(it.message), style = MaterialTheme.typography.bodyMedium, color = Danger)
            }
            val fetchedAt = state.data?.fetchedAt ?: 0L
            if (fetchedAt > 0L) {
                val age = DateUtils.getRelativeTimeSpanString(
                    fetchedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
                )
                Text(
                    context.getString(R.string.updated_at, age),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
        if (state.isSyncing) {
            CircularProgressIndicator(Modifier.padding(12.dp).size(20.dp), strokeWidth = 2.dp)
        } else {
            TextButton(onClick = onRefresh) { Text(stringResource(R.string.refresh)) }
        }
    }
}
