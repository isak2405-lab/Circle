package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.CircleViewModel
import com.example.ui.Screen
import com.example.ui.theme.OrbynTheme

private data class ManualGuideSection(
    val id: String,
    val category: String,
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val steps: List<String>,
    val actionLabel: String? = null,
    val actionScreen: Screen? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserManualScreen(
    viewModel: CircleViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val colors = OrbynTheme.colors
    val colorScheme = MaterialTheme.colorScheme

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }

    val categories = listOf("All", "Profile", "Requests", "Groups", "Moments", "Privacy", "Digital Build")

    val sections = remember {
        listOf(
            ManualGuideSection(
                id = "manual_digital_profile",
                category = "Profile",
                title = "1. Create & Personalize Your Digital Profile",
                summary = "Set up your account, avatar, bio, and custom theme.",
                icon = Icons.Default.Person,
                steps = listOf(
                    "Open ORBYN and sign in with Google (1-Tap) to register your @handle across devices.",
                    "Go to Profile → Edit profile (or Settings → Account & Profile) to upload a photo from your phone gallery via Android Photo Picker.",
                    "Update your @handle, status line, and bio, then tap Save to sync with your circle.",
                    "Go to Profile → Settings → Appearance & Themes to pick any of the 6 colour themes (Royal Purple, Ocean Blue, Emerald Green, Rose Pink, Sunset Gold, Midnight) and Light / Dark / System mode."
                ),
                actionLabel = "Open Appearance & Themes",
                actionScreen = Screen.AppearanceThemes
            ),
            ManualGuideSection(
                id = "manual_send_request",
                category = "Requests",
                title = "2. How to Send & Accept Circle Requests",
                summary = "Invite trusted friends by @handle or respond to incoming requests.",
                icon = Icons.Default.PersonAdd,
                steps = listOf(
                    "Ask your friend to open ORBYN and sign in with Google once so their @handle is live.",
                    "Tap the Explore (magnifying glass) tab, switch to People, and tap '+ @Handle' at the top right.",
                    "Enter their @username and optional personal note, then tap 'Send Request'.",
                    "To cancel an outgoing invite, tap 'Requested' next to their name.",
                    "When someone sends you a request, review it under 'Incoming Circle Requests' in Explore → People or in the Activity (Notifications) screen, then tap Accept or Decline."
                ),
                actionLabel = "Open Explore → People",
                actionScreen = Screen.Explore
            ),
            ManualGuideSection(
                id = "manual_create_group",
                category = "Groups",
                title = "3. How to Create a Group & Manage Your Circle",
                summary = "Start multi-member Circle Group Chats and manage your 12-friend inner circle.",
                icon = Icons.Default.Groups,
                steps = listOf(
                    "Create a Group Chat: Open the Messages (chat bubble) tab and tap 'New Group' in the top-right corner.",
                    "Pick a group icon emoji, enter a Group Name (e.g. 'Weekend Film Club'), check the Circle friends you want to include, and tap 'Create Group'.",
                    "Manage Group Members: Inside any group chat, tap the Group icon in the top bar to view, add, or remove participants.",
                    "Manage Your 12-Person Inner Circle: Go to Profile → Settings → Inner-Circle Membership to add or remove members within ORBYN's 12-close-friend limit."
                ),
                actionLabel = "Open Messages & New Group",
                actionScreen = Screen.ChatList
            ),
            ManualGuideSection(
                id = "manual_moments",
                category = "Moments",
                title = "4. Share Photos, 60s Videos, Thoughts & Time Capsules",
                summary = "Publish filtered moments, stories, reactions, and Memory Capsules.",
                icon = Icons.Default.AddPhotoAlternate,
                steps = listOf(
                    "Tap the '+' button in the center of the bottom bar (or 'A little moment worth sharing?' on the Feed).",
                    "Switch between Photo, Video (60s), or Thought, choose one of the aesthetic filters (Original, Golden, Film, Mono, Bloom, Dusk), and add a caption or location.",
                    "Toggle 'Close Friends Only' ON to restrict visibility to your inner circle, or tap 'Save for later' to keep a draft.",
                    "Open the Memories tab in the bottom bar to browse unlocked moments and countdown timers for sealed Time Capsules."
                ),
                actionLabel = "Create a Moment",
                actionScreen = Screen.CreatePost
            ),
            ManualGuideSection(
                id = "manual_privacy",
                category = "Privacy",
                title = "5. Privacy, Encryption & Security Vault",
                summary = "Control Screenshot Shield, Strict Invite-Only, and Auto-Destruct timers.",
                icon = Icons.Default.Shield,
                steps = listOf(
                    "Tap the Shield icon in Profile (or Lock icon inside any chat) to open the Security & Privacy Vault.",
                    "Enable 'Strict Invite-Only Circle' so only mutually approved friends can view your moments or message you.",
                    "Toggle 'Screenshot & Recording Shield', 'Cryptographic Watermarking', and 'Biometric App Lock', or rotate your Curve25519 session keys anytime.",
                    "Choose an Auto-Destruct Timer (Keep Forever, 1 Hour, 24 Hours, or View Once) for ephemeral moments."
                ),
                actionLabel = "Open Security Vault",
                actionScreen = Screen.SecurityVault
            ),
            ManualGuideSection(
                id = "manual_digital_build",
                category = "Digital Build",
                title = "6. Export a Digital Version (APK / Play Store AAB)",
                summary = "Build an installable APK to share or a signed AAB for Google Play.",
                icon = Icons.Default.InstallMobile,
                steps = listOf(
                    "To share a test APK directly with friends or testers: open the project in Android Studio and select Build → Build Bundle(s) / APK(s) → Build APK(s), or run './gradlew :app:assembleDebug'.",
                    "The shareable APK is generated at: app/build/outputs/apk/debug/app-debug.apk.",
                    "To publish a digital release on Google Play: keep applicationId 'com.ishakai.circle', bump versionCode when submitting a new release, and run Build → Generate Signed App Bundle / APK (or './gradlew :app:bundleRelease').",
                    "For Play Store Internal/Closed testing, add each tester's Google email under Testing → Testers and share the Play Console opt-in link."
                ),
                actionLabel = "Open Profile & Settings",
                actionScreen = Screen.Profile
            )
        )
    }

    val filteredSections = remember(searchQuery, selectedCategory, sections) {
        sections.filter { section ->
            val matchesCat = selectedCategory == "All" || section.category == selectedCategory
            val matchesQuery = searchQuery.isBlank() ||
                section.title.contains(searchQuery, ignoreCase = true) ||
                section.summary.contains(searchQuery, ignoreCase = true) ||
                section.steps.any { it.contains(searchQuery, ignoreCase = true) }
            matchesCat && matchesQuery
        }
    }

    Scaffold(
        containerColor = colors.canvas,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "ORBYN User Manual",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = colors.primaryText
                        )
                        Text(
                            text = "Complete step-by-step guide",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("user_manual_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.primaryText
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.cardSurface)
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .testTag("user_manual_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                "Search guide (e.g. 'group', 'request', 'apk')...",
                                color = colors.placeholderText,
                                fontSize = 13.sp
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = colors.secondaryText)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = colors.secondaryText)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("user_manual_search_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            focusedBorderColor = colorScheme.primary,
                            unfocusedBorderColor = colors.divider,
                            cursorColor = colorScheme.primary,
                            focusedContainerColor = colors.cardSurface,
                            unfocusedContainerColor = colors.cardSurface
                        )
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { cat ->
                            val isSelected = selectedCategory == cat
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) colorScheme.primary else colors.cardSurface,
                                border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
                                modifier = Modifier.clickable { selectedCategory = cat }
                            ) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) colorScheme.onPrimary else colors.secondaryText
                                    ),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.selectedContainer,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Live Cloud Sync Active: Google 1-Tap Sign-In + Firebase Firestore syncs your @handle, circle requests, 12-member circle, group chats, and shared moments in real time across devices.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = colors.onSelectedContainer,
                                    lineHeight = 17.sp
                                )
                            )
                        }
                    }
                }

                items(filteredSections, key = { it.id }) { section ->
                    ManualSectionCard(
                        section = section,
                        initiallyExpanded = section.id == "manual_send_request" || section.id == "manual_create_group",
                        onActionClick = { screen -> viewModel.navigateTo(screen) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun ManualSectionCard(
    section: ManualGuideSection,
    initiallyExpanded: Boolean,
    onActionClick: (Screen) -> Unit
) {
    val colors = OrbynTheme.colors
    val colorScheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(initiallyExpanded) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.cardSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.divider),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("manual_section_${section.id}")
    ) {
        Column(
            modifier = Modifier
                .clickable { expanded = !expanded }
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.selectedContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = section.icon,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = section.category.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText
                    )
                    Text(
                        text = section.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = colors.secondaryText
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = colors.divider)
                    Spacer(modifier = Modifier.height(10.dp))

                    section.steps.forEachIndexed { index, stepText ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = colors.selectedContainer,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onSelectedContainer,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stepText,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = colors.primaryText,
                                    lineHeight = 19.sp
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (section.actionLabel != null && section.actionScreen != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = { onActionClick(section.actionScreen) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = colors.selectedContainer,
                                contentColor = colors.onSelectedContainer
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manual_action_${section.id}")
                        ) {
                            Text(
                                text = "${section.actionLabel} ➔",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }
}
