package com.anthony.auraisland.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object DateTimeUtils {
    private val localeEs = Locale("es", "ES")
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", localeEs)
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, h:mm a", localeEs)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("EEE d MMM · h:mm a", localeEs)

    fun isToday(epochMillis: Long?): Boolean {
        if (epochMillis == null) return false
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()
        return date == LocalDate.now(zone)
    }

    fun isOverdue(epochMillis: Long?): Boolean {
        if (epochMillis == null) return false
        return epochMillis < System.currentTimeMillis()
    }

    fun isDueWithinMinutes(epochMillis: Long?, minutes: Long = 60): Boolean {
        if (epochMillis == null) return false
        val now = System.currentTimeMillis()
        return epochMillis in now..(now + minutes * 60_000L)
    }

    fun formatFriendlyDateTime(epochMillis: Long?): String {
        if (epochMillis == null) return "Sin recordatorio"
        val zone = ZoneId.systemDefault()
        val target = Instant.ofEpochMilli(epochMillis).atZone(zone)
        val today = LocalDate.now(zone)
        val targetDate = target.toLocalDate()
        val timeText = target.format(timeFormatter)

        return when {
            targetDate == today -> "Hoy, $timeText"
            targetDate == today.plusDays(1) -> "Mañana, $timeText"
            targetDate == today.minusDays(1) -> "Ayer, $timeText"
            else -> target.format(dateTimeFormatter)
        }
    }

    fun formatFull(epochMillis: Long?): String {
        if (epochMillis == null) return "Sin fecha programada"
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        return zdt.format(fullDateFormatter).replaceFirstChar { it.uppercase() }
    }

    fun formatRelativeCountdown(epochMillis: Long?): String {
        if (epochMillis == null) return "Sin hora"
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val target = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
        val diffMin = ChronoUnit.MINUTES.between(now, target)

        return when {
            diffMin < -60 -> "Vencida (${-diffMin / 60}h)"
            diffMin < 0 -> "Vencida (${-diffMin}m)"
            diffMin == 0L -> "Ahora"
            diffMin < 60 -> "En ${diffMin} min"
            diffMin < 24 * 60 -> "En ${diffMin / 60}h ${diffMin % 60}m"
            else -> formatFriendlyDateTime(epochMillis)
        }
    }
}
