package com.shadecode.teacher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLEncoder

data class TeacherGroup(
    val id: String,
    val institutionId: String,
    val name: String,
    val groupType: String
)

data class SchoolPerson(
    val userId: String,
    val role: String,
    val displayName: String,
    val username: String?
)

data class TeacherConversation(
    val id: String,
    val institutionId: String,
    val groupId: String,
    val learnerId: String,
    val subject: String?,
    val topic: String?,
    val status: String,
    val lastMessageAt: String?
)

data class TeacherMessage(
    val id: String,
    val senderId: String,
    val kind: String,
    val body: String,
    val contextLabel: String?,
    val createdAt: String,
    val readAt: String?
)

data class AttendanceEntry(
    val learnerId: String,
    val learnerName: String,
    val status: String,
    val note: String,
    val sessionStatus: String,
    val attendanceDate: String
)

data class SchoolAnnouncement(
    val id: String,
    val groupId: String?,
    val title: String,
    val body: String,
    val priority: String,
    val publishedAt: String?,
    val authorId: String
)

class SchoolDataRepository(context: Context) {
    private val api = SupabaseRepository(context.applicationContext)

    suspend fun loadTeacherGroups(session: UserSession): List<TeacherGroup> {
        val memberships = JSONArray(
            api.http(
                "/rest/v1/platform_group_members?select=group_id,membership_role,status&user_id=eq.${enc(session.userId)}&status=eq.active&membership_role=in.(teacher,tutor)&order=created_at.asc",
                "GET", null, session.accessToken
            )
        )
        val ids = buildList {
            for (i in 0 until memberships.length()) {
                memberships.getJSONObject(i).optString("group_id").takeIf { it.isNotBlank() }?.let(::add)
            }
        }.distinct()
        if (ids.isEmpty()) return emptyList()

        val rows = JSONArray(
            api.http(
                "/rest/v1/platform_groups?select=id,institution_id,name,group_type&id=in.(${ids.joinToString(",")})&order=name.asc",
                "GET", null, session.accessToken
            )
        )
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(TeacherGroup(
                    id = row.getString("id"),
                    institutionId = row.getString("institution_id"),
                    name = row.optString("name", "Class"),
                    groupType = row.optString("group_type", "class")
                ))
            }
        }
    }

    suspend fun loadLearners(session: UserSession, groupId: String): List<SchoolPerson> {
        val rows = JSONArray(
            api.http(
                "/rest/v1/rpc/list_authorized_group_members",
                "POST",
                JSONObject().put("p_group_id", groupId),
                session.accessToken
            )
        )
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                if (row.optString("membership_role") != "student") continue
                add(SchoolPerson(
                    userId = row.getString("user_id"),
                    role = row.optString("membership_role"),
                    displayName = row.optString("display_name", "Learner"),
                    username = row.optString("username").takeIf { it.isNotBlank() }
                ))
            }
        }
    }

    suspend fun loadAnnouncements(
        session: UserSession,
        institutionId: String,
        groupId: String
    ): List<SchoolAnnouncement> {
        val rows = JSONArray(
            api.http(
                "/rest/v1/rpc/list_authorized_school_announcements",
                "POST",
                JSONObject().put("p_institution_id", institutionId).put("p_group_id", groupId),
                session.accessToken
            )
        )
        return parseAnnouncements(rows)
    }

    suspend fun publishAnnouncement(
        session: UserSession,
        institutionId: String,
        groupId: String,
        title: String,
        body: String,
        priority: String = "normal"
    ): String {
        val raw = api.http(
            "/rest/v1/rpc/publish_school_announcement",
            "POST",
            JSONObject()
                .put("p_institution_id", institutionId)
                .put("p_title", title.trim())
                .put("p_body", body.trim())
                .put("p_group_id", groupId)
                .put("p_priority", priority),
            session.accessToken
        )
        return JSONTokener(raw).nextValue().toString().trim('"')
    }


    suspend fun loadAttendance(
        session: UserSession,
        group: TeacherGroup,
        date: String
    ): List<AttendanceEntry> {
        val rows = JSONArray(
            api.http(
                "/rest/v1/rpc/list_school_attendance",
                "POST",
                JSONObject()
                    .put("p_institution_id", group.institutionId)
                    .put("p_group_id", group.id)
                    .put("p_from_date", date)
                    .put("p_to_date", date),
                session.accessToken
            )
        )
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(AttendanceEntry(
                    learnerId = row.getString("learner_id"),
                    learnerName = row.optString("learner_name", "Learner"),
                    status = row.optString("attendance_status"),
                    note = row.optString("record_note"),
                    sessionStatus = row.optString("session_status", "draft"),
                    attendanceDate = row.optString("attendance_date", date)
                ))
            }
        }
    }

    suspend fun saveAttendance(
        session: UserSession,
        group: TeacherGroup,
        date: String,
        statuses: Map<String, String>,
        publish: Boolean
    ) {
        val records = JSONArray()
        statuses.forEach { (learnerId, status) ->
            records.put(JSONObject().put("user_id", learnerId).put("status", status))
        }
        api.http(
            "/rest/v1/rpc/save_school_attendance",
            "POST",
            JSONObject()
                .put("p_institution_id", group.institutionId)
                .put("p_group_id", group.id)
                .put("p_attendance_date", date)
                .put("p_records", records)
                .put("p_subject", "")
                .put("p_notes", "")
                .put("p_publish", publish),
            session.accessToken
        )
    }

    suspend fun loadConversations(session: UserSession): List<TeacherConversation> {
        val rows = JSONArray(
            api.http(
                "/rest/v1/teacher_learner_conversations?select=id,institution_id,group_id,learner_id,subject,topic,status,last_message_at&teacher_id=eq.${enc(session.userId)}&order=last_message_at.desc",
                "GET", null, session.accessToken
            )
        )
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(TeacherConversation(
                    id = row.getString("id"),
                    institutionId = row.getString("institution_id"),
                    groupId = row.getString("group_id"),
                    learnerId = row.getString("learner_id"),
                    subject = row.optString("subject").takeIf { it.isNotBlank() },
                    topic = row.optString("topic").takeIf { it.isNotBlank() },
                    status = row.optString("status", "open"),
                    lastMessageAt = row.optString("last_message_at").takeIf { it.isNotBlank() }
                ))
            }
        }
    }

    suspend fun loadMessages(session: UserSession, conversationId: String): List<TeacherMessage> {
        val rows = JSONArray(
            api.http(
                "/rest/v1/teacher_learner_messages?select=id,sender_id,message_kind,body,context_label,created_at,read_at&conversation_id=eq.${enc(conversationId)}&order=created_at.asc",
                "GET", null, session.accessToken
            )
        )
        return buildList {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                add(TeacherMessage(
                    id = row.getString("id"),
                    senderId = row.getString("sender_id"),
                    kind = row.optString("message_kind", "message"),
                    body = row.optString("body"),
                    contextLabel = row.optString("context_label").takeIf { it.isNotBlank() },
                    createdAt = row.optString("created_at"),
                    readAt = row.optString("read_at").takeIf { it.isNotBlank() }
                ))
            }
        }
    }

    suspend fun startConversation(
        session: UserSession,
        group: TeacherGroup,
        learnerId: String,
        body: String,
        subject: String?,
        topic: String?
    ): String {
        val raw = api.http(
            "/rest/v1/rpc/start_teacher_learner_conversation",
            "POST",
            JSONObject()
                .put("p_institution_id", group.institutionId)
                .put("p_group_id", group.id)
                .put("p_learner_id", learnerId)
                .put("p_body", body.trim())
                .put("p_message_kind", "message")
                .put("p_subject", subject?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                .put("p_topic", topic?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
                .put("p_context_label", JSONObject.NULL),
            session.accessToken
        )
        return JSONTokener(raw).nextValue().toString().trim('"')
    }

    suspend fun reply(session: UserSession, conversationId: String, body: String) {
        api.http(
            "/rest/v1/rpc/reply_teacher_learner_conversation",
            "POST",
            JSONObject()
                .put("p_conversation_id", conversationId)
                .put("p_body", body.trim())
                .put("p_message_kind", "message")
                .put("p_context_label", JSONObject.NULL),
            session.accessToken
        )
    }

    suspend fun markRead(session: UserSession, conversationId: String) {
        api.http(
            "/rest/v1/rpc/mark_teacher_learner_messages_read",
            "POST",
            JSONObject().put("p_conversation_id", conversationId),
            session.accessToken
        )
    }

    private fun parseAnnouncements(rows: JSONArray): List<SchoolAnnouncement> = buildList {
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            add(SchoolAnnouncement(
                id = row.getString("id"),
                groupId = row.optString("group_id").takeIf { it.isNotBlank() },
                title = row.optString("title"),
                body = row.optString("body"),
                priority = row.optString("priority", "normal"),
                publishedAt = row.optString("published_at").takeIf { it.isNotBlank() },
                authorId = row.optString("author_id")
            ))
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
