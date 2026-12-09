package com.moviclub.app.core.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.moviclub.app.core.data.local.dao.SocialCacheDao
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.remote.dto.ChatThreadDto
import com.moviclub.app.core.data.remote.dto.FeedPostDto
import com.moviclub.app.core.data.remote.dto.FriendRequestDto
import com.moviclub.app.core.data.remote.dto.UserProfileDto
import com.moviclub.app.core.domain.model.FeedReactionType
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

/**
 * Worker periódico do WorkManager (intervalo de 15 min, com rede conectada) que garante
 * notificações sociais mesmo quando o processo do app foi encerrado e os listeners em tempo
 * real do [SocialNotificationMonitor] não estão ativos.
 *
 * Consulta por polling (`get().await()`) as mesmas coleções (`chats`, `posts`, `friend_requests`)
 * e compartilha as mesmas marcas d'água no [UserPreferencesDataStore] para evitar alertas repetidos.
 */
@HiltWorker
class SocialNotificationsWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val socialCacheDao: SocialCacheDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val localNotificationHelper: LocalNotificationHelper,
    private val socialNotificationMonitor: SocialNotificationMonitor
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val uid = firebaseAuth.currentUser?.uid ?: return Result.success()
        val prefs = preferencesDataStore.userPreferences.first()
        if (!prefs.notifySocialAlerts) {
            return Result.success()
        }

        return try {
            checkNewChatMessages(uid)
            checkNewFeedReactions(uid)
            checkNewFriendRequests(uid)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.success()
        }
    }

    private suspend fun checkNewChatMessages(uid: String) {
        val snapshot = firestore.collection(SocialNotificationMonitor.CHATS_COLLECTION)
            .whereArrayContains("participantUids", uid)
            .get()
            .await()

        val threads = snapshot.documents.mapNotNull { it.toObject(ChatThreadDto::class.java) }
        if (threads.isEmpty()) return

        val lastNotified = preferencesDataStore.getLastNotifiedChatAt()
        if (lastNotified == 0L) {
            val seedAt = threads.maxOfOrNull { it.lastMessageAt.toDate().time } ?: 0L
            if (seedAt > 0L) {
                preferencesDataStore.setLastNotifiedChatAt(seedAt)
            }
            return
        }

        val cachedFriendsByUid = runCatching {
            socialCacheDao.observeFriends().first().associateBy { it.friendUid }
        }.getOrDefault(emptyMap())

        var maxAt = lastNotified
        for (thread in threads) {
            val msgAt = thread.lastMessageAt.toDate().time
            val otherUid = thread.participantUids.firstOrNull { it != uid } ?: continue
            if (thread.lastMessageSenderUid != uid &&
                thread.lastMessageSenderUid.isNotBlank() &&
                thread.lastMessageText.isNotBlank() &&
                msgAt > lastNotified
            ) {
                if (otherUid != socialNotificationMonitor.activeChatFriendUid) {
                    val cached = cachedFriendsByUid[otherUid]
                    val (name, username) = if (cached != null) {
                        cached.displayName to cached.username
                    } else {
                        fetchUserIdentity(otherUid)
                    }
                    localNotificationHelper.showChatMessageNotification(
                        friendUid = otherUid,
                        friendName = name,
                        friendUsername = username,
                        messageText = thread.lastMessageText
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

    private suspend fun checkNewFeedReactions(uid: String) {
        val snapshot = firestore.collection(SocialNotificationMonitor.POSTS_COLLECTION)
            .whereEqualTo("authorUid", uid)
            .get()
            .await()

        val rawSeenJson = preferencesDataStore.getSeenPostReactionsJson()
        val seenMap = SocialNotificationMonitor.decodeSeenPostReactions(rawSeenJson).toMutableMap()
        val isFirstSeed = rawSeenJson.isBlank()

        var changed = false
        for (doc in snapshot.documents) {
            val dto = doc.toObject(FeedPostDto::class.java) ?: continue
            val postId = dto.id.ifBlank { doc.id }
            val currentNonSelf = dto.reactions.filterKeys { it != uid }
            val previousNonSelf = seenMap[postId].orEmpty()

            if (!isFirstSeed) {
                val newOrChanged = currentNonSelf.entries.firstOrNull { (reactorUid, raw) ->
                    previousNonSelf[reactorUid] != raw
                }
                if (newOrChanged != null) {
                    val emoji = FeedReactionType.fromNameOrNull(newOrChanged.value)?.emoji ?: "🔥"
                    localNotificationHelper.showFeedReactionNotification(
                        postId = postId,
                        reactorEmoji = emoji,
                        totalReactions = dto.reactions.size
                    )
                }
            }

            if (currentNonSelf != previousNonSelf || (isFirstSeed && postId !in seenMap)) {
                seenMap[postId] = currentNonSelf
                changed = true
            }
        }

        if (changed) {
            preferencesDataStore.setSeenPostReactionsJson(
                SocialNotificationMonitor.encodeSeenPostReactions(seenMap)
            )
        }
    }

    private suspend fun checkNewFriendRequests(uid: String) {
        val snapshot = firestore.collection(SocialNotificationMonitor.FRIEND_REQUESTS_COLLECTION)
            .whereEqualTo("toUid", uid)
            .whereEqualTo("status", "PENDING")
            .get()
            .await()

        if (snapshot.isEmpty) return

        val lastReqAt = preferencesDataStore.getLastNotifiedFriendReqAt()
        if (lastReqAt == 0L) {
            val seedAt = snapshot.documents.mapNotNull {
                it.toObject(FriendRequestDto::class.java)?.createdAt?.toDate()?.time
            }.maxOrNull() ?: 0L
            if (seedAt > 0L) {
                preferencesDataStore.setLastNotifiedFriendReqAt(seedAt)
            }
            return
        }

        var maxCreated = lastReqAt
        for (doc in snapshot.documents) {
            val dto = doc.toObject(FriendRequestDto::class.java) ?: continue
            val reqId = dto.id.ifBlank { doc.id }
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

    private suspend fun fetchUserIdentity(uid: String): Pair<String, String> =
        runCatching {
            val doc = firestore.collection(SocialNotificationMonitor.USERS_COLLECTION)
                .document(uid)
                .get()
                .await()
            val dto = doc.toObject(UserProfileDto::class.java)
            val name = dto?.displayName?.ifBlank { "Amigo MoviClub" } ?: "Amigo MoviClub"
            val username = dto?.username?.trim()?.lowercase().orEmpty()
            name to username
        }.getOrElse {
            "Amigo MoviClub" to ""
        }

    private companion object {
        const val MAX_RETRY_ATTEMPTS = 3
    }
}
