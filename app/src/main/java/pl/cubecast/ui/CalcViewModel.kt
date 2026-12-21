package pl.cubecast.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pl.cubecast.core.Attempt
import pl.cubecast.core.Chance
import pl.cubecast.core.EventDef
import pl.cubecast.core.Events
import pl.cubecast.core.History
import pl.cubecast.core.Needed
import pl.cubecast.core.Person
import pl.cubecast.core.RankTable
import pl.cubecast.core.RoundCalc
import pl.cubecast.core.RoundResult
import pl.cubecast.core.Times
import pl.cubecast.core.Wca
import pl.cubecast.data.NotFoundException
import pl.cubecast.data.Repo

/** Zawodnik z jego wynikami. */
data class Competitor(val person: Person, val results: List<RoundResult>)

/** Wszystko, co liczymy z wpisanych ułożeń. */
data class RoundView(
    val entered: List<Int>,
    val complete: Boolean,
    val current: Int?,
    val bpa: Int?,
    val wpa: Int?,
    /** Cel dla średniej (rekord WCA albo własny). */
    val target: Int?,
    val targetIsCustom: Boolean,
    val needed: Needed?,
    val pbSingle: Int?,
    val pbAverage: Int?,
    val finalAverage: Int?,
    val finalSingle: Int?,
)

enum class Screen { CALC, COMPETITORS, SUMMARY }

