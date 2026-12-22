package com.example.data.connectors

import com.example.BuildConfig
import com.example.data.ai.ExtractedTaskDraft
import com.example.data.model.TaskCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit

data class OAuthProviderConfig(
    val providerKey: String,
    val displayName: String,
    val clientId: String,
    val authorizeEndpoint: String,
    val tokenEndpoint: String,
    val scopes: String,
    val secretNameHint: String
)

/**
 * Real OkHttp HTTPS REST clients + OAuth 2.0 PKCE authorize & token exchange helpers for:
 * - Microsoft Outlook & Microsoft Teams (Microsoft Graph / Entra ID)
 * - Google Calendar, Google Classroom & Gmail
 * - University LMS (Canvas LMS & Moodle Web Services)
 * - Zoom & Notion
 *
 * Client IDs are injected via .env -> Secrets Gradle Plugin -> BuildConfig (never hardcoded).
 */
object ExternalApiConnectors {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private fun cleanClientId(raw: String): String {
        val t = raw.trim()
        return if (t.isBlank() || t.startsWith("YOUR_", ignoreCase = true) || t.startsWith("UNCONFIGURED", ignoreCase = true)) {
            ""
        } else t
    }

    fun getOAuthConfig(providerKey: String): OAuthProviderConfig? = when (providerKey) {
        "microsoft_outlook" -> OAuthProviderConfig(
            providerKey = providerKey,
            displayName = "Microsoft Outlook",
            clientId = cleanClientId(BuildConfig.MICROSOFT_CLIENT_ID),
            authorizeEndpoint = "https://login.microsoftonline.com/common/oauth2/v2.0/authorize",
            tokenEndpoint = "https://login.microsoftonline.com/common/oauth2/v2.0/token",
            scopes = "openid profile offline_access Calendars.Read Mail.Read",
            secretNameHint = "MICROSOFT_CLIENT_ID"
        )
        "microsoft_teams" -> OAuthProviderConfig(
            providerKey = providerKey,
            displayName = "Microsoft Teams",
            clientId = cleanClientId(BuildConfig.MICROSOFT_CLIENT_ID),
            authorizeEndpoint = "https://login.microsoftonline.com/common/oauth2/v2.0/authorize",
            tokenEndpoint = "https://login.microsoftonline.com/common/oauth2/v2.0/token",
            scopes = "openid profile offline_access Calendars.Read OnlineMeetings.Read",
            secretNameHint = "MICROSOFT_CLIENT_ID"
        )
        "google_calendar" -> OAuthProviderConfig(
            providerKey = providerKey,
            displayName = "Google Calendar",
            clientId = cleanClientId(BuildConfig.GOOGLE_OAUTH_CLIENT_ID),
            authorizeEndpoint = "https://accounts.google.com/o/oauth2/v2/auth",
            tokenEndpoint = "https://oauth2.googleapis.com/token",
            scopes = "openid email https://www.googleapis.com/auth/calendar.readonly",
            secretNameHint = "GOOGLE_OAUTH_CLIENT_ID"
        )
        "google_classroom" -> OAuthProviderConfig(
            providerKey = providerKey,
            displayName = "Google Classroom",
            clientId = cleanClientId(BuildConfig.GOOGLE_OAUTH_CLIENT_ID),
            authorizeEndpoint = "https://accounts.google.com/o/oauth2/v2/auth",
            tokenEndpoint = "https://oauth2.googleapis.com/token",
            scopes = "openid email https://www.googleapis.com/auth/classroom.courses.readonly https://www.googleapis.com/auth/classroom.coursework.me.readonly",
            secretNameHint = "GOOGLE_OAUTH_CLIENT_ID"
        )
        "gmail" -> OAuthProviderConfig(
            providerKey = providerKey,
            displayName = "Gmail",
            clientId = cleanClientId(BuildConfig.GOOGLE_OAUTH_CLIENT_ID),
            authorizeEndpoint = "https://accounts.google.com/o/oauth2/v2/auth",
            tokenEndpoint = "https://oauth2.googleapis.com/token",
            scopes = "openid email https://www.googleapis.com/auth/gmail.readonly",
            secretNameHint = "GOOGLE_OAUTH_CLIENT_ID"
        )
        "zoom" -> OAuthProviderConfig(
            providerKey = providerKey,
            displayName = "Zoom",
            clientId = cleanClientId(BuildConfig.ZOOM_CLIENT_ID),
            authorizeEndpoint = "https://zoom.us/oauth/authorize",
            tokenEndpoint = "https://zoom.us/oauth/token",
            scopes = "meeting:read:list_meetings",
            secretNameHint = "ZOOM_CLIENT_ID"
        )
        "notion" -> OAuthProviderConfig(
            providerKey = providerKey,
            displayName = "Notion",
            clientId = cleanClientId(BuildConfig.NOTION_CLIENT_ID),
            authorizeEndpoint = "https://api.notion.com/v1/oauth/authorize",
            tokenEndpoint = "https://api.notion.com/v1/oauth/token",
            scopes = "",
            secretNameHint = "NOTION_CLIENT_ID"
        )
        else -> null
    }

