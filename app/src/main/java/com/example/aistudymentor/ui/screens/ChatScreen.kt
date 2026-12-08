package com.example.aistudymentor.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.aistudymentor.data.local.QaHistoryEntity
import com.example.aistudymentor.data.local.UserEntity
import com.example.aistudymentor.data.model.StructuredAiResponse
import com.example.aistudymentor.data.model.Subjects
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    user: UserEntity,
    historyList: List<QaHistoryEntity>,
    isLoading: Boolean,
    isOffline: Boolean,
    todayUsageCount: Int,
    dailyLimit: Int,
    errorMessage: String?,
    infoMessage: String?,
    onAskAi: (String, String, Uri?) -> Unit,
    onToggleBookmark: (QaHistoryEntity) -> Unit,
    onSendFeedback: (QaHistoryEntity, String) -> Unit,
    onClearMessages: () -> Unit
) {
    val context = LocalContext.current
    var questionInput by remember { mutableStateOf("") }
    var selectedSubject by remember(user.favoriteSubject) { mutableStateOf(user.favoriteSubject) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }
    var attachedImageUri by remember { mutableStateOf<Uri?>(null) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    var feedbackTarget by remember { mutableStateOf<QaHistoryEntity?>(null) }
    var feedbackReason by remember { mutableStateOf("") }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) attachedImageUri = uri
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempCameraUri != null) {
            attachedImageUri = tempCameraUri
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Thanh thông tin trạng thái học tập & hạn mức
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${user.educationLevel} • Phong cách: ${user.explanationStyle}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isOffline) "Chế độ Ngoại tuyến (Chỉ dùng Cache/Lịch sử)"
                        else "Lượt hỏi hôm nay: $todayUsageCount / $dailyLimit",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOffline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Box {
                    AssistChip(
                        onClick = { subjectMenuExpanded = true },
                        label = { Text(selectedSubject) },
                        leadingIcon = { Icon(Icons.Default.Book, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    DropdownMenu(
                        expanded = subjectMenuExpanded,
                        onDismissRequest = { subjectMenuExpanded = false }
                    ) {
                        Subjects.ALL.forEach { subj ->
                            DropdownMenuItem(
                                text = { Text(subj) },
                                onClick = {
                                    selectedSubject = subj
                                    subjectMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Thông báo lỗi / trạng thái
        if (!errorMessage.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearMessages, modifier = Modifier.size(20.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Đóng")
                    }
                }
            }
        }

        if (!infoMessage.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = infoMessage,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearMessages, modifier = Modifier.size(20.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Đóng")
                    }
                }
            }
        }

        // Danh sách hội thoại (mới nhất ở trên hoặc cuộn mượt)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            reverseLayout = true,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            if (isLoading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("AI Study Mentor đang phân tích bài tập...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (historyList.isEmpty() && !isLoading) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Sẵn sàng hỗ trợ tự học!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Nhập câu hỏi lý thuyết, bài tập hoặc bấm biểu tượng Máy ảnh / Thư viện để gửi ảnh đề bài. AI sẽ giải từng bước, chỉ ra kiến thức trọng tâm và lỗi sai cần tránh.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            items(historyList, key = { it.id }) { item ->
                QaBubbleCard(
                    item = item,
                    onToggleBookmark = { onToggleBookmark(item) },
                    onReportClick = {
                        feedbackTarget = item
                        feedbackReason = ""
                    }
                )
            }
        }

        // Thanh xem trước ảnh đính kèm
        if (attachedImageUri != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Đã đính kèm 1 ảnh bài tập",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { attachedImageUri = null }) {
                    Text("Gỡ ảnh")
                }
            }
        }

        // Khu vực nhập câu hỏi
        Surface(tonalElevation = 3.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    val imgDir = File(context.cacheDir, "images").apply { mkdirs() }
                    val file = File(imgDir, "cam_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    tempCameraUri = uri
                    cameraLauncher.launch(uri)
                }) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Chụp ảnh bài tập")
                }

                IconButton(onClick = { galleryLauncher.launch("image/*") }) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = "Chọn ảnh từ thư viện")
                }

                OutlinedTextField(
                    value = questionInput,
                    onValueChange = { questionInput = it },
                    placeholder = { Text("Nhập câu hỏi môn $selectedSubject...") },
                    maxLines = 4,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(6.dp))
                FilledIconButton(
                    enabled = !isLoading,
                    onClick = {
                        val q = questionInput
                        val img = attachedImageUri
                        questionInput = ""
                        attachedImageUri = null
                        onAskAi(q, selectedSubject, img)
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Gửi")
                }
            }
        }
    }

    // Dialog báo lỗi / gửi phản hồi câu trả lời AI
    if (feedbackTarget != null) {
        AlertDialog(
            onDismissRequest = { feedbackTarget = null },
            title = { Text("Báo lỗi / Phản hồi câu trả lời AI") },
            text = {
                Column {
                    Text("Mô tả vấn đề bạn gặp phải (sai công thức, giải chưa rõ, lỗi hiển thị...):")
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = feedbackReason,
                        onValueChange = { feedbackReason = it },
                        placeholder = { Text("Ví dụ: Bước 2 tính sai đạo hàm...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    feedbackTarget?.let { onSendFeedback(it, feedbackReason) }
                    feedbackTarget = null
                }) {
                    Text("Gửi phản hồi")
                }
            },
            dismissButton = {
                TextButton(onClick = { feedbackTarget = null }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
fun QaBubbleCard(
    item: QaHistoryEntity,
    onToggleBookmark: () -> Unit,
    onReportClick: () -> Unit
) {
    val structured = remember(item.responseJson) { StructuredAiResponse.fromJsonSafe(item.responseJson) }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Bong bóng câu hỏi của người học
        Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp),
            modifier = Modifier
                .align(Alignment.End)
                .fillMaxWidth(0.88f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "[${item.subject}] ${item.questionText}",
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (!item.imageLocalPath.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "📎 Có đính kèm hình ảnh bài tập",
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Thẻ phản hồi có cấu trúc từ AI hoặc Cache
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                text = if (item.fromCache) "⚡ Nguồn: Bộ nhớ đệm (Cache)" else "✨ Nguồn: Gemini AI",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                    Row {
                        IconButton(onClick = onToggleBookmark, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = if (item.isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Lưu trữ",
                                tint = if (item.isBookmarked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onReportClick, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.Flag,
                                contentDescription = "Báo lỗi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text("Tóm tắt hướng giải", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(structured.summary, style = MaterialTheme.typography.bodyMedium)

                Spacer(modifier = Modifier.height(10.dp))
                Text("Các bước thực hiện", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                structured.stepByStep.forEachIndexed { idx, step ->
                    Text("${idx + 1}. $step", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Kiến thức trọng tâm", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                structured.keyConcepts.forEach { concept ->
                    Text("• $concept", style = MaterialTheme.typography.bodySmall)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Lỗi sai thường gặp", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                structured.commonMistakes.forEach { mistake ->
                    Text("⚠ $mistake", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}