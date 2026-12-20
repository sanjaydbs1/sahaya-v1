package com.example.sahaya.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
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
import kotlinx.coroutines.flow.first

private val CardWhite = Color(0xFFFFFFFF)
private val TextDark = Color(0xFF14222B)
private val TextMuted = Color(0xFF5A6B75)
private val OfflinePillBg = Color(0xFFEAF2F4)

private val ContactBorder0 = Color(0xFF6F5643)
private val ContactBg0 = Color(0xFFF6F2EF)
private val ContactBorder1 = Color(0xFF4943A6)
private val ContactBg1 = Color(0xFFF1F0FA)
private val ContactBorder2 = Color(0xFF1C6BA0)
private val ContactBg2 = Color(0xFFEDF5FA)

private val SosRed = Color(0xFFD93025)
private val SosWhite = Color(0xFFFFFFFF)

private data class WidgetAppSpec(
    val id: String,
    val label: String,
    val icon: String,
    val accent: Color,
    val bg: Color
)

private val ALL_WIDGET_APPS = listOf(
    WidgetAppSpec("whatsapp", "WhatsApp", "💬", Color(0xFF218838), Color(0xFFEAF7EE)),
    WidgetAppSpec("camera",   "Camera",   "📷", Color(0xFFE07A16), Color(0xFFFFF3E6)),
    WidgetAppSpec("gallery",  "Gallery",  "🖼️", Color(0xFF8E24AA), Color(0xFFF6ECFA)),
    WidgetAppSpec("youtube",  "YouTube",  "▶️", Color(0xFFD81B60), Color(0xFFFDECF2)),
    WidgetAppSpec("phone",    "Phone",    "📞", Color(0xFF1565C0), Color(0xFFEAF2FC)),
    WidgetAppSpec("uber",     "Uber",     "🚗", Color(0xFF00695C), Color(0xFFE0F2F1))
)

class SahayaGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val dao = SahayaDatabase.getInstance(context).trustedContactDao()
        val primaryContacts = dao.getPrimaryWidgetContactsOnce()
        val emergencyContact = dao.getEmergencyContactOnce()
        val settings = SahayaPreferences(context).settingsFlow.first()

        provideContent {
            SahayaWidgetContent(
                context = context,
                primaryContacts = primaryContacts,
                emergencyContact = emergencyContact,
                language = settings.promptLanguage,
                enabledApps = settings.enabledWidgetApps
            )
        }
    }
}

private fun launchPackageOrFallback(
    context: Context,
    packageNames: List<String>,
    fallbackIntent: Intent
): Intent {
    val pm = context.packageManager
    for (pkg in packageNames) {
        val launchIntent = pm.getLaunchIntentForPackage(pkg)
        if (launchIntent != null) return launchIntent
    }
    return fallbackIntent
}

