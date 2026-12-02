package org.doubao.chess

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * 零依赖音效：代码合成 PCM，用 AudioTrack 播放，不打包任何音频文件。
 */
object Sfx {
    const val CLICK = 1
    const val CAPTURE = 2
    const val CHECK = 3
    const val WIN = 4
    const val LOSE = 5
    const val UNDO = 6

    private const val RATE = 44100
    private var seed = 987654321

    @Volatile
    var enabled = true

    fun play(type: Int) {
        if (!enabled) return
        val pcm = when (type) {
            CLICK -> click()
            CAPTURE -> capture()
            CHECK -> check()
            WIN -> melody(floatArrayOf(523f, 659f, 784f), 0.16f)
            LOSE -> melody(floatArrayOf(392f, 330f, 262f), 0.18f)
            UNDO -> melody(floatArrayOf(440f, 330f), 0.12f)
            else -> click()
        }
        Thread {
            try {
                playRaw(pcm)
            } catch (t: Throwable) {
            }
        }.start()
    }

    private fun rnd(): Double {
        seed = seed * 1103515245 + 12345
        return ((seed shr 16) and 0x7FFF) / 32768.0 - 0.5
    }

    /** 木头落子：短噪声 + 低正弦，快速衰减 */
    private fun click(): ShortArray {
        val n = (RATE * 0.09).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val env = exp(-t * 55.0)
            val s = rnd() * 0.55 * env + sin(2 * PI * 250 * t) * 0.22 * env
            out[i] = clamp(s * 15000)
        }
        return out
    }

    /** 吃子：更闷更重，两声 */
    private fun capture(): ShortArray {
        val n = (RATE * 0.22).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val first = exp(-t * 30.0)
            val second = if (i > RATE * 0.06) exp(-(t - 0.06) * 26.0) else 0.0
            val s = rnd() * 0.4 * first +
                sin(2 * PI * 120 * t) * 0.35 * first +
                sin(2 * PI * 90 * t) * 0.3 * second
            out[i] = clamp(s * 16000)
        }
        return out
    }

    /** 将军：两个短促高音 */
    private fun check(): ShortArray {
        val n = (RATE * 0.4).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val seg1 = if (t < 0.12) sin(2 * PI * 740 * t) * exp(-t * 70.0) else 0.0
            val seg2 = if (t > 0.14 && t < 0.28) sin(2 * PI * 932 * (t - 0.14)) * exp(-(t - 0.14) * 70.0) else 0.0
            out[i] = clamp((seg1 + seg2) * 14000)
        }
        return out
    }

    private fun melody(freqs: FloatArray, perSec: Float): ShortArray {
        val seg = (RATE * perSec).toInt()
        val out = ShortArray(seg * freqs.size)
        for (k in freqs.indices) {
            for (i in 0 until seg) {
                val t = i.toDouble() / RATE
                val env = exp(-t * 8.0) * (1.0 - i.toDouble() / seg * 0.35)
                val s = sin(2 * PI * freqs[k] * t) * 0.5 * env
                out[k * seg + i] = clamp(s * 14000)
            }
        }
        return out
    }

    private fun clamp(v: Double): Short {
        val x = v.toInt().coerceIn(-32768, 32767)
        return x.toShort()
    }

    private fun playRaw(pcm: ShortArray) {
        val bytes = pcm.size * 2
        val track = AudioTrack(
            AudioManager.STREAM_MUSIC,
            RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bytes,
            AudioTrack.MODE_STATIC
        )
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep((pcm.size * 1000L / RATE) + 60L)
        } finally {
            try {
                track.stop()
            } catch (t: Throwable) {
            }
            track.release()
        }
    }
}
