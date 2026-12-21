package de.wildschaden.app.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Thread-safe pool of reusable [SimpleDateFormat] instances to avoid repeated allocations
 * inside Compose list items, exports, and background coroutines.
 */
object DateFormats {
    private val dateDe = ThreadLocal.withInitial {
        SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY)
    }
    private val dateTimeDe = ThreadLocal.withInitial {
        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY)
    }
    private val dateTimeHmsDe = ThreadLocal.withInitial {
        SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.GERMANY)
    }
    private val timeHmsDe = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm:ss", Locale.GERMANY)
    }
    private val fileStamp = ThreadLocal.withInitial {
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.GERMANY)
    }
    private val isoUtc = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    fun formatDateDe(timestampMs: Long): String = dateDe.get()!!.format(Date(timestampMs))
    fun formatDateTimeDe(timestampMs: Long): String = dateTimeDe.get()!!.format(Date(timestampMs))
    fun formatDateTimeHmsDe(timestampMs: Long): String = dateTimeHmsDe.get()!!.format(Date(timestampMs))
    fun formatTimeHmsDe(timestampMs: Long): String = timeHmsDe.get()!!.format(Date(timestampMs))
    fun formatFileStamp(timestampMs: Long = System.currentTimeMillis()): String =
        fileStamp.get()!!.format(Date(timestampMs))
    fun formatIsoUtc(timestampMs: Long = System.currentTimeMillis()): String =
        isoUtc.get()!!.format(Date(timestampMs))
}
