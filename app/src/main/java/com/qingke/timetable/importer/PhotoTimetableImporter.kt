package com.qingke.timetable.importer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class PhotoCropTransform(
    val rotationDegrees: Int = 0, // 0, 90, 180, 270
    val topInsetFraction: Float = 0f,
    val bottomInsetFraction: Float = 0f,
    val leftInsetFraction: Float = 0f,
    val rightInsetFraction: Float = 0f
) {
    fun normalized(): PhotoCropTransform {
        val rot = Math.floorMod(rotationDegrees, 360)
        return copy(
            rotationDegrees = rot,
            topInsetFraction = topInsetFraction.coerceIn(0f, 0.42f),
            bottomInsetFraction = bottomInsetFraction.coerceIn(0f, 0.42f),
            leftInsetFraction = leftInsetFraction.coerceIn(0f, 0.42f),
            rightInsetFraction = rightInsetFraction.coerceIn(0f, 0.42f)
        )
    }

    fun isIdentity(): Boolean =
        Math.floorMod(rotationDegrees, 360) == 0 &&
            topInsetFraction <= 0.001f &&
            bottomInsetFraction <= 0.001f &&
            leftInsetFraction <= 0.001f &&
            rightInsetFraction <= 0.001f
}

object PhotoTimetableImporter {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    private val TIMETABLE_SYSTEM_PROMPT = """
        你是一个精通中国高校课表照片识别的结构化解析助手。
        用户会上传一张课表照片、教务系统截图、或手拍纸质课表。
        请识别图片中的所有课程，并顺带识别表头/表尾的学期名称、开学日期（YYYY-MM-DD）和总周数，严格只输出一个 JSON 对象：
        {
          "semesterName": "2026-2027年第1学期（无则为null）",
          "startMondayIso": "2026-09-07（无则为null）",
          "totalWeeks": 20,
          "courses": [
            {
              "name": "课程名称",
              "teacher": "任课教师（没有则为空字符串）",
              "location": "上课教室（没有则为空字符串）",
              "dayOfWeek": 1,
              "startPeriod": 1,
              "endPeriod": 2,
              "weeksSpec": "2-5,8-16,18-19",
              "credits": 2.0,
              "note": ""
            }
          ]
        }
        规则：
        1. dayOfWeek 使用整数 1(周一) 到 7(周日)。
        2. startPeriod 和 endPeriod 为 1 到 12 的整数节次；若图片按“一大节/二大节/三大节”排布，一大节对应 1-2，二大节对应 3-4，三大节对应 5-6，以此类推；若格子内明确写了“(1-2节)”则以格子内为准。
        3. weeksSpec 完整保留原始复杂周次，例如 "2-5,8-16,18-19"、"3-5单,9-15单,19"、"2-4双,8-18双"。
        4. 如果同一格子内有多门不同周次的课，请拆分成多条记录；如果同一门课在一周上多次，拆分成多条记录并保持 name 与 teacher 一致。
    """.trimIndent()

    private val BELL_SCHEDULE_SYSTEM_PROMPT = """
        你是一个精通中国高校「作息时间表 / 上课时间表」照片识别的结构化解析助手。
        用户会上传一张学校作息时间表图片。注意：很多学校同一节次在不同教学楼/场地（如 1教、2教、操场/田径场、实验楼等）有不同的上下课时间！
        请严格只输出一个 JSON 对象：
        {
          "timeSlots": [
            { "periodIndex": 1, "startTime": "08:20", "endTime": "09:05" },
            { "periodIndex": 2, "startTime": "09:15", "endTime": "10:00" }
          ],
          "venueRules": [
            {
              "venueLabel": "2教",
              "locationKeywords": "2教,2号教学楼",
              "periodIndex": 3,
              "startTime": "10:30",
              "endTime": "11:15",
              "note": ""
            },
            {
              "venueLabel": "操场/田径场",
              "locationKeywords": "操场,田径场,体育场",
              "periodIndex": 3,
              "startTime": "10:20",
              "endTime": "11:00",
              "note": "第3、4节课间不休息"
            }
          ]
        }
        规则：
        1. timeSlots 填写最通用的标准第 1–12 节上下课时间（24 小时制 HH:mm，如 "08:20"；若某节分教学楼，可将“1教”或最常见的时间填入 timeSlots，其余差异教学楼/场地写入 venueRules）。
        2. 忽略“预备铃”行，只保留正式课程节次（第一节=1，第二节=2...）。
        3. locationKeywords 请自动补充常见简称与全称并用英文逗号分隔（如 "2教,2号教学楼"、"操场,田径场"），若图片写了“其他场所”请将 locationKeywords 设为 "*"。
    """.trimIndent()

