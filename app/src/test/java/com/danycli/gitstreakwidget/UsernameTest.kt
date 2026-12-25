package com.danycli.gitstreakwidget

import com.danycli.gitstreakwidget.ui.cleanUsername
import com.danycli.gitstreakwidget.ui.graphStart
import com.danycli.gitstreakwidget.ui.usernameError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class UsernameTest {

    @Test
    fun `accepts what people paste`() {
        for (input in listOf("octocat", " octocat ", "@octocat", "https://github.com/octocat/", "github.com/octocat")) {
            assertEquals("octocat", cleanUsername(input))
        }
    }

    @Test
    fun `rejects names GitHub does not allow`() {
        assertEquals(R.string.error_username_empty, usernameError(""))
        assertEquals(R.string.error_username_invalid, usernameError("-octocat"))
        assertEquals(R.string.error_username_invalid, usernameError("octo cat"))
        assertNull(usernameError("octo-cat1"))
    }

    @Test
    fun `the graph starts on a Sunday, 53 columns back`() {
        assertEquals(LocalDate.of(2025, 12, 21), graphStart(LocalDate.of(2026, 12, 25)))
        assertEquals(LocalDate.of(2025, 12, 28), graphStart(LocalDate.of(2026, 12, 27)))
    }
}
