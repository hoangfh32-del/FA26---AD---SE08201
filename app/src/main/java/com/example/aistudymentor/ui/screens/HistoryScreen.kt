package com.example.aistudymentor.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aistudymentor.data.local.QaHistoryEntity
import com.example.aistudymentor.data.model.Subjects

@Composable
fun HistoryScreen(
    historyList: List<QaHistoryEntity>,
    isOffline: Boolean,
    onToggleBookmark: (QaHistoryEntity) -> Unit,
    onSendFeedback: (QaHistoryEntity, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("Tất cả") }
    var onlyBookmarked by remember { mutableStateOf(false) }

    val filteredList = remember(historyList, searchQuery, selectedSubject, onlyBookmarked) {
        historyList.filter { item ->
            val matchSearch = searchQuery.isBlank() ||
                    item.questionText.contains(searchQuery, ignoreCase = true) ||
                    item.responseJson.contains(searchQuery, ignoreCase = true)
            val matchSubject = selectedSubject == "Tất cả" || item.subject == selectedSubject
            val matchBookmark = !onlyBookmarked || item.isBookmarked
            matchSearch && matchSubject && matchBookmark
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Lịch sử & Kho lưu trữ (${filteredList.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (isOffline) {
                Text(
                    text = "Offline Ready",
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Tìm kiếm câu hỏi hoặc kiến thức đã học...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = onlyBookmarked,
                onClick = { onlyBookmarked = !onlyBookmarked },
                label = { Text("Đã lưu") },
                leadingIcon = { Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )

            (listOf("Tất cả") + Subjects.ALL).forEach { subj ->
                FilterChip(
                    selected = selectedSubject == subj,
                    onClick = { selectedSubject = subj },
                    label = { Text(subj) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredList.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Text("Không tìm thấy bài học nào phù hợp bộ lọc.")
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(filteredList, key = { it.id }) { item ->
                    QaBubbleCard(
                        item = item,
                        onToggleBookmark = { onToggleBookmark(item) },
                        onReportClick = { onSendFeedback(item, "Báo lỗi từ màn hình Lịch sử") }
                    )
                }
            }
        }
    }
}