package hr.foi.squadsync

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.ui.Modifier
import hr.foi.squadsync.ui.auth.SquadSyncApp
import hr.foi.squadsync.ui.theme.SquadNavy
import hr.foi.squadsync.ui.theme.SquadSyncTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val container = (application as SquadSyncApplication).container

        setContent {
            SquadSyncTheme {
                Box(Modifier.fillMaxSize()) {
                    SquadSyncApp(
                        repository = container.authRepository,
                        teamJoinRepository = container.teamJoinRepository,
                        consentRepository = container.consentRepository,
                        scheduleViews = container.scheduleViews,
                        createTeamRepository = container.createTeamRepository,
                        teamListRepository = container.teamListRepository,
                        teamRepository = container.teamRepository,
                        trainingRepository = container.trainingRepository,
                        planExerciseRepository = container.planExerciseRepository,
                        trainingPlanRepository = container.trainingPlanRepository,
                        trainingAssignmentRepository = container.trainingAssignmentRepository,
                        exerciseRepository = container.exerciseRepository,
                        assignedTrainingRepository = container.assignedTrainingRepository,
                        trainingHistoryRepository = container.trainingHistoryRepository,
                        trainingResultRepository = container.trainingResultRepository,
                        personalRecordRepository = container.personalRecordRepository,
                        attendanceRepository = container.attendanceRepository
                    )

                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .windowInsetsTopHeight(WindowInsets.statusBars)
                            .background(SquadNavy)
                    )
                }
            }
        }
    }
}
