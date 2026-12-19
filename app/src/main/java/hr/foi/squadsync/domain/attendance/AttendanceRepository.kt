package hr.foi.squadsync.domain.attendance

data class SaveAttendanceRequest(
    val teamId: String,
    val trainingId: String,
    val marks: Map<String, AttendanceStatus>
)

interface AttendanceRepository {
    suspend fun getAttendance(teamId: String, trainingId: String): Map<String, AttendanceStatus>
    suspend fun saveAttendance(request: SaveAttendanceRequest)
}

enum class AttendanceError { SESSION_REQUIRED, ACCESS_DENIED, INVALID_SELECTION, DATA_UNAVAILABLE }

class AttendanceException(val error: AttendanceError, cause: Throwable? = null) : Exception(error.name, cause)
