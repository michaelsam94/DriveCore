package tech.softera.drivecore.domain.permission

enum class StringKey {
    PermSpeedTitle, PermSpeedBody, PermSpeedFallback,
    PermEnergyTitle, PermEnergyBody, PermEnergyFallback,
    PermNotificationsTitle, PermNotificationsBody, PermNotificationsFallback,
    ErrorCarUnavailable, ErrorPermission, ErrorNative, ErrorStorage, ErrorPolicy, ErrorUnsupported,
    ParkedOnly, Simulated, GrantWhenParked,
}

enum class FallbackAction { ShowSimulated, OpenSettings, InAppOnly }

enum class AppPermission(
    val manifestPermission: String,
    val title: StringKey,
    val body: StringKey,
    val fallback: StringKey,
    val fallbackAction: FallbackAction,
    val deferWhileDriving: Boolean,
) {
    CarSpeed(
        "android.car.permission.CAR_SPEED",
        StringKey.PermSpeedTitle,
        StringKey.PermSpeedBody,
        StringKey.PermSpeedFallback,
        FallbackAction.ShowSimulated,
        true,
    ),
    CarEnergy(
        "android.car.permission.CAR_ENERGY",
        StringKey.PermEnergyTitle,
        StringKey.PermEnergyBody,
        StringKey.PermEnergyFallback,
        FallbackAction.ShowSimulated,
        true,
    ),
    Notifications(
        "android.permission.POST_NOTIFICATIONS",
        StringKey.PermNotificationsTitle,
        StringKey.PermNotificationsBody,
        StringKey.PermNotificationsFallback,
        FallbackAction.InAppOnly,
        false,
    ),
}

sealed interface PermissionStatus {
    data object Granted : PermissionStatus
    data object ShowRationale : PermissionStatus
    data object PermanentlyDenied : PermissionStatus
    data object DeferredUntilParked : PermissionStatus
}
