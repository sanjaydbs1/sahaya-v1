package com.example.sahaya.ui.sms

import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

data class SahayaSms(val sender: String, val body: String, val isOtp: Boolean)

class SmsReaderActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        setContent {
            var hidePromoSpam by remember { mutableStateOf(true) }
            val messages = remember(hidePromoSpam) { loadRollingTen(hidePromoSpam) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0A1B1E))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Messages (Latest 10)",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Hide Spam", color = Color(0xFFB2DFDB), fontSize = 14.sp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Switch(checked = hidePromoSpam, onCheckedChange = { hidePromoSpam = it })
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(messages) { sms ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF132D31)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    sms.sender,
                                    color = Color(0xFFFBBF24),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    sms.body,
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    lineHeight = 26.sp
                                )
                                Spacer(modifier = Modifier.height(10.dp))

                                if (sms.isOtp) {
                                    Text(
                                        "🔒 Security code — read on screen only",
                                        color = Color(0xFFF59E0B),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                } else {
                                    Button(
                                        onClick = { speakNaturally(sms.sender, sms.body) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F545A))
                                    ) {
                                        Text("🔊 Read Aloud", fontSize = 16.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val locale = Locale("en", "IN")
            tts?.language = locale
            // Pick highest-quality offline voice installed on device
            val bestOffline = tts?.voices
                ?.filter { !it.isNetworkConnectionRequired && it.locale.language == locale.language }
                ?.maxByOrNull { it.quality }
            if (bestOffline != null) tts?.voice = bestOffline

            // Warmer, calmer cadence for seniors
            tts?.setSpeechRate(0.88f)
            tts?.setPitch(0.96f)
        }
    }

    private fun speakNaturally(sender: String, body: String) {
        val cleaned = body
            .replace(Regex("\\bRs\\.?\\s*", RegexOption.IGNORE_CASE), "Rupees ")
            .replace(Regex("\\bINR\\s*", RegexOption.IGNORE_CASE), "Rupees ")

        tts?.stop()
        tts?.speak("Message from $sender", TextToSpeech.QUEUE_FLUSH, null, "sender")
        tts?.playSilentUtterance(260L, TextToSpeech.QUEUE_ADD, "pause")
        tts?.speak(cleaned, TextToSpeech.QUEUE_ADD, null, "body")
    }

    private fun isOtpMessage(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("otp") ||
                lower.contains("one time password") ||
                lower.contains("verification code") ||
                lower.contains("do not share")
    }

    private fun isPromoSpam(text: String): Boolean {
        if (isOtpMessage(text)) return false // Always keep OTPs visible
        val lower = text.lowercase()
        return lower.contains("offer") ||
                lower.contains("discount") ||
                lower.contains("sale") ||
                lower.contains("unsubscribe") ||
                lower.contains("claim now")
    }

    private fun loadRollingTen(hideSpam: Boolean): List<SahayaSms> {
        val results = mutableListOf<SahayaSms>()
        val cursor = contentResolver.query(
            android.provider.Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf("address", "body"),
            null,
            null,
            "date DESC"
        )
        cursor?.use {
            while (it.moveToNext() && results.size < 10) {
                val sender = it.getString(0) ?: "Unknown"
                val body = it.getString(1) ?: ""
                if (hideSpam && isPromoSpam(body)) continue
                results.add(SahayaSms(sender, body, isOtpMessage(body)))
            }
        }
        return results
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}
