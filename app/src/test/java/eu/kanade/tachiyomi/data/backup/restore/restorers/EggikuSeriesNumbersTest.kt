package eu.kanade.tachiyomi.data.backup.restore.restorers

import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import eu.kanade.tachiyomi.data.shelves.EggikuShelves
import eu.kanade.tachiyomi.data.smart.EggikuSmart
import io.kotest.matchers.shouldBe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Test

class EggikuSeriesNumbersTest {

    private val ids = mapOf(10L to 1L, 20L to 2L)
    private fun moved(key: String, vararg values: String) =
        (EggikuSeriesNumbers.moved(BackupPreference(key, StringSetPreferenceValue(values.toSet())), ids) as? StringSetPreferenceValue)?.value

    @Test
    fun `entries follow their series`() {
        moved("eggiku_cook_timers", "10:555", "20:666", "99:777") shouldBe setOf("1:555", "2:666")
        moved("eggiku_cook_ready", "20", "99") shouldBe setOf("2")
        moved("eggiku_migration_rejected", "10|7|/x/99") shouldBe setOf("1|7|/x/99")
    }

    @Test
    fun `nothing that acts on its own comes along`() {
        for (key in listOf("eggiku_smart_downloaded", "eggiku_bg_migration_queue", "eggiku_migration_undo", "eggiku_ratings", "eggiku_music_series_10")) {
            EggikuSeriesNumbers.handles(key) shouldBe true
            moved(key, "10:20:30") shouldBe null
        }
        EggikuSeriesNumbers.handles("eggiku_motion") shouldBe false
    }

    @Test
    fun `dropped series and universe links move, the rest is left out`() {
        val raw = """{"dropped":{"10":{"at":5},"99":{"at":6}},"waiting":{"20":7},"links":[{"from":10,"to":20,"kind":"SEQUEL"},{"from":10,"to":99,"kind":"SEQUEL"}]}"""
        val store = EggikuShelves.parse(EggikuShelves.moved(raw, ids))
        store.dropped.keys shouldBe setOf(1L)
        store.waiting shouldBe mapOf(2L to 7L)
        store.links.map { it.from to it.to } shouldBe listOf(1L to 2L)
    }

    @Test
    fun `the reading log keeps its totals`() {
        val raw = """{"2026-12-24":{"chapters":9,"seconds":600,"series":{"10":4,"99":5}}}"""
        val value = EggikuSeriesNumbers.moved(BackupPreference("eggiku_reading_log", StringPreferenceValue(raw)), ids) as StringPreferenceValue
        val day = Json.parseToJsonElement(value.value).jsonObject["2026-12-24"]!!.jsonObject
        day["chapters"].toString() shouldBe "9"
        day["series"].toString() shouldBe """{"1":4}"""
        // a backup from before series numbers were saved: left as it was
        EggikuSeriesNumbers.moved(BackupPreference("eggiku_reading_log", StringPreferenceValue(raw)), emptyMap()) shouldBe StringPreferenceValue(raw)
    }

    @Test
    fun `smart categories follow their category`() {
        val rule = EggikuSmart.Rule(
            id = "x",
            name = "Mine",
            conditions = listOf(
                EggikuSmart.Condition(EggikuSmart.Type.IN_CATEGORY, number = 12),
                EggikuSmart.Condition(EggikuSmart.Type.IN_CATEGORY, number = 40),
                EggikuSmart.Condition(EggikuSmart.Type.UNREAD_AT_LEAST, number = 12),
            ),
        )
        val out = EggikuSmart.parse(EggikuCategoryRemap(mapOf("12" to "3")).text("eggiku_smart_rules", EggikuSmart.write(listOf(rule))))
        out.single().conditions.map { it.number } shouldBe listOf(3L, Long.MIN_VALUE, 12L)
    }
}
