import pl.cubecast.core.*
import java.io.File

fun check(c: Boolean, m: String) { if (!c) throw AssertionError(m) }

fun main(args: Array<String>) {
    // Wpisywanie cyframi
    check(Times.parseDigits("965") == 965, "965")
    check(Times.parseDigits("10236") == 6236, "10236 -> ${Times.parseDigits("10236")}")
    check(Times.format(6236) == "1:02.36", "fmt")
    check(Times.parseDigits("17500") == null, "1:75.00 invalid")
    check(Times.parseDigits("5") == 5 && Times.format(5) == "0.05", "0.05")
    check(Times.parseDigits("0") == null, "zero")

    // Średnie wg WCA
    check(RoundCalc.average(listOf(987, 1035, 861, 952, 898), AvgType.AO5) == 946, "ao5")
    check(RoundCalc.average(listOf(987, DNF, 861, 952, 898), AvgType.AO5) == 946, "ao5 1 dnf")
    check(RoundCalc.average(listOf(987, DNF, DNF, 952, 898), AvgType.AO5) == DNF, "ao5 2 dnf")
    check(RoundCalc.average(listOf(10000, 11000, 12001), AvgType.MO3) == 11000, "mo3 round")

    // BPA / WPA po 4 ułożeniach (przykład z projektu)
    val four = listOf(987, 1035, 861, 952)
    val (bpa, wpa) = RoundCalc.bpaWpa(four, 5, AvgType.AO5)!!
    check(bpa == 933 && wpa == 991, "bpa $bpa wpa $wpa")
    check(RoundCalc.current(four, 5, AvgType.AO5) == 970, "current after 4 = middle two ${RoundCalc.current(four, 5, AvgType.AO5)}")
    check(RoundCalc.bpaWpa(listOf(987, 1035, 861), 5, AvgType.AO5) == null, "no bpa before 4")
    check(RoundCalc.bpaWpa(listOf(12000, 11000), 3, AvgType.MO3)!!.second == null, "mo3 only bpa")
    // Potrzeba < 9.05 na PB 9.48
    val need = RoundCalc.neededForAverage(four, 5, AvgType.AO5, 948)
    check(need == Needed.Below(904, 1), "need $need")
    check(RoundCalc.project(four, 5, AvgType.AO5, 903) < 948 && RoundCalc.project(four, 5, AvgType.AO5, 904) >= 948, "boundary")
    check(RoundCalc.neededForAverage(listOf(800, 810, 820, 830), 5, AvgType.AO5, 948) == Needed.Guaranteed, "guaranteed")
    check(RoundCalc.neededForAverage(listOf(DNF, DNF), 5, AvgType.AO5, 948) == Needed.Impossible, "impossible")
    // Mo3 po 1
    val n3 = RoundCalc.neededForAverage(listOf(12000), 3, AvgType.MO3, 11000)
    check(n3 is Needed.Below && n3.remaining == 2 && n3.below == 10500, "mo3 need $n3")

    // Kary: +2 dwa razy
    check(Attempt(raw = 835, plus2 = 1).value == 1035 && Attempt(raw = 835, plus2 = 2).value == 1235, "plus2")
    check(Attempt(dnf = true).value == DNF, "dnf")

    // Analiza na syntetycznej historii: 5. ułożenie zawsze najwolniejsze
    val rnd = java.util.Random(3)
    val sb = StringBuilder("[")
    for (i in 0 until 60) {
        val a = IntArray(5) { 900 + rnd.nextInt(120) }
        a[4] += 150
        if (i > 0) sb.append(',')
        sb.append("{\"id\":${1000 + i},\"competition_id\":\"C$i\",\"event_id\":\"333\",\"round_type_id\":\"1\",\"format_id\":\"a\",\"attempts\":[${a.joinToString(",")}],\"best\":${a.min()},\"average\":${RoundCalc.average(a.toList(), AvgType.AO5)}}")
    }
    sb.append("]")
    val results = Wca.parseResults(sb.toString())
    check(results.size == 60 && results[0].attempts.size == 5, "parse results")
    val h = History(Events.get("333"), results)
    check(h.hasData, "hasData")
    check(h.worstShare[4] > 0.8, "worst share ${h.worstShare.toList()}")
    check(h.positionFactor[4] > 1.08, "pos factor ${h.positionFactor.toList()}")
    val (rk, tot) = h.positionRank(0, 850)
    check(rk == 1 && tot == 61, "position rank $rk/$tot")
    check(h.recentAverages().size == 5, "recent avgs")
    val t0 = System.currentTimeMillis()
    val ch = h.simulate(listOf(950, 960, 940, 955), targetAvg = 960, pbSingle = 900)!!
    println("Symulacja: PB średniej ${(ch.pbAverage!! * 100).toInt()}%, PB single ${(ch.pbSingle!! * 100).toInt()}%, oczekiwana ${Times.format(ch.expectedAverage)}, nota: ${ch.note} (${System.currentTimeMillis() - t0} ms)")
    check(ch.note?.contains("5. ułożenie") == true, "note")
    check(ch.pbAverage!! in 0.2..1.0, "chance plausible")

    // Osoba
    val person = Wca.parsePerson("""{"person":{"name":"Test","wca_id":"2024TEST01","country_iso2":"PL","country":{"id":"Poland","name":"Poland","continent_id":"_Europe","iso2":"PL"}},"competition_count":9,
      "personal_records":{"333":{"single":{"best":744,"world_rank":5668,"continent_rank":1549,"country_rank":205},"average":{"best":929,"world_rank":5750,"continent_rank":1482,"country_rank":197}}}}""")
    check(person.records["333"]!!.average == 929 && person.records["333"]!!.averageRanks!!.country == 197 && person.continentId == "_Europe", "person")

    // Rankingi z pliku wygenerowanego przez tools/build_ranks.py
    if (args.isNotEmpty()) {
        val (date, tables) = RankTable.parseFile(File(args[0]).readText())
        val pl = tables["single"]!!["PL"]!!
        val world = tables["single"]!!["world"]!!
        val exactVals = args.getOrNull(1)?.let { File(it).readLines().map { l -> l.toInt() }.sorted() }
        var maxErr = 0
        if (exactVals != null) {
            for (v in listOf(400, 450, 1000, 2500, 3000, 4500, 5999, 6001)) {
                val truth = exactVals.count { it < v } + 1
                val est = world.rankOf(v)
                maxErr = maxOf(maxErr, kotlin.math.abs(est.rank - truth))
                if (est.exact) check(est.rank == truth, "exact rank $v: ${est.rank} vs $truth")
            }
            println("Ranking świat: maks. błąd szacunku $maxErr miejsc (n=${world.total})")
            check(maxErr <= 10, "rank error")
        }
        println("Plik rankingów z $date: PL n=${pl.total}, miejsce dla 5.00: ${pl.rankOf(500)}")
    }
    println("WSZYSTKIE TESTY OK")
}
