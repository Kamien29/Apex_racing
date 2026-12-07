# APEX RACING — Android Java + Neon + Vercel

> Projekt źródłowy gry wyścigowej na Androida. Aplikacja jest napisana w Javie i renderuje scenę 3D przez libGDX/OpenGL ES. Backend online działa jako funkcje Node.js na Vercel, a dane przechowuje PostgreSQL w Neon.

## Co znajduje się w projekcie

- `android/` — natywna aplikacja Android (Java), silnik libGDX, ekrany gry, garaż, profil, tutorial, tor 3D i model pojazdu.
- `backend/` — API HTTP dla logowania, profilu, odblokowywania aut, rankingów okrążeń i postępu tutoriala.
- `database/schema.sql` — idempotentny schemat PostgreSQL oraz dane startowe samochodów i torów.
- `docs/` — opis fizyki, API oraz bezpieczeństwa i ograniczeń produkcyjnych.
- `CLAUDE_HANDOFF_PROMPT.md` — gotowy prompt do przekazania projektu Claude.
- `tools/check-project.sh` — testy czystej fizyki Java oraz testy walidacji/syntax backendu.
- `.github/workflows/ci.yml` — przykładowy pipeline GitHub Actions, który sprawdza kod i buduje debug APK.

## Funkcje gry

### Android / gameplay

- Natywna aplikacja Java, orientacja pozioma, minimalny Android API 26.
- Renderowanie 3D i UI przez libGDX.
- Trzy proceduralne tory: Harbor GP, Mountain Ring i Drift Dock.
- Osiem fikcyjnych samochodów w drzewku odblokowań.
- Napędy RWD/AWD, skrzynia automatyczna lub ręczna, ERS, ABS, TCS i kontrola stabilności.
- Model czterech kół, slip ratio, slip angle, relaksacja opony, obciążenie kół, load sensitivity, combined-slip friction ellipse, transfer masy, aero, temperatury, zużycie opon i fade hamulców.
- Warstwa drift scoring z łańcuchem punktów i mnożnikiem. Drift używa tego samego modelu opon, a nie osobnego „arcade movement”.
- Profil kierowcy, zapis lokalny, konto gościa lub konto e-mail, garaż, tutorial z sześcioma lekcjami i ranking online według toru.
- Sterowanie ekranowe oraz klawiatura (przydatna przy emulatorze / urządzeniach z klawiaturą). Aplikacja uruchamia się w landscape.

### Online

- Neon PostgreSQL: gracze, sesje, auta graczy, katalog aut i torów, czasy okrążeń, rekordy osobiste i postęp tutoriala.
- Vercel Node.js Functions: `/api/auth/*`, `/api/profile`, `/api/cars`, `/api/laps`, `/api/leaderboard`, `/api/tutorial/progress`.
- `DATABASE_URL` jest używany tylko przez backend. Nie umieszczaj go w APK, `api.properties`, GitHub ani w kliencie Android.

## Ważne ograniczenia — przeczytaj przed publikacją

To jest **działający projekt źródłowy / zaawansowany prototyp gry**, nie gotowy odpowiednik Assetto Corsa. W projekcie jest uproszczony, nastawiony na grę model dynamiki, a nie walidowany symulator inżynierski. Krzywe opon są w stylu Magic Formula/Pacejka, ale ich parametry są przykładowe, a model nie używa danych z hamowni opon. Zawieszenie jest uproszczonym modelem narożników, grafika samochodów i torów jest proceduralna i low-poly. Nie ma jeszcze licencjonowanych modeli 3D, dźwięku silników, pełnego systemu replay ani multiplayeru live.

Ranking online przyjmuje wynik zgłoszony przez klienta i wykonuje podstawowe kontrole (format, zakres czasu, własność samochodu, wersja fizyki i cooldown). **Nie ma serwerowej symulacji ani weryfikacji telemetrycznej/replay**, więc ranking nie jest odporny na cheaty. Zanim uruchomisz nagrody, turnieje lub płatną ekonomię, dodaj podpisane replaye i niezależną walidację po stronie serwera.

