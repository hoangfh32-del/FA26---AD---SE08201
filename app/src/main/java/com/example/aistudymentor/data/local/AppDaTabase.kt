package com.example.aistudymentor.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class,
        QaHistoryEntity::class,
        QaCacheEntity::class,
        PracticeAttemptEntity::class,
        NotificationEntity::class,
        FeedbackEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun qaDao(): QaDao
    abstract fun practiceDao(): PracticeDao
    abstract fun notificationDao(): NotificationDao
    abstract fun feedbackDao(): FeedbackDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ai_study_mentor.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}