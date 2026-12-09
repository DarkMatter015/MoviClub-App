package com.moviclub.app.core.sync

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.moviclub.app.core.data.local.dao.SocialCacheDao
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.remote.dto.ChatThreadDto
import com.moviclub.app.core.data.remote.dto.FeedPostDto
import com.moviclub.app.core.data.remote.dto.FriendRequestDto
import com.moviclub.app.core.data.remote.dto.UserProfileDto
import com.moviclub.app.core.domain.model.FeedReactionType
import com.moviclub.app.core.util.DispatcherProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Monitor em tempo real de eventos sociais baseado em `addSnapshotListener` do Firestore.
 *
 * Opera em complemento ao [SocialNotificationsWorker]:
 * - **App em execução**: escuta `chats`, `posts` (do usuário) e `friend_requests` (`PENDING`)
 *   enquanto houver `uid` autenticado e `notifySocialAlerts == true`.
 * - **App fechado / background**: o [SocialNotificationsWorker] assume via polling periódico (15 min).
 *
 * Ambos compartilham as marcas d'água no [UserPreferencesDataStore] (`lastNotifiedChatAt`,
 * `seenPostReactionsJson`, `lastNotifiedFriendReqAt`) protegidas aqui por [markersMutex] para
 * evitar notificações duplicadas. Na primeira entrega de cada listener (`isInitial`), apenas
 * semeia os marcadores sem disparar alertas retroativos.
 */
