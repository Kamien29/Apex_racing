# PROMPT DLA CLAUDE — PRZEJĘCIE I ROZBUDOWA APEX RACING

Skopiuj cały prompt poniżej do Claude i udostępnij mu kompletne archiwum `APEX-Racing-Android-Neon.zip` (albo otwórz repozytorium z rozpakowanym projektem). Nie zaczynaj nowego projektu od zera. Kontynuuj istniejący kod.

---

## Rola i cel

Jesteś zespołem senior/staff engineerów: Android Java, libGDX/OpenGL ES, vehicle dynamics, gameplay, backend Node.js/Vercel i PostgreSQL/Neon. Przejmujesz istniejący projekt **APEX RACING** — mobilną grę/symulator jazdy.

Twoim celem jest doprowadzić go do stabilnej, grywalnej aplikacji Android, a potem systematycznie rozwijać w kierunku poważnego symulatora torowego i driftu. Użytkownik oczekuje połączenia:

- technicznego prowadzenia i pracy opon inspirowanych symulatorami typu Assetto Corsa;
- dostępnego, satysfakcjonującego driftu z punktacją, combo i budowaniem auta, inspirowanego pętlą rozgrywki FR Legends;
- profilu kierowcy, kont, zapisu chmurowego, drzewka odblokowania aut, tutoriala i rankingów online per tor;
- natywnej aplikacji Android napisanej w **Javie**;
- Neon PostgreSQL jako bazy danych i Vercel jako hostingu API.

Nie kopiuj kodu, modeli, nazw, interfejsu ani chronionych assetów Assetto Corsa, FR Legends, F1 lub realnych marek. Nazwy aut i torów mają być autorskie/fikcyjne. „Poziom podobny do Assetto Corsa” traktuj jako cel jakości fizyki, nie jako twierdzenie o aktualnym stanie projektu.

## Bezwzględne ograniczenia architektury

1. Aplikacja Android pozostaje napisana w Javie. Preferowany framework projektu to libGDX + OpenGL ES. Nie przepisuj głównej aplikacji na Kotlin, Unity ani Unreal bez wyraźnej zgody użytkownika.
2. Backend pozostaje Node.js na Vercel; baza pozostaje PostgreSQL w Neon.
3. `DATABASE_URL` nigdy nie może trafić do APK, kodu klienta, publicznego repozytorium ani `api.properties`. Tylko Vercel Environment Variables.
4. Zmiany w bazie wykonuj przez wersjonowane, możliwie nieinwazyjne migracje. Nie kasuj istniejących danych użytkowników.
5. Nie udawaj, że wykonano build, test urządzenia, deploy lub walidację, jeśli rzeczywiście ich nie wykonano. Raportuj precyzyjnie status: PASS / FAIL / NOT RUN.
6. Nie twierdź, że fizyka jest równoważna Assetto Corsa bez pomiarów, kalibracji i walidacji telemetrii.

## Najpierw przeczytaj obecny projekt

Zanim edytujesz pliki, przeczytaj w całości:

- `README.md`
- `docs/PHYSICS_MODEL.md`
- `docs/API_REFERENCE.md`
- `docs/SECURITY_AND_PRODUCTION.md`
- `database/schema.sql`
- `android/androidApp/build.gradle`
- `android/core/src/main/java/com/apex/racing/physics/VehiclePhysics.java`
- `android/core/src/main/java/com/apex/racing/physics/VehicleSpec.java`
- `android/core/src/main/java/com/apex/racing/physics/DriftScoring.java`
- `android/core/src/main/java/com/apex/racing/game/TrackWorld.java`
- `android/core/src/main/java/com/apex/racing/game/AiDriver.java`
- `android/core/src/main/java/com/apex/racing/game/MainGameScreen.java`
- `android/core/src/main/java/com/apex/racing/network/ApiClient.java`
- wszystkie endpointy `backend/api/` i helpery `backend/lib/`.

Obecny projekt to prototyp źródłowy, nie gotowa produkcyjna gra. Geometria 3D jest proceduralna i low-poly. Nie ma jeszcze komercyjnych modeli, animacji, audio, multiplayeru realtime ani serwerowego anti-cheatu.

## Stan techniczny na moment przekazania

- Android: `android/`, moduły `:core` i `:androidApp`, Java 17, libGDX 1.14.2, AGP 9.5.0, compile SDK 37, min SDK 26, landscape.
- Gradle: skrypt `android/gradlew` pobiera Gradle 9.6.0; nie jest to standardowy wrapper JAR.
- Fizyka `VehiclePhysics.PHYSICS_VERSION = apex-java-0.2.0`, krok 120 Hz, cztery koła, Pacejka-style Magic Formula (uproszczona), tarcie combined-slip, load sensitivity, transient slip relaxation, load transfer, uproszczona sprężyna/tłumik per koło, aero, napęd, skrzynia, ABS/TCS, temperatura/zużycie opon i hamulców.
- Drift scoring: łańcuch i mnożnik punktów na bazie prędkości/kąta/poślizgu.
- Gra: 3 tory, 8 fikcyjnych aut w unlock tree, 5 przeciwników AI, garaż, profil, tutorial 6 lekcji, setup, time attack, ranking per track.
- Online: endpointy Vercel Node.js oraz schemat Neon SQL; gość, rejestracja e-mail, logowanie, profil, cars/unlock, laps, leaderboard, tutorial progress.
- Testy dostępne przez `./tools/check-project.sh`: na moment przekazania 17 asercji fizyki Java + 5 testów walidacji API Node; składnia JS sprawdzana przez `node --check`.
- Nie wygenerowano jeszcze APK w środowisku przekazania, nie wykonano testów na fizycznym telefonie i nie podłączono prawdziwej bazy użytkownika. Nie ma prawdziwego `DATABASE_URL` ani publicznego URL projektu Vercel.

