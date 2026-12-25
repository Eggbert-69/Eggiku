package eu.kanade.tachiyomi.ui.category.biometric

import android.content.Context
import android.text.format.DateFormat
import java.util.Date
import java.util.SimpleTimeZone
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

data class TimeRange(private val startTime: Duration, private val endTime: Duration) {
    override fun toString(): String {
        val startHour = startTime.inWholeHours
        val startMinute = (startTime - startHour.hours).inWholeMinutes
        val endHour = endTime.inWholeHours
        val endMinute = (endTime - endHour.hours).inWholeMinutes
        return String.format("%02d:%02d - %02d:%02d", startHour, startMinute, endHour, endMinute)
    }

    fun getFormattedString(context: Context): String {
        val startDate = Date(startTime.inWholeMilliseconds)
        val endDate = Date(endTime.inWholeMilliseconds)
        val format = DateFormat.getTimeFormat(context)
        format.timeZone = SimpleTimeZone(0, "UTC")

        return format.format(startDate) + " - " + format.format(endDate)
    }

    fun toPreferenceString(): String {
        return "${startTime.inWholeMinutes},${endTime.inWholeMinutes}"
    }

    // KMK -->
    /** Runs past midnight, like 10 PM to 7 AM. Those used to count as empty, so they never locked anything. */
    private val overnight: Boolean get() = endTime < startTime

    /** This range as pieces of one day, in minutes; an overnight one is two pieces */
    fun minutes(): List<IntRange> {
        val start = startTime.inWholeMinutes.toInt()
        val end = endTime.inWholeMinutes.toInt()
        return if (overnight) listOfNotNull(start..DAY_MINUTES, (0..end).takeIf { end > 0 }) else listOf(start..end)
    }

    fun conflictsWith(other: TimeRange): Boolean = minutes().any { mine ->
        other.minutes().any { theirs -> mine.first <= theirs.last && theirs.first <= mine.last }
    }

    operator fun contains(other: Duration): Boolean =
        if (overnight) other >= startTime || other <= endTime else other in startTime..endTime
    // KMK <--

    companion object {
        // KMK -->
        const val DAY_MINUTES = 24 * 60
        // KMK <--

        fun fromPreferenceString(timeRange: String): TimeRange? {
            val index = timeRange.indexOf(',')
            return if (index != -1) {
                TimeRange(
                    timeRange.substring(0, index).toDoubleOrNull()?.minutes ?: return null,
                    timeRange.substring(index + 1).toDoubleOrNull()?.minutes ?: return null,
                )
            } else {
                return null
            }
        }
    }
}
