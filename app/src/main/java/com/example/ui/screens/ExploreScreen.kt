package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.example.data.model.Post
import com.example.ui.CircleViewModel
import com.example.ui.theme.OrbynTheme

@Composable
fun ExploreScreen(
    viewModel: CircleViewModel,
    onPostClick: (Post) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = OrbynTheme.colors
    val colorScheme = MaterialTheme.colorScheme

    val searchQuery by viewModel.exploreSearchQuery.collectAsStateWithLifecycle()
    val selectedTag by viewModel.selectedExploreTag.collectAsStateWithLifecycle()
    val friends by viewModel.friends.collectAsStateWithLifecycle()
    val circleMembers by viewModel.circleMembers.collectAsStateWithLifecycle()
    val circleRequests by viewModel.circleRequests.collectAsStateWithLifecycle()
    val cloudBannerMessage by viewModel.cloudBannerMessage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Moments, 1: People
    var showInviteDialog by remember { mutableStateOf(false) }
    var showCircleFullAlert by remember { mutableStateOf(false) }
    var requestFeedback by remember { mutableStateOf<String?>(null) }

    val dailyTags = listOf(
        "#filmphotography",
        "#cafestudy",
        "#goldenhour",
        "#soundtrack",
        "#vinylcommunity",
        "#shinjuku"
    )

    val exploreMoments = listOf(
        ExploreItem("e1", "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=600&auto=format&fit=crop&q=80", "Maya Lin", "#filmphotography", false),
        ExploreItem("e2", "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=600&auto=format&fit=crop&q=80", "Leo Chen", "#soundtrack", true),
        ExploreItem("e3", "https://images.unsplash.com/photo-1492691527719-9d1e07e534b4?w=600&auto=format&fit=crop&q=80", "Elena R.", "#cafestudy", false),
        ExploreItem("e4", "https://images.unsplash.com/photo-1542051841857-5f90071e7989?w=600&auto=format&fit=crop&q=80", "Kai Tanaka", "#shinjuku", false),
        ExploreItem("e5", "https://images.unsplash.com/photo-1507525428034-b723cf961d3e?w=600&auto=format&fit=crop&q=80", "Sam Rivera", "#goldenhour", false),
        ExploreItem("e6", "https://images.unsplash.com/photo-1514525253161-7a46d19cd819?w=600&auto=format&fit=crop&q=80", "Alex Vance", "#vinylcommunity", false)
    )

    val filteredMoments = remember(searchQuery, selectedTag) {
        exploreMoments.filter { item ->
            val matchQuery = searchQuery.isBlank() || item.author.contains(searchQuery, ignoreCase = true) || item.tag.contains(searchQuery, ignoreCase = true)
            val matchTag = selectedTag == null || item.tag.equals(selectedTag, ignoreCase = true)
            matchQuery && matchTag
        }
    }

    val filteredPeople = remember(searchQuery, friends) {
        if (searchQuery.isBlank()) friends else friends.filter {
            it.name.contains(searchQuery, ignoreCase = true) || it.username.contains(searchQuery, ignoreCase = true)
        }
    }

    val incomingRequests = remember(circleRequests) {
        circleRequests.filter { it.status == com.example.data.model.CircleRequestStatus.PENDING_INCOMING }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .background(colors.canvas)
    ) {
        // Rounded Search Field
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.updateSearchQuery(it) },
                placeholder = {
                    Text(
                        "Search friends, circles, or #tags...",
                        fontSize = 14.sp,
                        color = colors.placeholderText
                    )
                },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(20.dp))
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear", tint = colors.secondaryText)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input"),
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = colors.primaryText,
                    unfocusedTextColor = colors.primaryText,
                    focusedBorderColor = colorScheme.primary,
                    unfocusedBorderColor = colors.divider,
                    cursorColor = colorScheme.primary,
                    focusedContainerColor = colors.cardSurface,
                    unfocusedContainerColor = colors.cardSurface
                ),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.primaryText),
                singleLine = true
            )
        }

        // People / Moments Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                "Moments",
                if (incomingRequests.isNotEmpty()) "People (${incomingRequests.size})" else "People"
            ).forEachIndexed { index, title ->
                val isSelected = selectedTab == index
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) colors.selectedContainer else colors.cardSurface,
                    border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
                    modifier = Modifier
                        .clickable { selectedTab = index }
                        .testTag("explore_tab_$index")
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 13.sp,
                            color = if (isSelected) colors.onSelectedContainer else colors.secondaryText
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            if (selectedTab == 1) {
                FilledTonalButton(
                    onClick = { showInviteDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("send_request_handle_button")
                ) {
                    Text(
                        text = "+ @Handle",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Daily Tag Chips (Moments tab)
        if (selectedTab == 0) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(dailyTags) { tag ->
                    val isSelected = selectedTag == tag
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) colorScheme.primary else colors.selectedContainer,
                        modifier = Modifier
                            .clickable {
                                if (isSelected) viewModel.selectExploreTag(null) else viewModel.selectExploreTag(tag)
                            }
                            .testTag("explore_tag_$tag")
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = if (isSelected) colorScheme.onPrimary else colors.onSelectedContainer
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Tab Content
        if (selectedTab == 0) {
            // Moments Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 90.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredMoments, key = { it.id }) { item ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = colors.cardSurface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .testTag("explore_grid_item_${item.id}")
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AsyncImage(
                                model = item.imageUrl,
                                contentDescription = item.tag,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )

                            if (item.isVideo) {
                                Surface(
                                    shape = CircleShape,
                                    color = colors.mediaScrim.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = "Video",
                                            tint = colors.onMediaScrim,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }

                            // Bottom Caption Overlay
                            Surface(
                                shape = RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp),
                                color = colors.mediaScrim.copy(alpha = 0.58f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter)
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                                    Text(
                                        text = item.author,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colors.onMediaScrim,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    Text(
                                        text = item.tag,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colors.onMediaScrim.copy(alpha = 0.8f),
                                            fontSize = 10.sp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("explore_people_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 90.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val activeBanner = cloudBannerMessage ?: requestFeedback
                if (activeBanner != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.selectedContainer,
                            border = androidx.compose.foundation.BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = activeBanner,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = colors.onSelectedContainer,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    requestFeedback = null
                                    viewModel.clearCloudBanner()
                                }) {
                                    Text("Dismiss", color = colorScheme.primary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // Incoming Requests section
                if (incomingRequests.isNotEmpty()) {
                    item {
                        Text(
                            text = "INCOMING CIRCLE REQUESTS (${incomingRequests.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.secondaryText,
                                letterSpacing = 0.8.sp
                            ),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    items(incomingRequests, key = { it.id }) { req ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.selectedContainer.copy(alpha = 0.55f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("incoming_request_${req.user.username}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(
                                        model = req.user.avatarUrl,
                                        contentDescription = req.user.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = req.user.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.primaryText
                                        )
                                        Text(
                                            text = "@${req.user.username} • ${req.timestamp}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.secondaryText
                                        )
                                        if (req.note.isNotBlank()) {
                                            Text(
                                                text = "\"${req.note}\"",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSelectedContainer
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val accepted = viewModel.acceptCircleRequest(req.id)
                                            if (accepted) {
                                                requestFeedback = "${req.user.name} joined your Close Circle!"
                                            } else {
                                                showCircleFullAlert = true
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colorScheme.primary,
                                            contentColor = colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .testTag("accept_request_${req.user.username}")
                                    ) {
                                        Text("Accept", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.declineCircleRequest(req.id)
                                            requestFeedback = "Declined request from @${req.user.username}"
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(36.dp)
                                            .testTag("decline_request_${req.user.username}")
                                    ) {
                                        Text("Decline", fontSize = 12.sp, color = colors.secondaryText)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PEOPLE & CLOSE CIRCLE (${circleMembers.size}/12)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.secondaryText,
                                letterSpacing = 0.8.sp
                            )
                        )
                        Text(
                            text = if (viewModel.isCloudSyncEnabled) "Live Cloud Sync" else "On-device circle",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (viewModel.isCloudSyncEnabled) colorScheme.primary else colors.secondaryText
                        )
                    }
                }

                items(filteredPeople, key = { it.id }) { person ->
                    val isInCircle = circleMembers.any { it.id == person.id }
                    val outgoingReq = circleRequests.firstOrNull {
                        it.user.id == person.id && it.status == com.example.data.model.CircleRequestStatus.PENDING_OUTGOING
                    }
                    val incomingReq = circleRequests.firstOrNull {
                        it.user.id == person.id && it.status == com.example.data.model.CircleRequestStatus.PENDING_INCOMING
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.cardSurface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = person.avatarUrl,
                                contentDescription = person.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = person.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "@${person.username}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        color = colors.secondaryText
                                    )
                                )
                                if (person.bio.isNotBlank()) {
                                    Text(
                                        text = person.bio,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = colors.primaryText,
                                        maxLines = 1
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))

                            when {
                                isInCircle -> {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = colors.closeFriendsContainer,
                                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.closeFriendsAccent.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "In circle",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.closeFriendsAccent
                                            ),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                outgoingReq != null -> {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.cancelCircleRequest(outgoingReq.id)
                                            requestFeedback = "Cancelled request to @${person.username}"
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("cancel_request_${person.username}")
                                    ) {
                                        Text(
                                            text = "Requested",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Medium,
                                                color = colors.secondaryText
                                            )
                                        )
                                    }
                                }
                                incomingReq != null -> {
                                    Button(
                                        onClick = {
                                            val ok = viewModel.acceptCircleRequest(incomingReq.id)
                                            if (ok) requestFeedback = "${person.name} joined your Close Circle!"
                                            else showCircleFullAlert = true
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colorScheme.primary,
                                            contentColor = colorScheme.onPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text("Accept", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                    }
                                }
                                else -> {
                                    Button(
                                        onClick = {
                                            viewModel.sendCircleRequest(person)
                                            requestFeedback = "Circle request sent to @${person.username}"
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colorScheme.primary,
                                            contentColor = colorScheme.onPrimary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("send_request_${person.username}")
                                    ) {
                                        Text(
                                            text = "Send Request",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        var handleInput by remember { mutableStateOf("") }
        var nameInput by remember { mutableStateOf("") }
        var noteInput by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            containerColor = colors.cardSurface,
            title = {
                Text(
                    "Send Circle Request",
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Enter a friend's @handle to invite them into your private 12-person circle.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = { handleInput = it },
                        label = { Text("Username / @handle") },
                        placeholder = { Text("e.g. @jordan") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invite_handle_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = colors.divider,
                            cursorColor = colorScheme.primary
                        )
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Display Name (optional)") },
                        placeholder = { Text("e.g. Jordan Lee") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = colors.divider,
                            cursorColor = colorScheme.primary
                        )
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Personal Note (optional)") },
                        placeholder = { Text("Join my inner orbit on ORBYN!") },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = colors.divider,
                            cursorColor = colorScheme.primary
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.sendCircleRequestByHandle(handleInput, nameInput, noteInput) { res ->
                            res.onSuccess { msg -> requestFeedback = msg }
                            res.onFailure { err -> requestFeedback = err.localizedMessage }
                        }
                        showInviteDialog = false
                        selectedTab = 1
                    },
                    enabled = handleInput.trim().removePrefix("@").isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("confirm_send_request_button")
                ) {
                    Text("Send Request", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showInviteDialog = false }) {
                    Text("Cancel", color = colors.secondaryText)
                }
            }
        )
    }

    if (showCircleFullAlert) {
        AlertDialog(
            onDismissRequest = { showCircleFullAlert = false },
            containerColor = colors.cardSurface,
            title = { Text("Circle Full (12/12)", color = colors.primaryText, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Your Close Circle already has 12 members. Remove someone in Profile → Settings → Inner-Circle Membership before accepting new members.",
                    color = colors.secondaryText
                )
            },
            confirmButton = {
                Button(
                    onClick = { showCircleFullAlert = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    )
                ) {
                    Text("Got it")
                }
            }
        )
    }
}

private data class ExploreItem(
    val id: String,
    val imageUrl: String,
    val author: String,
    val tag: String,
    val isVideo: Boolean
)
