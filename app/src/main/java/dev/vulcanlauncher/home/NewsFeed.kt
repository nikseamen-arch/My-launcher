package dev.vulcanlauncher.home

import org.json.JSONObject

/** One story from Premium News's feed. */
data class Story(
    val id: String,
    val title: String,
    val source: String,
    val category: String,
    val published: Long,
    val summary: String,
    val description: String,
    /** Null from a Premium News that doesn't say (before 1.9.0): then nothing is marked. */
    val read: Boolean? = null,
    /** The whole story retold for the launcher (Premium News 1.12.0 with its Worker set up); empty until it's ready. */
    val digest: String = "",
    /** "ai": retold; "excerpt": how the story starts; "short": all of a story that is only a few lines. */
    val digestType: String = "",
) {
    /** What the AI block shows. */
    val brief
        get() = if (digestType == "ai") digest else summary
}

/** How the feed is doing, for the lamp over it (Premium News 1.12.0). */
data class NewsState(
    /** Stories come retold: a story then opens without the feed's own line. */
    val digest: Boolean,
    /** Of the first [total] stories, how many open at once. */
    val ready: Int,
    val total: Int,
    val busy: Boolean,
    val updated: Long,
    /** Minutes between updates. */
    val interval: Int,
    /** Why it stopped: "offline", "limit", "wifi", "connection", "worker", "sources", or empty. */
    val problem: String,
) {
    /** Missed two updates, and at least an hour old. */
    fun stale(now: Long) = now - updated > maxOf(60, interval * 2) * 60_000L
}

enum class NewsLamp {
    GREEN,
    YELLOW,
    RED,
}

/** Green: fresh, and the first stories are ready to open. Yellow: on its way. Red: old, or stopped before the end. */
fun newsLamp(state: NewsState, now: Long): NewsLamp =
    when {
        state.busy -> NewsLamp.YELLOW
        state.stale(now) -> NewsLamp.RED
        !state.digest || state.ready >= state.total -> NewsLamp.GREEN
        state.problem.isEmpty() -> NewsLamp.YELLOW
        else -> NewsLamp.RED
    }

/** The feed's state; null from a Premium News that doesn't say (before 1.12.0). */
fun parseNewsState(json: String?): NewsState? = runCatching {
    JSONObject(json!!).optJSONObject("state")?.let { o ->
        NewsState(
            digest = o.optBoolean("digest"),
            ready = o.optInt("ready"),
            total = o.optInt("total"),
            busy = o.optBoolean("busy"),
            updated = o.optLong("updated"),
            interval = o.optInt("interval", 30),
            problem = o.optString("problem"),
        )
    }
}
    .getOrNull()

/** The stories in the provider's JSON; anything unreadable is no stories. */
fun parseFeed(json: String?): List<Story> = runCatching {
    val items = JSONObject(json!!).getJSONArray("items")
    (0 until items.length()).map {
        val o = items.getJSONObject(it)
        Story(
            id = o.getString("id"),
            title = o.getString("title"),
            source = o.optString("source"),
            category = o.optString("category"),
            published = o.optLong("published"),
            summary = o.optString("summary"),
            description = o.optString("description"),
            read = if (o.has("read")) o.optBoolean("read") else null,
            digest = o.optString("digest"),
            digestType = o.optString("digestType"),
        )
    }
}
    .getOrDefault(emptyList())

/** Up to three stories Premium News has summarised, for the AI block; the hero is left to its own card. */
fun summaryStories(stories: List<Story>): List<Story> = stories.drop(1).filter { it.brief.isNotBlank() }.take(3)
