package hr.foi.squadsync.ui.consent

import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import hr.foi.squadsync.domain.consent.ConsentRepository

fun consentViewModelFactory(repository: ConsentRepository) = viewModelFactory {
    initializer { ConsentViewModel(repository) }
}
