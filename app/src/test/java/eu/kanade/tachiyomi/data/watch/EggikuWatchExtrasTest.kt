package eu.kanade.tachiyomi.data.watch

import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class EggikuWatchExtrasTest {

    private val json = Json { ignoreUnknownKeys = true }

    // The shape Jellyfin 10.9+ answers with for fields=Trickplay
    private val answer = """
        {"Name":"Movie","Id":"abc","Trickplay":{"0f1e2d3c":{
          "320":{"Width":320,"Height":180,"TileWidth":10,"TileHeight":10,"ThumbnailCount":725,"Interval":10000,"Bandwidth":1200},
          "160":{"Width":160,"Height":90,"TileWidth":10,"TileHeight":10,"ThumbnailCount":725,"Interval":10000,"Bandwidth":400}}}}
    """

    @Test
    fun `finds the picture for a moment`() {
        val previews = JfPreviews.pick("abc", "0F1E-2D3C", json.decodeFromString<JfTrickplayItem>(answer))!!
        previews.info.width shouldBe 320
        previews.sourceId shouldBe "0f1e2d3c"
        previews.spot(0) shouldBe JfPreviews.Spot(0, 0, 0)
        previews.spot(9_999) shouldBe JfPreviews.Spot(0, 0, 0)
        previews.spot(125_000) shouldBe JfPreviews.Spot(0, 2, 1)
        previews.spot(1_000_000) shouldBe JfPreviews.Spot(1, 0, 0)
        // Past the last picture: the last one
        previews.spot(99_000_000) shouldBe JfPreviews.Spot(7, 4, 2)
    }

    @Test
    fun `no pictures on the server is fine`() {
        JfPreviews.pick("abc", "x", json.decodeFromString<JfTrickplayItem>("""{"Id":"abc"}""")) shouldBe null
        JfPreviews.pick("abc", "x", json.decodeFromString<JfTrickplayItem>("""{"Trickplay":{"x":{"320":{"Width":320}}}}""")) shouldBe null
    }

    private fun item(id: String, resumeTicks: Long = 0, playedAt: String? = null) =
        JfItem(id = id, type = "Episode", userData = JfUserData(playbackPositionTicks = resumeTicks, lastPlayedDate = playedAt))

    @Test
    fun `a spot from offline is used until the server knows better`() {
        val at = java.time.Instant.parse("2026-12-20T20:00:00Z").toEpochMilli()
        val spot = EggikuWatchSpots.Spot(600_000, 1_400_000, at)
        EggikuWatchSpots.Spot.decode(spot.encode()) shouldBe spot
        EggikuWatchSpots.merge(item("a", 100, "2026-12-19T20:00:00.0000000Z"), spot).resumeMs shouldBe 600_000
        // Carried on watching on the TV after that
        EggikuWatchSpots.merge(item("a", 9_000_000_000, "2026-12-21T01:00:00.1234567Z"), spot).resumeMs shouldBe 900_000
        // Watched to the end offline: done, and it starts over if played again
        val done = EggikuWatchSpots.merge(item("a", 100), EggikuWatchSpots.Spot(1_390_000, 1_400_000, at))
        done.userData!!.played shouldBe true
        done.resumeMs shouldBe 0
        EggikuWatchSpots.Spot.decode("rubbish") shouldBe null
    }

    private fun watched(id: String, show: String?, minutes: Long, at: String, genres: List<String> = emptyList()) = JfItem(
        id = id,
        name = id,
        type = if (show == null) "Movie" else "Episode",
        seriesName = show,
        seriesId = show,
        runTimeTicks = minutes * 60_000 * JfItem.TICKS_PER_MS,
        genres = genres,
        userData = JfUserData(played = true, lastPlayedDate = at),
    )

    @Test
    fun `stats add up`() {
        val today = LocalDate.of(2026, 12, 24)
        val items = listOf(
            watched("m1", null, 120, "2026-12-24T05:00:00Z", listOf("Comedy", "Action")),
            watched("m2", null, 90, "2026-11-02T20:00:00Z", listOf("Comedy")),
            watched("a1", "Show A", 30, "2026-12-22T20:00:00Z"),
            watched("a2", "Show A", 30, "2026-12-22T21:00:00Z"),
            watched("a3", "Show A", 30, "2026-12-22T22:00:00Z"),
            watched("b1", "Show B", 50, "2025-01-01T20:00:00Z"),
            // The same title twice, as pages can overlap while something is being marked
            watched("b1", "Show B", 50, "2025-01-01T20:00:00Z"),
        )
        val stats = EggikuWatchStats.of(items, today, ZoneOffset.UTC)
        stats.totalMs shouldBe 350 * 60_000L
        stats.movies shouldBe 2
        stats.episodes shouldBe 4
        stats.shows.map { it.name to it.episodes } shouldBe listOf("Show A" to 3, "Show B" to 1)
        stats.genres shouldBe listOf("Comedy" to 210 * 60_000L, "Action" to 120 * 60_000L)
        stats.week.map { it.second / 60_000 } shouldBe listOf(0L, 0L, 0L, 0L, 90L, 0L, 120L)
        stats.months.size shouldBe 12
        stats.months.takeLast(2).map { it.second / 60_000 } shouldBe listOf(90L, 210L)
        stats.binge shouldBe EggikuWatchStats.Binge("Show A", 3, LocalDate.of(2026, 12, 22))
        // The day is your day: 5 AM in London is still the evening before in Los Angeles
        EggikuWatchStats.of(items, today, ZoneId.of("America/Los_Angeles")).week.last().second shouldBe 0L
    }

    @Test
    fun `marking a whole show as watched isn't a binge`() {
        val today = LocalDate.of(2026, 12, 24)
        val items = (1..100).map { watched("e$it", "Long Show", 45, "2026-12-23T20:00:00Z") }
        val stats = EggikuWatchStats.of(items, today, ZoneOffset.UTC)
        stats.episodes shouldBe 100
        stats.binge shouldBe null
        stats.week.sumOf { it.second } shouldBe 0L
    }
}
