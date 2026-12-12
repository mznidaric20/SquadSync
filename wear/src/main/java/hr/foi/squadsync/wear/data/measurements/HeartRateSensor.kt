package hr.foi.squadsync.wear.data.measurements

interface HeartRateSensor {

    suspend fun isSupported(): Boolean

    suspend fun start(onHeartRate: (Double) -> Unit)

    suspend fun stop()
}