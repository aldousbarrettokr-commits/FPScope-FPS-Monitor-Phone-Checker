package com.example.diagnostics

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

enum class SpeakerChannel {
  LEFT,
  RIGHT,
  BOTH,
}

class PhysicalTestHelpers(private val context: Context) {

  suspend fun playSpeakerTestTone(channel: SpeakerChannel, durationMs: Int = 900) =
    withContext(Dispatchers.IO) {
      val sampleRate = 44100
      val numSamples = (sampleRate * (durationMs / 1000.0)).toInt()
      val stereoSamples = ShortArray(numSamples * 2)
      val freqHz =
        when (channel) {
          SpeakerChannel.LEFT -> 523.25 // C5
          SpeakerChannel.RIGHT -> 659.25 // E5
          SpeakerChannel.BOTH -> 440.0 // A4
        }

      for (i in 0 until numSamples) {
        val env =
          when {
            i < 800 -> i / 800.0
            i > numSamples - 1200 -> (numSamples - i).coerceAtLeast(0) / 1200.0
            else -> 1.0
          }
        val sample = (sin(2.0 * Math.PI * i * freqHz / sampleRate) * 16000.0 * env).toInt().toShort()
        stereoSamples[i * 2] = if (channel == SpeakerChannel.RIGHT) 0 else sample
        stereoSamples[i * 2 + 1] = if (channel == SpeakerChannel.LEFT) 0 else sample
      }

      val attrs =
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_MEDIA)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
      val format =
        AudioFormat.Builder()
          .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
          .setSampleRate(sampleRate)
          .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
          .build()

      val bufferSize = stereoSamples.size * 2
      val track =
        AudioTrack.Builder()
          .setAudioAttributes(attrs)
          .setAudioFormat(format)
          .setBufferSizeInBytes(bufferSize)
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()

      try {
        track.write(stereoSamples, 0, stereoSamples.size)
        track.play()
        kotlinx.coroutines.delay(durationMs.toLong() + 100L)
      } finally {
        runCatching {
          track.stop()
          track.release()
        }
      }
    }

  fun hasVibrator(): Boolean {
    val vibrator = getVibrator()
    return vibrator?.hasVibrator() == true
  }

  fun triggerVibrationPattern(): Boolean {
    val vibrator = getVibrator() ?: return false
    if (!vibrator.hasVibrator()) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val timings = longArrayOf(0, 140, 90, 220, 90, 140)
      val amps = intArrayOf(0, 180, 0, 255, 0, 180)
      vibrator.vibrate(VibrationEffect.createWaveform(timings, amps, -1))
    } else {
      @Suppress("DEPRECATION")
      vibrator.vibrate(longArrayOf(0, 140, 90, 220, 90, 140), -1)
    }
    return true
  }

  @Suppress("DEPRECATION")
  private fun getVibrator(): Vibrator? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
      vm?.defaultVibrator
    } else {
      context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
  }

  fun findFlashCameraId(): String? {
    val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return null
    return runCatching {
        cm.cameraIdList.firstOrNull { id ->
          val chars = cm.getCameraCharacteristics(id)
          val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
          val facing = chars.get(CameraCharacteristics.LENS_FACING)
          hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
        }
          ?: cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
          }
      }
      .getOrNull()
  }

  fun setTorchEnabled(enabled: Boolean): Boolean {
    val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
    val id = findFlashCameraId() ?: return false
    return runCatching {
        cm.setTorchMode(id, enabled)
        true
      }
      .getOrDefault(false)
  }

  fun observeMicrophoneLevelDb(): Flow<Float> =
    flow {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) return@flow

      val sampleRate = 16000
      val minBuf =
        AudioRecord.getMinBufferSize(
          sampleRate,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(2048)

      @Suppress("MissingPermission")
      val recorder =
        AudioRecord(
          MediaRecorder.AudioSource.MIC,
          sampleRate,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
          minBuf,
        )

      if (recorder.state != AudioRecord.STATE_INITIALIZED) {
        recorder.release()
        return@flow
      }

      val buffer = ShortArray(minBuf / 2)
      try {
        recorder.startRecording()
        while (currentCoroutineContext().isActive) {
          val read = recorder.read(buffer, 0, buffer.size)
          if (read > 0) {
            var sumSq = 0.0
            for (i in 0 until read) {
              val s = buffer[i].toDouble()
              sumSq += s * s
            }
            val rms = sqrt(sumSq / read).coerceAtLeast(1.0)
            // Convert 16-bit PCM RMS to approximate positive SPL-style dB scale (0..95 dB)
            val db = (20.0 * log10(rms)).toFloat().coerceIn(0f, 95f)
            emit(db)
          }
        }
      } finally {
        runCatching {
          recorder.stop()
          recorder.release()
        }
      }
    }.flowOn(Dispatchers.IO)
}
