package edu.ucne.compiladorjay.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Tema claro pastel: es el que la app usa siempre por defecto, para que
// se vea igual de "lindo" en cualquier dispositivo, sin depender de los
// colores dinamicos del sistema (Android 12+).
private val LightColorScheme = lightColorScheme(
    primary = LavandaPastelOscuro,
    onPrimary = Color.White,
    primaryContainer = LavandaPastel,
    onPrimaryContainer = TextoPrincipal,

    secondary = AzulPastelOscuro,
    onSecondary = Color.White,
    secondaryContainer = AzulPastel,
    onSecondaryContainer = TextoPrincipal,

    tertiary = RosaPastelOscuro,
    onTertiary = Color.White,
    tertiaryContainer = RosaPastel,
    onTertiaryContainer = TextoPrincipal,

    background = FondoApp,
    onBackground = TextoPrincipal,

    surface = SuperficieTarjeta,
    onSurface = TextoPrincipal,
    surfaceVariant = SuperficieTarjetaAlterna,
    onSurfaceVariant = TextoSecundario,

    error = ErrorTexto,
    onError = Color.White,
    errorContainer = ErrorFondo,
    onErrorContainer = ErrorTexto,

    outline = TextoSecundario
)

// Version tenue de la misma paleta para cuando el sistema esta en modo oscuro.
private val DarkColorScheme = darkColorScheme(
    primary = LavandaOscuroTema,
    onPrimary = FondoOscuroTema,
    secondary = AzulOscuroTema,
    onSecondary = FondoOscuroTema,
    tertiary = RosaOscuroTema,
    onTertiary = FondoOscuroTema,
    background = FondoOscuroTema,
    onBackground = RosaPastel,
    surface = SuperficieOscuroTema,
    onSurface = RosaPastel,
    error = ErrorTexto,
    onError = FondoOscuroTema
)

@Composable
fun CompiladorJayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}