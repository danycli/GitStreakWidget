package com.danycli.gitstreakwidget

import androidx.annotation.StringRes
import okhttp3.CacheControl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import timber.log.Timber
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

enum class FetchError(@StringRes val message: Int, val canRetry: Boolean) {
    USER_NOT_FOUND(R.string.error_user_not_found, canRetry = false),
    BAD_TOKEN(R.string.error_bad_token, canRetry = false),
    RATE_LIMITED(R.string.error_rate_limited, canRetry = true),
    OFFLINE(R.string.error_offline, canRetry = true),
    SERVER(R.string.error_server, canRetry = true),
}

sealed class FetchResult {
    data class Success(val data: StreakData) : FetchResult()
    data class Error(val error: FetchError) : FetchResult()
}

/**
 * Reads a user's contribution calendar.
 *
 * With a token it asks GitHub's GraphQL API, which includes private contributions. Without one it
 * reads the public contribution graph of the profile straight from github.com. A third-party API is
 * only the fallback: it caches answers for up to an hour, so a new commit would not show up.
 */
class StreakRepository(
    private val client: OkHttpClient = defaultClient,
    private val graphQlUrl: String = "https://api.github.com/graphql",
    private val profileUrl: String = "https://github.com/users/",
    private val fallbackUrl: String = "https://github-contributions-api.jogruber.de/v4/",
) {
    /** Blocking. Call it from a background thread. */
    fun fetch(username: String, token: String, today: LocalDate = LocalDate.now()): FetchResult = try {
        val counts = when {
            token.isNotBlank() -> fromGraphQl(username, token, today)
            else -> fromProfileOrFallback(username, today)
        }
        val past = counts.filter { (day, count) -> count > 0 && day <= today }
        FetchResult.Success(StreakData(past, System.currentTimeMillis()))
    } catch (e: FetchException) {
        Timber.w("Fetch failed: %s", e.error)
        FetchResult.Error(e.error)
    } catch (e: IOException) {
        Timber.w(e, "Network error")
        FetchResult.Error(FetchError.OFFLINE)
    } catch (e: Exception) {
        Timber.e(e, "Unexpected response")
        FetchResult.Error(FetchError.SERVER)
    }

    // --- GraphQL -----------------------------------------------------------------------------

    private fun fromGraphQl(username: String, token: String, today: LocalDate): Map<LocalDate, Int> {
        val counts = mutableMapOf<LocalDate, Int>()
        var to = today
        while (true) {
            // The API serves at most one year at a time.
            val from = to.minusYears(1).plusDays(1)
            counts += graphQlRange(username, token, from, to)
            if (!streakReaches(counts, from, today) || from.year < GITHUB_FOUNDED) return counts
            to = from.minusDays(1)
        }
    }

    private fun graphQlRange(
        username: String,
        token: String,
        from: LocalDate,
        to: LocalDate
    ): Map<LocalDate, Int> {
        val body = JSONObject()
            .put("query", GRAPHQL_QUERY)
            .put(
                "variables",
                JSONObject()
                    .put("userName", username)
                    .put("from", "${from}T00:00:00Z")
                    .put("to", "${to}T23:59:59Z")
            )
        val request = Request.Builder()
            .url(graphQlUrl)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .header("Authorization", "Bearer $token")
            .build()

        val json = client.newCall(request).execute().use { response ->
            when {
                response.isSuccessful -> JSONObject(response.body?.string().orEmpty())
                response.code == 401 -> throw FetchException(FetchError.BAD_TOKEN)
                response.isRateLimited() -> throw FetchException(FetchError.RATE_LIMITED)
                response.code == 403 -> throw FetchException(FetchError.BAD_TOKEN)
                else -> throw FetchException(FetchError.SERVER)
            }
        }
        json.optJSONArray("errors")?.optJSONObject(0)?.let { error ->
            throw FetchException(
                when (error.optString("type")) {
                    "NOT_FOUND" -> FetchError.USER_NOT_FOUND
                    "RATE_LIMITED" -> FetchError.RATE_LIMITED
                    "FORBIDDEN", "INSUFFICIENT_SCOPES" -> FetchError.BAD_TOKEN
                    else -> FetchError.SERVER
                }
            )
        }

        val weeks = json.getJSONObject("data")
            .getJSONObject("user")
            .getJSONObject("contributionsCollection")
            .getJSONObject("contributionCalendar")
            .getJSONArray("weeks")
        val counts = mutableMapOf<LocalDate, Int>()
        for (i in 0 until weeks.length()) {
            val days = weeks.getJSONObject(i).getJSONArray("contributionDays")
            for (j in 0 until days.length()) {
                val day = days.getJSONObject(j)
                counts[LocalDate.parse(day.getString("date"))] = day.getInt("contributionCount")
            }
        }
        return counts
    }

    // --- Public profile ----------------------------------------------------------------------

    private fun fromProfileOrFallback(username: String, today: LocalDate): Map<LocalDate, Int> = try {
        fromProfile(username, today)
    } catch (e: Exception) {
        if (e is FetchException && e.error == FetchError.USER_NOT_FOUND) throw e
        Timber.w(e, "github.com did not answer, trying the fallback")
        try {
            fromFallbackApi(username)
        } catch (fallback: Exception) {
            Timber.w(fallback, "Fallback failed too")
            throw e
        }
    }

    private fun fromProfile(username: String, today: LocalDate): Map<LocalDate, Int> {
        val counts = profilePage(username, year = null).toMutableMap()
        // The default page ends on today's date in UTC. East of that a new day starts earlier.
        if (today !in counts) {
            try {
                counts += profilePage(username, today.year)
            } catch (e: FetchException) {
                Timber.w("No page for %d yet", today.year)
            }
        }

        var earliest = counts.keys.min()
        var year = earliest.year
        while (streakReaches(counts, earliest, today) && year >= GITHUB_FOUNDED) {
            counts += profilePage(username, year)
            earliest = LocalDate.of(year, 1, 1)
            year--
        }
        return counts
    }

    private fun profilePage(username: String, year: Int?): Map<LocalDate, Int> {
        val url = profileUrl.toHttpUrl().newBuilder()
            .addPathSegment(username)
            .addPathSegment("contributions")
            .apply {
                if (year != null) {
                    addQueryParameter("from", "$year-01-01")
                    addQueryParameter("to", "$year-12-31")
                }
            }
            .build()
        val request = Request.Builder().url(url).header("Accept-Language", "en-US").build()
        val html = client.newCall(request).execute().use { response ->
            when {
                response.isSuccessful -> response.body?.string().orEmpty()
                response.code == 404 -> throw FetchException(FetchError.USER_NOT_FOUND)
                response.isRateLimited() -> throw FetchException(FetchError.RATE_LIMITED)
                else -> throw FetchException(FetchError.SERVER)
            }
        }
        return parseContributionGraph(html).ifEmpty { throw FetchException(FetchError.SERVER) }
    }

    private fun fromFallbackApi(username: String): Map<LocalDate, Int> {
        val url = fallbackUrl.toHttpUrl().newBuilder().addPathSegment(username).build()
        val request = Request.Builder().url(url).cacheControl(CacheControl.FORCE_NETWORK).build()
        val json = client.newCall(request).execute().use { response ->
            when {
                response.isSuccessful -> JSONObject(response.body?.string().orEmpty())
                response.code == 404 -> throw FetchException(FetchError.USER_NOT_FOUND)
                response.isRateLimited() -> throw FetchException(FetchError.RATE_LIMITED)
                else -> throw FetchException(FetchError.SERVER)
            }
        }
        val days = json.optJSONArray("contributions") ?: throw JSONException("no contributions")
        return (0 until days.length()).associate { i ->
            val day = days.getJSONObject(i)
            LocalDate.parse(day.getString("date")) to day.getInt("count")
        }
    }

    private class FetchException(val error: FetchError) : Exception(error.name)

    companion object {
        private const val GITHUB_FOUNDED = 2008

        private val defaultClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .callTimeout(30, TimeUnit.SECONDS)
                .build()
        }

        private val GRAPHQL_QUERY = """
            query(${'$'}userName: String!, ${'$'}from: DateTime!, ${'$'}to: DateTime!) {
              user(login: ${'$'}userName) {
                contributionsCollection(from: ${'$'}from, to: ${'$'}to) {
                  contributionCalendar { weeks { contributionDays { contributionCount date } } }
                }
              }
            }
        """.trimIndent()

        private fun Response.isRateLimited() =
            code == 429 || (code == 403 && (header("x-ratelimit-remaining") == "0" || header("retry-after") != null))

        /** True when the current streak still runs on [from], so older days are needed too. */
        internal fun streakReaches(counts: Map<LocalDate, Int>, from: LocalDate, today: LocalDate): Boolean {
            val last = if ((counts[today] ?: 0) > 0) today else today.minusDays(1)
            return last.minusDays(StreakData(counts).streakAsOf(today).toLong()) < from
        }
    }
}

