package com.example.sahaya

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.glance.appwidget.updateAll
import com.example.sahaya.calling.CallExecutor
import com.example.sahaya.data.NicknamesCodec
import com.example.sahaya.data.SahayaDatabase
import com.example.sahaya.data.SahayaPreferences
import com.example.sahaya.data.SahayaSettings
import com.example.sahaya.data.TrustedContact
import com.example.sahaya.ui.confirm.ConfirmationActivity
import com.example.sahaya.ui.confirm.PromptLanguage
import com.example.sahaya.ui.theme.SahayaConfirmGreen
import com.example.sahaya.ui.theme.SahayaDarkTeal
import com.example.sahaya.ui.theme.SahayaEmergencyRed
import com.example.sahaya.ui.theme.SahayaLightTile
import com.example.sahaya.ui.theme.SahayaMidTeal
import com.example.sahaya.ui.theme.SahayaOnLight
import com.example.sahaya.ui.theme.SahayaOnLightMuted
import com.example.sahaya.ui.theme.SahayaSoftDivider
import com.example.sahaya.ui.theme.SahayaTheme
import com.example.sahaya.ui.theme.SahayaWhite
import com.example.sahaya.widget.SahayaGlanceWidget
import kotlinx.coroutines.launch

private data class WidgetAppOption(
    val id: String,
    val name: String,
    val subtitle: String,
    val icon: String,
    val accent: Color,
    val bg: Color
)

private val WIDGET_APP_OPTIONS = listOf(
    WidgetAppOption("whatsapp", "WhatsApp", "Family chats & video calls", "💬", Color(0xFF218838), Color(0xFFEAF7EE)),
    WidgetAppOption("camera",   "Camera",   "Take photos & video",        "📷", Color(0xFFE07A16), Color(0xFFFFF3E6)),
    WidgetAppOption("gallery",  "Gallery",  "View saved photos",          "🖼️", Color(0xFF8E24AA), Color(0xFFF6ECFA)),
    WidgetAppOption("youtube",  "YouTube",  "Videos & music",             "▶️", Color(0xFFD81B60), Color(0xFFFDECF2)),
    WidgetAppOption("phone",    "Phone",    "Keypad & call history",      "📞", Color(0xFF1565C0), Color(0xFFEAF2FC)),
    WidgetAppOption("uber",     "Uber",     "Book rides easily",          "🚗", Color(0xFF00695C), Color(0xFFE0F2F1))
)

class MainActivity : ComponentActivity() {

    private var showSpeakPlaceholder by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        showSpeakPlaceholder = intent.getBooleanExtra(EXTRA_OPEN_SPEAK_PLACEHOLDER, false)

        val database = SahayaDatabase.getInstance(this)
        val dao = database.trustedContactDao()
        val preferences = SahayaPreferences(this)

