package com.example.aistudymentor.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val email: String,
    val passwordHash: String,
    val role: String = "USER", // USER | ADMIN
    val educationLevel: String = "THPT", // THCS | THPT | ĐẠI HỌC
    val favoriteSubject: String = "Toán",
    val explanationStyle: String = "Từng bước", // Ngắn gọn | Chi tiết | Từng bước
    val childSafeMode: Boolean = false,
    val isLocked: Boolean = false,
    val xp: Int = 0,
    val solvedCount: Int = 0,
    val streakDays: Int = 1,
    val lastActiveDate: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "qa_history")
data class QaHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val subject: String,
    val educationLevel: String,
    val style: String,
    val questionText: String,
    val normalizedQuestion: String,
    val imageLocalPath: String? = null,
    val responseJson: String,
    val fromCache: Boolean = false,
    val isBookmarked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "qa_cache",
    indices = [Index(value = ["cacheKey"], unique = true)]
)
data class QaCacheEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cacheKey: String,
    val subject: String,
    val educationLevel: String,
    val questionPreview: String,
    val responseJson: String,
    val hitCount: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "practice_attempts")
data class PracticeAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val subject: String,
    val question: String,
    val isCorrect: Boolean,
    val earnedXp: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetUserId: Long? = null, // null = gửi toàn hệ thống
    val title: String,
    val message: String,
    val category: String = "HỆ THỐNG",
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "feedbacks")
data class FeedbackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val userId: Long,
    val userEmail: String,
    val qaId: Long?,
    val questionSnippet: String,
    val reason: String,
    val status: String = "MỚI", // MỚI | ĐÃ XỬ LÝ
    val createdAt: Long = System.currentTimeMillis()
)