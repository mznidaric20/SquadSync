package hr.foi.squadsync.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import hr.foi.squadsync.domain.access.AccessAction
import hr.foi.squadsync.domain.access.RoleAccessPolicy
import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.auth.SessionState
import hr.foi.squadsync.domain.auth.UserProfile
import hr.foi.squadsync.domain.auth.UserRole
import hr.foi.squadsync.domain.consent.ConsentRepository
import hr.foi.squadsync.domain.teams.TeamJoinRepository
import hr.foi.squadsync.domain.teams.TeamRepository
import hr.foi.squadsync.domain.teams.CreateTeamRepository
import hr.foi.squadsync.domain.teams.CreateTeamError
import hr.foi.squadsync.domain.teams.CreateTeamException
import hr.foi.squadsync.domain.trainings.TrainingRepository
import hr.foi.squadsync.domain.plans.PlanExerciseRepository
import hr.foi.squadsync.domain.plans.TrainingPlanRepository
import hr.foi.squadsync.data.remote.SupabaseTeamListRepository
import hr.foi.squadsync.ui.consent.ConsentUiState
import hr.foi.squadsync.ui.consent.ConsentViewModel
import hr.foi.squadsync.ui.consent.consentViewModelFactory
import hr.foi.squadsync.ui.teams.CreateTeamScreen
import hr.foi.squadsync.ui.teams.JoinTeamUiState
import hr.foi.squadsync.ui.teams.JoinTeamViewModel
import hr.foi.squadsync.ui.teams.MyCreatedTeamsScreen
import hr.foi.squadsync.ui.teams.TeamsRoute
import hr.foi.squadsync.ui.teams.teamViewModelFactory
import hr.foi.squadsync.ui.access.RoleAwareScreen
import hr.foi.squadsync.ui.trainings.CreateTrainingRoute
import hr.foi.squadsync.ui.trainings.TrainingScheduleRoute
import hr.foi.squadsync.ui.plans.CreateTrainingPlanRoute
import hr.foi.squadsync.ui.plans.TrainingPlansRoute
import kotlinx.coroutines.launch
import hr.foi.squadsync.domain.trainings.TrainingAssignmentRepository
import hr.foi.squadsync.ui.trainings.AssignTrainingRoute
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import hr.foi.squadsync.domain.exercises.ExerciseRepository
import hr.foi.squadsync.ui.exercises.ExerciseScreen
import hr.foi.squadsync.ui.exercises.ExerciseViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import hr.foi.squadsync.domain.trainings.AssignedTrainingRepository
import hr.foi.squadsync.domain.trainings.TrainingHistoryRepository
import hr.foi.squadsync.ui.trainings.TrainingHistoryRoute
import hr.foi.squadsync.ui.records.PersonalRecordsRoute
import hr.foi.squadsync.domain.trainings.TrainingResultRepository
import hr.foi.squadsync.domain.records.PersonalRecordRepository
import hr.foi.squadsync.ui.trainings.AssignedTrainingRoute
import hr.foi.squadsync.schedule.core.ScheduleView
import hr.foi.squadsync.ui.attendance.AttendanceRoute
import hr.foi.squadsync.domain.attendance.AttendanceRepository

private enum class AuthDestination {
    LOGIN,
    REGISTRATION
}

private enum class TeamDestination {
    HOME,
    CREATE_TEAM,
    MY_TEAMS,
    MEMBERS,
    CREATE_TRAINING,
    TRAINING_SCHEDULE,
    TRAINING_ATTENDANCE,
    SELECT_SCHEDULE_TEAM,
    CREATE_TRAINING_PLAN,
    TRAINING_PLANS,
    ASSIGN_TRAINING,
    EXERCISES,
    ASSIGNED_TRAININGS,
    TRAINING_HISTORY,
    PERSONAL_RECORDS
}

