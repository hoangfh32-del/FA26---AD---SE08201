package com.example.aistudymentor.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import com.example.aistudymentor.data.local.*
import com.example.aistudymentor.data.model.AdminMetrics
import com.example.aistudymentor.data.model.PracticeItem
import com.example.aistudymentor.data.model.StructuredAiResponse
import com.example.aistudymentor.data.remote.GeminiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.util.Locale

class StudyRepository(private val context: Context) {

    private val db = AppDatabase.getInstance(context)
    private val userDao = db.userDao()
    private val qaDao = db.qaDao()
    private val practiceDao = db.practiceDao()
    private val notificationDao = db.notificationDao()
    private val feedbackDao = db.feedbackDao()

    val prefs = PrefsManager(context)
    private val geminiClient = GeminiClient(context)

    private val blockedKeywords = listOf(
        "hack", "ddos", "porn", "sex", "cá độ", "lô đề", "chế bom", "ma túy", "tự tử", "spam"
    )

    suspend fun seedInitialDataIfNeeded() {
        val adminEmail = "admin@studymentor.vn"
        if (userDao.getUserByEmail(adminEmail) == null) {
            userDao.insertUser(
                UserEntity(
                    fullName = "Quản Trị Viên Hệ Thống",
                    email = adminEmail,
                    passwordHash = hashPassword("Admin@123"),
                    role = "ADMIN",
                    educationLevel = "ĐẠI HỌC",
                    favoriteSubject = "Tin Học",
                    explanationStyle = "Chi tiết",
                    xp = 1250,
                    solvedCount = 42,
                    streakDays = 7,
                    lastActiveDate = LocalDate.now().toString()
                )
            )
            notificationDao.insertNotification(
                NotificationEntity(
                    targetUserId = null,
                    title = "Chào mừng đến với AI Study Mentor!",
                    message = "Hãy thiết lập trình độ học vấn và môn học yêu thích để AI giải bài sát chương trình nhất.",
                    category = "HỆ THỐNG"
                )
            )
        }
    }

