package com.localreceiver.screenshare

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpTransceiver
import org.webrtc.ScreenCapturerAndroid
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper

class WebRtcScreenSender(
    private val context: Context,
    private val pairing: PairingInfo,
    private val resultCode: Int,
    private val mediaProjectionData: Intent,
    private val onRemoteStop: (() -> Unit)? = null
) {
    private val client = OkHttpClient()
    private val eglBase = EglBase.create()
    private var socket: WebSocket? = null
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var capturer: ScreenCapturerAndroid? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var offerStarted = false

    fun start() {
        Log.d(TAG, "start sender wsUrl=${pairing.wsUrl} session=${pairing.sessionId}")
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context)
                .createInitializationOptions()
        )

        val encoderFactory = DefaultVideoEncoderFactory(
            eglBase.eglBaseContext,
            true,
            true
        )
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(encoderFactory)
            .createPeerConnectionFactory()

        socket = client.newWebSocket(
            Request.Builder().url(pairing.wsUrl).build(),
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    Log.d(TAG, "websocket open")
                    send(
                        JSONObject()
                            .put("type", "join")
                            .put("role", "sender")
                            .put("sessionId", pairing.sessionId)
                            .put("token", pairing.token)
                    )
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    Log.d(TAG, "websocket message $text")
                    runCatching { handleSignal(JSONObject(text)) }
                        .onFailure { Log.w(TAG, "handle signal failed", it) }
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    Log.e(TAG, "websocket failure ${response?.code}", t)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    Log.d(TAG, "websocket closed code=$code reason=$reason")
                }
            }
        )
    }

    fun stop() {
        Log.d(TAG, "stop sender")
        resetPeerConnection()
        socket?.close(1000, "stopped")
        socket = null
        factory?.dispose()
        factory = null
        eglBase.release()
    }

    private fun resetPeerConnection() {
        runCatching { capturer?.stopCapture() }
            .onFailure { Log.w(TAG, "stop capture failed", it) }
        capturer?.dispose()
        capturer = null
        surfaceTextureHelper?.dispose()
        surfaceTextureHelper = null
        peerConnection?.close()
        peerConnection = null
        offerStarted = false
    }

    private fun startOfferWhenViewerReady() {
        if (offerStarted) return
        offerStarted = true
        createPeerConnection()
        createOffer()
    }

    private fun createPeerConnection() {
        val factory = factory ?: return
        Log.d(TAG, "create peer connection")
        val config = PeerConnection.RTCConfiguration(emptyList()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        peerConnection = factory.createPeerConnection(
            config,
            object : PeerConnection.Observer {
                override fun onIceCandidate(candidate: IceCandidate) {
                    send(
                        JSONObject()
                            .put("type", "candidate")
                            .put("candidate", candidate.toJson())
                    )
                }

                override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit
                override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {
                    Log.d(TAG, "ice state $state")
                }
                override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
                override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) = Unit
                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit
                override fun onAddStream(stream: org.webrtc.MediaStream) = Unit
                override fun onRemoveStream(stream: org.webrtc.MediaStream) = Unit
                override fun onDataChannel(dataChannel: org.webrtc.DataChannel) = Unit
                override fun onRenegotiationNeeded() = Unit
                override fun onAddTrack(receiver: org.webrtc.RtpReceiver, streams: Array<out org.webrtc.MediaStream>) = Unit
            }
        )

        val metrics = currentDisplayMetrics()
        val profile = captureProfile(metrics)
        val helper = SurfaceTextureHelper.create("ScreenCaptureThread", eglBase.eglBaseContext)
        surfaceTextureHelper = helper
        capturer = ScreenCapturerAndroid(mediaProjectionData, object : MediaProjection.Callback() {})

        val videoSource = factory.createVideoSource(true)
        capturer?.initialize(helper, context, videoSource.capturerObserver)
        Log.d(TAG, "start capture ${profile.width}x${profile.height}@${profile.fps}")
        capturer?.startCapture(profile.width, profile.height, profile.fps)

        val videoTrack = factory.createVideoTrack("screen-video", videoSource)
        peerConnection?.addTransceiver(
            videoTrack,
            RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_ONLY)
        )
    }

    private fun createOffer() {
        val pc = peerConnection ?: return
        Log.d(TAG, "create offer")
        pc.createOffer(object : SimpleSdpObserver() {
            override fun onCreateSuccess(description: SessionDescription) {
                pc.setLocalDescription(SimpleSdpObserver(), description)
                send(
                    JSONObject()
                        .put("type", "offer")
                        .put("sdp", description.toJson())
                )
            }

            override fun onCreateFailure(error: String) {
                Log.e(TAG, "offer failed $error")
            }
        }, MediaConstraints())
    }

    private fun handleSignal(message: JSONObject) {
        when (message.optString("type")) {
            "peer-ready" -> {
                startOfferWhenViewerReady()
            }
            "peer-disconnected" -> {
                resetPeerConnection()
            }
            "stop-sharing" -> {
                onRemoteStop?.invoke() ?: stop()
            }
            "answer" -> {
                val sdp = message.getJSONObject("sdp").toSessionDescription()
                peerConnection?.setRemoteDescription(SimpleSdpObserver(), sdp)
            }
            "candidate" -> {
                peerConnection?.addIceCandidate(message.getJSONObject("candidate").toIceCandidate())
            }
        }
    }

    private fun send(json: JSONObject) {
        socket?.send(json.toString())
    }

    private fun currentDisplayMetrics(): DisplayMetrics {
        val manager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        manager.defaultDisplay.getRealMetrics(metrics)
        return metrics
    }

    private fun captureProfile(metrics: DisplayMetrics): CaptureProfile {
        val sourceWidth = metrics.widthPixels.coerceAtLeast(1)
        val sourceHeight = metrics.heightPixels.coerceAtLeast(1)
        val maxLongEdge = when (pairing.quality) {
            QUALITY_SMOOTH -> 960
            QUALITY_HIGH -> 1920
            else -> 1280
        }
        val fps = if (pairing.quality == QUALITY_SMOOTH) 24 else 30
        val longEdge = maxOf(sourceWidth, sourceHeight)
        val scale = minOf(1f, maxLongEdge.toFloat() / longEdge.toFloat())
        val width = even((sourceWidth * scale).toInt())
        val height = even((sourceHeight * scale).toInt())
        return CaptureProfile(width.coerceAtLeast(2), height.coerceAtLeast(2), fps)
    }

    private fun even(value: Int): Int = if (value % 2 == 0) value else value - 1

    private data class CaptureProfile(val width: Int, val height: Int, val fps: Int)
}

private const val TAG = "ScreenShareSender"

private fun IceCandidate.toJson(): JSONObject = JSONObject()
    .put("sdpMid", sdpMid)
    .put("sdpMLineIndex", sdpMLineIndex)
    .put("candidate", sdp)

private fun JSONObject.toIceCandidate(): IceCandidate = IceCandidate(
    getString("sdpMid"),
    getInt("sdpMLineIndex"),
    getString("candidate")
)

private fun SessionDescription.toJson(): JSONObject = JSONObject()
    .put("type", type.canonicalForm())
    .put("sdp", description)

private fun JSONObject.toSessionDescription(): SessionDescription = SessionDescription(
    SessionDescription.Type.fromCanonicalForm(getString("type")),
    getString("sdp")
)

open class SimpleSdpObserver : SdpObserver {
    override fun onCreateSuccess(description: SessionDescription) = Unit
    override fun onSetSuccess() = Unit
    override fun onCreateFailure(error: String) = Unit
    override fun onSetFailure(error: String) = Unit
}
