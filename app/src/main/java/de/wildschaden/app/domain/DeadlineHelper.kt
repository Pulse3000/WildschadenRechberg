package de.wildschaden.app.domain

import java.util.concurrent.TimeUnit

data class DeadlineStatus(
    val daysRemaining: Long,
    val label: String,
    val isUrgent: Boolean,
    val isExpired: Boolean
)

object DeadlineHelper {
    private const val STATUTORY_DAYS = 7L

    /**
     * Berechnet die verbleibende 7-Tage-Ausschlussfrist nach § 29 BJagdG
     * ab dem Feststellungsdatum (reportTimestampMs).
     */
    fun calculateBJagdGDeadline(
        reportTimestampMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): DeadlineStatus {
        val elapsedDays = TimeUnit.MILLISECONDS.toDays((nowMs - reportTimestampMs).coerceAtLeast(0L))
        val remaining = STATUTORY_DAYS - elapsedDays
        return when {
            remaining < 0 -> DeadlineStatus(
                daysRemaining = remaining,
                label = "Frist abgelaufen (${-remaining} T. überfällig)",
                isUrgent = true,
                isExpired = true
            )
            remaining == 0L -> DeadlineStatus(
                daysRemaining = 0L,
                label = "§ 29 Frist: Heute!",
                isUrgent = true,
                isExpired = false
            )
            remaining <= 2L -> DeadlineStatus(
                daysRemaining = remaining,
                label = "§ 29 Frist: noch $remaining T.",
                isUrgent = true,
                isExpired = false
            )
            else -> DeadlineStatus(
                daysRemaining = remaining,
                label = "§ 29 Frist: noch $remaining T.",
                isUrgent = false,
                isExpired = false
            )
        }
    }
}