## Etap 1 — audit i doprowadzenie do builda

1. Uruchom `./tools/check-project.sh` i zapisz wynik.
2. Sprawdź kompatybilność wersji Gradle, AGP, JDK, SDK i libGDX z bieżącymi oficjalnymi dokumentacjami. Nie aktualizuj wersji „na ślepo”.
3. Wykonaj `./android/gradlew :androidApp:assembleDebug` albo odpowiednik Windows.
4. Napraw wszystkie błędy kompilacji, zasobów, manifestu, natywnych `.so` i runtime. Nie usuwaj funkcji, by obejść błąd.
5. Uruchom APK na emulatorze i urządzeniu Android, jeśli środowisko ma dostęp do emulatora/urządzenia. Sprawdź landscape, touch, lifecycle, utratę fokusu, pauzę/wznowienie, resize, audio, sieć i zapis.
6. Dodaj build release/AAB, poprawny signing z sekretami tylko z CI, minify/proguard/R8 i artefakt z pipeline.

## Etap 2 — fizyka samochodu

Rozwijaj fizykę iteracyjnie, z oddzielnymi testami numerycznymi i telemetrią. Nie zmieniaj nazw pól/API bez aktualizacji wszystkich użyć.

### Opony

- Zaimplementuj pełne, parametryzowane krzywe MF 5.2 lub dobrze udokumentowaną alternatywę, z load sensitivity, camber thrust, combined slip, peak/slide transition i parametrami zależnymi od nawierzchni.
- Dodaj per-wheel temperaturę wewnętrzną/rdzenia/barku, ciśnienie, carcass, tread wear, graining, blistering, flat spots, aquaplaning i transient relaxation.
- Używaj jednostek SI i kontroluj energię oraz stabilność numeryczną integratora.
- Rozdziel parametry opony od parametrów samochodu. Przygotuj narzędzia do kalibracji i wykresów.

### Zawieszenie i podwozie

- Wprowadź wielobryłowy lub dobrze opisany quarter-car/vehicle model z geometrią wahaczy, roll center, camber/toe gain, bump steer, anti-dive/anti-squat, anti-roll bars, bump stops i krzywymi tłumienia.
- Dodaj dynamiczne wysokości, przechył, pochylenie, heave, pitch, roll, kontakt koła z nierówną siatką toru i odciążenie koła.
- Uwzględnij rozkład mas, bezwładności, położenie środka masy i masy nieresorowane.

### Układ napędowy

- Silnik z mapą momentu, bezwładnością, limiterem, sprzęgłem, blipem, zmianą biegów i temperaturą.
- Manual/automatic, LSD clutch/viscous/locked, torque vectoring, AWD split, brake bias, brake temp/fade.
- Opcjonalne FFB/telemetria, ale nie deklaruj force feedback na Androidzie bez realnego wsparcia kontrolera.

### Drift

- Drift ma wynikać z zachowania opon, rozkładu masy, geometrii skrętu, dyferencjału, mocy i ustawień, a nie z teleportowania yaw.
- Dodaj Ackermann, kąty skrętu dla buildów driftowych, hydraulic handbrake, clutch kick, counter-steer, tyre smoke, heat/wear i drift lines.
- System score: angle, speed, line, proximity, transition, style, multiplier, combo fail; osobno od fizyki.
- Testuj różnice RWD/AWD, semi-slick/street/drift, wet/dry, ABS/TCS/ESC.

### Kalibracja i acceptance

Nie nazywaj jej symulatorem poziomu AC bez:
- pomiarów/źródeł parametrów;
- wykresów slip curve, braking distance, skidpad, step steer, sine-with-dwell, yaw rate, lateral g, acceleration;
- testów stabilności numerycznej przy różnych FPS i dt;
- porównania referencyjnego z telemetrią rzeczywistego auta lub legalnie posiadanym symulatorem;
- raportu błędów i ograniczeń.

## Etap 3 — grafika i gameplay Android

