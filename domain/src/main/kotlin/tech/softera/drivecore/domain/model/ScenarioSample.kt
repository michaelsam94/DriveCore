package tech.softera.drivecore.domain.model

data class ScenarioSample(
    val tSeconds: Float,
    val speedKmh: Float,
    val gradePct: Float,
    val ambientC: Float,
    val gear: Gear,
    val events: Int,
)
