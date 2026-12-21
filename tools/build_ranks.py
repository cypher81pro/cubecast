#!/usr/bin/env python3
"""
Buduje małe tabele rankingów dla CubeCast z oficjalnego eksportu wyników WCA (format TSV, wersja 2).

Wynik: katalog wyjściowy z plikami <event>.json oraz meta.json.
Każdy plik ma postać:
  {"date": "...", "single": {"world": T, "_Europe": T, "PL": T, ...}, "average": {...}}
gdzie T = {"n": liczba_zawodników, "p": [indeksy], "v": [wyniki]} – próbki posortowanej listy wyników:
pierwsze 2000 miejsc dokładnie, potem co 10 do 20 000, dalej co 100 (zawsze z ostatnim miejscem).

Użycie: build_ranks.py <plik_zip_lub_url> <katalog_wyjściowy> [kody krajów, np. PL,DE]
"""
import csv
import io
import json
import os
import sys
import urllib.request
import zipfile

EVENTS = ["333", "222", "444", "555", "666", "777", "333bf", "333oh", "clock",
          "minx", "pyram", "skewb", "sq1", "444bf", "555bf", "fto"]

csv.field_size_limit(10 ** 9)


def norm(s):
    return s.strip().lower().replace("_", "")


def find_member(z, table):
    """Plik tabeli w archiwum, niezależnie od prefiksu i wielkości liter (np. WCA_export_ranks_single.tsv)."""
    want = norm(table) + ".tsv"
    cands = [n for n in z.namelist() if norm(os.path.basename(n)).endswith(want)]
    if not cands:
        raise SystemExit(f"Brak tabeli {table} w archiwum: {z.namelist()[:40]}")
    return min(cands, key=len)


def rows(z, table):
    with z.open(find_member(z, table)) as f:
        reader = csv.reader(io.TextIOWrapper(f, encoding="utf-8", newline=""), delimiter="\t", quoting=csv.QUOTE_NONE)
        header = [norm(h) for h in next(reader)]
        for r in reader:
            if len(r) >= len(header):
                yield dict(zip(header, r))


def pick(d, *keys):
    for k in keys:
        if k in d and d[k] != "":
            return d[k]
    return None


def sample(values):
    values.sort()
    n = len(values)
    idx = list(range(min(n, 2000)))
    idx += range(2000, min(n, 20000), 10)
    idx += range(20000, n, 100)
    if n and idx[-1] != n - 1:
        idx.append(n - 1)
    return {"n": n, "p": idx, "v": [values[i] for i in idx]}


def main():
    src, out = sys.argv[1], sys.argv[2]
    countries_wanted = set((sys.argv[3] if len(sys.argv) > 3 else "PL").upper().split(","))
    if src.startswith("http"):
        path = os.path.join(out, "..", "wca_export.zip")
        print("Pobieranie", src)
        urllib.request.urlretrieve(src, path)
        src = path
    os.makedirs(out, exist_ok=True)
    z = zipfile.ZipFile(src)

    date = ""
    try:
        meta = json.loads(z.read(find_member_json(z)).decode("utf-8"))
        date = meta.get("export_date", "")
    except Exception:
        pass

    # kraj -> (iso2, kontynent)
    country = {}
    for r in rows(z, "countries"):
        cid = pick(r, "id")
        country[cid] = (pick(r, "iso2") or "", pick(r, "continentid") or "")

    # zawodnik -> kraj (bieżący: sub_id == 1)
    person_country = {}
    for r in rows(z, "persons"):
        sub = pick(r, "subid") or "1"
        if sub != "1":
            continue
        pid = pick(r, "wcaid", "id")
        person_country[pid] = pick(r, "countryid")

    result = {e: {"single": {}, "average": {}} for e in EVENTS}
    for typ, table in (("single", "ranks_single"), ("average", "ranks_average")):
        buckets = {}
        for r in rows(z, table):
            ev = pick(r, "eventid")
            if ev not in result:
                continue
            best = int(pick(r, "best") or 0)
            if best <= 0:
                continue
            pid = pick(r, "personid")
            iso2, cont = country.get(person_country.get(pid), ("", ""))
            keys = ["world"]
            if cont:
                keys.append(cont)
            if iso2 in countries_wanted:
                keys.append(iso2)
            for k in keys:
                buckets.setdefault((ev, k), []).append(best)
        for (ev, k), vals in buckets.items():
            result[ev][typ][k] = sample(vals)

    for ev, data in result.items():
        data["date"] = date
        with open(os.path.join(out, f"{ev}.json"), "w") as f:
            json.dump(data, f, separators=(",", ":"))
    with open(os.path.join(out, "meta.json"), "w") as f:
        json.dump({"date": date, "countries": sorted(countries_wanted)}, f)
    print("Gotowe:", date, {ev: {t: list(d[t].keys()) for t in ("single", "average")} for ev, d in list(result.items())[:2]})


def find_member_json(z):
    for name in z.namelist():
        if os.path.basename(name).lower() == "metadata.json":
            return name
    raise KeyError("metadata.json")


if __name__ == "__main__":
    main()
