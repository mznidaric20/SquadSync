package hr.foi.squadsync.ui.consent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import hr.foi.squadsync.domain.consent.Consent
import hr.foi.squadsync.domain.consent.ConsentError
import hr.foi.squadsync.domain.consent.ConsentException
import hr.foi.squadsync.domain.consent.ConsentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConsentUiState(
    val isLoading: Boolean = false,
    val consent: Consent? = null,
    val error: ConsentError? = null
)

class ConsentViewModel(private val repository: ConsentRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(ConsentUiState())
    val uiState = _uiState.asStateFlow()

    // Poziva se kad se ekran otvori. Stanje se prvo brise da se ne vidi privola prethodnog korisnika.
    fun loadConsent() {
        // Npr. kod okretanja ekrana tijekom povlacenja: staro ucitavanje ne smije prepisati spremljenu privolu.
        if (_uiState.value.isLoading) return

        _uiState.value = ConsentUiState(isLoading = true)
        viewModelScope.launch {
            try {
                val consent = repository.getLatestConsent()
                _uiState.update { it.copy(isLoading = false, consent = consent) }
            } catch (exception: ConsentException) {
                _uiState.update { it.copy(isLoading = false, error = exception.error) }
            }
        }
    }

    fun giveConsent() {
        saveConsent(isGiven = true)
    }

    fun withdrawConsent() {
        saveConsent(isGiven = false)
    }

    private fun saveConsent(isGiven: Boolean) {
        // Dvostruki klik ne smije spremiti dva reda u bazu.
        if (_uiState.value.isLoading) return

        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            try {
                val consent = if (isGiven) {
                    repository.giveConsent()
                } else {
                    repository.withdrawConsent()
                }
                _uiState.update { it.copy(isLoading = false, consent = consent) }
            } catch (exception: ConsentException) {
                _uiState.update { it.copy(isLoading = false, error = exception.error) }
            }
        }
    }
}
