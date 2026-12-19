package hr.foi.squadsync.data.attendance

import hr.foi.squadsync.domain.attendance.AttendanceStatus
import hr.foi.squadsync.domain.attendance.SaveAttendanceRequest
import hr.foi.squadsync.domain.auth.AuthSession

interface AttendanceDataSource {
    suspend fun getAttendance(session: AuthSession, teamId: String, trainingId: String): Map<String, AttendanceStatus>
    suspend fun saveAttendance(session: AuthSession, request: SaveAttendanceRequest)
}
