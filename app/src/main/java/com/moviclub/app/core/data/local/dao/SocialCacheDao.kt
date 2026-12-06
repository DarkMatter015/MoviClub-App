package com.moviclub.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.moviclub.app.core.data.local.entity.CachedFriendEntity
import com.moviclub.app.core.data.local.entity.CachedGroupEntity
import com.moviclub.app.core.data.local.entity.CachedRankingEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SocialCacheDao {

    @Query("SELECT * FROM cached_friends ORDER BY display_name ASC")
    fun observeFriends(): Flow<List<CachedFriendEntity>>

    @Upsert
    suspend fun upsertFriends(entities: List<CachedFriendEntity>)

    @Query("DELETE FROM cached_friends")
    suspend fun clearFriends()

    @Transaction
    suspend fun replaceFriends(entities: List<CachedFriendEntity>) {
        clearFriends()
        if (entities.isNotEmpty()) {
            upsertFriends(entities)
        }
    }

    @Query("SELECT * FROM cached_groups WHERE is_member = 1 ORDER BY name ASC")
    fun observeMyGroups(): Flow<List<CachedGroupEntity>>

    @Query("SELECT group_id FROM cached_groups WHERE is_member = 1")
    suspend fun getMyGroupIds(): List<String>

    @Upsert
    suspend fun upsertGroups(entities: List<CachedGroupEntity>)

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
}
