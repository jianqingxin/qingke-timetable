package com.qingke.timetable.importer

import java.util.UUID

data class ImportedCourseDraft(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val teacher: String = "",
    val location: String = "",
    val dayOfWeek: Int = 1, // 1..7
    val startPeriod: Int = 1,
    val endPeriod: Int = 2,
    val weeksSpec: String = "1-16",
    val credits: Float = 2.0f,
    val note: String = ""
)

data class ImportedSemesterMeta(
    val semesterName: String? = null,
    val startMondayIso: String? = null,
    val totalWeeks: Int? = null
)

data class ImportedTimetableResult(
    val courses: List<ImportedCourseDraft>,
    val semesterMeta: ImportedSemesterMeta = ImportedSemesterMeta()
)

data class ImportedTimeSlotDraft(
    val id: String = UUID.randomUUID().toString(),
    val periodIndex: Int,
    val startTime: String,
    val endTime: String
)

data class ImportedVenueRuleDraft(
    val id: String = UUID.randomUUID().toString(),
    val venueLabel: String,
    val locationKeywords: String,
    val periodIndex: Int,
    val startTime: String,
    val endTime: String,
    val note: String = ""
)

data class ImportedBellScheduleResult(
    val timeSlots: List<ImportedTimeSlotDraft>,
    val venueRules: List<ImportedVenueRuleDraft>
)

data class AiProviderPreset(
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
    val hint: String
)

object AiProviderPresets {
    val list = listOf(
        AiProviderPreset(
            label = "通义千问 VL (阿里云)",
            baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions",
            defaultModel = "qwen-vl-max",
            hint = "中文表格与高校课表照片识别准确度极高"
        ),
        AiProviderPreset(
            label = "硅基流动 (Qwen-VL)",
            baseUrl = "https://api.siliconflow.cn/v1/chat/completions",
            defaultModel = "Qwen/Qwen2.5-VL-72B-Instruct",
            hint = "国内直连速度快，支持多款开源视觉大模型"
        ),
        AiProviderPreset(
            label = "Gemini (OpenAI 兼容)",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
            defaultModel = "gemini-2.5-flash",
            hint = "速度快、结构化 JSON 稳定"
        ),
        AiProviderPreset(
            label = "OpenAI",
            baseUrl = "https://api.openai.com/v1/chat/completions",
            defaultModel = "gpt-4o-mini",
            hint = "标准 OpenAI 视觉接口"
        )
    )
}
