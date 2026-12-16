package com.shadecode.teacher

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class UserSession(
    val userId: String,
    val email: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSeconds: Long
)

data class InstitutionMembership(
    val institutionId: String,
    val role: String,
    val name: String,
    val institutionType: String,
    val countryCode: String?
)

class SessionVault(context: Context) {
    private val preferences = context.getSharedPreferences("shadecode_secure_session", Context.MODE_PRIVATE)
    private val alias = "shadecode_session_v1"

    fun save(session: UserSession) {
        val plain = JSONObject()
            .put("userId", session.userId)
            .put("email", session.email)
            .put("accessToken", session.accessToken)
            .put("refreshToken", session.refreshToken)
            .put("expiresAt", session.expiresAtEpochSeconds)
            .toString()
            .toByteArray(Charsets.UTF_8)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(plain)
        preferences.edit()
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("payload", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .commit()
    }

    fun read(): UserSession? {
        val ivText = preferences.getString("iv", null) ?: return null
        val payloadText = preferences.getString("payload", null) ?: return null
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                secretKey(),
                GCMParameterSpec(128, Base64.decode(ivText, Base64.NO_WRAP))
            )
            val json = JSONObject(String(cipher.doFinal(Base64.decode(payloadText, Base64.NO_WRAP)), Charsets.UTF_8))
            UserSession(
                userId = json.getString("userId"),
                email = json.optString("email"),
                accessToken = json.getString("accessToken"),
                refreshToken = json.getString("refreshToken"),
                expiresAtEpochSeconds = json.getLong("expiresAt")
            )
        } catch (_: Exception) {
            clear()
            null
        }
    }

    fun clear() {
        preferences.edit().clear().commit()
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}

class SupabaseRepository(context: Context) {
    private val vault = SessionVault(context.applicationContext)
    private val baseUrl = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val apiKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY

    fun isConfigured(): Boolean = apiKey.isNotBlank() && baseUrl.startsWith("https://")

    suspend fun signIn(email: String, password: String): UserSession {
        require(isConfigured()) { "This build is missing its Supabase publishable key." }
        require(email.isNotBlank() && password.isNotBlank()) { "Enter your email and password." }
        val response = request(
            path = "/auth/v1/token?grant_type=password",
            method = "POST",
            body = JSONObject().put("email", email.trim()).put("password", password)
        )
        val user = response.optJSONObject("user") ?: throw IOException("The sign-in response did not include a user.")
        val session = UserSession(
            userId = user.getString("id"),
            email = user.optString("email", email.trim()),
            accessToken = response.getString("access_token"),
            refreshToken = response.getString("refresh_token"),
            expiresAtEpochSeconds = response.optLong("expires_at", System.currentTimeMillis() / 1000L + response.optLong("expires_in", 3600L))
        )
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { vault.save(session) }
        return session
    }

    suspend fun restoreSession(): UserSession? {
        val stored = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { vault.read() } ?: return null
        if (stored.expiresAtEpochSeconds > System.currentTimeMillis() / 1000L + 90L) return stored
        return try {
            val response = request(
                path = "/auth/v1/token?grant_type=refresh_token",
                method = "POST",
                body = JSONObject().put("refresh_token", stored.refreshToken)
            )
            val user = response.optJSONObject("user")
            val renewed = UserSession(
                userId = user?.optString("id")?.takeIf { it.isNotBlank() } ?: stored.userId,
                email = user?.optString("email")?.takeIf { it.isNotBlank() } ?: stored.email,
                accessToken = response.getString("access_token"),
                refreshToken = response.optString("refresh_token", stored.refreshToken),
                expiresAtEpochSeconds = response.optLong("expires_at", System.currentTimeMillis() / 1000L + response.optLong("expires_in", 3600L))
            )
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { vault.save(renewed) }
            renewed
        } catch (_: Exception) {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { vault.clear() }
            null
        }
    }

    suspend fun loadMemberships(session: UserSession): List<InstitutionMembership> {
        val membershipRows = requestArray(
            path = "/rest/v1/platform_institution_members?select=institution_id,membership_role,status&user_id=eq.${enc(session.userId)}&status=eq.active&order=created_at.asc",
            token = session.accessToken
        )
        val roleByInstitution = linkedMapOf<String, String>()
        for (i in 0 until membershipRows.length()) {
            val row = membershipRows.getJSONObject(i)
            val id = row.optString("institution_id")
            val role = row.optString("membership_role").lowercase()
            if (id.isNotBlank()) roleByInstitution[id] = role
        }
        if (roleByInstitution.isEmpty()) return emptyList()
        val ids = roleByInstitution.keys.joinToString(",")
        val institutionRows = requestArray(
            path = "/rest/v1/platform_institutions?select=id,name,institution_type,country_code&id=in.($ids)&order=name.asc",
            token = session.accessToken
        )
        return buildList {
            for (i in 0 until institutionRows.length()) {
                val row = institutionRows.getJSONObject(i)
                val id = row.optString("id")
                val role = roleByInstitution[id] ?: continue
                add(
                    InstitutionMembership(
                        institutionId = id,
                        role = role,
                        name = row.optString("name", "School"),
                        institutionType = row.optString("institution_type", "institution"),
                        countryCode = row.optString("country_code").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }

    suspend fun signOut(session: UserSession?) {
        try {
            if (session != null) runCatching { http("/auth/v1/logout", "POST", null, session.accessToken) }
        } finally {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { vault.clear() }
        }
    }

    private suspend fun requestArray(path: String, token: String): JSONArray =
        JSONArray(http(path, "GET", null, token))

    private suspend fun request(
        path: String,
        method: String,
        body: JSONObject? = null,
        token: String? = null
    ): JSONObject = JSONObject(http(path, method, body, token))

    internal suspend fun http(
        path: String,
        method: String,
        body: JSONObject?,
        token: String?
    ): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("apikey", apiKey)
            if (token != null) setRequestProperty("Authorization", "Bearer $token")
            else if (apiKey.startsWith("eyJ")) setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = try {
                    val error = JSONObject(responseText)
                    error.optString("msg").ifBlank { error.optString("message") }.ifBlank { error.optString("error_description") }
                } catch (_: Exception) { "" }
                throw IOException(message.ifBlank { "The school service returned HTTP $status." })
            }
            responseText
        } finally {
            connection.disconnect()
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
}
