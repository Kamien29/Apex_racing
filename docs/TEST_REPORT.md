# Raport testów — 2026-12-07

## PASS

| Zakres | Polecenie | Wynik |
|---|---|---|
| Java vehicle physics | `./tools/run-physics-tests.sh` | PASS — 17 asercji |
| Backend API syntax | `find backend/api backend/lib backend/test -name '*.js' ... node --check` | PASS — wszystkie pliki JS |
| Backend validation | `cd backend && npm test` | PASS — 5 testów |
| Zbiorczy check | `./tools/check-project.sh` | PASS — `PROJECT_CHECKS_OK` |

## NOT RUN

| Zakres | Powód |
|---|---|
| Android Gradle build / APK | W środowisku roboczym nie ma Android SDK ani Gradle; próba pobrania Gradle z `services.gradle.org` zakończyła się błędem DNS (`Could not resolve host`). |
| Android emulator / fizyczny telefon | Brak urządzenia i Android SDK w środowisku. |
| Vercel deployment / Neon integration | Użytkownik nie podał URL projektu, `DATABASE_URL` ani dostępu do swojego konta; nie wykonano deploymentu. |
| SQL execution on Neon | Schemat jest dołączony, ale nie został wykonany na docelowej bazie. |
| WebGL / GPU performance | Nie wykonano testów na realnych GPU/telefonach. |

## Znaczenie wyniku

PASS w testach fizyki oznacza, że wymienione asercje numeryczne przechodzą dla podstawowych scenariuszy modelu. Nie oznacza walidacji modelu względem telemetryki prawdziwego samochodu. PASS testów Node oznacza walidację helperów i składni funkcji, nie integracyjny test połączenia z Neon. APK nie jest załączony, ponieważ nie został zbudowany.
