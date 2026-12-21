package com.example.sahaya.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.sahaya.MainActivity
import com.example.sahaya.data.SahayaDatabase
import com.example.sahaya.data.SahayaPreferences
import com.example.sahaya.data.TrustedContact
import com.example.sahaya.ui.confirm.ConfirmationActivity
import com.example.sahaya.ui.confirm.PromptLanguage
import com.example.sahaya.ui.sms.SmsReaderActivity
import kotlinx.coroutines.flow.first

private val CardWhite = Color(0xFFFFFFFF)
private val TextDark = Color(0xFF14222B)
private val TextMuted = Color(0xFF5A6B75)
private val OfflinePillBg = Color(0xFFEAF2F4)

private val TorchOffBg = Color(0xFF14222B)
private val TorchOffText = Color(0xFFFFFFFF)
private val TorchOnBg = Color(0xFFF59E0B)
private val TorchOnText = Color(0xFF14222B)

private val SmsBorder = Color(0xFF0F3D3E)
private val SmsBg = Color(0xFFE6F0F0)

private val ContactBorder0 = Color(0xFF6F5643)
private val ContactBg0 = Color(0xFFF6F2EF)
private val ContactBorder1 = Color(0xFF4943A6)
private val ContactBg1 = Color(0xFFF1F0FA)
private val ContactBorder2 = Color(0xFF1C6BA0)
private val ContactBg2 = Color(0xFFEDF5FA)

private val SosRed = Color(0xFFD93025)
private val SosWhite = Color(0xFFFFFFFF)

private val SLOT_COLORS = listOf(
    Color(0xFF218838) to Color(0xFFEAF7EE), // Green
    Color(0xFFE07A16) to Color(0xFFFFF3E6), // Orange
    Color(0xFF8E24AA) to Color(0xFFF6ECFA), // Purple
    Color(0xFFD81B60) to Color(0xFFFDECF2), // Magenta
    Color(0xFF1565C0) to Color(0xFFEAF2FC), // Blue
    Color(0xFF00695C) to Color(0xFFE0F2F1)  // Teal
)

private val TORCH_ON_KEY = booleanPreferencesKey("torch_on")

private data class ResolvedWidgetApp(
    val packageName: String,
    val label: String,
    val accent: Color,
    val bg: Color,
    val icon: Bitmap?
)

class ToggleTorchAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val torchCameraId = cameraManager?.cameraIdList?.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
            hasFlash && lensFacing == CameraCharacteristics.LENS_FACING_BACK
        } ?: cameraManager?.cameraIdList?.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }

        if (cameraManager == null || torchCameraId == null) {
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, "Flashlight not available on this device", Toast.LENGTH_SHORT).show()
            }
            return
        }

        var nextState = false
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            val current = prefs[TORCH_ON_KEY] ?: false
            nextState = !current
            prefs.toMutablePreferences().apply {
                this[TORCH_ON_KEY] = nextState
            }
        }

        try {
            cameraManager.setTorchMode(torchCameraId, nextState)
        } catch (_: Exception) {
            updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                prefs.toMutablePreferences().apply {
                    this[TORCH_ON_KEY] = false
                }
            }
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(context, "Camera is currently in use", Toast.LENGTH_SHORT).show()
            }
        }

        SahayaGlanceWidget().update(context, glanceId)
    }
}

class SahayaGlanceWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = SahayaDatabase.getInstance(context).trustedContactDao()
        val primaryContacts = dao.getPrimaryWidgetContactsOnce()
        val emergencyContact = dao.getEmergencyContactOnce()
        val settings = SahayaPreferences(context).settingsFlow.first()

        val pm = context.packageManager
        val resolvedApps = settings.enabledWidgetPackages.mapIndexedNotNull { index, pkg ->
            val appInfo = try {
                pm.getApplicationInfo(pkg, 0)
            } catch (_: Exception) {
                null
            } ?: return@mapIndexedNotNull null
            val label = pm.getApplicationLabel(appInfo).toString().trim().ifEmpty { pkg }
            val (accent, bg) = SLOT_COLORS[index % SLOT_COLORS.size]
            val iconBitmap = try {
                drawableToBitmap(pm.getApplicationIcon(appInfo), 96)
            } catch (_: Exception) {
                null
            }
            ResolvedWidgetApp(
                packageName = pkg,
                label = label,
                accent = accent,
                bg = bg,
                icon = iconBitmap
            )
        }

        provideContent {
            val prefs = currentState<androidx.datastore.preferences.core.Preferences>()
            val isTorchOn = prefs[TORCH_ON_KEY] ?: false

            SahayaWidgetContent(
                context = context,
                primaryContacts = primaryContacts,
                emergencyContact = emergencyContact,
                language = settings.promptLanguage,
                apps = resolvedApps,
                isTorchOn = isTorchOn
            )
        }
    }
}