    suspend fun recognizeTimetableFromUri(
        context: Context,
        imageUri: Uri,
        baseUrl: String,
        apiKey: String,
        model: String,
        transform: PhotoCropTransform = PhotoCropTransform()
    ): Result<ImportedTimetableResult> = withContext(Dispatchers.IO) {
        callVisionApi(
            context = context,
            imageUri = imageUri,
            baseUrl = baseUrl,
            apiKey = apiKey,
            model = model,
            transform = transform,
            systemPrompt = TIMETABLE_SYSTEM_PROMPT,
            userPrompt = "请识别这张课程表照片中的所有课程，以及底部/顶部的学期名、开学日期与总周数，严格按 JSON 返回。"
        ).mapCatching { content ->
            val parsed = parseTimetableBundleFromAiText(content)
            if (parsed.courses.isEmpty()) {
                error("未能从图片中解析出课程，请尝试旋转或裁剪出清晰课表区域后重试")
            }
            parsed
        }
    }

    suspend fun recognizeBellScheduleFromUri(
        context: Context,
        imageUri: Uri,
        baseUrl: String,
        apiKey: String,
        model: String,
        transform: PhotoCropTransform = PhotoCropTransform()
    ): Result<ImportedBellScheduleResult> = withContext(Dispatchers.IO) {
        callVisionApi(
            context = context,
            imageUri = imageUri,
            baseUrl = baseUrl,
            apiKey = apiKey,
            model = model,
            transform = transform,
            systemPrompt = BELL_SCHEDULE_SYSTEM_PROMPT,
            userPrompt = "请识别这张作息时间表照片中的每节上下课时间，以及不同教学楼/场地的差异时间规则，严格按 JSON 返回。"
        ).mapCatching { content ->
            val parsed = parseBellScheduleFromAiText(content)
            if (parsed.timeSlots.isEmpty()) {
                error("未能从图片中解析出作息节次，请尝试裁剪出清晰的时间表格区域")
            }
            parsed
        }
    }

