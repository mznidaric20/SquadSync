package hr.foi.squadsync.di

import android.content.Context
import hr.foi.squadsync.data.auth.AuthDataSource
import hr.foi.squadsync.data.auth.DefaultAuthRepository
import hr.foi.squadsync.data.local.EncryptedAccountStore
import hr.foi.squadsync.data.local.EncryptedFileStore
import hr.foi.squadsync.data.local.EncryptedSessionStore
import hr.foi.squadsync.data.local.LocalAccountStore
import hr.foi.squadsync.data.local.LocalAuthDataSource
import hr.foi.squadsync.data.local.LocalConsentRepository
import hr.foi.squadsync.data.local.LocalTeamJoinRepository
import hr.foi.squadsync.data.remote.SupabaseAuthDataSource
import hr.foi.squadsync.data.remote.SupabaseConsentRepository
import hr.foi.squadsync.data.remote.SupabaseProvider
import hr.foi.squadsync.data.remote.SupabaseCreateTeamRepository
import hr.foi.squadsync.data.remote.SupabaseTeamJoinRepository
import hr.foi.squadsync.data.remote.SupabaseTeamListRepository
import hr.foi.squadsync.data.remote.SupabaseTrainingDataSource
import hr.foi.squadsync.data.remote.SupabasePlanExerciseRepository
import hr.foi.squadsync.data.teams.DefaultTeamRepository
import hr.foi.squadsync.data.teams.TeamDataSource
import hr.foi.squadsync.data.teams.local.EncryptedTeamStore
import hr.foi.squadsync.data.teams.local.LocalTeamDataSource
import hr.foi.squadsync.data.trainings.DefaultTrainingRepository
import hr.foi.squadsync.domain.auth.AuthRepository
import hr.foi.squadsync.domain.consent.ConsentRepository
import hr.foi.squadsync.domain.teams.TeamJoinRepository
import hr.foi.squadsync.domain.teams.TeamRepository
import hr.foi.squadsync.domain.teams.CreateTeamRepository
import hr.foi.squadsync.domain.trainings.TrainingRepository
import hr.foi.squadsync.domain.plans.PlanExerciseRepository
import hr.foi.squadsync.domain.plans.TrainingPlanRepository
import hr.foi.squadsync.data.remote.SupabaseTrainingPlanRepository
import io.github.jan.supabase.SupabaseClient
import hr.foi.squadsync.data.remote.SupabaseTrainingAssignmentDataSource
import hr.foi.squadsync.data.trainings.DefaultTrainingAssignmentRepository
import hr.foi.squadsync.domain.trainings.TrainingAssignmentRepository
import hr.foi.squadsync.data.remote.SupabaseExerciseRepository
import hr.foi.squadsync.domain.exercises.ExerciseRepository
import hr.foi.squadsync.data.remote.SupabaseAssignedTrainingDataSource
import hr.foi.squadsync.data.trainings.DefaultAssignedTrainingRepository
import hr.foi.squadsync.domain.trainings.AssignedTrainingRepository
import hr.foi.squadsync.schedule.core.ScheduleView
import hr.foi.squadsync.schedule.core.ScheduleViewLoader

class AppContainer(context: Context) {

    private val accountStore: LocalAccountStore =
        EncryptedAccountStore(
            EncryptedFileStore(context, "auth_accounts.enc")
        )

    // Supabase klijent
    private val supabaseClient: SupabaseClient? =
        if (SupabaseProvider.isConfigured()) {
            SupabaseProvider.createClient()
        } else {
            null
        }

    // Odabir lokalne ili Supabase autentifikacije
    private val authDataSource: AuthDataSource =
        if (supabaseClient != null) {
            SupabaseAuthDataSource(supabaseClient)
        } else {
            LocalAuthDataSource(accountStore)
        }

    val authRepository: AuthRepository = DefaultAuthRepository(
        authDataSource,
        EncryptedSessionStore(
            EncryptedFileStore(context, "auth_session.enc")
        )
    )

    // Pridruzivanje momcadi radi samo uz Supabase, inace vraca SERVICE_UNAVAILABLE.
    val teamJoinRepository: TeamJoinRepository = if (supabaseClient != null) {
        SupabaseTeamJoinRepository(supabaseClient)
    } else {
        LocalTeamJoinRepository()
    }

    // Privole se spremaju samo u Supabase, inace vraca SERVICE_UNAVAILABLE.
    val consentRepository: ConsentRepository = if (supabaseClient != null) {
        SupabaseConsentRepository(supabaseClient)
    } else {
        LocalConsentRepository()
    }

    // Lokalni izvor podataka za pregled članova momčadi
    private val teamDataSource: TeamDataSource = LocalTeamDataSource(
        teamStore = EncryptedTeamStore(
            EncryptedFileStore(context, "teams.enc")
        ),
        accountStore = accountStore
    )

    // Kreiranje momčadi
    val createTeamRepository: CreateTeamRepository? =
        supabaseClient?.let {
            SupabaseCreateTeamRepository(
                client = it,
                authRepository = authRepository
            )
        }

    // Dohvat momčadi iz Supabase baze
    val teamListRepository: SupabaseTeamListRepository? =
        supabaseClient?.let {
            SupabaseTeamListRepository(
                client = it,
                authRepository = authRepository
            )
        }

    val teamRepository: TeamRepository =
        teamListRepository ?: DefaultTeamRepository(authRepository, teamDataSource)

    // Termini koriste Supabase. Bez konfiguracije UI prikazuje nedostupnu pohranu.
    val trainingRepository: TrainingRepository? = supabaseClient?.let {
        DefaultTrainingRepository(authRepository, teamRepository, SupabaseTrainingDataSource(it))
    }

    // Module otkrivamo preko zajednickog ugovora, bez navodenja njihovih klasa.
    val scheduleViews: List<ScheduleView> = ScheduleViewLoader.load()

    // Pocetni prikaz ostaje popis; odabir na ekranu dodaje SCRUM-204.
    val scheduleView: ScheduleView = scheduleViews.firstOrNull { it.id == "list" }
        ?: checkNotNull(scheduleViews.firstOrNull()) { "Nije pronaden nijedan prikaz rasporeda." }

    val planExerciseRepository: PlanExerciseRepository? = supabaseClient?.let {
        SupabasePlanExerciseRepository(it, authRepository)
    }

    val trainingPlanRepository: TrainingPlanRepository? = supabaseClient?.let {
        SupabaseTrainingPlanRepository(it, authRepository)
    }

    val trainingAssignmentRepository: TrainingAssignmentRepository? =
        supabaseClient?.let {
            DefaultTrainingAssignmentRepository(
                authRepository = authRepository,
                teamRepository = teamRepository,
                dataSource = SupabaseTrainingAssignmentDataSource(it)
            )
        }

    // Kreiranje i dohvaćanje vježbi
    val exerciseRepository: ExerciseRepository? =
        supabaseClient?.let {
            SupabaseExerciseRepository(
                client = it,
                authRepository = authRepository
            )
        }

    val assignedTrainingRepository: AssignedTrainingRepository? =
        supabaseClient?.let {
            DefaultAssignedTrainingRepository(
                authRepository = authRepository,
                dataSource = SupabaseAssignedTrainingDataSource(it)
            )
        }
}
