package hr.foi.squadsync.trainings

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import hr.foi.squadsync.SquadSyncApplication
import hr.foi.squadsync.schedule.core.ScheduleViewLoader
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScheduleViewDiscoveryTest {
    @Test
    fun packagedModulesAreDiscoveredWithTheirNames() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext

        val views = ScheduleViewLoader.load()

        assertEquals(listOf("calendar", "list", "weekly"), views.map { it.id })
        assertEquals(
            mapOf("calendar" to "Kalendar", "list" to "Popis", "weekly" to "Tjedni"),
            views.associate { it.id to context.getString(it.nameRes) }
        )
    }

    @Test
    fun applicationKeepsAllDiscoveredViewsAvailable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val application = context.applicationContext as SquadSyncApplication

        val container = application.container

        assertEquals(listOf("calendar", "list", "weekly"), container.scheduleViews.map { it.id })
    }
}
