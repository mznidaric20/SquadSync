package hr.foi.squadsync.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import hr.foi.squadsync.R
import hr.foi.squadsync.domain.access.AccessAction
import hr.foi.squadsync.domain.access.RoleAccessPolicy
import hr.foi.squadsync.domain.auth.AuthError
import hr.foi.squadsync.domain.auth.UserProfile
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.ui.components.SquadBrand
import hr.foi.squadsync.ui.components.SquadButton
import hr.foi.squadsync.ui.components.SquadCard
import hr.foi.squadsync.ui.components.SquadFormScreen
import hr.foi.squadsync.ui.components.SquadOutlinedButton
import hr.foi.squadsync.ui.components.SquadTextButton
import hr.foi.squadsync.ui.consent.ConsentSection
import hr.foi.squadsync.ui.consent.ConsentUiState
import hr.foi.squadsync.ui.teams.JoinTeamSection
import hr.foi.squadsync.ui.teams.JoinTeamUiState
import hr.foi.squadsync.ui.theme.SquadCyan
import hr.foi.squadsync.ui.theme.SquadNavy
import hr.foi.squadsync.ui.theme.SquadSyncTheme

@Composable
fun SessionScreen(
    user: UserProfile,
    state: SessionUiState,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
    joinTeamState: JoinTeamUiState,
    onAccessCodeChange: (String) -> Unit,
    onJoinTeam: () -> Unit,
    consentState: ConsentUiState,
    onGiveConsent: () -> Unit,
    onWithdrawConsent: () -> Unit,
    onRetryConsent: () -> Unit,
    onCreateTeamClick: () -> Unit = {},
    onMyTeamsClick: () -> Unit = {}
) {
    SquadFormScreen(
        title = stringResource(R.string.hello_user, user.firstName),
        description = stringResource(R.string.profile_description),
        titleTag = "session_greeting"
    ) {
        SquadCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        Modifier.size(60.dp)
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            user.firstName.take(1) + user.lastName.take(1),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            user.fullName,
                            style = MaterialTheme.typography.titleLarge
                        )

                        Text(
                            stringResource(
                                if (user.role == UserRole.ATHLETE)
                                    R.string.role_athlete
                                else
                                    R.string.role_coach
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        stringResource(R.string.email_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        user.email,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.testTag("session_email")
                    )
                }

                // Tko se smije pridruziti momcadi odlucuje RoleAccessPolicy (samo sportas).
                if (RoleAccessPolicy.canAccess(user.role, AccessAction.JOIN_TEAM)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    JoinTeamSection(joinTeamState, onAccessCodeChange, onJoinTeam)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                // Privolu daje samo sportas (RoleAccessPolicy).
                if (RoleAccessPolicy.canAccess(user.role, AccessAction.GIVE_CONSENT)) {
                    ConsentSection(consentState, onGiveConsent, onWithdrawConsent, onRetryConsent)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AuthIcon(
                        R.drawable.ic_shield,
                        tint = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        stringResource(R.string.session_saved),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                state.error?.let {
                    AuthErrorMessage(it)
                }

                if (user.role == UserRole.COACH) {
                    SquadButton(
                        onClick = onMyTeamsClick,
                        modifier = Modifier.fillMaxWidth()
                            .testTag("open_teams"),
                        enabled = !state.isBusy) {
                        AuthIcon(R.drawable.ic_team)

                        Spacer(Modifier.width(10.dp))

                        Text(
                            stringResource(R.string.open_teams),
                            modifier = Modifier.weight(1f)
                        )

                        AuthIcon(R.drawable.ic_arrow)
                    }
                }

                SquadOutlinedButton(
                    onClick = onRefresh,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isBusy) {
                    if (state.isBusy) {
                        CircularProgressIndicator(
                            Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(stringResource(R.string.refresh_profile))
                    }
                }

                SquadTextButton(
                    onClick = onSignOut,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth()
                        .testTag("sign_out")
                ) {
                    Text(
                        stringResource(R.string.sign_out),
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    stringResource(R.string.profile_local_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun SessionLoadingScreen() {
    Column(
        Modifier.fillMaxSize()
            .background(SquadNavy)
            .safeDrawingPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SquadBrand()

        Spacer(Modifier.height(36.dp))

        CircularProgressIndicator(
            color = SquadCyan,
            modifier = Modifier.size(28.dp),
            strokeWidth = 2.dp
        )

        Spacer(Modifier.height(16.dp))

        Text(
            stringResource(R.string.restoring_session),
            color = Color(0xFFBECEE6),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
internal fun SessionRecoveryScreen(
    error: AuthError,
    state: SessionUiState,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    SquadFormScreen(
        title = stringResource(R.string.restore_failed_title),
        onBack = onSignOut,
        backEnabled = !state.isBusy
    ) {
        SquadCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                AuthErrorMessage(state.error ?: error)

                SquadButton(
                    onClick = onRetry,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.retry))
                }

                SquadTextButton(
                    onClick = onSignOut,
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.back_to_login))
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 840)
@Composable
private fun SessionPreview() {
    SquadSyncTheme(darkTheme = false) {
        SessionScreen(
            UserProfile(
                "1",
                "Luka",
                "Horvat",
                "luka@primjer.com",
                UserRole.ATHLETE
            ),
            SessionUiState(),
            {},
            {},
            JoinTeamUiState(),
            {},
            {},
            ConsentUiState(),
            {},
            {},
            {}
        )
    }
}
