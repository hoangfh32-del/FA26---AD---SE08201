package com.example.aistudymentor.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aistudymentor.data.local.PracticeAttemptEntity
import com.example.aistudymentor.data.local.QaHistoryEntity
import com.example.aistudymentor.data.local.UserEntity
import com.example.aistudymentor.data.model.PracticeItem
import com.example.aistudymentor.data.model.StructuredAiResponse

@Composable
fun PracticeScreen(
    user: UserEntity,
    historyList: List<QaHistoryEntity>,
    attempts: List<PracticeAttemptEntity>,
    onSubmitAnswer: (String, PracticeItem, Int, (Boolean) -> Unit) -> Unit
) {
    val practiceDeck = remember(historyList) {
        historyList.map { h ->
            h.subject to StructuredAiResponse.fromJsonSafe(h.responseJson).practiceQuestion
        }
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedOption by remember { mutableIntStateOf(-1) }
    var answeredResult by remember { mutableStateOf<Boolean?>(null) }

    val level = (user.xp / 100) + 1
    val xpInLevel = user.xp % 100

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Thẻ Gamification & Tiến độ học tập
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Level $level (${user.xp} XP)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text("${user.streakDays} ngày liên tiếp", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { xpInLevel / 100f },
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Đã giải: ${user.solvedCount} bài • Luyện tập: ${attempts.count { it.isCorrect }}/${attempts.size} câu đúng",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Khu vực làm bài trắc nghiệm củng cố từ các câu đã hỏi
        item {
            Text("Luyện tập củng cố kiến thức", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        if (practiceDeck.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Bạn chưa có câu hỏi nào trong lịch sử. Hãy đặt câu hỏi ở tab Hỏi AI để hệ thống tự động sinh bộ đề luyện tập tương ứng!",
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            val safeIdx = currentIndex % practiceDeck.size
            val (subject, practiceItem) = practiceDeck[safeIdx]

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Câu ${safeIdx + 1}/${practiceDeck.size} • Môn $subject",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = practiceItem.question,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        practiceItem.options.forEachIndexed { optIdx, optionText ->
                            OutlinedCard(
                                onClick = {
                                    if (answeredResult == null) selectedOption = optIdx
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                colors = CardDefaults.outlinedCardColors(
                                    containerColor = when {
                                        answeredResult != null && optIdx == practiceItem.correctIndex ->
                                            MaterialTheme.colorScheme.secondaryContainer
                                        selectedOption == optIdx ->
                                            MaterialTheme.colorScheme.primaryContainer
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedOption == optIdx,
                                        onClick = { if (answeredResult == null) selectedOption = optIdx }
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(optionText, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (answeredResult == null) {
                            Button(
                                enabled = selectedOption in 0..3,
                                onClick = {
                                    onSubmitAnswer(subject, practiceItem, selectedOption) { correct ->
                                        answeredResult = correct
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Kiểm tra đáp án")
                            }
                        } else {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (answeredResult == true)
                                        MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.errorContainer
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (answeredResult == true) "Chính xác! +25 XP" else "Chưa chính xác! +5 XP nỗ lực",
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(practiceItem.explanation, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    currentIndex = (currentIndex + 1) % practiceDeck.size
                                    selectedOption = -1
                                    answeredResult = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Câu luyện tập tiếp theo")
                            }
                        }
                    }
                }
            }
        }

        if (attempts.isNotEmpty()) {
            item {
                Text("Lịch sử làm bài gần đây", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            itemsIndexed(attempts.take(10)) { _, att ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (att.isCorrect) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "[${att.subject}] ${att.question}",
                        maxLines = 1,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text("+${att.earnedXp} XP", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}