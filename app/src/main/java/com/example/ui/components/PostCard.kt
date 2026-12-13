package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Post
import com.example.data.model.PostType
import com.example.data.model.ReactionType
import com.example.ui.theme.OrbynTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PostCard(
    post: Post,
    onReactionClick: (ReactionType) -> Unit,
    onCommentClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = OrbynTheme.colors
    val colorScheme = MaterialTheme.colorScheme
    val coroutineScope = rememberCoroutineScope()
    var showDoubleTapHeart by remember { mutableStateOf(false) }
    var isVideoPlaying by remember { mutableStateOf(false) }
    var isShieldedByReport by remember { mutableStateOf(false) }
    var showSafetyMenu by remember { mutableStateOf(false) }
    var reportNoticeText by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("post_card_${post.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            // Header: Avatar, Name, Timestamp, Location, Menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Author Avatar
                AsyncImage(
                    model = post.author.avatarUrl,
                    contentDescription = post.author.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (post.isCloseFriendsOnly) 1.5.dp else 1.dp,
                            color = if (post.isCloseFriendsOnly) colors.closeFriendsAccent else colors.divider,
                            shape = CircleShape
                        )
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = post.author.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "• ${post.timestamp}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText,
                            maxLines = 1
                        )
                    }

                    if (post.location != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 1.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = colors.secondaryText,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = post.location,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    color = colors.secondaryText
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Close friends pill or menu icon
                if (post.isCloseFriendsOnly) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.closeFriendsContainer,
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Text(
                            text = "Close friends",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                color = colors.closeFriendsAccent
                            ),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { showSafetyMenu = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = "Menu",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showSafetyMenu,
                        onDismissRequest = { showSafetyMenu = false },
                        containerColor = colors.cardSurface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Report for Nudity or Sexual Content", fontSize = 13.sp, color = colors.primaryText) },
                            onClick = {
                                showSafetyMenu = false
                                isShieldedByReport = true
                                reportNoticeText = "Reported for explicit content and hidden."
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Report for Abuse or Harassment", fontSize = 13.sp, color = colors.primaryText) },
                            onClick = {
                                showSafetyMenu = false
                                isShieldedByReport = true
                                reportNoticeText = "Reported for abusive content and hidden."
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Block @${post.author.username}", fontSize = 13.sp, color = colorScheme.error) },
                            onClick = {
                                showSafetyMenu = false
                                isShieldedByReport = true
                                reportNoticeText = "Blocked @${post.author.username}. Content removed."
                            }
                        )
                    }
                }
            }

            if (isShieldedByReport) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.elevatedSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = reportNoticeText ?: "Moment hidden by safety shield.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = colors.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "Undo",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.clickable { isShieldedByReport = false }
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))

                // Body: Photo, Video, or Text Thought
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    onReactionClick(ReactionType.HEART)
                                    showDoubleTapHeart = true
                                    coroutineScope.launch {
                                        delay(750)
                                        showDoubleTapHeart = false
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    when (post.type) {
                        PostType.PHOTO -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.1f)
                                    .background(colors.selectedContainer)
                            ) {
                                AsyncImage(
                                    model = post.mediaUrl,
                                    contentDescription = post.caption,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (post.filterName != "Original") {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = colors.mediaScrim.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = post.filterName,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = colors.onMediaScrim,
                                                fontSize = 9.sp
                                            ),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        PostType.VIDEO -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.1f)
                                    .background(colors.selectedContainer)
                            ) {
                                AsyncImage(
                                    model = post.mediaUrl,
                                    contentDescription = "Video moment",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(colors.mediaScrim.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.mediaScrim.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clickable { isVideoPlaying = !isVideoPlaying }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = "Play video",
                                                tint = colors.onMediaScrim,
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.mediaScrim.copy(alpha = 0.68f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = null,
                                            tint = colors.onMediaScrim,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (isVideoPlaying) "Playing 0:28" else "0:44 (max 60s)",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = colors.onMediaScrim,
                                                fontSize = 10.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // Thought Card (Themed subtle container with accessible contrast in Light & Dark)
                        PostType.THOUGHT -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.selectedContainer)
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "“",
                                        fontSize = 36.sp,
                                        lineHeight = 20.sp,
                                        color = colorScheme.primary.copy(alpha = 0.6f),
                                        fontFamily = FontFamily.Serif
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = post.thoughtText ?: "",
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            color = colors.primaryText,
                                            fontSize = 16.sp,
                                            lineHeight = 23.sp,
                                            fontWeight = FontWeight.Normal
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "— ${post.author.name}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colors.secondaryText,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Double Tap Animated Heart Overlay
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showDoubleTapHeart,
                        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                        exit = scaleOut() + fadeOut()
                    ) {
                        Text(
                            text = "❤️",
                            fontSize = 72.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Interactions Row: Private 3 Reactions (❤️, 😂, 🔥) + Comment & Share controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Reaction Pill Container
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.canvas,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            ReactionType.entries.forEach { reactionType ->
                                val isSelected = post.userReaction == reactionType
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) colors.selectedContainer else Color.Transparent
                                        )
                                        .clickable { onReactionClick(reactionType) }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                        .testTag("reaction_${reactionType.name.lowercase()}_${post.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = reactionType.emoji,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Comment Button
                    IconButton(
                        onClick = onCommentClick,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("comment_button_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Comments",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Share Button
                    IconButton(
                        onClick = { /* Share to private friend */ },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    // Bookmark / Save
                    IconButton(
                        onClick = onSaveClick,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("save_button_${post.id}")
                    ) {
                        Icon(
                            imageVector = if (post.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = "Save",
                            tint = if (post.isSaved) colorScheme.primary else colors.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Caption
                if (post.caption.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                    ) {
                        Text(
                            text = "${post.author.username}  ${post.caption}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = colors.primaryText
                            ),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Comments Preview
                if (post.comments.isNotEmpty()) {
                    Text(
                        text = "View ${if (post.comments.size == 1) "1 comment" else "all ${post.comments.size} comments"}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.secondaryText,
                            fontSize = 13.sp
                        ),
                        modifier = Modifier
                            .clickable { onCommentClick() }
                            .padding(horizontal = 14.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
