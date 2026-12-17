package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val FamilyGuardLightColorScheme = lightColorScheme(
    primary = CobaltBlue,
    onPrimary = CrispWhite,
    primaryContainer = SoftBlueContainer,
    onPrimaryContainer = OnSoftBlueContainer,
    secondary = SkyAzure,
    onSecondary = CrispWhite,
    secondaryContainer = ColorTokens.SecondaryContainer,
    onSecondaryContainer = DeepCobalt,
    tertiary = EmeraldSafe,
    onTertiary = CrispWhite,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = SlateInk,
    background = IceBlueSurface,
    onBackground = SlateInk,
    surface = CrispWhite,
    onSurface = SlateInk,
    surfaceVariant = ColorTokens.SurfaceVariant,
    onSurfaceVariant = SlateMuted,
    outline = SubtleBorder,
    outlineVariant = ColorTokens.OutlineVariant,
    error = CrimsonAlert,
    onError = CrispWhite,
    errorContainer = CrimsonSoft,
    onErrorContainer = ColorTokens.OnErrorContainer
)

private object ColorTokens {
    val SecondaryContainer = androidx.compose.ui.graphics.Color(0xFFE0F2FE)
    val SurfaceVariant = androidx.compose.ui.graphics.Color(0xFFF1F5F9)
    val OutlineVariant = androidx.compose.ui.graphics.Color(0xFFCBD5E1)
    val OnErrorContainer = androidx.compose.ui.graphics.Color(0xFF7F1D1D)
}

val FamilyGuardShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FamilyGuardTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FamilyGuardLightColorScheme,
        typography = FamilyGuardTypography,
        shapes = FamilyGuardShapes,
        content = content
    )
}
