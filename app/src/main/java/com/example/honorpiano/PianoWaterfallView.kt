package com.example.honorpiano

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View

class PianoWaterfallView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    // 展示 C3 (48) 到 C6 (84)，适合电视大屏清晰辨认琴键与指法数字
    private val minPitch = 48
    private val maxPitch = 84

    private var song: Song? = null
    private var synth: PianoSynthEngine? = null

    var isPlaying: Boolean = false
        private set
    var speedMultiplier: Float = 1.0f
    // 0 = 双手, 1 = 仅右手练习, 2 = 仅左手练习
    var handMode: Int = 0

    private var currentBeat: Float = 0f
    private var lastFrameMs: Long = 0L
    private var nextTriggerIndex: Int = 0
    private var maxBeat: Float = 16f

    private val bgPaint = Paint().apply { color = Color.parseColor("#080B12") }
    private val laneLinePaint = Paint().apply {
        color = Color.parseColor("#161E2E")
        strokeWidth = 2f
    }
    private val beatLinePaint = Paint().apply {
        color = Color.parseColor("#1E293B")
        strokeWidth = 2f
    }
    private val rightNotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F97316") }
    private val leftNotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8") }
    private val mutedNotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#334155") }

    private val noteTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 22f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }

    private val whiteKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F8FAFC") }
    private val blackKeyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
    private val activeRightWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FB923C") }
    private val activeLeftWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8") }
    private val activeBlackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FACC15") }

    private val keyBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334155")
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }
    private val keyLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334155")
        textSize = 18f
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val strikeLinePaint = Paint().apply {
        color = Color.parseColor("#22C55E")
        strokeWidth = 5f
    }

    fun loadSong(s: Song, synthEngine: PianoSynthEngine) {
        song = s
        synth = synthEngine
        maxBeat = (s.notes.maxOfOrNull { it.startBeat + it.durationBeats } ?: 16f) + 2f
        restart()
    }

    fun restart() {
        currentBeat = 0f
        nextTriggerIndex = 0
        lastFrameMs = SystemClock.elapsedRealtime()
        isPlaying = true
        postInvalidateOnAnimation()
    }

    fun togglePlayPause(): Boolean {
        isPlaying = !isPlaying
        if (isPlaying) {
            lastFrameMs = SystemClock.elapsedRealtime()
            postInvalidateOnAnimation()
        }
        return isPlaying
    }

    private fun isBlackKey(pitch: Int): Boolean = when (pitch % 12) {
        1, 3, 6, 8, 10 -> true
        else -> false
    }

    private fun pitchToJianpu(pitch: Int): String {
        val map = mapOf(
            0 to "1", 1 to "#1", 2 to "2", 3 to "#2", 4 to "3",
            5 to "4", 6 to "#4", 7 to "5", 8 to "#5", 9 to "6", 10 to "#6", 11 to "7"
        )
        return map[pitch % 12] ?: ""
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val currentSong = song ?: return
        val now = SystemClock.elapsedRealtime()
        if (isPlaying) {
            val dtSec = ((now - lastFrameMs).coerceIn(0L, 100L)) / 1000f
            val beatsPerSec = (currentSong.bpm / 60f) * speedMultiplier
            currentBeat += dtSec * beatsPerSec
            if (currentBeat > maxBeat) {
                isPlaying = false
            }
        }
        lastFrameMs = now

        val keyboardHeight = h * 0.28f
        val waterfallBottom = h - keyboardHeight
        val pixelsPerBeat = waterfallBottom / 6.5f // 屏幕上同时显示未来 6.5 拍的音符块

        // 计算每个琴键的水平位置
        val whiteNotes = (minPitch..maxPitch).filter { !isBlackKey(it) }
        val whiteW = w / whiteNotes.size
        val keyRects = HashMap<Int, RectF>()

        whiteNotes.forEachIndexed { idx, p ->
            val left = idx * whiteW
            keyRects[p] = RectF(left, waterfallBottom, left + whiteW, h)
            canvas.drawLine(left, 0f, left, waterfallBottom, laneLinePaint)
        }
        val blackW = whiteW * 0.62f
        val blackH = keyboardHeight * 0.62f
        for (p in minPitch..maxPitch) {
            if (!isBlackKey(p)) continue
            val prev = keyRects[p - 1] ?: continue
            val left = prev.right - blackW / 2f
            keyRects[p] = RectF(left, waterfallBottom, left + blackW, waterfallBottom + blackH)
        }

        // 画小节横线
        val startBeatGrid = currentBeat.toInt()
        val endBeatGrid = (currentBeat + 7f).toInt()
        for (b in startBeatGrid..endBeatGrid) {
            val y = waterfallBottom - (b - currentBeat) * pixelsPerBeat
            if (y in 0f..waterfallBottom) {
                canvas.drawLine(0f, y, w, y, beatLinePaint)
            }
        }

        // 触发到达底线的音符发声
        val notes = currentSong.notes
        while (nextTriggerIndex < notes.size && notes[nextTriggerIndex].startBeat <= currentBeat) {
            val ev = notes[nextTriggerIndex]
            nextTriggerIndex++
            if (isPlaying) {
                val shouldPlay = when (handMode) {
                    1 -> ev.hand == 0
                    2 -> ev.hand == 1
                    else -> true
                }
                if (shouldPlay) {
                    val durSec = (ev.durationBeats * 60f) / (currentSong.bpm * speedMultiplier)
                    synth?.playNote(ev.pitch, durSec, if (ev.hand == 0) 0.78f else 0.52f)
                }
            }
        }

        // 统计当前正落到琴键上的激活音符
        val activeHands = HashMap<Int, Int>()

        // 绘制下落音符块（带指法与简谱提示）
        for (ev in notes) {
            val noteEnd = ev.startBeat + ev.durationBeats
            if (noteEnd < currentBeat - 0.1f) continue
            if (ev.startBeat > currentBeat + 7.2f) break

            val kRect = keyRects[ev.pitch.coerceIn(minPitch, maxPitch)] ?: continue
            val bottomY = waterfallBottom - (ev.startBeat - currentBeat) * pixelsPerBeat
            val topY = waterfallBottom - (noteEnd - currentBeat) * pixelsPerBeat

            if (ev.startBeat <= currentBeat && noteEnd >= currentBeat) {
                activeHands[ev.pitch] = ev.hand
            }

            val isMuted = (handMode == 1 && ev.hand == 1) || (handMode == 2 && ev.hand == 0)
            val paint = when {
                isMuted -> mutedNotePaint
                ev.hand == 0 -> rightNotePaint
                else -> leftNotePaint
            }

            val drawRect = RectF(kRect.left + 3f, topY, kRect.right - 3f, bottomY.coerceAtMost(waterfallBottom))
            if (drawRect.bottom > drawRect.top) {
                canvas.drawRoundRect(drawRect, 10f, 10f, paint)
                if (drawRect.height() >= 28f && !isMuted) {
                    val label = "${ev.finger}指"
                    canvas.drawText(label, drawRect.centerX(), drawRect.bottom - 8f, noteTextPaint)
                }
            }
        }

        // 绿色的落键基准线
        canvas.drawLine(0f, waterfallBottom, w, waterfallBottom, strikeLinePaint)

        // 绘制底部钢琴白键
        for (p in whiteNotes) {
            val r = keyRects[p] ?: continue
            val activeHand = activeHands[p]
            val pPaint = when (activeHand) {
                0 -> activeRightWhitePaint
                1 -> activeLeftWhitePaint
                else -> whiteKeyPaint
            }
            canvas.drawRect(r, pPaint)
            canvas.drawRect(r, keyBorderPaint)

            val label = if (p == 60) "中央C" else pitchToJianpu(p)
            canvas.drawText(label, r.centerX(), r.bottom - 14f, keyLabelPaint)
        }

        // 绘制底部钢琴黑键
        for (p in minPitch..maxPitch) {
            if (!isBlackKey(p)) continue
            val r = keyRects[p] ?: continue
            val pPaint = if (activeHands.containsKey(p)) activeBlackPaint else blackKeyPaint
            canvas.drawRoundRect(r, 6f, 6f, pPaint)
        }

        if (isPlaying) {
            postInvalidateOnAnimation()
        }
    }
}