    // --- AUTH & PROFILE ---
    fun validatePasswordStrength(password: String): String? {
        if (password.length < 8) return "Mật khẩu phải có ít nhất 8 ký tự."
        if (!password.any { it.isUpperCase() }) return "Mật khẩu cần ít nhất 1 chữ cái in hoa."
        if (!password.any { it.isDigit() }) return "Mật khẩu cần ít nhất 1 chữ số."
        return null
    }

    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        educationLevel: String,
        favoriteSubject: String,
        childSafeMode: Boolean
    ): Result<UserEntity> {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        if (fullName.isBlank()) return Result.failure(IllegalArgumentException("Vui lòng nhập họ tên."))
        if (!cleanEmail.contains("@")) return Result.failure(IllegalArgumentException("Email không hợp lệ."))
        validatePasswordStrength(password)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        if (userDao.getUserByEmail(cleanEmail) != null) {
            return Result.failure(IllegalArgumentException("Email này đã được đăng ký."))
        }

        val user = UserEntity(
            fullName = fullName.trim(),
            email = cleanEmail,
            passwordHash = hashPassword(password),
            role = "USER",
            educationLevel = educationLevel,
            favoriteSubject = favoriteSubject,
            explanationStyle = "Từng bước",
            childSafeMode = childSafeMode,
            lastActiveDate = LocalDate.now().toString()
        )
        val id = userDao.insertUser(user)
        val saved = user.copy(id = id)
        prefs.loggedInUserId = id
        return Result.success(saved)
    }

    suspend fun login(email: String, password: String): Result<UserEntity> {
        val cleanEmail = email.trim().lowercase(Locale.ROOT)
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("Tài khoản không tồn tại."))
        if (user.passwordHash != hashPassword(password)) {
            return Result.failure(IllegalArgumentException("Mật khẩu không chính xác."))
        }
        if (user.isLocked) {
            return Result.failure(IllegalStateException("Tài khoản của bạn đã bị quản trị viên khóa."))
        }

        val updated = updateStreakIfNeeded(user)
        prefs.loggedInUserId = updated.id
        return Result.success(updated)
    }

    fun logout() {
        prefs.clearSession()
    }

    suspend fun getCurrentUser(): UserEntity? {
        val id = prefs.loggedInUserId
        if (id <= 0) return null
        return userDao.getUserById(id)
    }

    fun observeUser(userId: Long): Flow<UserEntity?> = userDao.observeUserById(userId)

    suspend fun updateUserProfile(user: UserEntity) {
        userDao.updateUser(user)
    }

    // --- HỎI ĐÁP AI + CACHING + CHỐNG LẠM DỤNG ---
    suspend fun askQuestion(
        user: UserEntity,
        rawQuestion: String,
        subject: String,
        imageUri: Uri?
    ): Result<QaHistoryEntity> {
        if (user.isLocked) {
            return Result.failure(IllegalStateException("Tài khoản đang bị khóa, không thể gửi câu hỏi."))
        }

        val trimmed = rawQuestion.trim()
        if (trimmed.isBlank() && imageUri == null) {
            return Result.failure(IllegalArgumentException("Vui lòng nhập câu hỏi hoặc đính kèm ảnh bài tập."))
        }

        val effectiveQuestion = trimmed.ifBlank { "Hãy đọc đề bài trong ảnh đính kèm và hướng dẫn giải chi tiết." }

        // 1. Kiểm tra chống spam / từ khóa xấu
        val lower = effectiveQuestion.lowercase(Locale.ROOT)
        if (blockedKeywords.any { lower.contains(it) }) {
            return Result.failure(IllegalArgumentException("Nội dung vi phạm tiêu chuẩn cộng đồng học tập."))
        }
        if (effectiveQuestion.length > 2500) {
            return Result.failure(IllegalArgumentException("Câu hỏi quá dài (tối đa 2500 ký tự)."))
        }

        // 2. Lưu ảnh cục bộ để hỗ trợ xem lại offline
        val savedImagePath = imageUri?.let { copyUriToInternalStorage(it) }

        // 3. Kiểm tra Cache trong Room (chỉ dùng cache khi không đính kèm ảnh mới)
        val normalized = normalizeQuestion(effectiveQuestion)
        val cacheKey = "${user.educationLevel}|$subject|${user.explanationStyle}|$normalized"

        if (savedImagePath == null) {
            val cached = qaDao.getCacheByKey(cacheKey)
            if (cached != null) {
                qaDao.incrementCacheHit(cached.id)
                prefs.totalCacheHits += 1

                val historyItem = QaHistoryEntity(
                    userId = user.id,
                    subject = subject,
                    educationLevel = user.educationLevel,
                    style = user.explanationStyle,
                    questionText = effectiveQuestion,
                    normalizedQuestion = normalized,
                    imageLocalPath = null,
                    responseJson = cached.responseJson,
                    fromCache = true
                )
                val insertedId = qaDao.insertHistory(historyItem)
                rewardUserForStudy(user, xpGain = 10)
                return Result.success(historyItem.copy(id = insertedId))
            }
        }

        // 4. Kiểm tra kết nối mạng trước khi gọi API
        if (!isNetworkAvailable()) {
            return Result.failure(
                IllegalStateException("Đang ngoại tuyến (Offline) và câu hỏi chưa có trong bộ nhớ đệm. Bạn vẫn có thể xem lại lịch sử đã lưu.")
            )
        }

        // 5. Kiểm tra hạn mức ngày (daily_limit)
        val usedToday = prefs.getTodayUsageCount(user.id)
        if (usedToday >= prefs.dailyLimit && user.role != "ADMIN") {
            return Result.failure(
                IllegalStateException("Bạn đã đạt giới hạn ${prefs.dailyLimit} lượt hỏi AI trong hôm nay. Hãy luyện tập từ lịch sử hoặc quay lại vào ngày mai!")
            )
        }

        // 6. Gọi Gemini API
        val apiResult = geminiClient.askStudyMentor(
            apiKey = prefs.apiKey,
            model = prefs.geminiModel,
            question = effectiveQuestion,
            educationLevel = user.educationLevel,
            subject = subject,
            style = user.explanationStyle,
            childSafeMode = user.childSafeMode,
            imagePath = savedImagePath
        )

        return apiResult.fold(
            onSuccess = { structured ->
                prefs.incrementTodayUsageCount(user.id)
                prefs.totalApiCalls += 1

                val jsonStr = structured.toJsonString()

                // Lưu vào bộ nhớ đệm nếu là câu hỏi văn bản và không bật chế độ hạn chế lưu trữ
                if (savedImagePath == null && !prefs.minimizeDataCollection) {
                    qaDao.upsertCache(
                        QaCacheEntity(
                            cacheKey = cacheKey,
                            subject = subject,
                            educationLevel = user.educationLevel,
                            questionPreview = effectiveQuestion.take(120),
                            responseJson = jsonStr
                        )
                    )
                }

                val historyItem = QaHistoryEntity(
                    userId = user.id,
                    subject = subject,
                    educationLevel = user.educationLevel,
                    style = user.explanationStyle,
                    questionText = effectiveQuestion,
                    normalizedQuestion = normalized,
                    imageLocalPath = savedImagePath,
                    responseJson = jsonStr,
                    fromCache = false
                )
                val id = qaDao.insertHistory(historyItem)
                rewardUserForStudy(user, xpGain = 15)
                Result.success(historyItem.copy(id = id))
            },
            onFailure = { err ->
                Result.failure(err)
            }
        )
    }

    // --- LỊCH SỬ, OFFLINE, LUYỆN TẬP & GAMIFICATION ---
    fun observeHistory(userId: Long): Flow<List<QaHistoryEntity>> = qaDao.observeHistoryByUser(userId)

    suspend fun toggleBookmark(item: QaHistoryEntity) {
        qaDao.updateBookmark(item.id, !item.isBookmarked)
    }

    suspend fun clearUserHistory(userId: Long) {
        qaDao.deleteHistoryByUser(userId)
    }

    fun observePracticeAttempts(userId: Long): Flow<List<PracticeAttemptEntity>> =
        practiceDao.observeAttemptsByUser(userId)

    suspend fun recordPracticeResult(
        user: UserEntity,
        subject: String,
        item: PracticeItem,
        selectedIndex: Int
    ): Boolean {
        val isCorrect = selectedIndex == item.correctIndex
        val earnedXp = if (isCorrect) 25 else 5
        practiceDao.insertAttempt(
            PracticeAttemptEntity(
                userId = user.id,
                subject = subject,
                question = item.question,
                isCorrect = isCorrect,
                earnedXp = earnedXp
            )
        )
        val latest = userDao.getUserById(user.id) ?: user
        userDao.updateUser(
            latest.copy(
                xp = latest.xp + earnedXp,
                solvedCount = latest.solvedCount + if (isCorrect) 1 else 0
            )
        )
        return isCorrect
    }

    private suspend fun rewardUserForStudy(user: UserEntity, xpGain: Int) {
        val latest = userDao.getUserById(user.id) ?: user
        val withStreak = updateStreakIfNeeded(latest)
        userDao.updateUser(
            withStreak.copy(
                xp = withStreak.xp + xpGain,
                solvedCount = withStreak.solvedCount + 1
            )
        )
    }

    private suspend fun updateStreakIfNeeded(user: UserEntity): UserEntity {
        val today = LocalDate.now().toString()
        val yesterday = LocalDate.now().minusDays(1).toString()
        val newStreak = when (user.lastActiveDate) {
            today -> user.streakDays.coerceAtLeast(1)
            yesterday -> user.streakDays + 1
            else -> 1
        }
        val updated = user.copy(streakDays = newStreak, lastActiveDate = today)
        if (updated != user) userDao.updateUser(updated)
        return updated
    }

    // --- THÔNG BÁO & PHẢN HỒI ---
    fun observeNotifications(userId: Long): Flow<List<NotificationEntity>> =
        notificationDao.observeNotificationsForUser(userId)

    suspend fun markNotificationRead(id: Long) = notificationDao.markAsRead(id)

    suspend fun markAllNotificationsRead(userId: Long) = notificationDao.markAllAsRead(userId)

    suspend fun sendFeedback(user: UserEntity, qaItem: QaHistoryEntity?, reason: String) {
        feedbackDao.insertFeedback(
            FeedbackEntity(
                userId = user.id,
                userEmail = user.email,
                qaId = qaItem?.id,
                questionSnippet = qaItem?.questionText?.take(100) ?: "Phản hồi chung",
                reason = reason.trim()
            )
        )
    }

    // --- ADMIN ---
    fun observeAllUsers(): Flow<List<UserEntity>> = userDao.observeAllUsers()

    fun observeAllFeedbacks(): Flow<List<FeedbackEntity>> = feedbackDao.observeAllFeedbacks()

    suspend fun toggleLockUser(target: UserEntity) {
        if (target.role == "ADMIN") return
        userDao.updateUser(target.copy(isLocked = !target.isLocked))
    }

    suspend fun resolveFeedback(id: Long) {
        feedbackDao.updateFeedbackStatus(id, "ĐÃ XỬ LÝ")
    }

    suspend fun broadcastNotification(title: String, message: String) {
        notificationDao.insertNotification(
            NotificationEntity(
                targetUserId = null,
                title = title.trim(),
                message = message.trim(),
                category = "THÔNG BÁO ADMIN"
            )
        )
    }

    suspend fun getAdminMetrics(): AdminMetrics {
        val users = userDao.getAllUsersOnce()
        val allHistory = qaDao.getAllHistoryOnce()
        val feedbacks = feedbackDao.getAllFeedbacksOnce()
        val apiCalls = prefs.totalApiCalls
        val cacheHits = maxOf(prefs.totalCacheHits, qaDao.getTotalCacheHits())
        // Ước tính trung bình ~$0.00045 / lượt gọi Gemini Flash (input + output + ảnh)
        val estimatedCost = apiCalls * 0.00045

        return AdminMetrics(
            totalUsers = users.size,
            activeUsers = users.count { !it.isLocked },
            totalQuestions = allHistory.size,
            aiApiCalls = apiCalls,
            cacheHits = cacheHits,
            estimatedCostUsd = estimatedCost,
            pendingFeedbackCount = feedbacks.count { it.status == "MỚI" }
        )
    }

    suspend fun generateCsvReport(): String {
        val metrics = getAdminMetrics()
        val users = userDao.getAllUsersOnce()
        val sb = StringBuilder()
        sb.appendLine("BAO_CAO_HE_THONG_AI_STUDY_MENTOR")
        sb.appendLine("Tong_nguoi_dung,Dang_hoat_dong,Tong_cau_hoi,Luot_goi_AI,Trung_Cache,Chi_phi_uoc_tinh_USD,Phan_hoi_cho_xu_ly")
        sb.appendLine("${metrics.totalUsers},${metrics.activeUsers},${metrics.totalQuestions},${metrics.aiApiCalls},${metrics.cacheHits},${String.format(Locale.US, "%.4f", metrics.estimatedCostUsd)},${metrics.pendingFeedbackCount}")
        sb.appendLine()
        sb.appendLine("DANH_SACH_NGUOI_DUNG")
        sb.appendLine("ID,Ho_ten,Email,Vai_tro,Trinh_do,Mon_hoc,XP,So_cau_giai,Chuoi_ngay,Trang_thai")
        users.forEach { u ->
            sb.appendLine("${u.id},\"${u.fullName}\",${u.email},${u.role},${u.educationLevel},${u.favoriteSubject},${u.xp},${u.solvedCount},${u.streakDays},${if (u.isLocked) "KHOA" else "HOAT_DONG"}")
        }
        return sb.toString()
    }

    // --- TIỆN ÍCH ---
    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun normalizeQuestion(text: String): String {
        return text.lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}\\s+\\-*/=^()]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun hashPassword(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private suspend fun copyUriToInternalStorage(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "attachments").apply { mkdirs() }
            val destFile = File(dir, "img_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            destFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }
}