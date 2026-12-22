package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.LifeOsFormulas
import com.example.data.model.CommunityPost
import com.example.data.model.FriendRequest
import com.example.data.model.Friendship
import com.example.data.model.PostVisibility
import com.example.data.model.PublicProfile
import com.example.data.model.SharedActivity
import com.example.ui.LifeOsUiState
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.FriendAccentBlue
import com.example.ui.theme.GreenStatus
import com.example.ui.theme.MintSuccess
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun FriendsConnectScreen(
    state: LifeOsUiState,
    onSendRequest: (PublicProfile) -> Unit,
    onRespondRequest: (FriendRequest, Boolean) -> Unit,
    onRemoveFriend: (Friendship) -> Unit,
    onSelectCompareFriend: (String) -> Unit,
    onUpdatePrivacy: (Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, String, Boolean) -> Unit,
    onProposeActivity: (String, String, String, Int, Int, String, String, String) -> Unit,
    onRespondSharedActivity: (SharedActivity, Boolean) -> Unit,
    onToast: (String) -> Unit,
    extraGroupsSlot: (@Composable () -> Unit)? = null
) {
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableStateOf("Connect & Compare") }
    var searchQuery by remember { mutableStateOf("") }
    var compareHorizon by remember { mutableStateOf("Daily") }
    var friendScheduleFilter by remember { mutableStateOf("ALL") } // ALL, ACADEMIC, WORKOUT

    var actTitle by remember { mutableStateOf("") }
    var actType by remember { mutableStateOf("Group Study") }
    var actLocation by remember { mutableStateOf("CIT Library") }
    var actStartMin by remember { mutableStateOf("18:30") }
    var actEndMin by remember { mutableStateOf("19:30") }

    val myUid = state.profile.userId
    val inviteUrl = "razaberry.app/invite/${state.profile.razaberryId}"

    val myPub = state.publicProfile ?: PublicProfile(userId = myUid)
    var shareAcademic by remember(myPub) { mutableStateOf(myPub.shareAcademic) }
    var shareWorkout by remember(myPub) { mutableStateOf(myPub.shareWorkout) }
    var shareStudy by remember(myPub) { mutableStateOf(myPub.shareStudy) }
    var shareExams by remember(myPub) { mutableStateOf(myPub.shareExams) }
    var shareFreeTime by remember(myPub) { mutableStateOf(myPub.shareFreeTime) }
    var shareBusyOnly by remember(myPub) { mutableStateOf(myPub.shareBusyOnly) }
    var shareMeals by remember(myPub) { mutableStateOf(myPub.shareMeals) }
    var sharingEnabled by remember(myPub) { mutableStateOf(myPub.sharingEnabled) }
    var sharedDaysSet by remember(myPub) {
        mutableStateOf(
            myPub.sharedDays.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
                .ifEmpty { setOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") }
        )
    }
    var connectNotificationsEnabled by remember(myPub) { mutableStateOf(myPub.connectNotificationsEnabled) }

    val normalizedQuery = remember(searchQuery) {
        searchQuery.trim()
            .substringAfter("razaberry.app/invite/", searchQuery.trim())
            .substringAfterLast("/", searchQuery.trim())
            .trim()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Connect & Compare", "Shared Activities", "Privacy").forEach { t ->
                FilterChip(
                    selected = selectedTab == t,
                    onClick = { selectedTab = t },
                    label = { Text(t) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                )
            }
        }

        when (selectedTab) {
            "Connect & Compare" -> {
                SectionCard(
                    title = "RAZABERRY CONNECT",
                    subtitle = "Invite friends via code/link or search real registered accounts (never exposes HER or journals)",
                    icon = Icons.Default.Group,
                    accentColor = FriendAccentBlue
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Your ID: ${state.profile.razaberryId}", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
                                Text(inviteUrl, style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(inviteUrl))
                                    onToast("Invite link copied: $inviteUrl")
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                                Spacer(Modifier.width(4.dp))
                                Text("Copy")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Username, USER-... ID, or invite link") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    val exactInviteMatch = remember(normalizedQuery, state.publicProfiles, state.connectedFriendUids) {
                        if (normalizedQuery.isBlank()) null
                        else state.publicProfiles.firstOrNull { p ->
                            p.userId != myUid &&
                                p.userId !in state.connectedFriendUids &&
                                (p.razaberryId.equals(normalizedQuery, true) || p.username.equals(normalizedQuery, true))
                        }
                    }
                    if (exactInviteMatch != null) {
                        Spacer(Modifier.height(6.dp))
                        Button(
                            onClick = { onSendRequest(exactInviteMatch); searchQuery = "" },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text("Add ${exactInviteMatch.displayName} by Invite Code (${exactInviteMatch.razaberryId})")
                        }
                    }
                    val matches = remember(normalizedQuery, state.publicProfiles, state.connectedFriendUids) {
                        state.publicProfiles.filter { p ->
                            p.userId != myUid &&
                                p.userId !in state.connectedFriendUids &&
                                (normalizedQuery.isBlank() ||
                                    p.username.contains(normalizedQuery, true) ||
                                    p.razaberryId.contains(normalizedQuery, true) ||
                                    p.displayName.contains(normalizedQuery, true))
                        }.take(5)
                    }
                    if (matches.isEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("No other registered accounts match yet. Share your invite link to connect with friends.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        matches.forEach { target ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(target.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text("@${target.username} • ${target.razaberryId}", style = MaterialTheme.typography.bodySmall)
                                }
                                Button(onClick = { onSendRequest(target) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Icon(Icons.Default.PersonAdd, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Connect")
                                }
                            }
                        }
                    }
                }

                // Connect Notifications Summary
                val pending = state.friendRequests.filter { it.status == "PENDING" }
                val pendingActs = state.sharedActivities.filter { it.status == "PROPOSED" }
                val upcomingConfirmedActs = state.sharedActivities.filter { it.status == "CONFIRMED" }
                if (pending.isNotEmpty() || pendingActs.isNotEmpty() || state.friendships.isNotEmpty()) {
                    SectionCard(
                        title = "Connect Notifications & Sync Feed",
                        subtitle = "${pending.size} friend requests • ${pendingActs.size} activity proposals • ${upcomingConfirmedActs.size} confirmed sessions"
                    ) {
                        if (!connectNotificationsEnabled) {
                            Text("Connect notifications are muted in Privacy controls.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            pending.forEach { req ->
                                val incoming = req.toUid == myUid
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (incoming) "Incoming request from ${req.fromName} (${req.fromRazaberryId})"
                                        else "Pending sent to ${req.toName} (${req.toRazaberryId})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (incoming) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Button(onClick = { onRespondRequest(req, true) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Accept") }
                                            OutlinedButton(onClick = { onRespondRequest(req, false) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reject") }
                                        }
                                    } else {
                                        OutlinedButton(onClick = { onRespondRequest(req, false) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
                                    }
                                }
                            }
                            pendingActs.take(3).forEach { act ->
                                Text(
                                    "• Shared invite: ${act.title} (${act.date} ${LifeOsFormulas.formatMinutes(act.startMinutes)}) — awaiting approval",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrightAmber
                                )
                            }
                            upcomingConfirmedActs.take(2).forEach { act ->
                                Text(
                                    "• Confirmed session: ${act.title} (${act.date} ${LifeOsFormulas.formatMinutes(act.startMinutes)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MintSuccess
                                )
                            }
                        }
                    }
                }

                // Connected Friends List with 4 per-friend buttons
                if (state.friendships.isNotEmpty()) {
                    SectionCard("Connected Friends (${state.friendships.size})", "Tap any friend action to filter schedules or find mutual free slots") {
                        state.friendships.forEach { f ->
                            val fUid = if (f.uidA == myUid) f.uidB else f.uidA
                            val fName = if (f.uidA == myUid) f.userBName else f.userAName
                            val fId = if (f.uidA == myUid) f.userBRazaberryId else f.userARazaberryId
                            val fPub = state.publicProfiles.firstOrNull { it.userId == fUid }
                            val fSched = state.friendSharedSchedules.firstOrNull { it.userId == fUid }
                            val fUpcomingCount = state.sharedActivities.count {
                                it.status == "CONFIRMED" && (it.creatorUid == fUid || it.partnerUid == fUid)
                            }
                            val initials = fName.split(" ").filter { it.isNotBlank() }.take(2)
                                .joinToString("") { it.first().uppercase() }.ifBlank { "FR" }

                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                border = BorderStroke(1.dp, FriendAccentBlue.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Surface(
                                            color = FriendAccentBlue.copy(alpha = 0.2f),
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(
                                                initials,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = FriendAccentBlue,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(fName, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "@${fPub?.username ?: "friend"} • $fId • ${fSched?.doingNow ?: fPub?.doingNow ?: "Connected"}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            Text(
                                                "Shared blocks: ${fSched?.blocks?.size ?: 0} • Upcoming shared: $fUpcomingCount",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = FriendAccentBlue
                                            )
                                        }
                                    }
                                    androidx.compose.foundation.layout.FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                onSelectCompareFriend(fUid)
                                                friendScheduleFilter = "ACADEMIC"
                                                compareHorizon = "Daily"
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) { Text("View Academic Schedule") }
                                        OutlinedButton(
                                            onClick = {
                                                onSelectCompareFriend(fUid)
                                                friendScheduleFilter = "WORKOUT"
                                                compareHorizon = "Daily"
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) { Text("View Workout Schedule") }
                                        OutlinedButton(
                                            onClick = {
                                                onSelectCompareFriend(fUid)
                                                friendScheduleFilter = "ALL"
                                                compareHorizon = "Daily"
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) { Text("Compare Schedules") }
                                        Button(
                                            onClick = {
                                                onSelectCompareFriend(fUid)
                                                val fBlocks = fSched?.blocks.orEmpty()
                                                val firstMutualHr = (7..21).firstOrNull { hr ->
                                                    val s = hr * 60
                                                    val e = s + 60
                                                    val uBusy = state.todayBlocks.any { it.category != "Break" && it.startMinutes < e && it.endMinutes > s }
                                                    val frBusy = fBlocks.any { b ->
                                                        val bs = (b["startMinutes"] as? Number)?.toInt() ?: 0
                                                        val be = (b["endMinutes"] as? Number)?.toInt() ?: 0
                                                        val cat = b["category"]?.toString() ?: ""
                                                        cat != "Break" && bs < e && be > s
                                                    }
                                                    !uBusy && !frBusy
                                                }
                                                if (firstMutualHr != null) {
                                                    actStartMin = LifeOsFormulas.formatMinutes(firstMutualHr * 60)
                                                    actEndMin = LifeOsFormulas.formatMinutes(firstMutualHr * 60 + 60)
                                                }
                                                selectedTab = "Shared Activities"
                                                onToast("Mutual free slot prefilled for $fName")
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) { Text("Find Common Free Time") }
                                    }
                                }
                            }
                        }
                    }
                }

                // Side-by-Side Synchronised Timeline
                SectionCard(
                    title = "Compare Schedules Side-by-Side",
                    subtitle = "You in #F97316 Orange vs Friend in #3B82F6 Blue + Live 'Now' Line",
                    icon = Icons.AutoMirrored.Filled.CompareArrows
                ) {
                    if (state.friendships.isEmpty()) {
                        Text("Accept or send a friend request first to compare schedules side-by-side.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.friendships.forEach { f ->
                                val fUid = if (f.uidA == myUid) f.uidB else f.uidA
                                val fName = if (f.uidA == myUid) f.userBName else f.userAName
                                FilterChip(
                                    selected = state.selectedFriendCompareUid == fUid,
                                    onClick = { onSelectCompareFriend(fUid) },
                                    label = { Text(fName) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Daily", "Weekly", "Monthly").forEach { h ->
                                FilterChip(
                                    selected = compareHorizon == h,
                                    onClick = { compareHorizon = h },
                                    label = { Text(h) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ALL" to "All Blocks", "ACADEMIC" to "Academic Only", "WORKOUT" to "Workout Only").forEach { (k, lbl) ->
                                FilterChip(
                                    selected = friendScheduleFilter == k,
                                    onClick = { friendScheduleFilter = k },
                                    label = { Text(lbl) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))

                        val selectedFriendUid = state.selectedFriendCompareUid
                        val selectedFriendSched = state.friendSharedSchedules.firstOrNull { it.userId == selectedFriendUid }
                        val selectedFriendship = state.friendships.firstOrNull { it.uidA == selectedFriendUid || it.uidB == selectedFriendUid }
                        val rawFriendBlocks = selectedFriendSched?.blocks.orEmpty()

                        val filteredUserBlocks = state.todayBlocks.filter { b ->
                            when (friendScheduleFilter) {
                                "ACADEMIC" -> b.category in setOf("College", "Study", "Tech", "Exams")
                                "WORKOUT" -> b.category == "Workout"
                                else -> true
                            }
                        }
                        val filteredFriendBlocks = rawFriendBlocks.filter { b ->
                            val cat = b["category"]?.toString().orEmpty()
                            when (friendScheduleFilter) {
                                "ACADEMIC" -> cat in setOf("College", "Study", "Tech", "Exams")
                                "WORKOUT" -> cat == "Workout"
                                else -> true
                            }
                        }

                        val mutualFreeHours = remember(state.todayBlocks, rawFriendBlocks) {
                            (7..21).filter { hr ->
                                val s = hr * 60
                                val e = s + 60
                                val userBusy = state.todayBlocks.any { it.category != "Break" && it.startMinutes < e && it.endMinutes > s }
                                val friendBusy = rawFriendBlocks.any { b ->
                                    val bs = (b["startMinutes"] as? Number)?.toInt() ?: 0
                                    val be = (b["endMinutes"] as? Number)?.toInt() ?: 0
                                    val bCat = b["category"]?.toString() ?: ""
                                    bCat != "Break" && bs < e && be > s
                                }
                                !userBusy && !friendBusy
                            }
                        }

                        if (mutualFreeHours.isNotEmpty()) {
                            StatusPill(
                                "Mutual Free Time: " + mutualFreeHours.take(4).joinToString(", ") { LifeOsFormulas.formatMinutes(it * 60) },
                                GreenStatus
                            )
                            Spacer(Modifier.height(8.dp))
                        }

                        when (compareHorizon) {
                            "Daily" -> {
                                val nowTime = LocalTime.now()
                                val nowMinutes = nowTime.hour * 60 + nowTime.minute
                                val userBefore = filteredUserBlocks.filter { it.endMinutes <= nowMinutes }
                                    .map { "${LifeOsFormulas.formatMinutes(it.startMinutes)}–${LifeOsFormulas.formatMinutes(it.endMinutes)}: ${it.title}" }
                                val userUpcoming = filteredUserBlocks.filter { it.endMinutes > nowMinutes }
                                    .map { "${LifeOsFormulas.formatMinutes(it.startMinutes)}–${LifeOsFormulas.formatMinutes(it.endMinutes)}: ${it.title}" }

                                val friendBefore = filteredFriendBlocks.filter { ((it["endMinutes"] as? Number)?.toInt() ?: 0) <= nowMinutes }
                                    .map { b ->
                                        val s = (b["startMinutes"] as? Number)?.toInt() ?: 0
                                        val e = (b["endMinutes"] as? Number)?.toInt() ?: 0
                                        "${LifeOsFormulas.formatMinutes(s)}–${LifeOsFormulas.formatMinutes(e)}: ${b["title"] ?: "Busy"}"
                                    }
                                val friendUpcoming = filteredFriendBlocks.filter { ((it["endMinutes"] as? Number)?.toInt() ?: 0) > nowMinutes }
                                    .map { b ->
                                        val s = (b["startMinutes"] as? Number)?.toInt() ?: 0
                                        val e = (b["endMinutes"] as? Number)?.toInt() ?: 0
                                        "${LifeOsFormulas.formatMinutes(s)}–${LifeOsFormulas.formatMinutes(e)}: ${b["title"] ?: "Busy"}"
                                    }

                                val renderComparisonPair: @Composable (List<String>, List<String>) -> Unit = { uItems, fItems ->
                                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                        if (maxWidth >= 560.dp) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                CompareScheduleColumn("You (${state.profile.displayName})", BrightAmber, uItems, Modifier.weight(1f))
                                                CompareScheduleColumn("Friend (${selectedFriendSched?.doingNow ?: "Connected"})", FriendAccentBlue, fItems, Modifier.weight(1f))
                                            }
                                        } else {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                CompareScheduleColumn("You (${state.profile.displayName})", BrightAmber, uItems, Modifier.fillMaxWidth())
                                                CompareScheduleColumn("Friend (${selectedFriendSched?.doingNow ?: "Connected"})", FriendAccentBlue, fItems, Modifier.fillMaxWidth())
                                            }
                                        }
                                    }
                                }

                                Text("Earlier Today", style = MaterialTheme.typography.labelLarge)
                                renderComparisonPair(userBefore, friendBefore)

                                // Explicit Chronological Live "Now" Line
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HorizontalDivider(modifier = Modifier.weight(1f), thickness = 2.dp, color = MintSuccess)
                                    StatusPill("LIVE NOW • ${LifeOsFormulas.formatMinutes(nowMinutes)}", MintSuccess)
                                    HorizontalDivider(modifier = Modifier.weight(1f), thickness = 2.dp, color = MintSuccess)
                                }

                                Text("Current & Upcoming Today", style = MaterialTheme.typography.labelLarge)
                                renderComparisonPair(userUpcoming, friendUpcoming)
                            }

                            "Weekly" -> {
                                val weekDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                                val allowed = sharedDaysSet
                                Text("Weekly Sync Overview (${allowed.size} active shared days)", style = MaterialTheme.typography.titleSmall, color = BrightAmber)
                                weekDays.forEach { d ->
                                    val isSharedDay = d in allowed
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "$d • Your blocks: ${filteredUserBlocks.size} | Friend: ${filteredFriendBlocks.size}",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f)
                                            )
                                            StatusPill(
                                                if (isSharedDay) "Synced (${mutualFreeHours.size}h free)" else "Day Hidden",
                                                if (isSharedDay) FriendAccentBlue else MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                }
                            }

                            else -> {
                                val confirmedActs = state.sharedActivities.filter { it.status == "CONFIRMED" }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Monthly Alignment Summary", style = MaterialTheme.typography.titleSmall, color = FriendAccentBlue)
                                        Text("• Confirmed Shared Sessions: ${confirmedActs.size}", style = MaterialTheme.typography.bodySmall)
                                        Text("• Weekly Consistency (You): ${(state.weeklyConsistency * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                                        Text("• Avg Mutual Free Hours/Day: ${mutualFreeHours.size}h (${mutualFreeHours.take(3).joinToString { LifeOsFormulas.formatMinutes(it * 60) }})", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        if (selectedFriendship != null) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { onRemoveFriend(selectedFriendship) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("Disconnect & Revoke Access")
                            }
                        }
                    }
                }
            }

            "Shared Activities" -> {
                SectionCard("Propose Shared Activity", "Mutual approval required before adding to either timetable") {
                    if (state.friendships.isEmpty()) {
                        Text("Connect with a friend first to propose group study, coding, workouts, or reading.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf("Group Study", "Coding Practice", "Project Work", "Joint Workout", "Revision", "Reading").forEach { t ->
                                FilterChip(selected = actType == t, onClick = { actType = t }, label = { Text(t) }, modifier = Modifier.heightIn(min = 48.dp))
                            }
                        }
                        OutlinedTextField(value = actTitle, onValueChange = { actTitle = it }, label = { Text("Session Name") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = actLocation, onValueChange = { actLocation = it }, label = { Text("Location (Optional)") }, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = actStartMin, onValueChange = { actStartMin = it }, label = { Text("Start (HH:mm)") }, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = actEndMin, onValueChange = { actEndMin = it }, label = { Text("End (HH:mm)") }, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        val partnerUid = state.selectedFriendCompareUid ?: state.connectedFriendUids.firstOrNull().orEmpty()
                        Button(
                            onClick = {
                                if (actTitle.isNotBlank() && partnerUid.isNotBlank()) {
                                    onProposeActivity(
                                        actTitle,
                                        actType,
                                        state.selectedDate,
                                        parseHHmm(actStartMin, 18 * 60 + 30),
                                        parseHHmm(actEndMin, 19 * 60 + 30),
                                        "Mutual $actType session",
                                        actLocation,
                                        partnerUid
                                    )
                                    actTitle = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text("Send Shared Activity Proposal") }
                    }
                }

                SectionCard("Shared Activity Invites & Confirmed Sessions", "${state.sharedActivities.size} sessions") {
                    if (state.sharedActivities.isEmpty()) {
                        Text("No shared activity proposals yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        state.sharedActivities.forEach { act ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${act.title} (${act.activityType})", style = MaterialTheme.typography.titleSmall)
                                        StatusPill(act.status, if (act.status == "CONFIRMED") GreenStatus else BrightAmber)
                                    }
                                    Text("${act.date} • ${LifeOsFormulas.formatMinutes(act.startMinutes)}–${LifeOsFormulas.formatMinutes(act.endMinutes)} • ${act.location}", style = MaterialTheme.typography.bodySmall)
                                    if (act.status == "PROPOSED") {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (act.partnerUid == myUid && !act.partnerApproved) {
                                                Button(onClick = { onRespondSharedActivity(act, true) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                                    Text("Approve & Add")
                                                }
                                            }
                                            OutlinedButton(onClick = { onRespondSharedActivity(act, false) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                                Text(if (act.creatorUid == myUid) "Cancel" else "Decline")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                SectionCard("Granular Sharing & Privacy Controls", "HER menstrual data, journals & private notes are NEVER shared", icon = Icons.Default.Lock) {
                    PrivacySwitch("Temporarily Disable All Schedule Sharing", !sharingEnabled) { sharingEnabled = !it }
                    PrivacySwitch("Share College Timetable", shareAcademic) { shareAcademic = it }
                    PrivacySwitch("Share Study Sessions", shareStudy) { shareStudy = it }
                    PrivacySwitch("Share Exam Dates", shareExams) { shareExams = it }
                    PrivacySwitch("Share Workout Plan", shareWorkout) { shareWorkout = it }
                    PrivacySwitch("Share Meals & Breaks", shareMeals) { shareMeals = it }
                    PrivacySwitch("Share Free Time Windows", shareFreeTime) { shareFreeTime = it }
                    PrivacySwitch("Show Only BUSY (Hide Titles)", shareBusyOnly) { shareBusyOnly = it }
                    PrivacySwitch("Connect Activity Notifications", connectNotificationsEnabled) { connectNotificationsEnabled = it }
                    Spacer(Modifier.height(6.dp))
                    Text("Share Selected Days Only:", style = MaterialTheme.typography.labelLarge)
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { d ->
                            val selected = d in sharedDaysSet
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    sharedDaysSet = if (selected && sharedDaysSet.size > 1) sharedDaysSet - d else sharedDaysSet + d
                                },
                                label = { Text(d) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            onUpdatePrivacy(
                                shareAcademic,
                                shareWorkout,
                                shareStudy,
                                shareExams,
                                shareFreeTime,
                                shareBusyOnly,
                                shareMeals,
                                sharingEnabled,
                                sharedDaysSet.joinToString(","),
                                connectNotificationsEnabled
                            )
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text("Save Privacy Controls") }
                }
            }
        }
        extraGroupsSlot?.invoke()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    state: LifeOsUiState,
    onPublishPost: (PostVisibility, String, String, String) -> Unit,
    onReact: (CommunityPost, String) -> Unit
) {
    var visibility by remember { mutableStateOf(state.selectedPostVisibility) }
    var statusTitle by remember { mutableStateOf("Daily Deep Work Block") }
    var doingNow by remember { mutableStateOf("Studying CSE Foundations right now") }
    var milestoneNote by remember { mutableStateOf("") }
    var scopeFilter by remember { mutableStateOf("Global") } // Global vs Friends
    var timeFilter by remember { mutableStateOf("All-Time") } // Daily, Weekly, All-Time

    val leaderboard = remember(state.publicProfiles, state.connectedFriendUids, scopeFilter, timeFilter) {
        val pool = if (scopeFilter == "Friends") {
            state.publicProfiles.filter { it.userId == state.profile.userId || it.userId in state.connectedFriendUids }
        } else {
            state.publicProfiles
        }
        pool.sortedByDescending {
            when (timeFilter) {
                "Daily" -> it.streakDays * 30 + (it.xpTotal % 200)
                "Weekly" -> it.streakDays * 50 + (it.xpTotal / 2)
                else -> it.xpTotal
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionCard("Live Leaderboard", "XP is earned exclusively from verified task/habit completions", icon = Icons.Default.Leaderboard) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Friends", "Global").forEach { s ->
                    FilterChip(selected = scopeFilter == s, onClick = { scopeFilter = s }, label = { Text(s) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Daily", "Weekly", "All-Time").forEach { t ->
                    FilterChip(selected = timeFilter == t, onClick = { timeFilter = t }, label = { Text(t) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            leaderboard.take(10).forEachIndexed { idx, p ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("#${idx + 1} ${p.displayName} (@${p.username})", style = MaterialTheme.typography.bodyMedium)
                    Text("${p.xpTotal} XP • ${p.streakDays}d", style = MaterialTheme.typography.labelLarge, color = BrightAmber)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        SectionCard("Share Progress Status", "Control audience: Public / Friends / Private") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PostVisibility.entries.forEach { v ->
                    FilterChip(selected = visibility == v, onClick = { visibility = v }, label = { Text(v.label) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                }
            }
            OutlinedTextField(value = doingNow, onValueChange = { doingNow = it }, label = { Text("Currently Doing") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = statusTitle, onValueChange = { statusTitle = it }, label = { Text("Milestone / Activity") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = milestoneNote, onValueChange = { milestoneNote = it }, label = { Text("Honest reflection note") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    onPublishPost(visibility, statusTitle, doingNow, milestoneNote)
                    milestoneNote = ""
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Post (${visibility.label})")
            }
        }

        SectionCard("Community & Friend Feed", "${state.communityPosts.size} posts") {
            if (state.communityPosts.isEmpty()) {
                Text("No community posts visible yet. Share your first milestone above!", style = MaterialTheme.typography.bodySmall)
            } else {
                state.communityPosts.forEach { post ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${post.authorName} • ${post.visibility}", style = MaterialTheme.typography.titleSmall)
                                Text("${post.xpTotal} XP • ${post.streakDays}d", style = MaterialTheme.typography.labelMedium, color = BrightAmber)
                            }
                            Text(post.doingNow, style = MaterialTheme.typography.bodyMedium, color = MintSuccess)
                            if (post.activityTitle.isNotBlank() || post.milestoneNote.isNotBlank()) {
                                Text("${post.activityTitle}: ${post.milestoneNote}", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onReact(post, "fireCount") }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("🔥 ${post.fireCount}")
                                }
                                OutlinedButton(onClick = { onReact(post, "clapCount") }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("👏 ${post.clapCount}")
                                }
                                OutlinedButton(onClick = { onReact(post, "muscleCount") }, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text("💪 ${post.muscleCount}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareScheduleColumn(
    header: String,
    accent: androidx.compose.ui.graphics.Color,
    items: List<String>,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.1f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(header, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = accent)
            if (items.isEmpty()) {
                Text("No shared blocks visible", style = MaterialTheme.typography.bodySmall)
            } else {
                items.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun PrivacySwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun parseHHmm(raw: String, fallback: Int): Int {
    val parts = raw.trim().split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: return fallback
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
    return (h.coerceIn(0, 23) * 60) + m.coerceIn(0, 59)
}
