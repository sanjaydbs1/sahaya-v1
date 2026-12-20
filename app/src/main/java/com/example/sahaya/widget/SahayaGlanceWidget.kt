package com.example.sahaya.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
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

private val WidgetDarkTeal = Color(0xFF0F3D3E)
private val WidgetLightTile = Color(0xFFF4F7F7)
private val WidgetOnLight = Color(0xFF0A2A2B)
private val WidgetSosRed = Color(0xFFB3261E)
private val WidgetWhite = Color(0xFFFFFFFF)
private val WidgetMutedSlot = Color(0xFF1A585A)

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
                language = settings.promptLanguage
            )
        }
    }
}

@Composable
private fun SahayaWidgetContent(
    context: Context,
    primaryContacts: List<TrustedContact>,
    emergencyContact: TrustedContact?,
    language: PromptLanguage
) {
    val speakIntent = Intent(context, MainActivity::class.java).apply {
        data = Uri.parse("sahaya://main/speak")
        putExtra(MainActivity.EXTRA_OPEN_SPEAK_PLACEHOLDER, true)
    }
    val setupIntent = Intent(context, MainActivity::class.java).apply {
        data = Uri.parse("sahaya://main/setup")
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
            )
        )
    } else {
        actionStartActivity(setupIntent)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(WidgetDarkTeal)
            .cornerRadius(20.dp)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Row 1: Speak placeholder + SOS button
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(60.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WidgetTileButton(
                label = "\uD83C\uDF99 Speak",
                backgroundColor = WidgetLightTile,
                textColor = WidgetOnLight,
                onClick = actionStartActivity(speakIntent),
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(60.dp)
            )
            Spacer(modifier = GlanceModifier.width(10.dp))
            WidgetTileButton(
                label = if (emergencyContact != null) "SOS" else "Set SOS",
                backgroundColor = WidgetSosRed,
                textColor = WidgetWhite,
                onClick = sosAction,
                modifier = GlanceModifier
                    .defaultWeight()
                    .height(60.dp)
            )
        }

        Spacer(modifier = GlanceModifier.height(10.dp))

        if (primaryContacts.isEmpty()) {
            WidgetTileButton(
                label = "Tap to add trusted contacts",
                backgroundColor = WidgetLightTile,
                textColor = WidgetOnLight,
                onClick = actionStartActivity(setupIntent),
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            )
        } else {
            val slot0 = primaryContacts.getOrNull(0)
            val slot1 = primaryContacts.getOrNull(1)
            val slot2 = primaryContacts.getOrNull(2)
            val slot3 = primaryContacts.getOrNull(3)

            // Contact Row 1 (tiles 1 & 2)
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ContactSlot(
                    context = context,
                    contact = slot0,
                    language = language,
                    setupIntent = setupIntent,
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                )
                Spacer(modifier = GlanceModifier.width(10.dp))
                ContactSlot(
                    context = context,
                    contact = slot1,
                    language = language,
                    setupIntent = setupIntent,
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                )
            }

            if (slot2 != null || slot3 != null) {
                Spacer(modifier = GlanceModifier.height(10.dp))
                // Contact Row 2 (tiles 3 & 4)
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ContactSlot(
                        context = context,
                        contact = slot2,
                        language = language,
                        setupIntent = setupIntent,
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    ContactSlot(
                        context = context,
                        contact = slot3,
                        language = language,
                        setupIntent = setupIntent,
                        modifier = GlanceModifier.defaultWeight().fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactSlot(
    context: Context,
    contact: TrustedContact?,
    language: PromptLanguage,
    setupIntent: Intent,
    modifier: GlanceModifier
) {
    if (contact != null) {
        val label = if (contact.isEmergency) {
            "SOS • ${contact.displayName}"
        } else {
            contact.displayName
        }
        WidgetTileButton(
            label = label,
            backgroundColor = WidgetLightTile,
            textColor = WidgetOnLight,
            onClick = actionStartActivity(
                ConfirmationActivity.createIntent(
                    context = context,
                    contactId = contact.id,
                    contactName = contact.displayName,
                    phoneNumber = contact.phoneNumber,
                    isEmergency = contact.isEmergency,
                    language = language
                )
            ),
            modifier = modifier
        )
    } else {
        WidgetTileButton(
            label = "+ Add",
            backgroundColor = WidgetMutedSlot,
            textColor = WidgetLightTile,
            onClick = actionStartActivity(setupIntent),
            modifier = modifier
        )
    }
}

@Composable
private fun WidgetTileButton(
    label: String,
    backgroundColor: Color,
    textColor: Color,
    onClick: Action,
    modifier: GlanceModifier
) {
    Box(
        modifier = modifier
            .background(backgroundColor)
            .cornerRadius(16.dp)
            .clickable(onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            maxLines = 2,
            style = TextStyle(
                color = ColorProvider(textColor),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        )
    }
}
