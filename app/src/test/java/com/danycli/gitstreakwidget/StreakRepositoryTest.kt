package com.danycli.gitstreakwidget

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class StreakRepositoryTest {

    private val today = LocalDate.of(2026, 12, 25)
    private val server = MockWebServer()
    private val requests = mutableListOf<RecordedRequest>()

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.shutdown()

    private fun repository() = StreakRepository(
        OkHttpClient(),
        graphQlUrl = server.url("/graphql").toString(),
        profileUrl = server.url("/users/").toString(),
        fallbackUrl = server.url("/fallback/").toString()
    )

    private fun answer(respond: (RecordedRequest) -> MockResponse) {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                synchronized(requests) { requests += request }
                return respond(request)
            }
        }
    }

    private fun ok(body: String) = MockResponse().setBody(body)
    private fun status(code: Int) = MockResponse().setResponseCode(code)

    /** The markup that github.com served on 2026-12-25. */
    private fun page(from: LocalDate, to: LocalDate, count: (LocalDate) -> Int): String {
        var day = from
        val html = StringBuilder("<table>")
        var i = 0
        while (day <= to) {
            val n = count(day)
            val words = if (n == 0) "No contributions" else "%,d contributions".format(java.util.Locale.US, n)
            html.append(
                """<td tabindex="0" data-ix="0" style="width: 10px" data-date="$day" id="contribution-day-component-0-$i" data-level="${if (n > 0) 1 else 0}" role="gridcell" class="ContributionCalendar-day"></td>
                  <tool-tip id="tooltip-$i" for="contribution-day-component-0-$i" popover="manual" class="sr-only">$words on some day.</tool-tip>"""
            )
            day = day.plusDays(1)
            i++
        }
        return html.append("</table>").toString()
    }

    private fun yearOf(request: RecordedRequest): Int? =
        request.requestUrl!!.queryParameter("from")?.take(4)?.toInt()

    private fun success(result: FetchResult) = (result as FetchResult.Success).data
    private fun error(result: FetchResult) = (result as FetchResult.Error).error

    @Test
    fun `reads exact counts from the public profile`() {
        answer { ok(page(LocalDate.of(2025, 12, 21), today) { if (it == today) 1234 else 0 }) }
        val data = success(repository().fetch("octocat", "", today))
        assertEquals(1234, data.contributionsOn(today))
        assertEquals(1, data.streakAsOf(today))
        assertEquals("/users/octocat/contributions", requests.single().path)
    }

    @Test
    fun `asks for the year page when the profile still ends yesterday in UTC`() {
        val utcToday = today.minusDays(1)
        answer { request ->
            when (yearOf(request)) {
                null -> ok(page(LocalDate.of(2025, 12, 21), utcToday) { if (it == utcToday) 1 else 0 })
                else -> ok(page(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)) { if (it >= utcToday && it <= today) 2 else 0 })
            }
        }
        assertEquals(2, success(repository().fetch("octocat", "", today)).streakAsOf(today))
    }

    @Test
    fun `a missing year page does not fail the refresh`() {
        answer { request ->
            if (yearOf(request) != null) status(404)
            else ok(page(LocalDate.of(2025, 12, 21), today.minusDays(1)) { if (it == today.minusDays(1)) 1 else 0 })
        }
        assertEquals(1, success(repository().fetch("octocat", "", today)).streakAsOf(today))
    }

    @Test
    fun `follows a streak across years`() {
        val streakStart = LocalDate.of(2024, 11, 5)
        answer { request ->
            val year = yearOf(request)
            val from = if (year == null) LocalDate.of(2025, 12, 21) else LocalDate.of(year, 1, 1)
            val to = if (year == null) today else LocalDate.of(year, 12, 31)
            ok(page(from, to) { if (it >= streakStart && it <= today) 3 else 0 })
        }
        val expected = java.time.temporal.ChronoUnit.DAYS.between(streakStart, today).toInt() + 1
        assertEquals(expected, success(repository().fetch("octocat", "", today)).streakAsOf(today))
        assertEquals(3, requests.size)
    }

    @Test
    fun `unknown user is reported without asking the fallback`() {
        answer { status(404) }
        assertEquals(FetchError.USER_NOT_FOUND, error(repository().fetch("nobody", "", today)))
        assertEquals(1, requests.size)
    }

    @Test
    fun `uses the fallback uncached when github does not answer`() {
        answer { request ->
            if (request.path!!.startsWith("/users/")) status(500)
            else ok("""{"contributions":[{"date":"$today","count":5}]}""")
        }
        assertEquals(5, success(repository().fetch("octocat", "", today)).contributionsOn(today))
        assertEquals("no-cache", requests.last().getHeader("Cache-Control"))
    }

    @Test
    fun `uses the fallback when the page has no graph`() {
        answer { request ->
            if (request.path!!.startsWith("/users/")) ok("<html>redesigned</html>")
            else ok("""{"contributions":[{"date":"$today","count":5}]}""")
        }
        assertEquals(1, success(repository().fetch("octocat", "", today)).streakAsOf(today))
    }

    @Test
    fun `no connection is reported as offline`() {
        val repository = repository()
        server.shutdown()
        assertEquals(FetchError.OFFLINE, error(repository.fetch("octocat", "", today)))
    }

    private fun graphQl(from: LocalDate, to: LocalDate, count: (LocalDate) -> Int): String {
        val days = generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }
            .joinToString(",") { """{"contributionCount":${count(it)},"date":"$it"}""" }
        return """{"data":{"user":{"contributionsCollection":{"contributionCalendar":{"weeks":[{"contributionDays":[$days]}]}}}}}"""
    }

    @Test
    fun `token uses GraphQL and pages by year`() {
        val streakStart = LocalDate.of(2025, 6, 1)
        answer { request ->
            val variables = JSONObject(request.body.readUtf8()).getJSONObject("variables")
            val from = LocalDate.parse(variables.getString("from").take(10))
            val to = LocalDate.parse(variables.getString("to").take(10))
            ok(graphQl(from, to) { if (it >= streakStart) 1 else 0 })
        }
        val expected = java.time.temporal.ChronoUnit.DAYS.between(streakStart, today).toInt() + 1
        assertEquals(expected, success(repository().fetch("octocat", "secret", today)).streakAsOf(today))
        assertEquals(2, requests.size)
        assertEquals("Bearer secret", requests.first().getHeader("Authorization"))
    }

    @Test
    fun `GraphQL problems map to errors the user can act on`() {
        val cases = listOf(
            status(401) to FetchError.BAD_TOKEN,
            status(403) to FetchError.BAD_TOKEN,
            status(403).setHeader("x-ratelimit-remaining", "0") to FetchError.RATE_LIMITED,
            status(502) to FetchError.SERVER,
            ok("""{"data":{"user":null},"errors":[{"type":"NOT_FOUND"}]}""") to FetchError.USER_NOT_FOUND
        )
        for ((response, expected) in cases) {
            answer { response }
            assertEquals(expected, error(repository().fetch("octocat", "secret", today)))
        }
    }
}
