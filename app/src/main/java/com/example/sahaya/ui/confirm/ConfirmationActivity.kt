package com.example.sahaya.ui.confirm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.sahaya.calling.CallExecutor
import com.example.sahaya.calling.CallResult
import com.example.sahaya.data.SahayaPreferences
import com.example.sahaya.ui.theme.SahayaConfirmGreen
import com.example.sahaya.ui.theme.SahayaDarkTeal
import com.example.sahaya.ui.theme.SahayaEmergencyRed
import com.example.sahaya.ui.theme.SahayaLightTile
import com.example.sahaya.ui.theme.SahayaMidTeal
import com.example.sahaya.ui.theme.SahayaOnLight
import com.example.sahaya.ui.theme.SahayaOnLightMuted
import com.example.sahaya.ui.theme.SahayaTheme
import com.example.sahaya.ui.theme.SahayaWhite
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale

private data class ConfirmationRequest(
    val contactId: Long,
    val contactName: String,
    val phoneNumber: String,
    val isEmergency: Boolean,
    val language: PromptLanguage
)

class ConfirmationActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady by mutableStateOf(false)
    private var ttsStatusMessage by mutableStateOf<String?>(null)
    private var hasAutoSpokenForCurrentRequest = false

    private var requestState by mutableStateOf(
        ConfirmationRequest(
            contactId = -1L,
            contactName = "",
            phoneNumber = "",
            isEmergency = false,
            language = PromptLanguage.EN
        )
    )
    private var preferDirectCall by mutableStateOf(false)
    private lateinit var preferences: SahayaPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenDisplay()
        enableEdgeToEdge()

        preferences = SahayaPreferences(this)
        applyIntent(intent)

        // Load saved preferences (direct-call toggle & default language if not passed in intent).
        lifecycleScope.launch {
            val settings = preferences.settingsFlow.first()
            preferDirectCall = settings.useDirectCall
            if (!intent.hasExtra(EXTRA_LANGUAGE_CODE)) {
                requestState = requestState.copy(language = settings.promptLanguage)
            }
            maybeAutoSpeak()
        }

        // Offline Android TextToSpeech initialization.
        textToSpeech = TextToSpeech(this, this)

        setContent {
            SahayaTheme {
                ConfirmationCardScreen(
                    contactName = requestState.contactName,
                    phoneNumber = requestState.phoneNumber,
                    isEmergency = requestState.isEmergency,
                    language = requestState.language,
                    isDirectCallMode = preferDirectCall && CallExecutor.hasCallPhonePermission(this),
                    ttsStatusMessage = ttsStatusMessage,
                    onSelectLanguage = { selected ->
                        requestState = requestState.copy(language = selected)
                        lifecycleScope.launch {
                            preferences.setPromptLanguage(selected)
                        }
                        speakPrompt(selected)
                    },
                    onReadAloud = {
                        speakPrompt(requestState.language)
                    },
                    onConfirmCall = {
                        confirmAndCall()
                    },
                    onCancel = {
                        stopSpeech()
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        hasAutoSpokenForCurrentRequest = false
        applyIntent(intent)
        maybeAutoSpeak()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            ttsStatusMessage = null
            maybeAutoSpeak()
        } else {
            isTtsReady = false
            ttsStatusMessage = "Voice read-aloud unavailable on this device."
        }
    }

    override fun onDestroy() {
        stopSpeech()
        textToSpeech?.shutdown()
        textToSpeech = null
        super.onDestroy()
    }

    private fun configureLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    private fun applyIntent(intent: Intent) {
        val contactId = intent.getLongExtra(EXTRA_CONTACT_ID, -1L)
        val contactName = intent.getStringExtra(EXTRA_CONTACT_NAME).orEmpty()
        val phoneNumber = intent.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty()
        val isEmergency = intent.getBooleanExtra(EXTRA_IS_EMERGENCY, false)
        val language = if (intent.hasExtra(EXTRA_LANGUAGE_CODE)) {
            PromptLanguage.fromCode(intent.getStringExtra(EXTRA_LANGUAGE_CODE))
        } else {
            requestState.language
        }

        requestState = ConfirmationRequest(
            contactId = contactId,
            contactName = contactName,
            phoneNumber = phoneNumber,
            isEmergency = isEmergency,
            language = language
        )
    }

    private fun maybeAutoSpeak() {
        if (isTtsReady && !hasAutoSpokenForCurrentRequest) {
            hasAutoSpokenForCurrentRequest = true
            speakPrompt(requestState.language)
        }
    }

    private fun speakPrompt(language: PromptLanguage) {
        val tts = textToSpeech
        if (!isTtsReady || tts == null) {
            ttsStatusMessage = "Voice read-aloud is still starting."
            return
        }

        val targetLocale = Locale.forLanguageTag(language.localeTag)
        val langResult = tts.setLanguage(targetLocale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
            langResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            tts.setLanguage(Locale.ENGLISH)
            ttsStatusMessage = "${language.displayName} offline voice not installed — using English."
        } else {
            ttsStatusMessage = null
        }

        tts.setSpeechRate(0.9f)
        val copy = CallPromptBuilder.build(
            contactName = requestState.contactName,
            language = language,
            isEmergency = requestState.isEmergency
        )
        tts.speak(copy.speakableText, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID_CONFIRM)
    }

    private fun stopSpeech() {
        textToSpeech?.stop()
    }

    private fun confirmAndCall() {
        stopSpeech()
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguardManager?.isKeyguardLocked == true) {
            keyguardManager.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        performCallAndClose()
                    }

                    override fun onDismissCancelled() {
                        // Stay on confirmation card if user cancelled unlocking.
                    }

                    override fun onDismissError() {
                        performCallAndClose()
                    }
                }
            )
        } else {
            performCallAndClose()
        }
    }

    private fun performCallAndClose() {
        val result = CallExecutor.executeCall(
            context = this,
            rawPhoneNumber = requestState.phoneNumber,
            preferDirectCall = preferDirectCall
        )
        when (result) {
            is CallResult.Launched -> finish()
            CallResult.InvalidPhoneNumber -> {
                Toast.makeText(this, "Invalid phone number.", Toast.LENGTH_LONG).show()
            }

            CallResult.NoDialerAvailable -> {
                Toast.makeText(this, "No phone app available.", Toast.LENGTH_LONG).show()
            }
        }
    }

    companion object {
        const val EXTRA_CONTACT_ID = "extra_contact_id"
        const val EXTRA_CONTACT_NAME = "extra_contact_name"
        const val EXTRA_PHONE_NUMBER = "extra_phone_number"
        const val EXTRA_IS_EMERGENCY = "extra_is_emergency"
        const val EXTRA_LANGUAGE_CODE = "extra_language_code"

        private const val UTTERANCE_ID_CONFIRM = "sahaya_confirm_prompt"

        fun createIntent(
            context: Context,
            contactId: Long,
            contactName: String,
            phoneNumber: String,
            isEmergency: Boolean = false,
            language: PromptLanguage? = null
        ): Intent {
            return Intent(context, ConfirmationActivity::class.java).apply {
                // Unique data URI prevents PendingIntent collisions between widget tiles.
                val kind = if (isEmergency) "sos" else "contact"
                data = Uri.parse("sahaya://confirm/$kind/$contactId")
                putExtra(EXTRA_CONTACT_ID, contactId)
                putExtra(EXTRA_CONTACT_NAME, contactName)
                putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
                putExtra(EXTRA_IS_EMERGENCY, isEmergency)
                if (language != null) {
                    putExtra(EXTRA_LANGUAGE_CODE, language.code)
                }
            }
        }
    }
}