    private fun callVisionApi(
        context: Context,
        imageUri: Uri,
        baseUrl: String,
        apiKey: String,
        model: String,
        transform: PhotoCropTransform,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = runCatching {
        require(apiKey.isNotBlank()) { "请先填写视觉模型 API Key，或使用下方手动录入/模板功能" }
        val endpoint = baseUrl.trim().ifBlank { "https://api.openai.com/v1/chat/completions" }
        val modelName = model.trim().ifBlank { "gpt-4o-mini" }

        val base64Jpeg = encodeScaledJpegBase64(context, imageUri, transform = transform.normalized())
            ?: error("无法读取该图片，请重新选择清晰照片")

        val payloadMap = mapOf(
            "model" to modelName,
            "temperature" to 0.1,
            "messages" to listOf(
                mapOf("role" to "system", "content" to systemPrompt),
                mapOf(
                    "role" to "user",
                    "content" to listOf(
                        mapOf("type" to "text", "text" to userPrompt),
                        mapOf(
                            "type" to "image_url",
                            "image_url" to mapOf("url" to "data:image/jpeg;base64,$base64Jpeg")
                        )
                    )
                )
            )
        )

        val requestBody = gson.toJson(payloadMap)
            .toRequestBody("application/json; charset=utf-8".toMediaType())

        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .header("Content-Type", "application/json")
            .post(requestBody)
            .build()

        client.newCall(request).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("识别接口返回错误 (${response.code})：${rawBody.take(180)}")
            }
            extractAssistantContent(rawBody)
                ?: error("模型返回内容为空，请检查模型是否支持图片输入")
        }
    }

    fun parseCoursesFromAiText(rawText: String): List<ImportedCourseDraft> =
        parseTimetableBundleFromAiText(rawText).courses

    fun parseTimetableBundleFromAiText(rawText: String): ImportedTimetableResult {
        val root = parseJsonElementClean(rawText) ?: return ImportedTimetableResult(emptyList())
        val meta = if (root.isJsonObject) {
            val obj = root.asJsonObject
            ImportedSemesterMeta(
                semesterName = obj.get("semesterName")?.takeIf { !it.isJsonNull }?.asString?.trim()?.takeIf { it.isNotBlank() },
                startMondayIso = obj.get("startMondayIso")?.takeIf { !it.isJsonNull }?.asString?.trim()
                    ?.takeIf { Regex("\\d{4}-\\d{2}-\\d{2}").matches(it) },
                totalWeeks = obj.get("totalWeeks")?.takeIf { !it.isJsonNull }?.asInt?.takeIf { it in 1..30 }
            )
        } else ImportedSemesterMeta()

        val array = when {
            root.isJsonArray -> root.asJsonArray
            root.isJsonObject && root.asJsonObject.has("courses") -> root.asJsonObject.getAsJsonArray("courses")
            else -> return ImportedTimetableResult(emptyList(), meta)
        }

        val result = mutableListOf<ImportedCourseDraft>()
        for (el in array) {
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val name = obj.get("name")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            if (name.isBlank()) continue
            val teacher = obj.get("teacher")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            val location = obj.get("location")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            val day = obj.get("dayOfWeek")?.takeIf { !it.isJsonNull }?.asInt?.coerceIn(1, 7) ?: 1
            val start = obj.get("startPeriod")?.takeIf { !it.isJsonNull }?.asInt?.coerceIn(1, 12) ?: 1
            val end = obj.get("endPeriod")?.takeIf { !it.isJsonNull }?.asInt?.coerceIn(start, 12) ?: start
            val weeks = obj.get("weeksSpec")?.takeIf { !it.isJsonNull }?.asString?.trim()
                ?.ifBlank { "1-16" } ?: "1-16"
            val credits = obj.get("credits")?.takeIf { !it.isJsonNull }?.asFloat ?: 2.0f
            val note = obj.get("note")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()

            result.add(
                ImportedCourseDraft(
                    name = name,
                    teacher = teacher,
                    location = location,
                    dayOfWeek = day,
                    startPeriod = start,
                    endPeriod = end,
                    weeksSpec = weeks,
                    credits = credits,
                    note = note
                )
            )
        }
        return ImportedTimetableResult(result, meta)
    }

    fun parseBellScheduleFromAiText(rawText: String): ImportedBellScheduleResult {
        val root = parseJsonElementClean(rawText) ?: return ImportedBellScheduleResult(emptyList(), emptyList())
        if (!root.isJsonObject) return ImportedBellScheduleResult(emptyList(), emptyList())
        val obj = root.asJsonObject

        val slots = mutableListOf<ImportedTimeSlotDraft>()
        obj.getAsJsonArray("timeSlots")?.forEach { el ->
            if (!el.isJsonObject) return@forEach
            val s = el.asJsonObject
            val period = s.get("periodIndex")?.takeIf { !it.isJsonNull }?.asInt?.coerceIn(1, 12) ?: return@forEach
            val start = normalizeHHmm(s.get("startTime")?.takeIf { !it.isJsonNull }?.asString.orEmpty())
            val end = normalizeHHmm(s.get("endTime")?.takeIf { !it.isJsonNull }?.asString.orEmpty())
            if (start != null && end != null) {
                slots.add(ImportedTimeSlotDraft(periodIndex = period, startTime = start, endTime = end))
            }
        }

        val venueRules = mutableListOf<ImportedVenueRuleDraft>()
        obj.getAsJsonArray("venueRules")?.forEach { el ->
            if (!el.isJsonObject) return@forEach
            val r = el.asJsonObject
            val venueLabel = r.get("venueLabel")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            val keywords = r.get("locationKeywords")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            val period = r.get("periodIndex")?.takeIf { !it.isJsonNull }?.asInt?.coerceIn(1, 12) ?: return@forEach
            val start = normalizeHHmm(r.get("startTime")?.takeIf { !it.isJsonNull }?.asString.orEmpty())
            val end = normalizeHHmm(r.get("endTime")?.takeIf { !it.isJsonNull }?.asString.orEmpty())
            val note = r.get("note")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            if (venueLabel.isNotBlank() && keywords.isNotBlank() && start != null && end != null) {
                venueRules.add(
                    ImportedVenueRuleDraft(
                        venueLabel = venueLabel,
                        locationKeywords = keywords,
                        periodIndex = period,
                        startTime = start,
                        endTime = end,
                        note = note
                    )
                )
            }
        }

        return ImportedBellScheduleResult(
            timeSlots = slots.distinctBy { it.periodIndex }.sortedBy { it.periodIndex },
            venueRules = venueRules.sortedWith(compareBy({ it.venueLabel }, { it.periodIndex }))
        )
    }

    fun normalizeHHmm(raw: String): String? {
        val cleaned = raw.trim().replace("：", ":")
        val match = Regex("(\\d{1,2}):(\\d{2})").find(cleaned) ?: return null
        val h = match.groupValues[1].toIntOrNull()?.takeIf { it in 0..23 } ?: return null
        val m = match.groupValues[2].toIntOrNull()?.takeIf { it in 0..59 } ?: return null
        return "%02d:%02d".format(h, m)
    }

    fun computeCropRect(width: Int, height: Int, transform: PhotoCropTransform): IntArray {
        val norm = transform.normalized()
        val left = (width * norm.leftInsetFraction).toInt().coerceIn(0, (width - 1).coerceAtLeast(0))
        val top = (height * norm.topInsetFraction).toInt().coerceIn(0, (height - 1).coerceAtLeast(0))
        val right = (width * (1f - norm.rightInsetFraction)).toInt().coerceIn(left + 1, width)
        val bottom = (height * (1f - norm.bottomInsetFraction)).toInt().coerceIn(top + 1, height)
        return intArrayOf(left, top, (right - left).coerceAtLeast(1), (bottom - top).coerceAtLeast(1))
    }

    fun sampleRecognizedDrafts(): List<ImportedCourseDraft> = listOf(
        ImportedCourseDraft(
            name = "计算机网络",
            teacher = "李华教授",
            location = "逸夫楼-305",
            dayOfWeek = 1,
            startPeriod = 3,
            endPeriod = 4,
            weeksSpec = "1-16",
            credits = 3.0f
        ),
        ImportedCourseDraft(
            name = "数据库系统概论",
            teacher = "张伟",
            location = "教二-102",
            dayOfWeek = 2,
            startPeriod = 3,
            endPeriod = 4,
            weeksSpec = "1-16",
            credits = 3.5f
        ),
        ImportedCourseDraft(
            name = "数据库实验",
            teacher = "张伟",
            location = "计算中心-408",
            dayOfWeek = 4,
            startPeriod = 5,
            endPeriod = 6,
            weeksSpec = "2-16双",
            credits = 1.0f
        ),
        ImportedCourseDraft(
            name = "软件工程导论",
            teacher = "王芳",
            location = "新主楼-A201",
            dayOfWeek = 3,
            startPeriod = 1,
            endPeriod = 2,
            weeksSpec = "1-15单",
            credits = 2.5f
        ),
        ImportedCourseDraft(
            name = "体育与健康",
            teacher = "王教练",
            location = "田径场",
            dayOfWeek = 5,
            startPeriod = 3,
            endPeriod = 4,
            weeksSpec = "1-16",
            credits = 1.0f
        )
    )

    /**
     * Built-in sample bell schedule with venue-specific building rules (e.g., 1教 / 2教 / 操场 / 其他)
     * so users can test or directly customize multi-building bell schedules in one tap!
     */
    fun sampleMultiVenueBellSchedule(): ImportedBellScheduleResult = ImportedBellScheduleResult(
        timeSlots = listOf(
            ImportedTimeSlotDraft(periodIndex = 1, startTime = "08:20", endTime = "09:05"),
            ImportedTimeSlotDraft(periodIndex = 2, startTime = "09:15", endTime = "10:00"),
            ImportedTimeSlotDraft(periodIndex = 3, startTime = "10:20", endTime = "11:05"),
            ImportedTimeSlotDraft(periodIndex = 4, startTime = "11:15", endTime = "12:00"),
            ImportedTimeSlotDraft(periodIndex = 5, startTime = "14:30", endTime = "15:15"),
            ImportedTimeSlotDraft(periodIndex = 6, startTime = "15:25", endTime = "16:10"),
            ImportedTimeSlotDraft(periodIndex = 7, startTime = "16:20", endTime = "17:05"),
            ImportedTimeSlotDraft(periodIndex = 8, startTime = "17:15", endTime = "18:00"),
            ImportedTimeSlotDraft(periodIndex = 9, startTime = "19:00", endTime = "19:45"),
            ImportedTimeSlotDraft(periodIndex = 10, startTime = "19:55", endTime = "20:40")
        ),
        venueRules = listOf(
            ImportedVenueRuleDraft(
                venueLabel = "2教",
                locationKeywords = "2教,2号教学楼",
                periodIndex = 3,
                startTime = "10:30",
                endTime = "11:15"
            ),
            ImportedVenueRuleDraft(
                venueLabel = "2教",
                locationKeywords = "2教,2号教学楼",
                periodIndex = 4,
                startTime = "11:25",
                endTime = "12:10"
            ),
            ImportedVenueRuleDraft(
                venueLabel = "操场/田径场",
                locationKeywords = "操场,田径场,体育场",
                periodIndex = 3,
                startTime = "10:20",
                endTime = "11:00",
                note = "第3、4节课间不休息"
            ),
            ImportedVenueRuleDraft(
                venueLabel = "操场/田径场",
                locationKeywords = "操场,田径场,体育场",
                periodIndex = 4,
                startTime = "11:00",
                endTime = "11:40",
                note = "第3、4节课间不休息"
            ),
            ImportedVenueRuleDraft(
                venueLabel = "实验楼/其他场所",
                locationKeywords = "实验楼,实训楼",
                periodIndex = 3,
                startTime = "10:20",
                endTime = "11:05",
                note = "第3、4节课间不休息"
            ),
            ImportedVenueRuleDraft(
                venueLabel = "实验楼/其他场所",
                locationKeywords = "实验楼,实训楼",
                periodIndex = 4,
                startTime = "11:05",
                endTime = "11:50",
                note = "第3、4节课间不休息"
            )
        )
    )

    private fun parseJsonElementClean(rawText: String) = runCatching {
        val cleaned = rawText.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val jsonStart = cleaned.indexOfFirst { it == '{' || it == '[' }
        if (jsonStart < 0) null else JsonParser.parseString(cleaned.substring(jsonStart))
    }.getOrNull()

    private fun extractAssistantContent(rawBody: String): String? {
        val root = runCatching { JsonParser.parseString(rawBody).asJsonObject }.getOrNull() ?: return null
        val choices = root.getAsJsonArray("choices") ?: return null
        if (choices.size() == 0) return null
        val message = choices[0].asJsonObject.getAsJsonObject("message") ?: return null
        val contentEl = message.get("content") ?: return null
        return when {
            contentEl.isJsonPrimitive -> contentEl.asString
            contentEl.isJsonArray -> contentEl.asJsonArray
                .mapNotNull { it.asJsonObject.get("text")?.asString }
                .joinToString("\n")
            else -> null
        }
    }

    private fun encodeScaledJpegBase64(
        context: Context,
        uri: Uri,
        maxEdge: Int = 1600,
        transform: PhotoCropTransform = PhotoCropTransform()
    ): String? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

        var sampleSize = 1
        val largest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
        while (largest / sampleSize > maxEdge * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val rotated = if (transform.rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(transform.rotationDegrees.toFloat()) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val cropped = if (!transform.isIdentity()) {
            val rect = computeCropRect(rotated.width, rotated.height, transform)
            Bitmap.createBitmap(rotated, rect[0], rect[1], rect[2], rect[3]).also {
                if (it != rotated) rotated.recycle()
            }
        } else {
            rotated
        }

        val finalBitmap = if (maxOf(cropped.width, cropped.height) > maxEdge) {
            val scale = maxEdge.toFloat() / maxOf(cropped.width, cropped.height).toFloat()
            Bitmap.createScaledBitmap(
                cropped,
                (cropped.width * scale).toInt().coerceAtLeast(1),
                (cropped.height * scale).toInt().coerceAtLeast(1),
                true
            ).also {
                if (it != cropped) cropped.recycle()
            }
        } else {
            cropped
        }

        val out = ByteArrayOutputStream()
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
        finalBitmap.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