private val DAY_CELL = Regex("""<td[^>]*\bdata-date="[^>]*>""")
private val TOOLTIP = Regex("""<tool-tip[^>]*\bfor="([^"]+)"[^>]*>\s*([^<]*)<""")
private val DATE_ATTRIBUTE = Regex("""\bdata-date="([^"]+)"""")
private val LEVEL_ATTRIBUTE = Regex("""\bdata-level="(\d)"""")
private val ID_ATTRIBUTE = Regex("""\sid="([^"]+)"""")
private val LEADING_COUNT = Regex("""^[\d,]+""")

/**
 * Reads the day cells of GitHub's contribution graph. The exact count is in the cell's tooltip
 * ("7 contributions on December 21st."). Without one, the cell's shade (0..4) still tells whether
 * the day counts.
 */
internal fun parseContributionGraph(html: String): Map<LocalDate, Int> {
    val tooltips = TOOLTIP.findAll(html).associate { it.groupValues[1] to it.groupValues[2].trim() }
    return DAY_CELL.findAll(html).mapNotNull { cell ->
        val tag = cell.value
        val date = DATE_ATTRIBUTE.find(tag)?.groupValues?.get(1) ?: return@mapNotNull null
        val level = LEVEL_ATTRIBUTE.find(tag)?.groupValues?.get(1)?.toInt() ?: 0
        val tooltip = ID_ATTRIBUTE.find(tag)?.let { tooltips[it.groupValues[1]] }
        val count = tooltip?.let { LEADING_COUNT.find(it) }?.value?.replace(",", "")?.toIntOrNull()
        LocalDate.parse(date) to (count ?: level)
    }.toMap()
}
