package hr.foi.squadsync.schedule.calendar

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import hr.foi.squadsync.schedule.core.ScheduleTraining
import hr.foi.squadsync.schedule.core.ScheduleView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
class CalendarScheduleViewTest {
    @get:Rule val compose = createComposeRule()
    private val view: ScheduleView = CalendarScheduleView()
    private val originalTimeZone = TimeZone.getDefault()
    private lateinit var today: LocalDate

    @Before
    fun setTimeZone() {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Zagreb"))
        today = LocalDate.now()
    }

    @After
    fun restoreTimeZone() {
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun todayShowsOnlyItsTrainingsSortedByTime() {
        val morning = training("morning", today, 8)
        val evening = training("evening", today, 19)
        val otherDay = training("other", today.plusDays(1), 10)
        showCalendar(listOf(evening, otherDay, morning))

        assertSelectedDate(today)
        compose.onNodeWithTag("scheduled_other").assertDoesNotExist()
        compose.onNodeWithTag("schedule_calendar_empty_day").assertDoesNotExist()
        compose.onNodeWithTag("scheduled_morning").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("08:00").assertExists()
        compose.onNodeWithTag("scheduled_evening").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("19:00").assertExists()
        val morningTop = compose.onNodeWithTag("scheduled_morning").fetchSemanticsNode().positionInRoot.y
        val eveningTop = compose.onNodeWithTag("scheduled_evening").fetchSemanticsNode().positionInRoot.y
        assertTrue(morningTop < eveningTop)
    }

    @Test
    fun choosingAnotherDayUpdatesTrainingsAndCanReturnFromEmptyDay() {
        val otherDate = today.withDayOfMonth(if (today.dayOfMonth == 1) 2 else 1)
        val emptyDate = today.withDayOfMonth(if (today.dayOfMonth <= 2) 3 else 2)
        showCalendar(listOf(training("today", today, 8), training("other", otherDate, 9)))

        selectDay(otherDate)
        assertSelectedDate(otherDate)
        compose.onNodeWithTag("scheduled_other").assertExists()
        compose.onNodeWithTag("scheduled_today").assertDoesNotExist()

        selectDay(emptyDate)
        compose.onNodeWithTag("schedule_calendar_empty_day")
            .assertTextEquals("Nema zakazanih treninga za odabrani dan.")
        compose.onNodeWithTag("scheduled_other").assertDoesNotExist()

        selectDay(today)
        compose.onNodeWithTag("scheduled_today").assertExists()
        compose.onNodeWithTag("schedule_calendar_empty_day").assertDoesNotExist()
    }

    @Test
    fun emptyInputKeepsCalendarAvailable() {
        showCalendar(emptyList())

        compose.onNodeWithTag("schedule_calendar_empty_day")
            .assertTextEquals("Nema zakazanih treninga za odabrani dan.")
        val otherDate = today.withDayOfMonth(if (today.dayOfMonth == 1) 2 else 1)
        selectDay(otherDate)
        assertSelectedDate(otherDate)
        compose.onNodeWithTag("schedule_calendar_empty_day").assertExists()
    }

    @Test
    fun clickingTrainingEmitsTheOriginalTrainingOnce() {
        val training = training("selected", today, 18)
        val selected = mutableListOf<ScheduleTraining>()
        showCalendar(listOf(training)) { selected.add(it) }
        compose.runOnIdle { assertTrue(selected.isEmpty()) }

        compose.onNodeWithTag("scheduled_selected").performScrollTo().performClick()

        compose.runOnIdle {
            assertEquals(1, selected.size)
            assertSame(training, selected.single())
        }
    }

    @Test
    fun trainingFromPreviousUtcDayBelongsToLocalDay() {
        // U Zagrebu je u 23:30 UTC vec sljedeci dan, i zimi i ljeti.
        val midnight = ScheduleTraining("midnight", today.minusDays(1).atTime(23, 30).toInstant(ZoneOffset.UTC))
        val tomorrow = ScheduleTraining("tomorrow", today.atTime(23, 30).toInstant(ZoneOffset.UTC))
        showCalendar(listOf(tomorrow, midnight))

        assertSelectedDate(today)
        compose.onNodeWithTag("scheduled_midnight").assertExists()
        compose.onNodeWithTag("scheduled_tomorrow").assertDoesNotExist()
    }

    @Test
    fun trainingFromNextUtcDayCanBelongToLocalDay() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
        today = LocalDate.now()
        val evening = ScheduleTraining("evening", today.plusDays(1).atTime(1, 0).toInstant(ZoneOffset.UTC))
        val yesterday = ScheduleTraining("yesterday", today.atTime(1, 0).toInstant(ZoneOffset.UTC))
        showCalendar(listOf(yesterday, evening))

        assertSelectedDate(today)
        compose.onNodeWithTag("scheduled_evening").assertExists()
        compose.onNodeWithTag("scheduled_yesterday").assertDoesNotExist()
    }

