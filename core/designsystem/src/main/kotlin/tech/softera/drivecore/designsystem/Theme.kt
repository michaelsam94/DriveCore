package tech.softera.drivecore.designsystem

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource

data class DrivePalette(
    val brand400: Color,
    val brand600: Color,
    val brand900: Color,
    val brand50: Color,
    val error: Color,
    val warning: Color,
    val success: Color,
    val info: Color,
    val regen: Color,
    val background: Color,
    val surface: Color,
    val outline: Color,
)

val LocalDrivePalette = staticCompositionLocalOf {
    DrivePalette(Brand400, Brand600, Brand900, Brand50, SemanticErrorNight, SemanticWarningNight, SemanticSuccessNight, SemanticInfo, RegenGreen, Neutral950, Neutral900, SurfaceHigh)
}

val LocalShouldAnimate = staticCompositionLocalOf { true }

@Composable
fun DriveCoreTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val palette = if (dark) {
        DrivePalette(
            brand400 = colorResource(R.color.dc_brand_400),
            brand600 = colorResource(R.color.dc_brand_600),
            brand900 = colorResource(R.color.dc_brand_900),
            brand50 = colorResource(R.color.dc_brand_50),
            error = colorResource(R.color.dc_semantic_error_night),
            warning = colorResource(R.color.dc_semantic_warning_night),
            success = colorResource(R.color.dc_semantic_success_night),
            info = colorResource(R.color.dc_semantic_info),
            regen = colorResource(R.color.dc_regen),
            background = colorResource(R.color.dc_neutral_950),
            surface = colorResource(R.color.dc_neutral_900),
            outline = colorResource(R.color.dc_surface_high),
        )
    } else {
        DrivePalette(
            brand400 = colorResource(R.color.dc_brand_400),
            brand600 = colorResource(R.color.dc_brand_600),
            brand900 = colorResource(R.color.dc_brand_900),
            brand50 = colorResource(R.color.dc_brand_50),
            error = colorResource(R.color.dc_semantic_error),
            warning = colorResource(R.color.dc_semantic_warning),
            success = colorResource(R.color.dc_semantic_success),
            info = colorResource(R.color.dc_semantic_info),
            regen = colorResource(R.color.dc_regen),
            background = colorResource(R.color.dc_neutral_50),
            surface = colorResource(R.color.dc_neutral_100),
            outline = colorResource(R.color.dc_neutral_200),
        )
    }
    val scheme = if (dark) {
        darkColorScheme(
            primary = palette.brand400,
            onPrimary = Neutral950,
            primaryContainer = palette.brand900,
            background = palette.background,
            surface = palette.surface,
            surfaceVariant = SurfaceHigh,
            onBackground = Neutral50,
            onSurface = Neutral50,
            onSurfaceVariant = Neutral200,
            error = palette.error,
            outline = palette.outline,
        )
    } else {
        lightColorScheme(
            primary = palette.brand400,
            onPrimary = Color.White,
            primaryContainer = palette.brand50,
            background = palette.background,
            surface = palette.surface,
            onBackground = Neutral900,
            onSurface = Neutral900,
            onSurfaceVariant = Neutral600,
            error = palette.error,
            outline = palette.outline,
        )
    }
    val context = LocalContext.current
    val animate = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    androidx.compose.runtime.CompositionLocalProvider(
        LocalDrivePalette provides palette,
        LocalShouldAnimate provides animate,
    ) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