Token sesji jest obecnie przechowywany w libGDX `Preferences`. To wygodne dla prototypu, ale nie jest zaszyfrowanym magazynem Android Keystore. Przed produkcyjnym wydaniem w Google Play przenieś token do Android Keystore / bezpiecznego magazynu i dodaj m.in. limity prób logowania, odzyskiwanie hasła, weryfikację e-mail oraz mechanizmy ochrony przed nadużyciami.

W tym środowisku nie ma Android SDK ani Gradle i nie można pobrać zależności z internetu. **Nie wygenerowano APK i nie przeprowadzono testu na fizycznym telefonie.** Zaliczone są testy czystej logiki fizyki Java i walidacji API. Pełny build należy uruchomić w Android Studio lub CI po pobraniu wymaganych zależności.

---

# 1. Wymagania

- Android Studio (aktualna wersja z obsługą Android API 37).
- JDK 17 lub nowsze; konfiguracja projektu jest ustawiona na Java 17.
- Android SDK Platform 37 oraz aktualne Android Build Tools.
- Połączenie internetowe przy pierwszym buildzie, aby pobrać Gradle i artefakty Maven.
- Konto Neon oraz konto Vercel.
- Node.js 22+ dla backendu lokalnie; projekt Vercel może używać Node.js 24.

Projekt bazuje na libGDX 1.14.2 i Android Gradle Plugin 9.5.0. AGP 9.5.0 wymaga Gradle 9.6.0 i JDK 17. Skrypt `android/gradlew` jest lekkim bootstrapperem: pobiera oficjalną dystrybucję Gradle 9.6.0, a następnie uruchamia build. To nie jest standardowy wrapper JAR generowany przez `gradle wrapper`.

# 2. Uruchomienie aplikacji Android

1. Otwórz katalog `android/` w Android Studio.
2. W Android Studio zaakceptuj instalację brakujących platform/build-tools i synchronizację Gradle.
3. W `android/androidApp/src/main/assets/api.properties` ustaw adres backendu (krok 4 poniżej). Gra działa także z pustym/nieustawionym backendem w trybie lokalnym.
4. Wybierz konfigurację `androidApp` i uruchom na urządzeniu lub emulatorze.

Build z terminala:

```bash
cd android
./gradlew :androidApp:assembleDebug
```

Windows:

```bat
cd android
gradlew.bat :androidApp:assembleDebug
```

Oczekiwany plik APK:

```text
android/androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

Build release:

```bash
./gradlew :androidApp:assembleRelease
```

Do realnego wydania release skonfiguruj własny signing config / keystore. Nie commituj keystore ani haseł do repozytorium. AndroidManifest wymaga internetu przez HTTPS; ruch cleartext HTTP jest wyłączony.

# 3. Neon — utworzenie bazy

1. W Neon utwórz projekt PostgreSQL.
2. Otwórz **SQL Editor**.
3. Wykonaj cały plik `database/schema.sql`.
4. W panelu Neon skopiuj **pooled connection string** (host zwykle zawiera `-pooler`).

Schemat tworzy tabele `players`, `player_sessions`, `car_catalog`, `player_cars`, `track_catalog`, `lap_records`, `personal_bests` i `tutorial_progress`. Skrypt można wykonać ponownie: tworzenie tabel i seed danych korzysta z `IF NOT EXISTS` / `ON CONFLICT`.

Możesz też wykonać schemat z terminala, jeżeli masz `psql`:

```bash
cd backend
export DATABASE_URL='postgresql://...-pooler...'
npm run db:apply
```

Nie wpisuj prawdziwego `DATABASE_URL` do pliku wersjonowanego w Git.

# 4. Backend na Vercel

Najprostszy wariant: osobny projekt Vercel dla folderu `backend/`.

1. Wypchnij całe repozytorium do prywatnego lub publicznego GitHub.
2. W Vercel wybierz **Add New → Project** i zaimportuj repozytorium.
3. W ustawieniach projektu ustaw **Root Directory** na `backend`.
4. Framework Preset: `Other`. Nie ustawiaj osobnego build command ani output directory; to funkcje Node.js.
5. W **Settings → Environment Variables** dodaj:
   - `DATABASE_URL` — pooled Neon connection string;
   - `SESSION_DAYS` — np. `30`.
6. Wybierz środowiska Preview/Production odpowiednio do potrzeb, zapisz i wykonaj Deploy.
7. Sprawdź endpoint `https://TWOJ-PROJEKT.vercel.app/api/health`. Odpowiedź `{"ok":true,"database":"connected",...}` oznacza połączenie z Neon.

