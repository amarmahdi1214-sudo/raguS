package com.example.ui

import com.example.data.GlucoseConverter
import com.example.data.GlucoseReading
import com.example.data.GlucoseStatus
import com.example.data.MealContext
import com.example.data.UserGlucoseSettings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class TimeRangeFilter(val label: String, val days: Int?) {
    SEVEN_DAYS("7D", 7),
    FOURTEEN_DAYS("14D", 14),
    THIRTY_DAYS("30D", 30),
    NINETY_DAYS("90D", 90),
    ALL("All", null)
}

data class TimeInRangeBreakdown(
    val totalCount: Int = 0,
    val lowCount: Int = 0,
    val inRangeCount: Int = 0,
    val elevatedCount: Int = 0,
    val highCount: Int = 0
) {
    val lowPercent: Float get() = if (totalCount == 0) 0f else (lowCount * 100f) / totalCount
    val inRangePercent: Float get() = if (totalCount == 0) 0f else (inRangeCount * 100f) / totalCount
    val elevatedPercent: Float get() = if (totalCount == 0) 0f else (elevatedCount * 100f) / totalCount
    val highPercent: Float get() = if (totalCount == 0) 0f else (highCount * 100f) / totalCount
}

data class ContextAverageStat(
    val context: MealContext,
    val averageMgDl: Double,
    val count: Int
)

data class DailySpreadPoint(
    val dayKey: String,
    val label: String,
    val minMgDl: Int,
    val maxMgDl: Int,
    val avgMgDl: Double,
    val count: Int
)

data class GlucoseDashboardMetrics(
    val allReadingsDesc: List<GlucoseReading> = emptyList(),
    val filteredReadingsDesc: List<GlucoseReading> = emptyList(),
    val filteredReadingsAsc: List<GlucoseReading> = emptyList(),
    val latestReading: GlucoseReading? = null,
    val averageMgDl: Double? = null,
    val minMgDl: Int? = null,
    val maxMgDl: Int? = null,
    val estimatedA1cPercent: Double? = null,
    val timeInRange: TimeInRangeBreakdown = TimeInRangeBreakdown(),
    val contextStats: List<ContextAverageStat> = emptyList(),
    val dailySpread: List<DailySpreadPoint> = emptyList()
)

fun computeGlucoseMetrics(
    readings: List<GlucoseReading>,
    settings: UserGlucoseSettings,
    range: TimeRangeFilter,
    contextFilter: MealContext?,
    nowMillis: Long = System.currentTimeMillis()
): GlucoseDashboardMetrics {
    val sortedDesc = readings.sortedByDescending { it.effectiveTimeMillis }
    val cutoffMillis = range.days?.let { days ->
        nowMillis - days.toLong() * 24L * 60L * 60L * 1000L
    }

    val filteredDesc = sortedDesc.filter { reading ->
        val matchesTime = cutoffMillis == null || reading.effectiveTimeMillis >= cutoffMillis
        val matchesContext = contextFilter == null || reading.mealContext == contextFilter
        matchesTime && matchesContext
    }
    val filteredAsc = filteredDesc.asReversed()

    val avgMgDl = if (filteredDesc.isNotEmpty()) {
        filteredDesc.map { it.valueInt }.average()
    } else {
        null
    }
    val minMgDl = filteredDesc.minOfOrNull { it.valueInt }
    val maxMgDl = filteredDesc.maxOfOrNull { it.valueInt }
    val estimatedA1c = if (avgMgDl != null && filteredDesc.size >= 3) {
        (avgMgDl + 46.7) / 28.7
    } else {
        null
    }

    var low = 0
    var inRange = 0
    var elevated = 0
    var high = 0
    filteredDesc.forEach { reading ->
        when (GlucoseConverter.classify(reading.valueInt, reading.mealContext, settings)) {
            GlucoseStatus.LOW -> low++
            GlucoseStatus.IN_RANGE -> inRange++
            GlucoseStatus.ELEVATED -> elevated++
            GlucoseStatus.HIGH -> high++
        }
    }

    val contextStats = MealContext.entries.mapNotNull { ctx ->
        val group = filteredDesc.filter { it.mealContext == ctx }
        if (group.isEmpty()) null
        else ContextAverageStat(
            context = ctx,
            averageMgDl = group.map { it.valueInt }.average(),
            count = group.size
        )
    }

    val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dayLabelFmt = SimpleDateFormat("M/d", Locale.US)
    val dayGroups = filteredAsc.groupBy { reading ->
        dayKeyFmt.format(Date(reading.effectiveTimeMillis))
    }
    val dailySpread = dayGroups.entries.toList().takeLast(14).map { (key, list) ->
        val firstMillis = list.first().effectiveTimeMillis
        DailySpreadPoint(
            dayKey = key,
            label = dayLabelFmt.format(Date(firstMillis)),
            minMgDl = list.minOf { it.valueInt },
            maxMgDl = list.maxOf { it.valueInt },
            avgMgDl = list.map { it.valueInt }.average(),
            count = list.size
        )
    }

    return GlucoseDashboardMetrics(
        allReadingsDesc = sortedDesc,
        filteredReadingsDesc = filteredDesc,
        filteredReadingsAsc = filteredAsc,
        latestReading = sortedDesc.firstOrNull(),
        averageMgDl = avgMgDl,
        minMgDl = minMgDl,
        maxMgDl = maxMgDl,
        estimatedA1cPercent = estimatedA1c,
        timeInRange = TimeInRangeBreakdown(
            totalCount = filteredDesc.size,
            lowCount = low,
            inRangeCount = inRange,
            elevatedCount = elevated,
            highCount = high
        ),
        contextStats = contextStats,
        dailySpread = dailySpread
    )
}

fun formatRelativeTime(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    if (epochMillis <= 0L) return "Just now"
    val diffMinutes = ((nowMillis - epochMillis) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMinutes < 1L -> "Just now"
        diffMinutes < 60L -> "${diffMinutes}m ago"
        diffMinutes < 24L * 60L -> "${diffMinutes / 60L}h ago"
        else -> {
            val days = (diffMinutes / (24L * 60L)).toInt()
            if (days == 1) "Yesterday" else "${days}d ago"
        }
    }
}

fun formatDayHeader(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val readingCal = Calendar.getInstance().apply { timeInMillis = epochMillis }
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val yesterdayCal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, -1)
    }

    fun Calendar.sameDay(other: Calendar): Boolean =
        get(Calendar.YEAR) == other.get(Calendar.YEAR) &&
            get(Calendar.DAY_OF_YEAR) == other.get(Calendar.DAY_OF_YEAR)

    return when {
        readingCal.sameDay(nowCal) -> "Today"
        readingCal.sameDay(yesterdayCal) -> "Yesterday"
        else -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(epochMillis))
    }
}

fun formatPercentage(value: Float): String = "${value.roundToInt()}%"
