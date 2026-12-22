package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.model.WeaponClass
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Low-latency procedural PCM sound synthesizer so gunshots, suppressors, reloads,
 * footsteps, hitmarkers, headshots, kill chimes, grenades, and UI clicks sound crisp
 * without shipping bloated audio assets.
 */
class SoundEngine {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var masterVolume: Float = 0.85f

    @Volatile
    var sfxVolume: Float = 0.90f

    @Volatile
    var hitmarkerEnabled: Boolean = true

    private val gunshotCache = mutableMapOf<String, ShortArray>()
    private val fxCache = mutableMapOf<String, ShortArray>()

    init {
        scope.launch {
            prebuildSounds()
        }
    }

    private fun prebuildSounds() {
        gunshotCache["AR_false"] = synthGunshot(durationMs = 155, punchHz = 165f, noiseMix = 0.78f, decay = 22f)
        gunshotCache["AR_true"] = synthGunshot(durationMs = 95, punchHz = 210f, noiseMix = 0.55f, decay = 42f, gain = 0.60f)
        gunshotCache["SMG_false"] = synthGunshot(durationMs = 105, punchHz = 220f, noiseMix = 0.72f, decay = 32f, gain = 0.85f)
        gunshotCache["SMG_true"] = synthGunshot(durationMs = 75, punchHz = 260f, noiseMix = 0.45f, decay = 50f, gain = 0.52f)
        gunshotCache["SHOTGUN_false"] = synthGunshot(durationMs = 260, punchHz = 105f, noiseMix = 0.88f, decay = 13f, gain = 1.0f)
        gunshotCache["SHOTGUN_true"] = synthGunshot(durationMs = 175, punchHz = 135f, noiseMix = 0.65f, decay = 20f, gain = 0.72f)
        gunshotCache["SNIPER_false"] = synthGunshot(durationMs = 310, punchHz = 92f, noiseMix = 0.85f, decay = 10f, gain = 1.0f)
        gunshotCache["SNIPER_true"] = synthGunshot(durationMs = 180, punchHz = 140f, noiseMix = 0.58f, decay = 19f, gain = 0.68f)
        gunshotCache["PISTOL_false"] = synthGunshot(durationMs = 120, punchHz = 200f, noiseMix = 0.70f, decay = 28f, gain = 0.78f)
        gunshotCache["PISTOL_true"] = synthGunshot(durationMs = 80, punchHz = 240f, noiseMix = 0.45f, decay = 46f, gain = 0.50f)

        fxCache["hit"] = synthTone(durationMs = 45, startHz = 1350f, endHz = 780f, gain = 0.55f, noiseMix = 0.25f)
        fxCache["headshot"] = synthHeadshotDink()
        fxCache["kill"] = synthKillChime()
        fxCache["reload_out"] = synthClick(durationMs = 60, freq = 520f, gain = 0.5f)
        fxCache["reload_in"] = synthClick(durationMs = 80, freq = 340f, gain = 0.65f)
        fxCache["reload_rack"] = synthGunshot(durationMs = 110, punchHz = 320f, noiseMix = 0.62f, decay = 28f, gain = 0.52f)
        fxCache["footstep"] = synthFootstep()
        fxCache["grenade_throw"] = synthTone(durationMs = 110, startHz = 320f, endHz = 140f, gain = 0.4f, noiseMix = 0.45f)
        fxCache["grenade_bounce"] = synthClick(durationMs = 45, freq = 980f, gain = 0.35f)
        fxCache["explosion"] = synthExplosion()
        fxCache["ui_click"] = synthClick(durationMs = 35, freq = 880f, gain = 0.32f)
        fxCache["ui_equip"] = synthKillChime(short = true)
    }

