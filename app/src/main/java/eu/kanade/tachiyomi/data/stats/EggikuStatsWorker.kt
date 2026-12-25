package eu.kanade.tachiyomi.data.stats

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.data.achievements.EggikuAchievements
import eu.kanade.tachiyomi.data.claude.EggikuClaudeSnapshot
import eu.kanade.tachiyomi.data.cook.EggikuCookTimer
import eu.kanade.tachiyomi.data.eggikuupdate.EggikuUpdates
import eu.kanade.tachiyomi.data.notification.EggikuNotify
import eu.kanade.tachiyomi.data.notification.NotificationReceiver
import eu.kanade.tachiyomi.data.notification.Notifications
import eu.kanade.tachiyomi.data.shelves.EggikuForYou
import eu.kanade.tachiyomi.data.shelves.EggikuShelfNotifier
import eu.kanade.tachiyomi.data.shelves.EggikuUniverseSync
import eu.kanade.tachiyomi.ui.main.EggikuAppIcons
import eu.kanade.tachiyomi.ui.main.EggikuOpen
import eu.kanade.tachiyomi.ui.main.MainActivity
import eu.kanade.tachiyomi.util.system.EggikuSuperSaver
import eu.kanade.tachiyomi.util.system.notify
import eu.kanade.tachiyomi.util.system.workManager
import tachiyomi.core.common.i18n.pluralStringResource
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.i18n.kmk.KMR
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.TimeUnit

// KMK -->

/**
 * Eggiku: runs once each evening. On Sundays it sends the weekly recap, and if the nightly
 * reminder is on it nudges you when today hasn't counted toward your streak yet.
 */
class EggikuStatsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        lastRun().set(java.time.LocalDate.now().toEpochDay())
        EggikuCookTimer.checkDue(applicationContext)
        try {
            EggikuAchievements.checkAndNotify(applicationContext)
        } catch (_: Exception) {
            // Badges are a bonus
        }
        // New Eggiku build out? Say so once per build
        if (EggikuUpdates.autoCheck().get()) {
            try {
                val status = EggikuUpdates.check()
                val latest = status.latest
                val tag = latest?.let { "build-${it.branch}-${it.number}" }
                val notified = Injekt.get<PreferenceStore>()
                    .getString(Preference.appStateKey("eggiku_update_notified"), "")
                if (status.updateAvailable && latest != null && tag != null && notified.get() != tag) {
                    notified.set(tag)
                    applicationContext.notify(ID_UPDATE, Notifications.CHANNEL_COMMON) {
                        setSmallIcon(R.drawable.ic_komikku)
                        setColor(EggikuNotify.color(applicationContext))
                        setContentTitle(applicationContext.stringResource(KMR.strings.eggiku_update_notification))
                        setContentText(latest.title)
                        setContentIntent(openApp())
                        setAutoCancel(true)
                    }
                }
            } catch (_: Exception) {
                // Offline or GitHub rate limit; try again tomorrow
            }
        }
        // Share with Claude: refresh the snapshot in Drive once a day
        // (Super battery saver skips the Drive upload and the spin-off scan)
        val saver = EggikuSuperSaver.isOn()
        if (!saver) runCatching { EggikuClaudeSnapshot.write(applicationContext) }
        // Weekly look for spin-offs, and keep the friend-card picks and seasonal icon current
        try {
            EggikuForYou.refreshMyTopTitles()
            EggikuAppIcons.applySeasonal(applicationContext)
            // KMK -->
            if (!saver) {
                EggikuShelfNotifier.scanForSpinoffs(applicationContext)
                EggikuUniverseSync.run(applicationContext)
            }
            // KMK <--
        } catch (_: Exception) {
            // Extras; try again tomorrow
        }
        val log = EggikuReadingLog.all()
        val today = EggikuReadingLog.today()
        val streak = EggikuReadingLog.streak(log, today)

        // Android can hold this run back past midnight, and that's no time to say today hasn't counted yet
        val evening = LocalDateTime.now().hour >= 17
        if (evening && EggikuReadingLog.nightlyReminder().get() && streak.current > 0 && !streak.readToday) {
            applicationContext.notify(ID_REMINDER, Notifications.CHANNEL_COMMON) {
                setSmallIcon(R.drawable.ic_komikku)
                setColor(EggikuNotify.color(applicationContext))
                setContentTitle(applicationContext.stringResource(KMR.strings.stats_reminder_title))
                setContentText(
                    applicationContext.pluralStringResource(
                        KMR.plurals.stats_reminder_text,
                        streak.current,
                        streak.current,
                    ),
                )
                setContentIntent(openApp())
                // Streak saver: straight in, or let today go
                addAction(
                    R.drawable.ic_book_24dp,
                    applicationContext.stringResource(KMR.strings.notify_read_one),
                    openApp(),
                )
                addAction(
                    R.drawable.ic_close_24dp,
                    applicationContext.stringResource(KMR.strings.notify_skip_today),
                    NotificationReceiver.dismissNotificationPendingBroadcast(applicationContext, ID_REMINDER),
                )
                setAutoCancel(true)
            }
        }

        val sentWeek = Injekt.get<PreferenceStore>()
            .getString(Preference.appStateKey("eggiku_stats_recap_sent_week"), "")
        // Sunday evening. Android can hold this back while the phone rests, so Monday and Tuesday still send last week's
        val late = today.dayOfWeek == DayOfWeek.MONDAY || today.dayOfWeek == DayOfWeek.TUESDAY
        val weekStart = EggikuReadingLog.weekStart(today).let { if (late) it.minusWeeks(1) else it }
        if (EggikuReadingLog.weeklyRecap().get() &&
            (today.dayOfWeek == DayOfWeek.SUNDAY || (late && sentWeek.get().isNotBlank())) &&
            sentWeek.get() != weekStart.toString()
        ) {
            val week = EggikuReadingLog.sum(log, weekStart, weekStart.plusDays(6))
            if (week.chapters > 0 || week.seconds > 0) {
                val previous = EggikuReadingLog.sum(log, weekStart.minusWeeks(1), weekStart.minusDays(1))
                val text = applicationContext.stringResource(
                    KMR.strings.stats_weekly_recap_text,
                    week.chapters,
                    week.seconds / 60,
                    previous.chapters,
                    streak.current,
                )
                // A picture of the week, as a card
                val card = if (EggikuNotify.recapPicture().get()) {
                    EggikuNotify.recapCard(
                        applicationContext,
                        heading = applicationContext.stringResource(KMR.strings.stats_weekly_recap_title),
                        big = applicationContext.stringResource(KMR.strings.notify_recap_chapters, week.chapters),
                        lines = listOf(
                            applicationContext.stringResource(KMR.strings.notify_recap_minutes, week.seconds / 60),
                            applicationContext.stringResource(KMR.strings.notify_recap_streak, streak.current),
                        ),
                    )
                } else {
                    null
                }
                applicationContext.notify(ID_WEEKLY_RECAP, Notifications.CHANNEL_COMMON) {
                    setSmallIcon(R.drawable.ic_komikku)
                    setColor(EggikuNotify.color(applicationContext))
                    setContentTitle(applicationContext.stringResource(KMR.strings.stats_weekly_recap_title))
                    setContentText(text)
                    if (card != null) {
                        setStyle(
                            NotificationCompat.BigPictureStyle().bigPicture(card).setSummaryText(text),
                        )
                    } else {
                        setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    }
                    setContentIntent(openApp())
                    setAutoCancel(true)
                }
            }
            sentWeek.set(weekStart.toString())
        }

        // Monthly wrap: on the 1st, last month's Wrapped card is ready to share
        val sentMonth = Injekt.get<PreferenceStore>()
            .getString(Preference.appStateKey("eggiku_stats_wrap_sent_month"), "")
        val lastMonthStart = today.withDayOfMonth(1).minusMonths(1)
        if (EggikuReadingLog.weeklyRecap().get() && today.dayOfMonth <= 3 && sentMonth.get() != lastMonthStart.toString()) {
            val month = EggikuReadingLog.sum(log, lastMonthStart, today.withDayOfMonth(1).minusDays(1))
            if (month.chapters > 0) {
                val monthName = lastMonthStart.month.getDisplayName(TextStyle.FULL, Locale.getDefault())
                applicationContext.notify(ID_MONTHLY_WRAP, Notifications.CHANNEL_COMMON) {
                    setSmallIcon(R.drawable.ic_komikku)
                    setColor(EggikuNotify.color(applicationContext))
                    setContentTitle(applicationContext.stringResource(KMR.strings.stats_monthly_wrap_title, monthName))
                    setContentText(
                        applicationContext.stringResource(KMR.strings.stats_monthly_wrap_text, month.chapters, month.seconds / 3600),
                    )
                    setContentIntent(
                        EggikuOpen.pendingIntent(applicationContext, ID_MONTHLY_WRAP, EggikuOpen.LAST_MONTH_WRAP),
                    )
                    setAutoCancel(true)
                }
            }
            sentMonth.set(lastMonthStart.toString())
        }
        return Result.success()
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        applicationContext,
        ID_WEEKLY_RECAP,
        Intent(applicationContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        private const val TAG = "EggikuStats"
        private const val ID_REMINDER = -1901
        private const val ID_WEEKLY_RECAP = -1902
        private const val ID_UPDATE = -1903
        private const val ID_MONTHLY_WRAP = -1913

        private fun lastRun() = Injekt.get<PreferenceStore>().getLong(Preference.appStateKey("eggiku_stats_last_run"), 0L)

        /**
         * Runs every day around 8 PM. Each run counts from when the last one really happened, so one late night used to
         * push every evening after it later. Opening the app sets the next one back to 8.
         */
        fun setup(context: Context) {
            val now = LocalDateTime.now()
            val tonight = now.withHour(20).withMinute(0).withSecond(0)
            val next = when {
                tonight.isAfter(now) -> tonight
                // Past 8 and it hasn't run yet: soon, not tomorrow
                lastRun().get() != now.toLocalDate().toEpochDay() -> now.plusMinutes(10)
                else -> tonight.plusDays(1)
            }
            val request = PeriodicWorkRequestBuilder<EggikuStatsWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES)
                .setNextScheduleTimeOverride(next.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
                .addTag(TAG)
                .build()
            context.workManager.enqueueUniquePeriodicWork(TAG, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
// KMK <--