    fun buildAuthorizeUrl(
        config: OAuthProviderConfig,
        state: String,
        codeChallenge: String,
        redirectUri: String = ConnectorTokenStore.OAUTH_REDIRECT_URI
    ): String {
        val enc = { s: String -> URLEncoder.encode(s, "UTF-8") }
        return buildString {
            append(config.authorizeEndpoint)
            append("?response_type=code")
            append("&client_id=").append(enc(config.clientId))
            append("&redirect_uri=").append(enc(redirectUri))
            append("&state=").append(enc(state))
            append("&code_challenge=").append(enc(codeChallenge))
            append("&code_challenge_method=S256")
            if (config.scopes.isNotBlank()) {
                append("&scope=").append(enc(config.scopes))
            }
            if (config.authorizeEndpoint.contains("google.com")) {
                append("&access_type=offline&prompt=consent")
            }
        }
    }

    suspend fun exchangePkceCode(
        config: OAuthProviderConfig,
        code: String,
        codeVerifier: String,
        redirectUri: String = ConnectorTokenStore.OAUTH_REDIRECT_URI
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val form = FormBody.Builder()
                .add("grant_type", "authorization_code")
                .add("client_id", config.clientId)
                .add("code", code)
                .add("redirect_uri", redirectUri)
                .add("code_verifier", codeVerifier)
                .build()
            val req = Request.Builder()
                .url(config.tokenEndpoint)
                .post(form)
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("${config.displayName} token exchange failed (HTTP ${resp.code}).")
                }
                val token = JSONObject(body).optString("access_token", "")
                if (token.isBlank()) throw IllegalStateException("${config.displayName} returned empty access_token.")
                token
            }
        }
    }

    suspend fun syncProvider(
        providerKey: String,
        accessToken: String,
        todayDate: String = LocalDate.now().toString()
    ): Result<List<ExtractedTaskDraft>> = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Provider not connected (missing OAuth token)."))
        }
        runCatching {
            when (providerKey) {
                "microsoft_outlook" -> {
                    val calJson = httpGet("https://graph.microsoft.com/v1.0/me/events?\$top=30&\$select=subject,bodyPreview,start,end,location,isOnlineMeeting", accessToken)
                    val mailJson = httpGet("https://graph.microsoft.com/v1.0/me/messages?\$top=20&\$select=subject,bodyPreview,receivedDateTime", accessToken)
                    parseMicrosoftGraphEvents(calJson, "OUTLOOK", todayDate) +
                        parseMicrosoftMailMessages(mailJson, todayDate)
                }
                "microsoft_teams" -> {
                    val calJson = httpGet("https://graph.microsoft.com/v1.0/me/events?\$top=30&\$select=subject,bodyPreview,start,end,location,isOnlineMeeting", accessToken)
                    parseMicrosoftGraphEvents(calJson, "TEAMS", todayDate, onlineMeetingsOnly = true)
                }
                "google_calendar" -> {
                    val timeMin = URLEncoder.encode("${todayDate}T00:00:00Z", "UTF-8")
                    val json = httpGet("https://www.googleapis.com/calendar/v3/calendars/primary/events?maxResults=40&singleEvents=true&orderBy=startTime&timeMin=$timeMin", accessToken)
                    parseGoogleCalendarEvents(json, todayDate)
                }
                "google_classroom" -> {
                    val coursesJson = httpGet("https://classroom.googleapis.com/v1/courses?courseStates=ACTIVE", accessToken)
                    val courses = JSONObject(coursesJson).optJSONArray("courses") ?: JSONArray()
                    val allDrafts = mutableListOf<ExtractedTaskDraft>()
                    for (i in 0 until minOf(courses.length(), 8)) {
                        val course = courses.getJSONObject(i)
                        val cId = course.optString("id", "")
                        val cName = course.optString("name", "Course")
                        if (cId.isNotBlank()) {
                            val cwJson = httpGet("https://classroom.googleapis.com/v1/courses/$cId/courseWork?pageSize=20", accessToken)
                            allDrafts += parseGoogleClassroomWork(cwJson, cName, todayDate)
                        }
                    }
                    allDrafts
                }
                "gmail" -> {
                    val listJson = httpGet("https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=12&q=exam+OR+assignment+OR+deadline+OR+quiz+OR+meeting", accessToken)
                    val msgs = JSONObject(listJson).optJSONArray("messages") ?: JSONArray()
                    val drafts = mutableListOf<ExtractedTaskDraft>()
                    for (i in 0 until minOf(msgs.length(), 10)) {
                        val mId = msgs.getJSONObject(i).optString("id", "")
                        if (mId.isNotBlank()) {
                            val detail = httpGet("https://gmail.googleapis.com/gmail/v1/users/me/messages/$mId?format=metadata&metadataHeaders=Subject", accessToken)
                            parseGmailMessageMetadata(detail, todayDate)?.let { drafts += it }
                        }
                    }
                    drafts
                }
                "zoom" -> {
                    val json = httpGet("https://api.zoom.us/v2/users/me/meetings?type=upcoming&page_size=25", accessToken)
                    parseZoomMeetings(json, todayDate)
                }
                "notion" -> {
                    val body = JSONObject().put("page_size", 20).toString()
                        .toRequestBody("application/json".toMediaType())
                    val req = Request.Builder()
                        .url("https://api.notion.com/v1/search")
                        .post(body)
                        .header("Authorization", "Bearer $accessToken")
                        .header("Notion-Version", "2022-06-28")
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) throw IllegalStateException("Notion API returned HTTP ${resp.code}.")
                        parseNotionPages(resp.body?.string().orEmpty(), todayDate)
                    }
                }
                else -> throw IllegalArgumentException("Live OAuth sync is not applicable for $providerKey.")
            }
        }
    }

    // --- Real REST Parsers (public for unit testing) ---

    fun parseMicrosoftGraphEvents(
        json: String,
        sourceLabel: String = "OUTLOOK",
        todayDate: String = LocalDate.now().toString(),
        onlineMeetingsOnly: Boolean = false
    ): List<ExtractedTaskDraft> {
        val arr = JSONObject(json).optJSONArray("value") ?: return emptyList()
        val out = mutableListOf<ExtractedTaskDraft>()
        for (i in 0 until arr.length()) {
            val ev = arr.getJSONObject(i)
            val isOnline = ev.optBoolean("isOnlineMeeting", false)
            if (onlineMeetingsOnly && !isOnline) continue
            val subject = ev.optString("subject", "").trim()
            if (subject.isBlank()) continue
            val startRaw = ev.optJSONObject("start")?.optString("dateTime", "").orEmpty()
            val endRaw = ev.optJSONObject("end")?.optString("dateTime", "").orEmpty()
            val loc = ev.optJSONObject("location")?.optString("displayName", "").orEmpty()
            val startDt = parseIsoDateTime(startRaw)
            val endDt = parseIsoDateTime(endRaw)
            val est = if (startDt != null && endDt != null) {
                ChronoUnit.MINUTES.between(startDt, endDt).toInt().coerceIn(15, 360)
            } else 60
            out += ExtractedTaskDraft(
                title = subject.take(140),
                description = buildString {
                    if (loc.isNotBlank()) append("Location: $loc • ")
                    append(ev.optString("bodyPreview", "").take(180))
                }.trim(),
                category = if (subject.contains("exam", true)) TaskCategory.EXAM.name else TaskCategory.MEETING.name,
                subject = "",
                deadlineDate = startDt?.toLocalDate()?.toString() ?: todayDate,
                deadlineTime = startDt?.let { "%02d:%02d".format(it.hour, it.minute) }.orEmpty(),
                estimatedMinutes = est,
                isFixed = true,
                uncertain = startDt == null,
                confidenceNote = "Live sync from $sourceLabel (Microsoft Graph).",
                sourceRef = sourceLabel
            )
        }
        return out
    }

    fun parseMicrosoftMailMessages(json: String, todayDate: String): List<ExtractedTaskDraft> {
        val arr = JSONObject(json).optJSONArray("value") ?: return emptyList()
        val keywords = listOf("exam", "assignment", "deadline", "submit", "quiz", "due", "meeting")
        val out = mutableListOf<ExtractedTaskDraft>()
        for (i in 0 until arr.length()) {
            val m = arr.getJSONObject(i)
            val subj = m.optString("subject", "").trim()
            val preview = m.optString("bodyPreview", "").trim()
            if (subj.isBlank() || keywords.none { "$subj $preview".contains(it, ignoreCase = true) }) continue
            out += ExtractedTaskDraft(
                title = subj.take(140),
                description = preview.take(200),
                category = if (subj.contains("exam", true)) TaskCategory.EXAM.name else TaskCategory.ASSIGNMENT.name,
                subject = "",
                deadlineDate = todayDate,
                deadlineTime = "",
                estimatedMinutes = 45,
                isFixed = false,
                uncertain = true,
                confidenceNote = "Detected in Outlook Mail — verify exact deadline date/time.",
                sourceRef = "OUTLOOK_MAIL"
            )
        }
        return out
    }

    fun parseGoogleCalendarEvents(json: String, todayDate: String): List<ExtractedTaskDraft> {
        val arr = JSONObject(json).optJSONArray("items") ?: return emptyList()
        val out = mutableListOf<ExtractedTaskDraft>()
        for (i in 0 until arr.length()) {
            val ev = arr.getJSONObject(i)
            val summary = ev.optString("summary", "").trim()
            if (summary.isBlank()) continue
            val startObj = ev.optJSONObject("start")
            val startRaw = startObj?.optString("dateTime", "").orEmpty().ifBlank { startObj?.optString("date", "").orEmpty() }
            val endObj = ev.optJSONObject("end")
            val endRaw = endObj?.optString("dateTime", "").orEmpty()
            val startDt = parseIsoDateTime(startRaw)
            val endDt = parseIsoDateTime(endRaw)
            val est = if (startDt != null && endDt != null) {
                ChronoUnit.MINUTES.between(startDt, endDt).toInt().coerceIn(15, 360)
            } else 60
            out += ExtractedTaskDraft(
                title = summary.take(140),
                description = ev.optString("location", "").ifBlank { ev.optString("description", "") }.take(200),
                category = if (summary.contains("exam", true)) TaskCategory.EXAM.name else TaskCategory.MEETING.name,
                subject = "",
                deadlineDate = startDt?.toLocalDate()?.toString() ?: startRaw.take(10).ifBlank { todayDate },
                deadlineTime = startDt?.let { "%02d:%02d".format(it.hour, it.minute) }.orEmpty(),
                estimatedMinutes = est,
                isFixed = true,
                uncertain = startRaw.isBlank(),
                confidenceNote = "Live sync from Google Calendar.",
                sourceRef = "GOOGLE_CALENDAR"
            )
        }
        return out
    }

    fun parseGoogleClassroomWork(json: String, courseName: String, todayDate: String): List<ExtractedTaskDraft> {
        val arr = JSONObject(json).optJSONArray("courseWork") ?: return emptyList()
        val out = mutableListOf<ExtractedTaskDraft>()
        for (i in 0 until arr.length()) {
            val w = arr.getJSONObject(i)
            val title = w.optString("title", "").trim()
            if (title.isBlank()) continue
            val dd = w.optJSONObject("dueDate")
            val dt = w.optJSONObject("dueTime")
            val dateStr = if (dd != null) {
                "%04d-%02d-%02d".format(dd.optInt("year"), dd.optInt("month"), dd.optInt("day"))
            } else ""
            val timeStr = if (dt != null) {
                "%02d:%02d".format(dt.optInt("hours", 23), dt.optInt("minutes", 59))
            } else ""
            out += ExtractedTaskDraft(
                title = title.take(140),
                description = "$courseName • ${w.optString("description", "").take(150)}",
                category = TaskCategory.ASSIGNMENT.name,
                subject = courseName.take(80),
                deadlineDate = dateStr.ifBlank { todayDate },
                deadlineTime = timeStr,
                estimatedMinutes = 60,
                isFixed = false,
                uncertain = dateStr.isBlank(),
                confidenceNote = "Live sync from Google Classroom.",
                sourceRef = "GOOGLE_CLASSROOM"
            )
        }
        return out
    }

    fun parseGmailMessageMetadata(json: String, todayDate: String): ExtractedTaskDraft? {
        val obj = JSONObject(json)
        val snippet = obj.optString("snippet", "").trim()
        val headers = obj.optJSONObject("payload")?.optJSONArray("headers") ?: JSONArray()
        var subject = ""
        for (i in 0 until headers.length()) {
            val h = headers.getJSONObject(i)
            if (h.optString("name").equals("Subject", ignoreCase = true)) {
                subject = h.optString("value", "")
            }
        }
        val title = subject.ifBlank { snippet.take(80) }.trim()
        if (title.isBlank()) return null
        return ExtractedTaskDraft(
            title = title.take(140),
            description = snippet.take(200),
            category = if (title.contains("exam", true)) TaskCategory.EXAM.name else TaskCategory.ASSIGNMENT.name,
            subject = "",
            deadlineDate = todayDate,
            deadlineTime = "",
            estimatedMinutes = 45,
            isFixed = false,
            uncertain = true,
            confidenceNote = "Detected in Gmail — verify exact deadline date/time.",
            sourceRef = "GMAIL"
        )
    }

    fun parseZoomMeetings(json: String, todayDate: String): List<ExtractedTaskDraft> {
        val arr = JSONObject(json).optJSONArray("meetings") ?: return emptyList()
        val out = mutableListOf<ExtractedTaskDraft>()
        for (i in 0 until arr.length()) {
            val m = arr.getJSONObject(i)
            val topic = m.optString("topic", "").trim()
            if (topic.isBlank()) continue
            val startDt = parseIsoDateTime(m.optString("start_time", ""))
            out += ExtractedTaskDraft(
                title = topic.take(140),
                description = "Zoom meeting (${m.optInt("duration", 60)}m)",
                category = TaskCategory.MEETING.name,
                subject = "",
                deadlineDate = startDt?.toLocalDate()?.toString() ?: todayDate,
                deadlineTime = startDt?.let { "%02d:%02d".format(it.hour, it.minute) }.orEmpty(),
                estimatedMinutes = m.optInt("duration", 60).coerceIn(15, 360),
                isFixed = true,
                uncertain = startDt == null,
                confidenceNote = "Live sync from Zoom.",
                sourceRef = "ZOOM"
            )
        }
        return out
    }

    fun parseNotionPages(json: String, todayDate: String): List<ExtractedTaskDraft> {
        val arr = JSONObject(json).optJSONArray("results") ?: return emptyList()
        val out = mutableListOf<ExtractedTaskDraft>()
        for (i in 0 until arr.length()) {
            val page = arr.getJSONObject(i)
            val props = page.optJSONObject("properties") ?: continue
            var title = ""
            val keys = props.keys()
            while (keys.hasNext()) {
                val p = props.optJSONObject(keys.next()) ?: continue
                if (p.optString("type") == "title") {
                    val tArr = p.optJSONArray("title")
                    if (tArr != null && tArr.length() > 0) {
                        title = tArr.getJSONObject(0).optString("plain_text", "")
                    }
                }
            }
            if (title.isBlank()) continue
            out += ExtractedTaskDraft(
                title = title.take(140),
                description = "Imported from Notion workspace",
                category = TaskCategory.PROJECT.name,
                subject = "",
                deadlineDate = todayDate,
                deadlineTime = "",
                estimatedMinutes = 45,
                isFixed = false,
                uncertain = true,
                confidenceNote = "Notion page imported — confirm deadline if applicable.",
                sourceRef = "NOTION"
            )
        }
        return out
    }

    /**
     * Real Canvas LMS & Moodle Web Services parsers (compatible with any university HTTPS URL).
     */
    fun parseCanvasUpcomingEvents(json: String, todayDate: String): List<ExtractedTaskDraft> {
        val arr = JSONArray(json)
        val out = mutableListOf<ExtractedTaskDraft>()
        for (i in 0 until arr.length()) {
            val ev = arr.getJSONObject(i)
            val title = ev.optString("title", "").trim()
            if (title.isBlank()) continue
            val startDt = parseIsoDateTime(ev.optString("start_at", ""))
            val contextName = ev.optString("context_name", "")
            val isAssignment = ev.optString("type").equals("assignment", ignoreCase = true)
            out += ExtractedTaskDraft(
                title = title.take(140),
                description = "$contextName • ${ev.optString("description", "").replace(Regex("<[^>]*>"), "").take(160)}",
                category = if (isAssignment) TaskCategory.ASSIGNMENT.name else if (title.contains("exam", true)) TaskCategory.EXAM.name else TaskCategory.CLASS.name,
                subject = contextName.take(80),
                deadlineDate = startDt?.toLocalDate()?.toString() ?: todayDate,
                deadlineTime = startDt?.let { "%02d:%02d".format(it.hour, it.minute) }.orEmpty(),
                estimatedMinutes = 60,
                isFixed = !isAssignment,
                uncertain = startDt == null,
                confidenceNote = "Live sync from Canvas LMS.",
                sourceRef = "CANVAS_LMS"
            )
        }
        return out
    }

    fun parseMoodleUpcomingEvents(json: String, todayDate: String): List<ExtractedTaskDraft> {
        val arr = JSONObject(json).optJSONArray("events") ?: return emptyList()
        val out = mutableListOf<ExtractedTaskDraft>()
        for (i in 0 until arr.length()) {
            val ev = arr.getJSONObject(i)
            val name = ev.optString("name", "").trim()
            if (name.isBlank()) continue
            val epoch = ev.optLong("timestart", 0L)
            val ldt = if (epoch > 0L) Instant.ofEpochSecond(epoch).atZone(ZoneId.systemDefault()).toLocalDateTime() else null
            val courseName = ev.optJSONObject("course")?.optString("fullname", "").orEmpty()
            val durMin = (ev.optInt("timeduration", 3600) / 60).coerceIn(30, 240)
            out += ExtractedTaskDraft(
                title = name.take(140),
                description = courseName.ifBlank { ev.optString("description", "").replace(Regex("<[^>]*>"), "").take(160) },
                category = if (name.contains("exam", true) || name.contains("quiz", true)) TaskCategory.EXAM.name else TaskCategory.ASSIGNMENT.name,
                subject = courseName.take(80),
                deadlineDate = ldt?.toLocalDate()?.toString() ?: todayDate,
                deadlineTime = ldt?.let { "%02d:%02d".format(it.hour, it.minute) }.orEmpty(),
                estimatedMinutes = durMin,
                isFixed = name.contains("exam", true),
                uncertain = ldt == null,
                confidenceNote = "Live sync from Moodle LMS.",
                sourceRef = "MOODLE_LMS"
            )
        }
        return out
    }

    private fun httpGet(url: String, bearerToken: String): String {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $bearerToken")
            .header("Accept", "application/json")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Provider API returned HTTP ${resp.code}.")
            }
            return body
        }
    }

    private fun parseIsoDateTime(raw: String): LocalDateTime? {
        val v = raw.trim()
        if (v.isBlank()) return null
        return runCatching {
            OffsetDateTime.parse(v).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
        }.recoverCatching {
            Instant.parse(v).atZone(ZoneId.systemDefault()).toLocalDateTime()
        }.recoverCatching {
            LocalDateTime.parse(v.take(19))
        }.getOrNull()
    }
}
