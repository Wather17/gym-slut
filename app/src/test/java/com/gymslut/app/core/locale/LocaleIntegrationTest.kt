package com.gymslut.app.core.locale

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ApplicationProvider
import com.gymslut.app.R
import com.gymslut.app.core.notification.ReminderConfig
import com.gymslut.app.core.notification.ReminderManager
import com.gymslut.app.core.notification.ReminderNotifier
import com.gymslut.app.core.notification.ReminderRecurrence
import com.gymslut.app.core.notification.RestTimerOngoingNotificationBuilder
import com.gymslut.app.core.notification.WorkoutNotificationRenderState
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.SessionSetEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 32, 35], qualifiers = "en-rUS")
class LocaleIntegrationTest {

    @After
    fun tearDown() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val base = ApplicationProvider.getApplicationContext<Context>()
            base.getSystemService(LocaleManager::class.java)?.applicationLocales = LocaleList.getEmptyLocaleList()
        }
    }

    private fun setAppLanguage(base: Context, tag: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            base.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (tag.isBlank()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            AppCompatDelegate.setApplicationLocales(
                if (tag.isBlank()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag)
            )
        }
    }

    @Test
    fun localizedContext_resolvesEnglishResourcesAcrossApiLevels() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        setAppLanguage(base, "en")

        val localized = AppLocaleHelper.localizedContext(base)
        assertEquals("Language", localized.getString(R.string.settings_language_title))
        assertEquals("Follow Android language", localized.getString(R.string.settings_language_system))
        assertEquals("Rest complete!", localized.getString(R.string.rest_finished_title))
        assertEquals("1/4 sets", localized.resources.getQuantityString(R.plurals.workout_notif_sets_progress, 4, 1, 4))
        assertEquals("1/1 set", localized.resources.getQuantityString(R.plurals.workout_notif_sets_progress, 1, 1, 1))
    }

    @Test
    fun localizedContext_resolvesPortugueseResourcesWhenOverridden() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        setAppLanguage(base, "pt-BR")

        val localized = AppLocaleHelper.localizedContext(base)
        assertEquals("Idioma", localized.getString(R.string.settings_language_title))
        assertEquals("Seguir idioma do Android", localized.getString(R.string.settings_language_system))
        assertEquals("Descanso concluído!", localized.getString(R.string.rest_finished_title))
    }

    @Test
    fun workoutNotification_translatesDefaultExerciseAndUsesEnglishActions() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        setAppLanguage(base, "en")

        val set = SessionSetEntity(
            id = 1L,
            sessionId = 10L,
            exerciseId = 1L,
            exerciseOrderIndex = 0,
            exerciseNameSnapshot = "Agachamento Livre",
            equipmentNameSnapshot = "Barra Reta",
            setNumber = 2,
            weightKg = 100.0,
            reps = 8,
            completed = false,
            trackingTypeSnapshot = ExerciseTrackingType.WEIGHT_REPS
        )
        val notification = RestTimerOngoingNotificationBuilder.build(
            context = base,
            state = WorkoutNotificationRenderState.PendingSet(
                sessionId = 10L,
                workoutName = "Lower A",
                set = set,
                exerciseSetCount = 4,
                metricsSummary = "100 kg × 8",
                completedSetsCount = 1,
                totalSetsCount = 4,
                pendingExerciseOrderIndexes = listOf(0, 1),
                lastInputError = null
            )
        )
        val title = notification.extras.getCharSequence(android.app.Notification.EXTRA_TITLE).toString()
        assertTrue("Expected localized title, got: $title", title.contains("Squat (Barbell Back Squat)"))
        assertTrue("Expected 'Set 2/4', got: $title", title.contains("Set 2/4"))
        assertEquals("Done", notification.actions[0].title.toString())
        assertEquals("Edit", notification.actions[1].title.toString())
        assertEquals("Next ex.", notification.actions[2].title.toString())
    }

    @Test
    fun reminderNotifier_translatesDefaultRemindersButPreservesCustomText() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        setAppLanguage(base, "en")
        val lContext = AppLocaleHelper.localizedContext(base)

        val defaultReminder = ReminderManager.defaultAcademyReminder(
            anchorDate = LocalDate.of(2026, 1, 1),
            localTime = LocalTime.of(20, 0),
            enabled = true
        )
        val (title, message) = ReminderNotifier.resolveLocalizedReminderText(lContext, defaultReminder)
        assertEquals("Time to review in Gym Academy", title)
        assertEquals("You have cards due for study today.", message)

        val customReminder = ReminderConfig(
            id = "body_weight",
            title = "Meu lembrete personalizado",
            message = "Texto próprio",
            domainKey = "body_weight",
            route = "body_weight/WEIGHT",
            recurrence = ReminderRecurrence.DAILY,
            anchorDate = LocalDate.of(2026, 1, 1),
            localTime = LocalTime.of(8, 0),
            enabled = true
        )
        val (customTitle, customMsg) = ReminderNotifier.resolveLocalizedReminderText(lContext, customReminder)
        assertEquals("Meu lembrete personalizado", customTitle)
        assertEquals("Texto próprio", customMsg)
    }
}
