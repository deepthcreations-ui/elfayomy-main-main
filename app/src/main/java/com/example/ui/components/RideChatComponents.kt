package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.RideBooking
import com.example.data.model.RideChatMessage
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.ShuttleTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun RideChatButtonWithBadge(
    label: String,
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "ride_chat_button"
) {
    val colors = ShuttleTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (unreadCount > 0) colors.blueTint else colors.subtleSurface,
        border = BorderStroke(
            1.dp,
            if (unreadCount > 0) colors.accentBlue else colors.blueBorder
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ChatBubbleOutline,
                contentDescription = label,
                tint = colors.accentBlue,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.headingInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (unreadCount > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.errorAccent)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = PureWhite
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideChatModalSheet(
    ride: RideBooking,
    messages: List<RideChatMessage>,
    currentUserId: String,
    isDriver: Boolean,
    peerName: String,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit,
    chatError: String? = null,
    isSending: Boolean = false,
    onRetry: () -> Unit = {},
    onDismissError: () -> Unit = {}
) {
    val colors = ShuttleTheme.colors
    var draftText by remember { mutableStateOf("") }
    var lastAttemptedText by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val cairoTimeFormat = remember {
        SimpleDateFormat("hh:mm a", Locale.forLanguageTag("ar-EG")).apply {
            timeZone = TimeZone.getTimeZone("Africa/Cairo")
        }
    }

    val quickReplies = remember(isDriver) {
        if (isDriver) {
            listOf(
                "أنا وصلت",
                "أنا في الطريق إليك",
                "عند البوابة الآن",
                "ممكن رقم المبنى؟"
            )
        } else {
            listOf(
                "أنت قربت؟",
                "أنت فين دلوقتي؟",
                "أنا نازل حالاً",
                "تمام، في انتظارك"
            )
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun submitDraft() {
        val clean = draftText.trim()
        if (clean.isNotEmpty()) {
            lastAttemptedText = clean
            onSendMessage(clean)
            draftText = ""
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "محادثة مباشرة • $peerName",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.headingInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ride.pickupName} ← ${ride.destinationName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_ride_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "إغلاق المحادثة",
                        tint = colors.headingInk
                    )
                }
            }

            HorizontalDivider(color = colors.borderLight)

            if (!chatError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.errorSoft,
                    border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.3f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("ride_chat_error_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = colors.errorAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = chatError,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.errorAccent,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = {
                                val retryMsg = lastAttemptedText
                                onDismissError()
                                if (!retryMsg.isNullOrBlank()) {
                                    draftText = retryMsg
                                    lastAttemptedText = null
                                } else {
                                    onRetry()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = colors.cardSurface,
                            border = BorderStroke(1.dp, colors.errorAccent.copy(alpha = 0.4f)),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "إعادة المحاولة",
                                    tint = colors.errorAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (!lastAttemptedText.isNullOrBlank()) "استعادة" else "تحديث",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.errorAccent
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 320.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        ShuttleCard(
                            containerColor = colors.subtleSurface,
                            borderColor = colors.borderLight,
                            cornerRadius = 16.dp,
                            padding = 14.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "ابدأ المحادثة مع $peerName بالرسائل السريعة أو بكتابة رسالة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        val isMine = msg.senderId == currentUserId
                        val isPending = msg.id.startsWith("pending_")
                        val timestampText = msg.createdAt?.toDate()?.let { date ->
                            cairoTimeFormat.format(date)
                        } ?: cairoTimeFormat.format(Date())

                        Row(
                            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (isMine) 16.dp else 4.dp,
                                    bottomEnd = if (isMine) 4.dp else 16.dp
                                ),
                                color = if (isMine) {
                                    if (isPending) PrimaryBlue.copy(alpha = 0.78f) else PrimaryBlue
                                } else {
                                    colors.subtleSurface
                                },
                                border = if (isMine) null else BorderStroke(1.dp, colors.borderLight),
                                modifier = Modifier.widthIn(max = 280.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    if (!isMine && msg.senderName.isNotBlank()) {
                                        Text(
                                            text = msg.senderName,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.accentBlue
                                        )
                                    }
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isMine) PureWhite else colors.headingInk
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        if (isPending) {
                                            Icon(
                                                imageVector = Icons.Outlined.Schedule,
                                                contentDescription = "جاري الإرسال",
                                                tint = PureWhite.copy(alpha = 0.85f),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "جاري الإرسال...",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PureWhite.copy(alpha = 0.85f)
                                            )
                                        } else {
                                            Text(
                                                text = timestampText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isMine) PureWhite.copy(alpha = 0.78f) else colors.textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Replies Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                quickReplies.forEach { reply ->
                    Surface(
                        onClick = {
                            lastAttemptedText = reply
                            onSendMessage(reply)
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = colors.blueTintSoft,
                        border = BorderStroke(1.dp, colors.blueBorder),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = reply,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.headingInk
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { draftText = it },
                    placeholder = { Text("اكتب رسالتك هنا...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitDraft() }),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ride_chat_input")
                )
                Surface(
                    shape = CircleShape,
                    color = if (draftText.isNotBlank()) PrimaryBlue else colors.subtleSurface,
                    border = BorderStroke(1.dp, if (draftText.isNotBlank()) PrimaryBlue else colors.borderLight)
                ) {
                    IconButton(
                        onClick = { submitDraft() },
                        enabled = draftText.isNotBlank(),
                        modifier = Modifier.testTag("ride_chat_send_button")
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = if (draftText.isNotBlank()) PureWhite else colors.accentBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                contentDescription = "إرسال الرسالة",
                                tint = if (draftText.isNotBlank()) PureWhite else colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
