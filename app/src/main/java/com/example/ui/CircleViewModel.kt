package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.InMemoryThemePreferenceStore
import com.example.data.local.OrbynDatabase
import com.example.data.local.ThemePreferenceStore
import com.example.data.local.ThemePreferencesRepository
import com.example.data.model.*
import com.example.data.remote.ChatMessageDoc
import com.example.data.remote.CircleRequestDoc
import com.example.data.remote.CommentDoc
import com.example.data.remote.ConversationDoc
import com.example.data.remote.OrbynCloudRepository
import com.example.data.remote.PostDoc
import com.example.data.remote.UserProfileDoc
import com.example.data.repository.CircleRepository
import com.example.ui.theme.AppTheme
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.ThemeConfig
import com.google.firebase.Timestamp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed class Screen {
    data object Feed : Screen()
    data object Explore : Screen()
    data object Memories : Screen()
    data object CreatePost : Screen()
    data object Notifications : Screen()
    data object Profile : Screen()
    data class StoryViewer(val initialUserStoryIndex: Int) : Screen()
    data object ChatList : Screen()
    data class ChatDetail(val conversationId: String) : Screen()
    data object SecurityVault : Screen()
    data object AppearanceThemes : Screen()
    data object UserManual : Screen()
    data object SupportBot : Screen()
    data object Splash : Screen()
    data object Auth : Screen()
}

