package hr.foi.squadsync.schedule.core

import java.util.ServiceLoader

object ScheduleViewLoader {
    fun load(): List<ScheduleView> {
        // Svaki modul prijavljuje svoju klasu u META-INF/services datoteci.
        val views = ServiceLoader.load(ScheduleView::class.java, ScheduleView::class.java.classLoader)
            .toList()

        check(views.map { it.id }.distinct().size == views.size) {
            "Prikazi rasporeda moraju imati jedinstvene oznake."
        }
        return views.sortedBy { it.id }
    }
}
