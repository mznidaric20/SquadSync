package hr.foi.squadsync.domain.access

import hr.foi.squadsync.domain.auth.UserRole

// Ovlasti su vezane uz ulogu, ali vlasnistvo nad podacima provjerava Supabase RLS.
enum class AccessAction {
    VIEW_OWN_PROFILE,
    CREATE_TEAM,
    VIEW_OWN_TEAMS,
    VIEW_MEMBERS_OF_OWN_TEAMS,
    MANAGE_TRAINING_SCHEDULE,
    CREATE_TRAINING_PLAN,
    JOIN_TEAM,
    VIEW_OWN_MEMBERSHIPS,
    GIVE_CONSENT,
    MANAGE_EXERCISES,
    VIEW_ASSIGNED_TRAININGS,
    VIEW_TRAINING_HISTORY,
    VIEW_PERSONAL_RECORDS
}

object RoleAccessPolicy {
    private val coachActions = setOf(
        AccessAction.VIEW_OWN_PROFILE,
        AccessAction.CREATE_TEAM,
        AccessAction.VIEW_OWN_TEAMS,
        AccessAction.VIEW_MEMBERS_OF_OWN_TEAMS,
        AccessAction.MANAGE_TRAINING_SCHEDULE,
        AccessAction.CREATE_TRAINING_PLAN,
        AccessAction.MANAGE_EXERCISES
    )

    private val athleteActions = setOf(
        AccessAction.VIEW_OWN_PROFILE,
        AccessAction.JOIN_TEAM,
        AccessAction.VIEW_OWN_MEMBERSHIPS,
        AccessAction.GIVE_CONSENT,
        AccessAction.VIEW_ASSIGNED_TRAININGS,
        AccessAction.VIEW_TRAINING_HISTORY,
        AccessAction.VIEW_PERSONAL_RECORDS
    )

    fun canAccess(role: UserRole, action: AccessAction): Boolean {
        return when (role) {
            UserRole.COACH -> action in coachActions
            UserRole.ATHLETE -> action in athleteActions
        }
    }

    fun requireAccess(role: UserRole, action: AccessAction) {
        if (!canAccess(role, action)) {
            throw SecurityException("User role is not allowed to perform this action")
        }
    }
}
