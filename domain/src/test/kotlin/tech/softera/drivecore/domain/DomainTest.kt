package tech.softera.drivecore.domain

import com.lemonappdev.konsist.api.Konsist
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tech.softera.drivecore.common.AppResult
import tech.softera.drivecore.domain.fusion.fuseSnapshot
import tech.softera.drivecore.domain.model.AlertPolicy
import tech.softera.drivecore.domain.model.ActiveAlert
import tech.softera.drivecore.domain.model.AlertType
import tech.softera.drivecore.domain.model.Gear
import tech.softera.drivecore.domain.model.Severity
import tech.softera.drivecore.domain.model.SignalQuality
import tech.softera.drivecore.domain.model.SignalSlot
import tech.softera.drivecore.domain.model.SignalSource
import tech.softera.drivecore.domain.model.SourceMode
import tech.softera.drivecore.domain.model.VehicleSnapshot
import tech.softera.drivecore.domain.model.VhalReading
import tech.softera.drivecore.domain.policy.UxFlags
import tech.softera.drivecore.domain.policy.capContent
import tech.softera.drivecore.domain.policy.mapUxRestrictions
import tech.softera.drivecore.domain.policy.selectBanner
import tech.softera.drivecore.domain.policy.truncateRestricted
import tech.softera.drivecore.domain.policy.validate

class ArchitectureTest {
    @Test
    fun domainDoesNotImportAndroid() {
        val bad = Konsist.scopeFromModule("domain").files.flatMap { file ->
            file.imports.filter { it.name.startsWith("android.") || it.name.startsWith("androidx.") }.map { "${file.path}:${it.name}" }
        }
        assertTrue(bad.isEmpty(), bad.joinToString())
    }
}

class FusionTest {
    @Test
    fun standaloneIgnoresVhal() {
        val fused = fuseSnapshot(native(), vhalSpeed(12f), SourceMode.Standalone)
        assertEquals(4f, fused.speedMps)
        assertEquals(SignalSource.Simulated, fused.sourceOf(SignalSlot.Speed))
    }

    @Test
    fun vhalDrivenSpeedAndGearWin() {
        val fused = fuseSnapshot(native(), vhalSpeed(12f).copy(gear = Gear.Drive, gearQuality = SignalQuality.Good), SourceMode.VhalDriven)
        assertEquals(12f, fused.speedMps)
        assertEquals(Gear.Drive, fused.gear)
        assertEquals(SignalSource.Vhal, fused.sourceOf(SignalSlot.Speed))
        assertEquals(80f, fused.socPercent)
        assertEquals(SignalSource.Simulated, fused.sourceOf(SignalSlot.Soc))
    }

    @Test
    fun vhalOnlyDropsSimulatedValues() {
        val fused = fuseSnapshot(native(), VhalReading(speedMps = 3f, speedQuality = SignalQuality.Good), SourceMode.VhalOnly)
        assertEquals(3f, fused.speedMps)
        assertEquals(0f, fused.socPercent)
        assertEquals(SignalQuality.Unsupported, fused.qualityOf(SignalSlot.Soc))
        assertEquals(SignalSource.Vhal, fused.sourceOf(SignalSlot.Speed))
    }
}

class PolicyTest {
    @Test
    fun rejectsInvertedTireThresholds() {
        val result = AlertPolicy(tireCriticalKpa = 200f, tireLowKpa = 180f).validate()
        assertTrue(result is AppResult.Failure)
    }

    @Test
    fun acceptsDefaults() {
        assertTrue(AlertPolicy().validate() is AppResult.Success)
    }

    @Test
    fun bannerPrefersCriticalThenNewest() {
        val warning = alert(Severity.Warning, 10)
        val older = alert(Severity.Critical, 20)
        val newer = alert(Severity.Critical, 30)
        assertEquals(newer, selectBanner(listOf(warning, older, newer), nowMs = 100))
    }

    @Test
    fun snoozedWarningIsSkipped() {
        val snoozed = alert(Severity.Warning, 10).copy(snoozedUntilMs = 500)
        assertEquals(null, selectBanner(listOf(snoozed), nowMs = 100))
    }
}

class UxMapperTest {
    @Test
    fun mapsEveryRestrictionBit() {
        val flags = UxFlags.NO_KEYBOARD or UxFlags.NO_FILTERING or UxFlags.LIMIT_CONTENT or
            UxFlags.LIMIT_STRING_LENGTH or UxFlags.NO_SETUP or UxFlags.NO_VIDEO or
            UxFlags.NO_TEXT_MESSAGE or UxFlags.NO_DIALPAD
        val mapped = mapUxRestrictions(flags, requiresDistractionOptimization = true, maxContentItems = 4, maxStringLength = 12)
        assertTrue(mapped.requiresDistractionOptimization)
        assertTrue(mapped.noKeyboard)
        assertTrue(mapped.noFiltering)
        assertTrue(mapped.limitContent)
        assertEquals(4, mapped.maxCumulativeContentItems)
        assertTrue(mapped.limitStringLength)
        assertEquals(12, mapped.maxRestrictedStringLength)
        assertTrue(mapped.noSetup)
        assertTrue(mapped.noConfig)
        assertTrue(mapped.noVideo)
        assertTrue(mapped.noTextMessage)
        assertTrue(mapped.noDialpad)
    }

    @Test
    fun parkedStateLeavesContentAlone() {
        val parked = mapUxRestrictions(0, false, 2, 4)
        assertEquals(listOf("a", "b", "c"), capContent(listOf("a", "b", "c"), parked))
        assertEquals("speed", truncateRestricted("speed", parked))
    }

    @Test
    fun contentCapAndEllipsis() {
        val restricted = mapUxRestrictions(UxFlags.LIMIT_CONTENT or UxFlags.LIMIT_STRING_LENGTH, true, 2, 4)
        assertEquals(listOf("a", "b"), capContent(listOf("a", "b", "c"), restricted))
        assertEquals("abc…", truncateRestricted("abcdef", restricted))
    }
}

private fun native() = VehicleSnapshot.empty().copy(
    speedMps = 4f,
    gear = Gear.Park,
    socPercent = 80f,
    quality = List(SignalSlot.entries.size) { SignalQuality.Good },
)

private fun vhalSpeed(speed: Float) = VhalReading(speedMps = speed, speedQuality = SignalQuality.Good)

private fun alert(severity: Severity, raised: Long) = ActiveAlert(
    id = "$severity-$raised",
    type = AlertType.Overspeed,
    severity = severity,
    raisedAtMs = raised,
    value = 1f,
    threshold = 1f,
    aux = 0,
)
