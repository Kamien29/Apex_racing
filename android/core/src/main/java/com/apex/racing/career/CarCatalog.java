package com.apex.racing.career;

import com.apex.racing.physics.VehicleSpec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Fictional vehicle catalogue. All cars are original designs; no licensed F1/road-car IP is used. */
public final class CarCatalog {
    public static final class Car {
        public final String id, name, category, description, requiredCarId;
        public final int priceCredits, requiredXp, unlockIndex;
        public final VehicleSpec spec;
        public Car(String id, String name, String category, String description,
                   String requiredCarId, int priceCredits, int requiredXp, int unlockIndex,
                   VehicleSpec spec) {
            this.id=id; this.name=name; this.category=category; this.description=description;
            this.requiredCarId=requiredCarId; this.priceCredits=priceCredits;
            this.requiredXp=requiredXp; this.unlockIndex=unlockIndex; this.spec=spec;
        }
    }
    private static final List<Car> ALL;
    static {
        List<Car> cars = new ArrayList<>();
        cars.add(new Car("club-rwd", "Apex Club R", "STREET", "Lekki samochód RWD do nauki techniki.", null, 0, 0, 0, VehicleSpec.clubRwd()));
        cars.add(new Car("drift-rwd", "Apex Drift 350", "DRIFT", "Mocne RWD z blokowanym dyferencjałem do driftu.", "club-rwd", 4500, 900, 1, VehicleSpec.driftRwd()));
        cars.add(new Car("gt4-rwd", "Apex GT4", "TRACK", "Samochód torowy z większym dociskiem i hamulcami.", "club-rwd", 9000, 2500, 2, VehicleSpec.gt4Rwd()));
        cars.add(new Car("rally-awd", "Apex Rally X", "RALLY", "Napęd AWD, stabilność na mieszanej nawierzchni.", "gt4-rwd", 12500, 4200, 3, VehicleSpec.rallyAwd()));
        cars.add(new Car("drift-pro", "Apex Drift Pro", "DRIFT", "Zawodniczy drift build z szerszym zakresem mocy.", "drift-rwd", 26000, 8500, 4,
                new VehicleSpec("drift-pro", "Apex Drift Pro", "DRIFT", 1210, 2.67, 1.63, 0.48, 0.52, 1890, 0.33, 1.25, 515, 8100, 3.65,
                        new double[]{3.02,2.01,1.42,1.09,0.88,0.74},0.74,0.22,2180,1.01,VehicleSpec.DriveLayout.RWD)));
        cars.add(new Car("time-attack", "Apex TA-R", "TRACK", "Lekki time-attack z agresywną aerodynamiką.", "gt4-rwd", 22500, 7600, 5,
                new VehicleSpec("time-attack", "Apex TA-R", "TRACK", 1060, 2.72, 1.68, 0.34, 0.47, 1710, 0.33, 1.18, 535, 8500, 3.58,
                        new double[]{3.0,2.12,1.56,1.22,1.0,0.84},0.82,2.25,2500,1.34,VehicleSpec.DriveLayout.RWD)));
        cars.add(new Car("prototype-awd", "Apex P1", "PROTOTYPE", "Lekki prototyp AWD, ogromny docisk i wysoka moc.", "time-attack", 45000, 14500, 6, VehicleSpec.prototypeAwd()));
        cars.add(new Car("hyper-evo", "Apex Hyper Evo", "HYPER", "Topowy samochód z napędem AWD i dużym dociskiem.", "prototype-awd", 90000, 26000, 7,
                new VehicleSpec("hyper-evo", "Apex Hyper Evo", "HYPER", 980, 2.88, 1.78, 0.30, 0.44, 1770, 0.34, 1.13, 860, 10200, 3.12,
                        new double[]{2.85,2.16,1.68,1.36,1.13,0.96,0.82},0.90,4.25,3000,1.52,VehicleSpec.DriveLayout.AWD)));
        ALL = Collections.unmodifiableList(cars);
    }
    private CarCatalog() { }
    public static List<Car> all() { return ALL; }
    public static Car find(String id) { for (Car c : ALL) if (c.id.equals(id)) return c; return ALL.get(0); }
}
