package com.example.data.rtc

import android.content.Context
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class VoiceCallUiState(
    val isInCall: Boolean = false,
    val isJoined: Boolean = false,
    val remoteJoined: Boolean = false,
    val remoteUid: Int? = null,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val channelName: String = "",
    val localUid: Int = 0,
    val peerName: String = "",
    val errorMessage: String? = null
) {
    val statusText: String
        get() = when {
            errorMessage != null -> errorMessage
            !isInCall -> "جاهز للاتصال"
            !isJoined -> "جاري الاتصال بالقناة الصوتية..."
            remoteJoined -> "متصل الآن • مكالمة صوتية آمنة"
            else -> "في انتظار انضمام الطرف الآخر..."
        }
}

/**
 * Audio-only 1-on-1 Agora RTC voice call manager (Communication profile, no video tracks).
 */
class AgoraVoiceCallManager(context: Context) {

    private val appContext: Context = try { context.applicationContext } catch (_: Exception) { context }
    private var rtcEngine: RtcEngine? = null
    private var activeAppId: String = ""

    private val _callState = MutableStateFlow(VoiceCallUiState())
    val callState: StateFlow<VoiceCallUiState> = _callState.asStateFlow()

    private val eventHandler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
            _callState.update {
                it.copy(
                    isInCall = true,
                    isJoined = true,
                    localUid = uid,
                    channelName = channel ?: it.channelName,
                    errorMessage = null
                )
            }
        }

        override fun onUserJoined(uid: Int, elapsed: Int) {
            _callState.update {
                it.copy(remoteJoined = true, remoteUid = uid, errorMessage = null)
            }
        }

        override fun onUserOffline(uid: Int, reason: Int) {
            _callState.update {
                if (it.remoteUid == uid) {
                    it.copy(remoteJoined = false, remoteUid = null)
                } else {
                    it
                }
            }
        }

        override fun onLeaveChannel(stats: RtcStats?) {
            _callState.update { VoiceCallUiState() }
        }

        override fun onTokenPrivilegeWillExpire(token: String?) {
            _callState.update {
                it.copy(errorMessage = "ستنتهي صلاحية رمز الجلسة (Token) قريباً — يرجى تجديده من الخادم.")
            }
        }

        override fun onError(err: Int) {
            val arabicError = when (err) {
                Constants.ERR_INVALID_APP_ID -> "معرّف Agora App ID غير صالح."
                Constants.ERR_INVALID_TOKEN, Constants.ERR_TOKEN_EXPIRED ->
                    "رمز الجلسة (Temp Token) غير صالح أو منتهي الصلاحية."
                Constants.ERR_NOT_INITIALIZED -> "تعذر تهيئة محرك الصوت."
                else -> "تعذر إتمام المكالمة الصوتية (رمز: $err)."
            }
            _callState.update { it.copy(errorMessage = arabicError) }
        }
    }

    fun startVoiceCall(
        appId: String,
        token: String?,
        channelName: String,
        uid: Int,
        peerName: String
    ) {
        val cleanAppId = appId.trim()
        if (cleanAppId.isBlank()) {
            _callState.update {
                it.copy(
                    isInCall = true,
                    channelName = channelName,
                    localUid = uid,
                    peerName = peerName,
                    errorMessage = "أدخل Agora App ID من لوحة Agora للمتابعة."
                )
            }
            return
        }

        try {
            val safeCtx = try { appContext } catch (_: Exception) { null }
            if (safeCtx == null) {
                _callState.update { it.copy(errorMessage = "تعذر بدء المكالمة: سياق التطبيق غير متاح.") }
                return
            }
            if (rtcEngine == null || activeAppId != cleanAppId) {
                destroyEngineOnly()
                val config = RtcEngineConfig().apply {
                    mContext = safeCtx
                    mAppId = cleanAppId
                    mEventHandler = eventHandler
                }
                rtcEngine = RtcEngine.create(config).apply {
                    setChannelProfile(Constants.CHANNEL_PROFILE_COMMUNICATION)
                    enableAudio()
                    disableVideo()
                    setDefaultAudioRoutetoSpeakerphone(false)
                }
                activeAppId = cleanAppId
            }

            val options = ChannelMediaOptions().apply {
                channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
                clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                publishMicrophoneTrack = true
                publishCameraTrack = false
                autoSubscribeAudio = true
                autoSubscribeVideo = false
            }

            _callState.value = VoiceCallUiState(
                isInCall = true,
                isJoined = false,
                remoteJoined = false,
                isMuted = false,
                isSpeakerOn = false,
                channelName = channelName,
                localUid = uid,
                peerName = peerName,
                errorMessage = null
            )

            val cleanToken = token?.trim()?.takeIf { it.isNotBlank() }
            val result = rtcEngine?.joinChannel(cleanToken, channelName, uid, options) ?: -1
            if (result != 0) {
                _callState.update {
                    it.copy(errorMessage = "تعذر الانضمام للمكالمة الصوتية (رمز: $result).")
                }
            }
        } catch (e: Exception) {
            _callState.update {
                it.copy(
                    isInCall = true,
                    channelName = channelName,
                    localUid = uid,
                    peerName = peerName,
                    errorMessage = "تعذر بدء المكالمة الصوتية: ${e.message ?: "خطأ غير متوقع"}"
                )
            }
        }
    }

    fun toggleMute() {
        val nextMuted = !_callState.value.isMuted
        rtcEngine?.muteLocalAudioStream(nextMuted)
        _callState.update { it.copy(isMuted = nextMuted) }
    }

    fun toggleSpeaker() {
        val nextSpeaker = !_callState.value.isSpeakerOn
        rtcEngine?.setEnableSpeakerphone(nextSpeaker)
        _callState.update { it.copy(isSpeakerOn = nextSpeaker) }
    }

    fun leaveCall() {
        runCatching { rtcEngine?.leaveChannel() }
        _callState.value = VoiceCallUiState()
    }

    private fun destroyEngineOnly() {
        runCatching {
            rtcEngine?.leaveChannel()
            RtcEngine.destroy()
        }
        rtcEngine = null
        activeAppId = ""
    }

    fun destroy() {
        destroyEngineOnly()
        _callState.value = VoiceCallUiState()
    }
}
