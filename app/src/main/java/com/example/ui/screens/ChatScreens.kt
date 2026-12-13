package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.ChatMessage
import com.example.ui.CircleViewModel
import com.example.ui.Screen
import com.example.ui.theme.OrbynTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    viewModel: CircleViewModel,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit
) {
    BackHandler { onBack() }

    val colors = OrbynTheme.colors
    val colorScheme = MaterialTheme.colorScheme
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val circleMembers by viewModel.circleMembers.collectAsStateWithLifecycle()
    val friends by viewModel.friends.collectAsStateWithLifecycle()
    var showCreateGroupDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = colors.canvas,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Messages",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_list_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.primaryText
                        )
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { showCreateGroupDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.selectedContainer,
                            contentColor = colors.onSelectedContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .testTag("create_group_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.GroupAdd,
                            contentDescription = "New Group",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "New Group",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.cardSurface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("chat_conversations_list")
        ) {
            if (conversations.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.cardSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Your Circle Chats",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Send a Circle Request by @handle in Explore → People to connect 1-on-1, or tap New Group above once your circle members join.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText
                            )
                        }
                    }
                }
            }
            items(conversations, key = { it.id }) { conv ->
                val displayName = if (conv.isGroup) {
                    conv.groupName ?: "Circle Group"
                } else {
                    conv.friend.name
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChat(conv.id) }
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .testTag(
                            if (conv.isGroup) "group_conversation_item_${conv.id}"
                            else "conversation_item_${conv.friend.username}"
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(54.dp)) {
                        if (conv.isGroup) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(colors.selectedContainer)
                                    .border(1.5.dp, colorScheme.primary.copy(alpha = 0.4f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = conv.groupEmoji, fontSize = 22.sp)
                            }
                        } else {
                            AsyncImage(
                                model = conv.friend.avatarUrl,
                                contentDescription = conv.friend.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                            if (conv.friend.isOnline) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(colors.closeFriendsAccent)
                                        .border(2.dp, colors.cardSurface, CircleShape)
                                        .align(Alignment.BottomEnd)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (conv.unreadCount > 0) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (conv.isGroup) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = colors.selectedContainer
                                    ) {
                                        Text(
                                            text = "${conv.participants.size + 1} members",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.onSelectedContainer
                                            ),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = conv.timestamp,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText
                            )
                        }

                        Spacer(modifier = Modifier.height(3.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = conv.lastMessage,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (conv.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (conv.unreadCount > 0) colors.primaryText else colors.secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            if (conv.unreadCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = colorScheme.primary,
                                    modifier = Modifier.padding(start = 8.dp)
                                ) {
                                    Text(
                                        text = conv.unreadCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(
                    color = colors.divider,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 88.dp, end = 20.dp)
                )
            }
        }
    }

    if (showCreateGroupDialog) {
        val selectableFriends = remember(circleMembers, friends) {
            (circleMembers + friends).distinctBy { it.id }
        }
        var groupName by remember { mutableStateOf("") }
        var selectedEmoji by remember { mutableStateOf("🟣") }
        var selectedMemberIds by remember {
            mutableStateOf(circleMembers.take(2).map { it.id }.toSet())
        }
        val groupEmojis = listOf("🟣", "🎞️", "☕️", "🎧", "✨", "🌿")

        AlertDialog(
            onDismissRequest = { showCreateGroupDialog = false },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    text = "Create Circle Group",
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryText
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Pick an icon",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.secondaryText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        groupEmojis.forEach { emoji ->
                            val isSelected = selectedEmoji == emoji
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) colorScheme.primary else colors.elevatedSurface,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isSelected) colorScheme.primary else colors.divider
                                ),
                                modifier = Modifier
                                    .size(38.dp)
                                    .clickable { selectedEmoji = emoji }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(text = emoji, fontSize = 16.sp)
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        label = { Text("Group Name") },
                        placeholder = { Text("e.g. Sunday Coffee Crew") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_group_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = colors.divider,
                            cursorColor = colorScheme.primary
                        )
                    )

                    Text(
                        text = "Select Circle Members (${selectedMemberIds.size} selected)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.secondaryText
                    )

                    selectableFriends.forEach { friend ->
                        val isChecked = friend.id in selectedMemberIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isChecked) colors.selectedContainer.copy(alpha = 0.55f) else colors.elevatedSurface)
                                .clickable {
                                    selectedMemberIds = if (isChecked) {
                                        selectedMemberIds - friend.id
                                    } else {
                                        selectedMemberIds + friend.id
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = friend.avatarUrl,
                                contentDescription = friend.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = friend.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "@${friend.username}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText
                                )
                            }
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selectedMemberIds = if (checked) {
                                        selectedMemberIds + friend.id
                                    } else {
                                        selectedMemberIds - friend.id
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createGroupChat(
                            groupName = groupName,
                            groupEmoji = selectedEmoji,
                            memberIds = selectedMemberIds.toList()
                        ) { result ->
                            result.onSuccess { createdId ->
                                showCreateGroupDialog = false
                                onOpenChat(createdId)
                            }
                        }
                    },
                    enabled = groupName.trim().isNotEmpty() && selectedMemberIds.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("confirm_create_group_button")
                ) {
                    Text("Create Group", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateGroupDialog = false }) {
                    Text("Cancel", color = colors.secondaryText)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    conversationId: String,
    viewModel: CircleViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val colors = OrbynTheme.colors
    val colorScheme = MaterialTheme.colorScheme

    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val playingVoiceId by viewModel.playingVoiceNoteId.collectAsStateWithLifecycle()
    val conv = conversations.find { it.id == conversationId }

    LaunchedEffect(conversationId) {
        viewModel.setActiveConversation(conversationId)
    }

    if (conv == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    var messageInput by remember { mutableStateOf("") }
    var chatWarning by remember { mutableStateOf<String?>(null) }
    var showGroupMembersDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = colors.canvas,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(36.dp)) {
                            if (conv.isGroup) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(colors.selectedContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = conv.groupEmoji, fontSize = 18.sp)
                                }
                            } else {
                                AsyncImage(
                                    model = conv.friend.avatarUrl,
                                    contentDescription = conv.friend.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                                if (conv.friend.isOnline) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(colors.closeFriendsAccent)
                                            .align(Alignment.BottomEnd)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (conv.isGroup) (conv.groupName ?: "Circle Group") else conv.friend.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText
                            )
                            Text(
                                text = if (conv.isGroup) {
                                    "${conv.participants.size + 1} members in circle"
                                } else if (conv.friend.isOnline) "Active in circle" else "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (conv.isGroup || conv.friend.isOnline) colors.closeFriendsAccent else colors.secondaryText
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.primaryText
                        )
                    }
                },
                actions = {
                    if (conv.isGroup) {
                        IconButton(
                            onClick = { showGroupMembersDialog = true },
                            modifier = Modifier.testTag("chat_group_members_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Group,
                                contentDescription = "Group Members",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.navigateTo(Screen.SecurityVault) },
                        modifier = Modifier.testTag("chat_security_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Security Vault",
                            tint = colors.closeFriendsAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.cardSurface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(conv.messages, key = { it.id }) { msg ->
                    val isMe = msg.senderId == currentUser.id || msg.senderId == "u_me"
                    ChatBubble(
                        message = msg,
                        isMe = isMe,
                        showSenderName = conv.isGroup && !isMe,
                        isPlayingVoice = playingVoiceId == msg.id,
                        onPlayVoice = { viewModel.togglePlayVoiceNote(msg.id) }
                    )
                }
            }

            if (chatWarning != null) {
                Surface(
                    color = colors.warningContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = chatWarning ?: "",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colors.onWarningContainer,
                            fontSize = 11.sp
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Input Bar
            Surface(
                color = colors.cardSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                var showVoiceRecorder by remember { mutableStateOf(false) }
                var showStickerPicker by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showVoiceRecorder = true },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.elevatedSurface)
                            .testTag("voice_note_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Send voice note",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = { showStickerPicker = true },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.elevatedSurface)
                            .testTag("sticker_picker_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.StickyNote2,
                            contentDescription = "Send sticker",
                            tint = colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it },
                        placeholder = {
                            Text(
                                if (conv.isGroup) "Message ${conv.groupName ?: "group"}..." else "Message ${conv.friend.name.split(" ")[0]}...",
                                fontSize = 14.sp,
                                color = colors.placeholderText
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input"),
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = colors.divider,
                            cursorColor = colorScheme.primary,
                            focusedContainerColor = colors.cardSurface,
                            unfocusedContainerColor = colors.cardSurface
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = colors.primaryText
                        ),
                        maxLines = 4
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            if (messageInput.isNotBlank()) {
                                val screening = com.example.util.SafetyScreeningEngine.screenText(messageInput)
                                if (!screening.isSafe) {
                                    chatWarning = screening.message ?: "Message blocked by Safety Guard."
                                    return@IconButton
                                }
                                viewModel.sendMessage(conversationId, messageInput)
                                messageInput = ""
                                chatWarning = null
                            }
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(if (messageInput.isNotBlank()) colorScheme.primary else colors.elevatedSurface)
                            .testTag("send_chat_message_button"),
                        enabled = messageInput.isNotBlank()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = if (messageInput.isNotBlank()) colorScheme.onPrimary else colors.secondaryText.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (showVoiceRecorder) {
                    AlertDialog(
                        onDismissRequest = { showVoiceRecorder = false },
                        containerColor = colors.cardSurface,
                        icon = { Icon(Icons.Default.Mic, contentDescription = null, tint = colorScheme.primary) },
                        title = { Text("Record Voice Message", color = colors.primaryText) },
                        text = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("Recording secure voice note...", style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val sampleHeights = listOf(16, 32, 20, 38, 28, 42, 24, 34, 18, 30)
                                    sampleHeights.forEach { h ->
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(h.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(colorScheme.primary)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("0:12 / 1:00", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = colorScheme.primary)
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showVoiceRecorder = false
                                    viewModel.sendMessage(conversationId, null, isVoiceNote = true, voiceDuration = 12)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colorScheme.primary,
                                    contentColor = colorScheme.onPrimary
                                )
                            ) {
                                Text("Send Voice Note")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showVoiceRecorder = false }) {
                                Text("Cancel", color = colors.secondaryText)
                            }
                        }
                    )
                }

                if (showStickerPicker) {
                    AlertDialog(
                        onDismissRequest = { showStickerPicker = false },
                        containerColor = colors.cardSurface,
                        title = { Text("Choose a Sticker", color = colors.primaryText) },
                        text = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 280.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val stickers = listOf(
                                    "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400&auto=format&fit=crop&q=80" to "Coffee Club",
                                    "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=400&auto=format&fit=crop&q=80" to "Smile Wave",
                                    "https://images.unsplash.com/photo-1539571696357-5a69c17a67c6?w=400&auto=format&fit=crop&q=80" to "Studio Vibes",
                                    "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=400&auto=format&fit=crop&q=80" to "Adventure On"
                                )
                                stickers.forEach { (url, label) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                showStickerPicker = false
                                                viewModel.sendMessage(conversationId, "Sticker: $label", mediaUrl = url)
                                            }
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = url,
                                            contentDescription = label,
                                            modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = colors.primaryText)
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showStickerPicker = false }) {
                                Text("Close", color = colorScheme.primary)
                            }
                        }
                    )
                }
                if (showGroupMembersDialog && conv.isGroup) {
                    val allFriends by viewModel.friends.collectAsStateWithLifecycle()
                    val availableToAdd = allFriends.filter { f ->
                        conv.participants.none { it.id == f.id }
                    }

                    AlertDialog(
                        onDismissRequest = { showGroupMembersDialog = false },
                        containerColor = colors.cardSurface,
                        title = {
                            Text(
                                text = "${conv.groupEmoji} ${conv.groupName ?: "Group"} Members",
                                fontWeight = FontWeight.Bold,
                                color = colors.primaryText
                            )
                        },
                        text = {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 320.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "ACTIVE PARTICIPANTS (${conv.participants.size + 1})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.secondaryText
                                )
                                conv.participants.forEach { member ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.elevatedSurface)
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = member.avatarUrl,
                                            contentDescription = member.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(30.dp).clip(CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(member.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                                            Text("@${member.username}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                                        }
                                        if (conv.participants.size > 1) {
                                            TextButton(onClick = { viewModel.removeMemberFromGroup(conv.id, member.id) }) {
                                                Text("Remove", color = colorScheme.error, fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                                if (availableToAdd.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "ADD FROM CIRCLE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = colors.secondaryText
                                    )
                                    availableToAdd.forEach { friend ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.cardSurface)
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = friend.avatarUrl,
                                                contentDescription = friend.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(28.dp).clip(CircleShape)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = friend.name,
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                color = colors.primaryText,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(onClick = { viewModel.addMemberToGroup(conv.id, friend) }) {
                                                Text("+ Add", color = colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showGroupMembersDialog = false }) {
                                Text("Done", color = colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ChatBubble(
    message: ChatMessage,
    isMe: Boolean,
    showSenderName: Boolean = false,
    isPlayingVoice: Boolean,
    onPlayVoice: () -> Unit
) {
    val colors = OrbynTheme.colors
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMe) Alignment.End else Alignment.Start
    ) {
        if (showSenderName && !message.senderName.isNullOrBlank()) {
            Text(
                text = message.senderName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.primary
                ),
                modifier = Modifier.padding(start = 6.dp, bottom = 2.dp)
            )
        }
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isMe) 18.dp else 4.dp,
                bottomEnd = if (isMe) 4.dp else 18.dp
            ),
            color = if (isMe) colorScheme.primary else colors.elevatedSurface,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (message.mediaUrl != null) {
                    AsyncImage(
                        model = message.mediaUrl,
                        contentDescription = "Media",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (message.isVoiceNote) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onPlayVoice() }
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (isMe) colorScheme.onPrimary else colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isPlayingVoice) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play voice note",
                                    tint = if (isMe) colorScheme.primary else colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            val barHeights = listOf(14, 22, 10, 26, 18, 12, 28, 16, 20, 10, 24, 18)
                            barHeights.forEachIndexed { i, height ->
                                val barColor = if (isMe) colorScheme.onPrimary else colors.primaryText
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(if (isPlayingVoice && i % 2 == 0) (height * 1.3f).dp else height.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(barColor.copy(alpha = if (isPlayingVoice) 1f else 0.7f))
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Text(
                            text = "0:${message.voiceDurationSec.toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isMe) colorScheme.onPrimary.copy(alpha = 0.85f) else colors.secondaryText
                            )
                        )
                    }
                } else if (message.text != null) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = if (isMe) colorScheme.onPrimary else colors.primaryText
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Text(
                text = message.timestamp,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    color = colors.secondaryText
                )
            )
            if (isMe) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (message.isRead) "✓✓ Read" else "✓ Delivered",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        color = if (message.isRead) colorScheme.primary else colors.secondaryText
                    )
                )
            }
        }
    }
}
