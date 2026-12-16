package com.shadecode.teacher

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF111827)
private val Canvas = Color(0xFFF5F7FA)
private val Accent = Color(0xFF2563EB)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ProductShell() }
    }
}

@Composable
private fun ProductShell() {
    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = Canvas) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 26.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.School, contentDescription = null, tint = Accent,
                        modifier = Modifier.size(42.dp).background(Color(0xFFE8EEFF), RoundedCornerShape(14.dp)).padding(9.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Shadecode Teacher", color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 19.sp)
                        Text("Shadecode School Platform", color = Color(0xFF64748B), fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    "Your teaching workspace.",
                    color = Ink, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp
                )
                Text(
                    "A focused place for classes, learner support and everyday teaching.",
                    color = Color(0xFF64748B), fontSize = 15.sp, lineHeight = 22.sp
                )
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Native foundation installed", color = Ink, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Secure sign-in and live school data are the next implementation milestone. No sample school records or fake actions are shown.",
                            color = Color(0xFF64748B), fontSize = 13.sp, lineHeight = 19.sp
                        )
                    }
                }
            }
        }
    }
}
