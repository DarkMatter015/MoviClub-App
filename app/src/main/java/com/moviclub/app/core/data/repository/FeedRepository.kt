package com.moviclub.app.core.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.moviclub.app.core.data.local.dao.SocialCacheDao
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.mapper.decodeReactionsJson
import com.moviclub.app.core.data.mapper.encodeReactionsJson
import com.moviclub.app.core.data.mapper.toCacheEntity
import com.moviclub.app.core.data.mapper.toDomain
import com.moviclub.app.core.data.remote.dto.FeedPostDto
import com.moviclub.app.core.domain.calculator.SocialGamificationCalculator
import com.moviclub.app.core.domain.model.FeedFilter
import com.moviclub.app.core.domain.model.FeedPost
import com.moviclub.app.core.domain.model.FeedReactionType
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.PostVisibility
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DateTimeKeys
import com.moviclub.app.core.util.DispatcherProvider
import java.util.Date
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Contrato para leitura, sincronização, publicação e reações no Feed social da comunidade.
 */
interface FeedRepository {
    fun observeFeed(filter: FeedFilter): Flow<List<FeedPost>>
    suspend fun refreshFeed(): Result<Unit>
    suspend fun createPost(
        workoutId: String,
        modality: Modality,
        activeDurationSec: Long,
        distanceMeters: Double,
        points: Int,
        weeklyBonusAwarded: Int,
        caption: String,
        photoBase64: String?,
        visibility: PostVisibility,
        caloriesKcal: Int = 0,
        steps: Int = 0,
        averagePaceSecPerKm: Int? = null,
        totalVolumeKg: Double = 0.0,
        completedSetsCount: Int = 0,
        exercisesCount: Int = 0,
        routineName: String? = null
    ): Result<FeedPost>
    suspend fun toggleReaction(postId: String, reaction: FeedReactionType): Result<Unit>
}

