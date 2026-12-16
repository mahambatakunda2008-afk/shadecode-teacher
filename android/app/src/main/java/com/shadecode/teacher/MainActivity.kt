package com.shadecode.teacher__

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Ink = Color(0xFF111827)
private val Canvas = Color(0xFFF5F7FA)
private val Accent = Color(0xFF2563EB)
private val Muted = Color(0xFF64748B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ProductApp() }
    }
}

@Composable
private fun ProductApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember { SupabaseRepository(context) }
    val scope = rememberCoroutineScope()
    var session by remember { mutableStateOf<UserSession?>(null) }
    var institutions by remember { mutableStateOf<List<InstitutionMembership>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun refreshMemberships(active: UserSession) {
        institutions = repository.loadMemberships(active).filter { it.role in setOf("teacher", "tutor") }
    }

    LaunchedEffect(Unit) {
        session = repository.restoreSession()
        if (session != null) {
            try { refreshMemberships(session!!) } catch (e: Exception) { error = e.message ?: "Unable to load school access." }
        }
        loading = false
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = Canvas) {
            when {
                loading -> CenterLoading()
                session == null -> SignInScreen(
                    configured = repository.isConfigured(),
                    email = email,
                    onEmail = { email = it },
                    password = password,
                    onPassword = { password = it },
                    busy = busy,
                    error = error,
                    onSignIn = {
                        scope.launch {
                            busy = true
                            error = null
                            try {
                                val signedIn = repository.signIn(email, password)
                                session = signedIn
                                refreshMemberships(signedIn)
                            } catch (e: Exception) {
                                error = e.message ?: "Sign-in failed. Check your connection and try again."
                            } finally { busy = false }
                        }
                    }
                )
                else -> WorkspaceScreen(
                    email = session!!.email,
                    institutions = institutions,
                    error = error,
                    onRetry = {
                        scope.launch {
                            busy = true
                            error = null
                            try { refreshMemberships(session!!) }
                            catch (e: Exception) { error = e.message ?: "Unable to refresh access." }
                            finally { busy = false }
                        }
                    },
                    onSignOut = {
                        scope.launch {
                            busy = true
                            try { repository.signOut(session) } finally {
                                session = null
                                institutions = emptyList()
                                password = ""
                                busy = false
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CenterLoading() {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator(color = Accent)
        Text("Restoring secure session", color = Muted, modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun SignInScreen(
    configured: Boolean,
    email: String,
    onEmail: (String) -> Unit,
    password: String,
    onPassword: (String) -> Unit,
    busy: Boolean,
    error: String?,
    onSignIn: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 36.dp),
        verticalArrangement = Arrangement.Center
    ) {
        BrandHeader()
        Text("Sign in to your school", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 34.dp))
        Text("Use the account provided by your school. Access is based on your active school membership.", color = Muted, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 8.dp, bottom = 24.dp))
        OutlinedTextField(email, onEmail, label = { Text("Email address") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !busy)
        OutlinedTextField(password, onPassword, label = { Text("Password") }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), singleLine = true, visualTransformation = PasswordVisualTransformation(), enabled = !busy)
        if (!configured) {
            Text("This build is not configured with a Supabase publishable key. No sign-in request will be sent.", color = Color(0xFFB45309), fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
        }
        if (error != null) Text(error, color = Color(0xFFB91C1C), fontSize = 13.sp, modifier = Modifier.padding(top = 12.dp))
        Button(onClick = onSignIn, enabled = configured && !busy && email.isNotBlank() && password.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            else Text("Sign in securely")
        }
        Text("Accounts and school access are managed by your institution.", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 18.dp))
    }
}

@Composable
private fun BrandHeader() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Rounded.School, contentDescription = null, tint = Accent, modifier = Modifier.size(42.dp).background(Color(0xFFE8EEFF), RoundedCornerShape(14.dp)).padding(9.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Shadecode Teacher", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 19.sp)
            Text("Shadecode School Platform", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun WorkspaceScreen(
    email: String,
    institutions: List<InstitutionMembership>,
    error: String?,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 26.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BrandHeader()
        Text("Your school's command centre.", color = Ink, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 33.sp)
        Text("Signed in as $email", color = Muted, fontSize = 13.sp)
        if (error != null) Text(error, color = Color(0xFFB91C1C), fontSize = 13.sp)
        if (institutions.isEmpty()) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No matching school access yet", color = Ink, fontWeight = FontWeight.SemiBold)
                    Text("Your account is signed in, but it has no active administrator or authorised staff membership. Ask your school administrator to assign the correct role. This app will not create or assume school access.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                    Button(onClick = onRetry) { Text("Check again") }
                }
            }
        } else {
            Text("Your schools", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            institutions.forEach { institution ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(institution.name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text("${institution.institutionType.replaceFirstChar { it.uppercase() }} · ${institution.role}", color = Muted, fontSize = 12.sp)
                    }
                }
            }
            Text("Institution access is verified by Supabase. Detailed class and workflow tools are the next milestone.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
        }
        TextButton(onClick = onSignOut, modifier = Modifier.align(Alignment.Start)) { Text("Sign out") }
    }
}