@Singleton
class SocialNotificationMonitor @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val socialCacheDao: SocialCacheDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val localNotificationHelper: LocalNotificationHelper,
    dispatchers: DispatcherProvider
) {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val markersMutex = Mutex()
    private val activeListeners = mutableListOf<ListenerRegistration>()

    @Volatile
    private var started = false

    @Volatile
    var activeChatFriendUid: String? = null
        private set

    fun setActiveChatFriendUid(friendUid: String?) {
        activeChatFriendUid = friendUid
    }

    fun clearActiveChatFriendUid(friendUid: String) {
        if (activeChatFriendUid == friendUid) {
            activeChatFriendUid = null
        }
    }

    /**
     * Inicia a observação reativa (idempotente). Usa `combine` + `collectLatest` para anexar ou
     * remover listeners automaticamente em troca de conta, logout ou alteração de preferência.
     */
    fun start() {
        if (started) return
        synchronized(this) {
            if (started) return
            started = true
        }

        scope.launch {
            combine(
                observeAuthUid(),
                preferencesDataStore.notifySocialAlerts.distinctUntilChanged()
            ) { uid, enabled ->
                uid to enabled
            }.distinctUntilChanged()
                .collectLatest { (uid, enabled) ->
                    detachListeners()
                    if (!uid.isNullOrBlank() && enabled) {
                        attachListeners(uid)
                    }
                }
        }
    }

    private fun observeAuthUid(): Flow<String?> = callbackFlow {
        val authListener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.uid)
        }
        firebaseAuth.addAuthStateListener(authListener)
        trySend(firebaseAuth.currentUser?.uid)
        awaitClose { firebaseAuth.removeAuthStateListener(authListener) }
    }.distinctUntilChanged()

    private fun attachListeners(uid: String) {
        var initialChatsHandled = false
        var initialPostsHandled = false
        var initialRequestsHandled = false

        val chatsReg = firestore.collection(CHATS_COLLECTION)
            .whereArrayContains("participantUids", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val isInitial = !initialChatsHandled
                initialChatsHandled = true
                scope.launch {
                    markersMutex.withLock {
                        if (isInitial) {
                            val maxAt = snapshot.documents.mapNotNull { doc ->
                                doc.toObject(ChatThreadDto::class.java)?.lastMessageAt?.toDate()?.time
                            }.maxOrNull() ?: 0L
                            if (maxAt > 0L) {
                                preferencesDataStore.setLastNotifiedChatAt(maxAt)
                            }
                        } else {
                            val lastNotified = preferencesDataStore.getLastNotifiedChatAt()
                            var maxAt = lastNotified
                            for (change in snapshot.documentChanges) {
                                if (change.type != DocumentChange.Type.ADDED &&
                                    change.type != DocumentChange.Type.MODIFIED
                                ) {
                                    continue
                                }
                                val dto = change.document.toObject(ChatThreadDto::class.java)
                                val msgAt = dto.lastMessageAt.toDate().time
                                val otherUid = dto.participantUids.firstOrNull { it != uid } ?: continue
                                if (dto.lastMessageSenderUid != uid &&
                                    dto.lastMessageSenderUid.isNotBlank() &&
                                    dto.lastMessageText.isNotBlank() &&
                                    msgAt > lastNotified
                                ) {
                                    // Suprime notificação caso o usuário já esteja com este chat aberto na tela.
                                    if (otherUid != activeChatFriendUid) {
                                        val (name, username) = resolveFriendIdentity(otherUid)
                                        localNotificationHelper.showChatMessageNotification(
                                            friendUid = otherUid,
                                            friendName = name,
                                            friendUsername = username,
                                            messageText = dto.lastMessageText
                                        )
                                    }
                                    if (msgAt > maxAt) {
                                        maxAt = msgAt
                                    }
                                }
                            }
                            if (maxAt > lastNotified) {
                                preferencesDataStore.setLastNotifiedChatAt(maxAt)
                            }
                        }
                    }
                }
            }

        val postsReg = firestore.collection(POSTS_COLLECTION)
            .whereEqualTo("authorUid", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val isInitial = !initialPostsHandled
                initialPostsHandled = true
                scope.launch {
                    markersMutex.withLock {
                        val seenMap = decodeSeenPostReactions(
                            preferencesDataStore.getSeenPostReactionsJson()
                        ).toMutableMap()

                        if (isInitial) {
                            snapshot.documents.forEach { doc ->
                                val dto = doc.toObject(FeedPostDto::class.java) ?: return@forEach
                                val postId = dto.id.ifBlank { doc.id }
                                seenMap[postId] = dto.reactions.filterKeys { it != uid }
                            }
                            preferencesDataStore.setSeenPostReactionsJson(
                                encodeSeenPostReactions(seenMap)
                            )
                        } else {
                            var changed = false
                            for (change in snapshot.documentChanges) {
                                if (change.type != DocumentChange.Type.ADDED &&
                                    change.type != DocumentChange.Type.MODIFIED
                                ) {
                                    continue
                                }
                                val dto = change.document.toObject(FeedPostDto::class.java)
                                val postId = dto.id.ifBlank { change.document.id }
                                val currentNonSelf = dto.reactions.filterKeys { it != uid }
                                val previousNonSelf = seenMap[postId].orEmpty()

                                val newOrChanged = currentNonSelf.entries.firstOrNull { (reactorUid, raw) ->
                                    previousNonSelf[reactorUid] != raw
                                }
                                if (newOrChanged != null) {
                                    val emoji = FeedReactionType.fromNameOrNull(newOrChanged.value)?.emoji
                                        ?: "🔥"
                                    localNotificationHelper.showFeedReactionNotification(
                                        postId = postId,
                                        reactorEmoji = emoji,
                                        totalReactions = dto.reactions.size
                                    )
                                }
                                if (currentNonSelf != previousNonSelf) {
                                    seenMap[postId] = currentNonSelf
                                    changed = true
                                }
                            }
                            if (changed) {
                                preferencesDataStore.setSeenPostReactionsJson(
                                    encodeSeenPostReactions(seenMap)
                                )
                            }
                        }
                    }
                }
            }

        val friendReqReg = firestore.collection(FRIEND_REQUESTS_COLLECTION)
            .whereEqualTo("toUid", uid)
            .whereEqualTo("status", "PENDING")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val isInitial = !initialRequestsHandled
                initialRequestsHandled = true
                scope.launch {
                    markersMutex.withLock {
                        if (isInitial) {
                            val maxCreated = snapshot.documents.mapNotNull { doc ->
                                doc.toObject(FriendRequestDto::class.java)?.createdAt?.toDate()?.time
                            }.maxOrNull() ?: 0L
                            if (maxCreated > 0L) {
                                preferencesDataStore.setLastNotifiedFriendReqAt(maxCreated)
                            }
                        } else {
                            val lastReqAt = preferencesDataStore.getLastNotifiedFriendReqAt()
                            var maxCreated = lastReqAt
                            for (change in snapshot.documentChanges) {
                                if (change.type != DocumentChange.Type.ADDED) continue
                                val dto = change.document.toObject(FriendRequestDto::class.java)
                                val reqId = dto.id.ifBlank { change.document.id }
                                val createdAt = dto.createdAt.toDate().time
                                if (dto.fromUid != uid && createdAt > lastReqAt) {
                                    localNotificationHelper.showFriendRequestNotification(
                                        requestId = reqId,
                                        fromDisplayName = dto.fromDisplayName,
                                        fromUsername = dto.fromUsername
                                    )
                                    if (createdAt > maxCreated) {
                                        maxCreated = createdAt
                                    }
                                }
                            }
                            if (maxCreated > lastReqAt) {
                                preferencesDataStore.setLastNotifiedFriendReqAt(maxCreated)
                            }
                        }
                    }
                }
            }

        synchronized(activeListeners) {
            activeListeners.add(chatsReg)
            activeListeners.add(postsReg)
            activeListeners.add(friendReqReg)
        }
    }

    private fun detachListeners() {
        synchronized(activeListeners) {
            activeListeners.forEach { it.remove() }
            activeListeners.clear()
        }
    }

    private suspend fun resolveFriendIdentity(friendUid: String): Pair<String, String> {
        val cached = runCatching {
            socialCacheDao.observeFriends().first().firstOrNull { it.friendUid == friendUid }
        }.getOrNull()
        if (cached != null) {
            return cached.displayName to cached.username
        }

        return try {
            val doc = firestore.collection(USERS_COLLECTION)
                .document(friendUid)
                .get()
                .await()
            val dto = doc.toObject(UserProfileDto::class.java)
            val displayName = dto?.displayName?.ifBlank { "Amigo MoviClub" } ?: "Amigo MoviClub"
            val username = dto?.username?.trim()?.lowercase().orEmpty()
            displayName to username
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            "Amigo MoviClub" to ""
        }
    }

    internal companion object {
        const val CHATS_COLLECTION = "chats"
        const val POSTS_COLLECTION = "posts"
        const val FRIEND_REQUESTS_COLLECTION = "friend_requests"
        const val USERS_COLLECTION = "users"

        private val socialMarkerJson = Json { ignoreUnknownKeys = true }

        fun decodeSeenPostReactions(rawJson: String): Map<String, Map<String, String>> {
            if (rawJson.isBlank()) return emptyMap()
            return runCatching {
                socialMarkerJson.decodeFromString<Map<String, Map<String, String>>>(rawJson)
            }.getOrDefault(emptyMap())
        }

        fun encodeSeenPostReactions(map: Map<String, Map<String, String>>): String =
            socialMarkerJson.encodeToString(map)
    }
}
