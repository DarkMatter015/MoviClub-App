package com.moviclub.app.features.social

import androidx.lifecycle.SavedStateHandle
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.local.entity.RecordingIntensitySampleEntity
import com.moviclub.app.core.data.local.entity.RecordingRoutePointEntity
import com.moviclub.app.core.data.local.entity.WorkoutEntity
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.ChatRepository
import com.moviclub.app.core.data.repository.FeedRepository
import com.moviclub.app.core.data.repository.SocialRepository
import com.moviclub.app.core.domain.model.AuthSessionResult
import com.moviclub.app.core.domain.model.ChatMessage
import com.moviclub.app.core.domain.model.ChatReactionType
import com.moviclub.app.core.domain.model.FeedFilter
import com.moviclub.app.core.domain.model.FeedPost
import com.moviclub.app.core.domain.model.FeedReactionType
import com.moviclub.app.core.domain.model.FriendRequestItem
import com.moviclub.app.core.domain.model.FriendSummary
import com.moviclub.app.core.domain.model.GroupDetail
import com.moviclub.app.core.domain.model.GroupVisibility
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.MonthlyHistoryRecord
import com.moviclub.app.core.domain.model.PostVisibility
import com.moviclub.app.core.domain.model.RankingEntry
import com.moviclub.app.core.domain.model.RankingScope
import com.moviclub.app.core.domain.model.SocialGroup
import com.moviclub.app.core.domain.model.SocialTab
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.UserSearchResult
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.sync.NetworkMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial tab is read from SavedStateHandle`() = runTest(testDispatcher) {
        val vm = createViewModel(initialTab = "rankings", online = true)
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(SocialTab.RANKINGS, vm.uiState.value.selectedTab)
        collectJob.cancel()
    }

    @Test
    fun `offline blocks create post and emits offline message`() = runTest(testDispatcher) {
        val vm = createViewModel(initialTab = "feed", online = false)
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isOnline)
        vm.onAction(SocialAction.OpenCreatePost)
        val effect = vm.effects.first()
        assertTrue(effect is SocialEffect.ShowMessage)
        assertEquals(
            SocialViewModel.OFFLINE_BLOCK_MESSAGE,
            (effect as SocialEffect.ShowMessage).message
        )
        collectJob.cancel()
    }

    @Test
    fun `online feed filter and reaction toggle update feed repository`() = runTest(testDispatcher) {
        val feedRepo = FakeFeedRepository()
        val vm = createViewModel(initialTab = "feed", online = true, feedRepo = feedRepo)
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onAction(SocialAction.SelectFeedFilter(FeedFilter.FRIENDS))
        advanceUntilIdle()
        assertEquals(FeedFilter.FRIENDS, vm.uiState.value.feedFilter)

        vm.onAction(SocialAction.TogglePostReaction("p1", FeedReactionType.FIRE))
        advanceUntilIdle()
        assertEquals("p1" to FeedReactionType.FIRE, feedRepo.lastToggledReaction)
        collectJob.cancel()
    }

    private fun createViewModel(
        initialTab: String,
        online: Boolean,
        feedRepo: FakeFeedRepository = FakeFeedRepository()
    ): SocialViewModel = SocialViewModel(
        savedStateHandle = SavedStateHandle(mapOf("tab" to initialTab)),
        authRepository = FakeAuthRepository(),
        feedRepository = feedRepo,
        socialRepository = FakeSocialRepository(),
        chatRepository = FakeChatRepository(),
        workoutDao = FakeWorkoutDao(),
        networkMonitor = FakeNetworkMonitor(online)
    )

    private class FakeNetworkMonitor(online: Boolean) : NetworkMonitor {
        private val flow = MutableStateFlow(online)
        override val isOnline: Flow<Boolean> = flow
        override fun isCurrentlyOnline(): Boolean = flow.value
    }

    private class FakeAuthRepository : AuthRepository {
        private val profile = UserProfile(
            uid = "u1",
            displayName = "Valber Sales",
            username = "valber",
            photoUrl = null,
            profileScore = 82,
            currentStreak = 4,
            bestStreak = 7,
            lastWorkoutDate = null,
            weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
            weeklyGoalTarget = 3,
            lastWeeklyBonusWeekKey = null,
            currentMonthKey = "2026-12",
            currentMonthPoints = 650,
            currentLeague = League.SILVER,
            totalWorkouts = 10,
            totalPoints = 1500,
            totalActiveMinutes = 300,
            modalityProgress = emptyMap(),
            isPublicOnGlobalRanking = true,
            createdAt = 1L
        )
        override val currentUserUid: String = "u1"
        override fun observeCurrentUserProfile(): Flow<UserProfile?> = flowOf(profile)
        override fun observePendingSyncCount(): Flow<Int> = flowOf(0)
        override suspend fun getPendingSyncCount(): Int = 0
        override suspend fun resolveSession(): AuthSessionResult = AuthSessionResult.Unauthenticated
        override suspend fun signInWithGoogleIdToken(
            idToken: String,
            onRestoringExistingAccount: () -> Unit
        ): Result<AuthSessionResult> = Result.success(AuthSessionResult.Unauthenticated)
        override suspend fun checkUsernameAvailability(username: String): Result<Boolean> = Result.success(true)
        override suspend fun completeOnboarding(
            displayName: String,
            username: String,
            weeklyGoalType: WeeklyGoalType,
            weeklyGoalTarget: Int
        ): Result<UserProfile> = Result.success(profile)
        override suspend fun signOut() {}
    }

    private class FakeFeedRepository : FeedRepository {
        var lastToggledReaction: Pair<String, FeedReactionType>? = null
        override fun observeFeed(filter: FeedFilter): Flow<List<FeedPost>> = flowOf(emptyList())
        override suspend fun refreshFeed(): Result<Unit> = Result.success(Unit)
        override suspend fun createPost(
            workoutId: String,
            modality: Modality,
            activeDurationSec: Long,
            distanceMeters: Double,
            points: Int,
            weeklyBonusAwarded: Int,
            caption: String,
            photoBase64: String?,
            visibility: PostVisibility,
            caloriesKcal: Int,
            steps: Int,
            averagePaceSecPerKm: Int?,
            totalVolumeKg: Double,
            completedSetsCount: Int,
            exercisesCount: Int,
            routineName: String?
        ): Result<FeedPost> = Result.failure(UnsupportedOperationException())
        override suspend fun toggleReaction(postId: String, reaction: FeedReactionType): Result<Unit> {
            lastToggledReaction = postId to reaction
            return Result.success(Unit)
        }
    }

    private class FakeSocialRepository : SocialRepository {
        override fun observeRanking(scopeKey: String): Flow<List<RankingEntry>> = flowOf(emptyList())
        override suspend fun refreshRanking(scope: RankingScope, monthKey: String, userLeague: League): Result<Unit> = Result.success(Unit)
        override fun observeMonthlyHistory(): Flow<List<MonthlyHistoryRecord>> = flowOf(emptyList())
        override suspend fun refreshMonthlyHistory(): Result<Unit> = Result.success(Unit)
        override fun observeMyGroups(): Flow<List<SocialGroup>> = flowOf(emptyList())
        override suspend fun refreshMyGroups(): Result<Unit> = Result.success(Unit)
        override suspend fun searchPublicGroups(query: String): Result<List<SocialGroup>> = Result.success(emptyList())
        override suspend fun createGroup(name: String, description: String, visibility: GroupVisibility): Result<SocialGroup> = Result.failure(UnsupportedOperationException())
        override suspend fun joinGroupByCode(code: String): Result<SocialGroup> = Result.failure(UnsupportedOperationException())
        override suspend fun joinPublicGroup(groupId: String): Result<SocialGroup> = Result.failure(UnsupportedOperationException())
        override suspend fun getGroupDetail(groupId: String, monthKey: String): Result<GroupDetail> = Result.failure(UnsupportedOperationException())
        override suspend fun updateGroup(groupId: String, name: String, description: String): Result<Unit> = Result.success(Unit)
        override suspend fun leaveGroup(groupId: String): Result<Unit> = Result.success(Unit)
        override suspend fun deleteGroup(groupId: String): Result<Unit> = Result.success(Unit)
        override fun observeFriends(chatPreviews: Flow<Map<String, Pair<String, Long>>>): Flow<List<FriendSummary>> =
            chatPreviews.map { emptyList() }
        override fun observeIncomingFriendRequests(): Flow<List<FriendRequestItem>> = flowOf(emptyList())
        override suspend fun refreshFriends(): Result<Unit> = Result.success(Unit)
        override suspend fun searchUsersByUsername(query: String): Result<List<UserSearchResult>> = Result.success(emptyList())
        override suspend fun sendFriendRequest(targetUid: String): Result<Unit> = Result.success(Unit)
        override suspend fun respondToFriendRequest(requestId: String, accept: Boolean): Result<Unit> = Result.success(Unit)
        override suspend fun removeFriend(friendUid: String): Result<Unit> = Result.success(Unit)
    }

    private class FakeChatRepository : ChatRepository {
        override fun observeChatPreviews(): Flow<Map<String, Pair<String, Long>>> = flowOf(emptyMap())
        override fun observeMessages(friendUid: String): Flow<List<ChatMessage>> = flowOf(emptyList())
        override suspend fun sendMessage(friendUid: String, text: String): Result<Unit> = Result.success(Unit)
        override suspend fun toggleMessageReaction(friendUid: String, messageId: String, reaction: ChatReactionType): Result<Unit> = Result.success(Unit)
    }

    private class FakeWorkoutDao : WorkoutDao {
        override fun observeCompletedWorkouts(uid: String, modality: String?): Flow<List<WorkoutEntity>> = flowOf(emptyList())
        override fun observeWorkoutsByWeek(uid: String, weekKey: String): Flow<List<WorkoutEntity>> = flowOf(emptyList())
        override fun observeWorkoutsSince(uid: String, fromEpochMillis: Long): Flow<List<WorkoutEntity>> = flowOf(emptyList())
        override suspend fun getCompletedWorkoutsSince(uid: String, fromEpochMillis: Long): List<WorkoutEntity> = emptyList()
        override fun observeWorkoutById(id: String): Flow<WorkoutEntity?> = flowOf(null)
        override suspend fun getWorkoutById(id: String): WorkoutEntity? = null
        override fun observePendingSyncCount(): Flow<Int> = flowOf(0)
        override suspend fun getPendingSyncCount(): Int = 0
        override fun observePendingAndFailedWorkouts(): Flow<List<WorkoutEntity>> = flowOf(emptyList())
        override suspend fun getPendingSyncWorkouts(): List<WorkoutEntity> = emptyList()
        override suspend fun resetFailedWorkoutsToPending() {}
        override suspend fun getActiveOrInterruptedWorkout(uid: String): WorkoutEntity? = null
        override suspend fun upsertWorkout(entity: WorkoutEntity) {}
        override suspend fun upsertWorkouts(entities: List<WorkoutEntity>) {}
        override suspend fun updateDescriptionIfUnsynced(id: String, description: String): Int = 0
        override suspend fun deleteIfUnsynced(id: String): Int = 0
        override suspend fun updateSyncStatus(id: String, status: String, attempts: Int, error: String?, syncedAt: Long?) {}
        override suspend fun insertRoutePoint(point: RecordingRoutePointEntity) {}
        override suspend fun getRoutePoints(workoutId: String): List<RecordingRoutePointEntity> = emptyList()
        override suspend fun clearRoutePoints(workoutId: String) {}
        override suspend fun insertIntensitySample(sample: RecordingIntensitySampleEntity) {}
        override suspend fun getIntensitySamples(workoutId: String): List<RecordingIntensitySampleEntity> = emptyList()
        override suspend fun clearIntensitySamples(workoutId: String) {}
    }
}
