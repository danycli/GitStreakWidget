package com.danycli.gitstreakwidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

class GitWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_MANUAL_REFRESH) {
            // Show the spinner right away. StreakSync clears it whether or not the refresh works.
            StreakStore.get(context).setSyncing(true)
            updateAll(context)
            requestSync(context, SyncTrigger.MANUAL)
        }
    }

    /** Runs when a widget is added, after a reboot or an app update, and every 30 minutes. */
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateAll(context)
        schedulePeriodicSync(context)
        val state = StreakStore.get(context).state.value
        if (state.isSignedIn && StreakSync.isStale(state.data, SyncTrigger.BACKGROUND)) {
            requestSync(context, SyncTrigger.BACKGROUND)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        id: Int,
        newOptions: Bundle
    ) = updateAll(context)

    /** The last widget is gone, so nothing needs the background work. The account stays. */
    override fun onDisabled(context: Context) = cancelSync(context)

    companion object {
        const val ACTION_MANUAL_REFRESH = "com.danycli.gitstreakwidget.ACTION_MANUAL_REFRESH"

        private fun widgetIds(context: Context): IntArray =
            AppWidgetManager.getInstance(context)
                .getAppWidgetIds(ComponentName(context, GitWidget::class.java))

        fun isPlaced(context: Context): Boolean = widgetIds(context).isNotEmpty()

        /** Redraws every placed widget from the stored state. Never touches the network. */
        fun updateAll(context: Context) {
            val ids = widgetIds(context)
            if (ids.isEmpty()) return
            val manager = AppWidgetManager.getInstance(context)
            val state = StreakStore.get(context).state.value
            for (id in ids) {
                manager.updateAppWidget(id, WidgetRenderer(context, state).render(manager.getAppWidgetOptions(id)))
            }
        }
    }
}

/** The designs of the widget, with the smallest room (in dp) that each one needs. */
internal enum class WidgetSize(@LayoutRes val layout: Int, val minWidth: Int, val minHeight: Int) {
    TINY(R.layout.widget_tiny, 0, 0),
    ROW(R.layout.widget_row, 220, 0),
    SQUARE(R.layout.widget_square, 0, 100),
    WEEK(R.layout.widget_week, 245, 130);

    companion object {
        fun of(width: Int, height: Int): WidgetSize =
            entries.last { width >= it.minWidth && height >= it.minHeight }
    }
}

internal const val DAY_COLUMNS = 7

/** The days of the week strip. Today is always the last one. */
internal fun recentDays(today: LocalDate): List<LocalDate> =
    (DAY_COLUMNS - 1 downTo 0).map { today.minusDays(it.toLong()) }

