package hr.foi.squadsync.ui.teams

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.teams.CreateTeamRequest
import hr.foi.squadsync.domain.teams.validate
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadCard
import hr.foi.squadsync.ui.components.SquadFormScreen
import hr.foi.squadsync.ui.components.SquadOutlinedButton
import hr.foi.squadsync.ui.components.SquadTextField
import hr.foi.squadsync.ui.theme.SquadSyncTheme

@Composable
fun CreateTeamScreen(
    onBack: () -> Unit,
    onCreate: (CreateTeamRequest) -> Unit,
    isSaving: Boolean = false,
    saveError: String? = null,
    saveSuccess: String? = null
) {
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var showNameError by rememberSaveable {
        mutableStateOf(false)
    }

    SquadFormScreen(
        title = stringResource(R.string.create_team_title),
        description = stringResource(R.string.create_team_description),
        onBack = onBack,
        backEnabled = !isSaving
    ) {
        SquadCard(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = "Podaci o momčadi",
                    style = MaterialTheme.typography.titleLarge
                )

                Text(
                    text = "Unesi osnovne podatke za novu momčad.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                SquadTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        showNameError = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Naziv momčadi *") },
                    placeholder = {
                        Text("Npr. Seniori")
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    isError = showNameError,
                    supportingText = if (showNameError) {
                        { Text("Naziv momčadi je obvezan.") }
                    } else null)

                SquadTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Opis (nije obvezno)") },
                    placeholder = {
                        Text("Kratki opis momčadi...")
                    },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !isSaving)

                Text(
                    text = "* Obvezno polje",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                saveError?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                saveSuccess?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                SquadButton(
                    onClick = {
                        if (name.isBlank()) {
                            showNameError = true
                        } else {
                            onCreate(
                                CreateTeamRequest(
                                    name = name,
                                    description = description
                                ).validate()
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth(),
                    enabled = !isSaving && saveSuccess == null) {
                    if (isSaving) {
                        CircularProgressIndicator(color = LocalContentColor.current,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Kreiraj momčad")
                    }
                }

                SquadOutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isSaving) {
                    Text("Natrag")
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 850)
@Composable
private fun CreateTeamPreview() {
    SquadSyncTheme(darkTheme = false) {
        CreateTeamScreen(
            onBack = {},
            onCreate = {}
        )
    }
}
