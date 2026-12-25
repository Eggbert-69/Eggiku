package eu.kanade.tachiyomi.data.sync

import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupCategory
import eu.kanade.tachiyomi.data.backup.models.BackupChapter
import eu.kanade.tachiyomi.data.backup.models.BackupExtensionStore
import eu.kanade.tachiyomi.data.backup.models.BackupHistory
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.BackupTracking
import eu.kanade.tachiyomi.data.backup.models.StringSetPreferenceValue
import eu.kanade.tachiyomi.data.sync.service.SyncData
import eu.kanade.tachiyomi.data.sync.service.SyncService
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test

class SyncMergeTest {

    private class Merger : SyncService(mockk(relaxed = true), Json, mockk(relaxed = true)) {
        override suspend fun doSync(syncData: SyncData): Backup? = null
        fun merge(local: Backup, remote: Backup): Backup =
            mergeSyncData(SyncData(backup = local), SyncData(backup = remote)).backup!!
    }

    private fun chapter(n: Int, read: Boolean = false, version: Long = 0, name: String = "Chapter $n", page: Long = 0) =
        BackupChapter(url = "/c/$n", name = name, read = read, version = version, chapterNumber = n.toFloat(), lastPageRead = page)

    private fun series(title: String = "Series", author: String? = null, version: Long = 0, chapters: List<BackupChapter> = emptyList()) =
        BackupManga(source = 1, url = "/s/1", title = title, author = author, version = version, chapters = chapters)

    @Test
    fun `a renamed series stays one series and keeps its progress`() {
        val mine = series(title = "New Name", author = "Someone", version = 5, chapters = listOf(chapter(1, read = true, version = 1)))
        val old = series(title = "Old Name", version = 2, chapters = listOf(chapter(1)))
        val merged = Merger().merge(Backup(listOf(mine)), Backup(listOf(old))).backupManga
        merged.size shouldBe 1
        merged.single().title shouldBe "New Name"
        merged.single().chapters.single().read shouldBe true
    }

    @Test
    fun `a renamed chapter doesn't come back as unread`() {
        val mine = series(version = 3, chapters = listOf(chapter(12, read = true, version = 1, name = "Chapter 12: The Gate")))
        val file = series(version = 1, chapters = listOf(chapter(12)))
        val chapters = Merger().merge(Backup(listOf(mine)), Backup(listOf(file))).backupManga.single().chapters
        chapters.size shouldBe 1
        chapters.single().read shouldBe true
    }

    @Test
    fun `old copies already in the sync file are put back together`() {
        val file = listOf(
            series(title = "New", version = 9, chapters = listOf(chapter(1, read = true, version = 2), chapter(2))),
            series(title = "Old", version = 4, chapters = listOf(chapter(1), chapter(2, read = true, version = 1))),
        )
        val merged = Merger().merge(Backup(emptyList()), Backup(file)).backupManga.single()
        merged.title shouldBe "New"
        merged.chapters.filter { it.read }.map { it.url } shouldContainExactlyInAnyOrder listOf("/c/1", "/c/2")
    }

    @Test
    fun `the same number of changes on both phones keeps the further progress`() {
        val mine = series(version = 2, chapters = listOf(chapter(1, version = 1, page = 14)))
        val theirs = series(version = 2, chapters = listOf(chapter(1, read = true, version = 1)))
        val merged = Merger().merge(Backup(listOf(mine)), Backup(listOf(theirs))).backupManga.single().chapters.single()
        merged.read shouldBe true
        merged.lastPageRead shouldBe 14
    }

    @Test
    fun `reading time, trackers and ratings from the other phone aren't lost`() {
        val mine = series(version = 7).apply {
            history = listOf(BackupHistory("/c/1", 100, 60_000), BackupHistory("/c/2", 200, 5_000))
            tracking = listOf(BackupTracking(syncId = 1, libraryId = 0, mediaId = 5, lastChapterRead = 10F))
        }
        val theirs = series(version = 3).apply {
            history = listOf(BackupHistory("/c/1", 50, 90_000), BackupHistory("/c/3", 300, 7_000))
            tracking = listOf(
                BackupTracking(syncId = 1, libraryId = 0, mediaId = 5, lastChapterRead = 12F),
                BackupTracking(syncId = 2, libraryId = 0, mediaId = 8),
            )
            eggikuRating = 5
            eggikuTags = listOf("comfort read")
        }
        val merged = Merger().merge(Backup(listOf(mine)), Backup(listOf(theirs))).backupManga.single()
        merged.history.associate { it.url to (it.lastRead to it.readDuration) } shouldBe
            mapOf("/c/1" to (100L to 90_000L), "/c/2" to (200L to 5_000L), "/c/3" to (300L to 7_000L))
        merged.tracking.associate { it.syncId to it.lastChapterRead } shouldBe mapOf(1 to 12F, 2 to 0F)
        merged.eggikuRating shouldBe 5
        merged.eggikuTags shouldBe listOf("comfort read")
    }

    @Test
    fun `two new categories with the same place don't swap their series`() {
        val mine = Backup(
            listOf(series(version = 2).apply { categories = listOf(1) }),
            backupCategories = listOf(BackupCategory("Reading", 0, 10), BackupCategory("Mine", 1, 11)),
        )
        val theirs = Backup(
            listOf(BackupManga(source = 1, url = "/s/2", title = "Other", categories = listOf(1))),
            backupCategories = listOf(BackupCategory("Reading", 0, 10), BackupCategory("Theirs", 1, 11)),
        )
        val merged = Merger().merge(mine, theirs)
        val names = merged.backupCategories.associate { it.order to it.name }
        names.size shouldBe 3
        merged.backupCategories.map { it.id }.toSet().size shouldBe 3
        merged.backupManga.associate { it.url to it.categories.map(names::get) } shouldBe
            mapOf("/s/1" to listOf("Mine"), "/s/2" to listOf("Theirs"))
    }

    @Test
    fun `a lock from the other phone still locks the same category`() {
        val mine = Backup(emptyList(), backupCategories = listOf(BackupCategory("A", 0, 3), BackupCategory("B", 1, 4)))
        val theirs = Backup(
            emptyList(),
            backupCategories = listOf(BackupCategory("B", 0, 3), BackupCategory("A", 1, 4)),
            backupPreferences = listOf(
                BackupPreference("eggiku_locked_categories", StringSetPreferenceValue(setOf("3"))),
                BackupPreference("eggiku_ratings", StringSetPreferenceValue(setOf("77:5"))),
            ),
        )
        val merged = Merger().merge(mine, theirs)
        val b = merged.backupCategories.single { it.name == "B" }.id.toString()
        merged.backupPreferences shouldBe listOf(BackupPreference("eggiku_locked_categories", StringSetPreferenceValue(setOf(b))))
    }

    @Test
    fun `repos stay in the sync file`() {
        val store = BackupExtensionStore("https://repo", "Repo", null, "key", "", null, false, null)
        Merger().merge(Backup(emptyList()), Backup(emptyList(), backupExtensionStores = listOf(store)))
            .backupExtensionStores.single().name shouldBe "Repo"
        Merger().merge(Backup(emptyList(), backupExtensionStores = listOf(store)), Backup(emptyList()))
            .backupExtensionStores.single().name shouldBe "Repo"
    }
}