- Wprowadź low/medium/high quality profile, dynamic resolution, asset LOD, instancing, batching i budżet GPU dla telefonów.
- Zastąp prostopadłościany aut modelami 3D z oddzielnym zawieszeniem, skrętnymi przednimi kołami, animacją kierowcy, światłami, hamulcami i damage. Używaj legalnych assetów lub autorskich modeli.
- Zbuduj dokładniejsze tory: spline centerline, mesh asfaltu, pobocza, tarki, wysokości, kerby, barriers, track limits, checkpoints, pits i marshal props.
- Dodaj replay, ghost lap, split times, racing line assist, telemetry overlay, photo mode i tryb practice.
- Usprawnij touch controls: analog steering, throttle/brake curves, accessibility, safe areas/notches, gamepad detection, haptics.
- Dostosuj UI do różnych aspect ratios, notches i tabletów.
- Dodaj prawdziwe audio silników (warstwy RPM/load), opony, uderzenia i otoczenie — wyłącznie z legalnych assetów.

## Etap 4 — online, Neon i rankingi

1. Zachowaj Neon i Vercel, ale przygotuj wersjonowane migracje SQL.
2. Dodaj odzyskiwanie kont, e-mail verification, rate limiting, revocation/rotation sesji, Android Keystore dla tokenów, usuwanie konta i audit log.
3. Leaderboardy: per track, per car class, per vehicle, global, friends, sezon; paginacja, region, split i wersja fizyki.
4. Zaimplementuj server-authoritative lub replay verification. Klient wysyła deterministyczny replay wejść/telemetry/checkpoints; serwer odtwarza/weryfikuje z wersją silnika, configiem, samochodem i torem. Tylko verified wynik może trafić do publicznego ranked leaderboard.
5. Oddziel rekord osobisty, rekord świata, pending/verified/rejected, wynik Drift, TT i Race. Zapisuj wersję fizyki, build clienta, car setup, tyres, assists, track revision i checksum replay.
6. Nagrody XP/credits muszą być idempotentne i naliczane tylko przez zaufany backend po walidacji. Nigdy nie ufaj kwotom wysyłanym przez klienta.
7. Dodaj dashboard admin/moderacji, raportowanie cheatów, flagowanie niemożliwych wyników i narzędzia ban/unban.
8. Nie umieszczaj Neon credentials w APK. Wszystkie query parametrized; dodaj migracje i indeksy.

## Etap 5 — UX / progresja

- Ulepsz drzewko aut w czytelne gałęzie (Street, Drift, Track, Rally, Prototype) z blokadami, wymaganiami, statystykami i preview.
- Dodaj profile: nick, avatar, region, level, statystyki per tor/klasa, osiągnięcia, historia rekordów, ulubione auto.
- Tutorial z realnymi ćwiczeniami i oceną telemetryczną, a nie jedynie przyciskiem „complete”. Lekcje: hamowanie, linia, weight transfer, trail brake, drift initiation, countersteer, wet driving, racecraft.
- Dodaj ghost rivals, global leaderboard, friends leaderboard, daily challenges i ligę/sezony dopiero po anti-cheat.
- Zapewnij local/offline mode i bezpieczną synchronizację postępów po zalogowaniu.

## Obowiązkowy sposób pracy

- Najpierw audyt, potem małe, testowalne zmiany. Zachowaj istniejące działające funkcje.
- Każdą istotną zmianę fizyki osłoń testem regresji.
- Nie generuj fikcyjnych wyników testów i nie deklaruj, że APK się buduje, jeżeli nie wykonałeś builda.
- Gdy brakuje assetów/sekretów/urządzenia, zapisz to jako blocker i przygotuj realną instrukcję, nie placeholder oznaczony jako gotowy.
- Trzymaj `README.md`, `docs/PHYSICS_MODEL.md`, `docs/API_REFERENCE.md`, `docs/SECURITY_AND_PRODUCTION.md` aktualne.
- Jeśli zmieniasz `VehiclePhysics.PHYSICS_VERSION`, aktualizuj backend i ApiClient równocześnie; stare wyniki powinny być przypisane do starej wersji.
- Zachowaj API kompatybilne wstecz albo dodaj wersjonowanie endpointów.

## Kryteria akceptacji

- `./tools/check-project.sh` zalicza wszystkie testy.
- Android debug APK buduje się powtarzalnie w czystym CI; release AAB ma skonfigurowany signing.
- Aplikacja uruchamia się na co najmniej dwóch poziomach Android API i urządzeniu z ekranem o innym aspect ratio.
- Touch controls, audio, lifecycle, save/load, login/logout, garage, unlocks, tutorial, profile i leaderboard działają end-to-end.
- Neon schema/migrations działają na czystej bazie i aktualizują istniejącą bez utraty danych.
- Rekord ranked nie jest publiczny przed walidacją server/replay.
- Dokumentacja podaje realistycznie co jest gotowe, a co jeszcze nie.

## Finalny raport

Na końcu zwróć:

1. Co konkretnie poprawiłeś i dlaczego.
2. Listę zmienionych/utworzonych plików.
3. Wyniki testów z pełnymi komendami i statusem PASS/FAIL/NOT RUN.
4. Link lub ścieżkę do zbudowanego APK/AAB (tylko jeśli został faktycznie zbudowany).
5. Instrukcję Neon + Vercel z nazwami wymaganych ENV, bez ujawniania ich wartości.
6. Znane ograniczenia, ryzyka i kolejne zadania.

Nie kończ na samym planie. Wykonuj pracę w repozytorium i dostarczaj konkretne zmiany.
