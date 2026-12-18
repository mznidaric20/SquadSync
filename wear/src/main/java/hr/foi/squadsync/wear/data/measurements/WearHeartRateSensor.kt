package hr.foi.squadsync.wear.data.measurements

import android.content.Context
import androidx.health.services.client.HealthServices
import androidx.health.services.client.MeasureCallback
import androidx.health.services.client.getCapabilities
import androidx.health.services.client.unregisterMeasureCallback
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.DataTypeAvailability
import androidx.health.services.client.data.DeltaDataType

class WearHeartRateSensor(
    context: Context
) : HeartRateSensor {

    private val measureClient =
        HealthServices.getClient(context.applicationContext)
            .measureClient

    private var callback: MeasureCallback? = null

    override suspend fun isSupported(): Boolean {
        val capabilities = measureClient.getCapabilities()

        return DataType.HEART_RATE_BPM in
                capabilities.supportedDataTypesMeasure
    }

    override suspend fun start(
        onAvailabilityChanged: (Boolean) -> Unit,
        onHeartRate: (Double) -> Unit
    ) {
        if (callback != null) return

        if (!isSupported()) {
            onAvailabilityChanged(false)
            return
        }

        val measurementCallback = object : MeasureCallback {

            override fun onAvailabilityChanged(
                dataType: DeltaDataType<*, *>,
                availability: Availability
            ) {
                when (availability) {
                    DataTypeAvailability.AVAILABLE ->
                        onAvailabilityChanged(true)

                    DataTypeAvailability.ACQUIRING,
                    DataTypeAvailability.UNAVAILABLE,
                    DataTypeAvailability.UNAVAILABLE_DEVICE_OFF_BODY ->
                        onAvailabilityChanged(false)

                    else -> Unit
                }
            }

            override fun onDataReceived(
                data: DataPointContainer
            ) {
                data.getData(DataType.HEART_RATE_BPM)
                    .forEach { measurement ->
                        val heartRate = measurement.value

                        if (heartRate.isFinite() && heartRate > 0) {
                            onHeartRate(heartRate)
                        }
                    }
            }
        }

        measureClient.registerMeasureCallback(
            DataType.HEART_RATE_BPM,
            measurementCallback
        )

        callback = measurementCallback
    }

    override suspend fun stop() {
        val registeredCallback = callback ?: return

        measureClient.unregisterMeasureCallback(
            DataType.HEART_RATE_BPM,
            registeredCallback
        )

        callback = null
    }
}