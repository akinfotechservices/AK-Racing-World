package com.example.audio

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lightweight zero-asset audio & haptics synthesizer for arcade racing feedback.
 * Respects player soundEnabled and hapticsEnabled preferences.
 */
class SoundManager(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var hapticsEnabled: Boolean = true

    private val toneGen: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 38)
    } catch (_: Exception) {
        null
    }

    fun playCoin() = playTone(ToneGenerator.TONE_PROP_ACK, 70)
    fun playBoost() = playTone(ToneGenerator.TONE_SUP_PIP, 90)
    fun playFlip() = playTone(ToneGenerator.TONE_PROP_BEEP2, 110)
    fun playStationStop() = playTone(ToneGenerator.TONE_PROP_PROMPT, 160)
    fun playVictory() = playTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 260)
    fun playCrash() {
        playTone(ToneGenerator.TONE_SUP_ERROR, 180)
        vibrate(90L)
    }
    fun playTap() = playTone(ToneGenerator.TONE_PROP_BEEP, 35)

    private fun playTone(tone: Int, durationMs: Int) {
        if (!soundEnabled) return
        scope.launch {
            try {
                toneGen?.startTone(tone, durationMs)
            } catch (_: Exception) {
                // Ignore audio hardware failures on headless/emulated devices
            }
        }
    }

    fun vibrate(durationMs: Long) {
        if (!hapticsEnabled) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(VibratorManager::class.java)
                manager?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(durationMs)
                }
            }
        } catch (_: Exception) {
            // Safe no-op on devices without vibrator
        }
    }
}
