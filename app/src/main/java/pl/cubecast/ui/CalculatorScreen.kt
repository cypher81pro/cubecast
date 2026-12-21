package pl.cubecast.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import pl.cubecast.core.DNF
import pl.cubecast.core.History
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.cubecast.core.Attempt
import pl.cubecast.core.Chance
import pl.cubecast.core.EventDef
import pl.cubecast.core.Events
import pl.cubecast.core.Needed
import pl.cubecast.core.RoundCalc
import pl.cubecast.core.Times
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Rounded12 = RoundedCornerShape(12.dp)
private val Rounded16 = RoundedCornerShape(16.dp)

@Composable
fun CalculatorScreen(vm: CalcViewModel) {
    val comp by vm.selected.collectAsStateWithLifecycle()
    val ev by vm.event.collectAsStateWithLifecycle()
    val attempts by vm.attempts.collectAsStateWithLifecycle()
    val cursor by vm.cursor.collectAsStateWithLifecycle()
    val buffer by vm.buffer.collectAsStateWithLifecycle()
    val round by vm.round.collectAsStateWithLifecycle()
    val chance by vm.chance.collectAsStateWithLifecycle()
    val useCustom by vm.useCustom.collectAsStateWithLifecycle()
    val custom by vm.customTarget.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }
    var targetDialog by remember { mutableStateOf(false) }
    var clearDialog by remember { mutableStateOf(false) }
    val person = comp?.person ?: return
    val r = round ?: return

    Column(
        Modifier.fillMaxSize().background(C.Bg).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Zawodnik
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(person.name)
            Column(Modifier.weight(1f)) {
                Text(person.name, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                val t = vm.lastRefresh(person.wcaId)
                val when_ = if (t > 0) SimpleDateFormat("d.MM, HH:mm", Locale.forLanguageTag("pl")).format(Date(t)) else "-"
                Text("${person.wcaId} · wyniki z $when_", color = C.Muted, fontSize = 12.sp)
            }
            Box(
                Modifier.clip(Rounded12).background(C.Card2).border(1.dp, C.Border, Rounded12)
                    .clickable { vm.screen.value = Screen.COMPETITORS }.padding(horizontal = 14.dp, vertical = 9.dp),
            ) { Text("Zmień", color = C.Text, fontSize = 13.sp) }
        }

        // Konkurencja (menu rozwijane)
        val pr = person.records[ev.id]
        Row(
            Modifier.fillMaxWidth().height(60.dp).clip(Rounded16).background(C.Card)
                .border(if (menuOpen) 1.5.dp else 1.dp, if (menuOpen) C.Accent else C.Border, Rounded16)
                .clickable { menuOpen = !menuOpen }.padding(start = 8.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(44.dp).clip(Rounded12).background(C.Accent), contentAlignment = Alignment.Center) {
                EventIcon(ev.id, C.AccentInk, 26.dp)
            }
            Column(Modifier.weight(1f)) {
                Text(ev.name, color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(
                    ev.formatLabel + (pr?.let { " · PR ${Times.format(it.single)} / ${Times.format(it.average)}" } ?: " · brak oficjalnego wyniku"),
                    color = C.Muted, fontSize = 12.sp, style = Num,
                )
            }
            Icon(if (menuOpen) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, null, tint = if (menuOpen) C.Accent else C.Muted)
        }

        if (menuOpen) {
            EventMenu(vm, ev, Modifier.weight(1f)) { menuOpen = false }
            return@Column
        }

        // Cel
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Cel:", color = C.Muted, fontSize = 13.sp)
            TargetChip("PR WCA ${Times.format(r.pbAverage)}", selected = !useCustom || custom == null) { vm.setUseCustom(false) }
            TargetChip(
                if (custom != null) "Własny ${Times.format(custom)}" else "Własny cel",
                selected = useCustom && custom != null,
            ) { if (custom == null || (useCustom)) targetDialog = true else vm.setUseCustom(true) }
            Box(Modifier.weight(1f))
            Box(
                Modifier.clip(RoundedCornerShape(10.dp)).background(C.Card2).clickable { clearDialog = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) { Text("Wyczyść", color = C.Red, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        }

        // Ułożenia
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            attempts.forEachIndexed { i, a ->
                AttemptRow(
                    index = i, a = a, selected = i == cursor, buffer = if (i == cursor) buffer else "",
                    newSingle = RoundCalc.isNewSingle(a.value, r.pbSingle) && !(i == cursor && buffer.isNotEmpty()),
                    hint = if (i == cursor && a.isEmpty) hintFor(r.needed, r.pbSingle, ev) else null,
                    onTap = { vm.tapRow(i) }, onLongPress = { vm.clearRow(i) },
                    onPlus2 = { vm.addPlus2(i) }, onPlus2Reset = { vm.resetPlus2(i) },
                    onDnf = { vm.toggleDnf(i) },
                )
            }
        }

        val history by vm.history.collectAsStateWithLifecycle()
        val editing by vm.editing.collectAsStateWithLifecycle()
        StatsCard(ev, r, chance, history)

        // Klawiatura zajmuje całe pozostałe miejsce – przyciski dopasowują wysokość do ekranu.
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            if (r.complete && !editing) {
                // Komplet wyników: klawiatura niepotrzebna – w jej miejscu przycisk podsumowania.
                Box(
                    Modifier.fillMaxWidth().height(min(64.dp, maxHeight)).clip(RoundedCornerShape(16.dp)).background(C.Accent)
                        .clickable { vm.screen.value = Screen.SUMMARY },
                    contentAlignment = Alignment.Center,
                ) { Text("Podsumowanie rundy", color = C.AccentInk, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            } else {
                val keyH = min(54.dp, (maxHeight - 18.dp) / 4).coerceAtLeast(30.dp)
                Keypad(onDigit = vm::digit, onBack = vm::backspace, onOk = vm::ok, keyHeight = keyH)
            }
        }
    }

    if (clearDialog) {
        AlertDialog(
            onDismissRequest = { clearDialog = false },
            containerColor = C.Card,
            title = { Text("Wyczyścić wszystkie wyniki?", color = C.Text) },
            text = { Text("Wszystkie wpisane czasy tej rundy zostaną usunięte.", color = C.Muted) },
            confirmButton = { TextButton(onClick = { clearDialog = false; vm.clearRound() }) { Text("Wyczyść", color = C.Red) } },
            dismissButton = { TextButton(onClick = { clearDialog = false }) { Text("Anuluj", color = C.Muted) } },
        )
    }

    if (targetDialog) {
        TargetDialog(custom, onDismiss = { targetDialog = false }) { v ->
            targetDialog = false
            vm.setCustomTarget(v)
        }
    }
}

private fun hintFor(needed: Needed?, pbSingle: Int?, ev: EventDef): String? = when {
    ev.singleRanked && pbSingle != null -> "PR single: poniżej ${Times.format(pbSingle)}"
    needed is Needed.Below -> "PR średniej: poniżej ${Times.format(needed.below)}"
    pbSingle != null -> "PR single: poniżej ${Times.format(pbSingle)}"
    else -> null
}

@Composable
private fun TargetChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(if (selected) C.AccentBg else C.Card2)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(text, color = if (selected) C.Accent else C.Muted, fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, style = Num)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AttemptRow(
    index: Int, a: Attempt, selected: Boolean, buffer: String, newSingle: Boolean, hint: String?,
    onTap: () -> Unit, onLongPress: () -> Unit, onPlus2: () -> Unit, onPlus2Reset: () -> Unit, onDnf: () -> Unit,
) {
    val typing = selected && buffer.isNotEmpty()
    val bg = if (newSingle) C.GreenBg else C.Card
    val mod = Modifier.fillMaxWidth().height(44.dp)
        .then(if (newSingle) Modifier.shadow(14.dp, Rounded12, ambientColor = C.Green, spotColor = C.Green) else Modifier)
        .clip(Rounded12).background(bg)
        .then(
            when {
                newSingle -> Modifier.border(1.dp, C.Green, Rounded12)
                selected -> Modifier.border(1.5.dp, C.Accent, Rounded12)
                else -> Modifier
            },
        )
        .combinedClickable(onClick = onTap, onLongClick = onLongPress)
        .padding(start = 14.dp, end = 8.dp)
    Row(mod, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${index + 1}", color = if (newSingle) C.Green else if (selected) C.Accent else C.Faint, fontSize = 12.sp, modifier = Modifier.width(16.dp))
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            when {
                typing -> {
                    // W trakcie pisania: tylko podgląd, bez liczenia.
                    val v = Times.parseDigits(buffer)
                    Text(v?.let { Times.format(it) } ?: "$buffer?", color = if (v == null) C.Red else C.Accent,
                        fontSize = 22.sp, fontWeight = FontWeight.Bold, style = Num)
                    Box(Modifier.padding(start = 4.dp).width(2.dp).height(20.dp).background(C.Accent))
                }
                a.dnf -> {
                    Text("DNF", color = C.Red, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    a.raw?.let { Text("  (${Times.format(it)})", color = C.Muted, fontSize = 13.sp, style = Num) }
                }
                a.raw != null -> {
                    val col = if (newSingle) C.Green else C.Text
                    Text(Times.format(a.value), color = col, fontSize = 22.sp, fontWeight = FontWeight.Bold, style = Num)
                    if (a.plus2 > 0) {
                        Text("  (${Times.format(a.raw)} +${2 * a.plus2})", color = C.Orange, fontSize = 13.sp, style = Num)
                    } else if (newSingle) {
                        Text("  NOWY PR SINGLE", color = C.Green, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                selected -> {
                    Box(Modifier.width(2.dp).height(20.dp).background(C.Accent))
                    Text("  " + (hint ?: "wpisz czas"), color = C.Muted, fontSize = 14.sp, maxLines = 1)
                }
                else -> Text("—", color = C.Faint, fontSize = 18.sp)
            }
        }
        SmallButton(
            if (a.plus2 > 0) "+2 ×${a.plus2}" else "+2",
            active = a.plus2 > 0, activeColor = C.Orange, activeBg = C.OrangeBg, green = newSingle,
            onClick = onPlus2, onLongClick = onPlus2Reset,
        )
        SmallButton("DNF", active = a.dnf, activeColor = C.Red, activeBg = Color(0xFF3A1A1A), green = newSingle, onClick = onDnf)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SmallButton(
    text: String, active: Boolean, activeColor: Color, activeBg: Color, green: Boolean,
    onClick: () -> Unit, onLongClick: (() -> Unit)? = null,
) {
    Box(
        Modifier.height(34.dp).clip(RoundedCornerShape(9.dp))
            .background(if (active) activeBg else if (green) C.GreenChip else C.Chip)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = if (active) activeColor else if (green) Color(0xFF9FE9C4) else C.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Karta średnich – ta sama wysokość w trakcie i po rundzie. */
@Composable
private fun StatsCard(ev: EventDef, r: RoundView, chance: Chance?, history: History?) {
    val sure = !r.complete && r.needed == Needed.Guaranteed
    val mainFinal = if (ev.singleRanked) r.finalSingle?.takeIf { it != DNF } else r.finalAverage?.takeIf { it != DNF }
    val pbBefore = if (ev.singleRanked) r.pbSingle else r.pbAverage
    val newPr = r.complete && mainFinal != null && (pbBefore == null || mainFinal < pbBefore)
    val glow = sure || newPr
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().height(172.dp)
            .then(if (glow) Modifier.shadow(16.dp, shape, ambientColor = C.Green, spotColor = C.Green) else Modifier)
            .clip(shape).background(if (glow) C.GreenBg else C.Card)
            .then(if (glow) Modifier.border(1.dp, C.Green, shape) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Trzy liczby u góry
        Row {
            when {
                r.complete -> {
                    Stat("Średnia", Times.format(r.finalAverage), if (newPr && !ev.singleRanked) C.Green else C.Text, Modifier.weight(1f))
                    Stat("Najlepsze", Times.format(r.finalSingle), if (RoundCalc.isNewSingle(r.finalSingle, r.pbSingle)) C.Green else C.Text, Modifier.weight(1f))
                    Stat(if (ev.singleRanked) "PR single" else "PR WCA", Times.format(pbBefore), C.Muted, Modifier.weight(1f))
                }
                r.bpa != null -> {
                    Stat("Średnia teraz", Times.format(r.current), C.Text, Modifier.weight(1f))
                    Stat("BPA", Times.format(r.bpa), C.Green, Modifier.weight(1f))
                    if (r.wpa != null) Stat("WPA", Times.format(r.wpa), C.Red, Modifier.weight(1f))
                    else Stat("Cel", Times.format(r.target), C.Muted, Modifier.weight(1f))
                }
                else -> {
                    Stat("Średnia teraz", Times.format(r.current), C.Text, Modifier.weight(1f))
                    Stat("Najlepsze", Times.format(r.entered.minOrNull()), C.Text, Modifier.weight(1f))
                    Stat("Cel", Times.format(r.target), C.Muted, Modifier.weight(1f))
                }
            }
        }

        if (r.complete) {
            Text(
                when {
                    newPr && ev.singleRanked -> "GRATULACJE – NOWY PR SINGLE"
                    newPr -> "GRATULACJE – NOWY PR W ŚREDNIEJ"
                    r.targetIsCustom && r.target != null && r.finalAverage != null && r.finalAverage < r.target -> "Cel osiągnięty!"
                    else -> "Runda zakończona · ostatnie oficjalne średnie"
                },
                color = if (newPr) C.Green else C.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1,
            )
            val recent = history?.recentAverages(5) ?: emptyList()
            if (recent.size >= 2 || (recent.isNotEmpty() && r.finalAverage != null)) {
                AverageTrend(recent, r.finalAverage?.takeIf { it != DNF }, Modifier.fillMaxWidth().weight(1f))
            } else {
                Text("Za mało oficjalnych rund do wykresu", color = C.Muted2, fontSize = 11.sp)
            }
            return@Column
        }

        val line = when (val n = r.needed) {
            null -> if (r.target == null) "Brak oficjalnej średniej – ustaw własny cel" else null
            Needed.Guaranteed -> "PR średniej już pewny – wynik będzie najlepszy!"
            Needed.Impossible -> "PR średniej poza zasięgiem w tej rundzie"
            is Needed.Below -> if (n.remaining == 1) "Na PR: w ostatnim ułożeniu poniżej ${Times.format(n.below)}"
            else "Na PR: średnio poniżej ${Times.format(n.below)} (${n.remaining} ułoż.)"
        }
        if (line != null) {
            Text(line, color = when (r.needed) {
                Needed.Guaranteed -> C.Green
                Needed.Impossible -> C.Muted
                else -> C.Accent
            }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = Num, maxLines = 1)
        }
        when {
            chance != null -> {
                val p = if (ev.singleRanked) chance.pbSingle else chance.pbAverage ?: chance.pbSingle
                val label = if (ev.singleRanked || chance.pbAverage == null) "Szansa na PR single" else "Szansa na PR średniej"
                if (p != null) {
                    Row {
                        Text(label, color = C.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(pct(p), color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(C.Track)) {
                        Box(Modifier.fillMaxWidth(p.toFloat().coerceIn(0.01f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(C.Accent))
                    }
                }
                val extra = listOfNotNull(
                    chance.expectedAverage?.let { "Prognoza: ok. ${Times.format(it)}" },
                    if (!ev.singleRanked && chance.pbAverage != null && chance.pbSingle != null && r.pbSingle != null)
                        "PR single: ${pct(chance.pbSingle!!)}" else null,
                ).joinToString(" · ")
                if (extra.isNotEmpty()) Text(extra, color = C.Muted2, fontSize = 11.sp, style = Num, maxLines = 1)
                chance.note?.let { Text(it, color = C.Muted2, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            history?.hasData != true -> Text("Za mało ułożeń z zawodów do prognozy", color = C.Muted2, fontSize = 11.sp)
        }
    }
}

/** Wygładzony wykres średnich z ostatnich oficjalnych rund + dzisiejsza (wyróżniona). */
@Composable
private fun AverageTrend(recent: List<Int>, today: Int?, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val label = TextStyle(color = C.Muted, fontSize = 10.sp, fontFeatureSettings = "tnum")
    val labelToday = TextStyle(color = C.Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    Canvas(modifier) {
        val values = recent + listOfNotNull(today)
        if (values.size < 2) return@Canvas
        val top = 16.dp.toPx()
        val bottom = size.height - 4.dp.toPx()
        val left = 18.dp.toPx()
        val right = size.width - 18.dp.toPx()
        val lo = values.min().toFloat()
        val hi = values.max().toFloat()
        val span = (hi - lo).coerceAtLeast(1f)
        // szybszy czas = wyżej
        fun y(v: Int) = top + (v - lo) / span * (bottom - top)
        fun x(i: Int) = left + (right - left) * i / (values.size - 1)
        val pts = values.mapIndexed { i, v -> Offset(x(i), y(v)) }
        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                val p0 = pts[i - 1]; val p1 = pts[i]
                val cx = (p0.x + p1.x) / 2
                cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
            }
        }
        drawPath(path, C.Muted.copy(alpha = 0.7f), style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        pts.forEachIndexed { i, p ->
            val isToday = today != null && i == pts.lastIndex
            drawCircle(if (isToday) C.Accent else C.Muted, if (isToday) 5.dp.toPx() else 3.5.dp.toPx(), p)
            val text = (if (isToday) "dziś " else "") + Times.format(values[i])
            val layout = measurer.measure(AnnotatedString(text), if (isToday) labelToday else label)
            val tx = (p.x - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            val ty = (p.y - layout.size.height - 4.dp.toPx()).coerceAtLeast(0f)
            drawText(layout, topLeft = Offset(tx, ty))
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, color = C.Muted, fontSize = 11.sp)
        Text(value, color = color, fontSize = 22.sp, fontWeight = FontWeight.Bold, style = Num, maxLines = 1)
    }
}

@Composable
private fun Keypad(onDigit: (Char) -> Unit, onBack: () -> Unit, onOk: () -> Unit, keyHeight: Dp = 52.dp) {
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", "OK")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { k ->
                    val ok = k == "OK"
                    Box(
                        Modifier.weight(1f).height(keyHeight).clip(Rounded12).background(if (ok) C.Accent else C.Card2)
                            .clickable {
                                when (k) {
                                    "OK" -> onOk()
                                    "⌫" -> onBack()
                                    else -> onDigit(k[0])
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(k, color = if (ok) C.AccentInk else if (k == "⌫") C.Muted else C.Text,
                            fontSize = if (ok) 16.sp else 22.sp, fontWeight = if (ok) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

/** Menu konkurencji: najpierw te, w których zawodnik startował (wg liczby rund), potem pozostałe. */
@Composable
private fun EventMenu(vm: CalcViewModel, current: EventDef, modifier: Modifier, onClose: () -> Unit) {
    val comp by vm.selected.collectAsStateWithLifecycle()
    val person = comp?.person
    val roundsCount = comp?.results?.groupingBy { it.eventId }?.eachCount() ?: emptyMap()
    val done = Events.all.filter { person?.records?.containsKey(it.id) == true }
        .sortedByDescending { roundsCount[it.id] ?: 0 }
    val rest = Events.all.filter { it !in done }
    LazyColumn(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF151A23))
            .border(1.dp, C.Border, RoundedCornerShape(18.dp)).padding(8.dp),
    ) {
        if (done.isNotEmpty()) item { MenuHeader("STARTOWAŁ · WG LICZBY RUND") }
        items(done) { e ->
            val pr = person?.records?.get(e.id)
            MenuRow(e, e.id == current.id, "${Times.format(pr?.single)} / ${Times.format(pr?.average)}") { vm.selectEvent(e.id); onClose() }
        }
        if (rest.isNotEmpty()) item { MenuHeader("POZOSTAŁE") }
        items(rest) { e -> MenuRow(e, e.id == current.id, null) { vm.selectEvent(e.id); onClose() } }
    }
}

@Composable
private fun MenuHeader(t: String) {
    Text(t, color = Color(0xFF7E8898), fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 4.dp))
}

@Composable
private fun MenuRow(e: EventDef, selected: Boolean, pb: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) C.AccentBg else Color.Transparent).clickable(onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        EventIcon(e.id, if (selected) C.Accent else C.Muted, 20.dp)
        Text(e.name, color = if (selected) C.Accent else C.Text, fontSize = 15.sp,
            fontWeight = if (pb != null) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f), maxLines = 1)
        if (e.id == "fto") {
            Text("NOWA", color = Color(0xFFFFC24D), fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(C.OrangeBg).padding(horizontal = 6.dp, vertical = 2.dp))
        }
        Text(e.formatLabel, color = Color(0xFF7E8898), fontSize = 11.sp)
        if (pb != null) Text(pb, color = Color(0xFFB8C1CD), fontSize = 13.sp, style = Num, maxLines = 1)
    }
}

/** Własny cel średniej – wpisywany tak samo, samymi cyframi. */
@Composable
private fun TargetDialog(current: Int?, onDismiss: () -> Unit, onSave: (Int?) -> Unit) {
    var digits by remember { mutableStateOf("") }
    val v = Times.parseDigits(digits)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Card,
        title = { Text("Własny cel średniej", color = C.Text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (digits.isEmpty()) (current?.let { "Teraz: ${Times.format(it)}" } ?: "Wpisz cyframi, np. 920 = 9.20")
                    else (v?.let { Times.format(it) } ?: "$digits?"),
                    color = if (digits.isNotEmpty() && v == null) C.Red else C.Accent, fontSize = 32.sp, fontWeight = FontWeight.Bold, style = Num,
                )
                Keypad(
                    onDigit = { d -> if (digits.length < 7) digits = (digits + d).trimStart('0') },
                    onBack = { digits = digits.dropLast(1) },
                    onOk = { if (v != null) onSave(v) },
                    keyHeight = 46.dp,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(null) }) { Text("Usuń cel", color = C.Muted) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj", color = C.Muted) } },
    )
}