private fun launchIntentFor(context: Context, packageName: String, setupIntent: Intent): Intent {
    val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: setupIntent
    return intent.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

private fun initialsFor(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> (parts[0].take(1) + parts[1].take(1)).uppercase()
    }
}

@Composable
private fun SahayaWidgetContent(
    context: Context,
    primaryContacts: List<TrustedContact>,
    emergencyContact: TrustedContact?,
    language: PromptLanguage,
    apps: List<ResolvedWidgetApp>,
    isTorchOn: Boolean
) {
    val setupIntent = Intent(context, MainActivity::class.java).apply {
        data = Uri.parse("sahaya://main/setup")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

    val smsIntent = Intent(context, SmsReaderActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

    val sosAction: Action = if (emergencyContact != null) {
        actionStartActivity(
            ConfirmationActivity.createIntent(
                context = context,
                contactId = emergencyContact.id,
                contactName = emergencyContact.displayName,
                phoneNumber = emergencyContact.phoneNumber,
                isEmergency = true,
                language = language
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        )
    } else {
        actionStartActivity(setupIntent)
    }

    val pillHeight = if (apps.size > 4) 48.dp else 56.dp

    // Root Column kept strictly under 10 direct children (only 5!)
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(CardWhite)
            .cornerRadius(24.dp)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Child 1: Top Header (Brand + Torch Toggle)
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = "● Sahaya",
                    style = TextStyle(color = ColorProvider(TextDark), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "100% Offline",
                    style = TextStyle(color = ColorProvider(TextMuted), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                )
            }

            Box(
                modifier = GlanceModifier
                    .background(if (isTorchOn) TorchOnBg else TorchOffBg)
                    .cornerRadius(14.dp)
                    .clickable(actionRunCallback<ToggleTorchAction>())
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isTorchOn) "🔦 Torch ON" else "🔦 Torch",
                    style = TextStyle(
                        color = ColorProvider(if (isTorchOn) TorchOnText else TorchOffText),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        // Child 2: Quick Call Section (label + 3 cards grouped together)
        Column(modifier = GlanceModifier.fillMaxWidth().padding(top = 6.dp)) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUICK CALL",
                    style = TextStyle(color = ColorProvider(TextMuted), fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.defaultWeight()
                )
                Text(
                    text = "1-TAP DIRECT DIAL",
                    style = TextStyle(color = ColorProvider(TextMuted), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                )
            }

            Row(
                modifier = GlanceModifier.fillMaxWidth().height(80.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickCallCard(context, primaryContacts.getOrNull(0), ContactBorder0, ContactBg0, language, setupIntent, GlanceModifier.defaultWeight().fillMaxHeight())
                Spacer(modifier = GlanceModifier.width(8.dp))
                QuickCallCard(context, primaryContacts.getOrNull(1), ContactBorder1, ContactBg1, language, setupIntent, GlanceModifier.defaultWeight().fillMaxHeight())
                Spacer(modifier = GlanceModifier.width(8.dp))
                QuickCallCard(context, primaryContacts.getOrNull(2), ContactBorder2, ContactBg2, language, setupIntent, GlanceModifier.defaultWeight().fillMaxHeight())
            }
        }

        // Child 3: Apps List (all 6 inside their own nested Column — no Spacer children!)
        Column(modifier = GlanceModifier.fillMaxWidth().padding(top = 6.dp)) {
            if (apps.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(OfflinePillBg)
                        .cornerRadius(16.dp)
                        .clickable(actionStartActivity(setupIntent))
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tap to choose apps installed on this phone",
                        style = TextStyle(color = ColorProvider(TextMuted), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    )
                }
            } else {
                apps.take(6).forEachIndexed { index, app ->
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .padding(top = if (index > 0) 6.dp else 0.dp)
                    ) {
                        AppPillRow(
                            app = app,
                            onClick = actionStartActivity(launchIntentFor(context, app.packageName, setupIntent)),
                            modifier = GlanceModifier.fillMaxWidth().height(pillHeight)
                        )
                    }
                }
            }
        }

        // Child 4: Built-in Big Text Messages Pill
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(top = 6.dp)
        ) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(SmsBorder)
                    .cornerRadius(16.dp)
                    .padding(2.dp)
                    .clickable(actionStartActivity(smsIntent)),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(SmsBg)
                        .cornerRadius(14.dp)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier.size(30.dp).background(SmsBorder).cornerRadius(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✉",
                            style = TextStyle(color = ColorProvider(SosWhite), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Text(
                        text = "Messages (Big Text)",
                        maxLines = 1,
                        style = TextStyle(color = ColorProvider(TextDark), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Child 5: Bottom SOS Bar
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .background(SosRed)
                    .cornerRadius(14.dp)
                    .clickable(sosAction)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (emergencyContact != null) {
                        "🛡 SOS • ${emergencyContact.displayName} (asks first)"
                    } else {
                        "🛡 SOS • Emergency Call (asks first)"
                    },
                    maxLines = 1,
                    style = TextStyle(color = ColorProvider(SosWhite), fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                )
            }
        }
    }
}

@Composable
private fun QuickCallCard(
    context: Context,
    contact: TrustedContact?,
    borderColor: Color,
    bgColor: Color,
    language: PromptLanguage,
    setupIntent: Intent,
    modifier: GlanceModifier
) {
    val action = if (contact != null) {
        actionStartActivity(
            ConfirmationActivity.createIntent(
                context = context,
                contactId = contact.id,
                contactName = contact.displayName,
                phoneNumber = contact.phoneNumber,
                isEmergency = contact.isEmergency,
                language = language
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        )
    } else {
        actionStartActivity(setupIntent)
    }

    Box(
        modifier = modifier
            .background(borderColor)
            .cornerRadius(16.dp)
            .padding(2.dp)
            .clickable(action),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(bgColor)
                .cornerRadius(14.dp)
                .padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier.size(30.dp).background(borderColor).cornerRadius(15.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (contact != null) initialsFor(contact.displayName) else "+",
                    style = TextStyle(color = ColorProvider(SosWhite), fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                )
            }
            Text(
                text = contact?.displayName ?: "Add",
                maxLines = 1,
                modifier = GlanceModifier.padding(top = 4.dp),
                style = TextStyle(color = ColorProvider(TextDark), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            )
            Text(
                text = if (contact != null) "CALL NOW" else "SETUP",
                maxLines = 1,
                style = TextStyle(color = ColorProvider(TextMuted), fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            )
        }
    }
}

@Composable
private fun AppPillRow(
    app: ResolvedWidgetApp,
    onClick: Action,
    modifier: GlanceModifier
) {
    Box(
        modifier = modifier
            .background(app.accent)
            .cornerRadius(16.dp)
            .padding(2.dp)
            .clickable(onClick),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(app.bg)
                .cornerRadius(14.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (app.icon != null) {
                Image(
                    provider = ImageProvider(app.icon),
                    contentDescription = app.label,
                    modifier = GlanceModifier.size(32.dp).cornerRadius(10.dp)
                )
            } else {
                Box(
                    modifier = GlanceModifier.size(30.dp).background(app.accent).cornerRadius(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initialsFor(app.label),
                        style = TextStyle(color = ColorProvider(SosWhite), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    )
                }
            }
            Spacer(modifier = GlanceModifier.width(12.dp))
            Text(
                text = app.label,
                maxLines = 1,
                style = TextStyle(color = ColorProvider(TextDark), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            )
        }
    }
}
