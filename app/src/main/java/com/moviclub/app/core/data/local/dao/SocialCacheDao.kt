package com.moviclub.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.moviclub.app.core.data.local.entity.CachedChatMessageEntity
import com.moviclub.app.core.data.local.entity.CachedFeedPostEntity
import com.moviclub.app.core.data.local.entity.CachedFriendEntity
import com.moviclub.app.core.data.local.entity.CachedGroupEntity
import com.moviclub.app.core.data.local.entity.CachedRankingEntryEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO de cache local para funcionalidades sociais (amigos, grupos, rankings, feed e chat).
 *
 * Adota o padrão `replace*` em `@Transaction` (limpeza + upsert em lote) para garantir que
 * atualizações completas vindas do Firestore não deixem registros órfãos ou estados parciais
 * visíveis para os coletores de `Flow`.
 */
@Dao
interface SocialCacheDao {

    @Query("SELECT * FROM cached_friends ORDER BY display_name ASC")
    fun observeFriends(): Flow<List<CachedFriendEntity>>

    @Upsert
    suspend fun upsertFriends(entities: List<CachedFriendEntity>)

    @Query("DELETE FROM cached_friends")
    suspend fun clearFriends()

    /** Substitui atomicamente a lista de amigos em cache sem emitir estado intermediário vazio. */
    @Transaction
    suspend fun replaceFriends(entities: List<CachedFriendEntity>) {
        clearFriends()
        if (entities.isNotEmpty()) {
            upsertFriends(entities)
        }
    }

    @Query("SELECT * FROM cached_groups WHERE is_member = 1 ORDER BY name ASC")
    fun observeMyGroups(): Flow<List<CachedGroupEntity>>

    /** Lista os IDs dos grupos do usuário usados no fan-out de ranking do [SyncWorkoutWorker]. */
    @Query("SELECT group_id FROM cached_groups WHERE is_member = 1")
    suspend fun getMyGroupIds(): List<String>

    @Upsert
    suspend fun upsertGroups(entities: List<CachedGroupEntity>)

    /** Remove um grupo específico do cache (ex.: quando o servidor retorna `NOT_FOUND`/`PERMISSION_DENIED`). */
    @Query("DELETE FROM cached_groups WHERE group_id = :groupId")
    suspend fun deleteGroupById(groupId: String)

    @Query("DELETE FROM cached_groups WHERE is_member = 1")
    suspend fun clearMyGroups()

    @Transaction
    suspend fun replaceMyGroups(entities: List<CachedGroupEntity>) {
        clearMyGroups()
        if (entities.isNotEmpty()) {
            upsertGroups(entities)
        }
    }

    @Query("SELECT * FROM cached_rankings WHERE scope_key = :scopeKey ORDER BY position ASC")
    fun observeRanking(scopeKey: String): Flow<List<CachedRankingEntryEntity>>

    @Upsert
    suspend fun upsertRankingEntries(entities: List<CachedRankingEntryEntity>)

    @Query("DELETE FROM cached_rankings WHERE scope_key = :scopeKey")
    suspend fun clearRankingScope(scopeKey: String)

    @Transaction
    suspend fun replaceRanking(scopeKey: String, entities: List<CachedRankingEntryEntity>) {
        clearRankingScope(scopeKey)
        if (entities.isNotEmpty()) {
            upsertRankingEntries(entities)
        }
    }

    @Query("SELECT * FROM cached_feed_posts ORDER BY created_at DESC")
    fun observeFeedPosts(): Flow<List<CachedFeedPostEntity>>

    @Query("SELECT * FROM cached_feed_posts WHERE id = :postId LIMIT 1")
    suspend fun getFeedPostById(postId: String): CachedFeedPostEntity?

    @Upsert
    suspend fun upsertFeedPost(entity: CachedFeedPostEntity)

    @Upsert
    suspend fun upsertFeedPosts(entities: List<CachedFeedPostEntity>)

    @Query("DELETE FROM cached_feed_posts")
    suspend fun clearFeedPosts()

    @Transaction
    suspend fun replaceFeedPosts(entities: List<CachedFeedPostEntity>) {
        clearFeedPosts()
        if (entities.isNotEmpty()) {
            upsertFeedPosts(entities)
        }
    }

    @Query("SELECT * FROM cached_chat_messages WHERE chat_id = :chatId ORDER BY created_at ASC")
    fun observeChatMessages(chatId: String): Flow<List<CachedChatMessageEntity>>

    @Query("SELECT * FROM cached_chat_messages WHERE id = :messageId LIMIT 1")
    suspend fun getChatMessageById(messageId: String): CachedChatMessageEntity?

    @Upsert
    suspend fun upsertChatMessage(entity: CachedChatMessageEntity)

    @Upsert
    suspend fun upsertChatMessages(entities: List<CachedChatMessageEntity>)

    @Query("DELETE FROM cached_chat_messages WHERE chat_id = :chatId")
    suspend fun clearChatMessages(chatId: String)

    @Transaction
    suspend fun replaceChatMessages(chatId: String, entities: List<CachedChatMessageEntity>) {
        clearChatMessages(chatId)
        if (entities.isNotEmpty()) {
            upsertChatMessages(entities)
        }
    }
}
