package com.example.sahaya.ui.sms

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Telephony
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.sahaya.ui.theme.SahayaConfirmGreen
import com.example.sahaya.ui.theme.SahayaDarkTeal
import com.example.sahaya.ui.theme.SahayaLightTile
import com.example.sahaya.ui.theme.SahayaOnLight
import com.example.sahaya.ui.theme.SahayaOnLightMuted
import com.example.sahaya.ui.theme.SahayaTheme
import com.example.sahaya.ui.theme.SahayaWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SmsItem(
    val id: Long,
    val sender: String,
    val body: String,
    val dateLabel: String
)

class SmsReaderActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SahayaTheme {
                SmsReaderScreen(onClose = { finish() })
            }
        }
    }
}

@Composable
private fun SmsReaderScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var messages by remember { mutableStateOf<List<SmsItem>>(emptyList()) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(Unit) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
            }
        }
        tts = engine
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            val loaded = mutableListOf<SmsItem>()
            val formatter = SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault())
            try {
                context.contentResolver.query(
                    Telephony.Sms.Inbox.CONTENT_URI,
                    arrayOf(
                        Telephony.Sms._ID,
                        Telephony.Sms.ADDRESS,
                        Telephony.Sms.BODY,
                        Telephony.Sms.DATE
                    ),
                    null,
                    null,
                    "${Telephony.Sms.DATE} DESC"
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(Telephony.Sms._ID)
                    val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
                    val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
                    val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)
                    while (cursor.moveToNext() && loaded.size < 10) {
                        loaded.add(
                            SmsItem(
                                id = cursor.getLong(idIdx),
                                sender = cursor.getString(addrIdx).orEmpty().ifBlank { "Unknown" },
                                body = cursor.getString(bodyIdx).orEmpty(),
                                dateLabel = formatter.format(Date(cursor.getLong(dateIdx)))
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // Keep list empty if blocked by OEM
            }
            messages = loaded
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SahayaDarkTeal)
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Messages",
                color = SahayaLightTile,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold
            )
            OutlinedButton(
                onClick = onClose,
                border = BorderStroke(2.dp, SahayaLightTile),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Close", color = SahayaLightTile, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (!hasPermission) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = SahayaWhite
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Allow SMS reading to view messages in extra-large text.",
                        color = SahayaOnLight,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.READ_SMS) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SahayaConfirmGreen,
                            contentColor = SahayaWhite
                        )
                    ) {
                        Text("Allow Messages", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = SahayaWhite
                        ) {
                            Text(
                                text = "No recent SMS messages found.",
                                color = SahayaOnLightMuted,
                                fontSize = 22.sp,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(items = messages, key = { it.id }) { msg ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = SahayaWhite
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "${msg.sender} • ${msg.dateLabel}",
                                    color = SahayaOnLightMuted,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = msg.body,
                                    color = SahayaOnLight,
                                    fontSize = 24.sp,
                                    lineHeight = 32.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Button(
                                    onClick = {
                                        tts?.speak(
                                            "Message from ${msg.sender}. ${msg.body}",
                                            TextToSpeech.QUEUE_FLUSH,
                                            null,
                                            "sms_${msg.id}"
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SahayaDarkTeal,
                                        contentColor = SahayaLightTile
                                    )
                                ) {
                                    Text("Read Aloud", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