private fun intentForApp(context: Context, appId: String, setupIntent: Intent): Intent =
    when (appId) {
        "whatsapp" -> launchPackageOrFallback(context, listOf("com.whatsapp", "com.whatsapp.w4b"), setupIntent)
        "camera" -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        "gallery" -> Intent(Intent.ACTION_VIEW).apply { type = "image/*" }
        "youtube" -> launchPackageOrFallback(
            context,
            listOf("com.google.android.youtube"),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"))
        )
        "phone" -> Intent(Intent.ACTION_DIAL)
        "uber" -> launchPackageOrFallback(
            context,
            listOf("com.ubercab"),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://m.uber.com"))
        )
        else -> setupIntent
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
    enabledApps: Set<String>
) {
    val setupIntent = Intent(context, MainActivity::class.java).apply {
        data = Uri.parse("sahaya://main/setup")
    }

    val activeApps = ALL_WIDGET_APPS.filter { it.id in enabledApps }
    val isCompact = activeApps.size > 4

    val sosAction: Action = if (emergencyContact != null) {
        actionStartActivity(
            ConfirmationActivity.createIntent(
                context = context,
                contactId = emergencyContact.id,
                contactName = emergencyContact.displayName,
                phoneNumber = emergencyContact.phoneNumber,
                isEmergency = true,
                language = language
            )
        )
    } else {
        actionStartActivity(setupIntent)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(CardWhite)
            .cornerRadius(24.dp)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header row
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "● Sahaya",
                style = TextStyle(
                    color = ColorProvider(TextDark),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier.defaultWeight()
            )
            Box(
                modifier = GlanceModifier
                    .background(OfflinePillBg)
                    .cornerRadius(12.dp)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "100% Offline",
                    style = TextStyle(
                        color = ColorProvider(TextDark),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // QUICK CALL header
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "QUICK CALL",
                style = TextStyle(
                    color = ColorProvider(TextMuted),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier.defaultWeight()
            )
            Text(
                text = "1-TAP DIRECT DIAL",
                style = TextStyle(
                    color = ColorProvider(TextMuted),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Top 3 Quick Call Contacts
        Row(
            modifier = GlanceModifier.fillMaxWidth().height(88.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickCallCard(
                context, primaryContacts.getOrNull(0), ContactBorder0, ContactBg0,
                language, setupIntent, GlanceModifier.defaultWeight().fillMaxHeight()
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            QuickCallCard(
                context, primaryContacts.getOrNull(1), ContactBorder1, ContactBg1,
                language, setupIntent, GlanceModifier.defaultWeight().fillMaxHeight()
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            QuickCallCard(
                context, primaryContacts.getOrNull(2), ContactBorder2, ContactBg2,
                language, setupIntent, GlanceModifier.defaultWeight().fillMaxHeight()
            )
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        // Dynamic App Grid: 1-4 apps = large 2x2 stacked tiles; 5-6 apps = compact 2x3 horizontal pills
        if (activeApps.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .background(OfflinePillBg)
                    .cornerRadius(16.dp)
                    .clickable(actionStartActivity(setupIntent))
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Tap to enable apps in Sahaya Settings",
                    style = TextStyle(
                        color = ColorProvider(TextMuted),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
            }
        } else {
            val rows = activeApps.chunked(2)
            rows.forEachIndexed { rowIndex, rowItems ->
                if (rowIndex > 0) {
                    Spacer(modifier = GlanceModifier.height(8.dp))
                }
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val left = rowItems[0]
                    AppTile(
                        spec = left,
                        isCompact = isCompact,
                        onClick = actionStartActivity(intentForApp(context, left.id, setupIntent)),
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    if (rowItems.size > 1) {
                        val right = rowItems[1]
                        AppTile(
                            spec = right,
                            isCompact = isCompact,
                            onClick = actionStartActivity(intentForApp(context, right.id, setupIntent)),
                            modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                        )
                    } else {
                        Spacer(modifier = GlanceModifier.defaultWeight())
                    }
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        // Compact single-line SOS strip
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(42.dp)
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
                style = TextStyle(
                    color = ColorProvider(SosWhite),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            )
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
            )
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
                modifier = GlanceModifier
                    .size(32.dp)
                    .background(borderColor)
                    .cornerRadius(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (contact != null) initialsFor(contact.displayName) else "+",
                    style = TextStyle(
                        color = ColorProvider(SosWhite),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
            }
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = contact?.displayName ?: "Add",
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(TextDark),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            )
            Text(
                text = if (contact != null) "CALL NOW" else "SETUP",
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(TextMuted),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            )
        }
    }
}

@Composable
private fun AppTile(
    spec: WidgetAppSpec,
    isCompact: Boolean,
    onClick: Action,
    modifier: GlanceModifier
) {
    Box(
        modifier = modifier
            .background(spec.accent)
            .cornerRadius(if (isCompact) 16.dp else 18.dp)
            .padding(2.dp)
            .clickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isCompact) {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(spec.bg)
                    .cornerRadius(14.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(32.dp)
                        .background(spec.accent)
                        .cornerRadius(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = spec.icon,
                        style = TextStyle(fontSize = 16.sp, textAlign = TextAlign.Center)
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = spec.label,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(TextDark),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        } else {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(spec.bg)
                    .cornerRadius(16.dp)
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(42.dp)
                        .background(spec.accent)
                        .cornerRadius(13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = spec.icon,
                        style = TextStyle(fontSize = 21.sp, textAlign = TextAlign.Center)
                    )
                }
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = spec.label,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(TextDark),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }
    }
}
