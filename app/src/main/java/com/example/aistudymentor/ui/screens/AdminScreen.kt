package com.example.aistudymentor.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aistudymentor.data.local.FeedbackEntity
import com.example.aistudymentor.data.local.UserEntity
import com.example.aistudymentor.data.model.AdminMetrics
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun AdminScreen(
    metrics: AdminMetrics,
    users: List<UserEntity>,
    feedbacks: List<FeedbackEntity>,
    dailyLimit: Int,
    geminiModel: String,
    apiKey: String,
    onUpdateConfig: (Int, String, String) -> Unit,
    onToggleLockUser: (UserEntity) -> Unit,
    onResolveFeedback: (Long) -> Unit,
    onSendBroadcast: (String, String) -> Unit,
    onExportCsv: suspend () -> String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var limitInput by remember(dailyLimit) { mutableStateOf(dailyLimit.toString()) }
    var modelInput by remember(geminiModel) { mutableStateOf(geminiModel) }
    var keyInput by remember(apiKey) { mutableStateOf(apiKey) }

    var notifTitle by remember { mutableStateOf("") }
    var notifBody by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Bảng điều khiển Quản trị", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                FilledTonalButton(onClick = {
                    scope.launch {
                        val csv = onExportCsv()
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "Bao_cao_AI_Study_Mentor.csv")
                            putExtra(Intent.EXTRA_TEXT, csv)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Xuất / Chia sẻ báo cáo CSV"))
                    }
                }) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Xuất CSV")
                }
            }
        }

        // Thống kê chi phí & Cache
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Tổng quan vận hành & Chi phí AI", fontWeight = FontWeight.Bold)
                    Text("• Người dùng: ${metrics.activeUsers}/${metrics.totalUsers} đang hoạt động")
                    Text("• Tổng câu hỏi xử lý: ${metrics.totalQuestions}")
                    Text("• Lượt gọi Gemini API: ${metrics.aiApiCalls} | Trúng Cache: ${metrics.cacheHits}")
                    Text(
                        text = "• Chi phí API ước tính: $${String.format(Locale.US, "%.4f", metrics.estimatedCostUsd)}",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("• Phản hồi chờ xử lý: ${metrics.pendingFeedbackCount}")
                }
            }
        }

        // Cấu hình Model, API Key & Daily Limit
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cấu hình AI & Hạn mức", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = limitInput,
                        onValueChange = { limitInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Giới hạn lượt hỏi/ngày (daily_limit)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        label = { Text("Model Gemini (vd: gemini-2.5-flash)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("Gemini API Key") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onUpdateConfig(limitInput.toIntOrNull() ?: 20, modelInput, keyInput)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Lưu cấu hình hệ thống")
                    }
                }
            }
        }

        // Gửi thông báo toàn hệ thống
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Phát thông báo học tập mới", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = notifTitle,
                        onValueChange = { notifTitle = it },
                        label = { Text("Tiêu đề thông báo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notifBody,
                        onValueChange = { notifBody = it },
                        label = { Text("Nội dung thông báo") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSendBroadcast(notifTitle, notifBody)
                            notifTitle = ""
                            notifBody = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Gửi thông báo tới tất cả học viên")
                    }
                }
            }
        }

        // Quản lý tài khoản người dùng
        item {
            Text("Quản lý tài khoản (${users.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(users, key = { "u_${it.id}" }) { u ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${u.fullName} (${u.role})", fontWeight = FontWeight.SemiBold)
                        Text("${u.email} • ${u.educationLevel} • ${u.xp} XP", style = MaterialTheme.typography.bodySmall)
                    }
                    if (u.role != "ADMIN") {
                        OutlinedButton(onClick = { onToggleLockUser(u) }) {
                            Text(
                                text = if (u.isLocked) "Mở khóa" else "Khóa",
                                color = if (u.isLocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        // Danh sách phản hồi / báo lỗi từ người học
        item {
            Text("Phản hồi & Báo lỗi (${feedbacks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(feedbacks, key = { "fb_${it.id}" }) { fb ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(fb.userEmail, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = fb.status,
                            color = if (fb.status == "MỚI") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text("Câu hỏi: ${fb.questionSnippet}", style = MaterialTheme.typography.bodySmall)
                    Text("Nội dung: ${fb.reason}", style = MaterialTheme.typography.bodyMedium)
                    if (fb.status == "MỚI") {
                        Spacer(modifier = Modifier.height(6.dp))
                        TextButton(onClick = { onResolveFeedback(fb.id) }) {
                            Text("Đánh dấu đã xử lý")
                        }
                    }
                }
            }
        }
    }
}