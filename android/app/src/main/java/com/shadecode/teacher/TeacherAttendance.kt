package com.shadecode.teacher

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun TeacherAttendancePanel(
    session: UserSession,
    group: TeacherGroup?,
    learners: List<SchoolPerson>,
    repository: SchoolDataRepository,
    onError: (String?) -> Unit
) {
    val scope = rememberCoroutineScope()
    var date by remember(group?.id) { mutableStateOf(LocalDate.now().toString()) }
    var statuses by remember(group?.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var sessionStatus by remember(group?.id) { mutableStateOf("draft") }
    var busy by remember { mutableStateOf(false) }
    val options = listOf("present", "absent", "late", "excused")
    val validDate = date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))
    val complete = learners.isNotEmpty() && learners.all { learner ->
        statuses[learner.userId]?.let { it in options } == true
    }

    LaunchedEffect(group?.id, date, learners) {
        if (group == null || learners.isEmpty() || !validDate) {
            if (learners.isEmpty()) {
                statuses = emptyMap()
                sessionStatus = "draft"
            }
        } else {
            try {
                val entries = repository.loadAttendance(session, group, date)
                val activeIds = learners.map { it.userId }.toSet()
                val activeEntries = entries.filter { it.learnerId in activeIds }
                statuses = activeEntries.associate { it.learnerId to it.status }
                sessionStatus = activeEntries.firstOrNull()?.sessionStatus ?: "draft"
                onError(null)
            } catch (e: Exception) {
                onError(e.message ?: "Unable to load attendance.")
            }
        }
    }

    fun save(publish: Boolean) {
        val activeGroup = group ?: return
        scope.launch {
            busy = true
            onError(null)
            try {
                repository.saveAttendance(session, activeGroup, date, statuses, publish)
                val entries = repository.loadAttendance(session, activeGroup, date)
                sessionStatus = entries.firstOrNull()?.sessionStatus ?: if (publish) "published" else "draft"
            } catch (e: Exception) {
                onError(e.message ?: "Attendance could not be saved.")
            } finally {
                busy = false
            }
        }
    }

    if (group == null) {
        Column(Modifier.fillMaxSize().padding(top = 16.dp)) {
            Text("Choose an assigned class before recording attendance.", color = Color(0xFF64748B), fontSize = 13.sp)
        }
        return
    }

    Column(Modifier.fillMaxSize().padding(top = 12.dp)) {
        Text("Attendance · ${group.name}", color = Color(0xFF111827), fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            label = { Text("Date (YYYY-MM-DD)") },
            singleLine = true
        )
        Text(
            if (sessionStatus == "published") "Published register. Saving changes updates this record."
            else "Choose a status for every learner. Publish to notify learners that attendance has been recorded.",
            color = Color(0xFF64748B), fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 6.dp)
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(
                onClick = { statuses = learners.associate { it.userId to "present" } },
                enabled = !busy && learners.isNotEmpty()
            ) { Text("Mark all present") }
            Spacer(Modifier.weight(1f))
            Text("${statuses.size}/${learners.size} marked", color = Color(0xFF64748B), fontSize = 12.sp)
        }
        if (learners.isEmpty()) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("No active learners", color = Color(0xFF111827), fontWeight = FontWeight.SemiBold)
                    Text("Add learners to this class before taking attendance.", color = Color(0xFF64748B), fontSize = 13.sp)
                }
            }
        } else {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                learners.forEach { learner ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(15.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(learner.displayName, color = Color(0xFF111827), fontWeight = FontWeight.Medium)
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                options.forEach { status ->
                                    FilterChip(
                                        selected = statuses[learner.userId] == status,
                                        onClick = { statuses = statuses + (learner.userId to status) },
                                        label = { Text(status.replaceFirstChar { it.uppercase() }) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { save(false) },
                enabled = !busy && validDate && complete,
                modifier = Modifier.weight(1f)
            ) { Text(if (sessionStatus == "published") "Save changes" else "Save draft") }
            Button(
                onClick = { save(true) },
                enabled = !busy && validDate && complete,
                modifier = Modifier.weight(1f)
            ) { Text(if (sessionStatus == "published") "Republish" else "Publish") }
        }
    }
}
