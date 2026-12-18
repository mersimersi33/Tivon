package com.example.recording

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.crash.CrashLogger
import com.example.storage.StorageManagerHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

data class RecordingState(
    val isRecording: Boolean = false,
    val elapsedSeconds: Int = 0,
    val outputFilePath: String? = null,
    val lastCompletedPath: String? = null,
    val errorMessage: String? = null
)

class ScreenRecordService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var videoEncoder: MediaCodec? = null
    private var audioEncoder: MediaCodec? = null
    private var audioRecord: AudioRecord? = null
    private var mediaMuxer: MediaMuxer? = null

    private var currentFile: File? = null
    private var mediaStoreUri: Uri? = null
    private var mediaStorePfd: ParcelFileDescriptor? = null

    private val isCapturing = AtomicBoolean(false)
    private var videoThread: Thread? = null
    private var audioThread: Thread? = null
    private val muxerLock = Object()
    @Volatile
    private var videoTrackIndex = -1
    @Volatile
    private var audioTrackIndex = -1
    @Volatile
    private var muxerStarted = false
    @Volatile
    private var hasAudioTrack = false

    private val timerHandler = Handler(Looper.getMainLooper())
    private var secondsCount = 0
    private val timerRunnable = object : Runnable {
        override fun run() {
            secondsCount++
            _recordingState.value = _recordingState.value.copy(elapsedSeconds = secondsCount)
            timerHandler.postDelayed(this, 1000L)
        }
    }

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopRecordingAndService()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                val titleHint = intent.getStringExtra(EXTRA_TITLE_HINT).orEmpty()
                if (resultCode == Activity.RESULT_OK && resultData != null) {
                    startForegroundNotification()
                    startProjectionCapture(resultCode, resultData, titleHint)
                } else {
                    stopSelf()
                }
            }
            ACTION_STOP -> {
                stopRecordingAndService()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.recording_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.recording_channel_desc)
            }
            nm.createNotificationChannel(channel)
        }

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Tivon Ekran Kaydı")
            .setContentText("Yayın görüntüsü ve dahili ses .mp4 olarak kaydediliyor...")
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startProjectionCapture(resultCode: Int, resultData: Intent, titleHint: String) {
        try {
            val pm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = pm.getMediaProjection(resultCode, resultData)
            if (projection == null) {
                _recordingState.value = _recordingState.value.copy(
                    isRecording = false,
                    errorMessage = "Ekran kaydı izni alınamadı."
                )
                stopSelf()
                return
            }
            mediaProjection = projection
            projection.registerCallback(projectionCallback, timerHandler)

            val metrics = resources.displayMetrics
            val rawW = metrics.widthPixels
            val rawH = metrics.heightPixels
            val scale = minOf(1280f / maxOf(rawW, rawH).toFloat(), 1f)
            val width = ((rawW * scale).toInt() and 0xFFFE).coerceAtLeast(360)
            val height = ((rawH * scale).toInt() and 0xFFFE).coerceAtLeast(360)
            val density = metrics.densityDpi

            val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safeHint = titleHint.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).trim('_')
            val fileName = if (safeHint.isNotBlank()) "Tivon_${safeHint}_$ts.mp4" else "Tivon_Kayit_$ts.mp4"

            val (muxer, displayPath) = createOutputMuxer(fileName)
            mediaMuxer = muxer

            // 1. Video Encoder (H.264)
            val videoFormat = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 4_500_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, 30)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }
            val vEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            vEncoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = vEncoder.createInputSurface()
            vEncoder.start()
            videoEncoder = vEncoder

            virtualDisplay = projection.createVirtualDisplay(
                "TivonScreenRecord",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                inputSurface,
                null,
                null
            )

            // 2. Internal Playback Audio Capture (Android 10+ AudioPlaybackCaptureConfiguration)
            val canCaptureInternalAudio = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

            hasAudioTrack = false
            if (canCaptureInternalAudio && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val sampleRate = 44100
                val channelConfig = AudioFormat.CHANNEL_IN_STEREO
                val encoding = AudioFormat.ENCODING_PCM_16BIT
                val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding).coerceAtLeast(4096)

                val captureConfig = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .build()

                val audioFormat = AudioFormat.Builder()
                    .setEncoding(encoding)
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelConfig)
                    .build()

                val recorder = AudioRecord.Builder()
                    .setAudioFormat(audioFormat)
                    .setBufferSizeInBytes(minBuf * 2)
                    .setAudioPlaybackCaptureConfig(captureConfig)
                    .build()

                if (recorder.state == AudioRecord.STATE_INITIALIZED) {
                    val aacFormat = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 2).apply {
                        setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                        setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                        setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, minBuf * 2)
                    }
                    val aEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                    aEncoder.configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    aEncoder.start()
                    recorder.startRecording()
                    audioRecord = recorder
                    audioEncoder = aEncoder
                    hasAudioTrack = true
                } else {
                    recorder.release()
                }
            }

            videoTrackIndex = -1
            audioTrackIndex = -1
            muxerStarted = false
            isCapturing.set(true)

            videoThread = Thread({ runVideoEncodeLoop(vEncoder) }, "IpTv-VideoRecord").apply { start() }
            if (hasAudioTrack && audioEncoder != null && audioRecord != null) {
                audioThread = Thread(
                    { runAudioEncodeLoop(audioRecord!!, audioEncoder!!) },
                    "IpTv-AudioRecord"
                ).apply { start() }
            }

            secondsCount = 0
            _recordingState.value = RecordingState(
                isRecording = true,
                elapsedSeconds = 0,
                outputFilePath = displayPath,
                errorMessage = null
            )
            timerHandler.removeCallbacks(timerRunnable)
            timerHandler.postDelayed(timerRunnable, 1000L)
        } catch (e: Exception) {
            CrashLogger.logPlayerError(this, "Dahili sesli ekran kaydı başlatılamadı", e)
            _recordingState.value = RecordingState(
                isRecording = false,
                errorMessage = "Kayıt başlatılamadı: ${e.localizedMessage}"
            )
            cleanupCapture()
            stopSelf()
        }
    }

    private fun createOutputMuxer(fileName: String): Pair<MediaMuxer, String> {
        val dir = StorageManagerHelper.getRecordingsDirectory(this)
        if (StorageManagerHelper.hasAllFilesAccess() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val outFile = File(dir, fileName)
            currentFile = outFile
            return MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4) to outFile.absolutePath
        }

        // Android 10+ MediaStore writes directly into /Movies/Tivon_Kayitlar/
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Tivon_Kayitlar")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
        if (uri != null) {
            val pfd = contentResolver.openFileDescriptor(uri, "rw")
            if (pfd != null) {
                mediaStoreUri = uri
                mediaStorePfd = pfd
                return MediaMuxer(pfd.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4) to
                    "${Environment.DIRECTORY_MOVIES}/Tivon_Kayitlar/$fileName"
            }
        }

        val fallback = File(dir, fileName)
        currentFile = fallback
        return MediaMuxer(fallback.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4) to fallback.absolutePath
    }

    private fun runVideoEncodeLoop(encoder: MediaCodec) {
        val bufferInfo = MediaCodec.BufferInfo()
        val startNs = System.nanoTime()
        while (isCapturing.get()) {
            val outIndex = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
            when {
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(muxerLock) {
                        videoTrackIndex = mediaMuxer?.addTrack(encoder.outputFormat) ?: -1
                        tryStartMuxer()
                    }
                }
                outIndex >= 0 -> {
                    val encodedData = encoder.getOutputBuffer(outIndex)
                    if (encodedData != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        synchronized(muxerLock) {
                            if (muxerStarted && videoTrackIndex >= 0) {
                                encodedData.position(bufferInfo.offset)
                                encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                bufferInfo.presentationTimeUs = (System.nanoTime() - startNs) / 1000L
                                mediaMuxer?.writeSampleData(videoTrackIndex, encodedData, bufferInfo)
                            }
                        }
                    }
                    encoder.releaseOutputBuffer(outIndex, false)
                }
            }
        }
    }

    private fun runAudioEncodeLoop(recorder: AudioRecord, encoder: MediaCodec) {
        val bufferInfo = MediaCodec.BufferInfo()
        val pcmBuffer = ByteArray(4096)
        val startNs = System.nanoTime()

        while (isCapturing.get()) {
            val readBytes = recorder.read(pcmBuffer, 0, pcmBuffer.size)
            if (readBytes > 0) {
                val inIndex = encoder.dequeueInputBuffer(10_000L)
                if (inIndex >= 0) {
                    val inBuf = encoder.getInputBuffer(inIndex)
                    inBuf?.clear()
                    inBuf?.put(pcmBuffer, 0, readBytes)
                    val ptsUs = (System.nanoTime() - startNs) / 1000L
                    encoder.queueInputBuffer(inIndex, 0, readBytes, ptsUs, 0)
                }
            }

            var outIndex = encoder.dequeueOutputBuffer(bufferInfo, 0L)
            while (outIndex >= 0 || outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    synchronized(muxerLock) {
                        audioTrackIndex = mediaMuxer?.addTrack(encoder.outputFormat) ?: -1
                        tryStartMuxer()
                    }
                } else if (outIndex >= 0) {
                    val outBuf = encoder.getOutputBuffer(outIndex)
                    if (outBuf != null && bufferInfo.size > 0 && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        synchronized(muxerLock) {
                            if (muxerStarted && audioTrackIndex >= 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                mediaMuxer?.writeSampleData(audioTrackIndex, outBuf, bufferInfo)
                            }
                        }
                    }
                    encoder.releaseOutputBuffer(outIndex, false)
                }
                outIndex = encoder.dequeueOutputBuffer(bufferInfo, 0L)
            }
        }
    }

    private fun tryStartMuxer() {
        if (muxerStarted) return
        val videoReady = videoTrackIndex >= 0
        val audioReady = !hasAudioTrack || audioTrackIndex >= 0
        if (videoReady && audioReady) {
            mediaMuxer?.start()
            muxerStarted = true
        }
    }

    private fun stopRecordingAndService() {
        timerHandler.removeCallbacks(timerRunnable)
        val savedPath = _recordingState.value.outputFilePath
        cleanupCapture()

        mediaStoreUri?.let { uri ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cv = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                runCatching { contentResolver.update(uri, cv, null, null) }
            }
        }
        mediaStoreUri = null

        currentFile?.let { f ->
            if (f.exists()) {
                MediaScannerConnection.scanFile(this, arrayOf(f.absolutePath), arrayOf("video/mp4"), null)
            }
        }

        _recordingState.value = RecordingState(
            isRecording = false,
            elapsedSeconds = 0,
            outputFilePath = null,
            lastCompletedPath = savedPath
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun cleanupCapture() {
        isCapturing.set(false)
        runCatching { videoThread?.join(800L) }
        runCatching { audioThread?.join(800L) }
        videoThread = null
        audioThread = null

        runCatching { videoEncoder?.stop() }
        runCatching { videoEncoder?.release() }
        videoEncoder = null

        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null

        runCatching { audioEncoder?.stop() }
        runCatching { audioEncoder?.release() }
        audioEncoder = null

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null

        synchronized(muxerLock) {
            if (muxerStarted) {
                runCatching { mediaMuxer?.stop() }
            }
            runCatching { mediaMuxer?.release() }
            mediaMuxer = null
            muxerStarted = false
        }

        runCatching { mediaStorePfd?.close() }
        mediaStorePfd = null

        runCatching { mediaProjection?.unregisterCallback(projectionCallback) }
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
    }

    override fun onDestroy() {
        timerHandler.removeCallbacks(timerRunnable)
        cleanupCapture()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "iptv_recording_channel"
        private const val NOTIFICATION_ID = 7001

        const val ACTION_START = "com.example.recording.START"
        const val ACTION_STOP = "com.example.recording.STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_TITLE_HINT = "title_hint"

        private val _recordingState = MutableStateFlow(RecordingState())
        val recordingState: StateFlow<RecordingState> = _recordingState.asStateFlow()

        fun startRecording(context: Context, resultCode: Int, data: Intent, titleHint: String) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putExtra(EXTRA_TITLE_HINT, titleHint)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopRecording(context: Context) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun clearMessages() {
            _recordingState.value = _recordingState.value.copy(
                lastCompletedPath = null,
                errorMessage = null
            )
        }
    }
}
