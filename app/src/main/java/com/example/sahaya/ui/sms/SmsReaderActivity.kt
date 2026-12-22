package com.example.sahaya.ui.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SmsItem(
    val id: Long,
    val sender: String,
    val body: String,
    val dateMillis: Long,
    val isOtp: Boolean
)

class SmsReaderActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        setContent {
            SmsReaderScreen(
                onSpeak = { text -> speakText(text) },
                onStopSpeak = { tts?.stop() },
                onClose = { finish() }
            )
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val locale = Locale("en", "IN")
            tts?.language = locale
            val bestOffline = tts?.voices
                ?.filter { !it.isNetworkConnectionRequired && it.locale.language == locale.language }
                ?.maxByOrNull { it.quality }
            if (bestOffline != null) tts?.voice = bestOffline
            tts?.setSpeechRate(0.88f)
            tts?.setPitch(0.96f)
        }
    }

    private fun speakText(text: String) {
        tts?.stop()
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sms_read")
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun SmsReaderScreen(
    onSpeak: (String) -> Unit,
    onStopSpeak: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var fontSizeSp by remember { mutableFloatStateOf(22f) }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var messages by remember { mutableStateOf<List<SmsItem>>(emptyList()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) {
            messages = loadRecentSms(context)
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            messages = loadRecentSms(context)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1B1E))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Messages",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { if (fontSizeSp > 16f) fontSizeSp -= 2f }) {
                    Text("A-", color = Color(0xFFB2DFDB), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { if (fontSizeSp < 34f) fontSizeSp += 2f }) {
                    Text("A+", color = Color(0xFFFBBF24), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = {
                    onStopSpeak()
                    onClose()
                }) {
                    Text("Done", color = Color(0xFFFBBF24), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!hasPermission) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF132D31)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "SMS Permission Needed",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Allow Sahaya to read your text messages so it can display them in large, easy-to-read text.",
                        color = Color(0xFFB2DFDB),
                        fontSize = 16.sp
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.READ_SMS) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F545A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Allow SMS Access", color = Color.White, fontSize = 16.sp)
                    }
                }
            }
        } else if (messages.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No messages found.",
                    color = Color(0xFFB2DFDB),
                    fontSize = 18.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(messages, key = { it.id }) { msg ->
                    val dateStr = remember(msg.dateMillis) {
                        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                            .format(Date(msg.dateMillis))
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF132D31)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = msg.sender,
                                    color = Color(0xFFFBBF24),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = dateStr,
                                    color = Color(0xFFB2DFDB),
                                    fontSize = 13.sp
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = msg.body,
                                color = Color.White,
                                fontSize = fontSizeSp.sp,
                                lineHeight = (fontSizeSp + 6f).sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!msg.isOtp) {
                                    Button(
                                        onClick = { onSpeak("Message from ${msg.sender}. ${msg.body}") },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F545A))
                                    ) {
                                        Text("🔊 Read Aloud", color = Color.White)
                                    }
                                    TextButton(onClick = onStopSpeak) {
                                        Text("Stop", color = Color(0xFFF87171))
                                    }
                                } else {
                                    Text(
                                        "OTP hidden from voice readout for security",
                                        color = Color(0xFFF59E0B),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun loadRecentSms(context: Context): List<SmsItem> {
    val result = mutableListOf<SmsItem>()
    val otpRegex = Regex("\\b(otp|one[- ]time password|verification code|cvv|pin)\\b", RegexOption.IGNORE_CASE)
    try {
        val uri = Uri.parse("content://sms/inbox")
        val projection = arrayOf("_id", "address", "body", "date")
        context.contentResolver.query(uri, projection, null, null, "date DESC LIMIT 25")?.use { cursor ->
            while (cursor.moveToNext()) {
                val id = cursor.getLong(0)
                val sender = cursor.getString(1) ?: "Unknown"
                val body = cursor.getString(2) ?: ""
                val date = cursor.getLong(3)
                result.add(
                    SmsItem(
                        id = id,
                        sender = sender,
                        body = body,
                        dateMillis = date,
                        isOtp = otpRegex.containsMatchIn(body)
                    )
                )
            }
        }
    } catch (_: Exception) {
    }
    return result
}