        setContent {
            SahayaTheme {
                val contacts by dao.getAll().collectAsState(initial = emptyList())
                val settings by preferences.settingsFlow.collectAsState(initial = SahayaSettings())
                val coroutineScope = rememberCoroutineScope()
                val context = LocalContext.current

                CaregiverSetupScreen(
                    contacts = contacts,
                    settings = settings,
                    showSpeakPlaceholder = showSpeakPlaceholder,
                    onDismissSpeakPlaceholder = { showSpeakPlaceholder = false },
                    onSelectLanguage = { language ->
                        coroutineScope.launch {
                            preferences.setPromptLanguage(language)
                            SahayaGlanceWidget().updateAll(context)
                        }
                    },
                    onToggleDirectCall = { enabled ->
                        coroutineScope.launch {
                            preferences.setUseDirectCall(enabled)
                        }
                    },
                    onToggleWidgetApp = { appId, enabled ->
                        coroutineScope.launch {
                            preferences.toggleWidgetApp(appId, enabled)
                            SahayaGlanceWidget().updateAll(context)
                        }
                    },
                    onSaveContact = { contact ->
                        coroutineScope.launch {
                            if (contact.id == 0L) {
                                dao.insert(contact)
                            } else {
                                dao.update(contact)
                            }
                            SahayaGlanceWidget().updateAll(context)
                        }
                    },
                    onDeleteContact = { contact ->
                        coroutineScope.launch {
                            dao.delete(contact)
                            SahayaGlanceWidget().updateAll(context)
                        }
                    },
                    onTestConfirmationCard = { contact ->
                        val confirmIntent = ConfirmationActivity.createIntent(
                            context = context,
                            contactId = contact.id,
                            contactName = contact.displayName,
                            phoneNumber = contact.phoneNumber,
                            isEmergency = contact.isEmergency,
                            language = settings.promptLanguage
                        )
                        context.startActivity(confirmIntent)
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_SPEAK_PLACEHOLDER, false)) {
            showSpeakPlaceholder = true
        }
    }

    companion object {
        const val EXTRA_OPEN_SPEAK_PLACEHOLDER = "extra_open_speak_placeholder"
    }
}

@Composable
private fun CaregiverSetupScreen(
    contacts: List<TrustedContact>,
    settings: SahayaSettings,
    showSpeakPlaceholder: Boolean,
    onDismissSpeakPlaceholder: () -> Unit,
    onSelectLanguage: (PromptLanguage) -> Unit,
    onToggleDirectCall: (Boolean) -> Unit,
    onToggleWidgetApp: (String, Boolean) -> Unit,
    onSaveContact: (TrustedContact) -> Unit,
    onDeleteContact: (TrustedContact) -> Unit,
    onTestConfirmationCard: (TrustedContact) -> Unit
) {
    val context = LocalContext.current
    var editorVisible by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<TrustedContact?>(null) }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleDirectCall(true)
            Toast.makeText(context, "Direct calling enabled.", Toast.LENGTH_SHORT).show()
        } else {
            onToggleDirectCall(false)
            Toast.makeText(
                context,
                "Permission denied — keeping safe dialer mode.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val primaryCount = contacts.count { it.isPrimaryWidgetTile }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SahayaDarkTeal)
            .safeDrawingPadding()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Sahaya",
                        color = SahayaLightTile,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Caregiver Setup • 100% Offline",
                        color = SahayaLightTile,
                        fontSize = 20.sp
                    )
                }
            }

            if (showSpeakPlaceholder) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = SahayaLightTile
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Speak Button (Coming Soon)",
                                color = SahayaOnLight,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Offline voice matching will be added in a future sprint. Use the SOS or contact tiles on the widget for now.",
                                color = SahayaOnLightMuted,
                                fontSize = 20.sp
                            )
                            Button(
                                onClick = onDismissSpeakPlaceholder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SahayaDarkTeal,
                                    contentColor = SahayaLightTile
                                )
                            ) {
                                Text(
                                    text = "Got It",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            item {
                WidgetAppsCard(
                    enabledApps = settings.enabledWidgetApps,
                    onToggleApp = onToggleWidgetApp
                )
            }

            item {
                SettingsCard(
                    settings = settings,
                    onSelectLanguage = onSelectLanguage,
                    onDirectCallSwitchChanged = { requested ->
                        if (requested) {
                            if (CallExecutor.hasCallPhonePermission(context)) {
                                onToggleDirectCall(true)
                            } else {
                                callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
                            }
                        } else {
                            onToggleDirectCall(false)
                        }
                    }
                )
            }

            item {
                Button(
                    onClick = {
                        editingContact = null
                        editorVisible = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SahayaConfirmGreen,
                        contentColor = SahayaWhite
                    )
                ) {
                    Text(
                        text = "+ Add Trusted Contact",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item {
                Text(
                    text = "Trusted Contacts (${contacts.size}) • Widget tiles: $primaryCount / 3",
                    color = SahayaLightTile,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (contacts.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = SahayaLightTile
                    ) {
                        Text(
                            text = "No trusted contacts yet. Add contacts here and mark up to 3 as Primary Widget Tiles.",
                            color = SahayaOnLightMuted,
                            fontSize = 20.sp,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(items = contacts, key = { it.id }) { contact ->
                    TrustedContactCard(
                        contact = contact,
                        onTestCard = { onTestConfirmationCard(contact) },
                        onEdit = {
                            editingContact = contact
                            editorVisible = true
                        },
                        onDelete = { onDeleteContact(contact) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (editorVisible) {
        ContactEditorDialog(
            initialContact = editingContact,
            onDismiss = { editorVisible = false },
            onSave = { contact ->
                onSaveContact(contact)
                editorVisible = false
            }
        )
    }
}

@Composable
private fun WidgetAppsCard(
    enabledApps: Set<String>,
    onToggleApp: (String, Boolean) -> Unit
) {
    val activeCount = WIDGET_APP_OPTIONS.count { it.id in enabledApps }
    val isCompact = activeCount > 4

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SahayaWhite
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "My Home Widget Apps",
                    color = SahayaOnLight,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF1C6BA0)
                ) {
                    Text(
                        text = "$activeCount/6",
                        color = SahayaWhite,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFEAF2F4)
            ) {
                Text(
                    text = if (isCompact) {
                        "Layout: Compact 2×3 pills (5–6 apps enabled)"
                    } else {
                        "Layout: Large 2×2 tiles (best for readability)"
                    },
                    color = SahayaOnLight,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            WIDGET_APP_OPTIONS.forEach { app ->
                val isEnabled = app.id in enabledApps
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isEnabled) app.bg else Color(0xFFF7F9FA),
                    border = BorderStroke(
                        width = 2.dp,
                        color = if (isEnabled) app.accent else Color(0xFFDCE5E9)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(app.accent, RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = app.icon, fontSize = 19.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = app.name,
                                color = SahayaOnLight,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = app.subtitle,
                                color = SahayaOnLightMuted,
                                fontSize = 13.sp
                            )
                        }
                        Switch(
                            checked = isEnabled,
                            onCheckedChange = { checked -> onToggleApp(app.id, checked) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = SahayaWhite,
                                checkedTrackColor = app.accent,
                                uncheckedThumbColor = SahayaDarkTeal,
                                uncheckedTrackColor = SahayaSoftDivider
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    settings: SahayaSettings,
    onSelectLanguage: (PromptLanguage) -> Unit,
    onDirectCallSwitchChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val hasCallPermission = CallExecutor.hasCallPhonePermission(context)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SahayaLightTile
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Voice Prompt Language",
                color = SahayaOnLight,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PromptLanguage.entries.forEach { option ->
                    val isSelected = settings.promptLanguage == option
                    Button(
                        onClick = { onSelectLanguage(option) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) SahayaDarkTeal else SahayaWhite,
                            contentColor = if (isSelected) SahayaLightTile else SahayaDarkTeal
                        ),
                        border = if (isSelected) null else BorderStroke(2.dp, SahayaDarkTeal)
                    ) {
                        Text(
                            text = option.code,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            HorizontalDivider(color = SahayaSoftDivider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Direct Call (ACTION_CALL)",
                        color = SahayaOnLight,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (settings.useDirectCall && hasCallPermission) {
                            "Places call immediately after YES"
                        } else {
                            "Off (Safe default: opens dialer)"
                        },
                        color = SahayaOnLightMuted,
                        fontSize = 18.sp
                    )
                }
                Switch(
                    checked = settings.useDirectCall && hasCallPermission,
                    onCheckedChange = onDirectCallSwitchChanged,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SahayaWhite,
                        checkedTrackColor = SahayaConfirmGreen,
                        uncheckedThumbColor = SahayaDarkTeal,
                        uncheckedTrackColor = SahayaSoftDivider
                    )
                )
            }
        }
    }
}

@Composable
private fun TrustedContactCard(
    contact: TrustedContact,
    onTestCard: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val nicknamesDisplay = NicknamesCodec.toCommaSeparated(contact.nicknamesJson)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SahayaLightTile
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = contact.displayName,
                color = SahayaOnLight,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = contact.phoneNumber,
                color = SahayaOnLightMuted,
                fontSize = 20.sp
            )

            if (nicknamesDisplay.isNotBlank()) {
                Text(
                    text = "Nicknames: $nicknamesDisplay",
                    color = SahayaOnLightMuted,
                    fontSize = 18.sp
                )
            }

            if (contact.isEmergency || contact.isPrimaryWidgetTile) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (contact.isEmergency) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SahayaEmergencyRed
                        ) {
                            Text(
                                text = "SOS",
                                color = SahayaWhite,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (contact.isPrimaryWidgetTile) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SahayaDarkTeal
                        ) {
                            Text(
                                text = "WIDGET TILE",
                                color = SahayaLightTile,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Button(
                onClick = onTestCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SahayaMidTeal,
                    contentColor = SahayaLightTile
                )
            ) {
                Text(
                    text = "Test Confirmation Card",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(2.dp, SahayaDarkTeal),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = SahayaWhite,
                        contentColor = SahayaDarkTeal
                    )
                ) {
                    Text(
                        text = "Edit",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onDelete,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SahayaEmergencyRed,
                        contentColor = SahayaWhite
                    )
                ) {
                    Text(
                        text = "Delete",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactEditorDialog(
    initialContact: TrustedContact?,
    onDismiss: () -> Unit,
    onSave: (TrustedContact) -> Unit
) {
    var displayName by remember { mutableStateOf(initialContact?.displayName.orEmpty()) }
    var phoneNumber by remember { mutableStateOf(initialContact?.phoneNumber.orEmpty()) }
    var nicknames by remember {
        mutableStateOf(
            initialContact?.let { NicknamesCodec.toCommaSeparated(it.nicknamesJson) }.orEmpty()
        )
    }
    var isEmergency by remember { mutableStateOf(initialContact?.isEmergency ?: false) }
    var isPrimaryWidgetTile by remember {
        mutableStateOf(initialContact?.isPrimaryWidgetTile ?: true)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = SahayaOnLight,
        unfocusedTextColor = SahayaOnLight,
        focusedBorderColor = SahayaDarkTeal,
        unfocusedBorderColor = SahayaOnLightMuted,
        focusedLabelColor = SahayaDarkTeal,
        unfocusedLabelColor = SahayaOnLightMuted,
        cursorColor = SahayaDarkTeal
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = SahayaLightTile
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = if (initialContact == null) "Add Contact" else "Edit Contact",
                    color = SahayaOnLight,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        validationError = null
                    },
                    label = { Text("Display Name", fontSize = 18.sp) },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = {
                        phoneNumber = it
                        validationError = null
                    },
                    label = { Text("Phone Number", fontSize = 18.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = nicknames,
                    onValueChange = { nicknames = it },
                    label = { Text("Nicknames (comma-separated)", fontSize = 18.sp) },
                    singleLine = true,
                    colors = textFieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Emergency SOS contact",
                        color = SahayaOnLight,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = isEmergency,
                        onCheckedChange = { isEmergency = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = SahayaWhite,
                            checkedTrackColor = SahayaEmergencyRed,
                            uncheckedThumbColor = SahayaDarkTeal,
                            uncheckedTrackColor = SahayaSoftDivider
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Primary Widget Tile",
                            color = SahayaOnLight,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Up to 3 shown on widget",
                            color = SahayaOnLightMuted,
                            fontSize = 16.sp
                        )
                    }
                    Switch(
                        checked = isPrimaryWidgetTile,
                        onCheckedChange = { isPrimaryWidgetTile = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = SahayaWhite,
                            checkedTrackColor = SahayaConfirmGreen,
                            uncheckedThumbColor = SahayaDarkTeal,
                            uncheckedTrackColor = SahayaSoftDivider
                        )
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        color = SahayaEmergencyRed,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(2.dp, SahayaDarkTeal),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SahayaWhite,
                            contentColor = SahayaDarkTeal
                        )
                    ) {
                        Text(
                            text = "Cancel",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = {
                            val cleanName = displayName.trim()
                            val cleanNumber = CallExecutor.sanitizePhoneNumber(phoneNumber)
                            when {
                                cleanName.isEmpty() -> {
                                    validationError = "Please enter a contact name."
                                }

                                cleanNumber.isEmpty() -> {
                                    validationError = "Please enter a valid phone number."
                                }

                                else -> {
                                    onSave(
                                        TrustedContact(
                                            id = initialContact?.id ?: 0L,
                                            displayName = cleanName,
                                            phoneNumber = phoneNumber.trim(),
                                            nicknamesJson = NicknamesCodec.fromCommaSeparated(nicknames),
                                            isEmergency = isEmergency,
                                            isPrimaryWidgetTile = isPrimaryWidgetTile
                                        )
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SahayaConfirmGreen,
                            contentColor = SahayaWhite
                        )
                    ) {
                        Text(
                            text = "Save",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
