package hr.foi.squadsync.ui.records

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.records.PersonalRecord
import hr.foi.squadsync.domain.records.PersonalRecordError
import hr.foi.squadsync.domain.records.PersonalRecordType
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun PersonalRecordsScreen(
    state: PersonalRecordsUiState,
    onReload: () -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                stringResource(R.string.personal_records_title),
                style = MaterialTheme.typography.headlineLarge
            )
            Text(
                stringResource(R.string.personal_records_description),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        when {
            state.isLoading -> item { CircularProgressIndicator() }
            state.error != null -> item {
                val message = if (state.error == PersonalRecordError.SESSION_REQUIRED) {
                    R.string.assigned_training_session_required
                } else {
                    R.string.personal_records_unavailable
                }
                Text(stringResource(message), color = MaterialTheme.colorScheme.error)
            }
            state.records.isEmpty() -> item {
                Text(
                    stringResource(R.string.personal_records_empty),
                    modifier = Modifier.testTag("personal_records_empty")
                )
            }
            else -> items(state.records) { record ->
                PersonalRecordCard(record)
            }
        }

        item {
            Button(onClick = onReload, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.assigned_training_reload))
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.assigned_training_back))
            }
        }
    }
}

@Composable
private fun PersonalRecordCard(record: PersonalRecord) {
    val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy.")
    // Rekord tereta prikazuje kilazu, a rekord ponavljanja broj ponavljanja.
    val value = if (record.type == PersonalRecordType.WEIGHT) {
        stringResource(R.string.personal_records_weight, record.values.weightKg.toString().replace('.', ','))
    } else {
        stringResource(R.string.personal_records_repetitions, record.values.repetitions ?: 0)
    }

    Card(modifier = Modifier.fillMaxWidth().testTag("personal_record")) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(record.exerciseName, style = MaterialTheme.typography.titleLarge)
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            Text(record.achievedAt.atZone(ZoneId.systemDefault()).format(dateFormat))
        }
    }
}
