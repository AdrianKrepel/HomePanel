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
import pl.homepanel.app.data.AppSettings
import pl.homepanel.app.data.SensorStatus
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Monitoruje czujniki tabletu (zbliżeniowy, światła, akcelerometr oraz przednią kamerę)
 * w celu automatycznego wybudzania ekranu po wykryciu obecności przed panelem.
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
    private var previousLumaSample: IntArray? = null
    private var lastCameraCheckMs: Long = 0L

    private var lastLightValue: Float? = null
    private var lastAccelMagnitude: Float? = null
    private var lastWakeEmitMs: Long = 0L

    private var currentSettings: AppSettings = AppSettings()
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

    fun start(owner: LifecycleOwner, settings: AppSettings) {
        lifecycleOwner = owner
        currentSettings = settings
        unregisterSensors()

        if (settings.wakeWithProximity && proximitySensor != null) {
            sensorManager.registerListener(this, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
        if (settings.wakeWithLightSensor && lightSensor != null) {
            sensorManager.registerListener(this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
        if (settings.wakeWithAccelerometer && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        }

        _status.value = _status.value.copy(
            cameraPermissionGranted = hasCameraPermission()
        )

        if (settings.wakeWithCameraMotion && hasFrontCamera && hasCameraPermission()) {
            startCameraMotionDetection(owner)
        } else {
            stopCameraMotionDetection()
        }
    }

    fun updateSettings(settings: AppSettings) {
        val owner = lifecycleOwner
        if (owner != null) {
            start(owner, settings)
        } else {
            currentSettings = settings
        }
    }

    fun setDimmed(dimmed: Boolean) {
        _status.value = _status.value.copy(isDimmed = dimmed)
    }

    fun stop() {
        unregisterSensors()
        stopCameraMotionDetection()
    }

    private fun unregisterSensors() {
        runCatching { sensorManager.unregisterListener(this) }
    }

    private fun emitWake(reason: String) {
        val now = System.currentTimeMillis()
        // Anty-flood: min. 1.5s przerwy między zdarzeniami wybudzenia
        if (now - lastWakeEmitMs < 1500L) return
        lastWakeEmitMs = now
        _status.value = _status.value.copy(lastWakeReason = reason)
        onPresenceDetected(reason)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        when (event.sensor.type) {
            Sensor.TYPE_PROXIMITY -> {
                val distance = event.values[0]
                val maxRange = proximitySensor?.maximumRange ?: 5f
                _status.value = _status.value.copy(lastProximityCm = distance)
                if (distance < maxRange && distance <= 5f) {
                    emitWake("Czujnik zbliżeniowy (${String.format("%.1f", distance)} cm)")
                }
            }

            Sensor.TYPE_LIGHT -> {
                val lux = event.values[0]
                val prev = lastLightValue
                lastLightValue = lux
                _status.value = _status.value.copy(lastLightLux = lux)
                if (prev != null) {
                    val diff = abs(lux - prev)
                    // Wykrycie machnięcia ręką (cień) lub zapalenia światła w pokoju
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

                analysis.setAnalyzer(executor) { image ->
                    analyzeFrame(image)
                }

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
                Log.w(TAG, "Nie udało się uruchomić kamery do wykrywania obecności: ${e.message}")
                cameraActive = false
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun stopCameraMotionDetection() {
        runCatching {
            cameraProvider?.unbindAll()
        }
        cameraActive = false
        previousLumaSample = null
    }

    private fun analyzeFrame(image: ImageProxy) {
        try {
            val now = System.currentTimeMillis()
            // Analiza co ~250ms dla niskiego obciążenia CPU tabletu
            if (now - lastCameraCheckMs < 250L) return
            lastCameraCheckMs = now

            val plane = image.planes[0]
            val buffer = plane.buffer
            val data = ByteArray(buffer.remaining())
            buffer.get(data)

            val step = maxOf(1, data.size / 120)
            val sampleSize = (data.size + step - 1) / step
            val sample = IntArray(sampleSize)
            var idx = 0
            var i = 0
            while (i < data.size && idx < sampleSize) {
                sample[idx++] = data[i].toInt() and 0xFF
                i += step
            }

            val prev = previousLumaSample
            previousLumaSample = sample
            if (prev != null && prev.size == sample.size) {
                var diffSum = 0L
                for (k in sample.indices) {
                    diffSum += abs(sample[k] - prev[k])
                }
                val avgDiff = diffSum.toFloat() / sample.size
                _status.value = _status.value.copy(lastMotionScore = avgDiff)

                if (avgDiff >= currentSettings.cameraSensitivity) {
                    emitWake("Ruch przed kamerą (wynik ${avgDiff.toInt()})")
                }
            }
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