internal class WidgetRenderer(
    private val context: Context,
    private val state: StreakState,
    private val today: LocalDate = LocalDate.now()
) {
    fun render(options: Bundle): RemoteViews {
        if (!state.isSignedIn) return setupView()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The launcher picks the design itself, also while the widget is being resized.
            return RemoteViews(
                WidgetSize.entries.associate { size ->
                    SizeF(size.minWidth.coerceAtLeast(40).toFloat(), size.minHeight.coerceAtLeast(40).toFloat()) to
                        streakView(size)
                }
            )
        }
        // In portrait a widget is as wide as MIN_WIDTH and as high as MAX_HEIGHT.
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        return streakView(if (width == 0 || height == 0) WidgetSize.WEEK else WidgetSize.of(width, height))
    }

    private fun setupView() = RemoteViews(context.packageName, R.layout.widget_setup).apply {
        setOnClickPendingIntent(android.R.id.background, openApp())
    }

    fun streakView(size: WidgetSize): RemoteViews = RemoteViews(context.packageName, size.layout).apply {
        val data = state.data
        val committed = data?.committedOn(today) == true
        val streak = data?.streakAsOf(today)

        setOnClickPendingIntent(android.R.id.background, openApp())
        setOnClickPendingIntent(R.id.refresh, refresh())
        setViewVisibility(R.id.refresh_icon, if (state.isSyncing) View.GONE else View.VISIBLE)
        setViewVisibility(R.id.refresh_progress, if (state.isSyncing) View.VISIBLE else View.GONE)

        setTextViewText(R.id.streak_count, streak?.toString() ?: "–")
        setTextViewText(
            R.id.streak_label,
            context.resources.getQuantityString(R.plurals.day_streak, streak ?: 0)
        )
        // The flame burns once today counts.
        setInt(R.id.flame, "setImageAlpha", if (committed) 255 else 90)

        // The tiny design shows only flame and number, so it needs its words for TalkBack.
        val status = statusText(data, streak ?: 0, short = size == WidgetSize.SQUARE)
        if (size == WidgetSize.TINY) {
            val label = context.resources.getQuantityString(R.plurals.day_streak, streak ?: 0)
            setContentDescription(android.R.id.background, "${streak ?: ""} $label, $status")
            return@apply
        }

        setTextViewText(R.id.status, status)
        setTextColor(
            R.id.status,
            context.getColor(
                when {
                    needsAttention() -> R.color.danger
                    committed -> R.color.green
                    else -> R.color.amber
                }
            )
        )

        if (size == WidgetSize.WEEK) {
            setTextViewText(R.id.updated, updatedText(data))
            recentDays(today).forEachIndexed { i, day -> bindDay(i, day, data) }
        }
    }

    private fun RemoteViews.bindDay(index: Int, day: LocalDate, data: StreakData?) {
        val isToday = day == today
        val count = data?.contributionsOn(day) ?: 0
        setTextViewText(LETTERS[index], day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()))
        setTextColor(LETTERS[index], context.getColor(if (isToday) R.color.text else R.color.text_muted))
        setInt(CELLS[index], "setBackgroundResource", LEVELS[data?.levelOn(day) ?: 0])
        setImageViewResource(
            CELLS[index],
            when {
                !isToday -> android.R.color.transparent
                count > 0 -> R.drawable.day_ring_done
                else -> R.drawable.day_ring_pending
            }
        )
        val name = day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
        setContentDescription(
            CELLS[index],
            name + ", " + context.resources.getQuantityString(R.plurals.contributions, count, count)
        )
    }

    /** Problems that stay until the user does something about them. */
    private fun needsAttention() =
        state.error == FetchError.BAD_TOKEN || state.error == FetchError.USER_NOT_FOUND

    private fun statusText(data: StreakData?, streak: Int, short: Boolean): String {
        val error = state.error
        return when {
            needsAttention() && error != null -> context.getString(error.message)
            data == null && error != null -> context.getString(error.message)
            data == null -> context.getString(R.string.status_loading)
            data.committedOn(today) -> {
                val count = data.contributionsOn(today)
                if (short) {
                    context.getString(R.string.contributions_today_short, count)
                } else {
                    context.resources.getQuantityString(R.plurals.contributions_today, count, count)
                }
            }
            short -> context.getString(R.string.status_pending_short)
            streak > 0 -> context.getString(R.string.status_keep_streak)
            else -> context.getString(R.string.status_start_streak)
        }
    }

    private fun updatedText(data: StreakData?): String {
        if (data == null || data.fetchedAt == 0L) return ""
        val fetched = Instant.ofEpochMilli(data.fetchedAt).atZone(ZoneId.systemDefault())
        val time = if (fetched.toLocalDate() == today) {
            android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(data.fetchedAt))
        } else {
            fetched.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        }
        val text = when {
            state.error == null || needsAttention() -> R.string.updated_at
            state.error == FetchError.OFFLINE -> R.string.updated_offline
            else -> R.string.updated_failed
        }
        return context.getString(text, time)
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun refresh(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, GitWidget::class.java).setAction(GitWidget.ACTION_MANUAL_REFRESH),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private companion object {
        val LETTERS = intArrayOf(
            R.id.day_0_letter, R.id.day_1_letter, R.id.day_2_letter, R.id.day_3_letter,
            R.id.day_4_letter, R.id.day_5_letter, R.id.day_6_letter
        )
        val CELLS = intArrayOf(
            R.id.day_0, R.id.day_1, R.id.day_2, R.id.day_3, R.id.day_4, R.id.day_5, R.id.day_6
        )
        val LEVELS = intArrayOf(
            R.drawable.day_level_0, R.drawable.day_level_1, R.drawable.day_level_2,
            R.drawable.day_level_3, R.drawable.day_level_4
        )
    }
}
