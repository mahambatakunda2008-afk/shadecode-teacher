package com.shadecode.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val TeacherInk = Color(0xFF111827)
private val TeacherMuted = Color(0xFF64748B)
private val TeacherAccent = Color(0xFF2563EB)

@Composable
fun TeacherWorkspace(
    session: UserSession,
    institutions: List<InstitutionMembership>,
    onSignOut: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember { SchoolDataRepository(context) }
    val scope = rememberCoroutineScope()
    var groups by remember { mutableStateOf<List<TeacherGroup>>(emptyList()) }
    var selectedGroupId by remember { mutableStateOf<String?>(null) }
    var learners by remember { mutableStateOf<List<SchoolPerson>>(emptyList()) }
    var announcements by remember { mutableStateOf<List<SchoolAnnouncement>>(emptyList()) }
    var conversations by remember { mutableStateOf<List<TeacherConversation>>(emptyList()) }
    var selectedConversation by remember { mutableStateOf<TeacherConversation?>(null) }
    var messages by remember { mutableStateOf<List<TeacherMessage>>(emptyList()) }
    var tab by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var learnerToMessage by remember { mutableStateOf<SchoolPerson?>(null) }
    var initialMessage by remember { mutableStateOf("") }
    var messageSubject by remember { mutableStateOf("") }
    var replyText by remember { mutableStateOf("") }
    var announcementTitle by remember { mutableStateOf("") }
    var announcementBody by remember { mutableStateOf("") }

    val selectedGroup = groups.firstOrNull { it.id == selectedGroupId }
    val schoolName = institutions.firstOrNull { it.institutionId == selectedGroup?.institutionId }?.name

    LaunchedEffect(session.userId) {
        loading = true
        try {
            groups = repository.loadTeacherGroups(session)
            selectedGroupId = groups.firstOrNull()?.id
            conversations = repository.loadConversations(session)
        } catch (e: Exception) {
            error = e.message ?: "Unable to load teaching workspace."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(selectedGroupId) {
        val group = selectedGroup
        if (group == null) {
            learners = emptyList()
            announcements = emptyList()
        } else {
            try {
                learners = repository.loadLearners(session, group.id)
                announcements = repository.loadAnnouncements(session, group.institutionId, group.id)
            } catch (e: Exception) {
                error = e.message ?: "Unable to load this class."
            }
        }
    }

    LaunchedEffect(selectedConversation?.id) {
        val conversation = selectedConversation ?: return@LaunchedEffect
        try {
            messages = repository.loadMessages(session, conversation.id)
            repository.markRead(session, conversation.id)
        } catch (e: Exception) {
            error = e.message ?: "Unable to load this conversation."
        }
    }

    Surface(Modifier.fillMaxSize(), color = Color(0xFFF5F7FA)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 18.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.School, contentDescription = null, tint = TeacherAccent, modifier = Modifier.size(30.dp))
                Column(Modifier.weight(1f)) {
                    Text("Teacher workspace", color = TeacherInk, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    Text(schoolName ?: "Shadecode School Platform", color = TeacherMuted, fontSize = 12.sp)
                }
                TextButton(onClick = onSignOut) { Text("Sign out") }
            }

            if (error != null) {
                Text(error!!, color = Color(0xFFB91C1C), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }

            TabRow(selectedTabIndex = tab, modifier = Modifier.padding(top = 14.dp)) {
                listOf("Classes", "Messages", "Attendance", "Announcements").forEachIndexed { index, label ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) })
                }
            }

            if (loading) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = TeacherAccent)
                    Text("Loading your classes", color = TeacherMuted, modifier = Modifier.padding(top = 12.dp))
                }
            } else {
                when (tab) {
                    0 -> ClassesTab(
                        groups = groups,
                        selectedGroupId = selectedGroupId,
                        onSelectGroup = { selectedGroupId = it },
                        learners = learners,
                        busy = busy,
                        onMessage = { learnerToMessage = it }
                    )
                    1 -> MessagesTab(
                        conversations = conversations,
                        selectedConversation = selectedConversation,
                        messages = messages,
                        currentUserId = session.userId,
                        replyText = replyText,
                        onReplyText = { replyText = it },
                        onSelectConversation = { selectedConversation = it },
                        busy = busy,
                        onSendReply = {
                            val conversation = selectedConversation ?: return@MessagesTab
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    repository.reply(session, conversation.id, replyText)
                                    replyText = ""
                                    messages = repository.loadMessages(session, conversation.id)
                                    conversations = repository.loadConversations(session)
                                } catch (e: Exception) {
                                    error = e.message ?: "Message could not be sent."
                                } finally { busy = false }
                            }
                        },
                        onBack = { selectedConversation = null; messages = emptyList() }
                    )
                    2 -> TeacherAttendancePanel(
                        session = session,
                        group = selectedGroup,
                        learners = learners,
                        repository = repository,
                        onError = { error = it }
                    )
                    else -> AnnouncementsTab(
                        group = selectedGroup,
                        announcements = announcements,
                        title = announcementTitle,
                        onTitle = { announcementTitle = it },
                        body = announcementBody,
                        onBody = { announcementBody = it },
                        busy = busy,
                        onPublish = {
                            val group = selectedGroup ?: return@AnnouncementsTab
                            scope.launch {
                                busy = true
                                error = null
                                try {
                                    repository.publishAnnouncement(session, group.institutionId, group.id, announcementTitle, announcementBody)
                                    announcementTitle = ""
                                    announcementBody = ""
                                    announcements = repository.loadAnnouncements(session, group.institutionId, group.id)
                                } catch (e: Exception) {
                                    error = e.message ?: "Announcement could not be published."
                                } finally { busy = false }
                            }
                        }
                    )
                }
            }
        }
    }

    if (learnerToMessage != null && selectedGroup != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) { learnerToMessage = null; initialMessage = ""; messageSubject = "" } },
            title = { Text("Message ${learnerToMessage!!.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(messageSubject, { messageSubject = it }, label = { Text("Subject (optional)") }, singleLine = true)
                    OutlinedTextField(initialMessage, { initialMessage = it }, label = { Text("Your message") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(
                    enabled = !busy && initialMessage.isNotBlank(),
                    onClick = {
                        val learner = learnerToMessage ?: return@Button
                        val group = selectedGroup ?: return@Button
                        scope.launch {
                            busy = true
                            error = null
                            try {
                                val id = repository.startConversation(session, group, learner.userId, initialMessage, messageSubject, null)
                                conversations = repository.loadConversations(session)
                                selectedConversation = conversations.firstOrNull { it.id == id }
                                tab = 1
                                learnerToMessage = null
                                initialMessage = ""
                                messageSubject = ""
                            } catch (e: Exception) {
                                error = e.message ?: "Could not start this conversation."
                            } finally { busy = false }
                        }
                    }
                ) { Text("Send") }
            },
            dismissButton = { TextButton(onClick = { learnerToMessage = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ClassesTab(
    groups: List<TeacherGroup>,
    selectedGroupId: String?,
    onSelectGroup: (String) -> Unit,
    learners: List<SchoolPerson>,
    busy: Boolean,
    onMessage: (SchoolPerson) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        if (groups.isEmpty()) {
            EmptyPanel("No assigned classes", "Your active teacher or tutor group memberships will appear here. Ask your school administrator to assign your classes.")
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                groups.forEach { group ->
                    FilterChip(
                        selected = group.id == selectedGroupId,
                        onClick = { onSelectGroup(group.id) },
                        label = { Text(group.name) }
                    )
                }
            }
            Text("Learners", color = TeacherInk, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
            if (learners.isEmpty()) {
                EmptyPanel("No learners listed", "This class has no active learner memberships yet.")
            } else {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    learners.forEach { learner ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(15.dp)) {
                            Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(learner.displayName, color = TeacherInk, fontWeight = FontWeight.Medium)
                                    Text(learner.username?.let { "@$it" } ?: "Learner", color = TeacherMuted, fontSize = 11.sp)
                                }
                                TextButton(onClick = { onMessage(learner) }, enabled = !busy) { Text("Message") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessagesTab(
    conversations: List<TeacherConversation>,
    selectedConversation: TeacherConversation?,
    messages: List<TeacherMessage>,
    currentUserId: String,
    replyText: String,
    onReplyText: (String) -> Unit,
    onSelectConversation: (TeacherConversation) -> Unit,
    busy: Boolean,
    onSendReply: () -> Unit,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        if (selectedConversation == null) {
            Text("Private learner conversations", color = TeacherMuted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
            if (conversations.isEmpty()) EmptyPanel("No conversations yet", "Start a private conversation from a learner's class card.")
            else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                conversations.forEach { conversation ->
                    Card(
                        onClick = { onSelectConversation(conversation) },
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(15.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(conversation.subject ?: conversation.topic ?: "Learner conversation", color = TeacherInk, fontWeight = FontWeight.SemiBold)
                            Text("Learner ID: ${conversation.learnerId.take(8)} · ${conversation.status}", color = TeacherMuted, fontSize = 11.sp)
                        }
                    }
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text("Back") }
                Text(selectedConversation.subject ?: "Conversation", color = TeacherInk, fontWeight = FontWeight.SemiBold)
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                messages.forEach { message ->
                    val mine = message.senderId == currentUserId
                    Card(
                        modifier = Modifier.fillMaxWidth(if (mine) 0.88f else 1f).align(if (mine) Alignment.End else Alignment.Start),
                        colors = CardDefaults.cardColors(containerColor = if (mine) Color(0xFFE8EEFF) else Color.White),
                        shape = RoundedCornerShape(15.dp)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(if (mine) "You" else "Learner", color = TeacherMuted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            Text(message.body, color = TeacherInk, fontSize = 14.sp)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(replyText, onReplyText, modifier = Modifier.weight(1f), placeholder = { Text("Write a reply") }, maxLines = 3)
                Button(onClick = onSendReply, enabled = !busy && replyText.isNotBlank()) { Text("Send") }
            }
        }
    }
}

@Composable
private fun AnnouncementsTab(
    group: TeacherGroup?,
    announcements: List<SchoolAnnouncement>,
    title: String,
    onTitle: (String) -> Unit,
    body: String,
    onBody: (String) -> Unit,
    busy: Boolean,
    onPublish: () -> Unit
) {
    if (group == null) {
        EmptyPanel("Choose a class", "Select an assigned class in the Classes tab before publishing a group announcement.")
        return
    }
    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        Text("Post to ${group.name}", color = TeacherInk, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(title, onTitle, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Announcement title") }, singleLine = true)
        OutlinedTextField(body, onBody, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("Message") }, minLines = 3)
        Button(onClick = onPublish, enabled = !busy && title.trim().length >= 3 && body.trim().isNotEmpty() && body.length <= 8000, modifier = Modifier.padding(top = 8.dp)) {
            Text("Publish to class")
        }
        Text("Recent announcements", color = TeacherInk, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
        if (announcements.isEmpty()) EmptyPanel("Nothing published yet", "Class announcements will appear here.")
        else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            announcements.forEach { item ->
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(15.dp)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(item.title, color = TeacherInk, fontWeight = FontWeight.SemiBold)
                        Text(item.body, color = TeacherMuted, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPanel(title: String, description: String) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = TeacherInk, fontWeight = FontWeight.SemiBold)
            Text(description, color = TeacherMuted, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}