    private fun synthGunshot(
        durationMs: Int,
        punchHz: Float,
        noiseMix: Float,
        decay: Float,
        gain: Float = 0.92f
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        val rng = Random(42)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-decay * t)
            val freqDrop = punchHz * exp(-18f * t) + 42f
            val body = sin(2.0 * PI * freqDrop * t).toFloat()
            val white = rng.nextFloat() * 2f - 1f
            lp = lp * 0.62f + white * 0.38f
            val transient = if (t < 0.008f) (1f - t / 0.008f) * 0.7f * white else 0f
            val sample = ((body * (1f - noiseMix) + lp * noiseMix) * env + transient) * gain
            out[i] = (sample.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun synthTone(
        durationMs: Int,
        startHz: Float,
        endHz: Float,
        gain: Float,
        noiseMix: Float
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        val rng = Random(7)
        var phase = 0.0
        for (i in 0 until count) {
            val p = i.toFloat() / count
            val env = (1f - p) * (1f - p)
            val hz = startHz + (endHz - startHz) * p
            phase += 2.0 * PI * hz / sampleRate
            val tone = sin(phase).toFloat()
            val noise = rng.nextFloat() * 2f - 1f
            val s = (tone * (1f - noiseMix) + noise * noiseMix) * env * gain
            out[i] = (s.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun synthHeadshotDink(): ShortArray {
        val count = (sampleRate * 140) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-24f * t)
            val s = (sin(2.0 * PI * 1840.0 * t) * 0.55 + sin(2.0 * PI * 2760.0 * t) * 0.45).toFloat() * env * 0.78f
            out[i] = (s.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun synthKillChime(short: Boolean = false): ShortArray {
        val ms = if (short) 90 else 210
        val count = (sampleRate * ms) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val freq = if (short) {
                if (t < 0.045f) 760f else 1140f
            } else {
                if (t < 0.075f) 620f else if (t < 0.14f) 920f else 1240f
            }
            val env = exp(-14f * t)
            val s = (sin(2.0 * PI * freq * t) * 0.75 + sin(2.0 * PI * freq * 1.5 * t) * 0.25).toFloat() * env * 0.52f
            out[i] = (s.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun synthClick(durationMs: Int, freq: Float, gain: Float): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)
        val rng = Random(13)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-58f * t)
            val s = (sin(2.0 * PI * freq * t).toFloat() * 0.65f + (rng.nextFloat() * 2f - 1f) * 0.35f) * env * gain
            out[i] = (s.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun synthFootstep(): ShortArray {
        val count = (sampleRate * 75) / 1000
        val out = ShortArray(count)
        val rng = Random(99)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-42f * t)
            val w = rng.nextFloat() * 2f - 1f
            lp = lp * 0.80f + w * 0.20f
            val s = (lp * 0.8f + sin(2.0 * PI * 90.0 * t).toFloat() * 0.2f) * env * 0.40f
            out[i] = (s.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun synthExplosion(): ShortArray {
        val count = (sampleRate * 580) / 1000
        val out = ShortArray(count)
        val rng = Random(303)
        var lp = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-5.2f * t)
            val w = rng.nextFloat() * 2f - 1f
            lp = lp * 0.86f + w * 0.14f
            val sub = sin(2.0 * PI * (68f * exp(-4f * t) + 28f) * t).toFloat()
            val s = (sub * 0.55f + lp * 0.65f) * env * 1.0f
            out[i] = (s.coerceIn(-1f, 1f) * 32000).toInt().toShort()
        }
        return out
    }

    private fun playSamples(samples: ShortArray?, scale: Float = 1.0f) {
        if (samples == null) return
        val vol = (masterVolume * sfxVolume * scale).coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        scope.launch {
            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.setVolume(vol)
                track.play()
                val durationMs = (samples.size * 1000L) / sampleRate + 60L
                kotlinx.coroutines.delay(durationMs)
                track.stop()
                track.release()
            }
        }
    }

    fun playGunshot(weaponClass: WeaponClass, suppressed: Boolean, distanceScale: Float = 1.0f) {
        val key = "${weaponClass.name}_$suppressed"
        playSamples(gunshotCache[key], distanceScale.coerceIn(0.12f, 1.0f))
    }

    fun playHitmarker(headshot: Boolean) {
        if (!hitmarkerEnabled) return
        playSamples(fxCache[if (headshot) "headshot" else "hit"], if (headshot) 0.95f else 0.72f)
    }

    fun playKill() = playSamples(fxCache["kill"], 0.85f)
    fun playReloadOut() = playSamples(fxCache["reload_out"], 0.7f)
    fun playReloadIn() = playSamples(fxCache["reload_in"], 0.75f)
    fun playReloadRack() = playSamples(fxCache["reload_rack"], 0.7f)
    fun playFootstep() = playSamples(fxCache["footstep"], 0.35f)
    fun playGrenadeThrow() = playSamples(fxCache["grenade_throw"], 0.65f)
    fun playGrenadeBounce() = playSamples(fxCache["grenade_bounce"], 0.55f)
    fun playExplosion(distanceScale: Float = 1.0f) = playSamples(fxCache["explosion"], distanceScale.coerceIn(0.25f, 1.0f))
    fun playUiClick() = playSamples(fxCache["ui_click"], 0.5f)
    fun playUiEquip() = playSamples(fxCache["ui_equip"], 0.6f)

    fun release() {
        scope.cancel()
    }
}
