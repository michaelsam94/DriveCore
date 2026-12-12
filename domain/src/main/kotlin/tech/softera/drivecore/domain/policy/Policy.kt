package tech.softera.drivecore.domain.policy

import tech.softera.drivecore.common.AppError
import tech.softera.drivecore.common.AppResult
import tech.softera.drivecore.domain.model.ActiveAlert
import tech.softera.drivecore.domain.model.AlertPolicy
import tech.softera.drivecore.domain.model.Severity

fun AlertPolicy.validate(): AppResult<AlertPolicy> {
    val reason = when {
        overspeedFactor !in 1f..1.5f -> "Overspeed factor must be between 1.00 and 1.50"
        tireCriticalKpa >= tireLowKpa -> "Critical tire pressure must be below the low warning"
        tireLowClearKpa <= tireLowKpa -> "Low-tire clear pressure must be above the warning"
        tireCriticalClearKpa <= tireCriticalKpa -> "Critical-tire clear pressure must be above the critical threshold"
        socCritPercent >= socWarnPercent -> "Critical state of charge must be below the warning"
        socWarnClearPercent <= socWarnPercent -> "SoC warning must clear above the warning threshold"
        socCritClearPercent <= socCritPercent -> "SoC critical must clear above the critical threshold"
        battCritC <= battWarnC -> "Critical battery temperature must be above the warning"
        battWarnClearC >= battWarnC -> "Battery warning must clear below the warning threshold"
        battCritClearC >= battCritC -> "Battery critical must clear below the critical threshold"
        harshBrakeMps2 !in 2f..8f -> "Harsh-brake threshold must be between 2 and 8 m/s²"
        speedLimitMps <= 0f -> "Speed limit must be positive"
        else -> null
    }
    return if (reason == null) AppResult.Success(this) else AppResult.Failure(AppError.InvalidPolicy(reason))
}

fun selectBanner(active: List<ActiveAlert>, nowMs: Long): ActiveAlert? {
    return active
        .filter { it.snoozedUntilMs == null || it.snoozedUntilMs <= nowMs }
        .sortedWith(compareByDescending<ActiveAlert> { it.severity.rank }.thenByDescending { it.raisedAtMs })
        .firstOrNull()
}

private val Severity.rank: Int
    get() = when (this) {
        Severity.Critical -> 3
        Severity.Warning -> 2
        Severity.Info -> 1
    }

object UxFlags {
    const val NO_DIALPAD = 1
    const val NO_FILTERING = 2
    const val LIMIT_STRING_LENGTH = 4
    const val NO_KEYBOARD = 8
    const val NO_VIDEO = 16
    const val LIMIT_CONTENT = 32
    const val NO_SETUP = 64
    const val NO_TEXT_MESSAGE = 128
    const val NO_VOICE_TRANSCRIPTION = 256
}

fun mapUxRestrictions(
    activeRestrictions: Int,
    requiresDistractionOptimization: Boolean,
    maxContentItems: Int,
    maxStringLength: Int,
): tech.softera.drivecore.domain.model.DrivingRestrictions {
    fun has(bit: Int) = activeRestrictions and bit != 0
    return tech.softera.drivecore.domain.model.DrivingRestrictions(
        requiresDistractionOptimization = requiresDistractionOptimization,
        noKeyboard = has(UxFlags.NO_KEYBOARD),
        noFiltering = has(UxFlags.NO_FILTERING),
        limitContent = has(UxFlags.LIMIT_CONTENT),
        maxCumulativeContentItems = if (has(UxFlags.LIMIT_CONTENT)) maxContentItems else Int.MAX_VALUE,
        limitStringLength = has(UxFlags.LIMIT_STRING_LENGTH),
        maxRestrictedStringLength = if (has(UxFlags.LIMIT_STRING_LENGTH)) maxStringLength else Int.MAX_VALUE,
        noSetup = has(UxFlags.NO_SETUP),
        noConfig = has(UxFlags.NO_SETUP),
        noVideo = has(UxFlags.NO_VIDEO),
        noTextMessage = has(UxFlags.NO_TEXT_MESSAGE),
        noDialpad = has(UxFlags.NO_DIALPAD),
    )
}

fun truncateRestricted(text: String, restrictions: tech.softera.drivecore.domain.model.DrivingRestrictions): String {
    if (!restrictions.limitStringLength) return text
    val max = restrictions.maxRestrictedStringLength
    if (text.length <= max) return text
    if (max <= 1) return "…"
    return text.take(max - 1) + "…"
}

fun <T> capContent(items: List<T>, restrictions: tech.softera.drivecore.domain.model.DrivingRestrictions): List<T> {
    if (!restrictions.limitContent) return items
    return items.take(restrictions.maxCumulativeContentItems.coerceAtLeast(0))
}
