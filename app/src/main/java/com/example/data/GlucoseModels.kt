package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale
import kotlin.math.roundToInt

enum class GlucoseUnit(val displayLabel: String, val shortLabel: String) {
    MG_DL("mg/dL", "mg/dL"),
    MMOL_L("mmol/L", "mmol/L");

    companion object {
        fun fromRaw(raw: String?): GlucoseUnit =
            entries.firstOrNull { it.name == raw } ?: MG_DL
    }
}

enum class MealContext(val displayName: String, val shortName: String) {
    FASTING("Fasting", "Fast"),
    BEFORE_MEAL("Before Meal", "Pre"),
    AFTER_MEAL("After Meal", "Post"),
    BEDTIME("Bedtime", "Bed"),
    RANDOM("General", "Any");

    companion object {
        fun fromRaw(raw: String?): MealContext =
            entries.firstOrNull { it.name == raw } ?: RANDOM
    }
}

enum class GlucoseStatus(val label: String) {
    LOW("Low"),
    IN_RANGE("In Range"),
    ELEVATED("Elevated"),
    HIGH("High")
}

@Keep
@IgnoreExtraProperties
data class GlucoseReading(
    @DocumentId val id: String = "",
    val userId: String = "",
    val valueMgDl: Long = 0L,
    val context: String = MealContext.RANDOM.name,
    val note: String? = null,
    val recordedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val mealContext: MealContext
        get() = MealContext.fromRaw(context)

    val valueInt: Int
        get() = valueMgDl.toInt()

    val effectiveTimeMillis: Long
        get() = (recordedAt ?: createdAt ?: updatedAt)?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class UserGlucoseSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val preferredUnit: String = GlucoseUnit.MG_DL.name,
    val targetLowMgDl: Long = 70L,
    val targetHighMgDl: Long = 180L,
    val fastingTargetHighMgDl: Long = 100L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val unit: GlucoseUnit
        get() = GlucoseUnit.fromRaw(preferredUnit)

    val lowInt: Int
        get() = targetLowMgDl.toInt()

    val highInt: Int
        get() = targetHighMgDl.toInt()

    val fastingHighInt: Int
        get() = fastingTargetHighMgDl.toInt()
}

object GlucoseConverter {
    private const val FACTOR = 18.0182

    fun mgDlToMmol(mgDl: Number): Double = mgDl.toDouble() / FACTOR

    fun mmolToMgDl(mmol: Double): Int = (mmol * FACTOR).roundToInt()

    fun formatValue(valueMgDl: Number, unit: GlucoseUnit): String = when (unit) {
        GlucoseUnit.MG_DL -> valueMgDl.toDouble().roundToInt().toString()
        GlucoseUnit.MMOL_L -> String.format(Locale.US, "%.1f", mgDlToMmol(valueMgDl))
    }

    fun formatAxisValue(valueMgDl: Float, unit: GlucoseUnit): String = when (unit) {
        GlucoseUnit.MG_DL -> valueMgDl.roundToInt().toString()
        GlucoseUnit.MMOL_L -> String.format(Locale.US, "%.1f", mgDlToMmol(valueMgDl))
    }

    fun classify(
        valueMgDl: Int,
        context: MealContext,
        settings: UserGlucoseSettings
    ): GlucoseStatus {
        val low = settings.lowInt
        val high = if (context == MealContext.FASTING) {
            settings.fastingHighInt
        } else {
            settings.highInt
        }
        return when {
            valueMgDl < low -> GlucoseStatus.LOW
            valueMgDl <= high -> GlucoseStatus.IN_RANGE
            valueMgDl <= settings.highInt + 40 -> GlucoseStatus.ELEVATED
            else -> GlucoseStatus.HIGH
        }
    }
}
