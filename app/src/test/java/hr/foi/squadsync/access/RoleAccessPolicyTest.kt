package hr.foi.squadsync.access

import hr.foi.squadsync.domain.access.AccessAction
import hr.foi.squadsync.domain.access.RoleAccessPolicy
import hr.foi.squadsync.domain.auth.UserRole
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleAccessPolicyTest {

    @Test fun coachCanOnlyUseCoachActions() {
        assertTrue(RoleAccessPolicy.canAccess(UserRole.COACH, AccessAction.VIEW_OWN_PROFILE))
        assertTrue(RoleAccessPolicy.canAccess(UserRole.COACH, AccessAction.CREATE_TEAM))
        assertTrue(RoleAccessPolicy.canAccess(UserRole.COACH, AccessAction.VIEW_OWN_TEAMS))
        assertTrue(RoleAccessPolicy.canAccess(UserRole.COACH, AccessAction.VIEW_MEMBERS_OF_OWN_TEAMS))
        assertTrue(RoleAccessPolicy.canAccess(UserRole.COACH, AccessAction.MANAGE_TRAINING_SCHEDULE))
        assertTrue(RoleAccessPolicy.canAccess(UserRole.COACH, AccessAction.CREATE_TRAINING_PLAN))
        assertFalse(RoleAccessPolicy.canAccess(UserRole.COACH, AccessAction.JOIN_TEAM))
        assertFalse(RoleAccessPolicy.canAccess(UserRole.COACH, AccessAction.VIEW_OWN_MEMBERSHIPS))
        assertFalse(RoleAccessPolicy.canAccess(UserRole.COACH, AccessAction.GIVE_CONSENT))
    }

    @Test fun athleteCanOnlyUseAthleteActions() {
        assertTrue(RoleAccessPolicy.canAccess(UserRole.ATHLETE, AccessAction.VIEW_OWN_PROFILE))
        assertTrue(RoleAccessPolicy.canAccess(UserRole.ATHLETE, AccessAction.JOIN_TEAM))
        assertTrue(RoleAccessPolicy.canAccess(UserRole.ATHLETE, AccessAction.VIEW_OWN_MEMBERSHIPS))
        assertTrue(RoleAccessPolicy.canAccess(UserRole.ATHLETE, AccessAction.GIVE_CONSENT))
        assertFalse(RoleAccessPolicy.canAccess(UserRole.ATHLETE, AccessAction.CREATE_TEAM))
        assertFalse(RoleAccessPolicy.canAccess(UserRole.ATHLETE, AccessAction.VIEW_OWN_TEAMS))
        assertFalse(RoleAccessPolicy.canAccess(UserRole.ATHLETE, AccessAction.VIEW_MEMBERS_OF_OWN_TEAMS))
        assertFalse(RoleAccessPolicy.canAccess(UserRole.ATHLETE, AccessAction.MANAGE_TRAINING_SCHEDULE))
        assertFalse(RoleAccessPolicy.canAccess(UserRole.ATHLETE, AccessAction.CREATE_TRAINING_PLAN))
    }

    @Test(expected = SecurityException::class)
    fun athleteCannotPerformCoachAction() {
        RoleAccessPolicy.requireAccess(UserRole.ATHLETE, AccessAction.CREATE_TEAM)
    }

    @Test(expected = SecurityException::class)
    fun coachCannotPerformAthleteAction() {
        RoleAccessPolicy.requireAccess(UserRole.COACH, AccessAction.JOIN_TEAM)
    }

    @Test
    fun onlyAthletesCanViewTrainingHistory() {
        assertTrue(RoleAccessPolicy.canAccess(UserRole.ATHLETE, AccessAction.VIEW_TRAINING_HISTORY))
        assertFalse(RoleAccessPolicy.canAccess(UserRole.COACH, AccessAction.VIEW_TRAINING_HISTORY))
    }

    @Test
    fun onlyAthletesCanViewPersonalRecords() {
        assertTrue(RoleAccessPolicy.canAccess(UserRole.ATHLETE, AccessAction.VIEW_PERSONAL_RECORDS))
        assertFalse(RoleAccessPolicy.canAccess(UserRole.COACH, AccessAction.VIEW_PERSONAL_RECORDS))
    }

    @Test
    fun athleteCanViewAssignedTrainings() {
        assertTrue(
            RoleAccessPolicy.canAccess(
                UserRole.ATHLETE,
                AccessAction.VIEW_ASSIGNED_TRAININGS
            )
        )
    }

    @Test
    fun coachCannotViewAthleteAssignedTrainings() {
        assertFalse(
            RoleAccessPolicy.canAccess(
                UserRole.COACH,
                AccessAction.VIEW_ASSIGNED_TRAININGS
            )
        )
    }
}
