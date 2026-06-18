package com.example

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.db.DamageReport
import java.text.SimpleDateFormat
import java.util.*

object DamageNotificationService {
    private const val TAG = "DamageNotification"
    const val CHANNEL_ID = "wildschaden_alerts_channel"
    private const val NOTIFICATION_ID = 1102

    /**
     * Initializes the notification channel on Android 8.0+ devices.
     */
    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Wildschaden-Alarme"
            val descriptionText = "Benachrichtigungen über frisch gemeldete Wildschäden im Revier."
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
                enableVibration(true)
                vibrationPattern = longArrayOf(100, 200, 300, 400, 500, 400, 300, 200, 400)
            }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "Notification channel created successfully.")
        }
    }

    /**
     * Triggers a native system push notification and simulated email alert dispatch.
     */
    fun triggerDamageAlert(
        context: Context,
        report: DamageReport,
        managerEmail: String,
        isEmailDispatchEnabled: Boolean
    ): NotificationLogItem {
        // Automatically ensure channel is registered
        createNotificationChannel(context)

        // 1. Build Native Notification Target Launch Intent
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val flagsMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getActivity(context, 0, intent, flagsMode)

        // Find assigned hunter based on hunting parcel/location or animal characteristics
        val assignedHunter = assignPächterForLocation(report.location, report.animal)
        val formattedSum = report.estimatedDamage?.let { String.format(Locale.GERMANY, "%,.2f €", it) } ?: "Nicht geschätzt"

        val notificationTitle = "🚨 Neuer Wildschaden gemeldet!"
        val notificationText = "Ort: ${report.location} (${report.animal}). Wert: $formattedSum"

        // 2. Build the System Notification
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert) // Standard system dialog warning icon
            .setContentTitle(notificationTitle)
            .setContentText(notificationText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "Neue Schadensmeldung im Jagdbogen!\n" +
                "• Ursache: ${report.animal} (${report.type})\n" +
                "• Ort: ${report.location}\n" +
                "• Schadenssumme: $formattedSum\n" +
                "• Zugewiesener Jäger: ${assignedHunter.name}\n" +
                "• Status: ${report.status}"
            ))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)

        try {
            // Trigger actual status bar notification
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.notify(NOTIFICATION_ID, builder.build())
            Log.d(TAG, "Push notification sent: $notificationText")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to post system notification: ${e.message}", e)
        }

        // 3. Simulate Email Dispatch to Hunting Ground Manager & assigned Pächter
        val simulatedEmailBody = """
            An: $managerEmail, ${assignedHunter.email}
            Betreff: [EIL-ALERT] Wildschaden-Meldung - Flurstück: ${report.location}
            
            Sehr geehrter Jagdvorstand / Jagdpächter,
            
            hiermit informieren wir Sie über einen neu erfassten Wildschaden im Revier:
            
            - Berichts-ID: ${report.id}
            - Datum: ${SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.GERMANY).format(Date(report.timestamp))}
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

        Log.d("EmailServiceSimulator", "--- SIMULATED SMTP DISPATCH START ---\n$simulatedEmailBody\n--- END ---")

        return NotificationLogItem(
            timestamp = System.currentTimeMillis(),
            title = "Schadens-Alarm ausgelöst",
            message = "Benachrichtigung an Jagdleiter & Pächter ${assignedHunter.name} gesendet.",
            recipientEmail = managerEmail,
            secondaryRecipientEmail = assignedHunter.email,
            simulatedEmailBody = simulatedEmailBody,
            isPushSent = true,
            isEmailSent = isEmailDispatchEnabled
        )
    }

    /**
     * Strategic routing of reports to respective Pächters depending on location.
     */
    fun assignPächterForLocation(location: String, animal: String): HunterContact {
        return when {
            location.contains("Wald", ignoreCase = true) || location.contains("Forst", ignoreCase = true) -> {
                HunterContact("Heiko Schmitt (Förster)", "heiko.schmitt@jagd-rechberg.de", "+49 172 9876543")
            }
            location.contains("Acker", ignoreCase = true) || location.contains("Feld", ignoreCase = true) || location.contains("Mais", ignoreCase = true) -> {
                HunterContact("Karl Hinterseer (Feld-Pächter)", "karl.hinterseer@jagd-rechberg.de", "+49 171 1234567")
            }
            animal.contains("Schwarzwild", ignoreCase = true) || animal.contains("Sau", ignoreCase = true) -> {
                HunterContact("Martin Lanz (Sauen-Spezialist)", "martin.lanz@jagd-rechberg.de", "+49 175 4567890")
            }
            else -> {
                HunterContact("Sebastian Müller (Hauptpächter)", "sebastian.mueller@jagd-rechberg.de", "+49 173 5558899")
            }
        }
    }
}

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
