package com.moviclub.app.core.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.moviclub.app.core.data.local.dao.SocialCacheDao
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.mapper.decodeReactionsJson
import com.moviclub.app.core.data.mapper.encodeReactionsJson
import com.moviclub.app.core.data.mapper.toCacheEntity
import com.moviclub.app.core.data.mapper.toDomain
import com.moviclub.app.core.data.remote.dto.ChatMessageDto
import com.moviclub.app.core.data.remote.dto.ChatThreadDto
import com.moviclub.app.core.domain.calculator.SocialGamificationCalculator
import com.moviclub.app.core.domain.model.ChatMessage
import com.moviclub.app.core.domain.model.ChatReactionType
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DispatcherProvider
import java.util.Date
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Contrato para mensageria 1-a-1 em tempo real entre amigos.
 *
 * Combina escuta em tempo real do Firestore com espelhamento local em Room (`CachedChatMessageEntity`)
 * para leitura offline e atualização reativa da UI.
 */
interface ChatRepository {
    fun observeChatPreviews(): Flow<Map<String, Pair<String, Long>>>
    fun observeMessages(friendUid: String): Flow<List<ChatMessage>>
    suspend fun sendMessage(friendUid: String, text: String): Result<Unit>
    suspend fun toggleMessageReaction(
        friendUid: String,
        messageId: String,
        reaction: ChatReactionType
    ): Result<Unit>
}

/**
 * Implementação de [ChatRepository] baseada em Firestore + cache Room.
 *
 * Usa [syncScope] próprio com `SupervisorJob` para persistir snapshots remotos no Room
 * sem bloquear a thread do listener do Firestore.
 */
