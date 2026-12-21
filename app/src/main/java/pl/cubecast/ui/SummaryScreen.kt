package pl.cubecast.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.cubecast.core.AvgType
import pl.cubecast.core.DNF
import pl.cubecast.core.RankTable
import pl.cubecast.core.Times
import pl.cubecast.core.Wca

@Composable
fun SummaryScreen(vm: CalcViewModel) {
    val comp by vm.selected.collectAsStateWithLifecycle()
    val ev by vm.event.collectAsStateWithLifecycle()
    val round by vm.round.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val ranks by vm.ranks.collectAsStateWithLifecycle()
    val person = comp?.person ?: return
    val r = round ?: return

    // Konkurencje BLD: o miejscu decyduje najlepsze ułożenie.
    val single = r.finalSingle?.takeIf { it != DNF }
    val avg = r.finalAverage
    val mainIsSingle = ev.singleRanked
    val mainValue = if (mainIsSingle) single else avg
    val pbBefore = if (mainIsSingle) r.pbSingle else r.pbAverage
    val newPb = mainValue != null && mainValue != DNF && (pbBefore == null || mainValue < pbBefore)
    val newSingle = single != null && (r.pbSingle == null || single < r.pbSingle)
    val customHit = r.targetIsCustom && avg != null && r.target != null && avg < r.target

    Column(
        Modifier.fillMaxSize().background(C.Bg).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(C.Card2).clickable { vm.screen.value = Screen.CALC },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.ArrowBack, "Wróć", tint = C.Text) }
            Column {
                Text("${ev.name} · ${ev.formatLabel} · ${person.name}", color = C.Muted, fontSize = 13.sp, maxLines = 1)
                Text("Runda zakończona", color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Wynik główny
        val col = if (newPb) C.Green else C.Accent
        Column(
            Modifier.fillMaxWidth()
                .then(if (newPb) Modifier.shadow(20.dp, RoundedCornerShape(22.dp), ambientColor = C.Green, spotColor = C.Green) else Modifier)
                .clip(RoundedCornerShape(22.dp)).background(if (newPb) C.GreenBg else C.Card)
                .then(if (newPb) Modifier.border(1.dp, C.Green, RoundedCornerShape(22.dp)) else Modifier)
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val label = when {
                newPb && mainIsSingle -> "NOWY PR SINGLE"
                newPb -> "NOWY PR ŚREDNIEJ"
                mainIsSingle -> "NAJLEPSZE UŁOŻENIE"
                customHit -> "CEL OSIĄGNIĘTY"
                else -> if (ev.avgType == AvgType.MO3) "ŚREDNIA (Mo3)" else "ŚREDNIA (Ao5)"
            }
            Text(label, color = col, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            Text(Times.format(mainValue ?: DNF), color = col, fontSize = 64.sp, fontWeight = FontWeight.Bold, style = Num)
            if (pbBefore != null && mainValue != null && mainValue != DNF) {
                val diff = mainValue - pbBefore
                Text(
                    "poprzedni PR WCA: ${Times.format(pbBefore)} · " +
                        (if (diff < 0) "lepiej o ${Times.format(-diff)}" else if (diff == 0) "tyle samo" else "gorzej o ${Times.format(diff)}"),
                    color = if (newPb) Color(0xFF9FE9C4) else C.Muted, fontSize = 13.sp, style = Num,
                )
            }
            Text(timesLine(r.entered, ev.avgType), color = if (newPb) Color(0xFFCFE9DD) else C.Text, fontSize = 15.sp, style = Num)
            if (mainIsSingle && avg != null) {
                Text("Średnia: ${Times.format(avg)}", color = C.Muted, fontSize = 13.sp, style = Num)
            } else if (newSingle) {
                Text("Nowy PR single: ${Times.format(single)}", color = C.Green, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = Num)
            }
        }

        // Rankingi
        val type = if (mainIsSingle) "single" else "average"
        val tables = ranks?.second?.get(type)
        val pr = person.records[ev.id]
        val before = if (mainIsSingle) pr?.singleRanks else pr?.averageRanks
        val continent = person.continentId.ifEmpty { Wca.guessContinent(person.countryIso2) }
        if (mainValue != null && mainValue != DNF) {
            Text(if (newPb) "Nowe miejsce w rankingu" else "Taki wynik dałby miejsce", color = C.Muted, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RankBox(person.countryName.ifEmpty { "Kraj" }, tables?.get(person.countryIso2), mainValue, before?.country, Modifier.weight(1f))
                RankBox(Wca.continentName(continent), tables?.get(continent), mainValue, before?.continent, Modifier.weight(1f))
                RankBox("Świat", tables?.get("world"), mainValue, before?.world, Modifier.weight(1f))
            }
            if (tables == null) {
                Text(
                    if (vm.ranksConfigured) "Tabele rankingów jeszcze się nie pobrały – potrzebny internet i nocne przeliczenie na GitHubie."
                    else "Rankingi działają w wersji zbudowanej na GitHubie.",
                    color = C.Muted2, fontSize = 11.sp,
                )
            } else {
                ranks?.first?.take(10)?.let { Text("Rankingi WCA z dnia $it · „ok.” = szacunek ±kilka miejsc", color = C.Muted2, fontSize = 11.sp) }
            }
        }

        // Który to wynik ułożenia: każde dzisiejsze ułożenie na tle jego ułożeń z tej samej pozycji
        val h = history
        val attempts by vm.attempts.collectAsStateWithLifecycle()
        if (h != null && h.fullRounds.isNotEmpty()) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Card).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Który to wynik ułożenia?", color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                val vals = attempts.map { it.value }
                val ok = vals.filterNotNull().filter { it != DNF }
                val lo = ok.minOrNull() ?: 0
                val hi = ok.maxOrNull() ?: 1
                Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                    vals.forEachIndexed { i, v ->
                        val rank = v?.let { h.positionRank(i, it) }
                        val top3 = rank != null && v != DNF && rank.first <= 3
                        val barColor = when {
                            v == DNF -> C.Red
                            top3 -> C.Green
                            else -> Color(0xFF2A3442)
                        }
                        val frac = when {
                            v == null -> 0.05f
                            v == DNF -> 0.68f
                            hi == lo -> 0.5f
                            else -> (0.22 + 0.44 * (v - lo).toDouble() / (hi - lo)).toFloat()
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Text(
                                rank?.let { "${it.first}/${it.second}" } ?: "-",
                                color = if (top3) C.Green else C.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, style = Num, maxLines = 1,
                            )
                            Box(
                                Modifier.fillMaxWidth().fillMaxHeight(frac).clip(RoundedCornerShape(6.dp)).background(barColor),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                Text(
                                    Times.format(v), color = if (top3) C.AccentInk else C.Text, fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold, style = Num, maxLines = 1, modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                            Text("${i + 1}.", color = C.Muted, fontSize = 12.sp)
                        }
                    }
                }
                Text(
                    "Nad słupkiem: miejsce tego ułożenia wśród wszystkich jego oficjalnych ułożeń z tej samej pozycji " +
                        "(1 = najlepsze w historii). Zielone = top 3.",
                    color = C.Muted2, fontSize = 12.sp,
                )
            }
        }

        // Na tle jego wyników
        val share = if (avg != null && avg != DNF) h?.betterThanShare(avg) else null
        if (share != null) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Card).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Na tle jego wyników z zawodów", color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Ta średnia jest lepsza niż ${pct(share)} jego dotychczasowych średnich w ${ev.name}.", color = Color(0xFFB8C1CD), fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(14.dp)).background(C.Card2).clickable { vm.screen.value = Screen.CALC },
                contentAlignment = Alignment.Center,
            ) { Text("Popraw wyniki", color = C.Text, fontWeight = FontWeight.SemiBold) }
            Box(
                Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(14.dp)).background(C.Accent).clickable { vm.clearRound() },
                contentAlignment = Alignment.Center,
            ) { Text("Następna runda", color = C.AccentInk, fontWeight = FontWeight.Bold) }
        }
    }
}

/** Czasy rundy; w Ao5 odrzucone (najlepszy i najgorszy) w nawiasach. */
private fun timesLine(values: List<Int>, type: AvgType): String {
    if (type != AvgType.AO5 || values.size < 5) return values.joinToString(" · ") { Times.format(it) }
    val best = values.indices.minByOrNull { values[it] }
    val worst = values.indices.filter { it != best }.maxByOrNull { values[it] }
    return values.mapIndexed { i, v -> if (i == best || i == worst) "(${Times.format(v)})" else Times.format(v) }.joinToString(" · ")
}

@Composable
private fun RankBox(label: String, table: RankTable?, value: Int, before: Int?, modifier: Modifier) {
    val est = table?.rankOf(value)
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(C.Card).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label, color = C.Muted, fontSize = 12.sp, maxLines = 1)
        Text(
            est?.let { (if (it.exact) "" else "ok. ") + it.rank } ?: "-",
            color = C.Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold, style = Num, maxLines = 1,
        )
        Text(before?.let { "było $it" } ?: "nowy w rankingu", color = C.Muted2, fontSize = 11.sp)
    }
}
