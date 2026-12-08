package com.example.aistudymentor.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.aistudymentor.ui.screens.*
import com.example.aistudymentor.viewmodel.MainViewModel

sealed class ScreenRoute(val route: String, val label: String, val icon: ImageVector) {
    data object Chat : ScreenRoute("chat", "Hỏi AI", Icons.Default.Chat)
    data object History : ScreenRoute("history", "Lịch sử", Icons.Default.History)
    data object Practice : ScreenRoute("practice", "Luyện tập", Icons.Default.Quiz)
    data object Profile : ScreenRoute("profile", "Hồ sơ", Icons.Default.Person)
    data object Admin : ScreenRoute("admin", "Quản trị", Icons.Default.AdminPanelSettings)
}

@Composable
fun AppNavigation(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsState()

    if (state.isInitializing) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val currentUser = state.currentUser
    if (currentUser == null) {
        AuthScreen(
            errorMessage = state.errorMessage,
            onLogin = viewModel::login,
            onRegister = viewModel::register,
            onClearError = viewModel::clearMessages
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val tabs = buildList {
        add(ScreenRoute.Chat)
        add(ScreenRoute.History)
        add(ScreenRoute.Practice)
        add(ScreenRoute.Profile)
        if (currentUser.role == "ADMIN") {
            add(ScreenRoute.Admin)
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    val unreadCount = if (tab == ScreenRoute.Profile) {
                        state.notifications.count { !it.isRead }
                    } else 0

                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = {
                            navController.navigate(tab.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            BadgedBox(badge = {
                                if (unreadCount > 0) {
                                    Badge { Text(unreadCount.toString()) }
                                }
                            }) {
                                Icon(tab.icon, contentDescription = tab.label)
                            }
                        },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ScreenRoute.Chat.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(ScreenRoute.Chat.route) {
                ChatScreen(
                    user = currentUser,
                    historyList = state.historyList,
                    isLoading = state.isLoadingAi,
                    isOffline = state.isOffline,
                    todayUsageCount = state.todayUsageCount,
                    dailyLimit = state.dailyLimit,
                    errorMessage = state.errorMessage,
                    infoMessage = state.infoMessage,
                    onAskAi = viewModel::askAi,
                    onToggleBookmark = viewModel::toggleBookmark,
                    onSendFeedback = viewModel::submitFeedback,
                    onClearMessages = viewModel::clearMessages
                )
            }
            composable(ScreenRoute.History.route) {
                HistoryScreen(
                    historyList = state.historyList,
                    isOffline = state.isOffline,
                    onToggleBookmark = viewModel::toggleBookmark,
                    onSendFeedback = viewModel::submitFeedback
                )
            }
            composable(ScreenRoute.Practice.route) {
                PracticeScreen(
                    user = currentUser,
                    historyList = state.historyList,
                    attempts = state.practiceAttempts,
                    onSubmitAnswer = viewModel::submitPracticeAnswer
                )
            }
            composable(ScreenRoute.Profile.route) {
                ProfileScreen(
                    user = currentUser,
                    notifications = state.notifications,
                    minimizeDataCollection = state.minimizeDataCollection,
                    onSaveProfile = viewModel::updateProfile,
                    onMarkNotificationRead = viewModel::markNotificationRead,
                    onMarkAllRead = viewModel::markAllNotificationsRead,
                    onClearHistory = viewModel::clearMyHistory,
                    onSendGeneralFeedback = { reason -> viewModel.submitFeedback(null, reason) },
                    onLogout = viewModel::logout
                )
            }
            if (currentUser.role == "ADMIN") {
                composable(ScreenRoute.Admin.route) {
                    AdminScreen(
                        metrics = state.adminMetrics,
                        users = state.allUsers,
                        feedbacks = state.allFeedbacks,
                        dailyLimit = state.dailyLimit,
                        geminiModel = state.geminiModel,
                        apiKey = state.apiKey,
                        onUpdateConfig = viewModel::updateAdminConfig,
                        onToggleLockUser = viewModel::toggleUserLock,
                        onResolveFeedback = viewModel::resolveFeedback,
                        onSendBroadcast = viewModel::sendAdminBroadcast,
                        onExportCsv = viewModel::exportCsvReport
                    )
                }
            }
        }
    }
}