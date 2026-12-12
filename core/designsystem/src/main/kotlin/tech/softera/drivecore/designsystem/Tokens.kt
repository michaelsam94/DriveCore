package tech.softera.drivecore.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Brand50 = Color(0xFFE6FBFA)
val Brand100 = Color(0xFFBFF3F0)
val Brand400 = Color(0xFF19C2B8)
val Brand600 = Color(0xFF0E9990)
val Brand900 = Color(0xFF063B38)
val Neutral50 = Color(0xFFF3F5F7)
val Neutral100 = Color(0xFFE6EAEE)
val Neutral200 = Color(0xFFCDD4DB)
val Neutral600 = Color(0xFF5B6773)
val Neutral900 = Color(0xFF151A1F)
val Neutral950 = Color(0xFF0B0E11)
val SurfaceHigh = Color(0xFF1C232A)
val SemanticSuccess = Color(0xFF2E7D32)
val SemanticWarning = Color(0xFFF57C00)
val SemanticError = Color(0xFFB00020)
val SemanticInfo = Color(0xFF0277BD)
val SemanticErrorNight = Color(0xFFFF5A65)
val SemanticWarningNight = Color(0xFFFFB240)
val SemanticSuccessNight = Color(0xFF5BD46A)
val RegenGreen = Color(0xFF5BD46A)

val HeadingFont = FontFamily(
    Font(R.font.barlow_semi_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_semi_condensed_semibold, FontWeight.SemiBold),
)
val BodyFont = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
)
val MonoFont = FontFamily(Font(R.font.jetbrains_mono_regular, FontWeight.Normal))

private const val Tnum = "tnum"

val AppTypography = androidx.compose.material3.Typography(
    displayLarge = TextStyle(fontFamily = HeadingFont, fontWeight = FontWeight.SemiBold, fontSize = 112.sp, lineHeight = 116.sp, letterSpacing = (-1).sp, fontFeatureSettings = Tnum),
    displayMedium = TextStyle(fontFamily = HeadingFont, fontWeight = FontWeight.SemiBold, fontSize = 64.sp, lineHeight = 72.sp, fontFeatureSettings = Tnum),
    headlineLarge = TextStyle(fontFamily = HeadingFont, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 52.sp),
    headlineMedium = TextStyle(fontFamily = HeadingFont, fontWeight = FontWeight.Medium, fontSize = 36.sp, lineHeight = 44.sp, fontFeatureSettings = Tnum),
    titleLarge = TextStyle(fontFamily = HeadingFont, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp),
    titleMedium = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 28.sp, lineHeight = 36.sp, letterSpacing = 0.15.sp),
    bodyLarge = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Normal, fontSize = 28.sp, lineHeight = 36.sp, letterSpacing = 0.25.sp),
    bodyMedium = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 32.sp, letterSpacing = 0.25.sp),
    labelLarge = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = 0.1.sp),
    labelSmall = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = 0.8.sp),
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(38.dp),
)

object Spacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
    val xxl = 48.dp
    val xxxl = 64.dp
}

object TouchTarget {
    val Min = 76.dp
}
