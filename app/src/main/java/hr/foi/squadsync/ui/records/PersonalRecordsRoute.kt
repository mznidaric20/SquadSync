package hr.foi.squadsync.ui.records

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import hr.foi.squadsync.domain.records.PersonalRecordRepository

@Composable
fun PersonalRecordsRoute(
    athleteId: String,
    repository: PersonalRecordRepository?,
    onBack: () -> Unit
) {
    // Kljuc sa sportasem, da drugi sportas na istom mobitelu ne vidi tude rekorde
    val viewModel = viewModel<PersonalRecordsViewModel>(key = "personal_records_$athleteId") {
        PersonalRecordsViewModel(repository)
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Rekordi se ucitavaju svaki put kad se ekran otvori, jer su se mogli promijeniti nakon spremanja rezultata.
    LaunchedEffect(Unit) {
        viewModel.loadRecords()
    }
    BackHandler(onBack = onBack)

    PersonalRecordsScreen(
        state = state,
        onReload = viewModel::loadRecords,
        onBack = onBack
    )
}
