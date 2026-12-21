package pl.homepanel.app.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.Log
import android.util.Size
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import pl.homepanel.app.data.SensorStatus
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.sqrt

data class PresenceConfig(
    val wakeWithProximity: Boolean = true,
    val wakeWithLightSensor: Boolean = true,
    val wakeWithCameraMotion: Boolean = false,
    val wakeWithAccelerometer: Boolean = false,
    val cameraSensitivity: Float = 18f
)

/**
 * Zoptymalizowany detektor obecności:
 *  - Reużywa bufory ByteArray / IntArray (brak alokacji w każdej klatce -> mniejsze obciążenie GC)
 *  - Ogranicza aktualizacje StateFlow do UI do maks. 1× na 1.5 s
 *  - Pomija analizę obrazu gdy ekran jest już wybudzony (chyba że aktywna automatyzacja wymaga obecności)
 */
class PresenceDetector(
    private val context: Context,
    private val onPresenceDetected: (reason: String) -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val proximitySensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val lightSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var cameraProvider: ProcessCameraProvider? = null
    private var cameraExecutor: ExecutorService? = null

    // Reużywalne bufory dla analizy klatki kamery
    private var reusableFrameBytes = ByteArray(0)
    private var previousLumaSample = IntArray(0)
    private var currentLumaSample = IntArray(0)
    private var hasPreviousSample = false

    private var lastCameraCheckMs: Long = 0L
    private var lastStatusPublishMs: Long = 0L
    private var lastLightValue: Float? = null
    private var lastProximityValue: Float? = null
    private var lastMotionScore: Float = 0f
    private var lastAccelMagnitude: Float? = null
    private var lastWakeEmitMs: Long = 0L

    @Volatile
    private var isDimmed: Boolean = false
    @Volatile
    private var needsPresenceWhileAwake: Boolean = false

    private var currentConfig: PresenceConfig = PresenceConfig()
    private var lifecycleOwner: LifecycleOwner? = null
    private var cameraActive: Boolean = false

    private val hasFrontCamera: Boolean by lazy {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT) ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }

    private val _status = MutableStateFlow(
        SensorStatus(
            hasProximitySensor = proximitySensor != null,
            hasLightSensor = lightSensor != null,
            hasAccelerometer = accelerometer != null,
            hasFrontCamera = hasFrontCamera,
            cameraPermissionGranted = hasCameraPermission()
        )
    )
    val status: StateFlow<SensorStatus> = _status.asStateFlow()

    fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun start(owner: LifecycleOwner, config: PresenceConfig) {
        lifecycleOwner = owner
        currentConfig = config
        unregisterSensors()

        if (config.wakeWithProximity && proximitySensor != null) {
            sensorManager.registerListener(this, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
        if (config.wakeWithLightSensor && lightSensor != null) {
            sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
        if (config.wakeWithAccelerometer && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        }

        _status.value = _status.value.copy(cameraPermissionGranted = hasCameraPermission())

        if (config.wakeWithCameraMotion && hasFrontCamera && hasCameraPermission()) {
            startCameraMotionDetection(owner)
        } else {
            stopCameraMotionDetection()
        }
    }

    fun updateConfig(config: PresenceConfig) {
        if (config == currentConfig) return
        val owner = lifecycleOwner
        if (owner != null) {
            start(owner, config)
        } else {
            currentConfig = config
        }
    }

    fun setDimmed(dimmed: Boolean) {
        isDimmed = dimmed
        _status.value = _status.value.copy(isDimmed = dimmed)
    }

    fun setNeedsPresenceWhileAwake(needed: Boolean) {
        needsPresenceWhileAwake = needed
    }

    fun stop() {
        unregisterSensors()
        stopCameraMotionDetection()
    }

    private fun unregisterSensors() {
        runCatching { sensorManager.unregisterListener(this) }
    }

    private fun publishStatusThrottled(force: Boolean = false, wakeReason: String? = null) {
        val now = System.currentTimeMillis()
        if (!force && now - lastStatusPublishMs < 1500L) return
        lastStatusPublishMs = now
        val cur = _status.value
        _status.value = cur.copy(
            lastLightLux = lastLightValue,
            lastProximityCm = lastProximityValue,
            lastMotionScore = lastMotionScore,
            lastWakeReason = wakeReason ?: cur.lastWakeReason,
            isDimmed = isDimmed
        )
    }

    private fun emitWake(reason: String) {
        val now = System.currentTimeMillis()
        if (now - lastWakeEmitMs < 1500L) return
        lastWakeEmitMs = now
        publishStatusThrottled(force = true, wakeReason = reason)
        onPresenceDetected(reason)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        when (event.sensor.type) {
            Sensor.TYPE_PROXIMITY -> {
                val distance = event.values[0]
                val maxRange = proximitySensor?.maximumRange ?: 5f
                lastProximityValue = distance
                publishStatusThrottled()
                if (distance < maxRange && distance <= 5f) {
                    emitWake("Czujnik zbliżeniowy (${String.format("%.1f", distance)} cm)")
                }
            }

            Sensor.TYPE_LIGHT -> {
                val lux = event.values[0]
                val prev = lastLightValue
                lastLightValue = lux
                publishStatusThrottled()
                if (prev != null) {
                    val diff = abs(lux - prev)
                    if (diff > 25f || (prev > 8f && diff / prev > 0.45f)) {
                        emitWake("Zmiana oświetlenia (${lux.toInt()} lx)")
                    }
                }
            }

            Sensor.TYPE_ACCELEROMETER -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val mag = sqrt(x * x + y * y + z * z)
                val prev = lastAccelMagnitude
                lastAccelMagnitude = mag
                if (prev != null && abs(mag - prev) > 1.8f) {
                    emitWake("Wstrząs / dotknięcie obudowy")
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    @Suppress("DEPRECATION")
    private fun startCameraMotionDetection(owner: LifecycleOwner) {
        if (cameraActive) return
        if (cameraExecutor == null) {
            cameraExecutor = Executors.newSingleThreadExecutor()
        }
        val executor = cameraExecutor ?: return

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                cameraProvider = provider
                val analysis = ImageAnalysis.Builder()
                    .setTargetResolution(Size(160, 120))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(executor) { image -> analyzeFrame(image) }

                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                provider.unbindAll()
                provider.bindToLifecycle(owner, selector, analysis)
                cameraActive = true
                Log.i(TAG, "Wykrywanie ruchu przednią kamerą aktywne")
            }.onFailure { e ->
                Log.w(TAG, "Nie udało się uruchomić kamery: ${e.message}")
                cameraActive = false
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun stopCameraMotionDetection() {
        runCatching { cameraProvider?.unbindAll() }
        cameraActive = false
        hasPreviousSample = false
    }

    private fun analyzeFrame(image: ImageProxy) {
        try {
            // Jeśli ekran świeci i żadna automatyzacja nie wymaga obecności — oszczędzamy CPU/baterię!
            if (!isDimmed && !needsPresenceWhileAwake) return

            val now = System.currentTimeMillis()
            if (now - lastCameraCheckMs < 300L) return
            lastCameraCheckMs = now

            val buffer = image.planes[0].buffer
            val remaining = buffer.remaining()
            if (reusableFrameBytes.size < remaining) {
                reusableFrameBytes = ByteArray(remaining)
            }
            buffer.get(reusableFrameBytes, 0, remaining)

            val step = maxOf(1, remaining / 120)
            val sampleSize = (remaining + step - 1) / step
            if (currentLumaSample.size != sampleSize) {
                currentLumaSample = IntArray(sampleSize)
                previousLumaSample = IntArray(sampleSize)
                hasPreviousSample = false
            }

            var idx = 0
            var i = 0
            while (i < remaining && idx < sampleSize) {
                currentLumaSample[idx++] = reusableFrameBytes[i].toInt() and 0xFF
                i += step
            }

            if (hasPreviousSample) {
                var diffSum = 0L
                for (k in 0 until idx) {
                    diffSum += abs(currentLumaSample[k] - previousLumaSample[k])
                }
                val avgDiff = diffSum.toFloat() / maxOf(1, idx)
                lastMotionScore = avgDiff
                publishStatusThrottled()
                if (avgDiff >= currentConfig.cameraSensitivity) {
                    emitWake("Ruch przed kamerą (wynik ${avgDiff.toInt()})")
                }
            }

            // Zamiana buforów bez alokacji pamięci
            val tmp = previousLumaSample
            previousLumaSample = currentLumaSample
            currentLumaSample = tmp
            hasPreviousSample = true
        } catch (t: Throwable) {
            Log.w(TAG, "Błąd analizy klatki: ${t.message}")
        } finally {
            image.close()
        }
    }

    fun release() {
        stop()
        cameraExecutor?.shutdown()
        cameraExecutor = null
    }

    companion object {
        private const val TAG = "PresenceDetector"
    }
}
