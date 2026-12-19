package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.rtc.VoiceCallUiState
import com.example.ui.theme.EmergencyRed
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme

private const val PREFS_AGORA = "shuttle_agora_prefs"
private const val KEY_APP_ID = "agora_app_id"
private const val KEY_TEMP_TOKEN = "agora_temp_token"

/**
 * Audio-only 1-on-1 Agora RTC voice call modal for Passenger <-> Driver calls
 * without exposing phone numbers. No video or camera controls.
 */
@Composable
fun VoiceCallControlDialog(
    callState: VoiceCallUiState,
    channelName: String,
    localUid: Int,
    peerName: String,
    onStartCall: (appId: String, token: String?, channelName: String, uid: Int, peerName: String) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onLeaveCall: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShuttleTheme.colors
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS_AGORA, Context.MODE_PRIVATE) }
    var appIdInput by remember {
        mutableStateOf(
            BuildConfig.AGORA_APP_ID.ifBlank { prefs.getString(KEY_APP_ID, "").orEmpty() }
        )
    }
    var tokenInput by remember {
        mutableStateOf(
            BuildConfig.AGORA_TEMP_TOKEN.ifBlank { prefs.getString(KEY_TEMP_TOKEN, "").orEmpty() }
        )
    }
    var micPermissionError by remember { mutableStateOf<String?>(null) }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionError = null
            prefs.edit()
                .putString(KEY_APP_ID, appIdInput.trim())
                .putString(KEY_TEMP_TOKEN, tokenInput.trim())
                .apply()
            onStartCall(appIdInput.trim(), tokenInput.trim().ifBlank { null }, channelName, localUid, peerName)
        } else {
            micPermissionError = "يرجى السماح بصلاحية الميكروفون لإجراء المكالمة الصوتية."
        }
    }

    fun launchWithMicPermission() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            micPermissionError = null
            prefs.edit()
                .putString(KEY_APP_ID, appIdInput.trim())
                .putString(KEY_TEMP_TOKEN, tokenInput.trim())
                .apply()
            onStartCall(appIdInput.trim(), tokenInput.trim().ifBlank { null }, channelName, localUid, peerName)
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val reduceMotion = rememberReduceMotion()
    val pulseScale = if (reduceMotion || !callState.isInCall) {
        1f
    } else {
        val inf = rememberInfiniteTransition(label = "voice_call_pulse")
        val p by inf.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "call_avatar_pulse"
        )
        p
    }

    AlertDialog(
        onDismissRequest = {
            if (!callState.isInCall) onDismiss()
        },
        containerColor = colors.cardSurface,
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(if (callState.remoteJoined) colors.successSoft else colors.blueTint)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhoneInTalk,
                        contentDescription = null,
                        tint = if (callState.remoteJoined) colors.successAccent else colors.accentBlue,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = peerName.ifBlank { "مكالمة صوتية" },
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.headingInk,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = micPermissionError ?: callState.statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (micPermissionError != null || callState.errorMessage != null) colors.errorAccent else colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.blueTintSoft,
                    border = BorderStroke(1.dp, colors.blueBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "مكالمة داخل التطبيق بدون إظهار رقم الهاتف",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.headingInk
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = "Channel: $channelName • UID: $localUid",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                if (!callState.isInCall) {
                    if (BuildConfig.AGORA_APP_ID.isBlank()) {
                        OutlinedTextField(
                            value = appIdInput,
                            onValueChange = { appIdInput = it },
                            label = { Text("Agora App ID (مشروع PvWO9i8_-)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (BuildConfig.AGORA_TEMP_TOKEN.isBlank()) {
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            label = { Text("Temp Token (اختياري للتجربة)") },
                            placeholder = { Text("من Agora Console -> Generate Temp Token") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    // Audio-only controls: Mute/Unmute, Speaker, Leave (no camera/video controls)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            onClick = onToggleMute,
                            shape = RoundedCornerShape(14.dp),
                            color = if (callState.isMuted) colors.errorSoft else colors.blueTintSoft,
                            border = BorderStroke(1.dp, if (callState.isMuted) colors.errorAccent.copy(alpha = 0.45f) else colors.blueBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = if (callState.isMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                                    contentDescription = null,
                                    tint = if (callState.isMuted) colors.errorAccent else colors.accentBlue
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (callState.isMuted) "إلغاء الكتم" else "كتم المايك",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (callState.isMuted) colors.errorAccent else colors.headingInk
                                )
                            }
                        }

                        Surface(
                            onClick = onToggleSpeaker,
                            shape = RoundedCornerShape(14.dp),
                            color = if (callState.isSpeakerOn) colors.blueTint else colors.blueTintSoft,
                            border = BorderStroke(1.dp, if (callState.isSpeakerOn) colors.accentBlue else colors.blueBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = null,
                                    tint = if (callState.isSpeakerOn) colors.accentBlue else colors.headingInk
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (callState.isSpeakerOn) "السماعة مفعلة" else "مكبر الصوت",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.headingInk
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!callState.isInCall) {
                ShuttlePrimaryButton(
                    text = "بدء المكالمة الصوتية",
                    onClick = { launchWithMicPermission() },
                    leadingIcon = Icons.Outlined.Call
                )
            } else {
                Surface(
                    onClick = {
                        onLeaveCall()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = EmergencyRed,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CallEnd,
                            contentDescription = null,
                            tint = PureWhite
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "إنهاء المكالمة",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite
                        )
                    }
                }
            }
        },
        dismissButton = {
            if (!callState.isInCall) {
                TextButton(onClick = onDismiss) {
                    Text("إغلاق", color = colors.textSecondary)
                }
            }
        }
    )
}
