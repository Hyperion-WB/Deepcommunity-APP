package top.deepcommunity.app.ui.expedition

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.awaitCancellation
import kotlin.math.sqrt

/** Only a sharp reversal counts. One fall, slow reposition, or continuous vibration cannot trigger repeatedly. */
internal class ExpeditionShakeDetector(
    private val includesGravity: Boolean,
    private val threshold: Float = 11f,
    private val reversalWindowMs: Long = 450L,
    private val nextGestureMs: Long = 2_500L,
) {
    private var lastTime: Long? = null
    private val gravity = FloatArray(3)
    private val peak = FloatArray(3)
    private var peakTime: Long? = null
    private var nextGesture = Long.MIN_VALUE
    private var stableSamples = 0

    fun sample(t: Long, x: Float, y: Float, z: Float): Boolean {
        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return false
        val last = lastTime
        if (last != null && t <= last) return false
        lastTime = t
        if (t < nextGesture) return false
        val vector = floatArrayOf(x, y, z)
        if (includesGravity) {
            if (stableSamples == 0 || last == null || t-last > 1_000L) {
                vector.copyInto(gravity)
                stableSamples = 1
                peakTime = null
                return false
            }
            val factor = ((t-last) / 450f).coerceIn(.015f, .25f)
            for (i in 0..2) {
                gravity[i] += (vector[i]-gravity[i])*factor
                vector[i] -= gravity[i]
            }
            if (stableSamples < 4) { stableSamples++; return false }
        }
        val size = sqrt(vector.sumOf { (it*it).toDouble() }).toFloat()
        if (size < threshold) return false
        for (i in 0..2) vector[i] /= size
        val whenPeak = peakTime
        if (whenPeak == null || t-whenPeak > reversalWindowMs) {
            vector.copyInto(peak); peakTime = t
            return false
        }
        val dot = peak.indices.sumOf { (vector[it]*peak[it]).toDouble() }
        if (t-whenPeak < 45L || dot > -.50) return false
        peakTime = null
        nextGesture = t + nextGestureMs
        return true
    }
}

@Composable
internal fun rememberExpeditionShake(armed: Boolean, onShake: () -> Unit): Boolean {
    val context = LocalContext.current.applicationContext
    val manager = remember(context) { context.getSystemService(SensorManager::class.java) }
    val sensor = remember(manager) {
        manager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val action = rememberUpdatedState(onShake)
    LaunchedEffect(armed, lifecycle, manager, sensor) {
        if (!armed || manager == null || sensor == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val detector = ExpeditionShakeDetector(includesGravity = sensor.type == Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                override fun onSensorChanged(event: SensorEvent) {
                    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && event.values.size >= 3 && detector.sample(
                            event.timestamp / 1_000_000L, event.values[0], event.values[1], event.values[2]
                        )) action.value()
                }
            }
            if (!manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)) return@repeatOnLifecycle
            try { awaitCancellation() } finally { manager.unregisterListener(listener) }
        }
    }
    return sensor != null
}
