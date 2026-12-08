package com.example.aistudymentor.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aistudymentor.data.local.NotificationEntity
import com.example.aistudymentor.data.local.UserEntity
import com.example.aistudymentor.data.model.EducationLevel
import com.example.aistudymentor.data.model.ExplanationStyle
import com.example.aistudymentor.data.model.Subjects

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    user: UserEntity,
    notifications: List<NotificationEntity>,
    minimizeDataCollection: Boolean,
    onSaveProfile: (String, String, String, Boolean, Boolean) -> Unit,
    onMarkNotificationRead: (Long) -> Unit,
    onMarkAllRead: () -> Unit,
    onClearHistory: () -> Unit,
    onSendGeneralFeedback: (String) -> Unit,
    onLogout: () -> Unit
) {
    var level by remember(user) { mutableStateOf(user.educationLevel) }
    var subject by remember(user) { mutableStateOf(user.favoriteSubject) }
    var style by remember(user) { mutableStateOf(user.explanationStyle) }
    var childSafe by remember(user) { mutableStateOf(user.childSafeMode) }
    var minimizeData by remember(minimizeDataCollection) { mutableStateOf(minimizeDataCollection) }
    var subjectExpanded by remember { mutableStateOf(false) }

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var feedbackText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Thông tin tài khoản
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(user.fullName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${user.email} • Vai trò: ${user.role}", style = MaterialTheme.typography.bodySmall)
                Spacer(modifier = Modifier.height(12.dp))

                Text("Trình độ học vấn:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EducationLevel.entries.forEach { item ->
                        FilterChip(
                            selected = level == item.label,
                            onClick = { level = item.label },
                            label = { Text(item.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                ExposedDropdownMenuBox(
                    expanded = subjectExpanded,
                    onExpandedChange = { subjectExpanded = !subjectExpanded }
                ) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Môn học mặc định") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = subjectExpanded,
                        onDismissRequest = { subjectExpanded = false }
                    ) {
                        Subjects.ALL.forEach { subj ->
                            DropdownMenuItem(
                                text = { Text(subj) },
                                onClick = {
                                    subject = subj
                                    subjectExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Phong cách giải thích:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExplanationStyle.entries.forEach { st ->
                        FilterChip(
                            selected = style == st.label,
                            onClick = { style = st.label },
                            label = { Text(st.label) }
                        )
                    }
                }
            }
        }

        // Quyền riêng tư & Bảo vệ trẻ em
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Quyền riêng tư & Bảo vệ trẻ em", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Chế độ an toàn học sinh nhỏ tuổi", fontWeight = FontWeight.SemiBold)
                        Text("Ép buộc AI dùng ngôn từ chuẩn mực sư phạm", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = childSafe, onCheckedChange = { childSafe = it })
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hạn chế lưu trữ dữ liệu đệm", fontWeight = FontWeight.SemiBold)
                        Text("Không lưu câu hỏi vào bộ nhớ đệm dùng chung", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = minimizeData, onCheckedChange = { minimizeData = it })
                }

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { onSaveProfile(level, subject, style, childSafe, minimizeData) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Lưu cấu hình hồ sơ")
                }

                OutlinedButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Xóa toàn bộ dữ liệu lịch sử học tập", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        // Thông báo hệ thống & học tập
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Notifications, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Thông báo (${notifications.count { !it.isRead }} chưa đọc)", fontWeight = FontWeight.Bold)
                    }
                    if (notifications.any { !it.isRead }) {
                        TextButton(onClick = onMarkAllRead) { Text("Đọc tất cả") }
                    }
                }

                if (notifications.isEmpty()) {
                    Text("Chưa có thông báo nào.", style = MaterialTheme.typography.bodySmall)
                } else {
                    notifications.take(5).forEach { notif ->
                        Surface(
                            onClick = { onMarkNotificationRead(notif.id) },
                            color = if (notif.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(notif.title, fontWeight = if (notif.isRead) FontWeight.Normal else FontWeight.Bold)
                                Text(notif.message, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        // Gửi góp ý cải thiện ứng dụng
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Gửi phản hồi tới đội ngũ phát triển", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = feedbackText,
                    onValueChange = { feedbackText = it },
                    placeholder = { Text("Đề xuất tính năng mới hoặc báo lỗi...") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        if (feedbackText.isNotBlank()) {
                            onSendGeneralFeedback(feedbackText)
                            feedbackText = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Gửi góp ý")
                }
            }
        }

        Button(
            onClick = onLogout,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Đăng xuất")
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Xác nhận xóa dữ liệu") },
            text = { Text("Toàn bộ lịch sử hỏi đáp lưu trữ ngoại tuyến của bạn sẽ bị xóa vĩnh viễn.") },
            confirmButton = {
                Button(onClick = {
                    onClearHistory()
                    showDeleteConfirm = false
                }) { Text("Xóa ngay") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Hủy") }
            }
        )
    }
}