package sk.rezo.mesec.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Farby značky anitaklimkova.sk: lesná zelená hlavička, smaragdová, zlatý akcent na pozadí #F9FAFB
private val Forest = Color(0xFF013220)
private val Emerald = Color(0xFF026440)
private val Gold = Color(0xFFC99D49)
private val White = Color(0xFFFFFFFF)

val LightColors = lightColorScheme(
    primary = Emerald,
    onPrimary = White,
    primaryContainer = Color(0xFFCFE9DA),
    onPrimaryContainer = Forest,
    secondary = Color(0xFF7A5A17),
    onSecondary = White,
    secondaryContainer = Color(0xFFF4E7CB),
    onSecondaryContainer = Color(0xFF3B2A05),
    tertiary = Color(0xFF2F7F86),
    onTertiary = White,
    background = Color(0xFFF9FAFB),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFF9FAFB),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE4EBE7),
    onSurfaceVariant = Color(0xFF46534C),
    outline = Color(0xFF76857D),
    outlineVariant = Color(0xFFC6D1CB),
    surfaceContainerLowest = White,
    surfaceContainerLow = Color(0xFFF3F6F4),
    surfaceContainer = Color(0xFFEDF2EF),
    surfaceContainerHigh = Color(0xFFE7EDE9),
    surfaceContainerHighest = Color(0xFFE1E8E4),
)

val DarkColors = darkColorScheme(
    primary = Color(0xFF86D6AC),
    onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF0E4D33),
    onPrimaryContainer = Color(0xFFCFE9DA),
    secondary = Color(0xFFE6C47F),
    onSecondary = Color(0xFF3B2A05),
    secondaryContainer = Color(0xFF5A4211),
    onSecondaryContainer = Color(0xFFF4E7CB),
    tertiary = Color(0xFF8FD0D6),
    onTertiary = Color(0xFF00363B),
    background = Color(0xFF07090A),
    onBackground = Color(0xFFE6EAE8),
    surface = Color(0xFF07090A),
    onSurface = Color(0xFFE6EAE8),
    surfaceVariant = Color(0xFF2C3330),
    onSurfaceVariant = Color(0xFFB9C2BD),
    outline = Color(0xFF86908B),
    outlineVariant = Color(0xFF39413D),
    surfaceContainerLowest = Color(0xFF1C2022),
    surfaceContainerLow = Color(0xFF15181A),
    surfaceContainer = Color(0xFF1C2022),
    surfaceContainerHigh = Color(0xFF242A2B),
    surfaceContainerHighest = Color(0xFF2E3436),
)

/** Tokeny značky mimo ColorScheme: zelená hlavička, „sklo“ nad ňou a paleta grafov. */
@Immutable
data class BrandColors(
    val headerTop: Color,
    val headerBottom: Color,
    val onHeader: Color,
    val onHeaderMuted: Color,
    /** Príjmy a výdavky na zelenej hlavičke (vzor Tatra banky: zelená / červená). */
    val onHeaderPositive: Color,
    val onHeaderNegative: Color,
    val accent: Color,
    val glassFill: Color,
    val glassSheen: Color,
    val glassStroke: Color,
    val income: Color,
    val expense: Color,
    val chart: List<Color>,
)

private val Chart = listOf(
    Emerald, Gold, Color(0xFF2F7F86), Color(0xFF8DB596),
    Color(0xFF8A5A2B), Color(0xFF5B6B7F), Color(0xFFB4533A), Color(0xFF7A4E7E),
)

val LightBrand = BrandColors(
    headerTop = Forest,
    headerBottom = Emerald,
    onHeader = White,
    onHeaderMuted = White.copy(alpha = 0.8f),
    onHeaderPositive = Color(0xFF8AF0C0),
    onHeaderNegative = Color(0xFFFFB0A8),
    accent = Gold,
    glassFill = White.copy(alpha = 0.10f),
    glassSheen = White.copy(alpha = 0.22f),
    glassStroke = White.copy(alpha = 0.30f),
    income = Emerald,
    expense = Color(0xFFB3261E),
    chart = Chart,
)

// Tmavý režim v duchu Tatra banky: takmer čierne pozadie, výrazné zelené/červené sumy
val DarkBrand = LightBrand.copy(
    headerTop = Color(0xFF00170E),
    headerBottom = Forest,
    glassFill = White.copy(alpha = 0.07f),
    glassSheen = White.copy(alpha = 0.14f),
    glassStroke = White.copy(alpha = 0.20f),
    income = Color(0xFF3DDC97),
    expense = Color(0xFFFF6B6B),
)
