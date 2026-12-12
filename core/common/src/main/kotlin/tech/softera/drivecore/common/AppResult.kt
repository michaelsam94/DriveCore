package tech.softera.drivecore.common

sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>
}

sealed interface AppError {
    data object CarServiceUnavailable : AppError
    data class PropertyUnsupported(val propertyId: Int) : AppError
    data class PermissionMissing(val permission: String) : AppError
    data class NativeEngineFailure(val code: Int) : AppError
    data class Storage(val reason: String) : AppError
    data class InvalidPolicy(val reason: String) : AppError
}

fun <T> AppResult<T>.getOrNull(): T? = when (this) {
    is AppResult.Success -> value
    is AppResult.Failure -> null
}
