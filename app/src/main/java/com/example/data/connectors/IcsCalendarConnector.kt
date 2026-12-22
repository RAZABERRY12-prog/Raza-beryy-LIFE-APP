package com.example.data.connectors

import com.example.data.ai.ExtractedTaskDraft
import com.example.data.model.TaskCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

/**
 * Real RFC 5545 (.ics / iCal) parser and live HTTPS subscription feed fetcher.
 * Compatible with ANY college/university portal, Canvas LMS, Moodle, Blackboard,
 * Google Calendar, Microsoft Outlook, and Apple Calendar secret .ics URLs.
 */
object IcsCalendarConnector {

    private const val MAX_ICS_BYTES = 5 * 1024 * 1024 // 5 MB safety cap

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun validateHttpsFeedUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank() || trimmed.contains(' ')) return false
        val normalized = normalizeFeedUrl(trimmed)
        val parsed = normalized.toHttpUrlOrNull() ?: return false
        return parsed.scheme.equals("https", ignoreCase = true) && parsed.host.isNotBlank() && parsed.host.contains('.')
    }

    fun normalizeFeedUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return if (trimmed.startsWith("webcal://", ignoreCase = true)) {
            "https://" + trimmed.substring("webcal://".length)
        } else trimmed
    }

    suspend fun fetchLiveFeed(
        rawUrl: String,
        sourceLabel: String = "ICS_FEED",
        todayDate: String = LocalDate.now().toString()
    ): Result<List<ExtractedTaskDraft>> = withContext(Dispatchers.IO) {
        if (!validateHttpsFeedUrl(rawUrl)) {
            return@withContext Result.failure(
                IllegalArgumentException("Enter a valid HTTPS (or webcal://) .ics calendar feed URL.")
            )
        }
        val url = normalizeFeedUrl(rawUrl)
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "text/calendar, text/plain;q=0.9")
                .header("User-Agent", "RazaberryLifeOS-Android/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Feed server returned HTTP ${resp.code}.")
                }
                val stream = resp.body?.byteStream()
                    ?: throw IllegalStateException("Feed server returned an empty response.")
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read == -1) break
                    total += read
                    if (total > MAX_ICS_BYTES) {
                        throw IllegalArgumentException("Calendar feed exceeds 5 MB safety limit.")
                    }
                    out.write(buf, 0, read)
                }
                val body = out.toString(Charsets.UTF_8.name())
                if (!body.contains("BEGIN:VCALENDAR", ignoreCase = true) && !body.contains("BEGIN:VEVENT", ignoreCase = true)) {
                    throw IllegalArgumentException("URL did not return a valid RFC 5545 .ics calendar.")
                }
                parseIcsContent(body, sourceLabel, todayDate)
            }
        }
    }

    fun parseIcsContent(
        icsRaw: String,
        sourceLabel: String = "ICS_FEED",
        todayDate: String = LocalDate.now().toString()
    ): List<ExtractedTaskDraft> {
        // RFC 5545 line unfolding (lines starting with space or tab continue the previous line)
        val unfolded = mutableListOf<String>()
        icsRaw.replace("\r\n", "\n").replace('\r', '\n').lines().forEach { line ->
            if ((line.startsWith(" ") || line.startsWith("\t")) && unfolded.isNotEmpty()) {
                unfolded[unfolded.lastIndex] = unfolded.last() + line.substring(1)
            } else {
                unfolded += line
            }
        }

        val drafts = mutableListOf<ExtractedTaskDraft>()
        var inEvent = false
        var summary = ""
        var description = ""
        var location = ""
        var dtStart = ""
        var dtEnd = ""

        fun flushEvent() {
            val cleanTitle = unescapeIcs(summary).trim()
            if (cleanTitle.isBlank()) return
            val startParsed = parseIcsDateTime(dtStart)
            val endParsed = parseIcsDateTime(dtEnd)
            val dateStr = startParsed?.first ?: todayDate
            val timeStr = startParsed?.second.orEmpty()
            val estMin = if (startParsed?.third != null && endParsed?.third != null) {
                ChronoUnit.MINUTES.between(startParsed.third, endParsed.third).toInt().coerceIn(15, 360)
            } else 60
            val cat = inferCategory("$cleanTitle $description $location")
            val descParts = buildList {
                val loc = unescapeIcs(location).trim()
                val desc = unescapeIcs(description).trim()
                if (loc.isNotBlank()) add("Location: $loc")
                if (desc.isNotBlank()) add(desc.take(180))
            }.joinToString(" • ")

            drafts += ExtractedTaskDraft(
                title = cleanTitle.take(140),
                description = descParts.ifBlank { "Imported from live .ics feed ($sourceLabel)" },
                category = cat.name,
                subject = extractSubjectHint(cleanTitle),
                deadlineDate = dateStr,
                deadlineTime = timeStr,
                estimatedMinutes = estMin,
                isFixed = cat in setOf(TaskCategory.CLASS, TaskCategory.EXAM, TaskCategory.MEETING),
                uncertain = startParsed == null,
                confidenceNote = if (startParsed == null) "Missing start date in .ics event — verify before confirming." else "Parsed from RFC 5545 VEVENT.",
                sourceRef = sourceLabel
            )
        }

        unfolded.forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.equals("BEGIN:VEVENT", ignoreCase = true) -> {
                    inEvent = true
                    summary = ""; description = ""; location = ""; dtStart = ""; dtEnd = ""
                }
                line.equals("END:VEVENT", ignoreCase = true) -> {
                    if (inEvent) flushEvent()
                    inEvent = false
                }
                inEvent -> {
                    val colon = line.indexOf(':')
                    if (colon > 0) {
                        val keyPart = line.substring(0, colon).uppercase()
                        val propName = keyPart.substringBefore(';')
                        val value = line.substring(colon + 1)
                        when (propName) {
                            "SUMMARY" -> summary = value
                            "DESCRIPTION" -> description = value
                            "LOCATION" -> location = value
                            "DTSTART" -> dtStart = value
                            "DTEND" -> dtEnd = value
                        }
                    }
                }
            }
        }
        return drafts.sortedBy { "${it.deadlineDate}_${it.deadlineTime}" }.take(60)
    }

    private fun parseIcsDateTime(raw: String): Triple<String, String, LocalDateTime?>? {
        val v = raw.trim()
        if (v.isBlank()) return null
        return runCatching {
            when {
                // Date-only: YYYYMMDD
                v.length == 8 && v.all(Char::isDigit) -> {
                    val d = LocalDate.parse(v, DateTimeFormatter.BASIC_ISO_DATE)
                    Triple(d.toString(), "", d.atStartOfDay())
                }
                // UTC timestamp: YYYYMMDDTHHmmssZ
                v.endsWith("Z", ignoreCase = true) && v.length >= 16 -> {
                    val core = v.dropLast(1).take(15)
                    val ldt = LocalDateTime.parse(core, DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
                    val zoned = ldt.atZone(ZoneId.of("UTC")).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
                    Triple(zoned.toLocalDate().toString(), "%02d:%02d".format(zoned.hour, zoned.minute), zoned)
                }
                // Floating local timestamp: YYYYMMDDTHHmmss
                v.contains('T') && v.length >= 15 -> {
                    val core = v.take(15)
                    val ldt = LocalDateTime.parse(core, DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
                    Triple(ldt.toLocalDate().toString(), "%02d:%02d".format(ldt.hour, ldt.minute), ldt)
                }
                else -> {
                    val inst = Instant.parse(v).atZone(ZoneId.systemDefault()).toLocalDateTime()
                    Triple(inst.toLocalDate().toString(), "%02d:%02d".format(inst.hour, inst.minute), inst)
                }
            }
        }.getOrNull()
    }

    private fun inferCategory(text: String): TaskCategory {
        val l = text.lowercase()
        return when {
            "exam" in l || "midsem" in l || "endsem" in l || "quiz" in l || "final" in l -> TaskCategory.EXAM
            "assignment" in l || "homework" in l || "submit" in l || "due" in l -> TaskCategory.ASSIGNMENT
            "meeting" in l || "teams" in l || "zoom" in l || "sync" in l || "standup" in l -> TaskCategory.MEETING
            "lecture" in l || "class" in l || "lab" in l || "seminar" in l || "course" in l -> TaskCategory.CLASS
            "project" in l -> TaskCategory.PROJECT
            else -> TaskCategory.PERSONAL
        }
    }

    private fun extractSubjectHint(title: String): String {
        val match = Regex("\\b([A-Z]{2,5}[- ]?\\d{3,4})\\b").find(title)
        return match?.groupValues?.get(1).orEmpty()
    }

    private fun unescapeIcs(s: String): String = s
        .replace("\\n", " ")
        .replace("\\N", " ")
        .replace("\\,", ",")
        .replace("\\;", ";")
        .replace("\\\\", "\\")
}
