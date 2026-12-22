package com.example.game

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.net.Network
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap

/**
 * Offline local Wi-Fi Hotspot voice chat over UDP (port 8889).
 * Host relays 8kHz 16-bit mono PCM 20ms frames between all connected peers.
 */
class VoiceChatManager {

    companion object {
        private const val SAMPLE_RATE = 8000
        private const val FRAME_BYTES = 320 // 20 ms of 8kHz 16-bit mono PCM
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val _isMuted = MutableStateFlow(true)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(true)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

    private val _hasMicPermission = MutableStateFlow(false)
    val hasMicPermission: StateFlow<Boolean> = _hasMicPermission.asStateFlow()

    private var socket: DatagramSocket? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var receiveJob: Job? = null
    private var sendJob: Job? = null

    private var isHostMode: Boolean = false
    private var hostAddress: InetAddress? = null
    private val knownPeers = ConcurrentHashMap<String, InetSocketAddress>()

    fun updateMicPermission(granted: Boolean) {
        _hasMicPermission.value = granted
        if (!granted && !_isMuted.value) {
            _isMuted.value = true
        }
    }

    fun toggleMute(): Boolean {
        if (!_hasMicPermission.value && _isMuted.value) {
            return false // UI should request RECORD_AUDIO permission first
        }
        val next = !_isMuted.value
        _isMuted.value = next
        return true
    }

    fun setMuted(muted: Boolean) {
        if (!muted && !_hasMicPermission.value) return
        _isMuted.value = muted
    }

    fun toggleSpeaker() {
        val next = !_isSpeakerOn.value
        _isSpeakerOn.value = next
        runCatching {
            audioTrack?.setVolume(if (next) 1.0f else 0.0f)
        }
    }

    /** Seed peer IPs from TCP lobby so host can relay immediately. */
    fun updatePeerIps(ips: List<String>) {
        val activeSet = ips.toSet()
        knownPeers.keys.removeAll { it !in activeSet }
        ips.forEach { ip ->
            knownPeers.putIfAbsent(ip, InetSocketAddress(ip, HotspotConstants.UDP_VOICE_PORT))
        }
    }

    fun start(isHost: Boolean, targetHostIp: String, boundNetwork: Network? = null) {
        if (_isActive.value) return
        isHostMode = isHost
        _isActive.value = true

        scope.launch {
            runCatching {
                hostAddress = InetAddress.getByName(targetHostIp)
                val udpSocket = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(HotspotConstants.UDP_VOICE_PORT))
                    soTimeout = 0
                }
                if (boundNetwork != null) {
                    runCatching { boundNetwork.bindSocket(udpSocket) }
                }
                socket = udpSocket

                val minPlayBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(FRAME_BYTES * 4)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build()
                    )
                    .setBufferSizeInBytes(minPlayBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                audioTrack = track
                track.setVolume(if (_isSpeakerOn.value) 1.0f else 0.0f)
                track.play()

                startReceiveLoop(udpSocket, track)
                startCaptureLoop(udpSocket)
            }.onFailure {
                // Gracefully degrade if UDP port busy or audio hardware unavailable
                stop()
            }
        }
    }

    private fun startReceiveLoop(udpSocket: DatagramSocket, track: AudioTrack) {
        receiveJob?.cancel()
        receiveJob = scope.launch {
            val buf = ByteArray(FRAME_BYTES * 2)
            while (isActive && !udpSocket.isClosed) {
                val packet = DatagramPacket(buf, buf.size)
                val ok = runCatching { udpSocket.receive(packet) }.isSuccess
                if (!ok) break
                val len = packet.length
                if (len <= 0) continue

                val senderIp = packet.address.hostAddress ?: continue
                if (isHostMode) {
                    val senderEndpoint = InetSocketAddress(packet.address, packet.port)
                    knownPeers[senderIp] = senderEndpoint
                    // Relay to all other peers
                    knownPeers.forEach { (peerIp, peerEndpoint) ->
                        if (peerIp != senderIp) {
                            runCatching {
                                val relay = DatagramPacket(packet.data, packet.offset, len, peerEndpoint)
                                udpSocket.send(relay)
                            }
                        }
                    }
                }

                if (_isSpeakerOn.value) {
                    runCatching {
                        track.write(packet.data, packet.offset, len, AudioTrack.WRITE_NON_BLOCKING)
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startCaptureLoop(udpSocket: DatagramSocket) {
        sendJob?.cancel()
        sendJob = scope.launch {
            val minRecBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(FRAME_BYTES * 4)

            val pcm = ByteArray(FRAME_BYTES)
            while (isActive && !udpSocket.isClosed) {
                if (_isMuted.value || !_hasMicPermission.value) {
                    releaseRecorder()
                    kotlinx.coroutines.delay(140L)
                    continue
                }

                val recorder = audioRecord ?: runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minRecBuf,
                    ).takeIf { it.state == AudioRecord.STATE_INITIALIZED }?.also {
                        it.startRecording()
                        audioRecord = it
                    }
                }.getOrNull()

                if (recorder == null) {
                    _isMuted.value = true
                    kotlinx.coroutines.delay(200L)
                    continue
                }

                val read = runCatching { recorder.read(pcm, 0, pcm.size) }.getOrDefault(-1)
                if (read > 0 && !_isMuted.value) {
                    if (isHostMode) {
                        knownPeers.values.forEach { endpoint ->
                            runCatching {
                                udpSocket.send(DatagramPacket(pcm, read, endpoint))
                            }
                        }
                    } else {
                        hostAddress?.let { host ->
                            runCatching {
                                udpSocket.send(
                                    DatagramPacket(pcm, read, host, HotspotConstants.UDP_VOICE_PORT)
                                )
                            }
                        }
                    }
                }
            }
            releaseRecorder()
        }
    }

    private fun releaseRecorder() {
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
    }

    fun stop() {
        _isActive.value = false
        _isMuted.value = true
        receiveJob?.cancel()
        sendJob?.cancel()
        receiveJob = null
        sendJob = null
        knownPeers.clear()
        releaseRecorder()
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
        runCatching { socket?.close() }
        socket = null
    }

    fun release() {
        stop()
        scope.cancel()
    }
}
