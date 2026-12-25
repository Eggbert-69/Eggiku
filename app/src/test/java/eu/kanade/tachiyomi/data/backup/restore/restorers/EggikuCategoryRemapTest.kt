package eu.kanade.tachiyomi.data.backup.restore.restorers

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class EggikuCategoryRemapTest {

    // On the old phone 4 was "Private" and 5 was "Up next"; here they are 9 and 4
    private val remap = EggikuCategoryRemap(mapOf("4" to "9", "5" to "4"))

    @Test
    fun `locks follow the category's name`() {
        remap.set(setOf("4")) shouldBe setOf("9")
    }

    @Test
    fun `notification rules keep their mode`() {
        remap.set(setOf("5:SILENT", "0:SUMMARY")) shouldBe setOf("4:SILENT", "0:SUMMARY")
    }

    @Test
    fun `categories that no longer exist are left out`() {
        remap.set(setOf("77", "4")) shouldBe setOf("9")
    }

    @Test
    fun `colors move with their category`() {
        remap.colors("4=#112233;5=#AABBCC;77=#000000") shouldBe "9=#112233;4=#AABBCC"
        remap.colors("") shouldBe ""
    }
}
