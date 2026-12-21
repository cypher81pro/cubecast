package pl.cubecast.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.cubecast.R

/** Kolory z projektu „CubeCast – propozycja wyglądu”. */
object C {
    val Bg = Color(0xFF0B0E13)
    val Card = Color(0xFF131821)
    val Card2 = Color(0xFF161B24)
    val Chip = Color(0xFF1B2230)
    val Border = Color(0xFF263042)
    val Text = Color(0xFFE8ECF2)
    val Muted = Color(0xFF9AA4B2)
    val Muted2 = Color(0xFF8792A2)
    val Faint = Color(0xFF5F6B7C)
    val Accent = Color(0xFF3DD8FF)
    val AccentInk = Color(0xFF06222B)
    val AccentBg = Color(0xFF12303A)
    val Green = Color(0xFF3DF59A)
    val GreenBg = Color(0xFF0F2A20)
    val GreenChip = Color(0xFF163A2B)
    val Red = Color(0xFFFF7A7A)
    val Orange = Color(0xFFFFB454)
    val OrangeBg = Color(0xFF3A2A12)
    val Track = Color(0xFF1F2733)
}

/** Cyfry o stałej szerokości, żeby czasy nie „skakały”. */
val Num = TextStyle(fontFeatureSettings = "tnum")

fun eventIcon(id: String): Int = when (id) {
    "333" -> R.drawable.ev_333
    "222" -> R.drawable.ev_222
    "444" -> R.drawable.ev_444
    "555" -> R.drawable.ev_555
    "666" -> R.drawable.ev_666
    "777" -> R.drawable.ev_777
    "333bf" -> R.drawable.ev_333bf
    "333oh" -> R.drawable.ev_333oh
    "clock" -> R.drawable.ev_clock
    "minx" -> R.drawable.ev_minx
    "pyram" -> R.drawable.ev_pyram
    "skewb" -> R.drawable.ev_skewb
    "sq1" -> R.drawable.ev_sq1
    "444bf" -> R.drawable.ev_444bf
    "555bf" -> R.drawable.ev_555bf
    else -> R.drawable.ev_fto
}

@Composable
fun EventIcon(id: String, tint: Color, size: Dp = 22.dp) {
    Icon(painterResource(eventIcon(id)), contentDescription = null, tint = tint, modifier = Modifier.size(size))
}

fun initials(name: String): String =
    name.split(" ").filter { it.isNotBlank() }.let { p ->
        ((p.firstOrNull()?.take(1) ?: "") + (p.drop(1).lastOrNull()?.take(1) ?: "")).uppercase()
    }.ifEmpty { "?" }

@Composable
fun Avatar(name: String, color: Color = C.Accent, bg: Color = C.Chip, size: Dp = 42.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center,
    ) { Text(initials(name), color = color, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}

fun pct(p: Double): String = "${(p * 100).toInt().coerceIn(0, 100)}%"