Alternatywnie z terminala:

```bash
cd backend
npm install
npx vercel link
npx vercel env add DATABASE_URL production
npx vercel env add SESSION_DAYS production
npx vercel --prod
```

Wartość `DATABASE_URL` wklej tylko do promptu terminala Vercel lub panelu Environment Variables. Nie dodawaj jej do aplikacji.

# 5. Połączenie aplikacji z API

Po pierwszym wdrożeniu backendu edytuj plik:

`android/androidApp/src/main/assets/api.properties`

Przykład:

```properties
api_base_url=https://apex-racing-api.vercel.app/api
```

Bez końcowego ukośnika. Następnie zbuduj APK ponownie i zainstaluj je na urządzeniu. `api_base_url` jest publicznym adresem API, nie sekretem. Baza i jej hasło pozostają na Vercel.

# 6. API — skrót

| Metoda | Endpoint | Opis |
|---|---|---|
| GET | `/api/health` | Stan połączenia z Neon |
| POST | `/api/auth/guest` | Utworzenie profilu gościa |
| POST | `/api/auth/register` | Rejestracja e-mail + hasło |
| POST | `/api/auth/login` | Logowanie |
| GET/PATCH | `/api/profile` | Profil / zmiana nicku |
| GET | `/api/cars` | Drzewko i stan odblokowań |
| POST | `/api/cars/unlock` | Transakcyjne odblokowanie auta |
| GET | `/api/leaderboard?trackId=harbor-gp&limit=20` | Globalne czasy na torze |
| POST | `/api/laps` | Zgłoszenie czasu okrążenia |
| GET/POST | `/api/tutorial/progress` | Pobranie / zapis postępu tutoriala |

Endpointy prywatne używają `Authorization: Bearer <session-token>`.

# 7. Kontrole projektu

Z katalogu głównego repozytorium:

```bash
./tools/check-project.sh
```

Sprawdza:

- czystą fizykę Java bez zależności libGDX (17 asercji testowych);
- składnię wszystkich funkcji API, bibliotek backendu i testów Node;
- walidację nicków, e-maili, JSON oraz odpowiedzi HTTP (5 testów Node).

Build całej aplikacji Android należy wykonać osobno poleceniem Gradle z sekcji 2. Pipeline `.github/workflows/ci.yml` jest przykładową automatyzacją builda debug APK na GitHub Actions.

# 8. Najważniejsze pliki kodu

- `android/core/src/main/java/com/apex/racing/physics/VehiclePhysics.java` — fizyka pojazdu.
- `android/core/src/main/java/com/apex/racing/physics/DriftScoring.java` — punktacja driftu.
- `android/core/src/main/java/com/apex/racing/career/CarCatalog.java` — drzewko pojazdów.
- `android/core/src/main/java/com/apex/racing/tracks/TrackCatalog.java` — tory.
- `android/core/src/main/java/com/apex/racing/game/TrackWorld.java` — render 3D i auta.
- `android/core/src/main/java/com/apex/racing/game/AiDriver.java` — jazda AI.
- `android/core/src/main/java/com/apex/racing/game/MainGameScreen.java` — UI, garaż, profil, leaderboard, tutorial i sesja jazdy.
- `android/core/src/main/java/com/apex/racing/network/ApiClient.java` — komunikacja HTTPS z API.
- `backend/api/` — funkcje Vercel.
- `database/schema.sql` — Neon PostgreSQL.

## Licencje i zawartość

Kod gry w tym projekcie jest autorskim szkieletem APEX Racing. Nazwy aut, torów i parametrów są fikcyjne. Geometria 3D jest proceduralna i nie zawiera modeli/licencjonowanej zawartości marek samochodowych, F1, Assetto Corsa ani FR Legends. libGDX jest zewnętrzną biblioteką open-source; zachowaj jej licencję i warunki dystrybucji zależności.
"# Apex_racing" 
