package com.example.aistudymentor.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aistudymentor.data.local.*
import com.example.aistudymentor.data.model.AdminMetrics
import com.example.aistudymentor.data.model.PracticeItem
import com.example.aistudymentor.data.repository.StudyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class AppUiState(
    val isInitializing: Boolean = true,
    val currentUser: UserEntity? = null,
    val isLoadingAi: Boolean = false,
    val isOffline: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val historyList: List<QaHistoryEntity> = emptyList(),
    val practiceAttempts: List<PracticeAttemptEntity> = emptyList(),
    val notifications: List<NotificationEntity> = emptyList(),
    val allUsers: List<UserEntity> = emptyList(),
    val allFeedbacks: List<FeedbackEntity> = emptyList(),
    val adminMetrics: AdminMetrics = AdminMetrics(0, 0, 0, 0, 0, 0.0, 0),
    val dailyLimit: Int = 20,
    val todayUsageCount: Int = 0,
    val geminiModel: String = "gemini-3.5-flash-lite",
    val apiKey: String = "",
    val minimizeDataCollection: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = StudyRepository(application)

    private val _uiState = MutableStateFlow(AppUiState())
    val uiState: StateFlow<AppUiState> = _uiState.asStateFlow()

    private var userDataJob: Job? = null
    private var adminDataJob: Job? = null

    init {
        viewModelScope.launch {
            repo.seedInitialDataIfNeeded()
            refreshNetworkStatus()
            val savedUser = repo.getCurrentUser()
            if (savedUser != null && !savedUser.isLocked) {
                bindUserSession(savedUser)
            } else {
                repo.logout()
            }
            _uiState.update {
                it.copy(
                    isInitializing = false,
                    dailyLimit = repo.prefs.dailyLimit,
                    geminiModel = repo.prefs.geminiModel,
                    apiKey = repo.prefs.apiKey,
                    minimizeDataCollection = repo.prefs.minimizeDataCollection
                )
            }
        }
    }

    fun refreshNetworkStatus() {
        _uiState.update { it.copy(isOffline = !repo.isNetworkAvailable()) }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            clearMessages()
            repo.login(email, password).fold(
                onSuccess = { user -> bindUserSession(user) },
                onFailure = { e -> _uiState.update { it.copy(errorMessage = e.message) } }
            )
        }
    }

    fun register(
        fullName: String,
        email: String,
        password: String,
        educationLevel: String,
        favoriteSubject: String,
        childSafeMode: Boolean
    ) {
        viewModelScope.launch {
            clearMessages()
            repo.register(fullName, email, password, educationLevel, favoriteSubject, childSafeMode).fold(
                onSuccess = { user ->
                    bindUserSession(user)
                    _uiState.update { it.copy(infoMessage = "Đăng ký thành công! Chào mừng ${user.fullName}.") }
                },
                onFailure = { e -> _uiState.update { it.copy(errorMessage = e.message) } }
            )
        }
    }

    fun logout() {
        userDataJob?.cancel()
        adminDataJob?.cancel()
        repo.logout()
        _uiState.update {
            it.copy(
                currentUser = null,
                historyList = emptyList(),
                practiceAttempts = emptyList(),
                notifications = emptyList(),
                errorMessage = null,
                infoMessage = null
            )
        }
    }

    private fun bindUserSession(user: UserEntity) {
        _uiState.update {
            it.copy(
                currentUser = user,
                todayUsageCount = repo.prefs.getTodayUsageCount(user.id),
                dailyLimit = repo.prefs.dailyLimit
            )
        }

        userDataJob?.cancel()
        userDataJob = viewModelScope.launch {
            launch {
                repo.observeUser(user.id).collect { freshUser ->
                    if (freshUser != null) {
                        if (freshUser.isLocked) {
                            logout()
                            _uiState.update { it.copy(errorMessage = "Tài khoản đã bị khóa.") }
                        } else {
                            _uiState.update {
                                it.copy(
                                    currentUser = freshUser,
                                    todayUsageCount = repo.prefs.getTodayUsageCount(freshUser.id)
                                )
                            }
                        }
                    }
                }
            }
            launch {
                repo.observeHistory(user.id).collect { list ->
                    _uiState.update { it.copy(historyList = list) }
                }
            }
            launch {
                repo.observePracticeAttempts(user.id).collect { attempts ->
                    _uiState.update { it.copy(practiceAttempts = attempts) }
                }
            }
            launch {
                repo.observeNotifications(user.id).collect { notifs ->
                    _uiState.update { it.copy(notifications = notifs) }
                }
            }
        }

        if (user.role == "ADMIN") {
            bindAdminData()
        }
    }

    private fun bindAdminData() {
        adminDataJob?.cancel()
        adminDataJob = viewModelScope.launch {
            refreshAdminMetrics()
            launch {
                repo.observeAllUsers().collect { users ->
                    _uiState.update { it.copy(allUsers = users) }
                    refreshAdminMetrics()
                }
            }
            launch {
                repo.observeAllFeedbacks().collect { fbs ->
                    _uiState.update { it.copy(allFeedbacks = fbs) }
                    refreshAdminMetrics()
                }
            }
        }
    }

    fun askAi(question: String, subject: String, imageUri: Uri?) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            refreshNetworkStatus()
            _uiState.update { it.copy(isLoadingAi = true, errorMessage = null, infoMessage = null) }
            val result = repo.askQuestion(user, question, subject, imageUri)
            result.fold(
                onSuccess = { item ->
                    _uiState.update {
                        it.copy(
                            isLoadingAi = false,
                            todayUsageCount = repo.prefs.getTodayUsageCount(user.id),
                            infoMessage = if (item.fromCache) {
                                "Đã trả lời tức thì từ Bộ nhớ đệm (0 tốn lượt API, +10 XP)"
                            } else {
                                "AI đã giải xong (+15 XP)"
                            }
                        )
                    }
                    if (user.role == "ADMIN") refreshAdminMetrics()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingAi = false,
                            errorMessage = err.message ?: "Đã xảy ra lỗi khi xử lý câu hỏi."
                        )
                    }
                }
            )
        }
    }

    fun updateProfile(
        educationLevel: String,
        favoriteSubject: String,
        explanationStyle: String,
        childSafeMode: Boolean,
        minimizeData: Boolean
    ) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            repo.prefs.minimizeDataCollection = minimizeData
            val updated = user.copy(
                educationLevel = educationLevel,
                favoriteSubject = favoriteSubject,
                explanationStyle = explanationStyle,
                childSafeMode = childSafeMode
            )
            repo.updateUserProfile(updated)
            _uiState.update {
                it.copy(
                    minimizeDataCollection = minimizeData,
                    infoMessage = "Đã lưu hồ sơ học tập & cài đặt quyền riêng tư."
                )
            }
        }
    }

    fun toggleBookmark(item: QaHistoryEntity) {
        viewModelScope.launch { repo.toggleBookmark(item) }
    }

    fun clearMyHistory() {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            repo.clearUserHistory(user.id)
            _uiState.update { it.copy(infoMessage = "Đã xóa toàn bộ lịch sử hỏi đáp cá nhân.") }
        }
    }

    fun submitPracticeAnswer(
        subject: String,
        item: PracticeItem,
        selectedIndex: Int,
        onResult: (Boolean) -> Unit
    ) {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val isCorrect = repo.recordPracticeResult(user, subject, item, selectedIndex)
            onResult(isCorrect)
        }
    }

    fun submitFeedback(qaItem: QaHistoryEntity?, reason: String) {
        val user = _uiState.value.currentUser ?: return
        if (reason.isBlank()) return
        viewModelScope.launch {
            repo.sendFeedback(user, qaItem, reason)
            _uiState.update { it.copy(infoMessage = "Cảm ơn bạn! Phản hồi đã được gửi tới Quản trị viên.") }
        }
    }

    fun markNotificationRead(id: Long) {
        viewModelScope.launch { repo.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        val user = _uiState.value.currentUser ?: return
        viewModelScope.launch { repo.markAllNotificationsRead(user.id) }
    }

    // --- ADMIN ACTIONS ---
    fun refreshAdminMetrics() {
        viewModelScope.launch {
            val metrics = repo.getAdminMetrics()
            _uiState.update { it.copy(adminMetrics = metrics) }
        }
    }

    fun updateAdminConfig(newDailyLimit: Int, newModel: String, newApiKey: String) {
        repo.prefs.dailyLimit = newDailyLimit
        if (newModel.isNotBlank()) repo.prefs.geminiModel = newModel
        if (newApiKey.isNotBlank()) repo.prefs.apiKey = newApiKey
        _uiState.update {
            it.copy(
                dailyLimit = repo.prefs.dailyLimit,
                geminiModel = repo.prefs.geminiModel,
                apiKey = repo.prefs.apiKey,
                infoMessage = "Đã cập nhật cấu hình hệ thống!"
            )
        }
    }

    fun toggleUserLock(target: UserEntity) {
        viewModelScope.launch { repo.toggleLockUser(target) }
    }

    fun resolveFeedback(id: Long) {
        viewModelScope.launch { repo.resolveFeedback(id) }
    }

    fun sendAdminBroadcast(title: String, message: String) {
        if (title.isBlank() || message.isBlank()) return
        viewModelScope.launch {
            repo.broadcastNotification(title, message)
            _uiState.update { it.copy(infoMessage = "Đã gửi thông báo tới toàn bộ người dùng.") }
        }
    }

    suspend fun exportCsvReport(): String = repo.generateCsvReport()
}