package com.moviclub.app.core.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.moviclub.app.core.data.local.dao.SocialCacheDao
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.mapper.toCacheEntity
import com.moviclub.app.core.data.mapper.toCachedFriendEntity
import com.moviclub.app.core.data.mapper.toCachedGroupEntity
import com.moviclub.app.core.data.mapper.toDomain
import com.moviclub.app.core.data.mapper.toDomainGroup
import com.moviclub.app.core.data.mapper.toEntity
import com.moviclub.app.core.data.remote.dto.FriendLinkDto
import com.moviclub.app.core.data.remote.dto.FriendRequestDto
import com.moviclub.app.core.data.remote.dto.GroupDto
import com.moviclub.app.core.data.remote.dto.GroupInviteCodeDto
import com.moviclub.app.core.data.remote.dto.RankingEntryDto
import com.moviclub.app.core.data.remote.dto.UserMonthlyHistoryDto
import com.moviclub.app.core.data.remote.dto.UserProfileDto
import com.moviclub.app.core.domain.model.FriendRequestItem
import com.moviclub.app.core.domain.model.FriendSummary
import com.moviclub.app.core.domain.model.GroupDetail
import com.moviclub.app.core.domain.model.GroupVisibility
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.MonthlyHistoryRecord
import com.moviclub.app.core.domain.model.RankingEntry
import com.moviclub.app.core.domain.model.RankingScope
import com.moviclub.app.core.domain.model.RelationshipState
import com.moviclub.app.core.domain.model.SocialGroup
import com.moviclub.app.core.domain.model.UserSearchResult
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DateTimeKeys
import com.moviclub.app.core.util.DispatcherProvider
import java.security.SecureRandom
import java.util.Date
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Contrato central da camada social para Rankings/Histórico Mensal, Grupos e Amizades.
 *
 * Centraliza operações de leitura reativa via Room e sincronização/mutação no Firestore.
 */
interface SocialRepository {
    fun observeRanking(scopeKey: String): Flow<List<RankingEntry>>
    suspend fun refreshRanking(scope: RankingScope, monthKey: String, userLeague: League): Result<Unit>
    fun observeMonthlyHistory(): Flow<List<MonthlyHistoryRecord>>
    suspend fun refreshMonthlyHistory(): Result<Unit>

    fun observeMyGroups(): Flow<List<SocialGroup>>
    suspend fun refreshMyGroups(): Result<Unit>
    suspend fun searchPublicGroups(query: String): Result<List<SocialGroup>>
    suspend fun createGroup(
        name: String,
        description: String,
        visibility: GroupVisibility
    ): Result<SocialGroup>
    suspend fun joinGroupByCode(code: String): Result<SocialGroup>
    suspend fun joinPublicGroup(groupId: String): Result<SocialGroup>
    suspend fun getGroupDetail(groupId: String, monthKey: String): Result<GroupDetail>
    suspend fun updateGroup(groupId: String, name: String, description: String): Result<Unit>
    suspend fun leaveGroup(groupId: String): Result<Unit>
    suspend fun deleteGroup(groupId: String): Result<Unit>

    fun observeFriends(chatPreviews: Flow<Map<String, Pair<String, Long>>>): Flow<List<FriendSummary>>
    fun observeIncomingFriendRequests(): Flow<List<FriendRequestItem>>
    suspend fun refreshFriends(): Result<Unit>
    suspend fun searchUsersByUsername(query: String): Result<List<UserSearchResult>>
    suspend fun sendFriendRequest(targetUid: String): Result<Unit>
    suspend fun respondToFriendRequest(requestId: String, accept: Boolean): Result<Unit>
    suspend fun removeFriend(friendUid: String): Result<Unit>
}