@OptIn(ExperimentalCoroutinesApi::class)
class CircleViewModel(
    val repository: CircleRepository = CircleRepository(),
    private val themePreferenceStore: ThemePreferenceStore = InMemoryThemePreferenceStore(),
    private val cloudRepository: OrbynCloudRepository? = null,
    private val appContext: Context? = null
) : ViewModel() {

    private val cloudUid: String? = cloudRepository?.auth?.currentUser?.uid
    val isCloudSyncEnabled: Boolean = cloudRepository != null && cloudUid != null

    private val _screenStack = MutableStateFlow<List<Screen>>(
        listOf(if (isCloudSyncEnabled) Screen.Feed else Screen.Splash)
    )
    val currentScreen: StateFlow<Screen> = _screenStack.map { it.lastOrNull() ?: Screen.Feed }
        .stateIn(viewModelScope, SharingStarted.Eagerly, if (isCloudSyncEnabled) Screen.Feed else Screen.Splash)

    // Multi-theme reactive state backed by DataStore Preferences
    val themeConfig: StateFlow<ThemeConfig> = themePreferenceStore.themeConfig
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ThemeConfig()
        )

    fun setAppTheme(theme: AppTheme) {
        viewModelScope.launch {
            themePreferenceStore.setTheme(theme)
        }
    }

    fun setAppearanceMode(mode: AppearanceMode) {
        viewModelScope.launch {
            themePreferenceStore.setAppearanceMode(mode)
        }
    }

    fun updateThemeConfig(config: ThemeConfig) {
        viewModelScope.launch {
            themePreferenceStore.updateThemeConfig(config)
        }
    }

    fun resetThemeToDefault() {
        updateThemeConfig(ThemeConfig(theme = AppTheme.ROYAL_PURPLE, appearanceMode = AppearanceMode.SYSTEM))
    }

    private val _cloudBannerMessage = MutableStateFlow<String?>(null)
    val cloudBannerMessage: StateFlow<String?> = _cloudBannerMessage.asStateFlow()

    fun clearCloudBanner() {
        _cloudBannerMessage.value = null
    }

    // Active Comments & Conversation Subcollection Subscriptions
    private val _activeCommentPostId = MutableStateFlow<String?>(null)
    val activeCommentPostId: StateFlow<String?> = _activeCommentPostId.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)

    fun setActiveConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
    }

    // Cloud Snapshot Flows (empty/dormant when cloudRepository == null)
    private val _cloudProfile = MutableStateFlow<UserProfileDoc?>(null)
    private val _cloudReverseMembers = MutableStateFlow<List<UserProfileDoc>>(emptyList())
    private val _cloudRequests = MutableStateFlow<List<CircleRequestDoc>>(emptyList())
    private val _cloudConversations = MutableStateFlow<List<ConversationDoc>>(emptyList())
    private val _cloudActiveMessages = MutableStateFlow<List<ChatMessageDoc>>(emptyList())
    private val _cloudPosts = MutableStateFlow<List<PostDoc>>(emptyList())
    private val _cloudActiveComments = MutableStateFlow<List<CommentDoc>>(emptyList())

    // Derived Cloud StateFlows exposed seamlessly to UI
    private val _cloudKnownUsers: StateFlow<Map<String, User>> = combine(
        _cloudProfile,
        _cloudReverseMembers,
        _cloudRequests,
        _cloudConversations,
        _cloudPosts
    ) { myProfile, reverseMembers, reqs, convs, posts ->
        val map = linkedMapOf<String, User>()
        val myUid = cloudUid
        reverseMembers.forEach { doc ->
            map[doc.uid] = User(
                id = doc.uid,
                name = doc.name.ifBlank { "Orbyn Member" },
                username = doc.username.ifBlank { "member" },
                avatarUrl = doc.avatarUrl.ifBlank { DEFAULT_AVATAR },
                bio = doc.bio,
                isCloseFriend = true,
                isOnline = true,
                statusText = doc.statusText.ifBlank { null }
            )
        }
        reqs.forEach { req ->
            if (req.fromUid.isNotBlank() && req.fromUid != myUid) {
                map.putIfAbsent(
                    req.fromUid,
                    User(
                        id = req.fromUid,
                        name = req.fromName.ifBlank { req.fromUsername },
                        username = req.fromUsername,
                        avatarUrl = req.fromAvatarUrl.ifBlank { DEFAULT_AVATAR },
                        isCloseFriend = req.status == "ACCEPTED"
                    )
                )
            }
            if (req.toUid.isNotBlank() && req.toUid != myUid) {
                map.putIfAbsent(
                    req.toUid,
                    User(
                        id = req.toUid,
                        name = req.toName.ifBlank { req.toUsername },
                        username = req.toUsername,
                        avatarUrl = req.toAvatarUrl.ifBlank { DEFAULT_AVATAR },
                        isCloseFriend = req.status == "ACCEPTED"
                    )
                )
            }
        }
        convs.forEach { conv ->
            conv.memberUids.forEach { memberUid ->
                if (memberUid != myUid) {
                    map.putIfAbsent(
                        memberUid,
                        User(
                            id = memberUid,
                            name = conv.memberNames[memberUid] ?: "Friend",
                            username = conv.memberUsernames[memberUid] ?: "friend",
                            avatarUrl = conv.memberAvatars[memberUid]?.ifBlank { DEFAULT_AVATAR } ?: DEFAULT_AVATAR,
                            isCloseFriend = true
                        )
                    )
                }
            }
        }
        posts.forEach { post ->
            if (post.authorUid.isNotBlank() && post.authorUid != myUid) {
                map.putIfAbsent(
                    post.authorUid,
                    User(
                        id = post.authorUid,
                        name = post.authorName.ifBlank { post.authorUsername },
                        username = post.authorUsername,
                        avatarUrl = post.authorAvatarUrl.ifBlank { DEFAULT_AVATAR },
                        isCloseFriend = true
                    )
                )
            }
        }
        myProfile?.let { me ->
            map[me.uid] = User(
                id = me.uid,
                name = me.name.ifBlank { "Orbyn Member" },
                username = me.username.ifBlank { "orbyn" },
                avatarUrl = me.avatarUrl.ifBlank { DEFAULT_AVATAR },
                bio = me.bio,
                isCloseFriend = true,
                isOnline = true,
                statusText = me.statusText.ifBlank { null }
            )
        }
        map
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val currentUser: StateFlow<User> = if (isCloudSyncEnabled && cloudUid != null) {
        _cloudProfile.map { doc ->
            if (doc != null) {
                User(
                    id = doc.uid.ifBlank { cloudUid },
                    name = doc.name.ifBlank { cloudRepository?.auth?.currentUser?.displayName ?: "Orbyn Member" },
                    username = doc.username.ifBlank { "orbyn" },
                    avatarUrl = doc.avatarUrl.ifBlank { DEFAULT_AVATAR },
                    bio = doc.bio,
                    isCloseFriend = true,
                    isOnline = true,
                    statusText = doc.statusText.ifBlank { null }
                )
            } else {
                val fbUser = cloudRepository?.auth?.currentUser
                User(
                    id = cloudUid,
                    name = fbUser?.displayName ?: "Orbyn Member",
                    username = fbUser?.email?.substringBefore("@")?.lowercase() ?: "orbyn",
                    avatarUrl = fbUser?.photoUrl?.toString() ?: DEFAULT_AVATAR,
                    bio = "Your inner orbit on ORBYN",
                    isCloseFriend = true,
                    isOnline = true,
                    statusText = "✨ Syncing circle..."
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, repository.currentUser.value)
    } else {
        repository.currentUser
    }

    val isAuthenticated = repository.isAuthenticated
    val feedFilterCloseFriendsOnly = repository.feedFilterCloseFriendsOnly
    val securitySettings = repository.securitySettings
    val feedFilterMode = repository.feedFilterMode
    val feedDisplayDensity = repository.feedDisplayDensity
    val activeCall = repository.activeCall
    val stories = repository.stories
    val aestheticFilters = repository.aestheticFilters
    val postDraft = repository.postDraft
    val memories = repository.memories

    val circleMembers: StateFlow<List<User>> = if (isCloudSyncEnabled && cloudUid != null) {
        combine(_cloudProfile, _cloudKnownUsers) { profile, known ->
            val uids = profile?.circleMemberUids.orEmpty()
            uids.map { memberUid ->
                known[memberUid]?.copy(isCloseFriend = true) ?: User(
                    id = memberUid,
                    name = "Circle Friend",
                    username = memberUid.take(8),
                    avatarUrl = DEFAULT_AVATAR,
                    isCloseFriend = true
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    } else {
        repository.circleMembers
    }

    val friends: StateFlow<List<User>> = if (isCloudSyncEnabled && cloudUid != null) {
        combine(circleMembers, _cloudKnownUsers) { members, known ->
            val all = (members + known.values.filter { it.id != cloudUid }).distinctBy { it.id }
            all
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    } else {
        repository.friends
    }

    val circleRequests: StateFlow<List<CircleRequest>> = if (isCloudSyncEnabled && cloudUid != null) {
        _cloudRequests.map { docs ->
            docs.filter { it.status == "PENDING" }.map { doc ->
                val isIncoming = doc.toUid == cloudUid
                val otherUser = if (isIncoming) {
                    User(
                        id = doc.fromUid,
                        name = doc.fromName.ifBlank { doc.fromUsername },
                        username = doc.fromUsername,
                        avatarUrl = doc.fromAvatarUrl.ifBlank { DEFAULT_AVATAR },
                        isCloseFriend = false
                    )
                } else {
                    User(
                        id = doc.toUid,
                        name = doc.toName.ifBlank { doc.toUsername },
                        username = doc.toUsername,
                        avatarUrl = doc.toAvatarUrl.ifBlank { DEFAULT_AVATAR },
                        isCloseFriend = false
                    )
                }
                CircleRequest(
                    id = doc.id,
                    user = otherUser,
                    status = if (isIncoming) CircleRequestStatus.PENDING_INCOMING else CircleRequestStatus.PENDING_OUTGOING,
                    timestamp = formatTimestamp(doc.updatedAt ?: doc.createdAt),
                    note = doc.note
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    } else {
        repository.circleRequests
    }

    val conversations: StateFlow<List<Conversation>> = if (isCloudSyncEnabled && cloudUid != null) {
        combine(
            _cloudConversations,
            _cloudActiveMessages,
            _activeConversationId,
            _cloudKnownUsers
        ) { convDocs, activeMsgs, activeId, known ->
            convDocs.map { doc ->
                val otherUids = doc.memberUids.filter { it != cloudUid }
                val participants = otherUids.map { uid ->
                    known[uid] ?: User(
                        id = uid,
                        name = doc.memberNames[uid] ?: "Friend",
                        username = doc.memberUsernames[uid] ?: "friend",
                        avatarUrl = doc.memberAvatars[uid]?.ifBlank { DEFAULT_AVATAR } ?: DEFAULT_AVATAR,
                        isCloseFriend = true
                    )
                }
                val primaryFriend = participants.firstOrNull() ?: User(
                    id = doc.creatorUid,
                    name = doc.memberNames[doc.creatorUid] ?: "Circle Friend",
                    username = doc.memberUsernames[doc.creatorUid] ?: "friend",
                    avatarUrl = doc.memberAvatars[doc.creatorUid]?.ifBlank { DEFAULT_AVATAR } ?: DEFAULT_AVATAR
                )
                val mappedMsgs = if (doc.id == activeId) {
                    activeMsgs.map { msg ->
                        ChatMessage(
                            id = msg.id,
                            senderId = msg.senderUid,
                            text = msg.text.ifBlank { null },
                            mediaUrl = msg.mediaUrl.ifBlank { null },
                            isVoiceNote = msg.voiceNote,
                            voiceDurationSec = msg.voiceDurationSec,
                            timestamp = formatTimestamp(msg.createdAt),
                            isRead = true,
                            senderName = msg.senderName.ifBlank { null }
                        )
                    }
                } else emptyList()

                Conversation(
                    id = doc.id,
                    friend = primaryFriend,
                    lastMessage = doc.lastMessage.ifBlank { "Start chatting" },
                    timestamp = formatTimestamp(doc.updatedAt ?: doc.createdAt),
                    unreadCount = 0,
                    messages = mappedMsgs,
                    isGroup = doc.groupChat,
                    groupName = doc.groupName.ifBlank { null },
                    groupEmoji = doc.groupEmoji.ifBlank { "🟣" },
                    participants = participants
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    } else {
        repository.conversations
    }

    private val _savedPostIds = MutableStateFlow<Set<String>>(emptySet())

    val posts: StateFlow<List<Post>> = if (isCloudSyncEnabled && cloudUid != null) {
        combine(
            _cloudPosts,
            _cloudActiveComments,
            _activeCommentPostId,
            _savedPostIds
        ) { postDocs, activeComments, activePostId, savedIds ->
            postDocs.map { doc ->
                val postType = try { PostType.valueOf(doc.type) } catch (_: Exception) { PostType.PHOTO }
                val reactionCounts = ReactionType.entries.associateWith { rt ->
                    doc.reactions.values.count { it == rt.name }
                }
                val myReaction = doc.reactions[cloudUid]?.let { name ->
                    try { ReactionType.valueOf(name) } catch (_: Exception) { null }
                }
                val comments = if (doc.id == activePostId) {
                    activeComments.map { c ->
                        Comment(
                            id = c.id,
                            postId = doc.id,
                            author = User(
                                id = c.authorUid,
                                name = c.authorName.ifBlank { c.authorUsername },
                                username = c.authorUsername,
                                avatarUrl = c.authorAvatarUrl.ifBlank { DEFAULT_AVATAR }
                            ),
                            text = c.text,
                            timestamp = formatTimestamp(c.createdAt)
                        )
                    }
                } else emptyList()

                Post(
                    id = doc.id,
                    author = User(
                        id = doc.authorUid,
                        name = doc.authorName.ifBlank { doc.authorUsername },
                        username = doc.authorUsername,
                        avatarUrl = doc.authorAvatarUrl.ifBlank { DEFAULT_AVATAR },
                        isCloseFriend = true
                    ),
                    type = postType,
                    mediaUrl = doc.mediaUrl.ifBlank { null },
                    thoughtText = doc.thoughtText.ifBlank { null },
                    thoughtGradientIndex = doc.thoughtGradientIndex,
                    filterName = doc.filterName.ifBlank { "Original" },
                    caption = doc.caption,
                    location = doc.location.ifBlank { null },
                    isCloseFriendsOnly = doc.closeFriendsOnly,
                    timestamp = formatTimestamp(doc.createdAt),
                    reactions = reactionCounts,
                    userReaction = myReaction,
                    comments = comments,
                    isSaved = doc.id in savedIds
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    } else {
        repository.posts
    }

    val notifications: StateFlow<List<NotificationItem>> = if (isCloudSyncEnabled && cloudUid != null) {
        _cloudRequests.map { reqs ->
            reqs.mapNotNull { doc ->
                when {
                    doc.status == "PENDING" && doc.toUid == cloudUid -> {
                        NotificationItem(
                            id = "req_${doc.id}",
                            user = User(
                                id = doc.fromUid,
                                name = doc.fromName.ifBlank { doc.fromUsername },
                                username = doc.fromUsername,
                                avatarUrl = doc.fromAvatarUrl.ifBlank { DEFAULT_AVATAR }
                            ),
                            type = NotificationType.CIRCLE_REQUEST,
                            text = "sent you a Close Circle request",
                            timestamp = formatTimestamp(doc.updatedAt ?: doc.createdAt)
                        )
                    }
                    doc.status == "ACCEPTED" && doc.fromUid == cloudUid -> {
                        NotificationItem(
                            id = "acc_${doc.id}",
                            user = User(
                                id = doc.toUid,
                                name = doc.toName.ifBlank { doc.toUsername },
                                username = doc.toUsername,
                                avatarUrl = doc.toAvatarUrl.ifBlank { DEFAULT_AVATAR },
                                isCloseFriend = true
                            ),
                            type = NotificationType.NEW_CIRCLE_FRIEND,
                            text = "accepted your Close Circle request 🟢",
                            timestamp = formatTimestamp(doc.updatedAt ?: doc.createdAt)
                        )
                    }
                    else -> null
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    } else {
        repository.notifications
    }

    val streakCount: StateFlow<Int> = if (isCloudSyncEnabled) {
        _cloudProfile.map { it?.streakCount ?: 1 }.stateIn(viewModelScope, SharingStarted.Eagerly, 1)
    } else {
        repository.streakCount
    }

    // Explore Search
    private val _exploreSearchQuery = MutableStateFlow("")
    val exploreSearchQuery: StateFlow<String> = _exploreSearchQuery.asStateFlow()

    private val _selectedExploreTag = MutableStateFlow<String?>(null)
    val selectedExploreTag: StateFlow<String?> = _selectedExploreTag.asStateFlow()

    // Active Voice Note Playing ID
    private val _playingVoiceNoteId = MutableStateFlow<String?>(null)
    val playingVoiceNoteId: StateFlow<String?> = _playingVoiceNoteId.asStateFlow()

    // Flying emoji reaction animation state
    private val _reactionBurst = MutableStateFlow<Pair<String, ReactionType>?>(null)
    val reactionBurst: StateFlow<Pair<String, ReactionType>?> = _reactionBurst.asStateFlow()

    init {
        if (!isCloudSyncEnabled) {
            // Observe local auth state for offline/unit-test mode
            viewModelScope.launch {
                isAuthenticated.collect { authed ->
                    if (!authed) {
                        _screenStack.value = listOf(Screen.Auth)
                    } else if (_screenStack.value.firstOrNull() == Screen.Auth) {
                        _screenStack.value = listOf(Screen.Feed)
                    }
                }
            }
        } else if (cloudRepository != null && cloudUid != null) {
            // Start real-time Firestore listeners scoped to the signed-in UID
            viewModelScope.launch {
                cloudRepository.observeUserProfile(cloudUid)
                    .catch { exc -> _cloudBannerMessage.value = exc.localizedMessage }
                    .collect { _cloudProfile.value = it }
            }
            viewModelScope.launch {
                cloudRepository.observeCircleMemberProfiles(cloudUid)
                    .catch { /* reverse profiles optional */ }
                    .collect { _cloudReverseMembers.value = it }
            }
            viewModelScope.launch {
                cloudRepository.observeCircleRequests(cloudUid)
                    .catch { exc -> _cloudBannerMessage.value = exc.localizedMessage }
                    .collect { _cloudRequests.value = it }
            }
            viewModelScope.launch {
                combine(_cloudProfile, _cloudRequests) { profile, reqs -> profile to reqs }
                    .collect { (profile, reqs) ->
                        if (profile != null && reqs.isNotEmpty()) {
                            cloudRepository.syncAcceptedOutgoingRequests(cloudUid, profile, reqs)
                        }
                    }
            }
            viewModelScope.launch {
                cloudRepository.observeConversations(cloudUid)
                    .catch { exc -> _cloudBannerMessage.value = exc.localizedMessage }
                    .collect { _cloudConversations.value = it }
            }
            viewModelScope.launch {
                _activeConversationId
                    .flatMapLatest { convId ->
                        if (convId == null) flowOf(emptyList())
                        else cloudRepository.observeMessages(convId, cloudUid)
                            .catch { exc ->
                                _cloudBannerMessage.value = exc.localizedMessage
                                emit(emptyList())
                            }
                    }
                    .collect { _cloudActiveMessages.value = it }
            }
            viewModelScope.launch {
                cloudRepository.observePosts(cloudUid)
                    .catch { exc -> _cloudBannerMessage.value = exc.localizedMessage }
                    .collect { _cloudPosts.value = it }
            }
            viewModelScope.launch {
                _activeCommentPostId
                    .flatMapLatest { postId ->
                        if (postId == null) flowOf(emptyList())
                        else cloudRepository.observeComments(postId, cloudUid)
                            .catch { exc ->
                                _cloudBannerMessage.value = exc.localizedMessage
                                emit(emptyList())
                            }
                    }
                    .collect { _cloudActiveComments.value = it }
            }
        }
    }

    fun addCircleMember(user: User): Boolean {
        if (!isCloudSyncEnabled) return repository.addCircleMember(user)
        // In cloud mode, adding members goes through mutual @handle Circle Requests
        sendCircleRequestByHandle(user.username, user.name, "Join my Close Circle on ORBYN!")
        return true
    }

    fun removeCircleMember(userId: String) {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.removeCircleMember(userId)
            return
        }
        viewModelScope.launch {
            cloudRepository.removeCircleMember(userId)
                .onFailure { _cloudBannerMessage.value = it.localizedMessage }
        }
    }

    fun incrementStreak() {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.incrementStreak()
            return
        }
        val next = streakCount.value + 1
        viewModelScope.launch {
            cloudRepository.incrementStreak(next)
        }
    }

    fun sendCircleRequest(user: User, note: String = "") {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.sendCircleRequest(user, note)
            return
        }
        sendCircleRequestByHandle(user.username, user.name, note)
    }

    fun sendCircleRequestByHandle(
        handle: String,
        displayName: String? = null,
        note: String = "",
        onResult: ((Result<String>) -> Unit)? = null
    ): Boolean {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            val ok = repository.sendCircleRequestByHandle(handle, displayName, note)
            if (ok) {
                onResult?.invoke(Result.success("Circle request sent to @${handle.trim().removePrefix("@")}"))
            } else {
                onResult?.invoke(Result.failure(IllegalArgumentException("Enter a valid @handle.")))
            }
            return ok
        }
        val clean = handle.trim().removePrefix("@")
        if (clean.isBlank()) return false
        viewModelScope.launch {
            val res = cloudRepository.sendCircleRequestByHandle(clean, note)
            res.onSuccess { msg -> _cloudBannerMessage.value = msg }
            res.onFailure { err -> _cloudBannerMessage.value = err.localizedMessage }
            onResult?.invoke(res)
        }
        return true
    }

    fun cancelCircleRequest(requestId: String) {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.cancelCircleRequest(requestId)
            return
        }
        viewModelScope.launch {
            cloudRepository.declineOrCancelCircleRequest(requestId)
                .onFailure { _cloudBannerMessage.value = it.localizedMessage }
        }
    }

    fun cancelCircleRequestForUser(userId: String) {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.cancelCircleRequestForUser(userId)
            return
        }
        val req = _cloudRequests.value.firstOrNull {
            it.fromUid == cloudUid && it.toUid == userId && it.status == "PENDING"
        } ?: return
        cancelCircleRequest(req.id)
    }

    fun acceptCircleRequest(requestId: String): Boolean {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            return repository.acceptCircleRequest(requestId)
        }
        if (circleMembers.value.size >= 12) return false
        val reqDoc = _cloudRequests.value.firstOrNull { it.id == requestId } ?: return false
        viewModelScope.launch {
            cloudRepository.acceptCircleRequest(reqDoc)
                .onSuccess { _cloudBannerMessage.value = "${reqDoc.fromName} joined your Close Circle!" }
                .onFailure { _cloudBannerMessage.value = it.localizedMessage }
        }
        return true
    }

    fun declineCircleRequest(requestId: String) {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.declineCircleRequest(requestId)
            return
        }
        viewModelScope.launch {
            cloudRepository.declineOrCancelCircleRequest(requestId)
                .onFailure { _cloudBannerMessage.value = it.localizedMessage }
        }
    }

    fun createGroupChat(
        groupName: String,
        groupEmoji: String,
        memberIds: List<String>,
        onCreated: ((Result<String>) -> Unit)? = null
    ): String? {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            val conv = repository.createGroupConversation(groupName, groupEmoji, memberIds)
            if (conv != null) {
                onCreated?.invoke(Result.success(conv.id))
            } else {
                onCreated?.invoke(Result.failure(IllegalArgumentException("Enter a group name and select members.")))
            }
            return conv?.id
        }
        val available = friends.value
        val selected = available.filter { it.id in memberIds }.take(12)
        if (groupName.trim().isBlank() || selected.isEmpty()) {
            onCreated?.invoke(Result.failure(IllegalArgumentException("Enter a group name and select members.")))
            return null
        }
        viewModelScope.launch {
            val res = cloudRepository.createGroupConversation(
                groupName = groupName,
                groupEmoji = groupEmoji,
                me = currentUser.value,
                members = selected
            )
            res.onFailure { _cloudBannerMessage.value = it.localizedMessage }
            onCreated?.invoke(res)
        }
        return null
    }

    fun addMemberToGroup(conversationId: String, user: User) {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.addMemberToGroup(conversationId, user)
            return
        }
        viewModelScope.launch {
            cloudRepository.addMemberToGroup(conversationId, user)
                .onFailure { _cloudBannerMessage.value = it.localizedMessage }
        }
    }

    fun removeMemberFromGroup(conversationId: String, userId: String) {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.removeMemberFromGroup(conversationId, userId)
            return
        }
        viewModelScope.launch {
            cloudRepository.removeMemberFromGroup(conversationId, userId)
                .onFailure { _cloudBannerMessage.value = it.localizedMessage }
        }
    }

    fun navigateTo(screen: Screen) {
        _screenStack.update { stack ->
            if (screen is Screen.Feed || screen is Screen.Explore || screen is Screen.Notifications || screen is Screen.Profile) {
                listOf(screen)
            } else {
                stack + screen
            }
        }
    }

    fun navigateBack(): Boolean {
        if (_screenStack.value.size > 1) {
            _screenStack.update { it.dropLast(1) }
            return true
        }
        return false
    }

    fun toggleCloseFriendsFilter() {
        repository.toggleFeedFilterCloseFriends()
    }

    fun reactToPost(postId: String, reaction: ReactionType) {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.reactToPost(postId, reaction)
        } else {
            val doc = _cloudPosts.value.firstOrNull { it.id == postId }
            if (doc != null) {
                viewModelScope.launch {
                    cloudRepository.toggleReaction(postId, doc.reactions, reaction)
                        .onFailure { _cloudBannerMessage.value = it.localizedMessage }
                }
            }
        }
        _reactionBurst.value = Pair(postId, reaction)
        viewModelScope.launch {
            delay(1200)
            if (_reactionBurst.value?.first == postId) {
                _reactionBurst.value = null
            }
        }
    }

    fun openComments(postId: String) {
        _activeCommentPostId.value = postId
    }

    fun closeComments() {
        _activeCommentPostId.value = null
    }

    fun addComment(postId: String, text: String) {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.addComment(postId, text)
            return
        }
        val doc = _cloudPosts.value.firstOrNull { it.id == postId } ?: return
        viewModelScope.launch {
            cloudRepository.addComment(
                postId = postId,
                author = currentUser.value,
                visibleToUids = doc.visibleToUids,
                text = text
            ).onFailure { _cloudBannerMessage.value = it.localizedMessage }
        }
    }

    fun toggleSavePost(postId: String) {
        if (!isCloudSyncEnabled) {
            repository.toggleSavePost(postId)
            return
        }
        _savedPostIds.update { set ->
            if (postId in set) set - postId else set + postId
        }
    }

    fun openStoryViewer(index: Int) {
        navigateTo(Screen.StoryViewer(index))
    }

    fun markStorySeen(userId: String) {
        repository.markStorySeen(userId)
    }

    fun openChatDetail(conversationId: String) {
        _activeConversationId.value = conversationId
        navigateTo(Screen.ChatDetail(conversationId))
    }

    fun sendMessage(
        conversationId: String,
        text: String?,
        isVoiceNote: Boolean = false,
        voiceDuration: Int = 0,
        mediaUrl: String? = null
    ) {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.sendMessage(conversationId, text, isVoiceNote, voiceDuration, mediaUrl)
            viewModelScope.launch {
                delay(1800)
                repository.simulateFriendReply(conversationId)
            }
            return
        }
        val conv = conversations.value.firstOrNull { it.id == conversationId } ?: return
        viewModelScope.launch {
            cloudRepository.sendMessage(
                conversation = conv,
                me = currentUser.value,
                text = text,
                isVoiceNote = isVoiceNote,
                voiceDurationSec = voiceDuration,
                mediaUrl = mediaUrl
            ).onFailure { _cloudBannerMessage.value = it.localizedMessage }
        }
    }

    fun togglePlayVoiceNote(messageId: String) {
        if (_playingVoiceNoteId.value == messageId) {
            _playingVoiceNoteId.value = null
        } else {
            _playingVoiceNoteId.value = messageId
            viewModelScope.launch {
                delay(3000)
                if (_playingVoiceNoteId.value == messageId) {
                    _playingVoiceNoteId.value = null
                }
            }
        }
    }

    fun createPost(
        type: PostType,
        mediaUrl: String?,
        thoughtText: String?,
        filterName: String,
        caption: String,
        location: String?,
        taggedFriends: List<String>,
        isCloseFriendsOnly: Boolean
    ) {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.createPost(
                type,
                mediaUrl,
                thoughtText,
                filterName,
                caption,
                location,
                taggedFriends,
                isCloseFriendsOnly
            )
            navigateBack()
            return
        }
        viewModelScope.launch {
            cloudRepository.createPost(
                author = currentUser.value,
                circleMemberUids = circleMembers.value.map { it.id },
                type = type,
                mediaUrl = mediaUrl,
                thoughtText = thoughtText,
                filterName = filterName,
                caption = caption,
                location = location,
                isCloseFriendsOnly = isCloseFriendsOnly
            ).onSuccess {
                repository.clearDraft()
            }.onFailure {
                _cloudBannerMessage.value = it.localizedMessage
            }
        }
        navigateBack()
    }

    fun saveDraft(
        caption: String,
        type: PostType,
        mediaUrl: String?,
        thoughtText: String,
        filterName: String,
        location: String,
        isCloseFriendsOnly: Boolean
    ) {
        repository.saveDraft(
            CircleRepository.PostDraft(
                caption,
                type,
                mediaUrl,
                thoughtText,
                filterName,
                location,
                isCloseFriendsOnly
            )
        )
    }

    fun clearDraft() {
        repository.clearDraft()
    }

    fun updateSearchQuery(query: String) {
        _exploreSearchQuery.value = query
    }

    fun selectExploreTag(tag: String?) {
        _selectedExploreTag.value = tag
    }

    fun updateProfile(name: String, username: String, bio: String, avatarUrl: String, statusText: String) {
        if (!isCloudSyncEnabled || cloudRepository == null) {
            repository.updateProfile(name, username, bio, avatarUrl, statusText)
            return
        }
        viewModelScope.launch {
            cloudRepository.updateProfile(name, username, bio, avatarUrl, statusText)
                .onSuccess { _cloudBannerMessage.value = "Profile synced to your Circle" }
                .onFailure { _cloudBannerMessage.value = it.localizedMessage }
        }
    }

    fun login(email: String, username: String) {
        repository.login(email, username)
        _screenStack.value = listOf(Screen.Feed)
    }

    fun logout() {
        if (cloudRepository != null && appContext != null) {
            viewModelScope.launch {
                cloudRepository.signOut(appContext)
            }
        } else {
            repository.logout()
        }
    }

    fun getFriends(): List<User> = friends.value

    // Feed Options Controls
    fun setFeedFilterMode(mode: FeedFilterMode) = repository.setFeedFilterMode(mode)
    fun setFeedDisplayDensity(density: FeedDisplayDensity) = repository.setFeedDisplayDensity(density)

    // Security Settings Controls
    fun updateSecuritySettings(settings: SecuritySettings) = repository.updateSecuritySettings(settings)

    fun regenerateSecurityKeys() {
        val chars = "0123456789ABCDEF"
        val chunks = (1..8).map {
            (1..2).map { chars.random() }.joinToString("")
        }.joinToString(":")
        val newFingerprint = "SHA256:$chunks"
        val current = securitySettings.value
        updateSecuritySettings(current.copy(safetyFingerprint = newFingerprint))
    }

    // Support Bot & FAQ Assistant State
    private val _supportMessages = MutableStateFlow<List<SupportMessage>>(
        listOf(
            SupportMessage(
                id = "msg_welcome",
                isFromBot = true,
                text = "Hi there! 👋 I'm Orbit, your Circle Support & Security Assistant.\n\nAsk me anything about fixing Google Play download issues, setting up invite-only privacy, configuring biometric lock, or editing your profile."
            )
        )
    )
    val supportMessages: StateFlow<List<SupportMessage>> = _supportMessages.asStateFlow()

    fun sendSupportQuery(rawQuery: String) {
        val query = rawQuery.trim()
        if (query.isBlank()) return

        val userMsg = SupportMessage(
            id = "u_${System.currentTimeMillis()}",
            isFromBot = false,
            text = query
        )
        _supportMessages.value = _supportMessages.value + userMsg

        viewModelScope.launch {
            delay(350)
            val normalized = query.lowercase(Locale.ROOT)
            val botResponse: SupportMessage = when {
                normalized.contains("download") || normalized.contains("play store") || normalized.contains("age") || normalized.contains("restriction") || normalized.contains("wife") -> {
                    SupportMessage(
                        id = "b_${System.currentTimeMillis()}",
                        isFromBot = true,
                        text = "📱 **Fixing Google Play Age Restriction & Downloads:**\n\n1. **Retake Content Questionnaire:** In Google Play Console under *Policy > App Content > Content Ratings*, answer 'No' to explicit content/violence. This drops the rating from 18+ to Teen/PEGI 12.\n2. **Target Audience:** Select 13–15, 16–17, and 18+.\n3. **If in Internal Testing:** Make sure your wife's email is in the *Internal testing > Testers* list, and she clicks the web opt-in invite link.\n4. **Device Check:** Check *Play Store > Settings > Family > Parental Controls*.",
                        actionLabel = "Open Security Vault",
                        actionType = "SECURITY_VAULT"
                    )
                }
                normalized.contains("invite") || normalized.contains("friend") || normalized.contains("stranger") || normalized.contains("private") -> {
                    SupportMessage(
                        id = "b_${System.currentTimeMillis()}",
                        isFromBot = true,
                        text = "🔒 **Strict Invite-Only Circle:**\n\nYes! When 'Strict Invite-Only' is turned ON in your Security Vault:\n• Only mutual, accepted friends can see your moments, stories, or send direct messages.\n• Your profile will never appear in global public search or directories.",
                        actionLabel = "Check Security Settings",
                        actionType = "SECURITY_VAULT"
                    )
                }
                normalized.contains("security") || normalized.contains("encrypt") || normalized.contains("e2ee") || normalized.contains("key") || normalized.contains("vault") -> {
                    SupportMessage(
                        id = "b_${System.currentTimeMillis()}",
                        isFromBot = true,
                        text = "🛡️ **Security Architecture:**\n\n• **End-to-End Encryption:** Curve25519 key exchange + ChaCha20-Poly1305 and AES-256-GCM.\n• **Screenshot Shield:** Blocks OS screenshot capture on private moments.\n• **Anti-Leak Watermarks:** Invisible cryptographic signature embeds in shared media.\n• **Key Rotation:** You can tap 'Rotate Keys' in the Security Vault anytime.",
                        actionLabel = "Open Security Vault",
                        actionType = "SECURITY_VAULT"
                    )
                }
                normalized.contains("nude") || normalized.contains("nudity") || normalized.contains("abuse") || normalized.contains("harass") || normalized.contains("safety") -> {
                    SupportMessage(
                        id = "b_${System.currentTimeMillis()}",
                        isFromBot = true,
                        text = "🛑 **On-Device Safety & Anti-Abuse Guard:**\n\n• Real-time client-side keyword and skin-chroma analysis screens posts, captions, and comments *before* they are shared.\n• Zero cloud surveillance: your media is never sent unencrypted to external servers.\n• You can also report and instantly hide any post directly from the moment card.",
                        actionLabel = "View Safety Guard",
                        actionType = "SECURITY_VAULT"
                    )
                }
                normalized.contains("photo") || normalized.contains("avatar") || normalized.contains("picture") || normalized.contains("edit") -> {
                    SupportMessage(
                        id = "b_${System.currentTimeMillis()}",
                        isFromBot = true,
                        text = "📸 **Updating Your Profile Picture:**\n\n1. Go to your Profile tab.\n2. Tap directly on your avatar (or tap 'Account & Profile' in Settings).\n3. Tap 'Upload from Gallery' to pick any photo from your phone, or pick one of the aesthetic presets!\n4. Tap 'Save' to apply instantly.",
                        actionLabel = "Go to Profile",
                        actionType = "PROFILE"
                    )
                }
                normalized.contains("call") || normalized.contains("video") || normalized.contains("audio") || normalized.contains("voice") -> {
                    SupportMessage(
                        id = "b_${System.currentTimeMillis()}",
                        isFromBot = true,
                        text = "📞 **Encrypted Calling:**\n\n• Start a 1-on-1 Voice or Video call inside any chat.\n• Calls feature peer-to-peer encryption with a verified safety fingerprint.\n• You can enable 'Relay Calling' in the Vault to protect your IP address.",
                        actionLabel = "Open Security Vault",
                        actionType = "SECURITY_VAULT"
                    )
                }
                normalized.contains("request") || normalized.contains("group") || normalized.contains("manual") || normalized.contains("guide") || normalized.contains("how") -> {
                    SupportMessage(
                        id = "b_${System.currentTimeMillis()}",
                        isFromBot = true,
                        text = "📖 **Requests, Groups & User Manual:**\n\n• **Send a Request:** Go to *Explore → People*, tap *+ @Handle*, and enter your friend's @username.\n• **Accept Requests:** Review incoming requests in *Explore → People* or the *Activity* screen.\n• **Create a Group Chat:** Open *Messages*, tap *New Group*, pick a group name & friends, and tap *Create Group*.\n• **Full Guide:** Open the complete step-by-step **User Manual** right below.",
                        actionLabel = "Open User Manual",
                        actionType = "USER_MANUAL"
                    )
                }
                else -> {
                    SupportMessage(
                        id = "b_${System.currentTimeMillis()}",
                        isFromBot = true,
                        text = "I received your question: \"$query\". Circle is built with zero advertising and strict close-friends privacy. Tap below to open the full ORBYN User Manual or check the Security Vault.",
                        actionLabel = "Open User Manual",
                        actionType = "USER_MANUAL"
                    )
                }
            }
            _supportMessages.value = _supportMessages.value + botResponse
        }
    }

    companion object {
        private const val DEFAULT_AVATAR =
            "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400&auto=format&fit=crop&q=80"

        private fun formatTimestamp(ts: Timestamp?): String {
            val date = ts?.toDate() ?: return "Just now"
            val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
            val mins = diffMs / 60_000L
            return when {
                mins < 1 -> "Just now"
                mins < 60 -> "${mins}m ago"
                mins < 1440 -> "${mins / 60}h ago"
                else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(date.time))
            }
        }

        fun provideFactory(
            context: Context,
            cloudRepository: OrbynCloudRepository? = null,
            themeStore: ThemePreferenceStore? = null
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appCtx = context.applicationContext
                    val db = OrbynDatabase.getInstance(appCtx)
                    val repo = CircleRepository(db)
                    val store = themeStore ?: ThemePreferencesRepository(appCtx)
                    return CircleViewModel(
                        repository = repo,
                        themePreferenceStore = store,
                        cloudRepository = cloudRepository,
                        appContext = appCtx
                    ) as T
                }
            }
    }
}