@OptIn(ExperimentalCoroutinesApi::class)
class CalcViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repo(app)

    val screen = MutableStateFlow(Screen.CALC)
    val message = MutableStateFlow<String?>(null)
    val busy = MutableStateFlow(false)

    private val _competitors = MutableStateFlow<List<Competitor>>(emptyList())
    val competitors: StateFlow<List<Competitor>> = _competitors

    private val _selectedId = MutableStateFlow(repo.selectedId)
    val selectedId: StateFlow<String?> = _selectedId

    private val _event = MutableStateFlow(Events.get(repo.selectedEvent))
    val event: StateFlow<EventDef> = _event

    private val _attempts = MutableStateFlow<List<Attempt>>(emptyList())
    val attempts: StateFlow<List<Attempt>> = _attempts

    private val _cursor = MutableStateFlow(0)
    val cursor: StateFlow<Int> = _cursor
    private val _buffer = MutableStateFlow("")
    val buffer: StateFlow<String> = _buffer

    /** Po wpisaniu kompletu: true, gdy użytkownik poprawia któreś pole (wtedy wraca klawiatura). */
    private val _editing = MutableStateFlow(false)
    val editing: StateFlow<Boolean> = _editing

    private val _useCustom = MutableStateFlow(false)
    val useCustom: StateFlow<Boolean> = _useCustom
    private val _custom = MutableStateFlow<Int?>(null)
    val customTarget: StateFlow<Int?> = _custom

    private val _ranks = MutableStateFlow<Pair<String, Map<String, Map<String, RankTable>>>?>(null)
    val ranks: StateFlow<Pair<String, Map<String, Map<String, RankTable>>>?> = _ranks

    val selected: StateFlow<Competitor?> = combine(_competitors, _selectedId) { list, id ->
        list.firstOrNull { it.person.wcaId == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val history: StateFlow<History?> = combine(selected, _event) { c, ev -> c to ev }
        .mapLatest { (c, ev) -> c?.let { withContext(Dispatchers.Default) { History(ev, it.results) } } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val round: StateFlow<RoundView?> = combine(selected, _event, _attempts, _useCustom, _custom) { c, ev, att, useC, cust ->
        val pr = c?.person?.records?.get(ev.id)
        val entered = att.mapNotNull { it.value }
        val n = ev.attempts
        val pbAvg = pr?.average?.takeIf { it > 0 }
        val pbSingle = pr?.single?.takeIf { it > 0 }
        val target = if (useC && cust != null) cust else pbAvg
        val bw = RoundCalc.bpaWpa(entered, n, ev.avgType)
        val complete = entered.size == n
        RoundView(
            entered = entered,
            complete = complete,
            current = RoundCalc.current(entered, n, ev.avgType),
            bpa = bw?.first,
            wpa = bw?.second,
            target = target,
            targetIsCustom = useC && cust != null,
            needed = target?.let { RoundCalc.neededForAverage(entered, n, ev.avgType, it) },
            pbSingle = pbSingle,
            pbAverage = pbAvg,
            finalAverage = if (complete) RoundCalc.average(entered, ev.avgType) else null,
            finalSingle = entered.minOrNull(),
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Szansa na rekord – symulacja w tle po każdej zmianie. */
    val chance: StateFlow<Chance?> = combine(history, round) { h, r -> h to r }
        .mapLatest { (h, r) ->
            if (h == null || r == null || r.complete) null
            else withContext(Dispatchers.Default) { h.simulate(r.entered, r.target, r.pbSingle) }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            val ids = repo.competitorIds
            val list = ids.mapNotNull { id -> repo.cached(id)?.let { Competitor(it.first, it.second) } }
            _competitors.value = list
            if (list.isEmpty()) {
                screen.value = Screen.COMPETITORS
            } else {
                if (_selectedId.value !in list.map { it.person.wcaId }) _selectedId.value = list.first().person.wcaId
                loadRoundState()
                refreshSelected(silent = true)
            }
            loadRanks(refresh = false)
        }
    }

    // --------------------------------------------------------- zawodnicy

    fun addCompetitor(id: String) {
        val wcaId = id.trim().uppercase()
        if (!Wca.isValidId(wcaId)) {
            message.value = "To nie wygląda na WCA ID (wzór: 2024ABCD01)"
            return
        }
        viewModelScope.launch {
            busy.value = true
            try {
                val (p, r) = repo.download(wcaId)
                _competitors.update { list -> list.filter { it.person.wcaId != wcaId } + Competitor(p, r) }
                selectCompetitor(wcaId)
                message.value = "Dodano: ${p.name}"
            } catch (e: NotFoundException) {
                message.value = e.message
            } catch (e: Exception) {
                message.value = "Brak połączenia z WCA. Sprawdź internet i spróbuj ponownie."
            } finally {
                busy.value = false
            }
        }
    }

    fun selectCompetitor(id: String) {
        _selectedId.value = id
        repo.selectedId = id
        loadRoundState()
        screen.value = Screen.CALC
        refreshSelected(silent = true)
    }

    fun removeCompetitor(id: String) {
        repo.remove(id)
        _competitors.update { list -> list.filter { it.person.wcaId != id } }
        if (_selectedId.value == id) {
            _selectedId.value = repo.selectedId
            loadRoundState()
        }
        if (_competitors.value.isEmpty()) screen.value = Screen.COMPETITORS
    }

    /** Odświeża wyniki zawodnika z WCA (przy starcie i po wyborze). Bez internetu zostają zapisane. */
    fun refreshSelected(silent: Boolean) {
        val id = selected.value?.person?.wcaId ?: _selectedId.value ?: return
        viewModelScope.launch {
            try {
                val (p, r) = repo.download(id)
                _competitors.update { list -> list.map { if (it.person.wcaId == id) Competitor(p, r) else it } }
                if (!silent) message.value = "Wyniki zaktualizowane"
            } catch (e: Exception) {
                if (!silent) message.value = "Nie udało się odświeżyć – używam zapisanych wyników"
            }
        }
    }

    fun lastRefresh(id: String) = repo.lastRefresh(id)

    // ------------------------------------------------------- konkurencja

    fun selectEvent(id: String) {
        _event.value = Events.get(id)
        repo.selectedEvent = id
        loadRoundState()
        loadRanks(refresh = false)
    }

    private fun loadRoundState() {
        val id = _selectedId.value ?: return
        val ev = _event.value
        val att = repo.loadRound(id, ev.id, ev.attempts)
        _attempts.value = att
        _cursor.value = att.indexOfFirst { it.isEmpty }.let { if (it < 0) 0 else it }
        _buffer.value = ""
        _editing.value = false
        _useCustom.value = repo.useCustomTarget(id, ev.id)
        _custom.value = repo.customTarget(id, ev.id)
    }

    private fun loadRanks(refresh: Boolean) {
        val ev = _event.value.id
        viewModelScope.launch {
            _ranks.value = null
            _ranks.value = repo.ranks(ev, refresh)
        }
    }

    val ranksConfigured: Boolean get() = repo.ranksAvailable

    // ------------------------------------------------------------- cele

    fun setUseCustom(v: Boolean) {
        val id = _selectedId.value ?: return
        _useCustom.value = v
        repo.setUseCustomTarget(id, _event.value.id, v)
    }

    fun setCustomTarget(cs: Int?) {
        val id = _selectedId.value ?: return
        _custom.value = cs
        repo.setCustomTarget(id, _event.value.id, cs)
        setUseCustom(cs != null)
    }

    // ----------------------------------------------------------- wpisywanie

    private fun setAttempts(list: List<Attempt>) {
        _attempts.value = list
        _selectedId.value?.let { repo.saveRound(it, _event.value.id, list) }
    }

    private fun edit(i: Int, f: (Attempt) -> Attempt) {
        val list = _attempts.value.toMutableList()
        if (i !in list.indices) return
        list[i] = f(list[i])
        setAttempts(list)
    }

    /**
     * Wpisywane cyfry trzymamy osobno (bufor). Do obliczeń trafiają dopiero po zatwierdzeniu
     * (OK, przejście do innego pola, +2 lub DNF) – nic się nie przelicza w trakcie pisania.
     */
    private fun commitBuffer() {
        val v = Times.parseDigits(_buffer.value)
        if (v != null) edit(_cursor.value) { it.copy(raw = v, dnf = false) }
        _buffer.value = ""
    }

    fun tapRow(i: Int) {
        if (i != _cursor.value) commitBuffer()
        _cursor.value = i
        _buffer.value = ""
        if (_attempts.value.none { it.isEmpty }) _editing.value = true
    }

    fun digit(d: Char) {
        _buffer.value = (_buffer.value + d).trimStart('0').take(7)
    }

    /** Kasuje ostatnią cyfrę; gdy nic nie jest wpisywane – kasuje wynik w zaznaczonym polu. */
    fun backspace() {
        val b = _buffer.value
        if (b.isNotEmpty()) _buffer.value = b.dropLast(1)
        else edit(_cursor.value) { Attempt() }
    }

    fun clearRow(i: Int) {
        if (i == _cursor.value) _buffer.value = ""
        edit(i) { Attempt() }
        _cursor.value = i
    }

    /** Zatwierdza wpis i przechodzi do następnego pustego pola. */
    fun ok() {
        commitBuffer()
        val att = _attempts.value
        val next = (1..att.size).map { (_cursor.value + it) % att.size }.firstOrNull { att[it].isEmpty }
        if (next != null) _cursor.value = next
        _editing.value = false
    }

    fun addPlus2(i: Int) {
        if (i == _cursor.value) commitBuffer()
        edit(i) { if (it.plus2 >= 8) it else it.copy(plus2 = it.plus2 + 1, dnf = false) }
    }

    fun resetPlus2(i: Int) = edit(i) { it.copy(plus2 = 0) }

    fun toggleDnf(i: Int) {
        if (i == _cursor.value) commitBuffer()
        edit(i) { it.copy(dnf = !it.dnf) }
    }

    fun clearRound() {
        val n = _event.value.attempts
        setAttempts(List(n) { Attempt() })
        _cursor.value = 0
        _buffer.value = ""
        _editing.value = false
        screen.value = Screen.CALC
    }

    fun clearMessage() { message.value = null }
}
