package hr.foi.squadsync.ui.teams

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.teams.Team
import hr.foi.squadsync.domain.teams.TeamRepository
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadCard
import hr.foi.squadsync.ui.components.SquadFormScreen
import hr.foi.squadsync.ui.components.SquadOutlinedButton
import kotlinx.coroutines.CancellationException

@Composable
fun MyCreatedTeamsScreen(
    repository: TeamRepository,
    onShowMembers: (String) -> Unit,
    onBack: () -> Unit,
    onCreateTraining: (Team) -> Unit = {},
    onShowSchedule: (Team) -> Unit = {},
    selectForSchedule: Boolean = false
) {
    var teams by remember {
        mutableStateOf<List<Team>>(emptyList())
    }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(repository, refreshKey) {
        isLoading = true
        error = null

        try {
            teams = repository.getMyTeams()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Nije moguće dohvatiti momčadi."
        } finally {
            isLoading = false
        }
    }

    SquadFormScreen(
        title = if (selectForSchedule) stringResource(R.string.training_select_team) else stringResource(R.string.my_teams_title),
        description = if (selectForSchedule) stringResource(R.string.training_select_team_info) else stringResource(R.string.my_teams_description),
        onBack = onBack,
        modifier = Modifier.testTag(if (selectForSchedule) "schedule_team_selection" else "my_teams")
    ) {
        when {
            isLoading -> {
                CircularProgressIndicator()
            }

            error != null -> {
                Text(
                    text = error!!,
                    color = MaterialTheme.colorScheme.error
                )
            }

            teams.isEmpty() -> {
                Text("Još nemaš kreiranih momčadi.", modifier = Modifier.testTag("no_teams"))
            }

            else -> {
                teams.forEach { team ->
                    SquadCard(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement =
                                Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = team.name,
                                style = MaterialTheme.typography.titleLarge
                            )

                            team.description?.let {
                                Text(it)
                            }

                            team.accessCode?.let { accessCode ->
                                Text(
                                    text = "Pristupni kod: $accessCode",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            if (!selectForSchedule) {
                                SquadOutlinedButton(
                                    onClick = { onShowMembers(team.id) },
                                    modifier = Modifier.fillMaxWidth()
                                        .testTag("show_members_${team.id}")
                                ) {
                                    Text(stringResource(R.string.teams_show_members))
                                }

                                SquadOutlinedButton(
                                    onClick = { onCreateTraining(team) },
                                    modifier = Modifier.fillMaxWidth()
                                        .testTag("create_training_${team.id}")
                                ) {
                                    Text(stringResource(R.string.training_create_title))
                                }
                            }

                            SquadOutlinedButton(
                                onClick = { onShowSchedule(team) },
                                modifier = Modifier.fillMaxWidth()
                                    .testTag("show_schedule_${team.id}")
                            ) {
                                Text(stringResource(R.string.training_schedule_title))
                            }
                        }
                    }
                }
            }
        }

        SquadButton(
            onClick = { refreshKey++ },
            enabled = !isLoading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Osvježi")
        }

        SquadOutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Natrag")
        }
    }
}
