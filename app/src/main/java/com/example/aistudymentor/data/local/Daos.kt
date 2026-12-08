package com.example.aistudymentor.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity): Long

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: Long): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun observeUserById(id: Long): Flow<UserEntity?>

    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users")
    suspend fun getAllUsersOnce(): List<UserEntity>
}

@Dao
interface QaDao {
    @Insert
    suspend fun insertHistory(item: QaHistoryEntity): Long

    @Query("SELECT * FROM qa_history WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeHistoryByUser(userId: Long): Flow<List<QaHistoryEntity>>

    @Query("SELECT * FROM qa_history WHERE userId = :userId ORDER BY createdAt DESC")
    suspend fun getHistoryByUserOnce(userId: Long): List<QaHistoryEntity>

    @Query("SELECT * FROM qa_history ORDER BY createdAt DESC")
    suspend fun getAllHistoryOnce(): List<QaHistoryEntity>

    @Query("UPDATE qa_history SET isBookmarked = :bookmarked WHERE id = :id")
    suspend fun updateBookmark(id: Long, bookmarked: Boolean)

    @Query("DELETE FROM qa_history WHERE userId = :userId")
    suspend fun deleteHistoryByUser(userId: Long)

    @Query("SELECT * FROM qa_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getCacheByKey(cacheKey: String): QaCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCache(cache: QaCacheEntity)

    @Query("UPDATE qa_cache SET hitCount = hitCount + 1, updatedAt = :now WHERE id = :id")
    suspend fun incrementCacheHit(id: Long, now: Long = System.currentTimeMillis())

    @Query("SELECT COALESCE(SUM(hitCount - 1), 0) FROM qa_cache")
    suspend fun getTotalCacheHits(): Int
}

@Dao
interface PracticeDao {
    @Insert
    suspend fun insertAttempt(attempt: PracticeAttemptEntity)

    @Query("SELECT * FROM practice_attempts WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeAttemptsByUser(userId: Long): Flow<List<PracticeAttemptEntity>>
}

@Dao
interface NotificationDao {
    @Insert
    suspend fun insertNotification(notification: NotificationEntity)

    @Query("SELECT * FROM notifications WHERE targetUserId IS NULL OR targetUserId = :userId ORDER BY createdAt DESC")
    fun observeNotificationsForUser(userId: Long): Flow<List<NotificationEntity>>

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markAsRead(id: Long)

    @Query("UPDATE notifications SET isRead = 1 WHERE targetUserId IS NULL OR targetUserId = :userId")
    suspend fun markAllAsRead(userId: Long)
}

@Dao
interface FeedbackDao {
    @Insert
    suspend fun insertFeedback(feedback: FeedbackEntity)

    @Query("SELECT * FROM feedbacks ORDER BY createdAt DESC")
    fun observeAllFeedbacks(): Flow<List<FeedbackEntity>>

    @Query("SELECT * FROM feedbacks ORDER BY createdAt DESC")
    suspend fun getAllFeedbacksOnce(): List<FeedbackEntity>

    @Query("UPDATE feedbacks SET status = :status WHERE id = :id")
    suspend fun updateFeedbackStatus(id: Long, status: String)
}