package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BlockedUser
import com.example.data.model.ConnectGroup
import com.example.ui.theme.BrightAmber
import com.example.ui.theme.FriendAccentBlue
import com.example.ui.theme.MintSuccess

@Composable
fun ConnectGroupsSection(
    myUid: String,
    groups: List<ConnectGroup>,
    blockedUsers: List<BlockedUser>,
    onCreateGroup: (String, String, String) -> Unit,
    onPostDiscussion: (ConnectGroup, String) -> Unit,
    onLeaveGroup: (ConnectGroup) -> Unit,
    onReportTarget: (String, String, String) -> Unit,
    onBlockUser: (String, String, String) -> Unit,
    onUnblockUser: (BlockedUser) -> Unit = {}
) {
    var groupName by remember { mutableStateOf("") }
    var groupType by remember { mutableStateOf("STUDY_GROUP") }
    var groupDesc by remember { mutableStateOf("") }
    val discussionDrafts = remember { mutableStateMapOf<String, String>() }
    var blockUidInput by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.testTag("connect_groups_section")) {
        SectionCard(
            title = "Private Study Groups & Challenges",
            subtitle = "Zero Finance, Vault, HER, or Journal data is ever shared inside groups",
            icon = Icons.Default.Groups,
            accentColor = FriendAccentBlue
        ) {
            OutlinedTextField(
                value = groupName,
                onValueChange = { groupName = it },
                label = { Text("New Group / Challenge Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("STUDY_GROUP", "PROJECT", "CHALLENGE", "EVENT").forEach { t ->
                    FilterChip(selected = groupType == t, onClick = { groupType = t }, label = { Text(t.replace('_', ' ')) }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
            OutlinedTextField(
                value = groupDesc,
                onValueChange = { groupDesc = it },
                label = { Text("Description / Schedule note") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (groupName.isNotBlank()) {
                        onCreateGroup(groupName.trim(), groupType, groupDesc.trim())
                        groupName = ""
                        groupDesc = ""
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Create Private Group") }

            Spacer(Modifier.height(8.dp))
            if (groups.isEmpty()) {
                Text("You have not joined any Connect groups yet.", style = MaterialTheme.typography.bodySmall)
            } else {
                groups.forEach { g ->
                    val role = if (g.adminUid == myUid) "Admin" else "Member"
                    Surface(
                        border = BorderStroke(1.dp, FriendAccentBlue.copy(alpha = 0.45f)),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(g.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${g.groupType.replace('_', ' ')} • ${g.memberUids.size} member(s) • Code: ${g.inviteCode}", style = MaterialTheme.typography.labelSmall)
                                }
                                StatusPill(role, if (role == "Admin") BrightAmber else MintSuccess)
                            }
                            if (g.description.isNotBlank()) Text(g.description, style = MaterialTheme.typography.bodySmall)
                            if (g.discussionNote.isNotBlank()) {
                                Text("Discussion: ${g.discussionNote}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                            val draftText = discussionDrafts[g.id].orEmpty()
                            OutlinedTextField(
                                value = draftText,
                                onValueChange = { discussionDrafts[g.id] = it },
                                label = { Text("Update group note / RSVP") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("group_note_input_${g.id}")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    enabled = draftText.isNotBlank(),
                                    onClick = {
                                        onPostDiscussion(g, draftText.trim())
                                        discussionDrafts.remove(g.id)
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) { Text("Post Note") }
                                OutlinedButton(
                                    onClick = { onReportTarget(g.id, "GROUP", "Moderation review requested") },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Flag, contentDescription = "Report group")
                                }
                                OutlinedButton(
                                    onClick = { onLeaveGroup(g) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Leave")
                                    Spacer(Modifier.width(4.dp))
                                    Text("Leave")
                                }
                            }
                        }
                    }
                }
            }
        }

        SectionCard(title = "Safety: Blocking & Reporting", subtitle = "${blockedUsers.size} blocked account(s)", icon = Icons.Default.Block) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = blockUidInput,
                    onValueChange = { blockUidInput = it },
                    label = { Text("User ID to block") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (blockUidInput.isNotBlank()) {
                            onBlockUser(blockUidInput.trim(), blockUidInput.trim(), "User-initiated block")
                            blockUidInput = ""
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Block") }
            }
            blockedUsers.forEach { b ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Blocked: ${b.blockedName} (${b.blockedUid})",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onUnblockUser(b) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("unblock_user_${b.blockedUid}")
                    ) { Text("Unblock") }
                }
            }
        }
    }
}
