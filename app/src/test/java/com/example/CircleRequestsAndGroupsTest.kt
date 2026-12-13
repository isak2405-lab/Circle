package com.example

import com.example.data.local.InMemoryThemePreferenceStore
import com.example.data.model.CircleRequestStatus
import com.example.data.repository.CircleRepository
import com.example.ui.CircleViewModel
import com.example.ui.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CircleRequestsAndGroupsTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `send and cancel outgoing circle request by handle`() {
        val viewModel = CircleViewModel(
            repository = CircleRepository(),
            themePreferenceStore = InMemoryThemePreferenceStore()
        )

        val sent = viewModel.sendCircleRequestByHandle("@jordan", "Jordan Lee", "Join my circle!")
        assertTrue(sent)

        val outgoing = viewModel.circleRequests.value.firstOrNull {
            it.user.username == "jordan" && it.status == CircleRequestStatus.PENDING_OUTGOING
        }
        assertNotNull(outgoing)

        viewModel.cancelCircleRequest(outgoing!!.id)
        assertFalse(viewModel.circleRequests.value.any { it.id == outgoing.id })
    }

    @Test
    fun `accepting incoming circle request adds member to circle and creates conversation`() {
        val viewModel = CircleViewModel(
            repository = CircleRepository(),
            themePreferenceStore = InMemoryThemePreferenceStore()
        )

        val incoming = viewModel.circleRequests.value.first {
            it.status == CircleRequestStatus.PENDING_INCOMING
        }
        val initialSize = viewModel.circleMembers.value.size

        val accepted = viewModel.acceptCircleRequest(incoming.id)
        assertTrue(accepted)
        assertEquals(initialSize + 1, viewModel.circleMembers.value.size)
        assertTrue(viewModel.circleMembers.value.any { it.id == incoming.user.id })
        assertFalse(viewModel.circleRequests.value.any { it.id == incoming.id })
        assertTrue(viewModel.conversations.value.any { !it.isGroup && it.friend.id == incoming.user.id })
    }

    @Test
    fun `declining incoming circle request removes it without adding to circle`() {
        val viewModel = CircleViewModel(
            repository = CircleRepository(),
            themePreferenceStore = InMemoryThemePreferenceStore()
        )

        val incoming = viewModel.circleRequests.value.first {
            it.status == CircleRequestStatus.PENDING_INCOMING
        }
        val initialSize = viewModel.circleMembers.value.size

        viewModel.declineCircleRequest(incoming.id)
        assertEquals(initialSize, viewModel.circleMembers.value.size)
        assertFalse(viewModel.circleRequests.value.any { it.id == incoming.id })
    }

    @Test
    fun `create group chat supports adding and removing members and navigating to UserManual`() {
        val viewModel = CircleViewModel(
            repository = CircleRepository(),
            themePreferenceStore = InMemoryThemePreferenceStore()
        )

        val groupId = viewModel.createGroupChat(
            groupName = "Sunday Coffee Crew",
            groupEmoji = "☕️",
            memberIds = listOf("u_1", "u_2")
        )
        assertNotNull(groupId)

        val group = viewModel.conversations.value.first { it.id == groupId }
        assertTrue(group.isGroup)
        assertEquals("Sunday Coffee Crew", group.groupName)
        assertEquals("☕️", group.groupEmoji)
        assertEquals(2, group.participants.size)

        val extraFriend = viewModel.friends.value.first { it.id == "u_3" }
        viewModel.addMemberToGroup(groupId!!, extraFriend)
        assertEquals(3, viewModel.conversations.value.first { it.id == groupId }.participants.size)

        viewModel.removeMemberFromGroup(groupId, "u_2")
        assertEquals(2, viewModel.conversations.value.first { it.id == groupId }.participants.size)

        viewModel.navigateTo(Screen.Profile)
        viewModel.navigateTo(Screen.UserManual)
        assertEquals(Screen.UserManual, viewModel.currentScreen.value)
        assertTrue(viewModel.navigateBack())
        assertEquals(Screen.Profile, viewModel.currentScreen.value)
    }
}
