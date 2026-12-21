# CubeCast

Kalkulator kibica na zawody WCA: wpisujesz czasy ułożeń (samymi cyframi: 965 = 9.65, 10236 = 1:02.36),
a aplikacja od razu pokazuje średnią, BPA, WPA, czas potrzebny na rekord oraz szansę na rekord
liczoną z wszystkich oficjalnych ułożeń zawodnika (z uwzględnieniem numeru ułożenia w rundzie,
dobrego/słabego początku i presji, gdy rekord jest „na styk”). Po rundzie: miejsce w rankingu
kraju, kontynentu i świata.

## Jak zbudować i zainstalować
1. Utwórz na GitHubie **publiczne** repozytorium (np. `cubecast`) – publiczne, bo aplikacja pobiera z niego tabele rankingów.
2. Add file → Upload files: wgraj całą zawartość folderu `cubecast` (bez ukrytego folderu `.github`) → Commit changes.
3. Add file → Create new file: `.github/workflows/build.yml` – wklej zawartość pliku z projektu → Commit.
4. Tak samo `.github/workflows/ranks.yml`.
5. Actions → „Rankingi WCA” → Run workflow (pierwsze przeliczenie; potem samo, codziennie rano).
6. Actions → „Zbuduj APK” → gdy zielone: Releases → pobierz `CubeCast-N.apk` na telefon i zainstaluj.

Ikony konkurencji: projekt cubing/icons (licencja MIT, plik `tools/cubing-icons-LICENSE.txt`).
Dane: publiczne API WCA i eksport wyników WCA.
