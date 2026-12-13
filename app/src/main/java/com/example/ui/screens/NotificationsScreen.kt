package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.CircleRequestStatus
import com.example.data.model.NotificationItem
import com.example.data.model.NotificationType
import com.example.ui.CircleViewModel
import com.example.ui.theme.OrbynTheme

@Composable
fun NotificationsScreen(
    viewModel: CircleViewModel,
    modifier: Modifier = Modifier
) {
    val colors = OrbynTheme.colors
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val requests by viewModel.circleRequests.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(colors.canvas)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Activity",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.primaryText
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.selectedContainer
            ) {
                Text(
                    text = "Close Circle Only",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Medium,
                        color = colors.onSelectedContainer
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("notifications_list"),
            contentPadding = PaddingValues(bottom = 90.dp)
        ) {
            items(notifications, key = { it.id }) { notif ->
                val matchingReq = if (notif.type == NotificationType.CIRCLE_REQUEST) {
                    requests.firstOrNull {
                        it.user.id == notif.user.id && it.status == CircleRequestStatus.PENDING_INCOMING
                    }
                } else null

                NotificationRow(
                    notif = notif,
                    onAcceptRequest = if (matchingReq != null) {
                        { viewModel.acceptCircleRequest(matchingReq.id) }
                    } else null,
                    onDeclineRequest = if (matchingReq != null) {
                        { viewModel.declineCircleRequest(matchingReq.id) }
                    } else null
                )
                HorizontalDivider(
                    color = colors.divider,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 76.dp, end = 20.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationRow(
    notif: NotificationItem,
    onAcceptRequest: (() -> Unit)? = null,
    onDeclineRequest: (() -> Unit)? = null
) {
    val colors = OrbynTheme.colors
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar with action badge
        Box(modifier = Modifier.size(46.dp)) {
            AsyncImage(
                model = notif.user.avatarUrl,
                contentDescription = notif.user.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )

            val badgeEmoji = when (notif.type) {
                NotificationType.REACTION_HEART -> "❤️"
                NotificationType.REACTION_LAUGH -> "😂"
                NotificationType.REACTION_FIRE -> "🔥"
                NotificationType.COMMENT -> "💬"
                NotificationType.NEW_CIRCLE_FRIEND -> "🟢"
                NotificationType.STORY_MENTION -> "✨"
                NotificationType.CIRCLE_REQUEST -> "👋"
            }

            Surface(
                shape = CircleShape,
                color = colors.cardSurface,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .size(20.dp)
                    .align(Alignment.BottomEnd)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = badgeEmoji, fontSize = 11.sp)
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        // Notification description
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${notif.user.name} ${notif.text}",
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                color = colors.primaryText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = notif.timestamp,
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText
            )
            if (onAcceptRequest != null && onDeclineRequest != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAcceptRequest,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Accept", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onDeclineRequest,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Decline", fontSize = 11.sp, color = colors.secondaryText)
                    }
                }
            }
        }

        // Post preview thumbnail or Close Circle action
        if (notif.postPreviewUrl != null) {
            Spacer(modifier = Modifier.width(10.dp))
            AsyncImage(
                model = notif.postPreviewUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        } else if (notif.type == NotificationType.NEW_CIRCLE_FRIEND) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.closeFriendsContainer,
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text(
                    text = "Connected",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.closeFriendsAccent,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
