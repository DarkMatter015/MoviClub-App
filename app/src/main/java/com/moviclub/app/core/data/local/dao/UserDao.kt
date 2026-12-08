package com.moviclub.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.moviclub.app.core.data.local.entity.ModalityProgressEntity
import com.moviclub.app.core.data.local.entity.MonthlyHistoryEntity
import com.moviclub.app.core.data.local.entity.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {

    @Query("SELECT * FROM user_profile WHERE uid = :uid LIMIT 1")
    fun observeProfile(uid: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE uid = :uid LIMIT 1")
    suspend fun getProfile(uid: String): UserProfileEntity?

    @Query("SELECT uid FROM user_profile LIMIT 1")
    suspend fun getAnyStoredUid(): String?

    @Upsert
    suspend fun upsertProfile(entity: UserProfileEntity)

    @Query(
        "UPDATE user_profile SET display_name = :displayName, username = :username, " +
            "updated_at = :updatedAt WHERE uid = :uid"
    )
    suspend fun updateIdentity(
        uid: String,
        displayName: String,
        username: String,
        updatedAt: Long
    )

    @Query(
        "UPDATE user_profile SET weekly_goal_type = :goalType, weekly_goal_target = :target, " +
            "updated_at = :updatedAt WHERE uid = :uid"
    )
    suspend fun updateWeeklyGoal(
        uid: String,
        goalType: String,
        target: Int,
        updatedAt: Long
    )

    @Query(
        "UPDATE user_profile SET is_public_ranking = :isPublic, updated_at = :updatedAt " +
            "WHERE uid = :uid"
    )
    suspend fun updateGlobalRankingVisibility(
        uid: String,
        isPublic: Boolean,
        updatedAt: Long
    )

    @Query(
        "UPDATE user_profile SET profile_score = :profileScore, updated_at = :updatedAt " +
            "WHERE uid = :uid"
    )
    suspend fun updateProfileScore(
        uid: String,
        profileScore: Int,
        updatedAt: Long
    )

    @Query("SELECT * FROM modality_progress WHERE uid = :uid")
    fun observeModalityProgress(uid: String): Flow<List<ModalityProgressEntity>>

    @Query("SELECT * FROM modality_progress WHERE uid = :uid")
    suspend fun getModalityProgress(uid: String): List<ModalityProgressEntity>

    @Upsert
    suspend fun upsertModalityProgress(entities: List<ModalityProgressEntity>)

    @Query("SELECT * FROM monthly_history WHERE uid = :uid ORDER BY month_key DESC")
    fun observeMonthlyHistory(uid: String): Flow<List<MonthlyHistoryEntity>>

    @Upsert
    suspend fun upsertMonthlyHistory(entity: MonthlyHistoryEntity)

    @Upsert
    suspend fun upsertMonthlyHistoryList(entities: List<MonthlyHistoryEntity>)

    @Query(
        "UPDATE monthly_history SET final_global_rank = :rank " +
            "WHERE uid = :uid AND month_key = :monthKey"
    )
    suspend fun updateMonthlyFinalRank(uid: String, monthKey: String, rank: Int)

    @Query("DELETE FROM monthly_history")
    suspend fun clearMonthlyHistory()

    @Query("DELETE FROM user_profile")
    suspend fun clearProfiles()
}
