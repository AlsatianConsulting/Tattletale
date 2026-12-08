package dev.alsatianconsulting.tattletale

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.ImageReader
import android.media.MediaRecorder
import android.os.Handler
import android.os.HandlerThread
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Camera, microphone and body sensors: what an app gets once you allow them.
 * Tattletale captures one frame and three seconds of sound to show their
 * properties, keeps them in memory, and throws them away.
 */
@SuppressLint("MissingPermission")
object CaptureProbes {

    private val camInfo = Info(
        what = "A photo taken by the app itself, with no shutter sound required and nothing saved to your gallery.",
        correlates = "Whatever the camera points at: you, your room, your documents, the people with you.",
        resets = "Revoking camera access; the green dot shows while it is in use.",
        uses = "Camera, video-call and scanning apps.",
        tracking = Tracking.Personal,
        why = "Images of you and your surroundings identify you and where you are.",
    )
    private val micInfo = Info(
        what = "Sound recorded by the app itself.",
        correlates = "Anything said or played near the phone.",
        resets = "Revoking microphone access; the green dot shows while it is in use.",
        uses = "Calls, voice notes, assistants; also ultrasonic beacon tracking in some ad SDKs.",
        tracking = Tracking.Personal,
        why = "Your voice and conversations.",
    )

    suspend fun camera(c: Context): Report {
        val can = Group("With camera access, an app can", listOf(
            item("Take photos and video", "While it is open or running a camera foreground service, without saving anything you can see."),
            item("See your surroundings", "Faces, rooms, documents and screens in front of either camera."),
        ))
        if (!PermissionProbes.granted(c, Manifest.permission.CAMERA)) return Report(listOf(can), "Camera access is off for Tattletale.")
        val cm = c.getSystemService(CameraManager::class.java)
        val id = cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK }
            ?: cm.cameraIdList.firstOrNull() ?: return Report(listOf(can), "No camera.")
        val thread = HandlerThread("tattle-cam").apply { start() }
        val h = Handler(thread.looper)
        val jpeg = withTimeoutOrNull(8000) { captureOne(cm, id, h) }
        thread.quitSafely()
        val items = if (jpeg == null) listOf(item("Frame", "the camera did not answer in 8 s", camInfo)) else {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, o)
            val small = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, BitmapFactory.Options().apply { inSampleSize = 16 })
            var sum = 0L; var n = 0
            if (small != null) for (y in 0 until small.height step 2) for (x in 0 until small.width step 2) {
                val p = small.getPixel(x, y); sum += ((p shr 16 and 0xFF) + (p shr 8 and 0xFF) + (p and 0xFF)) / 3; n++
            }
            listOf(
                item("Frame taken from camera $id", "${o.outWidth} × ${o.outHeight}, %,d bytes JPEG".format(jpeg.size), camInfo),
                item("Average brightness", if (n > 0) "${sum * 100 / (n * 255)} %" else "—", camInfo),
                item("Kept", "Nowhere: the frame was discarded after measuring it.", camInfo),
            )
        }
        return Report(listOf(Group("Just now", items), can))
    }

    private suspend fun captureOne(cm: CameraManager, id: String, h: Handler): ByteArray? = suspendCancellableCoroutine { cont ->
        val size = cm.getCameraCharacteristics(id).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            ?.getOutputSizes(ImageFormat.JPEG)?.maxByOrNull { it.width * it.height }
        if (size == null) { cont.resume(null); return@suspendCancellableCoroutine }
        val reader = ImageReader.newInstance(size.width, size.height, ImageFormat.JPEG, 1)
        var device: CameraDevice? = null
        fun finish(b: ByteArray?) { runCatching { device?.close() }; runCatching { reader.close() }; if (cont.isActive) cont.resume(b) }
        reader.setOnImageAvailableListener({ r ->
            r.acquireLatestImage()?.use { img -> val buf = img.planes[0].buffer; finish(ByteArray(buf.remaining()).also { buf.get(it) }) }
        }, h)
        cm.openCamera(id, object : CameraDevice.StateCallback() {
            override fun onOpened(d: CameraDevice) {
                device = d
                @Suppress("DEPRECATION")
                d.createCaptureSession(listOf(reader.surface), object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(s: CameraCaptureSession) {
                        val req = d.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {
                            addTarget(reader.surface); set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                        }.build()
                        s.capture(req, null, h)
                    }
                    override fun onConfigureFailed(s: CameraCaptureSession) = finish(null)
                }, h)
            }
            override fun onDisconnected(d: CameraDevice) = finish(null)
            override fun onError(d: CameraDevice, e: Int) = finish(null)
        }, h)
        cont.invokeOnCancellation { finish(null) }
    }

    fun microphone(c: Context): Report {
        val can = Group("With microphone access, an app can", listOf(
            item("Record sound", "Conversations, the room, the TV, while it is open or running a microphone foreground service."),
            item("Listen for signals", "Ultrasonic beacons in ads and shops that link a phone to what its owner watches and where they go."),
        ))
        if (!PermissionProbes.granted(c, Manifest.permission.RECORD_AUDIO)) return Report(listOf(can), "Microphone access is off for Tattletale.")
        val rate = 16_000
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min, rate))
        val pcm = ShortArray(rate * 3)
        var got = 0
        try {
            rec.startRecording()
            while (got < pcm.size) { val n = rec.read(pcm, got, minOf(2048, pcm.size - got)); if (n <= 0) break; got += n }
        } finally { runCatching { rec.stop() }; rec.release() }
        val peak = (0 until got).maxOfOrNull { kotlin.math.abs(pcm[it].toInt()) } ?: 0
        val rms = if (got > 0) sqrt((0 until got).sumOf { pcm[it].toDouble() * pcm[it] } / got) else 0.0
        fun db(v: Double) = if (v <= 0) "silence" else "%.1f dBFS".format(20 * log10(v / 32768.0))
        val items = listOf(
            item("Recorded", "%.1f s at 16 kHz".format(got / rate.toDouble()), micInfo),
            item("Loudest moment", db(peak.toDouble()), micInfo),
            item("Average level", db(rms), micInfo),
            item("Kept", "Nowhere: the sound was discarded after measuring it.", micInfo),
        )
        return Report(listOf(Group("Just now, 3 seconds", items), can))
    }

    suspend fun bodySensors(c: Context): Report {
        val sm = c.getSystemService(SensorManager::class.java)
        val hr = sm.getDefaultSensor(Sensor.TYPE_HEART_RATE)
        val info = Info("Heart rate from a sensor on the phone or a connected watch.", "Your body.", "Revoking body sensors.",
            "Fitness apps.", Tracking.Personal, "Health data is sensitive.")
        var bpm: Float? = null
        if (hr != null && PermissionProbes.granted(c, Manifest.permission.BODY_SENSORS)) {
            val l = object : SensorEventListener {
                override fun onSensorChanged(e: SensorEvent) { bpm = e.values[0] }
                override fun onAccuracyChanged(s: Sensor?, a: Int) {}
            }
            sm.registerListener(l, hr, SensorManager.SENSOR_DELAY_NORMAL); delay(5000); sm.unregisterListener(l)
        }
        return Report(listOf(
            Group("Body sensors", listOf(
                item("Heart rate sensor", hr?.name ?: "none on this phone (a watch's arrives through its app or Health Connect)", info),
                item("Reading", bpm?.let { "%.0f bpm".format(it) } ?: if (hr == null) "—" else "no reading in 5 s", info),
            )),
            Group("With body sensor access, an app can", listOf(item("Read heart rate and similar sensors", "While in use; in the background with a further grant."))),
        ))
    }
}
