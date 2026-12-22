package hr.foi.squadsync.ui.records

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.records.PersonalRecord
import hr.foi.squadsync.domain.records.PersonalRecordError
import hr.foi.squadsync.domain.records.PersonalRecordException
import hr.foi.squadsync.domain.records.PersonalRecordRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PersonalRecordsUiState(
    val isLoading: Boolean = false,
    val records: List<PersonalRecord> = emptyList(),
    val error: PersonalRecordError? = null
)

class PersonalRecordsViewModel(private val repository: PersonalRecordRepository?) : ViewModel() {
    private val _uiState = MutableStateFlow(PersonalRecordsUiState())
    val uiState = _uiState.asStateFlow()

    fun loadRecords() {
        if (_uiState.value.isLoading) return

        // Bez Supabasea nema rezultata ni rekorda.
        if (repository == null) {
            _uiState.value = PersonalRecordsUiState(error = PersonalRecordError.DATA_UNAVAILABLE)
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val records = repository.getPersonalRecords()
                _uiState.value = PersonalRecordsUiState(records = records)
            } catch (exception: PersonalRecordException) {
                _uiState.value = PersonalRecordsUiState(error = exception.error)
            }
        }
    }
}
