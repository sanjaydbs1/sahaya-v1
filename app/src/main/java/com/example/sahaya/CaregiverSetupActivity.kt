package com.example.sahaya

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
import com.example.sahaya.data.QuickContact
import com.example.sahaya.data.SahayaDataStore
import com.example.sahaya.widget.SahayaGlanceWidget
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

class CaregiverSetupActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)

        setContent {
            var isUnlocked by remember { mutableStateOf(false) }

            if (!isUnlocked) {
                LongPressUnlockGate(onUnlocked = { isUnlocked = true })
            } else {
                CaregiverSetupScreen(
                    onTestVoice = { testOfflineVoice() },
                    onExit = { finish() }
                )
            }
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

    private fun testOfflineVoice() {
        tts?.stop()
        tts?.speak(
            "Hello! This is how Sahaya reads your messages aloud. Calm, clear, and completely offline.",
            TextToSpeech.QUEUE_FLUSH,
            null,
            "voice_test"
        )
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun LongPressUnlockGate(onUnlocked: () -> Unit) {
    var isHolding by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isHolding) {
        if (isHolding) {
            val steps = 25 // 2.5 seconds total (100ms per step)
            for (i in 1..steps) {
                delay(100L)
                progress = i.toFloat() / steps
            }
            onUnlocked()
        } else {
            progress = 0f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1B1E))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "Caregiver Setup",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                "Press and hold for 2.5 seconds to unlock",
                color = Color(0xFFB2DFDB),
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.height(28.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isHolding) Color(0xFFF59E0B) else Color(0xFF1B4349))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                isHolding = true
                                tryAwaitRelease()
                                isHolding = false
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isHolding) "Hold... ${(progress * 100).toInt()}%" else "Hold to Open Setup",
                    color = if (isHolding) Color(0xFF0D1B1E) else Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CaregiverSetupScreen(
    onTestVoice: () -> Unit,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showAppPicker by remember { mutableStateOf(false) }
    var appWarning by remember { mutableStateOf<String?>(null) }
    var quickContacts by remember { mutableStateOf<List<QuickContact>>(emptyList()) }
    var selectedApps by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var directCallEnabled by remember { mutableStateOf(true) }
    var contactWarning by remember { mutableStateOf<String?>(null) }
    var pendingPhotoContactIndex by remember { mutableStateOf<Int?>(null) }

    // Load current preferences
    LaunchedEffect(Unit) {
        val prefs = SahayaDataStore.load(context).first()
        quickContacts = prefs.quickContacts.take(3)
        selectedApps = prefs.selectedApps.take(3)
        directCallEnabled = prefs.directCallEnabled
    }

    fun persistAndRefreshWidget() {
        scope.launch {
            SahayaDataStore.save(
                context = context,
                quickContacts = quickContacts,
                selectedApps = selectedApps,
                directCallEnabled = directCallEnabled
            )
            // Instant widget refresh (eliminates lag)
            SahayaGlanceWidget().updateAll(context)
        }
    }

    // 1. Zero-Permission Contact Picker
    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri: Uri? = result.data?.data
        if (uri != null) {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0) ?: "Contact"
                    val number = cursor.getString(1) ?: ""
                    if (quickContacts.size >= 3) {
                        contactWarning = "Maximum 3 Quick Call contacts allowed. Remove one first."
                    } else {
                        quickContacts = quickContacts + QuickContact(name = name, number = number, photoPath = null)
                        contactWarning = null
                        persistAndRefreshWidget()
                    }
                }
            }
        }
    }

    // 2. Zero-Permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val idx = pendingPhotoContactIndex
        if (uri != null && idx != null && idx in quickContacts.indices) {
            try {
                val destFile = File(context.filesDir, "quick_contact_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
                val updated = quickContacts.toMutableList()
                updated[idx] = updated[idx].copy(photoPath = destFile.absolutePath)
                quickContacts = updated
                persistAndRefreshWidget()
            } catch (_: Exception) {
                Toast.makeText(context, "Could not save photo", Toast.LENGTH_SHORT).show()
            }
        }
        pendingPhotoContactIndex = null
    }

    // 3. Offline JSON Export
    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val json = JSONObject().apply {
                    put("directCallEnabled", directCallEnabled)
                    put("quickContacts", JSONArray().apply {
                        quickContacts.forEach { c ->
                            put(JSONObject().apply {
                                put("name", c.name)
                                put("number", c.number)
                                put("photoPath", c.photoPath ?: "")
                            })
                        }
                    })
                    put("selectedApps", JSONArray().apply {
                        selectedApps.forEach { (pkg, label) ->
                            put(JSONObject().apply {
                                put("package", pkg)
                                put("label", label)
                            })
                        }
                    })
                }
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(json.toString(2).toByteArray())
                }
                Toast.makeText(context, "Backup exported", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 4. Offline JSON Import
    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: return@rememberLauncherForActivityResult
                val json = JSONObject(text)
                directCallEnabled = json.optBoolean("directCallEnabled", true)

                val loadedContacts = mutableListOf<QuickContact>()
                val cArr = json.optJSONArray("quickContacts") ?: JSONArray()
                for (i in 0 until minOf(cArr.length(), 3)) {
                    val obj = cArr.getJSONObject(i)
                    val path = obj.optString("photoPath").ifBlank { null }
                    loadedContacts.add(QuickContact(obj.getString("name"), obj.getString("number"), path))
                }
                quickContacts = loadedContacts

                val loadedApps = mutableListOf<Pair<String, String>>()
                val aArr = json.optJSONArray("selectedApps") ?: JSONArray()
                for (i in 0 until minOf(aArr.length(), 3)) {
                    val obj = aArr.getJSONObject(i)
                    loadedApps.add(obj.getString("package") to obj.getString("label"))
                }
                selectedApps = loadedApps

                persistAndRefreshWidget()
                Toast.makeText(context, "Backup restored", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Invalid backup file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1B1E))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Caregiver Setup", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = onExit) {
                    Text("Done", color = Color(0xFFFBBF24), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                "Layout: 3 vertical app pills + permanent Messages & Phone",
                color = Color(0xFFB2DFDB),
                fontSize = 14.sp
            )
        }

        // QUICK CALL SECTION (Cap: 3)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF132D31))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Quick Call (${quickContacts.size}/3)",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = {
                                if (quickContacts.size >= 3) {
                                    contactWarning = "Maximum 3 Quick Call contacts allowed. Remove one first."
                                } else {
                                    contactWarning = null
                                    val pickIntent = Intent(
                                        Intent.ACTION_PICK,
                                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI
                                    )
                                    contactPickerLauncher.launch(pickIntent)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F545A))
                        ) {
                            Text("+ Add", color = Color.White)
                        }
                    }

                    if (contactWarning != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            contactWarning!!,
                            color = Color(0xFFF59E0B),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    quickContacts.forEachIndexed { index, contact ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val bmp = remember(contact.photoPath) {
                                contact.photoPath?.let { p ->
                                    val f = File(p)
                                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                                }
                            }
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = contact.name,
                                    modifier = Modifier.size(40.dp).clip(CircleShape)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1F4E54)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        contact.name.take(2).uppercase(),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(contact.number, color = Color(0xFFB2DFDB), fontSize = 13.sp)
                            }
                            TextButton(onClick = {
                                pendingPhotoContactIndex = index
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }) {
                                Text("Photo", color = Color(0xFFFBBF24))
                            }
                            TextButton(onClick = {
                                quickContacts = quickContacts.toMutableList().apply { removeAt(index) }
                                contactWarning = null
                                persistAndRefreshWidget()
                            }) {
                                Text("Remove", color = Color(0xFFF87171))
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFF1F4E54), modifier = Modifier.padding(vertical = 8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Direct Call Action", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text("Dial immediately when confirming Yes", color = Color(0xFFB2DFDB), fontSize = 13.sp)
                        }
                        Switch(
                            checked = directCallEnabled,
                            onCheckedChange = {
                                directCallEnabled = it
                                persistAndRefreshWidget()
                            }
                        )
                    }
                }
            }
        }

        // SELECTED APPS SECTION (Cap: 3/3)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF132D31))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Widget App Pills (${selectedApps.size}/3)",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = {
                                if (selectedApps.size >= 3) {
                                    appWarning = "Maximum 3 app pills allowed. Remove one first."
                                } else {
                                    appWarning = null
                                    showAppPicker = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F545A))
                        ) {
                            Text("+ Add", color = Color.White)
                        }
                    }

                    if (appWarning != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            appWarning!!,
                            color = Color(0xFFF59E0B),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Changes update the home-screen widget immediately.",
                        color = Color(0xFFB2DFDB),
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    selectedApps.forEachIndexed { idx, (_, label) ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = Color.White, fontSize = 16.sp)
                            TextButton(onClick = {
                                selectedApps = selectedApps.toMutableList().apply { removeAt(idx) }
                                appWarning = null
                                persistAndRefreshWidget()
                            }) {
                                Text("Remove", color = Color(0xFFF87171))
                            }
                        }
                    }
                }
            }
        }

        // VOICE TEST & BACKUP
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF132D31))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Voice & Backup", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)

                    Button(
                        onClick = onTestVoice,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1F545A))
                    ) {
                        Text("🔊 Test Offline Voice", color = Color.White, fontSize = 16.sp)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { exportJsonLauncher.launch("sahaya_backup.json") },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B4349))
                        ) {
                            Text("Export JSON", color = Color.White)
                        }
                        Button(
                            onClick = { importJsonLauncher.launch(arrayOf("application/json")) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B4349))
                        ) {
                            Text("Restore JSON", color = Color.White)
                        }
                    }
                }
            }
        }
    }
    if (showAppPicker) {
        val installedApps = remember {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            pm.queryIntentActivities(mainIntent, 0)
                .map { ri ->
                    val pkg = ri.activityInfo.packageName
                    val label = ri.loadLabel(pm).toString()
                    pkg to label
                }
                .filter { (pkg, _) -> pkg != context.packageName }
                .distinctBy { (pkg, _) -> pkg }
                .sortedBy { (_, label) -> label.lowercase() }
        }

        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            containerColor = Color(0xFF132D31),
            title = {
                Text("Select App Shortcut", color = Color.White, fontWeight = FontWeight.Bold)
            },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(installedApps.size) { index ->
                        val (pkg, label) = installedApps[index]
                        val alreadyAdded = selectedApps.any { it.first == pkg }
                        TextButton(
                            onClick = {
                                if (!alreadyAdded && selectedApps.size < 3) {
                                    selectedApps = selectedApps + (pkg to label)
                                    appWarning = null
                                    persistAndRefreshWidget()
                                    showAppPicker = false
                                }
                            },
                            enabled = !alreadyAdded,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    label,
                                    color = if (alreadyAdded) Color(0xFF6B8E92) else Color.White,
                                    fontSize = 16.sp
                                )
                                if (alreadyAdded) {
                                    Text("Added", color = Color(0xFFFBBF24), fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppPicker = false }) {
                    Text("Close", color = Color(0xFFFBBF24))
                }
            }
        )
    }
}
