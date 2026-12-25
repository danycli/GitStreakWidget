package com.danycli.gitstreakwidget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit


@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StreakSyncTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val widgets = AppWidgetManager.getInstance(context)
    private val prefs = context.getSharedPreferences("test", Context.MODE_PRIVATE)
    private val store = StreakStore(prefs)
    private val today = LocalDate.now()
    private val originalFetch = StreakSync.fetch
    private var fetches = 0
    private var widgetId = 0

    @Before
    fun setUp() {
        // Up to Android 11 the app picks the design, and takes the large one if it knows no size.
        // From Android 12 on the test host would always show the tiny one.
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", 30)
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        StreakStore.setForTest(store)
        widgetId = shadowOf(widgets).createWidget(GitWidget::class.java, R.layout.widget_week)
    }

    @After
    fun tearDown() {
        StreakSync.fetch = originalFetch
        StreakStore.setForTest(null)
        ReflectionHelpers.setStaticField(Build.VERSION::class.java, "SDK_INT", 33)
    }

    private fun answer(result: () -> FetchResult) {
        StreakSync.fetch = { _, _ -> fetches++; result() }
    }

    private fun fetched(vararg days: Pair<LocalDate, Int>, at: Long = System.currentTimeMillis()) =
        StreakData(days.toMap(), at)

    private fun widget(): View = shadowOf(widgets).getViewFor(widgetId)
    private fun text(id: Int) = widget().findViewById<TextView>(id).text.toString()
    private fun visible(id: Int) = widget().findViewById<View>(id).visibility == View.VISIBLE

    @Test
    fun `a new commit reaches the widget`() = runBlocking {
        store.signIn("octocat", "", fetched(today.minusDays(1) to 3))
        GitWidget.updateAll(context)
        assertEquals("1", text(R.id.streak_count))

        answer { FetchResult.Success(fetched(today to 2, today.minusDays(1) to 3)) }
        StreakSync.sync(context, SyncTrigger.MANUAL)

        assertEquals("2", text(R.id.streak_count))
        assertEquals("2 contributions today", text(R.id.status))
    }

    @Test
    fun `manual refresh works and ends when today is already counted`() = runBlocking {
        // v1.1 skipped this refresh and left the widget on "Syncing..." for good.
        store.signIn("octocat", "", fetched(today to 1))
        store.setSyncing(true)
        GitWidget.updateAll(context)
        assertTrue(visible(R.id.refresh_progress))

        answer { FetchResult.Success(fetched(today to 7)) }
        StreakSync.sync(context, SyncTrigger.MANUAL)

        assertEquals(1, fetches)
        assertFalse(visible(R.id.refresh_progress))
        assertEquals("7 contributions today", text(R.id.status))
    }

    @Test
    fun `a failed refresh keeps the streak, stops the spinner and says why`() = runBlocking {
        store.signIn("octocat", "", fetched(today to 1))
        answer { FetchResult.Error(FetchError.OFFLINE) }

        assertEquals(FetchError.OFFLINE, StreakSync.sync(context, SyncTrigger.MANUAL))

        assertEquals("1", text(R.id.streak_count))
        assertFalse(visible(R.id.refresh_progress))
        // Only the large design has room for the age, and the test host shows the smallest one.
        val large = WidgetRenderer(context, store.state.value).streakView(WidgetSize.WEEK)
            .apply(context, FrameLayout(context))
        assertTrue(large.findViewById<TextView>(R.id.updated).text.startsWith("Offline ·"))
        assertEquals(FetchError.OFFLINE, StreakStore(prefs).state.value.error)
    }

    @Test
    fun `a crash while fetching does not leave the spinner on`() {
        store.signIn("octocat", "", fetched(today to 1))
        answer { throw IllegalStateException() }
        runCatching { runBlocking { StreakSync.sync(context, SyncTrigger.MANUAL) } }
        assertFalse(store.state.value.isSyncing)
        assertFalse(visible(R.id.refresh_progress))
    }

    @Test
    fun `a rejected token is shown and cleared by the next success`() = runBlocking {
        store.signIn("octocat", "old", fetched(today to 1))
        answer { FetchResult.Error(FetchError.BAD_TOKEN) }
        StreakSync.sync(context, SyncTrigger.MANUAL)
        assertEquals("Token expired or rejected", text(R.id.status))

        answer { FetchResult.Success(fetched(today to 1)) }
        StreakSync.sync(context, SyncTrigger.MANUAL)
        assertNull(store.state.value.error)
    }

    @Test
    fun `a result for the previous account is dropped`() = runBlocking {
        store.signIn("first", "", fetched(today to 1))
        answer {
            store.signIn("second", "", fetched(today to 9))
            FetchResult.Success(fetched(today to 1))
        }
        StreakSync.sync(context, SyncTrigger.MANUAL)
        assertEquals("second", store.state.value.username)
        assertEquals(9, store.state.value.data!!.contributionsOn(today))
    }

    @Test
    fun `fresh data is not fetched again in the background`() = runBlocking {
        store.signIn("octocat", "", fetched(today to 1))
        answer { FetchResult.Success(fetched(today to 1)) }
        StreakSync.sync(context, SyncTrigger.BACKGROUND)
        assertEquals(0, fetches)
    }

    @Test
    fun `signed out shows the setup widget and never fetches`() = runBlocking {
        answer { FetchResult.Success(fetched()) }
        StreakSync.sync(context, SyncTrigger.MANUAL)
        assertEquals(0, fetches)
        assertNull(widget().findViewById<View>(R.id.streak_count))
    }

    @Test
    fun `how old data may be depends on whether today counts`() {
        val zone = ZoneId.of("Asia/Karachi")
        val day = LocalDate.of(2026, 12, 25)
        val noon: Instant = day.atTime(12, 0).atZone(zone).toInstant()
        fun stale(trigger: SyncTrigger, minutes: Long, committed: Boolean, now: Instant = noon) = StreakSync.isStale(
            StreakData(if (committed) mapOf(day to 1) else emptyMap(), now.minusSeconds(minutes * 60).toEpochMilli()),
            trigger, now, zone
        )
        assertTrue(stale(SyncTrigger.BACKGROUND, 14, committed = false))
        assertFalse(stale(SyncTrigger.BACKGROUND, 14, committed = true))
        assertTrue(stale(SyncTrigger.BACKGROUND, 60, committed = true))
        assertTrue(stale(SyncTrigger.UNLOCK, 3, committed = false))
        assertFalse(stale(SyncTrigger.UNLOCK, 1, committed = false))
        assertTrue(stale(SyncTrigger.MANUAL, 0, committed = true))
        // Fetched yesterday, a few minutes before midnight.
        val justAfterMidnight = day.atTime(0, 2).atZone(zone).toInstant()
        assertTrue(stale(SyncTrigger.BACKGROUND, 5, committed = true, now = justAfterMidnight))
        assertTrue(StreakSync.isStale(null, SyncTrigger.BACKGROUND))
    }

    @Test
    fun `placing a widget starts the periodic refresh and drops the old jobs`() {
        val workManager = WorkManager.getInstance(context)
        val old = OneTimeWorkRequestBuilder<GitStreakWorker>()
            .addTag(LEGACY_TAG).setInitialDelay(1, TimeUnit.DAYS).build()
        workManager.enqueue(old).result.get()

        GitWidget().onUpdate(context, widgets, intArrayOf(widgetId))

        fun periodic() = workManager.getWorkInfosForUniqueWork(PERIODIC_WORK).get().single().state
        assertEquals(WorkInfo.State.CANCELLED, workManager.getWorkInfoById(old.id).get().state)
        assertEquals(WorkInfo.State.ENQUEUED, periodic())

        store.signIn("octocat", "", fetched(today to 1))
        GitWidget().onDisabled(context)
        assertEquals(WorkInfo.State.CANCELLED, periodic())
        assertTrue("removing the widget must not sign out", store.state.value.isSignedIn)
    }
}
