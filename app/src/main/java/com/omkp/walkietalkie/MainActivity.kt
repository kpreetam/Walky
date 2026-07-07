package com.omkp.walkietalkie

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : AppCompatActivity() {

    companion object {
        private const val PORT = 50005
        private const val SAMPLE_RATE = 16000
    }

    private lateinit var ipEditText: EditText
    private lateinit var statusText: TextView
    private lateinit var talkButton: Button
    private lateinit var audioManager: AudioManager

    private var receiveSocket: DatagramSocket? = null
    private var sendSocket: DatagramSocket? = null
    private val isReceiving = AtomicBoolean(false)
    private val isSending = AtomicBoolean(false)

    private val recordBufSize: Int by lazy {
        AudioRecord.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)
    }
    private val playBufSize: Int by lazy {
        AudioTrack.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        ipEditText = findViewById(R.id.ipEditText)
        statusText = findViewById(R.id.statusText)
        talkButton = findViewById(R.id.talkButton)
        audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION

        requestMicPermission()

        talkButton.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> startTalking()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> stopTalking()
            }
            true
        }

        startListening()
    }

    private fun requestMicPermission() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
    }

    private fun hasMicPermission(): Boolean =
        ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    // Listens for incoming audio packets and plays them, runs for the lifetime of the app
    private fun startListening() {
        if (isReceiving.get()) return
        isReceiving.set(true)
        Thread {
            var audioTrack: AudioTrack? = null
            try {
                receiveSocket = DatagramSocket(PORT)
                audioTrack = AudioTrack(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build(),
                    playBufSize,
                    AudioTrack.MODE_STREAM,
                    AudioManager.AUDIO_SESSION_ID_GENERATE
                )
                audioTrack.play()
                val buffer = ByteArray(playBufSize)
                while (isReceiving.get()) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    receiveSocket?.receive(packet) // blocks until data arrives
                    audioTrack.write(packet.data, 0, packet.length)
                    runOnUiThread {
                        if (!isSending.get()) statusText.text = "Receiving..."
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { statusText.text = "Listen stopped: ${e.message}" }
            } finally {
                audioTrack?.stop()
                audioTrack?.release()
            }
        }.start()
    }

    private fun startTalking() {
        if (!hasMicPermission()) {
            statusText.text = "Microphone permission needed"
            requestMicPermission()
            return
        }
        val ip = ipEditText.text.toString().trim()
        if (ip.isEmpty()) {
            statusText.text = "Enter the other phone's IP first"
            return
        }
        if (isSending.get()) return
        isSending.set(true)
        runOnUiThread { statusText.text = "Talking..." }

        Thread {
            var audioRecord: AudioRecord? = null
            try {
                val address = InetAddress.getByName(ip)
                sendSocket = DatagramSocket()
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    recordBufSize
                )
                val buffer = ByteArray(recordBufSize)
                audioRecord.startRecording()
                while (isSending.get()) {
                    val read = audioRecord.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        sendSocket?.send(DatagramPacket(buffer, read, address, PORT))
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { statusText.text = "Talk error: ${e.message}" }
            } finally {
                audioRecord?.stop()
                audioRecord?.release()
                sendSocket?.close()
            }
        }.start()
    }

    private fun stopTalking() {
        isSending.set(false)
        runOnUiThread { statusText.text = "Idle" }
    }

    override fun onDestroy() {
        super.onDestroy()
        isReceiving.set(false)
        isSending.set(false)
        receiveSocket?.close()
        sendSocket?.close()
    }
}
