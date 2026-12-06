package com.example

import com.example.data.GlucoseConverter
import com.example.data.GlucoseReading
import com.example.data.GlucoseStatus
import com.example.data.GlucoseUnit
import com.example.data.MealContext
import com.example.data.UserGlucoseSettings
import com.example.ui.TimeRangeFilter
import com.example.ui.computeGlucoseMetrics
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GlucoseAnalyticsTest {

    private val defaultSettings = UserGlucoseSettings(
        userId = "test_user",
        preferredUnit = GlucoseUnit.MG_DL.name,
        targetLowMgDl = 70L,
        targetHighMgDl = 180L,
        fastingTargetHighMgDl = 100L
    )

    @Test
    fun unitConversionAndFormattingMatchesClinicalFactor() {
        val mmol = GlucoseConverter.mgDlToMmol(180)
        assertEquals(10.0, mmol, 0.05)
        assertEquals(180, GlucoseConverter.mmolToMgDl(10.0))
        assertEquals("105", GlucoseConverter.formatValue(105, GlucoseUnit.MG_DL))
        assertEquals("5.8", GlucoseConverter.formatValue(105, GlucoseUnit.MMOL_L))
    }

    @Test
    fun glucoseClassificationRespectsFastingAndPostMealTargets() {
        assertEquals(
            GlucoseStatus.LOW,
            GlucoseConverter.classify(62, MealContext.FASTING, defaultSettings)
        )
        assertEquals(
            GlucoseStatus.IN_RANGE,
            GlucoseConverter.classify(95, MealContext.FASTING, defaultSettings)
        )
        assertEquals(
            GlucoseStatus.ELEVATED,
            GlucoseConverter.classify(115, MealContext.FASTING, defaultSettings)
        )
        assertEquals(
            GlucoseStatus.IN_RANGE,
            GlucoseConverter.classify(155, MealContext.AFTER_MEAL, defaultSettings)
        )
        assertEquals(
            GlucoseStatus.HIGH,
            GlucoseConverter.classify(240, MealContext.AFTER_MEAL, defaultSettings)
        )
    }

    @Test
    fun computeGlucoseMetricsAggregatesWindowAndTimeInRange() {
        val now = 1_700_000_000_000L
        val oneDayMs = 24L * 60L * 60L * 1000L
        val readings = listOf(
            GlucoseReading(
                id = "1",
                userId = "u1",
                valueMgDl = 92L,
                context = MealContext.FASTING.name,
                recordedAt = Timestamp(Date(now - oneDayMs))
            ),
            GlucoseReading(
                id = "2",
                userId = "u1",
                valueMgDl = 160L,
                context = MealContext.AFTER_MEAL.name,
                recordedAt = Timestamp(Date(now - 2 * oneDayMs))
            ),
            GlucoseReading(
                id = "3",
                userId = "u1",
                valueMgDl = 64L,
                context = MealContext.BEFORE_MEAL.name,
                recordedAt = Timestamp(Date(now - 3 * oneDayMs))
            ),
            GlucoseReading(
                id = "4",
                userId = "u1",
                valueMgDl = 245L,
                context = MealContext.AFTER_MEAL.name,
                recordedAt = Timestamp(Date(now - 20 * oneDayMs))
            )
        )

        val sevenDay = computeGlucoseMetrics(
            readings = readings,
            settings = defaultSettings,
            range = TimeRangeFilter.SEVEN_DAYS,
            contextFilter = null,
            nowMillis = now
        )
        assertEquals(3, sevenDay.filteredReadingsDesc.size)
        assertEquals(64, sevenDay.minMgDl)
        assertEquals(160, sevenDay.maxMgDl)
        assertEquals(2, sevenDay.timeInRange.inRangeCount)
        assertEquals(1, sevenDay.timeInRange.lowCount)
        assertNotNull(sevenDay.estimatedA1cPercent)

        val fastingOnly = computeGlucoseMetrics(
            readings = readings,
            settings = defaultSettings,
            range = TimeRangeFilter.ALL,
            contextFilter = MealContext.FASTING,
            nowMillis = now
        )
        assertEquals(1, fastingOnly.filteredReadingsDesc.size)
        assertNull(fastingOnly.estimatedA1cPercent)
    }
}
