package com.moviclub.app.features.social

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.ChatRepository
import com.moviclub.app.core.data.repository.FeedRepository
import com.moviclub.app.core.data.repository.SocialRepository
import com.moviclub.app.core.domain.calculator.SocialGamificationCalculator
import com.moviclub.app.core.domain.model.FeedFilter
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.RankingScope
import com.moviclub.app.core.domain.model.RelationshipState
import com.moviclub.app.core.domain.model.SocialTab
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DateTimeKeys
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel central do Hub Social.
 *
 * Orquestra estado reativo das 3 abas (`Feed`, `Rankings/Grupos`, `Amigos`), sincronização inicial,
 * buscas com debounce para usuários e grupos públicos, progresso semanal e efeitos de navegação.
 */
@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class SocialViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val feedRepository: FeedRepository,
    private val socialRepository: SocialRepository,
    private val chatRepository: ChatRepository,
    private val workoutDao: WorkoutDao,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private data class MutableControlsState(
        val selectedTab: SocialTab = SocialTab.FEED,
        val feedFilter: FeedFilter = FeedFilter.ALL,
        val isFeedRefreshing: Boolean = false,
        val rankingScope: RankingScope = RankingScope.MY_LEAGUE,
        val isRankingRefreshing: Boolean = false,
        val showMonthlyHistorySheet: Boolean = false,
        val isLoadingHistory: Boolean = false,
        val publicGroups: List<com.moviclub.app.core.domain.model.SocialGroup> = emptyList(),
        val publicGroupQuery: String = "",
        val isSearchingGroups: Boolean = false,
        val showJoinGroupSheet: Boolean = false,
        val joinGroupCodeInput: String = "",
        val isJoiningGroup: Boolean = false,
        val userSearchQuery: String = "",
        val userSearchResults: List<com.moviclub.app.core.domain.model.UserSearchResult> = emptyList(),
        val isSearchingUsers: Boolean = false,
        val isFriendsRefreshing: Boolean = false,
        val busyActionIds: Set<String> = emptySet()
    )

    // Mantém a aba selecionada ao abrir por deep link ou parâmetro de rota `social?tab={tab}`.
    private val initialTab = SocialTab.fromRouteArg(savedStateHandle.get<String>("tab"))
    private val controls = MutableStateFlow(MutableControlsState(selectedTab = initialTab))

    private val _effects = Channel<SocialEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var userSearchJob: Job? = null
    private var groupSearchJob: Job? = null

    private val feedFlow = controls
        .flatMapLatest { state -> feedRepository.observeFeed(state.feedFilter) }

    private val rankingFlow = controls
        .flatMapLatest { state ->
            val monthKey = DateTimeKeys.currentMonthKey()
            socialRepository.observeRanking("${monthKey}_${state.rankingScope.name}")
        }

    private val weeklyProgressFlow = authRepository.observeCurrentUserProfile()
        .flatMapLatest { profile ->
            if (profile == null) {
                flowOf(0)
            } else {
                workoutDao.observeWorkoutsByWeek(profile.uid, DateTimeKeys.currentWeekKey())
                    .flatMapLatest { weekWorkouts ->
                        val progress = when (profile.weeklyGoalType) {
                            WeeklyGoalType.WORKOUTS_COUNT -> weekWorkouts.size
                            WeeklyGoalType.POINTS -> weekWorkouts.sumOf { it.points }
                        }
                        flowOf(progress)
                    }
            }
        }

    private val friendsFlow = socialRepository.observeFriends(chatRepository.observeChatPreviews())
    private val requestsFlow = socialRepository.observeIncomingFriendRequests()

    // O combine principal tem limite de 5 fluxos; agrupamos em CoreBundle e CollectionsBundle para compor o SocialUiState.
    private val coreDataFlow = combine(
        networkMonitor.isOnline,
        authRepository.observeCurrentUserProfile(),
        weeklyProgressFlow,
        controls
    ) { isOnline, profile, weeklyProgress, ctrl ->
        CoreBundle(isOnline, profile, weeklyProgress, ctrl)
    }

    private val socialCollectionsFlow = combine(
        feedFlow,
        rankingFlow,
        socialRepository.observeMonthlyHistory(),
        socialRepository.observeMyGroups(),
        friendsFlow,
        requestsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        CollectionsBundle(
            feedPosts = values[0] as List<com.moviclub.app.core.domain.model.FeedPost>,
            rankingEntries = values[1] as List<com.moviclub.app.core.domain.model.RankingEntry>,
            monthlyHistory = values[2] as List<com.moviclub.app.core.domain.model.MonthlyHistoryRecord>,
            myGroups = values[3] as List<com.moviclub.app.core.domain.model.SocialGroup>,
            friends = values[4] as List<com.moviclub.app.core.domain.model.FriendSummary>,
            incomingRequests = values[5] as List<com.moviclub.app.core.domain.model.FriendRequestItem>
        )
    }

    val uiState: StateFlow<SocialUiState> = combine(
        coreDataFlow,
        socialCollectionsFlow
    ) { core, collections ->
        val profile = core.profile
        val ctrl = core.controls
        val currentPoints = profile?.currentMonthPoints ?: 0
        val currentLeague = profile?.currentLeague ?: League.BRONZE
        val effectiveStreak = DateTimeKeys.effectiveStreak(
            currentStreak = profile?.currentStreak ?: 0,
            lastWorkoutDate = profile?.lastWorkoutDate
        )
        val leagueSummary = SocialGamificationCalculator.computeLeagueProgress(
            currentPoints = currentPoints,
            currentLeague = currentLeague,
            entries = collections.rankingEntries,
            currentUid = profile?.uid.orEmpty()
        )

        SocialUiState(
            isOnline = core.isOnline,
            selectedTab = ctrl.selectedTab,
            currentUid = profile?.uid.orEmpty(),
            currentUsername = profile?.username.orEmpty(),
            feedFilter = ctrl.feedFilter,
            feedPosts = collections.feedPosts,
            isFeedRefreshing = ctrl.isFeedRefreshing,
            rankingScope = ctrl.rankingScope,
            rankingEntries = collections.rankingEntries,
            leagueSummary = leagueSummary,
            effectiveStreak = effectiveStreak,
            weeklyGoalType = profile?.weeklyGoalType ?: WeeklyGoalType.WORKOUTS_COUNT,
            weeklyGoalTarget = profile?.weeklyGoalTarget ?: 3,
            weeklyCurrentProgress = core.weeklyProgress,
            isRankingRefreshing = ctrl.isRankingRefreshing,
            monthlyHistory = collections.monthlyHistory,
            showMonthlyHistorySheet = ctrl.showMonthlyHistorySheet,
            isLoadingHistory = ctrl.isLoadingHistory,
            myGroups = collections.myGroups,
            publicGroups = ctrl.publicGroups,
            publicGroupQuery = ctrl.publicGroupQuery,
            isSearchingGroups = ctrl.isSearchingGroups,
            showJoinGroupSheet = ctrl.showJoinGroupSheet,
            joinGroupCodeInput = ctrl.joinGroupCodeInput,
            isJoiningGroup = ctrl.isJoiningGroup,
            friends = collections.friends,
            incomingRequests = collections.incomingRequests,
            userSearchQuery = ctrl.userSearchQuery,
            userSearchResults = ctrl.userSearchResults,
            isSearchingUsers = ctrl.isSearchingUsers,
            isFriendsRefreshing = ctrl.isFriendsRefreshing,
            busyActionIds = ctrl.busyActionIds
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SocialUiState(selectedTab = initialTab)
    )

    init {
        refreshInitialSocialData()
    }

    fun onAction(action: SocialAction) {
        when (action) {
            is SocialAction.SelectTab -> selectTab(action.tab)
            is SocialAction.SelectFeedFilter -> controls.update { it.copy(feedFilter = action.filter) }
            SocialAction.RefreshFeed -> refreshFeed()
            SocialAction.OpenCreatePost -> requireOnlineThen { _effects.send(SocialEffect.NavigateToCreatePost) }
            is SocialAction.TogglePostReaction -> togglePostReaction(action.postId, action.reaction)

            is SocialAction.SelectRankingScope -> selectRankingScope(action.scope)
            SocialAction.RefreshRankingsOrGroups -> refreshRankingsOrGroups()
            SocialAction.OpenMonthlyHistory -> openMonthlyHistory()
            SocialAction.DismissMonthlyHistory -> controls.update { it.copy(showMonthlyHistorySheet = false) }
            SocialAction.OpenCreateGroup -> requireOnlineThen { _effects.send(SocialEffect.NavigateToCreateGroup) }
            SocialAction.OpenJoinGroupByCode -> {
                if (ensureOnlineOrNotify()) {
                    controls.update { it.copy(showJoinGroupSheet = true, joinGroupCodeInput = "") }
                }
            }
            SocialAction.DismissJoinGroupByCode -> controls.update { it.copy(showJoinGroupSheet = false) }
            is SocialAction.JoinGroupCodeChanged -> {
                val filtered = action.code.uppercase().filter { it.isLetterOrDigit() }.take(6)
                controls.update { it.copy(joinGroupCodeInput = filtered) }
            }
            SocialAction.SubmitJoinGroupByCode -> submitJoinGroupByCode()
            is SocialAction.PublicGroupQueryChanged -> onPublicGroupQueryChanged(action.query)
            is SocialAction.JoinPublicGroup -> joinPublicGroup(action.groupId)
            is SocialAction.OpenGroupDetail -> {
                viewModelScope.launch { _effects.send(SocialEffect.NavigateToGroupDetail(action.groupId)) }
            }

            SocialAction.RefreshFriends -> refreshFriends()
            is SocialAction.UserSearchQueryChanged -> onUserSearchQueryChanged(action.query)
            is SocialAction.SendFriendRequest -> sendFriendRequest(action.targetUid)
            is SocialAction.RespondFriendRequest -> respondFriendRequest(action.requestId, action.accept)
            is SocialAction.RemoveFriend -> removeFriend(action.friendUid)
            is SocialAction.OpenFriendChat -> {
                viewModelScope.launch {
                    _effects.send(
                        SocialEffect.NavigateToChat(
                            friendUid = action.friend.uid,
                            friendName = action.friend.displayName,
                            friendUsername = action.friend.username
                        )
                    )
                }
            }
            SocialAction.ShareAppInvite -> shareAppInvite()
        }
    }

    private fun refreshInitialSocialData() {
        if (!networkMonitor.isCurrentlyOnline()) return
        refreshFeed()
        refreshFriends()
        refreshRankingsOrGroups()
    }

    /** Atualiza a aba ativa e dispara sincronização da aba selecionada quando há conexão. */
    private fun selectTab(tab: SocialTab) {
        controls.update { it.copy(selectedTab = tab) }
        if (!networkMonitor.isCurrentlyOnline()) return
        when (tab) {
            SocialTab.FEED -> refreshFeed()
            SocialTab.RANKINGS -> refreshRankingsOrGroups()
            SocialTab.FRIENDS -> refreshFriends()
        }
    }

    private fun selectRankingScope(scope: RankingScope) {
        controls.update { it.copy(rankingScope = scope) }
        if (networkMonitor.isCurrentlyOnline()) {
            refreshRankingsOrGroups(scope)
        }
    }

    private fun refreshFeed() {
        if (!ensureOnlineOrNotify()) return
        viewModelScope.launch {
            controls.update { it.copy(isFeedRefreshing = true) }
            val result = feedRepository.refreshFeed()
            controls.update { it.copy(isFeedRefreshing = false) }
            result.onFailure { sendMessage(it.message ?: "Erro ao atualizar feed.") }
        }
    }

    private fun togglePostReaction(postId: String, reaction: com.moviclub.app.core.domain.model.FeedReactionType) {
        if (!ensureOnlineOrNotify()) return
        viewModelScope.launch {
            feedRepository.toggleReaction(postId, reaction)
                .onFailure { sendMessage(it.message ?: "Não foi possível registrar reação.") }
        }
    }

    /** Atualiza rankings do escopo atual ou, no escopo `GROUPS`, recarrega meus grupos e grupos públicos. */
    private fun refreshRankingsOrGroups(scope: RankingScope = controls.value.rankingScope) {
        if (!ensureOnlineOrNotify()) return
        viewModelScope.launch {
            controls.update { it.copy(isRankingRefreshing = true) }
            if (scope == RankingScope.GROUPS) {
                val myRes = socialRepository.refreshMyGroups()
                val pubRes = socialRepository.searchPublicGroups(controls.value.publicGroupQuery)
                pubRes.onSuccess { list -> controls.update { it.copy(publicGroups = list) } }
                myRes.onFailure { sendMessage(it.message ?: "Erro ao atualizar grupos.") }
            } else {
                val monthKey = DateTimeKeys.currentMonthKey()
                val league = uiState.value.leagueSummary.currentLeague
                val res = socialRepository.refreshRanking(scope, monthKey, league)
                res.onFailure { sendMessage(it.message ?: "Erro ao carregar ranking.") }
            }
            controls.update { it.copy(isRankingRefreshing = false) }
        }
    }

    private fun openMonthlyHistory() {
        controls.update { it.copy(showMonthlyHistorySheet = true) }
        if (!networkMonitor.isCurrentlyOnline()) return
        viewModelScope.launch {
            controls.update { it.copy(isLoadingHistory = true) }
            socialRepository.refreshMonthlyHistory()
            controls.update { it.copy(isLoadingHistory = false) }
        }
    }

    private fun submitJoinGroupByCode() {
        if (!ensureOnlineOrNotify()) return
        val code = controls.value.joinGroupCodeInput
        viewModelScope.launch {
            controls.update { it.copy(isJoiningGroup = true) }
            val result = socialRepository.joinGroupByCode(code)
            controls.update { it.copy(isJoiningGroup = false) }
            result.onSuccess { group ->
                controls.update { it.copy(showJoinGroupSheet = false, joinGroupCodeInput = "") }
                _effects.send(SocialEffect.NavigateToGroupDetail(group.id))
            }.onFailure {
                sendMessage(it.message ?: "Código inválido.")
            }
        }
    }

    /** Pesquisa grupos públicos com debounce de 300ms para evitar consultas excessivas ao Firestore. */
    private fun onPublicGroupQueryChanged(query: String) {
        controls.update { it.copy(publicGroupQuery = query) }
        if (!networkMonitor.isCurrentlyOnline()) return
        groupSearchJob?.cancel()
        groupSearchJob = viewModelScope.launch {
            delay(300)
            controls.update { it.copy(isSearchingGroups = true) }
            socialRepository.searchPublicGroups(query)
                .onSuccess { list -> controls.update { it.copy(publicGroups = list) } }
                .onFailure { sendMessage(it.message ?: "Erro ao buscar grupos.") }
            controls.update { it.copy(isSearchingGroups = false) }
        }
    }

    private fun joinPublicGroup(groupId: String) {
        if (!ensureOnlineOrNotify()) return
        viewModelScope.launch {
            addBusyId(groupId)
            val result = socialRepository.joinPublicGroup(groupId)
            removeBusyId(groupId)
            result.onSuccess { joined ->
                controls.update { state ->
                    state.copy(publicGroups = state.publicGroups.filterNot { it.id == joined.id })
                }
                sendMessage("Você entrou em ${joined.name}!")
            }.onFailure {
                sendMessage(it.message ?: "Não foi possível entrar no grupo.")
            }
        }
    }

    private fun refreshFriends() {
        if (!ensureOnlineOrNotify()) return
        viewModelScope.launch {
            controls.update { it.copy(isFriendsRefreshing = true) }
            val res = socialRepository.refreshFriends()
            controls.update { it.copy(isFriendsRefreshing = false) }
            res.onFailure { sendMessage(it.message ?: "Erro ao atualizar amigos.") }
        }
    }

    /** Pesquisa usuários por prefixo de `@username` com debounce de 350ms (mínimo 2 caracteres). */
    private fun onUserSearchQueryChanged(query: String) {
        controls.update { it.copy(userSearchQuery = query) }
        val cleaned = query.trim().removePrefix("@")
        if (cleaned.length < 2) {
            userSearchJob?.cancel()
            controls.update { it.copy(userSearchResults = emptyList(), isSearchingUsers = false) }
            return
        }
        if (!networkMonitor.isCurrentlyOnline()) return
        userSearchJob?.cancel()
        userSearchJob = viewModelScope.launch {
            delay(350)
            controls.update { it.copy(isSearchingUsers = true) }
            socialRepository.searchUsersByUsername(cleaned)
                .onSuccess { results -> controls.update { it.copy(userSearchResults = results) } }
                .onFailure { sendMessage(it.message ?: "Erro na busca de usuários.") }
            controls.update { it.copy(isSearchingUsers = false) }
        }
    }

    /**
     * Atualiza otimisticamente o resultado da busca para `OUTGOING_PENDING` ao enviar solicitação,
     * sem precisar refazer a query de busca completa.
     */
    private fun sendFriendRequest(targetUid: String) {
        if (!ensureOnlineOrNotify()) return
        viewModelScope.launch {
            addBusyId(targetUid)
            val result = socialRepository.sendFriendRequest(targetUid)
            removeBusyId(targetUid)
            result.onSuccess {
                controls.update { state ->
                    state.copy(
                        userSearchResults = state.userSearchResults.map { user ->
                            if (user.uid == targetUid) {
                                user.copy(relationshipState = RelationshipState.OUTGOING_PENDING)
                            } else {
                                user
                            }
                        }
                    )
                }
                sendMessage("Solicitação de amizade enviada!")
            }.onFailure {
                sendMessage(it.message ?: "Erro ao enviar solicitação.")
            }
        }
    }

    private fun respondFriendRequest(requestId: String, accept: Boolean) {
        if (!ensureOnlineOrNotify()) return
        viewModelScope.launch {
            addBusyId(requestId)
            val result = socialRepository.respondToFriendRequest(requestId, accept)
            removeBusyId(requestId)
            result.onSuccess {
                sendMessage(if (accept) "Solicitação aceita!" else "Solicitação recusada.")
            }.onFailure {
                sendMessage(it.message ?: "Erro ao responder solicitação.")
            }
        }
    }

    private fun removeFriend(friendUid: String) {
        if (!ensureOnlineOrNotify()) return
        viewModelScope.launch {
            addBusyId(friendUid)
            val result = socialRepository.removeFriend(friendUid)
            removeBusyId(friendUid)
            result.onSuccess {
                sendMessage("Amigo removido.")
            }.onFailure {
                sendMessage(it.message ?: "Erro ao remover amigo.")
            }
        }
    }

    private fun shareAppInvite() {
        val username = uiState.value.currentUsername
        val handleText = if (username.isNotBlank()) "Meu @ no app é @$username." else ""
        val invite = "Vem treinar comigo no MoviClub! $handleText Baixe o app e acompanhe seus treinos e rankings.".trim()
        viewModelScope.launch {
            _effects.send(SocialEffect.LaunchShareInvite(invite))
        }
    }

    private fun requireOnlineThen(block: suspend () -> Unit) {
        if (!ensureOnlineOrNotify()) return
        viewModelScope.launch { block() }
    }

    private fun ensureOnlineOrNotify(): Boolean {
        if (networkMonitor.isCurrentlyOnline()) return true
        sendMessage(OFFLINE_BLOCK_MESSAGE)
        return false
    }

    private fun sendMessage(message: String) {
        viewModelScope.launch { _effects.send(SocialEffect.ShowMessage(message)) }
    }

    private fun addBusyId(id: String) {
        controls.update { it.copy(busyActionIds = it.busyActionIds + id) }
    }

    private fun removeBusyId(id: String) {
        controls.update { it.copy(busyActionIds = it.busyActionIds - id) }
    }

    private data class CoreBundle(
        val isOnline: Boolean,
        val profile: com.moviclub.app.core.domain.model.UserProfile?,
        val weeklyProgress: Int,
        val controls: MutableControlsState
    )

    private data class CollectionsBundle(
        val feedPosts: List<com.moviclub.app.core.domain.model.FeedPost>,
        val rankingEntries: List<com.moviclub.app.core.domain.model.RankingEntry>,
        val monthlyHistory: List<com.moviclub.app.core.domain.model.MonthlyHistoryRecord>,
        val myGroups: List<com.moviclub.app.core.domain.model.SocialGroup>,
        val friends: List<com.moviclub.app.core.domain.model.FriendSummary>,
        val incomingRequests: List<com.moviclub.app.core.domain.model.FriendRequestItem>
    )

    companion object {
        const val OFFLINE_BLOCK_MESSAGE = "Conecte-se à internet para usar recursos sociais."
    }
}
