package com.diamantes_lab.dyna_notch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Built-in screen recorder (MediaProjection + MediaRecorder). The video is saved to
 * Movies/DynaNotch and the running recording is shown on the island as a Screen recording activity.
 * Audio is microphone only (internal audio capture is not implemented).
 */
class ScreenRecordService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var recorder: MediaRecorder? = null
    private var display: VirtualDisplay? = null
    private var outputPfd: ParcelFileDescriptor? = null
    private var outputUri: android.net.Uri? = null
    private var outputFile: File? = null
    private var startedAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRecording(true)
                stopSelf()
            }

            ACTION_START -> {
                // Must enter the foreground within seconds of startForegroundService().
                startForegroundCompat()
                val code = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                @Suppress("DEPRECATION")
                val data = intent.getParcelableExtra<Intent>(EXTRA_DATA)
                if (data == null || recording.value) {
                    if (!recording.value) stopSelf()
                } else {
                    startRecording(code, data)
                }
            }

            else -> if (!recording.value) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startRecording(resultCode: Int, data: Intent) {
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val proj = manager.getMediaProjection(resultCode, data)
                ?: throw IllegalStateException("Screen capture permission was not granted")
            projection = proj
            // Required on Android 14+ before creating a VirtualDisplay.
            proj.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    mainHandler.post {
                        stopRecording(true)
                        stopSelf()
                    }
                }
            }, mainHandler)

            val prefs = getSharedPreferences(IslandEventContract.PREFS_NAME, MODE_PRIVATE)
            val longTarget = when (prefs.getInt(PREF_RES, RES_720)) {
                RES_1080 -> 1920
                RES_NATIVE -> Int.MAX_VALUE
                else -> 1280
            }
            val fps = if (prefs.getInt(PREF_FPS, 30) >= 60) 60 else 30
            val bitrate = when (prefs.getInt(PREF_QUALITY, QUALITY_HIGH)) {
                QUALITY_STANDARD -> 6_000_000
                QUALITY_MAX -> 24_000_000
                else -> 12_000_000
            }
            val wantAudio = prefs.getInt(PREF_AUDIO, AUDIO_OFF) == AUDIO_MIC &&
                    checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED

            val metrics = resources.displayMetrics
            val longSide = maxOf(metrics.widthPixels, metrics.heightPixels).toFloat()
            val scale = minOf(1f, longTarget / longSide)
            val width = even((metrics.widthPixels * scale).toInt())
            val height = even((metrics.heightPixels * scale).toInt())

            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(this) else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            if (wantAudio) rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (wantAudio) {
                rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                rec.setAudioEncodingBitRate(128_000)
                rec.setAudioSamplingRate(44_100)
            }
            rec.setVideoSize(width, height)
            rec.setVideoFrameRate(fps)
            rec.setVideoEncodingBitRate(bitrate)
            openOutput(rec)
            rec.prepare()
            recorder = rec

            display = proj.createVirtualDisplay(
                "DynaNotchRecorder",
                width,
                height,
                metrics.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                rec.surface,
                null,
                null
            )
            rec.start()

            startedAt = System.currentTimeMillis()
            recording.value = true
            sendIslandUpdate()
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start recording", e)
            toast("Couldn't start recording: ${e.javaClass.simpleName} ${e.message.orEmpty()}".take(120))
            stopRecording(false)
            stopSelf()
        }
    }

    private fun openOutput(rec: MediaRecorder) {
        val name = "DynaNotch_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/DynaNotch")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore insert failed")
            outputUri = uri
            val pfd = contentResolver.openFileDescriptor(uri, "w")
                ?: throw IllegalStateException("Cannot open output")
            outputPfd = pfd
            rec.setOutputFile(pfd.fileDescriptor)
        } else {
            val dir = getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: filesDir
            dir.mkdirs()
            val file = File(dir, name)
            outputFile = file
            rec.setOutputFile(file.absolutePath)
        }
    }

    private fun stopRecording(save: Boolean) {
        val wasRecording = recording.value
        recording.value = false

        var stopped = false
        try {
            recorder?.stop()
            stopped = true
        } catch (_: RuntimeException) {
            // Stopped too quickly: nothing valid was written.
        }
        try { recorder?.reset() } catch (_: Exception) {}
        try { recorder?.release() } catch (_: Exception) {}
        recorder = null

        try { display?.release() } catch (_: Exception) {}
        display = null
        try { projection?.stop() } catch (_: Exception) {}
        projection = null

        try { outputPfd?.close() } catch (_: Exception) {}
        outputPfd = null

        val uri = outputUri
        if (uri != null) {
            try {
                if (stopped && save) {
                    val values = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                    contentResolver.update(uri, values, null, null)
                } else {
                    contentResolver.delete(uri, null, null)
                }
            } catch (_: Exception) {}
        }
        outputUri = null
        val file = outputFile
        if (file != null && !(stopped && save)) file.delete()
        outputFile = null

        sendIslandRemove()
        stopForegroundCompat()
        if (wasRecording) {
            toast(if (stopped && save) "Recording saved to Movies/DynaNotch" else "Recording discarded")
        }
    }

    override fun onDestroy() {
        if (recording.value) stopRecording(true)
        super.onDestroy()
    }

    // ---------------------------------------------------------------- island

    private fun sendIslandUpdate() {
        val now = System.currentTimeMillis()
        sendBroadcast(
            Intent(IslandEventContract.ACTION_ACTIVITY_UPDATE).apply {
                setPackage(packageName)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, ISLAND_ID)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_TYPE, IslandEventContract.EVENT_SCREEN_RECORDING)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_TITLE, "Screen Recorder")
                putExtra(IslandEventContract.EXTRA_ACTIVITY_SUBTITLE, "")
                putExtra(IslandEventContract.EXTRA_ACTIVITY_DESCRIPTION, "")
                putExtra(IslandEventContract.EXTRA_ACTIVITY_PROGRESS, 0f)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_INDETERMINATE, true)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_STARTED_AT, startedAt)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_UPDATED_AT, now)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_PRIORITY, 98)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ONGOING, true)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_STATE, IslandEventContract.STATE_ACTIVE)
            }
        )
    }

    private fun sendIslandRemove() {
        sendBroadcast(
            Intent(IslandEventContract.ACTION_ACTIVITY_REMOVE).apply {
                setPackage(packageName)
                putExtra(IslandEventContract.EXTRA_ACTIVITY_ID, ISLAND_ID)
            }
        )
    }

    // ---------------------------------------------------------- notification

    private fun buildNotification(): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Recorder", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenRecordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        // Wording avoids "screen recording" so the notification detector doesn't add a second island item.
        builder
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("Dyna-Notch recorder")
            .setContentText("Capturing the display. Tap Stop to finish.")
            .setOngoing(true)
        @Suppress("DEPRECATION")
        builder.addAction(android.R.drawable.ic_media_pause, "Stop", stop)
        return builder.build()
    }

    private fun startForegroundCompat() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    private fun toast(text: String) {
        mainHandler.post { Toast.makeText(applicationContext, text, Toast.LENGTH_SHORT).show() }
    }

    private fun even(value: Int): Int = (value.coerceAtLeast(2)) and 1.inv()

    companion object {
        private const val TAG = "ScreenRecordService"
        private const val CHANNEL_ID = "dyna_notch_recorder"
        private const val NOTIFICATION_ID = 4711
        private const val ISLAND_ID = "builtin:screen_recording"

        const val ACTION_START = "com.diamantes_lab.dyna_notch.SCREENREC_START"
        const val ACTION_STOP = "com.diamantes_lab.dyna_notch.SCREENREC_STOP"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_DATA = "projection_data"

        // Settings (stored in the app preferences).
        const val PREF_RES = "screenrec_res"
        const val PREF_FPS = "screenrec_fps"
        const val PREF_QUALITY = "screenrec_quality"
        const val PREF_AUDIO = "screenrec_audio"
        const val PREF_MODE = "screenrec_mode"
        const val MODE_BUILTIN = 0
        const val MODE_PHONE = 1

        const val RES_720 = 0
        const val RES_1080 = 1
        const val RES_NATIVE = 2
        const val QUALITY_STANDARD = 0
        const val QUALITY_HIGH = 1
        const val QUALITY_MAX = 2
        const val AUDIO_OFF = 0
        const val AUDIO_MIC = 1

        /** True while a recording is running (observed by the app UI). */
        val recording = MutableStateFlow(false)

        /** True when the service is declared in AndroidManifest.xml (otherwise start does nothing). */
        fun isDeclared(context: Context): Boolean =
            context.packageManager.resolveService(
                Intent(context, ScreenRecordService::class.java), 0
            ) != null

        fun start(context: Context, resultCode: Int, data: Intent) {
            if (!isDeclared(context)) {
                Toast.makeText(
                    context,
                    "Recorder service missing: add ScreenRecordService to AndroidManifest.xml",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA, data)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start recorder service", e)
                Toast.makeText(
                    context,
                    "Recorder failed: ${e.javaClass.simpleName} ${e.message.orEmpty()}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, ScreenRecordService::class.java).setAction(ACTION_STOP)
            )
        }
    }
}
