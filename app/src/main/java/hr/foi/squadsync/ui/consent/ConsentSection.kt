package hr.foi.squadsync.ui.consent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.consent.Consent
import hr.foi.squadsync.domain.consent.ConsentError
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadOutlinedButton
import hr.foi.squadsync.ui.theme.SquadSyncTheme
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ConsentSection(
    state: ConsentUiState,
    onGiveConsentClick: () -> Unit,
    onWithdrawConsentClick: () -> Unit,
    onRetryClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.consent_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.consent_text), style = MaterialTheme.typography.bodyMedium)

        if (state.error != null) {
            Text(stringResource(consentErrorMessage(state.error)), color = MaterialTheme.colorScheme.error)
        }

        val consent = state.consent
        if (consent == null && state.error != null) {
            // Ucitavanje nije uspjelo pa ne znamo je li privola dana. Nudimo samo ponovni pokusaj.
            SquadButton(onClick = onRetryClick, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.consent_retry_button))
            }
        } else if (consent != null && consent.isGiven) {
            Text(
                stringResource(R.string.consent_given, formatConsentTime(consent.time)),
                color = MaterialTheme.colorScheme.primary
            )
            // Obrubljeni gumb da se povlacenje ne klikne slucajno
            SquadOutlinedButton(onClick = onWithdrawConsentClick, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) {
                if (state.isLoading) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.consent_withdraw_button))
                }
            }
        } else {
            // Povucena privola: prikazujemo kada je povucena, a sportas je moze ponovno dati.
            if (consent != null) {
                Text(
                    stringResource(R.string.consent_withdrawn, formatConsentTime(consent.time)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SquadButton(onClick = onGiveConsentClick, enabled = !state.isLoading, modifier = Modifier.fillMaxWidth()) {
                if (state.isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.consent_button))
                }
            }
        }
    }
}

private fun consentErrorMessage(error: ConsentError): Int {
    return when (error) {
        ConsentError.SESSION_REQUIRED -> R.string.consent_session_required
        ConsentError.SERVICE_UNAVAILABLE -> R.string.consent_unavailable
    }
}

// Baza vraca vrijeme u UTC-u (npr. 2026-12-06T10:00:00+00:00), a prikazujemo ga u lokalnom vremenu.
private fun formatConsentTime(time: String): String {
    return try {
        val localTime = OffsetDateTime.parse(time).atZoneSameInstant(ZoneId.systemDefault())
        localTime.format(DateTimeFormatter.ofPattern("dd.MM.yyyy. 'u' HH:mm"))
    } catch (exception: Exception) {
        // Ako format nije ocekivan, bolje je pokazati vrijeme kakvo jest nego srusiti ekran.
        time
    }
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun ConsentSectionPreview() {
    SquadSyncTheme(darkTheme = false) {
        Column(Modifier.padding(24.dp)) {
            ConsentSection(ConsentUiState(), {}, {}, {})
        }
    }
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun ConsentSectionLoadFailedPreview() {
    SquadSyncTheme(darkTheme = false) {
        Column(Modifier.padding(24.dp)) {
            ConsentSection(ConsentUiState(error = ConsentError.SERVICE_UNAVAILABLE), {}, {}, {})
        }
    }
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun ConsentSectionGivenPreview() {
    SquadSyncTheme(darkTheme = false) {
        Column(Modifier.padding(24.dp)) {
            ConsentSection(ConsentUiState(consent = Consent(isGiven = true, time = "2026-12-06T10:00:00+00:00")), {}, {}, {})
        }
    }
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun ConsentSectionWithdrawnPreview() {
    SquadSyncTheme(darkTheme = false) {
        Column(Modifier.padding(24.dp)) {
            ConsentSection(ConsentUiState(consent = Consent(isGiven = false, time = "2026-12-06T12:00:00+00:00")), {}, {}, {})
        }
    }
}
