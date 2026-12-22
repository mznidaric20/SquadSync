# ServiceLoader pronalazi implementacije po imenu i poziva javni konstruktor bez argumenata.
-keepnames interface hr.foi.squadsync.schedule.core.ScheduleView
-keep,allowoptimization class * implements hr.foi.squadsync.schedule.core.ScheduleView {
    public <init>();
}
