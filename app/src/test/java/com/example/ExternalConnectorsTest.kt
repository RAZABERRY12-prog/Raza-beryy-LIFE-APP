package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasTestTag
import com.example.data.connectors.ConnectorTokenStore
import com.example.data.connectors.ExternalApiConnectors
import com.example.data.connectors.IcsCalendarConnector
import com.example.data.connectors.OAuthProviderConfig
import com.example.data.model.IntegrationCatalog
import com.example.data.model.IntegrationState
import com.example.data.model.IntegrationStatus
import com.example.data.model.TaskCategory
import com.example.ui.UnifiedScheduleUiState
import com.example.ui.screens.ImportConnectScreen
import com.example.ui.theme.RazaberryTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExternalConnectorsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun icsUrlValidationAndNormalizationWorks() {
        assertTrue(IcsCalendarConnector.validateHttpsFeedUrl("https://portal.university.edu/cal.ics"))
        assertTrue(IcsCalendarConnector.validateHttpsFeedUrl("webcal://canvas.edu/feeds/calendars/user.ics"))
        assertFalse(IcsCalendarConnector.validateHttpsFeedUrl("http://insecure.edu/cal.ics"))
        assertFalse(IcsCalendarConnector.validateHttpsFeedUrl(""))
        assertFalse(IcsCalendarConnector.validateHttpsFeedUrl("https://bad url with spaces.ics"))
        assertEquals(
            "https://canvas.edu/feeds/calendars/user.ics",
            IcsCalendarConnector.normalizeFeedUrl("webcal://canvas.edu/feeds/calendars/user.ics")
        )
    }

    @Test
    fun icsParserHandlesFoldedLinesDatesCategoriesAndSubjects() {
        val sampleIcs = """
            BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            SUMMARY:CS301 Midsem Exam - Operating
             Systems
            DESCRIPTION:Bring calculator\, ID card\; Hall B
            LOCATION:Auditorium 2
            DTSTART:20261224T093000
            DTEND:20261224T113000
            END:VEVENT
            BEGIN:VEVENT
            SUMMARY:MATH204 Assignment 3 Due
            DTSTART;VALUE=DATE:20261228
            END:VEVENT
            END:VCALENDAR
        """.trimIndent()

        val drafts = IcsCalendarConnector.parseIcsContent(sampleIcs, "ICS_FEED", "2026-12-22")
        assertEquals(2, drafts.size)

        val exam = drafts[0]
        assertEquals("CS301 Midsem Exam - OperatingSystems", exam.title)
        assertEquals(TaskCategory.EXAM.name, exam.category)
        assertEquals("CS301", exam.subject)
        assertEquals("2026-12-24", exam.deadlineDate)
        assertEquals("09:30", exam.deadlineTime)
        assertEquals(120, exam.estimatedMinutes)
        assertTrue(exam.isFixed)
        assertFalse(exam.uncertain)
        assertTrue(exam.description.contains("Auditorium 2"))
        assertTrue(exam.description.contains("calculator, ID card; Hall B"))

        val assign = drafts[1]
        assertEquals(TaskCategory.ASSIGNMENT.name, assign.category)
        assertEquals("MATH204", assign.subject)
        assertEquals("2026-12-28", assign.deadlineDate)
        assertEquals("", assign.deadlineTime)
        assertFalse(assign.isFixed)
    }

    @Test
    fun microsoftOutlookAndTeamsParsersFilterCorrectly() {
        val graphJson = """
            {
              "value": [
                {
                  "subject": "Weekly Sprint Sync",
                  "bodyPreview": "Discuss roadmap",
                  "start": {"dateTime": "2026-12-23T10:00:00"},
                  "end": {"dateTime": "2026-12-23T10:45:00"},
                  "location": {"displayName": "Microsoft Teams Meeting"},
                  "isOnlineMeeting": true
                },
                {
                  "subject": "In-person Advisor Chat",
                  "bodyPreview": "Office room 12",
                  "start": {"dateTime": "2026-12-23T14:00:00"},
                  "end": {"dateTime": "2026-12-23T14:30:00"},
                  "isOnlineMeeting": false
                }
              ]
            }
        """.trimIndent()

        val outlookEvents = ExternalApiConnectors.parseMicrosoftGraphEvents(graphJson, "OUTLOOK", "2026-12-22", false)
        assertEquals(2, outlookEvents.size)
        assertEquals(45, outlookEvents[0].estimatedMinutes)
        assertEquals("10:00", outlookEvents[0].deadlineTime)

        val teamsOnly = ExternalApiConnectors.parseMicrosoftGraphEvents(graphJson, "TEAMS", "2026-12-22", true)
        assertEquals(1, teamsOnly.size)
        assertEquals("Weekly Sprint Sync", teamsOnly[0].title)
        assertEquals("TEAMS", teamsOnly[0].sourceRef)

        val mailJson = """
            {
              "value": [
                {"subject": "Lunch coupon", "bodyPreview": "Free coffee today"},
                {"subject": "Final Exam Seating Plan", "bodyPreview": "Please review your room"}
              ]
            }
        """.trimIndent()
        val mailDrafts = ExternalApiConnectors.parseMicrosoftMailMessages(mailJson, "2026-12-22")
        assertEquals(1, mailDrafts.size)
        assertEquals(TaskCategory.EXAM.name, mailDrafts[0].category)
        assertTrue(mailDrafts[0].uncertain)
    }

    @Test
    fun googleZoomNotionCanvasAndMoodleParsersWork() {
        val gCalJson = """
            {"items":[{"summary":"Lab Viva","location":"Lab 3","start":{"dateTime":"2026-12-25T09:00:00Z"},"end":{"dateTime":"2026-12-25T10:30:00Z"}}]}
        """.trimIndent()
        val gCal = ExternalApiConnectors.parseGoogleCalendarEvents(gCalJson, "2026-12-22")
        assertEquals(1, gCal.size)
        assertEquals(90, gCal[0].estimatedMinutes)
        assertEquals("GOOGLE_CALENDAR", gCal[0].sourceRef)

        val cwJson = """
            {"courseWork":[{"title":"ER Diagram Submission","description":"PDF upload","dueDate":{"year":2026,"month":12,"day":29},"dueTime":{"hours":23,"minutes":59}}]}
        """.trimIndent()
        val cw = ExternalApiConnectors.parseGoogleClassroomWork(cwJson, "DBMS", "2026-12-22")
        assertEquals(1, cw.size)
        assertEquals("2026-12-29", cw[0].deadlineDate)
        assertEquals("23:59", cw[0].deadlineTime)
        assertEquals("DBMS", cw[0].subject)

        val gmailJson = """
            {"snippet":"Assignment 4 due Friday","payload":{"headers":[{"name":"Subject","value":"Algorithms Assignment 4"}]}}
        """.trimIndent()
        val gmail = ExternalApiConnectors.parseGmailMessageMetadata(gmailJson, "2026-12-22")
        assertNotNull(gmail)
        assertEquals("Algorithms Assignment 4", gmail?.title)

        val zoomJson = """
            {"meetings":[{"topic":"Thesis Review","start_time":"2026-12-26T15:00:00Z","duration":60}]}
        """.trimIndent()
        val zoom = ExternalApiConnectors.parseZoomMeetings(zoomJson, "2026-12-22")
        assertEquals(1, zoom.size)
        assertEquals("ZOOM", zoom[0].sourceRef)

        val notionJson = """
            {"results":[{"properties":{"Name":{"type":"title","title":[{"plain_text":"Capstone Architecture"}]}}}]}
        """.trimIndent()
        val notion = ExternalApiConnectors.parseNotionPages(notionJson, "2026-12-22")
        assertEquals(1, notion.size)
        assertEquals("Capstone Architecture", notion[0].title)

        val canvasJson = """
            [{"title":"Canvas Quiz 2","type":"assignment","context_name":"AI101","start_at":"2026-12-27T18:00:00Z","description":"<p>Chapters 1-3</p>"}]
        """.trimIndent()
        val canvas = ExternalApiConnectors.parseCanvasUpcomingEvents(canvasJson, "2026-12-22")
        assertEquals(1, canvas.size)
        assertEquals("CANVAS_LMS", canvas[0].sourceRef)
        assertFalse(canvas[0].description.contains("<p>"))

        val moodleJson = """
            {"events":[{"name":"Midterm Exam","timestart":1798300800,"timeduration":5400,"course":{"fullname":"Networks"}}]}
        """.trimIndent()
        val moodle = ExternalApiConnectors.parseMoodleUpcomingEvents(moodleJson, "2026-12-22")
        assertEquals(1, moodle.size)
        assertEquals(TaskCategory.EXAM.name, moodle[0].category)
        assertEquals(90, moodle[0].estimatedMinutes)
    }

    @Test
    fun oauthPkceAuthorizeUrlContainsRequiredParameters() {
        val cfg = OAuthProviderConfig(
            providerKey = "microsoft_outlook",
            displayName = "Microsoft Outlook",
            clientId = "demo-public-client-id",
            authorizeEndpoint = "https://login.microsoftonline.com/common/oauth2/v2.0/authorize",
            tokenEndpoint = "https://login.microsoftonline.com/common/oauth2/v2.0/token",
            scopes = "openid Calendars.Read",
            secretNameHint = "MICROSOFT_CLIENT_ID"
        )
        val (state, verifier, challenge) = ConnectorTokenStore.generatePkcePair()
        assertTrue(state.length >= 16)
        assertTrue(verifier.length >= 32)
        assertTrue(challenge.length >= 32)

        val url = ExternalApiConnectors.buildAuthorizeUrl(cfg, state, challenge)
        assertTrue(url.contains("client_id=demo-public-client-id"))
        assertTrue(url.contains("code_challenge_method=S256"))
        assertTrue(url.contains("redirect_uri=razaberry%3A%2F%2Foauth%2Fcallback"))
        assertTrue(url.contains("state="))
        assertTrue(url.contains("code_challenge="))
    }

    @Test
    fun importConnectScreenRendersLiveIcsCardAndTriggersCallbacks() {
        var syncedUrl = ""
        var oauthProvider = ""
        val integrations = IntegrationCatalog.providers.map { entry ->
            IntegrationState(
                id = entry.providerKey,
                userId = "u1",
                providerKey = entry.providerKey,
                displayName = entry.displayName,
                status = entry.defaultStatus.name,
                authMethod = entry.authMethod,
                statusDetail = entry.honestNote
            )
        }
        composeRule.setContent {
            RazaberryTheme(darkTheme = true) {
                ImportConnectScreen(
                    state = UnifiedScheduleUiState(integrations = integrations),
                    selectedDate = "2026-12-22",
                    onExtractText = { _, _, _ -> },
                    onExtractDocumentUri = { _, _, _ -> },
                    onConfirmDraft = { _, _ -> },
                    onConfirmAllValid = {},
                    onDismissDraft = {},
                    onClearPendingShared = {},
                    onUseAlternative = {},
                    onDisconnectIntegration = {},
                    onSyncIcsUrl = { url, _ -> syncedUrl = url },
                    onStartOAuthConnect = { p -> oauthProvider = p }
                )
            }
        }

        composeRule.onNodeWithTag("import_connect_screen")
            .performScrollToNode(hasTestTag("ics_feed_url_input"))
        composeRule.onNodeWithTag("ics_feed_url_input")
            .performTextInput("https://portal.university.edu/timetable.ics")
        composeRule.onNodeWithTag("sync_ics_feed_button").performClick()
        assertEquals("https://portal.university.edu/timetable.ics", syncedUrl)

        composeRule.onNodeWithTag("import_connect_screen")
            .performScrollToNode(hasTestTag("connect_microsoft_outlook"))
        composeRule.onNodeWithTag("connect_microsoft_outlook").assertIsDisplayed().performClick()
        assertEquals("microsoft_outlook", oauthProvider)
    }

    @Test
    fun malformedUrlsAndEmptyIcsAreHandledSafely() {
        assertFalse(IcsCalendarConnector.validateHttpsFeedUrl("https://!!!"))
        assertFalse(IcsCalendarConnector.validateHttpsFeedUrl("https://localhost/feed.ics"))
        assertFalse(IcsCalendarConnector.validateHttpsFeedUrl("ftp://portal.university.edu/cal.ics"))
        assertFalse(IcsCalendarConnector.validateHttpsFeedUrl("https://"))

        assertTrue(IcsCalendarConnector.parseIcsContent("", "ICS_FILE", "2026-12-22").isEmpty())
        assertTrue(IcsCalendarConnector.parseIcsContent("not a valid calendar", "ICS_FILE", "2026-12-22").isEmpty())
        assertTrue(
            IcsCalendarConnector.parseIcsContent(
                "BEGIN:VCALENDAR\nBEGIN:VEVENT\nDTSTART:20261224T090000\nEND:VEVENT\nEND:VCALENDAR",
                "ICS_FILE",
                "2026-12-22"
            ).isEmpty()
        )
    }

    @Test
    fun placeholderBuildConfigClientIdsResolveToBlank() {
        val ms = ExternalApiConnectors.getOAuthConfig("microsoft_outlook")
        val google = ExternalApiConnectors.getOAuthConfig("google_calendar")
        val zoom = ExternalApiConnectors.getOAuthConfig("zoom")
        val notion = ExternalApiConnectors.getOAuthConfig("notion")
        assertNotNull(ms)
        assertNotNull(google)
        assertNotNull(zoom)
        assertNotNull(notion)
        // In unconfigured builds .env.example placeholders must sanitize to "" so no fake OAuth launches
        assertEquals("", ms?.clientId)
        assertEquals("", google?.clientId)
        assertEquals("", zoom?.clientId)
        assertEquals("", notion?.clientId)
    }
}
