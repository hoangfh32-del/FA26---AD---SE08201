package com.example.aistudymentor.data.model

import org.json.JSONArray
import org.json.JSONObject

enum class UserRole(val code: String, val label: String) {
    USER("USER", "Học sinh / Sinh viên"),
    ADMIN("ADMIN", "Quản trị viên");

    companion object {
        fun fromCode(code: String): UserRole = entries.find { it.code == code } ?: USER
    }
}

enum class EducationLevel(val label: String) {
    THCS("THCS"),
    THPT("THPT"),
    DAI_HOC("ĐẠI HỌC");

    companion object {
        fun fromLabel(label: String): EducationLevel = entries.find { it.label == label } ?: THPT
    }
}

enum class ExplanationStyle(val label: String) {
    NGAN_GON("Ngắn gọn"),
    CHI_TIET("Chi tiết"),
    TUNG_BUOC("Từng bước");

    companion object {
        fun fromLabel(label: String): ExplanationStyle = entries.find { it.label == label } ?: TUNG_BUOC
    }
}

object Subjects {
    val ALL = listOf("Toán", "Vật Lý", "Hóa Học", "Ngữ Văn", "Tiếng Anh", "Tin Học", "Sinh Học", "Lịch Sử")
}

data class StructuredAiResponse(
    val summary: String,
    val stepByStep: List<String>,
    val keyConcepts: List<String>,
    val commonMistakes: List<String>,
    val practiceQuestion: PracticeItem
) {
    fun toJsonString(): String {
        return JSONObject().apply {
            put("summary", summary)
            put("stepByStep", JSONArray(stepByStep))
            put("keyConcepts", JSONArray(keyConcepts))
            put("commonMistakes", JSONArray(commonMistakes))
            put("practiceQuestion", JSONObject().apply {
                put("question", practiceQuestion.question)
                put("options", JSONArray(practiceQuestion.options))
                put("correctIndex", practiceQuestion.correctIndex)
                put("explanation", practiceQuestion.explanation)
            })
        }.toString()
    }

    companion object {
        fun fromJsonSafe(rawJson: String): StructuredAiResponse {
            return try {
                val clean = rawJson.trim()
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
                val obj = JSONObject(clean)
                val summary = obj.optString("summary").ifBlank {
                    "Đã phân tích nội dung bài học theo yêu cầu của bạn."
                }
                val steps = obj.optJSONArray("stepByStep").toStringList()
                    .ifEmpty { listOf("Đọc kỹ dữ kiện đề bài và xác định yêu cầu trọng tâm.", "Áp dụng công thức hoặc định lý tương ứng để giải quyết.") }
                val concepts = obj.optJSONArray("keyConcepts").toStringList()
                    .ifEmpty { listOf("Kiến thức nền tảng liên quan trực tiếp đến chủ đề.") }
                val mistakes = obj.optJSONArray("commonMistakes").toStringList()
                    .ifEmpty { listOf("Nhầm lẫn đơn vị tính hoặc điều kiện xác định của bài toán.") }

                val pqObj = obj.optJSONObject("practiceQuestion")
                val qText = pqObj?.optString("question").orEmpty().ifBlank {
                    "Câu hỏi củng cố: Bước quan trọng nhất khi giải dạng bài trên là gì?"
                }
                val opts = pqObj?.optJSONArray("options").toStringList().let {
                    if (it.size >= 4) it.take(4) else listOf(
                        "Xác định đúng giả thiết và điều kiện bài toán",
                        "Bỏ qua bước kiểm tra điều kiện",
                        "Áp dụng ngẫu nhiên công thức",
                        "Chỉ đoán kết quả cuối cùng"
                    )
                }
                val correctIdx = (pqObj?.optInt("correctIndex", 0) ?: 0).coerceIn(0, 3)
                val exp = pqObj?.optString("explanation").orEmpty().ifBlank {
                    "Việc xác định đúng giả thiết và điều kiện giúp tránh sai sót trong toàn bộ quá trình giải."
                }

                StructuredAiResponse(
                    summary = summary,
                    stepByStep = steps,
                    keyConcepts = concepts,
                    commonMistakes = mistakes,
                    practiceQuestion = PracticeItem(qText, opts, correctIdx, exp)
                )
            } catch (_: Exception) {
                // Fallback an toàn tuyệt đối khi AI trả về văn bản tự do thay vì JSON chuẩn
                StructuredAiResponse(
                    summary = rawJson.take(600).ifBlank { "Không thể phân tích định dạng phản hồi, hiển thị nội dung gốc." },
                    stepByStep = listOf(rawJson.ifBlank { "Vui lòng thử diễn đạt lại câu hỏi rõ ràng hơn." }),
                    keyConcepts = listOf("Tự học chủ động", "Phân tích đề bài"),
                    commonMistakes = listOf("Thiếu dữ kiện đầu vào rõ ràng"),
                    practiceQuestion = PracticeItem(
                        question = "Sau khi xem lời giải trên, bước tiếp theo nên làm là gì?",
                        options = listOf(
                            "Tự làm lại bài tập tương tự không nhìn lời giải",
                            "Chép lại mà không kiểm tra bước trung gian",
                            "Bỏ qua phần điều kiện bài toán",
                            "Không cần ôn lại kiến thức nền"
                        ),
                        correctIndex = 0,
                        explanation = "Tự giải lại giúp ghi nhớ sâu phương pháp và phát hiện lỗ hổng kiến thức."
                    )
                )
            }
        }

        private fun JSONArray?.toStringList(): List<String> {
            if (this == null) return emptyList()
            val list = mutableListOf<String>()
            for (i in 0 until length()) {
                val item = optString(i).trim()
                if (item.isNotEmpty()) list.add(item)
            }
            return list
        }
    }
}

data class PracticeItem(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class AdminMetrics(
    val totalUsers: Int,
    val activeUsers: Int,
    val totalQuestions: Int,
    val aiApiCalls: Int,
    val cacheHits: Int,
    val estimatedCostUsd: Double,
    val pendingFeedbackCount: Int
)