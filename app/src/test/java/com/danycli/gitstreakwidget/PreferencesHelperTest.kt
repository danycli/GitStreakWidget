package com.danycli.gitstreakwidget

import android.content.Context
import android.content.SharedPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.IOException

/**
 * The real store needs the Android Keystore, which does not exist on the JVM test runtime, so these
 * tests drive the caching and recovery logic through [PreferencesHelper.prefsFactoryForTest].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PreferencesHelperTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    // Uses the real file name so the recovery path's deleteSharedPreferences() hits this store.
    private fun fakeStore(): SharedPreferences =
        context.getSharedPreferences("GitStreakPrefs", Context.MODE_PRIVATE)

    @After
    fun tearDown() {
        PreferencesHelper.clearCacheForTest()
    }

    @Test
    fun `returns the same cached instance on repeated calls`() {
        PreferencesHelper.prefsFactoryForTest = { fakeStore() }

        val first = PreferencesHelper.getEncryptedSharedPreferences(context)
        val second = PreferencesHelper.getEncryptedSharedPreferences(context)

        assertSame(first, second)
    }

    @Test
    fun `values written through the cached store are readable`() {
        PreferencesHelper.prefsFactoryForTest = { fakeStore() }

        val prefs = PreferencesHelper.getEncryptedSharedPreferences(context)
        prefs.edit().putString(KEY_USERNAME, "octocat").apply()

        val reloaded = PreferencesHelper.getEncryptedSharedPreferences(context)
        assertEquals("octocat", reloaded.getString(KEY_USERNAME, null))
    }

    @Test
    fun `an unreadable store is discarded and recreated`() {
        PreferencesHelper.clearCacheForTest()
        PreferencesHelper.prefsFactoryForTest = { fakeStore() }

        // Simulate a store left behind by another Keystore key (backup restore, reset key).
        PreferencesHelper.getEncryptedSharedPreferences(context)
            .edit()
            .putString(KEY_USERNAME, "stale")
            .commit()

        PreferencesHelper.clearCacheForTest()
        var attempts = 0
        PreferencesHelper.prefsFactoryForTest = {
            attempts++
            if (attempts == 1) throw IOException("AndroidKeyStore not found") else fakeStore()
        }

        val recovered = PreferencesHelper.getEncryptedSharedPreferences(context)

        assertEquals(2, attempts)
        assertNull(recovered.getString(KEY_USERNAME, null))
    }
}