@Singleton
class FeedRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val socialCacheDao: SocialCacheDao,
    private val userDao: UserDao,
    private val networkMonitor: NetworkMonitor,
    private val dispatchers: DispatcherProvider
) : FeedRepository {

    /**
     * Observa os posts em cache local filtrados por [filter] (`ALL` ou `FRIENDS`).
     *
     * Combina os posts locais com a lista de amigos em cache para aplicar a regra de
     * visibilidade (`PUBLIC`, próprio autor ou amigo) reativamente mesmo offline.
     */
    override fun observeFeed(filter: FeedFilter): Flow<List<FeedPost>> =
        combine(
            socialCacheDao.observeFeedPosts(),
            socialCacheDao.observeFriends()
        ) { cachedPosts, cachedFriends ->
            val currentUid = firebaseAuth.currentUser?.uid
            val friendUids = cachedFriends.map { it.friendUid }.toSet()

            cachedPosts
                .asSequence()
                .filter { entity ->
                    when (filter) {
                        FeedFilter.ALL -> {
                            entity.visibility == PostVisibility.PUBLIC.name ||
                                entity.authorUid == currentUid ||
                                entity.authorUid in friendUids
                        }
                        FeedFilter.FRIENDS -> {
                            entity.authorUid == currentUid || entity.authorUid in friendUids
                        }
                    }
                }
                .map { it.toDomain(currentUid) }
                .toList()
        }

    /**
     * Sincroniza o feed do Firestore para o cache Room.
     *
     * Executa duas buscas complementares: posts recentes globais (filtrados por visibilidade/amizade)
     * e posts do círculo do usuário (`authorUid whereIn` em blocos de 30, respeitando o limite do Firestore),
     * evitando que publicações de amigos fiquem ocultas caso caiam fora dos 60 mais recentes globais.
     */
    override suspend fun refreshFeed(): Result<Unit> = withContext(dispatchers.io) {
        val currentUid = firebaseAuth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Usuário não autenticado."))
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }

        try {
            val friendUids = fetchFriendUids(currentUid)
            val recentSnapshot = firestore.collection(POSTS_COLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(RECENT_POSTS_LIMIT)
                .get()
                .await()

            val byId = linkedMapOf<String, FeedPostDto>()
            recentSnapshot.documents.forEach { doc ->
                val dto = doc.toObject(FeedPostDto::class.java) ?: return@forEach
                val resolvedId = dto.id.ifBlank { doc.id }
                if (dto.visibility == PostVisibility.PUBLIC.name ||
                    dto.authorUid == currentUid ||
                    dto.authorUid in friendUids
                ) {
                    byId[resolvedId] = dto.copy(id = resolvedId)
                }
            }

            val circleUids = (friendUids + currentUid).distinct()
            // Chunking em blocos de 30 devido ao limite máximo da cláusula whereIn no Firestore.
            circleUids.chunked(WHERE_IN_LIMIT).forEach { chunk ->
                val circleSnapshot = firestore.collection(POSTS_COLLECTION)
                    .whereIn("authorUid", chunk)
                    .get()
                    .await()
                circleSnapshot.documents.forEach { doc ->
                    val dto = doc.toObject(FeedPostDto::class.java) ?: return@forEach
                    val resolvedId = dto.id.ifBlank { doc.id }
                    byId[resolvedId] = dto.copy(id = resolvedId)
                }
            }

            val now = System.currentTimeMillis()
            val entities = byId.values
                .sortedByDescending { it.createdAt.toDate().time }
                .take(CACHE_POSTS_LIMIT)
                .map { dto -> dto.toCacheEntity(fallbackId = dto.id, cachedAt = now) }

            socialCacheDao.replaceFeedPosts(entities)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.message ?: "Não foi possível atualizar o feed agora.")
            )
        }
    }

    /**
     * Publica um card de treino no Firestore e o persiste imediatamente no cache Room.
     *
     * Enriquece o post com dados atuais do perfil local (liga, streak efetivo) e calcula
     * badges de conquista antes de gravar a legenda limitada e a foto opcional em Base64.
     */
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
    ): Result<FeedPost> = withContext(dispatchers.io) {
        val currentUser = firebaseAuth.currentUser
            ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }

        val uid = currentUser.uid
        val profile = userDao.getProfile(uid)
        val displayName = profile?.displayName?.ifBlank { currentUser.displayName }
            ?: currentUser.displayName
            ?: "Atleta MoviClub"
        val username = profile?.username?.trim()?.lowercase().orEmpty()
        val photoUrl = profile?.photoUrl ?: currentUser.photoUrl?.toString()
        val monthPoints = profile?.currentMonthPoints ?: 0
        val league = League.fromPoints(monthPoints)
        val effectiveStreak = DateTimeKeys.effectiveStreak(
            currentStreak = profile?.currentStreak ?: 0,
            lastWorkoutDate = profile?.lastWorkoutDate
        ).coerceAtLeast(1)

        val badges = SocialGamificationCalculator.computePostBadges(
            modality = modality,
            activeDurationSec = activeDurationSec,
            distanceMeters = distanceMeters,
            points = points,
            weeklyBonusAwarded = weeklyBonusAwarded,
            effectiveStreak = effectiveStreak
        )

        val postId = UUID.randomUUID().toString()
        val nowMillis = System.currentTimeMillis()
        val dto = FeedPostDto(
            id = postId,
            authorUid = uid,
            authorDisplayName = displayName,
            authorUsername = username,
            authorPhotoUrl = photoUrl,
            authorLeague = league.name,
            workoutId = workoutId,
            modality = modality.name,
            activeDurationSec = activeDurationSec.coerceAtLeast(0L),
            distanceMeters = distanceMeters.coerceAtLeast(0.0),
            caloriesKcal = caloriesKcal.coerceAtLeast(0),
            steps = steps.coerceAtLeast(0),
            averagePaceSecPerKm = averagePaceSecPerKm?.takeIf { it > 0 },
            totalVolumeKg = totalVolumeKg.coerceAtLeast(0.0),
            completedSetsCount = completedSetsCount.coerceAtLeast(0),
            exercisesCount = exercisesCount.coerceAtLeast(0),
            routineName = routineName?.trim()?.takeIf { it.isNotBlank() },
            points = points.coerceAtLeast(0),
            weeklyBonusAwarded = weeklyBonusAwarded.coerceAtLeast(0),
            effectiveStreak = effectiveStreak,
            caption = caption.trim().take(MAX_CAPTION_LENGTH),
            photoBase64 = photoBase64?.takeIf { it.isNotBlank() },
            visibility = visibility.name,
            badges = badges.map { it.code },
            reactions = emptyMap(),
            createdAt = Timestamp(Date(nowMillis))
        )

        try {
            firestore.collection(POSTS_COLLECTION)
                .document(postId)
                .set(dto)
                .await()

            val cacheEntity = dto.toCacheEntity(fallbackId = postId, cachedAt = nowMillis)
            socialCacheDao.upsertFeedPost(cacheEntity)
            Result.success(cacheEntity.toDomain(uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.message ?: "Não foi possível publicar no feed.")
            )
        }
    }

    /**
     * Alterna a reação única do usuário autenticado em [postId] (estilo WhatsApp).
     *
     * Roda em transação no Firestore atualizando `reactions[uid]` (remove se repetida,
     * substitui se diferente) e reflete o mapa atualizado no registro em cache no Room.
     */
    override suspend fun toggleReaction(
        postId: String,
        reaction: FeedReactionType
    ): Result<Unit> = withContext(dispatchers.io) {
        val uid = firebaseAuth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }

        val postRef = firestore.collection(POSTS_COLLECTION).document(postId)
        try {
            val updatedReactions = firestore.runTransaction { transaction ->
                val snapshot = transaction.get(postRef)
                val dto = snapshot.toObject(FeedPostDto::class.java)
                    ?: throw IllegalStateException("Publicação não encontrada.")
                val mutable = dto.reactions.toMutableMap()
                if (mutable[uid] == reaction.name) {
                    mutable.remove(uid)
                } else {
                    mutable[uid] = reaction.name
                }
                transaction.update(postRef, "reactions", mutable)
                mutable
            }.await()

            socialCacheDao.getFeedPostById(postId)?.let { cached ->
                val merged = decodeReactionsJson(cached.reactionsJson).toMutableMap().apply {
                    clear()
                    putAll(updatedReactions)
                }
                socialCacheDao.upsertFeedPost(
                    cached.copy(reactionsJson = encodeReactionsJson(merged))
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.message ?: "Não foi possível reagir à publicação.")
            )
        }
    }

    /** Busca os UIDs de amigos na subcoleção `users/{uid}/friends`, usando `doc.id` como fallback. */
    private suspend fun fetchFriendUids(uid: String): Set<String> {
        return runCatching {
            val snapshot = firestore.collection(USERS_COLLECTION)
                .document(uid)
                .collection(FRIENDS_SUBCOLLECTION)
                .get()
                .await()
            snapshot.documents
                .map { doc -> doc.getString("friendUid")?.takeIf { it.isNotBlank() } ?: doc.id }
                .toSet()
        }.getOrElse {
            emptySet()
        }
    }

    private companion object {
        const val POSTS_COLLECTION = "posts"
        const val USERS_COLLECTION = "users"
        const val FRIENDS_SUBCOLLECTION = "friends"
        const val RECENT_POSTS_LIMIT = 60L
        const val CACHE_POSTS_LIMIT = 80
        const val WHERE_IN_LIMIT = 30
        const val MAX_CAPTION_LENGTH = 280
    }
}