@Singleton
class SocialRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val socialCacheDao: SocialCacheDao,
    private val userDao: UserDao,
    private val networkMonitor: NetworkMonitor,
    private val dispatchers: DispatcherProvider
) : SocialRepository {

    override fun observeRanking(scopeKey: String): Flow<List<RankingEntry>> =
        socialCacheDao.observeRanking(scopeKey).map { list -> list.map { it.toDomain() } }

    /**
     * Atualiza o cache local do ranking mensal para [scope] (`GLOBAL`, `MY_LEAGUE` ou `FRIENDS`).
     *
     * Para `FRIENDS`, divide os UIDs em blocos de 30 (`WHERE_IN_LIMIT`) devido à restrição do `whereIn`
     * no Firestore. Caso o usuário ainda não possua entrada remota no mês, injeta um registro a partir
     * do perfil local para exibir sua posição estimada antes de ordenar e salvar no Room.
     */
    override suspend fun refreshRanking(
        scope: RankingScope,
        monthKey: String,
        userLeague: League
    ): Result<Unit> = withContext(dispatchers.io) {
        if (scope == RankingScope.GROUPS) return@withContext Result.success(Unit)
        val uid = firebaseAuth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }

        val scopeKey = rankingScopeKey(scope, monthKey)
        val entriesCollection = firestore.collection(MONTHLY_RANKINGS_COLLECTION)
            .document(monthKey)
            .collection(ENTRIES_SUBCOLLECTION)

        try {
            val dtos = when (scope) {
                RankingScope.GLOBAL -> {
                    entriesCollection
                        .whereEqualTo("isPublic", true)
                        .orderBy("points", Query.Direction.DESCENDING)
                        .limit(RANKING_LIMIT)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { doc ->
                            doc.toObject(RankingEntryDto::class.java)
                                ?.let { it.copy(uid = it.uid.ifBlank { doc.id }) }
                        }
                }
                RankingScope.MY_LEAGUE -> {
                    entriesCollection
                        .whereEqualTo("league", userLeague.name)
                        .orderBy("points", Query.Direction.DESCENDING)
                        .limit(RANKING_LIMIT)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { doc ->
                            doc.toObject(RankingEntryDto::class.java)
                                ?.let { it.copy(uid = it.uid.ifBlank { doc.id }) }
                        }
                }
                RankingScope.FRIENDS -> {
                    val friendUids = fetchFriendUids(uid)
                    val targetUids = (friendUids + uid).distinct()
                    // Firestore limita cláusulas whereIn a 30 valores por consulta.
                    targetUids.chunked(WHERE_IN_LIMIT).flatMap { chunk ->
                        entriesCollection
                            .whereIn(FieldPath.documentId(), chunk)
                            .get()
                            .await()
                            .documents
                            .mapNotNull { doc ->
                                doc.toObject(RankingEntryDto::class.java)
                                    ?.let { it.copy(uid = it.uid.ifBlank { doc.id }) }
                            }
                    }
                }
                RankingScope.GROUPS -> emptyList()
            }

            val mergedByUid = dtos.associateBy { it.uid }.toMutableMap()
            val localProfile = userDao.getProfile(uid)
            // Garante que o usuário apareça no ranking mesmo antes da primeira sincronização remota no mês.
            if (uid !in mergedByUid && localProfile != null) {
                val monthPoints = if (localProfile.currentMonthKey == monthKey) {
                    localProfile.currentMonthPoints
                } else {
                    0
                }
                val resolvedLeague = League.fromPoints(monthPoints)
                val shouldInclude = when (scope) {
                    RankingScope.MY_LEAGUE -> resolvedLeague == userLeague
                    RankingScope.FRIENDS -> true
                    RankingScope.GLOBAL -> localProfile.isPublicRanking
                    RankingScope.GROUPS -> false
                }
                if (shouldInclude) {
                    mergedByUid[uid] = RankingEntryDto(
                        uid = uid,
                        displayName = localProfile.displayName,
                        username = localProfile.username,
                        photoUrl = localProfile.photoUrl,
                        points = monthPoints,
                        workoutsCount = 0,
                        league = resolvedLeague.name,
                        isPublic = localProfile.isPublicRanking
                    )
                }
            }

            val now = System.currentTimeMillis()
            val sorted = mergedByUid.values
                .sortedWith(compareByDescending<RankingEntryDto> { it.points }.thenBy { it.displayName })
                .mapIndexed { index, dto ->
                    dto.toCacheEntity(
                        scopeKey = scopeKey,
                        position = index + 1,
                        cachedAt = now
                    )
                }

            socialCacheDao.replaceRanking(scopeKey, sorted)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.message ?: "Não foi possível carregar o ranking.")
            )
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMonthlyHistory(): Flow<List<MonthlyHistoryRecord>> {
        val uid = firebaseAuth.currentUser?.uid
        return if (uid.isNullOrBlank()) {
            flowOf(emptyList())
        } else {
            userDao.observeMonthlyHistory(uid).map { list -> list.map { it.toDomain() } }
        }
    }

    /**
     * Busca o histórico de ciclos mensais encerrados do usuário e calcula sua posição global
     * via agregação `count()` no servidor para cada mês encontrado.
     */
    override suspend fun refreshMonthlyHistory(): Result<Unit> = withContext(dispatchers.io) {
        val uid = firebaseAuth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }
        try {
            val snapshots = firestore.collection(USERS_COLLECTION)
                .document(uid)
                .collection(MONTHLY_HISTORY_SUBCOLLECTION)
                .get()
                .await()
            val entities = snapshots.documents.mapNotNull { doc ->
                val dto = doc.toObject(UserMonthlyHistoryDto::class.java) ?: return@mapNotNull null
                val monthKey = dto.monthKey.ifBlank { doc.id }
                val rank = fetchGlobalRankForMonth(monthKey, dto.points)
                dto.toEntity(uid = uid, fallbackMonthKey = doc.id).copy(finalGlobalRank = rank)
            }
            if (entities.isNotEmpty()) {
                userDao.upsertMonthlyHistoryList(entities)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.message ?: "Não foi possível carregar o histórico mensal.")
            )
        }
    }

    override fun observeMyGroups(): Flow<List<SocialGroup>> =
        socialCacheDao.observeMyGroups().map { list -> list.map { it.toDomain() } }

    /**
     * Atualiza no Room a lista de grupos em que o usuário participa (`memberUids array-contains uid`),
     * consultando também sua posição no ranking do mês corrente em cada grupo.
     */
    override suspend fun refreshMyGroups(): Result<Unit> = withContext(dispatchers.io) {
        val uid = firebaseAuth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }

        try {
            val snapshot = firestore.collection(GROUPS_COLLECTION)
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val monthKey = DateTimeKeys.currentMonthKey()
            val now = System.currentTimeMillis()
            val entities = snapshot.documents.mapNotNull { doc ->
                val dto = doc.toObject(GroupDto::class.java) ?: return@mapNotNull null
                val groupId = dto.id.ifBlank { doc.id }
                val userRank = fetchGroupUserRank(groupId, monthKey, uid)
                dto.toCachedGroupEntity(
                    fallbackGroupId = groupId,
                    isMember = true,
                    currentUserRank = userRank,
                    cachedAt = now
                )
            }
            socialCacheDao.replaceMyGroups(entities)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.message ?: "Não foi possível atualizar seus grupos.")
            )
        }
    }

    /**
     * Pesquisa grupos públicos por prefixo em `nameLowercase` (ou top 30 por membros se vazio),
     * filtrando fora os grupos dos quais o usuário já é membro.
     */
    override suspend fun searchPublicGroups(query: String): Result<List<SocialGroup>> =
        withContext(dispatchers.io) {
            val uid = firebaseAuth.currentUser?.uid
                ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
            if (!networkMonitor.isCurrentlyOnline()) {
                return@withContext Result.failure(
                    IllegalStateException("Conecte-se à internet para usar recursos sociais.")
                )
            }

            try {
                val normalized = query.trim().lowercase()
                val snapshot = if (normalized.isEmpty()) {
                    firestore.collection(GROUPS_COLLECTION)
                        .whereEqualTo("isPublic", true)
                        .orderBy("membersCount", Query.Direction.DESCENDING)
                        .limit(30)
                        .get()
                        .await()
                } else {
                    firestore.collection(GROUPS_COLLECTION)
                        .whereEqualTo("isPublic", true)
                        .orderBy("nameLowercase", Query.Direction.ASCENDING)
                        .startAt(normalized)
                        .endAt("$normalized\uf8ff")
                        .limit(30)
                        .get()
                        .await()
                }
                val groups = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(GroupDto::class.java)
                        ?.toDomainGroup(fallbackGroupId = doc.id, currentUid = uid)
                }.filter { !it.isMember }
                Result.success(groups)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(e.message ?: "Não foi possível buscar grupos públicos.")
                )
            }
        }

    /**
     * Cria um grupo público ou privado com código de convite único de 6 caracteres.
     *
     * Executa escrita em duas etapas por segurança das Firestore Rules: primeiro grava
     * `groups/{groupId}` e `group_invite_codes/{inviteCode}` em batch; somente depois cria
     * a entrada inicial no ranking mensal do grupo, garantindo que a regra de subcoleção já
     * enxergue o documento pai e `ownerUid == uid`.
     */
    override suspend fun createGroup(
        name: String,
        description: String,
        visibility: GroupVisibility
    ): Result<SocialGroup> = withContext(dispatchers.io) {
        val currentUser = firebaseAuth.currentUser
            ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }

        val cleanName = name.trim()
        if (cleanName.length !in 3..40) {
            return@withContext Result.failure(
                IllegalStateException("O nome do grupo deve ter entre 3 e 40 caracteres.")
            )
        }
        val cleanDesc = description.trim().take(140)
        val uid = currentUser.uid
        val profile = userDao.getProfile(uid)

        try {
            val groupId = UUID.randomUUID().toString()
            val inviteCode = allocateUniqueInviteCode()
            val now = Timestamp.now()
            val monthKey = DateTimeKeys.currentMonthKey()

            val groupDto = GroupDto(
                id = groupId,
                name = cleanName,
                nameLowercase = cleanName.lowercase(),
                description = cleanDesc,
                isPublic = visibility == GroupVisibility.PUBLIC,
                inviteCode = inviteCode,
                ownerUid = uid,
                memberUids = listOf(uid),
                membersCount = 1,
                createdAt = now
            )
            val codeDto = GroupInviteCodeDto(
                inviteCode = inviteCode,
                groupId = groupId,
                ownerUid = uid,
                createdAt = now
            )
            val initialEntry = RankingEntryDto(
                uid = uid,
                displayName = profile?.displayName ?: currentUser.displayName ?: "Atleta MoviClub",
                username = profile?.username.orEmpty(),
                photoUrl = profile?.photoUrl ?: currentUser.photoUrl?.toString(),
                points = 0,
                workoutsCount = 0,
                league = League.fromPoints(profile?.currentMonthPoints ?: 0).name,
                isPublic = profile?.isPublicRanking ?: true,
                updatedAt = now
            )

            // Etapa 1: cria o documento do grupo e reserva o código de convite atomicamente.
            val batch = firestore.batch()
            batch.set(firestore.collection(GROUPS_COLLECTION).document(groupId), groupDto)
            batch.set(firestore.collection(GROUP_INVITE_CODES_COLLECTION).document(inviteCode), codeDto)
            batch.commit().await()

            // Etapa 2: cria a entrada inicial no ranking somente após o grupo existir para as regras do Firestore.
            firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .collection(RANKINGS_SUBCOLLECTION)
                .document(monthKey)
                .collection(ENTRIES_SUBCOLLECTION)
                .document(uid)
                .set(initialEntry)
                .await()

            val entity = groupDto.toCachedGroupEntity(
                fallbackGroupId = groupId,
                isMember = true,
                currentUserRank = 1,
                cachedAt = System.currentTimeMillis()
            )
            socialCacheDao.upsertGroups(listOf(entity))
            Result.success(entity.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            val friendlyMessage = when (e.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Sem permissão para criar o grupo. Verifique sua sessão e tente novamente."
                FirebaseFirestoreException.Code.UNAVAILABLE ->
                    "Sem conexão com o servidor. Tente novamente."
                else -> "Não foi possível criar o grupo. Tente novamente."
            }
            Result.failure(IllegalStateException(friendlyMessage))
        } catch (_: Exception) {
            Result.failure(
                IllegalStateException("Não foi possível criar o grupo.")
            )
        }
    }

    /**
     * Resolve o código de convite de 6 caracteres em `group_invite_codes` e ingressa no grupo.
     */
    override suspend fun joinGroupByCode(code: String): Result<SocialGroup> =
        withContext(dispatchers.io) {
            val uid = firebaseAuth.currentUser?.uid
                ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
            if (!networkMonitor.isCurrentlyOnline()) {
                return@withContext Result.failure(
                    IllegalStateException("Conecte-se à internet para usar recursos sociais.")
                )
            }

            val cleanCode = code.trim().uppercase()
            if (cleanCode.length != 6) {
                return@withContext Result.failure(
                    IllegalStateException("Digite um código válido de 6 caracteres.")
                )
            }

            try {
                val codeDoc = firestore.collection(GROUP_INVITE_CODES_COLLECTION)
                    .document(cleanCode)
                    .get()
                    .await()
                val groupId = codeDoc.getString("groupId")
                    ?.takeIf { it.isNotBlank() }
                    ?: return@withContext Result.failure(
                        IllegalStateException("Código de convite não encontrado.")
                    )
                joinGroupInternal(groupId, uid)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(e.message ?: "Não foi possível entrar no grupo.")
                )
            }
        }

    override suspend fun joinPublicGroup(groupId: String): Result<SocialGroup> =
        withContext(dispatchers.io) {
            val uid = firebaseAuth.currentUser?.uid
                ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
            if (!networkMonitor.isCurrentlyOnline()) {
                return@withContext Result.failure(
                    IllegalStateException("Conecte-se à internet para usar recursos sociais.")
                )
            }
            joinGroupInternal(groupId, uid)
        }

    /** Carrega os metadados do grupo e o ranking do ciclo [monthKey] diretamente do Firestore. */
    override suspend fun getGroupDetail(groupId: String, monthKey: String): Result<GroupDetail> =
        withContext(dispatchers.io) {
            val uid = firebaseAuth.currentUser?.uid
                ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
            if (!networkMonitor.isCurrentlyOnline()) {
                return@withContext Result.failure(
                    IllegalStateException("Conecte-se à internet para usar recursos sociais.")
                )
            }

            try {
                val groupDoc = firestore.collection(GROUPS_COLLECTION)
                    .document(groupId)
                    .get()
                    .await()
                val groupDto = groupDoc.toObject(GroupDto::class.java)
                    ?: return@withContext Result.failure(
                        IllegalStateException("Grupo não encontrado.")
                    )

                val entriesSnap = firestore.collection(GROUPS_COLLECTION)
                    .document(groupId)
                    .collection(RANKINGS_SUBCOLLECTION)
                    .document(monthKey)
                    .collection(ENTRIES_SUBCOLLECTION)
                    .orderBy("points", Query.Direction.DESCENDING)
                    .limit(RANKING_LIMIT)
                    .get()
                    .await()

                val entries = entriesSnap.documents.mapIndexedNotNull { index, doc ->
                    doc.toObject(RankingEntryDto::class.java)
                        ?.let { it.copy(uid = it.uid.ifBlank { doc.id }).toDomain(index + 1) }
                }
                val currentUserEntry = entries.firstOrNull { it.uid == uid }
                val domainGroup = groupDto.toDomainGroup(
                    fallbackGroupId = groupId,
                    currentUid = uid,
                    currentUserRank = currentUserEntry?.position
                )
                Result.success(GroupDetail(domainGroup, entries, currentUserEntry))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(e.message ?: "Não foi possível abrir o grupo.")
                )
            }
        }

    /** Atualiza nome, `nameLowercase` e descrição do grupo (exclusivo do dono nas regras) e recarrega o cache. */
    override suspend fun updateGroup(
        groupId: String,
        name: String,
        description: String
    ): Result<Unit> = withContext(dispatchers.io) {
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }
        val cleanName = name.trim()
        if (cleanName.length !in 3..40) {
            return@withContext Result.failure(
                IllegalStateException("O nome do grupo deve ter entre 3 e 40 caracteres.")
            )
        }
        try {
            firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .update(
                    mapOf(
                        "name" to cleanName,
                        "nameLowercase" to cleanName.lowercase(),
                        "description" to description.trim().take(140)
                    )
                )
                .await()
            refreshMyGroups()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Erro ao atualizar grupo."))
        }
    }

    /**
     * Remove o usuário do grupo de forma transacional (`memberUids` e decremento seguro de `membersCount`)
     * e apaga o grupo do cache local.
     */
    override suspend fun leaveGroup(groupId: String): Result<Unit> = withContext(dispatchers.io) {
        val uid = firebaseAuth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }
        try {
            val groupRef = firestore.collection(GROUPS_COLLECTION).document(groupId)
            firestore.runTransaction { transaction ->
                val snapshot = transaction.get(groupRef)
                val dto = snapshot.toObject(GroupDto::class.java) ?: return@runTransaction
                if (uid in dto.memberUids) {
                    val updatedMembers = dto.memberUids.filterNot { it == uid }
                    transaction.update(
                        groupRef,
                        mapOf(
                            "memberUids" to updatedMembers,
                            "membersCount" to (dto.membersCount - 1).coerceAtLeast(0)
                        )
                    )
                }
            }.await()
            socialCacheDao.deleteGroupById(groupId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Não foi possível sair do grupo."))
        }
    }

    /**
     * Encerra permanentemente o grupo removendo em lote seu documento e o índice em `group_invite_codes`,
     * além de limpar o cache local.
     */
    override suspend fun deleteGroup(groupId: String): Result<Unit> = withContext(dispatchers.io) {
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }
        try {
            val groupRef = firestore.collection(GROUPS_COLLECTION).document(groupId)
            val snapshot = groupRef.get().await()
            val inviteCode = snapshot.getString("inviteCode")
            val batch = firestore.batch()
            if (!inviteCode.isNullOrBlank()) {
                batch.delete(firestore.collection(GROUP_INVITE_CODES_COLLECTION).document(inviteCode))
            }
            batch.delete(groupRef)
            batch.commit().await()
            socialCacheDao.deleteGroupById(groupId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Não foi possível encerrar o grupo."))
        }
    }

    /**
     * Combina a lista de amigos em cache com os previews de chat em tempo real,
     * priorizando na ordenação conversas mais recentes e depois ordem alfabética.
     */
    override fun observeFriends(
        chatPreviews: Flow<Map<String, Pair<String, Long>>>
    ): Flow<List<FriendSummary>> =
        kotlinx.coroutines.flow.combine(
            socialCacheDao.observeFriends(),
            chatPreviews
        ) { friends, previews ->
            friends.map { entity ->
                val preview = previews[entity.friendUid]
                entity.toDomain(
                    lastMessagePreview = preview?.first,
                    lastMessageAtMillis = preview?.second
                )
            }.sortedWith(
                compareByDescending<FriendSummary> { it.lastMessageAtMillis ?: 0L }
                    .thenBy { it.displayName }
            )
        }

    /** Escuta em tempo real solicitações de amizade recebidas com status `PENDING`. */
    override fun observeIncomingFriendRequests(): Flow<List<FriendRequestItem>> {
        val uid = firebaseAuth.currentUser?.uid ?: return flowOf(emptyList())
        return callbackFlow {
            val registration = firestore.collection(FRIEND_REQUESTS_COLLECTION)
                .whereEqualTo("toUid", uid)
                .whereEqualTo("status", "PENDING")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        trySend(emptyList())
                        return@addSnapshotListener
                    }
                    val requests = snapshot?.documents?.mapNotNull { doc ->
                        doc.toObject(FriendRequestDto::class.java)?.toDomain(doc.id)
                    }.orEmpty()
                    trySend(requests)
                }
            awaitClose { registration.remove() }
        }
    }

    /**
     * Sincroniza os perfis dos amigos em blocos de 30 (`whereIn` por documentId) e substitui o cache Room.
     */
    override suspend fun refreshFriends(): Result<Unit> = withContext(dispatchers.io) {
        val uid = firebaseAuth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }

        try {
            val friendUids = fetchFriendUids(uid).toList()
            val now = System.currentTimeMillis()
            val entities = if (friendUids.isEmpty()) {
                emptyList()
            } else {
                friendUids.chunked(WHERE_IN_LIMIT).flatMap { chunk ->
                    firestore.collection(USERS_COLLECTION)
                        .whereIn(FieldPath.documentId(), chunk)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { doc ->
                            doc.toObject(UserProfileDto::class.java)
                                ?.toCachedFriendEntity(fallbackUid = doc.id, cachedAt = now)
                        }
                }
            }
            socialCacheDao.replaceFriends(entities)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.message ?: "Não foi possível atualizar a lista de amigos.")
            )
        }
    }

    /**
     * Busca usuários por prefixo de `@username` e cruza com amizades e solicitações pendentes
     * (enviadas e recebidas) para resolver o [RelationshipState] de cada resultado.
     */
    override suspend fun searchUsersByUsername(query: String): Result<List<UserSearchResult>> =
        withContext(dispatchers.io) {
            val uid = firebaseAuth.currentUser?.uid
                ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
            if (!networkMonitor.isCurrentlyOnline()) {
                return@withContext Result.failure(
                    IllegalStateException("Conecte-se à internet para usar recursos sociais.")
                )
            }

            val clean = query.trim().removePrefix("@").lowercase()
            if (clean.length < 2) {
                return@withContext Result.success(emptyList())
            }

            try {
                val usersSnapshot = firestore.collection(USERS_COLLECTION)
                    .orderBy("username")
                    .startAt(clean)
                    .endAt("$clean\uf8ff")
                    .limit(15)
                    .get()
                    .await()

                val friendUids = fetchFriendUids(uid)
                val outgoingPendingUids = firestore.collection(FRIEND_REQUESTS_COLLECTION)
                    .whereEqualTo("fromUid", uid)
                    .whereEqualTo("status", "PENDING")
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.getString("toUid") }
                    .toSet()

                val incomingPendingUids = firestore.collection(FRIEND_REQUESTS_COLLECTION)
                    .whereEqualTo("toUid", uid)
                    .whereEqualTo("status", "PENDING")
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.getString("fromUid") }
                    .toSet()

                val results = usersSnapshot.documents.mapNotNull { doc ->
                    val dto = doc.toObject(UserProfileDto::class.java) ?: return@mapNotNull null
                    val targetUid = dto.uid.ifBlank { doc.id }
                    if (targetUid == uid || dto.username.isBlank()) return@mapNotNull null

                    val state = when {
                        targetUid in friendUids -> RelationshipState.ALREADY_FRIEND
                        targetUid in outgoingPendingUids -> RelationshipState.OUTGOING_PENDING
                        targetUid in incomingPendingUids -> RelationshipState.INCOMING_PENDING
                        else -> RelationshipState.NONE
                    }

                    UserSearchResult(
                        uid = targetUid,
                        displayName = dto.displayName.ifBlank { "Atleta MoviClub" },
                        username = dto.username.trim().lowercase(),
                        photoUrl = dto.photoUrl,
                        profileScore = dto.profileScore.coerceIn(0, 100),
                        currentLeague = League.fromNameOrDefault(dto.currentLeague),
                        relationshipState = state
                    )
                }
                Result.success(results)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(e.message ?: "Não foi possível buscar usuários.")
                )
            }
        }

    /**
     * Envia solicitação de amizade usando ID determinístico (`{fromUid}_{toUid}`) para evitar duplicatas.
     */
    override suspend fun sendFriendRequest(targetUid: String): Result<Unit> =
        withContext(dispatchers.io) {
            val currentUser = firebaseAuth.currentUser
                ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
            if (!networkMonitor.isCurrentlyOnline()) {
                return@withContext Result.failure(
                    IllegalStateException("Conecte-se à internet para usar recursos sociais.")
                )
            }

            val uid = currentUser.uid
            if (uid == targetUid) {
                return@withContext Result.failure(
                    IllegalStateException("Você não pode adicionar a si mesmo.")
                )
            }

            val profile = userDao.getProfile(uid)
            val requestId = "${uid}_$targetUid"
            val dto = FriendRequestDto(
                id = requestId,
                fromUid = uid,
                fromDisplayName = profile?.displayName ?: currentUser.displayName ?: "Atleta MoviClub",
                fromUsername = profile?.username.orEmpty(),
                fromPhotoUrl = profile?.photoUrl ?: currentUser.photoUrl?.toString(),
                toUid = targetUid,
                status = "PENDING",
                createdAt = Timestamp.now()
            )
            try {
                firestore.collection(FRIEND_REQUESTS_COLLECTION)
                    .document(requestId)
                    .set(dto)
                    .await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(e.message ?: "Não foi possível enviar a solicitação.")
                )
            }
        }

    /**
     * Responde a uma solicitação (`ACCEPTED` ou `DECLINED`) em batch atômico.
     *
     * Quando aceita, grava o vínculo bidirecional na subcoleção `friends` de ambos os usuários
     * e atualiza o cache local de amigos.
     */
    override suspend fun respondToFriendRequest(requestId: String, accept: Boolean): Result<Unit> =
        withContext(dispatchers.io) {
            val uid = firebaseAuth.currentUser?.uid
                ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
            if (!networkMonitor.isCurrentlyOnline()) {
                return@withContext Result.failure(
                    IllegalStateException("Conecte-se à internet para usar recursos sociais.")
                )
            }

            try {
                val requestRef = firestore.collection(FRIEND_REQUESTS_COLLECTION).document(requestId)
                val snapshot = requestRef.get().await()
                val fromUid = snapshot.getString("fromUid")
                    ?: return@withContext Result.failure(IllegalStateException("Solicitação inválida."))

                val batch = firestore.batch()
                batch.update(requestRef, "status", if (accept) "ACCEPTED" else "DECLINED")
                if (accept) {
                    val now = Timestamp.now()
                    batch.set(
                        firestore.collection(USERS_COLLECTION).document(uid)
                            .collection(FRIENDS_SUBCOLLECTION).document(fromUid),
                        FriendLinkDto(friendUid = fromUid, since = now)
                    )
                    batch.set(
                        firestore.collection(USERS_COLLECTION).document(fromUid)
                            .collection(FRIENDS_SUBCOLLECTION).document(uid),
                        FriendLinkDto(friendUid = uid, since = now)
                    )
                }
                batch.commit().await()
                if (accept) {
                    refreshFriends()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(e.message ?: "Não foi possível responder à solicitação.")
                )
            }
        }

    /** Remove o vínculo de amizade bidirecionalmente em batch no Firestore e atualiza o cache local. */
    override suspend fun removeFriend(friendUid: String): Result<Unit> = withContext(dispatchers.io) {
        val uid = firebaseAuth.currentUser?.uid
            ?: return@withContext Result.failure(IllegalStateException("Sessão expirada."))
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para usar recursos sociais.")
            )
        }
        try {
            val batch = firestore.batch()
            batch.delete(
                firestore.collection(USERS_COLLECTION).document(uid)
                    .collection(FRIENDS_SUBCOLLECTION).document(friendUid)
            )
            batch.delete(
                firestore.collection(USERS_COLLECTION).document(friendUid)
                    .collection(FRIENDS_SUBCOLLECTION).document(uid)
            )
            batch.commit().await()
            refreshFriends()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Não foi possível remover o amigo."))
        }
    }

    /**
     * Executa o ingresso transacional no grupo (`memberUids` + `membersCount`), cria a entrada inicial
     * com 0 pontos no ranking do mês caso ainda não exista e atualiza o cache Room.
     */
    private suspend fun joinGroupInternal(groupId: String, uid: String): Result<SocialGroup> {
        val currentUser = firebaseAuth.currentUser
        val profile = userDao.getProfile(uid)
        val groupRef = firestore.collection(GROUPS_COLLECTION).document(groupId)
        val monthKey = DateTimeKeys.currentMonthKey()
        val entryRef = groupRef.collection(RANKINGS_SUBCOLLECTION)
            .document(monthKey)
            .collection(ENTRIES_SUBCOLLECTION)
            .document(uid)

        return try {
            val updatedDto = firestore.runTransaction { transaction ->
                val snapshot = transaction.get(groupRef)
                val dto = snapshot.toObject(GroupDto::class.java)
                    ?: throw IllegalStateException("Grupo não encontrado.")
                if (uid !in dto.memberUids) {
                    val updatedMembers = dto.memberUids + uid
                    transaction.update(
                        groupRef,
                        mapOf(
                            "memberUids" to FieldValue.arrayUnion(uid),
                            "membersCount" to dto.membersCount + 1
                        )
                    )
                    dto.copy(memberUids = updatedMembers, membersCount = dto.membersCount + 1)
                } else {
                    dto
                }
            }.await()

            val entrySnap = entryRef.get().await()
            if (!entrySnap.exists()) {
                val initialEntry = RankingEntryDto(
                    uid = uid,
                    displayName = profile?.displayName ?: currentUser?.displayName ?: "Atleta MoviClub",
                    username = profile?.username.orEmpty(),
                    photoUrl = profile?.photoUrl ?: currentUser?.photoUrl?.toString(),
                    points = 0,
                    workoutsCount = 0,
                    league = League.fromPoints(profile?.currentMonthPoints ?: 0).name,
                    isPublic = profile?.isPublicRanking ?: true,
                    updatedAt = Timestamp.now()
                )
                entryRef.set(initialEntry).await()
            }

            val rank = fetchGroupUserRank(groupId, monthKey, uid)
            val entity = updatedDto.toCachedGroupEntity(
                fallbackGroupId = groupId,
                isMember = true,
                currentUserRank = rank,
                cachedAt = System.currentTimeMillis()
            )
            socialCacheDao.upsertGroups(listOf(entity))
            Result.success(entity.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "Não foi possível entrar no grupo."))
        }
    }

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
        }.getOrElse { emptySet() }
    }

    /** Calcula a posição do usuário no grupo usando agregação `count()` no servidor (`points > myPoints`). */
    private suspend fun fetchGroupUserRank(groupId: String, monthKey: String, uid: String): Int? {
        return runCatching {
            val entriesCollection = firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .collection(RANKINGS_SUBCOLLECTION)
                .document(monthKey)
                .collection(ENTRIES_SUBCOLLECTION)
            val mySnap = entriesCollection.document(uid).get().await()
            val myPoints = mySnap.getLong("points")?.toInt() ?: return null
            val higherCount = entriesCollection
                .whereGreaterThan("points", myPoints)
                .count()
                .get(com.google.firebase.firestore.AggregateSource.SERVER)
                .await()
                .count
            higherCount.toInt() + 1
        }.getOrNull()
    }

    private suspend fun fetchGlobalRankForMonth(monthKey: String, points: Int): Int? {
        return runCatching {
            val count = firestore.collection(MONTHLY_RANKINGS_COLLECTION)
                .document(monthKey)
                .collection(ENTRIES_SUBCOLLECTION)
                .whereEqualTo("isPublic", true)
                .whereGreaterThan("points", points)
                .count()
                .get(com.google.firebase.firestore.AggregateSource.SERVER)
                .await()
                .count
            count.toInt() + 1
        }.getOrNull()
    }

    /** Gera código alfanumérico de 6 caracteres sem caracteres ambíguos, checando colisões no Firestore. */
    private suspend fun allocateUniqueInviteCode(): String {
        repeat(8) {
            val candidate = buildString(6) {
                repeat(6) {
                    append(INVITE_ALPHABET[random.nextInt(INVITE_ALPHABET.length)])
                }
            }
            val existing = firestore.collection(GROUP_INVITE_CODES_COLLECTION)
                .document(candidate)
                .get()
                .await()
            if (!existing.exists()) return candidate
        }
        return UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
    }

    private companion object {
        const val USERS_COLLECTION = "users"
        const val FRIENDS_SUBCOLLECTION = "friends"
        const val FRIEND_REQUESTS_COLLECTION = "friend_requests"
        const val MONTHLY_RANKINGS_COLLECTION = "monthly_rankings"
        const val MONTHLY_HISTORY_SUBCOLLECTION = "monthly_history"
        const val GROUPS_COLLECTION = "groups"
        const val GROUP_INVITE_CODES_COLLECTION = "group_invite_codes"
        const val RANKINGS_SUBCOLLECTION = "rankings"
        const val ENTRIES_SUBCOLLECTION = "entries"
        const val RANKING_LIMIT = 50L
        const val WHERE_IN_LIMIT = 30
        const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()

        fun rankingScopeKey(scope: RankingScope, monthKey: String): String =
            "${monthKey}_${scope.name}"
    }
}
