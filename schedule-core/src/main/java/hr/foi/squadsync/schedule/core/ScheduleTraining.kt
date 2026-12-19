package hr.foi.squadsync.schedule.core

import java.time.Instant

// Zajednicki ulazni podaci za sve prikaze rasporeda - modul ima svoj moel jer ne smije ovisiti o klasi Trening iz aplikacije!
data class ScheduleTraining(
    val id: String,
    val startsAt: Instant
)