@Composable
private fun ConfirmationCardScreen(
    contactName: String,
    phoneNumber: String,
    isEmergency: Boolean,
    language: PromptLanguage,
    isDirectCallMode: Boolean,
    ttsStatusMessage: String?,
    onSelectLanguage: (PromptLanguage) -> Unit,
    onReadAloud: () -> Unit,
    onConfirmCall: () -> Unit,
    onCancel: () -> Unit
) {
    val copy = CallPromptBuilder.build(
        contactName = contactName,
        language = language,
        isEmergency = isEmergency
    )
    val confirmColor = if (isEmergency) SahayaEmergencyRed else SahayaConfirmGreen

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SahayaDarkTeal)
            .safeDrawingPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Language selector row (EN / KN / HI)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PromptLanguage.entries.forEach { option ->
                    val isSelected = option == language
                    Button(
                        onClick = { onSelectLanguage(option) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) SahayaLightTile else SahayaMidTeal,
                            contentColor = if (isSelected) SahayaDarkTeal else SahayaLightTile
                        ),
                        border = if (isSelected) null else BorderStroke(1.dp, SahayaLightTile)
                    ) {
                        Text(
                            text = option.code,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // High-contrast confirmation card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = SahayaLightTile
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (isEmergency) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SahayaEmergencyRed
                        ) {
                            Text(
                                text = copy.emergencyBadge,
                                color = SahayaWhite,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Text(
                        text = copy.promptText,
                        color = SahayaOnLight,
                        fontSize = 30.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    if (phoneNumber.isNotBlank()) {
                        Text(
                            text = phoneNumber,
                            color = SahayaOnLightMuted,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }

                    Text(
                        text = if (isDirectCallMode) {
                            "Direct call enabled"
                        } else {
                            "Safe mode: opens dialer"
                        },
                        color = SahayaOnLightMuted,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedButton(
                        onClick = onReadAloud,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 60.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(2.dp, SahayaDarkTeal),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SahayaWhite,
                            contentColor = SahayaDarkTeal
                        )
                    ) {
                        Text(
                            text = "\uD83D\uDD0A  ${copy.readAloudLabel}",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (!ttsStatusMessage.isNullOrBlank()) {
                        Text(
                            text = ttsStatusMessage,
                            color = SahayaOnLightMuted,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Huge YES — CALL button
            Button(
                onClick = onConfirmCall,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 78.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = confirmColor,
                    contentColor = SahayaWhite
                )
            ) {
                Text(
                    text = copy.yesCallLabel,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
            }

            // Huge CANCEL button
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(2.dp, SahayaLightTile),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SahayaLightTile,
                    contentColor = SahayaDarkTeal
                )
            ) {
                Text(
                    text = copy.cancelLabel,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ConfirmationCardPreview() {
    SahayaTheme {
        ConfirmationCardScreen(
            contactName = "Amma",
            phoneNumber = "+91 98765 43210",
            isEmergency = false,
            language = PromptLanguage.EN,
            isDirectCallMode = false,
            ttsStatusMessage = null,
            onSelectLanguage = {},
            onReadAloud = {},
            onConfirmCall = {},
            onCancel = {}
        )
    }
}
