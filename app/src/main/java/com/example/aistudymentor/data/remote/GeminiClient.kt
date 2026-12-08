package com.example.aistudymentor.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.aistudymentor.data.model.StructuredAiResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit

class GeminiClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun askStudyMentor(
        apiKey: String,
        model: String,
        question: String,
        educationLevel: String,
        subject: String,
        style: String,
        childSafeMode: Boolean,
        imagePath: String?
    ): Result<StructuredAiResponse> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_GEMINI_API_KEY") {
            return@withContext Result.failure(
                IllegalStateException("Chưa cấu hình Gemini API Key. Hãy nhập API Key trong tab Quản trị hoặc build.gradle.kts.")
            )
        }

        try {
            val safetyDirective = if (childSafeMode) {
                "BẮT BUỘC CHẾ ĐỘ AN TOÀN TRẺ EM: Ngôn ngữ thân thiện, chuẩn mực sư phạm, tuyệt đối không chứa nội dung nhạy cảm, bạo lực hay người lớn."
            } else {
                "Giữ giọng văn sư phạm, khuyến khích tư duy tự học."
            }

            val systemPrompt = """
                Bạn là AI Study Mentor - gia sư tự học thông minh cho học sinh/sinh viên Việt Nam.
                Thông tin người học:
                - Trình độ học vấn: $educationLevel
                - Môn học: $subject
                - Phong cách giải thích mong muốn: $style
                - $safetyDirective

                Nhiệm vụ: Giải thích câu hỏi/bài tập (bao gồm cả hình ảnh đính kèm nếu có) bằng tiếng Việt rõ ràng, chính xác, phù hợp đúng cấp độ $educationLevel và phong cách $style.
                Chỉ trả về JSON hợp lệ theo schema được cấu hình, không thêm markdown thừa.
            """.trimIndent()

            val partsArray = JSONArray().apply {
                put(JSONObject().apply {
                    put("text", "$systemPrompt\n\nCâu hỏi của người học: $question")
                })

                if (!imagePath.isNullOrBlank()) {
                    val base64Image = encodeImageToBase64(imagePath)
                    if (base64Image != null) {
                        put(JSONObject().apply {
                            put("inline_data", JSONObject().apply {
                                put("mime_type", "image/jpeg")
                                put("data", base64Image)
                            })
                        })
                    }
                }
            }

            val responseSchema = JSONObject().apply {
                put("type", "OBJECT")
                put("properties", JSONObject().apply {
                    put("summary", JSONObject().apply {
                        put("type", "STRING")
                        put("description", "Tóm tắt ngắn gọn hướng giải và đáp án chính")
                    })
                    put("stepByStep", JSONObject().apply {
                        put("type", "ARRAY")
                        put("items", JSONObject().apply { put("type", "STRING") })
                        put("description", "Các bước giải chi tiết theo thứ tự")
                    })
                    put("keyConcepts", JSONObject().apply {
                        put("type", "ARRAY")
                        put("items", JSONObject().apply { put("type", "STRING") })
                        put("description", "Các công thức, định lý hoặc khái niệm trọng tâm")
                    })
                    put("commonMistakes", JSONObject().apply {
                        put("type", "ARRAY")
                        put("items", JSONObject().apply { put("type", "STRING") })
                        put("description", "Những lỗi sai học sinh thường mắc phải")
                    })
                    put("practiceQuestion", JSONObject().apply {
                        put("type", "OBJECT")
                        put("properties", JSONObject().apply {
                            put("question", JSONObject().apply { put("type", "STRING") })
                            put("options", JSONObject().apply {
                                put("type", "ARRAY")
                                put("items", JSONObject().apply { put("type", "STRING") })
                            })
                            put("correctIndex", JSONObject().apply { put("type", "INTEGER") })
                            put("explanation", JSONObject().apply { put("type", "STRING") })
                        })
                        put("required", JSONArray(listOf("question", "options", "correctIndex", "explanation")))
                    })
                })
                put(
                    "required",
                    JSONArray(listOf("summary", "stepByStep", "keyConcepts", "commonMistakes", "practiceQuestion"))
                )
            }

            val payload = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("role", "user")
                        put("parts", partsArray)
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.35)
                    put("responseMimeType", "application/json")
                    put("responseSchema", responseSchema)
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = try {
                        JSONObject(bodyString).optJSONObject("error")?.optString("message")
                    } catch (_: Exception) {
                        null
                    } ?: "Lỗi kết nối Gemini API (HTTP ${response.code})"
                    return@withContext Result.failure(RuntimeException(errMsg))
                }

                val root = JSONObject(bodyString)
                val rawText = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()

                if (rawText.isBlank()) {
                    return@withContext Result.failure(RuntimeException("AI không trả về nội dung hợp lệ."))
                }

                Result.success(StructuredAiResponse.fromJsonSafe(rawText))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun encodeImageToBase64(pathOrUri: String): String? {
        return try {
            val bitmap: Bitmap? = if (pathOrUri.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(pathOrUri))?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } else {
                val file = File(pathOrUri)
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
            }

            if (bitmap == null) return null

            // Nén ảnh về tối đa 1024px để tối ưu băng thông & chi phí token
            val maxDim = 1024
            val scale = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
            val resized = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt(),
                    (bitmap.height * scale).toInt(),
                    true
                )
            } else {
                bitmap
            }

            val baos = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, 82, baos)
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }
}