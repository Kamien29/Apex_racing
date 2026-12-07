# Model fizyki — APEX Java 0.2.0

## Zakres

`VehiclePhysics` jest deterministycznym, dyskretnym modelem pojazdu do gry mobilnej. Integrator pracuje z krokiem `1/120 s`. Zastosowano układ współrzędnych pojazdu: `vx` to prędkość wzdłużna, `vy` boczna, `yawRate` to prędkość kątowa yaw. Cztery koła mają niezależne prędkości obrotowe, poślizgi, siły i kompresję zawieszenia.

To nie jest implementacja pełnego Pacejka MF 5.2 z identyfikowanymi parametrami opon ani wielobryłowy model zawieszenia. Stałe są orientacyjne i służą do prototypu gameplayu.

## Opona i kontakt

Dla każdego koła wyznaczane są prędkości w układzie skręconego koła oraz poślizg:

- slip ratio: `(R * omega - Vlong) / max(3, abs(Vlong))`;
- slip angle: `-atan2(Vlat, max(1.2, abs(Vlong)))`;
- relaksacja: filtr siły buduje się na skończonej długości relaksacji zależnej od prędkości zamiast reagować natychmiast.

Krzywa siły jest w stylu Magic Formula:

`F = mu * Fz * sin(C * atan(B*s - E*(B*s - atan(B*s))))`

Oddzielne parametry kształtu są użyte dla siły wzdłużnej i bocznej. Efektywny współczynnik tarcia uwzględnia mieszankę, wodę, temperaturę, zużycie, ciśnienie, pochylenie koła, uszkodzenia oraz prostą czułość współczynnika tarcia na obciążenie pionowe.

## Combined slip

Siły wzdłużna i boczna korzystają ze wspólnego budżetu przyczepności. Jeżeli żądana siła przekracza limit `mu * Fz`, wektor sił jest skalowany do granicy elipsy tarcia. Reakcja momentu siły opony na obrót koła używa już ograniczonej siły wzdłużnej.

## Obciążenie, zawieszenie i nadwozie

- Transfer wzdłużny wynika z masy, przyspieszenia poprzedniego kroku, wysokości środka masy i rozstawu osi.
- Transfer boczny jest rozdzielany między osie i koła zewnętrzne.
- Każde koło ma uproszczoną sprężynę/tłumik quarter-car i własną kompresję. `bumpAmplitudeM` wnosi małe wymuszenie nierówności.
- Pitch i roll nadwozia mają tłumioną odpowiedź drugiego rzędu do wizualizacji.
- To nie jest pełna symulacja ruchu pionowego karoserii, geometrii kinematycznej zawieszenia, anti-dive/anti-squat, bump-steer, roll-centre ani kontaktu z siatką terenu.

## Napęd, hamulce i aerodynamika

- Krzywa momentu silnika jest aproksymowana funkcją obrotów.
- Przełożenia skrzyni, final drive, bezwładność obrotowa kół i udział momentu RWD/FWD/AWD wpływają na przyspieszenie.
- Blokada mechanizmu różnicowego modyfikuje podział momentu tylnej osi.
- ABS zmniejsza moment hamujący przy wykryciu blokowania; TCS ogranicza moment na kole z wheelspin.
- Hamulce mają prosty fade po wysokiej temperaturze; modeluje się temperaturę hamulców.
- Opór powietrza jest proporcjonalny do kwadratu prędkości, docisk również rośnie z kwadratem prędkości. Dodano uproszczony boczny wpływ wiatru.
- Zużycie paliwa, temperatury opon i hamulców oraz zużycie opon wpływają na stan auta.

## Drift

Drift nie jest animacją poślizgu. Punktacja używa kąta znoszenia, prędkości, poślizgu kół, limitu toru i stanu uszkodzeń. Mnożnik narasta w czasie, a przerwanie poślizgu wygasza chain. Mieszanka DRIFT i blokada dyferencjału zmieniają bazowe parametry, ale nadal pracuje ten sam model sił opon.

## Co trzeba zrobić, aby zbliżyć się do symulatora klasy Assetto Corsa

1. Zastąpić przykładowe krzywe opon zestawami parametrów MF 5.2/6.1 z pomiarów dla konkretnych opon i obciążeń.
2. Dodać zależność sił od camber, camber thrust, combined slip, load sensitivity i temperatury w całym zakresie pracy opony.
3. Dodać pełny transient tyre model: relaxation, carcass, dynamic load, pressure, contact patch temperature, wear graining/blistering i flat spots.
4. Zbudować 4- lub 5-link suspension geometry per corner, anti-roll bars, bump stops, damper velocity curves, kinematics, ride height i dynamic toe/camber.
5. Zintegrować sprzęgło, synchronizację obrotów, mechanizm LSD/torque vectoring, moment bezwładności silnika, fuel map, temperaturę jednostki i damage.
6. Zbudować mesh track collision z kerbami, poboczem, zmianą wysokości, tarciem strefowym i przeszkodami.
7. Skalibrować model na telemetrii z rzeczywistego auta lub zewnętrznego, licencjonowanego symulatora. Parametry należy walidować wykresami prędkości, przyspieszeń, yaw rate, slip, hamowania i okrążeń.
8. Dodać solver kolizji z masą, bezwładnością, restytucją i tarciem kontaktu, zamiast obecnego prostego odpychania wizualnego.

Nie należy opisywać obecnego modelu jako „takiego samego jak Assetto Corsa”. To rozszerzalny model gry, nie zatwierdzony model pojazdu.
