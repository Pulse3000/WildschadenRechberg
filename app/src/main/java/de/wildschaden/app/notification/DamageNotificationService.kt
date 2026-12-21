package de.wildschaden.app.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import de.wildschaden.app.MainActivity
import de.wildschaden.app.R
import de.wildschaden.app.data.local.DamageReport
import java.util.Locale

data class HunterContact(
    val name: String,
    val email: String,
    val phone: String
)

data class NotificationLogItem(
    val timestamp: Long,
    val title: String,
    val message: String,
    val recipientEmail: String,
    val secondaryRecipientEmail: String,
    val simulatedEmailBody: String,
    val isPushSent: Boolean,
    val isEmailSent: Boolean
)

object DamageNotificationService {
    private const val TAG = "DamageNotification"
    const val CHANNEL_ID = "wildschaden_alerts_channel"

    @Volatile
    private var channelCreated = false

    fun createNotificationChannel(context: Context) {
        if (channelCreated) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Wildschaden-Alarme",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Benachrichtigungen über neu gemeldete Wildschäden im Revier."
                enableVibration(true)
                vibrationPattern = longArrayOf(100, 200, 300, 400, 500, 400, 300, 200, 400)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
        channelCreated = true
    }

    fun assignHunterForLocation(
        location: String,
        animal: String,
        emailDomain: String = "jagd-rechberg.de"
    ): HunterContact {
        return when {
            location.contains("Wald", ignoreCase = true) || location.contains("Forst", ignoreCase = true) -> {
                HunterContact("Heiko Schmitt (Förster)", "heiko.schmitt@$emailDomain", "+49 172 9876543")
            }
            location.contains("Acker", ignoreCase = true) ||
                location.contains("Feld", ignoreCase = true) ||
                location.contains("Mais", ignoreCase = true) -> {
                HunterContact("Karl Hinterseer (Feld-Pächter)", "karl.hinterseer@$emailDomain", "+49 171 1234567")
            }
            animal.contains("Schwarzwild", ignoreCase = true) || animal.contains("Sau", ignoreCase = true) -> {
                HunterContact("Martin Lanz (Sauen-Spezialist)", "martin.lanz@$emailDomain", "+49 175 4567890")
            }
            else -> {
                HunterContact("Sebastian Müller (Hauptpächter)", "sebastian.mueller@$emailDomain", "+49 173 5558899")
            }
        }
    }

    fun triggerDamageAlert(
        context: Context,
        report: DamageReport,
        managerEmail: String,
        isEmailDispatchEnabled: Boolean
    ): NotificationLogItem {
        createNotificationChannel(context)

        val emailDomain = context.getString(R.string.hunter_email_domain)
        val assignedHunter = assignHunterForLocation(report.location, report.animal, emailDomain)
        val formattedSum = report.estimatedDamage?.let {
            String.format(Locale.GERMANY, "%,.2f €", it)
        } ?: "Nicht geschätzt"

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(context, report.id, intent, pendingFlags)

        val notificationTitle = "Neuer Wildschaden gemeldet!"
        val notificationText = "Ort: ${report.location} (${report.animal}). Wert: $formattedSum"

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(notificationTitle)
            .setContentText(notificationText)
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Neue Schadensmeldung im Jagdbogen!\n" +
                        "• Ursache: ${report.animal} (${report.type})\n" +
                        "• Ort: ${report.location}\n" +
                        "• Schadenssumme: $formattedSum\n" +
                        "• Zugewiesener Jäger: ${assignedHunter.name}\n" +
                        "• Status: ${report.status}"
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        var pushSent = false
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

        if (canNotify) {
            runCatching {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.notify((System.currentTimeMillis() and 0xFFFFFF).toInt(), builder.build())
                pushSent = true
            }.onFailure { e ->
                Log.w(TAG, "System notification failed: ${e.message}")
            }
        }

        val dateString = de.wildschaden.app.domain.DateFormats.formatDateTimeHmsDe(report.timestamp)

        val simulatedEmailBody = """
            An: $managerEmail, ${assignedHunter.email}
            Betreff: [EIL-ALERT] Wildschaden-Meldung - Flurstück: ${report.location}

            Sehr geehrter Jagdvorstand / Jagdpächter,

            hiermit informieren wir Sie über einen neu erfassten Wildschaden im Revier:

            - Berichts-ID: ${report.id}
            - Datum: $dateString
            - Schadensart: ${report.type}
            - Verursacher: ${report.animal}
            - Schadensort: ${report.location}
            - Schadenshöhe: $formattedSum

            - Zugewiesener Pächter: ${assignedHunter.name} (${assignedHunter.email})
            - Telefonnummer für Rückfragen: ${assignedHunter.phone}

            Bitte leiten Sie umgehend die notwendigen Begutachtungen und Vergrämungsmaßnahmen ein.

            Mit waidmännischen Grüßen,
            Revier-Wächter Automatisierung
        """.trimIndent()

        return NotificationLogItem(
            timestamp = System.currentTimeMillis(),
            title = "Schadens-Alarm ausgelöst",
            message = "Benachrichtigung an Jagdleiter & Pächter ${assignedHunter.name} protokolliert.",
            recipientEmail = managerEmail,
            secondaryRecipientEmail = assignedHunter.email,
            simulatedEmailBody = simulatedEmailBody,
            isPushSent = pushSent,
            isEmailSent = isEmailDispatchEnabled
        )
    }
}
