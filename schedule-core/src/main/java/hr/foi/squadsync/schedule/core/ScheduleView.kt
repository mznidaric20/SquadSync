package hr.foi.squadsync.schedule.core

import androidx.compose.runtime.Composable

// Zajednicko sucelje za sve prikaze rasporeda - aplikacija koristi samo ovo sucelje i ne smije znati koji je prikaz konkretno odabran!
interface ScheduleView {
    // id: jedinstvena oznaka prikaza
    // nameRes: broj teksta iz strings.xml (npr. R.string.schedule_list) s nazivom prikaza za odabir
    // Content: crta termine i javlja odabrani trening; prazan popis prikaz rjesava sam
    val id: String
    val nameRes: Int

    @Composable
    fun Content(
        trainings: List<ScheduleTraining>,
        onTrainingSelected: (ScheduleTraining) -> Unit
    )
}
