# Bezpieczeństwo i lista przed produkcją

## Co już jest

- `DATABASE_URL` nie jest odczytywany z aplikacji Android; jest pobierany z env Vercel.
- Backend łączy się z Neon przez `@neondatabase/serverless`.
- Hasła kont są haszowane `scrypt` z losową solą.
- Token sesji jest losowy, a w bazie przechowywany jest jego SHA-256 hash.
- Backend wykonuje walidację podstawowych danych i stosuje parametryzowane zapytania neon tagged template.
- Android wymusza HTTPS przez `usesCleartextTraffic=false`.

## Ograniczenia prototypu

- Token w kliencie znajduje się w libGDX Preferences; przenieś go do Android Keystore / szyfrowanego storage.
- Brak limitów prób logowania, resetu hasła, potwierdzania e-maila, CAPTCHA i ochrony kont przed credential stuffing.
- Brak pełnego systemu rotacji/odwoływania sesji, panelu moderacji i narzędzi obsługi zgłoszeń.
- Wyniki okrążeń są zgłaszane przez klienta. Minimum time, ownership, physics version i cooldown ograniczają przypadkowe błędy, ale nie są anti-cheatem.
- Nagrody XP/kredytów wynikają z zaakceptowanego zgłoszenia i muszą być traktowane jako prototypowa ekonomia, a nie odporna na manipulację.
- Brak serwerowo autorytatywnego symulatora/replay verifiera, signed telemetry, wykrywania speed hacków i walidacji punktów kontrolnych.
- Brak ochrony DDoS / WAF poza możliwościami hostingu.

## Przed realnym rankingiem i nagrodami

1. Przenieś albo odtwórz fizykę w zaufanym workerze serwerowym, lub wysyłaj podpisany, kompaktowy replay wejść z deterministyczną wersją fizyki.
2. Weryfikuj sekwencje checkpointów, odcinki czasu, maksymalną prędkość, przyspieszenie, teleportacje, limity toru, pit stop, użyte auto i wersję setupu.
3. Oddziel `pending`, `verified`, `rejected` i `banned` wyniki; nie rób `is_valid=true` tylko na podstawie payloadu klienta.
4. Ogranicz liczbę prób auth i submissions przez rate limit (np. Upstash/Redis lub tabela z oknami czasowymi), dodaj blokady kont i telemetry log.
5. Nie przyznawaj waluty za czas bez zaufanej walidacji. Zapewnij idempotentne eventy ekonomii.
6. Użyj Android Keystore, secure session storage i rotacji tokenów.
7. Dodaj politykę prywatności, warunki korzystania, usuwanie konta i retencję danych.
8. Ustal monitoring, alerty, backup Neon, migracje wersjonowane oraz procedurę rollback.
9. Podpisuj release APK/AAB własnym keystore i przechowuj sekrety tylko w secret managerze CI.

**Nie commituj:** `.env`, `DATABASE_URL`, tokenów, kluczy podpisujących APK, haseł keystore ani sekretów Vercel.
