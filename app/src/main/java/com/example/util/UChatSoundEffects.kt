package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import com.example.R

/**
 * Lightweight subtle UI sound effects for UChat:
 * - Subtle WhatsApp-style pop when sending a message
 * - Distinct airy descending sweep when clearing a chat
 * Respects the device ringer mode (silent/vibrate suppresses playback).
 */
object UChatSoundEffects {
    private val lock = Any()
    private var soundPool: SoundPool? = null
    private var sendSoundId: Int = 0
    private var clearSoundId: Int = 0
    private var sendLoaded: Boolean = false
    private var clearLoaded: Boolean = false

    private fun ensureInitialized(context: Context): SoundPool? {
        synchronized(lock) {
            soundPool?.let { return it }
            val appCtx = context.applicationContext
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = runCatching {
                SoundPool.Builder()
                    .setMaxStreams(3)
                    .setAudioAttributes(attrs)
                    .build()
            }.getOrNull() ?: return null

            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    if (sampleId == sendSoundId) sendLoaded = true
                    if (sampleId == clearSoundId) clearLoaded = true
                }
            }
            sendSoundId = runCatching { pool.load(appCtx, R.raw.sfx_message_send, 1) }.getOrDefault(0)
            clearSoundId = runCatching { pool.load(appCtx, R.raw.sfx_chat_clear, 1) }.getOrDefault(0)
            soundPool = pool
            return pool
        }
    }

    fun preload(context: Context) {
        ensureInitialized(context)
    }

    private fun shouldPlaySound(context: Context): Boolean {
        val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return true
        return am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }

    fun playMessageSend(context: Context) {
        if (!shouldPlaySound(context)) return
        val pool = ensureInitialized(context) ?: return
        if (sendSoundId != 0 && sendLoaded) {
            runCatching { pool.play(sendSoundId, 0.50f, 0.50f, 1, 0, 1.0f) }
        } else {
            // Best-effort quick fallback if sound is still loading on very first send
            runCatching {
                if (sendSoundId != 0) pool.play(sendSoundId, 0.45f, 0.45f, 1, 0, 1.0f)
            }
        }
    }

    fun playChatClear(context: Context) {
        if (!shouldPlaySound(context)) return
        val pool = ensureInitialized(context) ?: return
        if (clearSoundId != 0 && clearLoaded) {
            runCatching { pool.play(clearSoundId, 0.58f, 0.58f, 1, 0, 1.0f) }
        } else {
            runCatching {
                if (clearSoundId != 0) pool.play(clearSoundId, 0.55f, 0.55f, 1, 0, 1.0f)
            }
        }
    }
}
