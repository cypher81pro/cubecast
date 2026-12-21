package pl.cubecast.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pl.cubecast.core.Times

private val avatarColors = listOf(C.Accent, Color(0xFFB48CFF), Color(0xFFFFC24D), Color(0xFFFF5FA2), C.Green)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CompetitorsScreen(vm: CalcViewModel) {
    val list by vm.competitors.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var id by remember { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<Competitor?>(null) }
    val first = list.isEmpty()

    Column(
        Modifier.fillMaxSize().background(C.Bg).padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!first) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(C.Card2)
                        .clickable { vm.screen.value = Screen.CALC },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.ArrowBack, "Wróć", tint = C.Text) }
            }
            Text(if (first) "Witaj w CubeCast" else "Wybierz zawodnika", color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        if (first) {
            Text(
                "Wpisz WCA ID zawodnika, któremu kibicujesz. Aplikacja pobierze jego wyniki z WCA " +
                    "i zapisze je na telefonie, żeby działały też bez internetu na zawodach.",
                color = C.Muted, fontSize = 14.sp,
            )
        }

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Card).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Dodaj zawodnika po WCA ID", color = C.Muted, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp)).background(C.Bg)
                        .border(1.5.dp, C.Accent, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (id.isEmpty()) Text("np. 2024ABCD01", color = C.Faint, fontSize = 18.sp)
                    BasicTextField(
                        value = id,
                        onValueChange = { id = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(10) },
                        singleLine = true,
                        textStyle = TextStyle(color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp),
                        cursorBrush = SolidColor(C.Accent),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { vm.addCompetitor(id) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(
                    Modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).background(C.Accent)
                        .clickable(enabled = !busy) { vm.addCompetitor(id) }.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = C.AccentInk, strokeWidth = 2.dp)
                    else Text("Sprawdź", color = C.AccentInk, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (!first) {
            Text("Zapisani zawodnicy", color = C.Muted, fontSize = 13.sp)
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(list, key = { it.person.wcaId }) { c ->
                    val p = c.person
                    val isSel = selected?.person?.wcaId == p.wcaId
                    val idx = list.indexOf(c) % avatarColors.size
                    val main = p.records["333"]
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(if (isSel) C.AccentBg else C.Card)
                            .then(if (isSel) Modifier.border(1.5.dp, C.Accent, RoundedCornerShape(16.dp)) else Modifier)
                            .combinedClickable(onClick = { vm.selectCompetitor(p.wcaId) }, onLongClick = { toDelete = c })
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Avatar(p.name, avatarColors[idx], if (isSel) C.Bg else C.Chip, 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text(p.name, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                p.wcaId + (main?.let { " · 3x3: ${Times.format(it.single)} / ${Times.format(it.average)}" } ?: "") +
                                    " · zawody: ${p.competitions}",
                                color = if (isSel) Color(0xFFA9C7D1) else C.Muted, fontSize = 12.sp, style = Num,
                            )
                        }
                        if (isSel) Icon(Icons.Filled.Check, "Wybrany", tint = C.Accent)
                    }
                }
            }
            Text(
                "Wyniki odświeżają się przy każdym uruchomieniu · przytrzymaj zawodnika, by go usunąć",
                color = C.Muted2, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    toDelete?.let { c ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = C.Card,
            title = { Text("Usunąć zawodnika?", color = C.Text) },
            text = { Text("${c.person.name} zniknie z listy. Zawsze możesz dodać go ponownie.", color = C.Muted) },
            confirmButton = { TextButton(onClick = { vm.removeCompetitor(c.person.wcaId); toDelete = null }) { Text("Usuń", color = C.Red) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Anuluj", color = C.Muted) } },
        )
    }
}
