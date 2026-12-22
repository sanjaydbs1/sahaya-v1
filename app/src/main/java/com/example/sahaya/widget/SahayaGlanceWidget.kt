package com.example.sahaya.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.*
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.sahaya.CaregiverSetupActivity
import com.example.sahaya.R
import com.example.sahaya.data.QuickContact
import com.example.sahaya.data.SahayaDataStore
import com.example.sahaya.ui.call.QuickCallConfirmActivity
import com.example.sahaya.ui.sms.SmsReaderActivity
import kotlinx.coroutines.flow.first
import java.io.File

class SahayaGlanceWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = SahayaDataStore.load(context).first()
        val quickContacts = prefs.quickContacts.take(3)
        val selectedApps = prefs.selectedApps.take(3)
        val directCallEnabled = prefs.directCallEnabled

        provideContent {
            val glancePrefs = currentState<Preferences>()
            val isTorchOn = glancePrefs[booleanPreferencesKey("torch_on")] ?: TorchController.isTorchOn
            GlanceTheme {
                WidgetContent(
                    context = context,
                    quickContacts = quickContacts,
                    selectedApps = selectedApps,
                    isTorchOn = isTorchOn,
                    directCallEnabled = directCallEnabled
                )
            }
        }
    }

    @Composable
    private fun WidgetContent(
        context: Context,
        quickContacts: List<QuickContact>,
        selectedApps: List<Pair<String, String>>,
        isTorchOn: Boolean,
        directCallEnabled: Boolean
    ) {
        val setupIntent = Intent(context, CaregiverSetupActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(Color(0xFF0A1B1E))
                .cornerRadius(20.dp)
                .padding(14.dp)
        ) {
            // 1. TOP ROW: Time Only + Elder-Friendly Torch Switch
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val clockViews = RemoteViews(context.packageName, R.layout.widget_clock_only)
                Box(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .clickable(actionStartActivity(setupIntent))
                ) {
                    AndroidRemoteViews(remoteViews = clockViews)
                }

                val torchBg = if (isTorchOn) Color(0xFFF59E0B) else Color(0xFF14222B)
                val torchFg = if (isTorchOn) Color(0xFF0D1B1E) else Color.White
                Row(
                    modifier = GlanceModifier
                        .height(56.dp)
                        .background(torchBg)
                        .cornerRadius(16.dp)
                        .padding(horizontal = 16.dp)
                        .clickable(actionRunCallback<ToggleTorchAction>()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isTorchOn) "🔦 TORCH: ON" else "🔦 TORCH: OFF",
                        style = TextStyle(
                            color = ColorProvider(torchFg),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            // 2. DYNAMIC QUICK CALL ROW (1-3 contacts, voice confirmation gate)
            if (quickContacts.isNotEmpty()) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    quickContacts.forEachIndexed { index, contact ->
                        val callIntent = Intent(context, QuickCallConfirmActivity::class.java).apply {
                            putExtra(QuickCallConfirmActivity.EXTRA_NAME, contact.name)
                            putExtra(QuickCallConfirmActivity.EXTRA_NUMBER, contact.number)
                            putExtra(QuickCallConfirmActivity.EXTRA_PHOTO_PATH, contact.photoPath)
                            putExtra(QuickCallConfirmActivity.EXTRA_DIRECT_CALL, directCallEnabled)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val photoBitmap: Bitmap? = contact.photoPath?.let { path ->
                            try {
                                val file = File(path)
                                if (file.exists()) {
                                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    BitmapFactory.decodeFile(file.absolutePath, opts)
                                    var sample = 1
                                    while (opts.outWidth / sample > 128 || opts.outHeight / sample > 128) sample *= 2
                                    BitmapFactory.decodeFile(
                                        file.absolutePath,
                                        BitmapFactory.Options().apply { inSampleSize = sample }
                                    )?.let { Bitmap.createScaledBitmap(it, 128, 128, true) }
                                } else null
                            } catch (_: Exception) {
                                null
                            }
                        }

                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .background(Color(0xFF132D31))
                                .cornerRadius(16.dp)
                                .padding(vertical = 10.dp, horizontal = 6.dp)
                                .clickable(actionStartActivity(callIntent)),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (photoBitmap != null) {
                                Image(
                                    provider = ImageProvider(photoBitmap),
                                    contentDescription = contact.name,
                                    modifier = GlanceModifier.size(48.dp).cornerRadius(24.dp)
                                )
                            } else {
                                Box(
                                    modifier = GlanceModifier
                                        .size(48.dp)
                                        .background(Color(0xFF1F4E54))
                                        .cornerRadius(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = contact.name.take(2).uppercase(),
                                        style = TextStyle(
                                            color = ColorProvider(Color.White),
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                            Spacer(modifier = GlanceModifier.height(6.dp))
                            Text(
                                text = contact.name,
                                maxLines = 1,
                                style = TextStyle(
                                    color = ColorProvider(Color.White),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            )
                        }
                        if (index < quickContacts.lastIndex) {
                            Spacer(modifier = GlanceModifier.width(8.dp))
                        }
                    }
                }
            }

            // 3. THREE CUSTOMIZABLE APP PILLS (with real offline icons)
            selectedApps.forEach { (pkg, label) ->
                val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
                val appIcon: Bitmap? = try {
                    val d: Drawable = context.packageManager.getApplicationIcon(pkg)
                    d.toBitmap(96, 96)
                } catch (_: Exception) {
                    null
                }

                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .background(Color(0xFF132D31))
                        .cornerRadius(16.dp)
                        .padding(horizontal = 16.dp)
                        .let { mod ->
                            if (launchIntent != null) mod.clickable(actionStartActivity(launchIntent))
                            else mod
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (appIcon != null) {
                        Image(
                            provider = ImageProvider(appIcon),
                            contentDescription = label,
                            modifier = GlanceModifier.size(30.dp).cornerRadius(8.dp)
                        )
                        Spacer(modifier = GlanceModifier.width(12.dp))
                    }
                    Text(
                        text = label,
                        maxLines = 1,
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.height(8.dp))
            }

            // 4. BOTTOM PERMANENT ROW: Messages (Big Text) + Phone (Dialer)
            val smsIntent = Intent(context, SmsReaderActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val dialerIntent = Intent(Intent.ACTION_DIAL).apply {
                data = Uri.parse("tel:")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(60.dp)
                        .background(Color(0xFF1B4349))
                        .cornerRadius(16.dp)
                        .clickable(actionStartActivity(smsIntent)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "💬 Messages",
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "(Big Text)",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFB2DFDB)),
                            fontSize = 12.sp
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.width(8.dp))
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .height(60.dp)
                        .background(Color(0xFF1B4349))
                        .cornerRadius(16.dp)
                        .clickable(actionStartActivity(dialerIntent)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "📞 Phone",
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "(Dialer)",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFB2DFDB)),
                            fontSize = 12.sp
                        )
                    )
                }
            }
        }
    }
}

object TorchController {
    var isTorchOn: Boolean = false
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var autoOffRunnable: Runnable? = null

    fun toggle(context: Context) {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = cm.cameraIdList.firstOrNull() ?: return
        isTorchOn = !isTorchOn
        cm.setTorchMode(cameraId, isTorchOn)

        try {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vibrator?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {}

        autoOffRunnable?.let { handler.removeCallbacks(it) }
        if (isTorchOn) {
            autoOffRunnable = Runnable {
                isTorchOn = false
                try { cm.setTorchMode(cameraId, false) } catch (_: Exception) {}
            }.also { handler.postDelayed(it, 150_000L) }
        }
    }
}

class ToggleTorchAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        TorchController.toggle(context)
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply {
                this[booleanPreferencesKey("torch_on")] = TorchController.isTorchOn
            }
        }
        SahayaGlanceWidget().update(context, glanceId)
    }
}
