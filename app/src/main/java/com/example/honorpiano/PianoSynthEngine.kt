package com.example.honorpiano

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * 零外部音频文件依赖的实时钢琴泛音合成器
 * 通过基频 + 2/3/4次泛音 + 指数包络衰减模拟清脆钢琴音色
 */
class PianoSynthEngine {

    private val sampleRate = 22050
    private val waveCache = ConcurrentHashMap<Int, ShortArray>()

    fun playNote(pitch: Int, durationSec: Float, volume: Float = 0.7f) {
        Thread {
            try {
                val pcm = getOrBuildPcm(pitch, durationSec.coerceIn(0.18f, 2.2f), volume)
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufSize = maxOf(minBuf, pcm.size * 2)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufSize)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((durationSec * 1000).toLong().coerceIn(200L, 2500L) + 120L)
                track.stop()
                track.release()
            } catch (_: Throwable) {
            }
        }.start()
    }

    private fun getOrBuildPcm(pitch: Int, durationSec: Float, volume: Float): ShortArray {
        val quantDur = ((durationSec * 10).toInt()).coerceIn(2, 22)
        val key = (pitch shl 8) or quantDur
        waveCache[key]?.let { return it }

        val realDur = quantDur / 10f
        val totalSamples = (sampleRate * realDur).toInt()
        val freq = 440.0 * 2.0.pow((pitch - 69) / 12.0)
        val out = ShortArray(totalSamples)

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            // 钢琴音色包络：瞬时起音 + 自然指数衰减 + 尾部防爆音淡出
            val attack = (t / 0.008).coerceAtMost(1.0)
            val decay = exp(-3.2 * t / realDur)
            val release = if (i > totalSamples - 400) ((totalSamples - i) / 400.0).coerceAtLeast(0.0) else 1.0
            val env = attack * decay * release

            val w = 2.0 * PI * freq * t
            val wave = 0.62 * sin(w) +
                0.24 * sin(2.0 * w) * exp(-2.0 * t) +
                0.10 * sin(3.0 * w) * exp(-4.0 * t) +
                0.04 * sin(4.0 * w) * exp(-6.0 * t)

            val sample = (wave * env * volume * 26000.0).toInt().coerceIn(-32767, 32767)
            out[i] = sample.toShort()
        }

        if (waveCache.size < 180) {
            waveCache[key] = out
        }
        return out
    }
}
