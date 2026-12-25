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
)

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
        )
    }
}
    .getOrDefault(emptyList())

/** Up to three stories Premium News has summarised, for the AI block; the hero is left to its own card. */
fun summaryStories(stories: List<Story>): List<Story> = stories.drop(1).filter { it.summary.isNotBlank() }.take(3)
