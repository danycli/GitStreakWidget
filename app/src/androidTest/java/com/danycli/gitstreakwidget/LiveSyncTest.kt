package com.danycli.gitstreakwidget

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Runs the real chain on a device: encrypted storage, WorkManager and github.com. */
@RunWith(AndroidJUnit4::class)
class LiveSyncTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val store = StreakStore.get(context)

    @After
    fun tearDown() = store.signOut()

    @Test
    fun manualRefreshFetchesFromGitHubAndIsStored() {
        store.signIn("torvalds", "", StreakData(emptyMap(), fetchedAt = 1L))
        store.setSyncing(true)
        requestSync(context, SyncTrigger.MANUAL)

        val deadline = System.currentTimeMillis() + 45_000
        while (store.state.value.isSyncing || store.state.value.data?.fetchedAt == 1L) {
            assertTrue("no result in time: ${store.state.value}", System.currentTimeMillis() < deadline)
            Thread.sleep(200)
        }
        val state = store.state.value
        assertEquals(null, state.error)
        assertFalse(state.isSyncing)
        assertTrue(state.data!!.counts.isNotEmpty())

        // A new process reads the same thing back from the encrypted file.
        val reopened = StreakStore(PreferencesHelper.getEncryptedSharedPreferences(context)).state.value
        assertEquals(state.data, reopened.data)
        WorkManager.getInstance(context).cancelUniqueWork(IMMEDIATE_WORK)
    }
}