    @Test
    fun selectedDayAndMonthSurviveSavedStateRestore() {
        val nextMonth = today.withDayOfMonth(1).plusMonths(1)
        val trainings = listOf(training("today", today, 8), training("next", nextMonth, 9))
        val restoration = StateRestorationTester(compose)
        restoration.setContent { CalendarContent(trainings) }
        compose.onNodeWithContentDescription("Change to next month").performScrollTo().performClick()
        selectDay(nextMonth)
        assertSelectedDate(nextMonth)

        restoration.emulateSavedInstanceStateRestore()

        assertSelectedDate(nextMonth)
        dayNode(nextMonth).assertIsSelected()
        compose.onNodeWithTag("scheduled_next").assertExists()
        compose.onNodeWithTag("scheduled_today").assertDoesNotExist()
    }

    @Test
    fun changingInputKeepsSelectedDayAndUpdatesTrainings() {
        val otherDate = today.withDayOfMonth(if (today.dayOfMonth == 1) 2 else 1)
        val original = training("original", otherDate, 9)
        val replacement = training("replacement", otherDate, 10)
        var trainings by mutableStateOf(listOf(original))
        compose.setContent { CalendarContent(trainings) }
        selectDay(otherDate)
        compose.onNodeWithTag("scheduled_original").assertExists()

        compose.runOnIdle { trainings = listOf(replacement, training("today", today, 8)) }

        assertSelectedDate(otherDate)
        compose.onNodeWithTag("scheduled_replacement").assertExists()
        compose.onNodeWithTag("scheduled_original").assertDoesNotExist()
        compose.onNodeWithTag("scheduled_today").assertDoesNotExist()
    }

    private fun showCalendar(
        trainings: List<ScheduleTraining>,
        onTrainingSelected: (ScheduleTraining) -> Unit = {}
    ) {
        compose.setContent { CalendarContent(trainings, onTrainingSelected) }
    }

    @Composable
    private fun CalendarContent(
        trainings: List<ScheduleTraining>,
        onTrainingSelected: (ScheduleTraining) -> Unit = {}
    ) {
        // Fiksni jezik sluzi samo za pronalazak dana i strelica u testovima.
        val configuration = Configuration(LocalConfiguration.current).apply { setLocale(Locale.US) }
        val context = LocalContext.current.createConfigurationContext(configuration)
        CompositionLocalProvider(LocalConfiguration provides configuration, LocalContext provides context) {
            MaterialTheme {
                // I aplikacija ugraduje prikaz rasporeda u LazyColumn.
                LazyColumn(Modifier.fillMaxSize().padding(24.dp)) {
                    item { view.Content(trainings, onTrainingSelected) }
                }
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    private fun dayNode(day: LocalDate): SemanticsNodeInteraction {
        val millis = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val description = DatePickerDefaults.dateFormatter().formatDate(millis, Locale.US, true)!!
        return compose.onNode(hasText(description, substring = true) and hasClickAction())
    }

    private fun selectDay(day: LocalDate) {
        dayNode(day).performScrollTo().performClick()
    }

    private fun assertSelectedDate(day: LocalDate) {
        val format = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy.", Locale.forLanguageTag("hr"))
        compose.onNodeWithTag("schedule_calendar_selected_date").assertTextEquals(day.format(format))
    }

    private fun training(id: String, date: LocalDate, hour: Int) =
        ScheduleTraining(id, date.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant())
}
