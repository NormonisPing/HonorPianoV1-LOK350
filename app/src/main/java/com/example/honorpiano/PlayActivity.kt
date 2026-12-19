package com.example.honorpiano

import android.os.Bundle
import android.view.KeyEvent
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class PlayActivity : AppCompatActivity() {

    private lateinit var waterfallView: PianoWaterfallView
    private lateinit var btnSpeed: Button
    private lateinit var btnHand: Button
    private val synthEngine = PianoSynthEngine()

    private val speeds = floatArrayOf(1.0f, 0.75f, 0.5f)
    private var speedIndex = 0
    private var handMode = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_play)

        val songId = intent.getStringExtra("song_id") ?: return finish()
        val allSongs = SongRepository.getCustomSongs(this) + SongRepository.getAllBuiltInSongs(this)
        val song = allSongs.find { it.id == songId } ?: return finish()

        findViewById<TextView>(R.id.tv_song_info).text =
            "${song.title} · ${song.artist} (${song.key})"

        waterfallView = findViewById(R.id.waterfall_view)
        btnSpeed = findViewById(R.id.btn_speed)
        btnHand = findViewById(R.id.btn_hand)

        findViewById<Button>(R.id.btn_play_pause).setOnClickListener {
            waterfallView.togglePlayPause()
        }
        findViewById<Button>(R.id.btn_restart).setOnClickListener {
            waterfallView.restart()
        }
        btnSpeed.setOnClickListener {
            speedIndex = (speedIndex + 1) % speeds.size
            val sp = speeds[speedIndex]
            waterfallView.speedMultiplier = sp
            btnSpeed.text = "速度: ${sp}x"
        }
        btnHand.setOnClickListener {
            handMode = (handMode + 1) % 3
            waterfallView.handMode = handMode
            btnHand.text = when (handMode) {
                1 -> "声部: 仅右手"
                2 -> "声部: 仅左手"
                else -> "声部: 双手"
            }
        }
        findViewById<Button>(R.id.btn_back_list).setOnClickListener {
            finish()
        }

        waterfallView.loadSong(song, synthEngine)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            waterfallView.togglePlayPause()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