@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val socialCacheDao: SocialCacheDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val networkMonitor: NetworkMonitor,
    private val dispatchers: DispatcherProvider
) : ChatRepository {

    private val syncScope = CoroutineScope(SupervisorJob() + dispatchers.io)

    /**
     * Observa em tempo real os previews da última mensagem de cada conversa do usuário atual.
     *
     * @return Fluxo mapeando `friendUid -> Pair(lastMessageText, lastMessageAtMillis)`.
     */
    override fun observeChatPreviews(): Flow<Map<String, Pair<String, Long>>> {
        val currentUid = firebaseAuth.currentUser?.uid ?: return flowOf(emptyMap())
        return callbackFlow {
            val registration = firestore.collection(CHATS_COLLECTION)
                .whereArrayContains("participantUids", currentUid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(emptyMap())
                        return@addSnapshotListener
                    }
                    val previews = mutableMapOf<String, Pair<String, Long>>()
                    snapshot?.documents?.forEach { doc ->
                        val dto = doc.toObject(ChatThreadDto::class.java) ?: return@forEach
                        val otherUid = dto.participantUids.firstOrNull { it != currentUid }
                            ?: return@forEach
                        if (dto.lastMessageText.isNotBlank()) {
                            previews[otherUid] = dto.lastMessageText to dto.lastMessageAt.toDate().time
                        }
                    }
                    trySend(previews)
                }
            awaitClose { registration.remove() }
        }
    }

    /**
     * Observa as mensagens da conversa com [friendUid] usando o Room como fonte de verdade da UI.
     *
     * Calcula o `chatId` determinístico (`minUid_maxUid`) e, quando há sessão autenticada,
     * mantém um listener do Firestore (`limitToLast(100)`) espelhando os documentos para o Room.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMessages(friendUid: String): Flow<List<ChatMessage>> =
        preferencesDataStore.activeUid.flatMapLatest { activeUid ->
            val currentUid = activeUid ?: firebaseAuth.currentUser?.uid
            if (currentUid.isNullOrBlank()) {
                return@flatMapLatest flowOf(emptyList())
            }
            val chatId = SocialGamificationCalculator.buildDeterministicChatId(currentUid, friendUid)
            val localMessages = socialCacheDao.observeChatMessages(chatId)
                .map { entities -> entities.map { it.toDomain(currentUid) } }

            val authenticatedUid = firebaseAuth.currentUser?.uid
            if (authenticatedUid == null) {
                // Sem sessão Firebase ativa, expõe apenas o histórico em cache local.
                localMessages
            } else {
                val remoteListener = callbackFlow {
                    val registration = firestore.collection(CHATS_COLLECTION)
                        .document(chatId)
                        .collection(MESSAGES_SUBCOLLECTION)
                        .orderBy("createdAt", Query.Direction.ASCENDING)
                        .limitToLast(CHAT_MESSAGES_LIMIT)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                trySend(Unit)
                                return@addSnapshotListener
                            }
                            val entities = snapshot.documents.mapNotNull { doc ->
                                doc.toObject(ChatMessageDto::class.java)
                                    ?.toCacheEntity(fallbackId = doc.id, fallbackChatId = chatId)
                            }
                            // Espelha o snapshot no Room fora do callback do SDK do Firestore.
                            syncScope.launch {
                                socialCacheDao.replaceChatMessages(chatId, entities)
                            }
                            trySend(Unit)
                        }
                    awaitClose { registration.remove() }
                }

                // Combina para manter o listener ativo enquanto a UI observa o Flow local.
                combine(localMessages, remoteListener) { messages, _ -> messages }
            }
        }

    /**
     * Envia uma mensagem de texto para [friendUid] em lote atômico no Firestore.
     *
     * Atualiza os metadados de preview na thread (`chats/{chatId}` com `SetOptions.merge()`)
     * junto com a criação do documento em `messages/{messageId}`, replicando no Room em seguida.
     */
    override suspend fun sendMessage(friendUid: String, text: String): Result<Unit> =
        withContext(dispatchers.io) {
            val currentUid = firebaseAuth.currentUser?.uid
                ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
            if (!networkMonitor.isCurrentlyOnline()) {
                return@withContext Result.failure(
                    IllegalStateException("Conecte-se à internet para usar recursos sociais.")
                )
            }

            val cleanText = text.trim()
            if (cleanText.isEmpty() || cleanText.length > MAX_MESSAGE_LENGTH) {
                return@withContext Result.failure(
                    IllegalStateException("Digite uma mensagem entre 1 e $MAX_MESSAGE_LENGTH caracteres.")
                )
            }

            val chatId = SocialGamificationCalculator.buildDeterministicChatId(currentUid, friendUid)
            val messageId = UUID.randomUUID().toString()
            val nowMillis = System.currentTimeMillis()
            val nowTimestamp = Timestamp(Date(nowMillis))
            val participants = listOf(currentUid, friendUid).sorted()

            val chatRef = firestore.collection(CHATS_COLLECTION).document(chatId)
            val messageRef = chatRef.collection(MESSAGES_SUBCOLLECTION).document(messageId)
            val threadData = mapOf(
                "id" to chatId,
                "participantUids" to participants,
                "lastMessageText" to cleanText,
                "lastMessageSenderUid" to currentUid,
                "lastMessageAt" to nowTimestamp
            )
            val messageDto = ChatMessageDto(
                id = messageId,
                chatId = chatId,
                senderUid = currentUid,
                text = cleanText,
                reactions = emptyMap(),
                createdAt = nowTimestamp
            )

            try {
                // Batch garante que o preview da thread e a mensagem sejam gravados juntos.
                val batch = firestore.batch()
                batch.set(chatRef, threadData, SetOptions.merge())
                batch.set(messageRef, messageDto)
                batch.commit().await()

                socialCacheDao.upsertChatMessage(
                    messageDto.toCacheEntity(fallbackId = messageId, fallbackChatId = chatId)
                )
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(e.message ?: "Não foi possível enviar a mensagem.")
                )
            }
        }

    /**
     * Alterna a reação do usuário autenticado em [messageId] no estilo WhatsApp (1 reação por UID).
     *
     * Executa transação no Firestore sobre o mapa `reactions` (`uid -> reaction.name`):
     * remove se já for a mesma reação ou substitui pela nova, sincronizando o Room ao final.
     */
    override suspend fun toggleMessageReaction(
        friendUid: String,
        messageId: String,
        reaction: ChatReactionType
    ): Result<Unit> = withContext(dispatchers.io) {
        val currentUid = firebaseAuth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }

        val chatId = SocialGamificationCalculator.buildDeterministicChatId(currentUid, friendUid)
        val messageRef = firestore.collection(CHATS_COLLECTION)
            .document(chatId)
            .collection(MESSAGES_SUBCOLLECTION)
            .document(messageId)

        try {
            val updated = firestore.runTransaction { transaction ->
                val snapshot = transaction.get(messageRef)
                val dto = snapshot.toObject(ChatMessageDto::class.java)
                    ?: throw IllegalStateException("Mensagem não encontrada.")
                val mutable = dto.reactions.toMutableMap()
                if (mutable[currentUid] == reaction.name) {
                    mutable.remove(currentUid)
                } else {
                    mutable[currentUid] = reaction.name
                }
                transaction.update(messageRef, "reactions", mutable)
                mutable
            }.await()

            socialCacheDao.getChatMessageById(messageId)?.let { cached ->
                val merged = decodeReactionsJson(cached.reactionsJson).toMutableMap().apply {
                    clear()
                    putAll(updated)
                }
                socialCacheDao.upsertChatMessage(
                    cached.copy(reactionsJson = encodeReactionsJson(merged))
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.message ?: "Não foi possível reagir à mensagem.")
            )
        }
    }

    private companion object {
        const val CHATS_COLLECTION = "chats"
        const val MESSAGES_SUBCOLLECTION = "messages"
        const val CHAT_MESSAGES_LIMIT = 100L
        const val MAX_MESSAGE_LENGTH = 1000
    }
}
