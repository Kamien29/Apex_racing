# APEX Racing API — referencja

Base URL aplikacji ma postać `https://<vercel-project>.vercel.app/api`.
Wszystkie requesty i odpowiedzi używają JSON. Endpointy chronione przyjmują `Authorization: Bearer <token>`.

## GET /health

Publiczny health check. Testuje zapytanie do Neon.

## POST /auth/guest

```json
{ "username": "ApexDriver" }
```

Tworzy profil gościa, przypisuje auto startowe `club-rwd` i zwraca `token`.

## POST /auth/register

```json
{ "email": "driver@example.com", "username": "ApexDriver", "password": "co najmniej 10 znaków" }
```

Hasło jest haszowane przez Node `scrypt`; API zwraca token sesji, nie zwraca hash hasła.

## POST /auth/login

```json
{ "email": "driver@example.com", "password": "..." }
```

## GET /profile, PATCH /profile

GET zwraca profil, statystyki, liczbę odblokowanych aut i czasy osobiste. PATCH przyjmuje `{ "username": "NewTag" }`.

## GET /cars

Zwraca katalog i pola `unlocked`, `canUnlock`, `priceCredits`, `requiredXp`, `requiresCarId`.

## POST /cars/unlock

```json
{ "carId": "drift-rwd" }
```

Wykonuje sprawdzenie XP, waluty, zależności i transakcyjne odjęcie kredytów/odblokowanie auta.

## GET /leaderboard?trackId=harbor-gp&limit=20

Zwraca najlepszy czas każdego kierowcy na danym torze. Limit jest ograniczony do 1–50 rekordów.

## POST /laps

```json
{
  "trackId": "harbor-gp",
  "carId": "club-rwd",
  "lapTimeMs": 58234,
  "driftScore": 1200,
  "physicsVersion": "apex-java-0.2.0"
}
```

Wymaga sesji. API sprawdza format, minimalny i maksymalny czas, wersję fizyki, istnienie toru, własność samochodu, próg wiarygodności i cooldown. Zapisuje rekord i aktualizuje osobisty best per tor/auto. **Nie sprawdza replayu ani telemetryki po stronie serwera.** Pole `is_valid` w MVP oznacza przejście podstawowych sanity checks, nie dowód uczciwego przejazdu.

## GET/POST /tutorial/progress

GET pobiera postęp dla zalogowanego gracza. POST przyjmuje `{ "lessonId": "lesson-1", "stars": 3 }`; zapis zachowuje maksymalną liczbę gwiazdek danego ćwiczenia.

## Błędy

Odpowiedź błędu ma format `{ "error": "..." }`. Typowe kody: 400 (walidacja), 401 (brak sesji), 403 (brak auta), 404 (brak rekordu), 409 (konflikt/wersja), 422 (czas poza progiem), 429 (cooldown), 500 (błąd serwera).
