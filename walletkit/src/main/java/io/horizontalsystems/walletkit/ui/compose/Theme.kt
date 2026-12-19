package io.horizontalsystems.walletkit.ui.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Shapes
import androidx.compose.material.darkColors
import androidx.compose.material.lightColors
import androidx.compose.material3.MaterialTheme as MaterialTheme3
import androidx.compose.material3.Shapes as Shapes3
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material.MaterialTheme
import androidx.compose.material.RippleConfiguration
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp


val lightPalette = Colors(
    jacob = Color(0xFF895100),
    remus = Color(0xFF1C7257),
    lucian = Color(0xFFAE3549),
    tyler = Color(0xFFF2F4F8),
    leah = Color(0xFF171D2E),
    lawrence = Color.White,
    laguna = Color(0xFF315E99),
    raina = Color(0xBFFFFFFF),
    andy = Color(0xFF69758B),
    blade = Color(0xFFE7EBF3),
    ocean = Color(0xFF245CA4),
    grey = Color(0xFF536077),
    line = Color(0xFFD4DCE9),
)

val darkPalette = Colors(
    jacob = Color(0xFFF5B83D),
    remus = Color(0xFF76CDB0),
    lucian = Color(0xFFF48F9A),
    tyler = Color(0xFF121626),
    leah = Color(0xFFF5F6FA),
    lawrence = Color(0xFF1B2032),
    laguna = Color(0xFF91B6EB),
    raina = Color(0x226F7D9E),
    andy = Color(0xFF8D9AB2),
    blade = Color(0xFF253048),
    ocean = Color(0xFF9DBFF2),
    grey = Color(0xFFAAB5CA),
    line = Color(0xFF364059),
)

// Shared geometry for new and migrated Compose surfaces.
object WalletUi {
    val gutter = 16.dp
    val control = RoundedCornerShape(12.dp)
    val panel = RoundedCornerShape(16.dp)
    val touchTarget = 48.dp
    val iconSize = 24.dp
    val hairline = 1.dp
}

@Composable
fun ComposeAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) darkPalette else lightPalette
    val materialColors = remember(darkTheme) {
        (if (darkTheme) darkColors() else lightColors()).copy(
            primary = colors.actionFill,
            onPrimary = colors.onAction,
            secondary = colors.jacob,
            onSecondary = if (darkTheme) colors.onAction else Color.White,
            background = colors.tyler,
            onBackground = colors.leah,
            surface = colors.lawrence,
            onSurface = colors.leah,
            error = colors.lucian,
            onError = if (darkTheme) colors.onAction else Color.White,
        )
    }
    val materialScheme = remember(darkTheme) {
        (if (darkTheme) darkColorScheme() else lightColorScheme()).copy(
            primary = colors.jacob,
            onPrimary = if (darkTheme) colors.onAction else Color.White,
            primaryContainer = colors.blade,
            onPrimaryContainer = colors.leah,
            secondary = colors.jacob,
            onSecondary = if (darkTheme) colors.onAction else Color.White,
            secondaryContainer = colors.blade,
            onSecondaryContainer = colors.leah,
            background = colors.tyler,
            onBackground = colors.leah,
            surface = colors.lawrence,
            onSurface = colors.leah,
            surfaceVariant = colors.blade,
            onSurfaceVariant = colors.grey,
            surfaceContainerLow = colors.lawrence,
            surfaceContainer = colors.lawrence,
            surfaceContainerHigh = colors.blade,
            surfaceContainerHighest = colors.blade,
            surfaceTint = colors.jacob,
            outline = colors.grey,
            outlineVariant = colors.line,
            error = colors.lucian,
            onError = if (darkTheme) colors.onAction else Color.White,
        )
    }

    ProvideLocalAssets(colors = colors, typography = remember { Typography() }) {
        MaterialTheme(
            colors = materialColors,
            shapes = Shapes(small = WalletUi.control, medium = WalletUi.panel, large = WalletUi.panel),
            typography = androidx.compose.material.Typography(defaultFontFamily = manropeFont),
        ) {
            MaterialTheme3(
                colorScheme = materialScheme,
                shapes = Shapes3(small = WalletUi.control, medium = WalletUi.panel, large = WalletUi.panel),
                content = content,
            )
        }
    }
}

private val MyRippleAlpha = RippleAlpha(0.5f, 0.5f, 0.5f, 0.5f)

@OptIn(ExperimentalMaterialApi::class)
val MyRippleConfiguration =
    RippleConfiguration(color = Color.Black, rippleAlpha = MyRippleAlpha)

object ComposeAppTheme {
    val colors: Colors
        @Composable
        get() = LocalColors.current

    val typography: Typography
        @Composable
        get() = LocalTypography.current
}

@Composable
fun ProvideLocalAssets(
    colors: Colors,
    typography: Typography,
    content: @Composable () -> Unit
) {

    val colorPalette = remember {
        // Explicitly creating a new object here so we don't mutate the initial [colors]
        // provided, and overwrite the values set in it.
        colors.copy()
    }
    colorPalette.update(colors)
    CompositionLocalProvider(
        LocalColors provides colorPalette,
        LocalTypography provides typography,
        content = content
    )
}

val LocalColors = compositionLocalOf<Colors> {
    error("No Colors provided")
}