@Composable
fun SquadSyncApp(
    repository: AuthRepository,
    teamJoinRepository: TeamJoinRepository,
    consentRepository: ConsentRepository,
    scheduleViews: List<ScheduleView>,
    createTeamRepository: CreateTeamRepository? = null,
    teamListRepository: SupabaseTeamListRepository? = null,
    teamRepository: TeamRepository? = null,
    trainingRepository: TrainingRepository? = null,
    planExerciseRepository: PlanExerciseRepository? = null,
    trainingPlanRepository: TrainingPlanRepository? = null,
    trainingAssignmentRepository: TrainingAssignmentRepository? = null,
    exerciseRepository: ExerciseRepository? = null,
    assignedTrainingRepository: AssignedTrainingRepository? = null,
    trainingResultRepository: TrainingResultRepository? = null,
    personalRecordRepository: PersonalRecordRepository? = null,
    attendanceRepository: AttendanceRepository? = null,
    trainingHistoryRepository: TrainingHistoryRepository? = null
) {
    val factory = remember(repository) {
        authViewModelFactory(repository)
    }

    val teamFactory = remember(teamJoinRepository) {
        teamViewModelFactory(teamJoinRepository)
    }

    val consentFactory = remember(consentRepository) {
        consentViewModelFactory(consentRepository)
    }

    val sessionViewModel: SessionViewModel =
        viewModel(factory = factory)

    val loginViewModel: LoginViewModel =
        viewModel(factory = factory)

    val registrationViewModel: RegistrationViewModel =
        viewModel(factory = factory)

    val joinTeamViewModel: JoinTeamViewModel =
        viewModel(factory = teamFactory)

    val consentViewModel: ConsentViewModel =
        viewModel(factory = consentFactory)

    val session by sessionViewModel.sessionState
        .collectAsStateWithLifecycle()

    val sessionUi by sessionViewModel.uiState
        .collectAsStateWithLifecycle()

    val login by loginViewModel.uiState
        .collectAsStateWithLifecycle()

    val registration by registrationViewModel.uiState
        .collectAsStateWithLifecycle()

    val joinTeam by joinTeamViewModel.uiState
        .collectAsStateWithLifecycle()

    val consent by consentViewModel.uiState
        .collectAsStateWithLifecycle()

    var destination by rememberSaveable {
        mutableStateOf(AuthDestination.LOGIN)
    }

    val authenticatedUserId =
        (session as? SessionState.Authenticated)?.session?.user?.id

    val authenticatedRole =
        (session as? SessionState.Authenticated)?.session?.user?.role

    LaunchedEffect(authenticatedUserId) {
        if (authenticatedUserId != null) {
            loginViewModel.clear()
            registrationViewModel.clear()
            // Novi korisnik ne smije vidjeti poruke prethodnog.
            joinTeamViewModel.clear()
            // Privolu ucitavamo samo za sportasa, trener je nema.
            if (authenticatedRole != null && RoleAccessPolicy.canAccess(authenticatedRole, AccessAction.GIVE_CONSENT)) {
                consentViewModel.loadConsent()
            }
            destination = AuthDestination.LOGIN
        }
    }

    BackHandler(
        enabled = session == SessionState.SignedOut &&
                destination == AuthDestination.REGISTRATION
    ) {
        if (!registration.isSubmitting) {
            registrationViewModel.clear()
            destination = AuthDestination.LOGIN
        }
    }

    when (val current = session) {

        SessionState.Loading -> SessionLoadingScreen()

        is SessionState.RestoreFailed -> SessionRecoveryScreen(
            current.error,
            sessionUi,
            sessionViewModel::retryRestore,
            sessionViewModel::signOut
        )

        is SessionState.Authenticated -> {
            val user = current.session.user

            key(user.id, user.role) {
                AuthenticatedContent(
                    user = user,
                    sessionUi = sessionUi,
                    onRefresh = sessionViewModel::refresh,
                    onSignOut = sessionViewModel::signOut,
                    joinTeamState = joinTeam,
                    onAccessCodeChange = joinTeamViewModel::onAccessCodeChange,
                    onJoinTeam = joinTeamViewModel::submit,
                    consentState = consent,
                    onGiveConsent = consentViewModel::giveConsent,
                    onWithdrawConsent = consentViewModel::withdrawConsent,
                    onRetryConsent = consentViewModel::loadConsent,
                    createTeamRepository = createTeamRepository,
                    teamRepository = teamListRepository ?: teamRepository,
                    trainingRepository = trainingRepository,
                    scheduleViews = scheduleViews,
                    planExerciseRepository = planExerciseRepository,
                    trainingPlanRepository = trainingPlanRepository,
                    trainingAssignmentRepository = trainingAssignmentRepository,
                    exerciseRepository = exerciseRepository,
                    assignedTrainingRepository = assignedTrainingRepository,
                    trainingHistoryRepository = trainingHistoryRepository,
                    trainingResultRepository = trainingResultRepository,
                    personalRecordRepository = personalRecordRepository,
                    attendanceRepository = attendanceRepository
                )
            }
        }

        SessionState.SignedOut -> when (destination) {

            AuthDestination.LOGIN -> LoginScreen(
                login,
                loginViewModel::onEmailChange,
                loginViewModel::onPasswordChange,
                loginViewModel::submit,
                onRegistrationClick = {
                    loginViewModel.clear()
                    destination = AuthDestination.REGISTRATION
                }
            )

            AuthDestination.REGISTRATION -> RegistrationScreen(
                registration,
                registrationViewModel::onFirstNameChange,
                registrationViewModel::onLastNameChange,
                registrationViewModel::onEmailChange,
                registrationViewModel::onPasswordChange,
                registrationViewModel::onConfirmPasswordChange,
                registrationViewModel::onRoleChange,
                registrationViewModel::submit,
                onLoginClick = {
                    registrationViewModel.clear()
                    destination = AuthDestination.LOGIN
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedContent(
    user: UserProfile,
    sessionUi: SessionUiState,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
    joinTeamState: JoinTeamUiState,
    onAccessCodeChange: (String) -> Unit,
    onJoinTeam: () -> Unit,
    consentState: ConsentUiState,
    onGiveConsent: () -> Unit,
    onWithdrawConsent: () -> Unit,
    onRetryConsent: () -> Unit,
    createTeamRepository: CreateTeamRepository?,
    teamRepository: TeamRepository?,
    trainingRepository: TrainingRepository?,
    scheduleViews: List<ScheduleView>,
    planExerciseRepository: PlanExerciseRepository?,
    trainingPlanRepository: TrainingPlanRepository?,
    trainingAssignmentRepository: TrainingAssignmentRepository?,
    exerciseRepository: ExerciseRepository?,
    assignedTrainingRepository: AssignedTrainingRepository?,
    trainingHistoryRepository: TrainingHistoryRepository?,
    trainingResultRepository: TrainingResultRepository?,
    personalRecordRepository: PersonalRecordRepository?,
    attendanceRepository: AttendanceRepository?
) {
    var teamDestination by rememberSaveable {
        mutableStateOf(TeamDestination.HOME)
    }

    var selectedTeamId by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    var selectedTeamName by rememberSaveable {
        mutableStateOf("")
    }

    var selectedTrainingId by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    var selectedTrainingDate by rememberSaveable {
        mutableStateOf("")
    }

    var createFromSchedule by rememberSaveable {
        mutableStateOf(false)
    }

    var scheduleFromRole by rememberSaveable {
        mutableStateOf(false)
    }

    var formMessage by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    var formSuccess by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    var isSavingTeam by remember {
        mutableStateOf(false)
    }

    val teamScope = rememberCoroutineScope()
    val saveableStateHolder = rememberSaveableStateHolder()

    val coach = user.role == UserRole.COACH

    BackHandler(
        enabled = teamDestination != TeamDestination.HOME
    ) {
        if (!isSavingTeam) {
            teamDestination = when (teamDestination) {
                TeamDestination.MEMBERS -> TeamDestination.MY_TEAMS
                TeamDestination.TRAINING_SCHEDULE -> if (scheduleFromRole) {
                    TeamDestination.SELECT_SCHEDULE_TEAM
                } else {
                    TeamDestination.MY_TEAMS
                }
                TeamDestination.CREATE_TRAINING -> if (createFromSchedule) {
                    TeamDestination.TRAINING_SCHEDULE
                } else {
                    TeamDestination.MY_TEAMS
                }
                TeamDestination.ASSIGN_TRAINING -> TeamDestination.TRAINING_SCHEDULE
                TeamDestination.TRAINING_ATTENDANCE -> TeamDestination.TRAINING_SCHEDULE
                else -> TeamDestination.HOME
            }
            formMessage = null
            formSuccess = null
        }
    }

    when {

        coach && teamDestination == TeamDestination.TRAINING_PLANS -> {
            TrainingPlansRoute(
                coachId = user.id,
                repository = trainingPlanRepository,
                onCreatePlan = { teamDestination = TeamDestination.CREATE_TRAINING_PLAN },
                onBack = { teamDestination = TeamDestination.HOME }
            )
        }

        coach && teamDestination == TeamDestination.CREATE_TRAINING_PLAN -> {
            CreateTrainingPlanRoute(
                coachId = user.id,
                repository = planExerciseRepository,
                planRepository = trainingPlanRepository,
                onSaved = { teamDestination = TeamDestination.TRAINING_PLANS },
                onBack = { teamDestination = TeamDestination.TRAINING_PLANS }
            )
        }

        user.role == UserRole.ATHLETE && teamDestination == TeamDestination.PERSONAL_RECORDS -> {
            PersonalRecordsRoute(
                athleteId = user.id,
                repository = personalRecordRepository,
                onBack = { teamDestination = TeamDestination.HOME }
            )
        }

        user.role == UserRole.ATHLETE && teamDestination == TeamDestination.TRAINING_HISTORY -> {
            TrainingHistoryRoute(
                athleteId = user.id,
                repository = trainingHistoryRepository,
                onBack = { teamDestination = TeamDestination.HOME }
            )
        }

        user.role == UserRole.ATHLETE &&
                teamDestination == TeamDestination.ASSIGNED_TRAININGS -> {

            AssignedTrainingRoute(
                athleteId = user.id,
                repository = assignedTrainingRepository,
                trainingResultRepository = trainingResultRepository,
                personalRecordRepository = personalRecordRepository,
                onBack = {
                    teamDestination = TeamDestination.HOME
                }
            )
        }

        coach &&
                teamDestination == TeamDestination.EXERCISES &&
                exerciseRepository != null -> {

            val exerciseFactory = remember(exerciseRepository, user.id) {
                object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(
                        modelClass: Class<T>
                    ): T {
                        return ExerciseViewModel(
                            repository = exerciseRepository,
                            trainerId = user.id
                        ) as T
                    }
                }
            }

            val exerciseViewModel: ExerciseViewModel = viewModel(
                key = "exercises_${user.id}",
                factory = exerciseFactory
            )

            LaunchedEffect(exerciseViewModel) {
                exerciseViewModel.loadExercises()
            }

            val activity = LocalContext.current as? Activity

            DisposableEffect(exerciseViewModel, activity) {
                onDispose {
                    if (activity?.isChangingConfigurations != true) {
                        exerciseViewModel.clear()
                    }
                }
            }

            ExerciseScreen(
                viewModel = exerciseViewModel,
                onBack = {
                    teamDestination = TeamDestination.HOME
                }
            )
        }

        coach &&
                (teamDestination == TeamDestination.MY_TEAMS ||
                        teamDestination == TeamDestination.SELECT_SCHEDULE_TEAM) &&
                teamRepository != null -> {

            val selectingForSchedule = teamDestination == TeamDestination.SELECT_SCHEDULE_TEAM
            saveableStateHolder.SaveableStateProvider(
                key = if (selectingForSchedule) "schedule_teams" else "my_teams"
            ) {
                MyCreatedTeamsScreen(
                    repository = teamRepository,
                    selectForSchedule = selectingForSchedule,
                    onShowMembers = { teamId ->
                        selectedTeamId = teamId
                        teamDestination = TeamDestination.MEMBERS
                    },
                    onBack = {
                        teamDestination = TeamDestination.HOME
                    },
                    onCreateTraining = { team ->
                        createFromSchedule = false
                        selectedTeamId = team.id
                        selectedTeamName = team.name
                        teamDestination = TeamDestination.CREATE_TRAINING
                    },
                    onShowSchedule = { team ->
                        scheduleFromRole = selectingForSchedule
                        selectedTeamId = team.id
                        selectedTeamName = team.name
                        teamDestination = TeamDestination.TRAINING_SCHEDULE
                    }
                )
            }
        }

        coach &&
                teamDestination == TeamDestination.CREATE_TRAINING &&
                selectedTeamId != null -> {
            CreateTrainingRoute(
                coachId = user.id,
                teamId = selectedTeamId!!,
                teamName = selectedTeamName,
                repository = trainingRepository,
                onBack = {
                    teamDestination = if (createFromSchedule) {
                        TeamDestination.TRAINING_SCHEDULE
                    } else {
                        TeamDestination.MY_TEAMS
                    }
                }
            )
        }

        coach &&
                teamDestination == TeamDestination.TRAINING_SCHEDULE &&
                selectedTeamId != null -> {
            TrainingScheduleRoute(
                coachId = user.id,
                teamId = selectedTeamId!!,
                teamName = selectedTeamName,
                repository = trainingRepository,
                scheduleViews = scheduleViews,
                onCreateTraining = {
                    createFromSchedule = true
                    teamDestination = TeamDestination.CREATE_TRAINING
                },
                onBack = {
                    teamDestination = if (scheduleFromRole) {
                        TeamDestination.SELECT_SCHEDULE_TEAM
                    } else {
                        TeamDestination.MY_TEAMS
                    }
                },
                onAssignTraining = if (trainingAssignmentRepository != null) {
                    { training ->
                        selectedTrainingId = training.id
                        selectedTrainingDate = training.startsAt
                            .atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("dd.MM.yyyy. - HH:mm"))

                        teamDestination = TeamDestination.ASSIGN_TRAINING
                    }
                } else {
                    null
                },
                onRecordAttendance = if (teamRepository != null) {
                    { training ->
                        selectedTrainingId = training.id
                        selectedTrainingDate = training.startsAt
                            .atZone(ZoneId.systemDefault())
                            .format(DateTimeFormatter.ofPattern("dd.MM.yyyy. - HH:mm"))
                        teamDestination = TeamDestination.TRAINING_ATTENDANCE
                    }
                } else {
                    null
                }
            )
        }

        coach &&
                teamDestination == TeamDestination.TRAINING_ATTENDANCE &&
                selectedTeamId != null &&
                selectedTrainingId != null &&
                teamRepository != null -> {
            AttendanceRoute(
                coachId = user.id,
                teamId = selectedTeamId!!,
                trainingId = selectedTrainingId!!,
                teamName = selectedTeamName,
                trainingDate = selectedTrainingDate,
                repository = teamRepository,
                attendanceRepository = attendanceRepository,
                onBack = {
                    selectedTrainingId = null
                    selectedTrainingDate = ""
                    teamDestination = TeamDestination.TRAINING_SCHEDULE
                }
            )
        }

        coach &&
                teamDestination == TeamDestination.ASSIGN_TRAINING &&
                selectedTeamId != null &&
                selectedTrainingId != null &&
                trainingAssignmentRepository != null -> {

            AssignTrainingRoute(
                coachId = user.id,
                teamId = selectedTeamId!!,
                teamName = selectedTeamName,
                trainingId = selectedTrainingId!!,
                trainingDate = selectedTrainingDate,
                repository = trainingAssignmentRepository,
                onBack = {
                    selectedTrainingId = null
                    selectedTrainingDate = ""
                    teamDestination = TeamDestination.TRAINING_SCHEDULE
                }
            )
        }


        // Kreiranje momcadi - SCRUM-17
        coach &&
                teamDestination == TeamDestination.CREATE_TEAM -> {

            CreateTeamScreen(
                onBack = {
                    if (!isSavingTeam) {
                        teamDestination = TeamDestination.HOME
                        formMessage = null
                        formSuccess = null
                    }
                },

                onCreate = { request ->

                    if (createTeamRepository == null) {

                        formMessage = "Supabase nije konfiguriran."

                    } else if (!isSavingTeam && formSuccess == null) {

                        isSavingTeam = true
                        formMessage = null

                        teamScope.launch {
                            try {
                                val team =
                                    createTeamRepository.createTeam(request)

                                formSuccess =
                                    "Momčad '${team.name}' uspješno je kreirana. " +
                                            "Pristupni kod: ${team.accessCode}"

                            } catch (e: CreateTeamException) {

                                formMessage = when (e.error) {

                                    CreateTeamError.NAME_REQUIRED ->
                                        "Naziv momčadi je obvezan."

                                    CreateTeamError.SESSION_REQUIRED ->
                                        "Moraš biti prijavljen."

                                    CreateTeamError.ACCESS_DENIED ->
                                        "Samo trener može kreirati momčad."

                                    CreateTeamError.DATA_UNAVAILABLE ->
                                        "Spremanje nije uspjelo. Provjeri vezu s bazom."
                                }

                            } finally {
                                isSavingTeam = false
                            }
                        }
                    }
                },

                isSaving = isSavingTeam,
                saveError = formMessage,
                saveSuccess = formSuccess
            )
        }

        coach &&
                teamDestination == TeamDestination.MEMBERS &&
                selectedTeamId != null &&
                teamRepository != null -> {

            TeamsRoute(
                coachId = user.id,
                teamId = selectedTeamId!!,
                repository = teamRepository,
                onBack = {
                    teamDestination = TeamDestination.MY_TEAMS
                }
            )
        }

        // Profil i kontrola pristupa - SCRUM-42
        else -> {

            saveableStateHolder.SaveableStateProvider(
                key = user.id
            ) {

                RoleAwareScreen(
                    user = user,
                    state = sessionUi,
                    onRefresh = onRefresh,

                    onSignOut = {
                        teamDestination = TeamDestination.HOME
                        formMessage = null
                        formSuccess = null
                        onSignOut()
                    },

                    joinTeamState = joinTeamState,
                    onAccessCodeChange = onAccessCodeChange,
                    onJoinTeam = onJoinTeam,
                    consentState = consentState,
                    onGiveConsent = onGiveConsent,
                    onWithdrawConsent = onWithdrawConsent,
                    onRetryConsent = onRetryConsent,

                    onCreateTeamClick = {
                        if (coach) {
                            formMessage = null
                            formSuccess = null
                            teamDestination = TeamDestination.CREATE_TEAM
                        }
                    },

                    onMyTeamsClick = {
                        if (coach && teamRepository != null) {
                            teamDestination = TeamDestination.MY_TEAMS
                        }
                    },

                    onManageExercisesClick = {
                        if (coach && exerciseRepository != null) {
                            teamDestination = TeamDestination.EXERCISES
                        }
                    },

                    onTrainingScheduleClick = {
                        if (coach && teamRepository != null) {
                            teamDestination = TeamDestination.SELECT_SCHEDULE_TEAM
                        }
                    },

                    onTrainingPlanClick = {
                        if (coach) {
                            teamDestination = TeamDestination.TRAINING_PLANS
                        }
                    },

                    onAssignedTrainingsClick = {
                        if (user.role == UserRole.ATHLETE) {
                            teamDestination = TeamDestination.ASSIGNED_TRAININGS
                        }
                    },
                    onTrainingHistoryClick = {
                        if (user.role == UserRole.ATHLETE) {
                            teamDestination = TeamDestination.TRAINING_HISTORY
                        }
                    },
                    onPersonalRecordsClick = {
                        if (user.role == UserRole.ATHLETE) {
                            teamDestination = TeamDestination.PERSONAL_RECORDS
                        }
                    }
                )
            }
        }
    }
}
