package com.apex.racing.physics;

/** Immutable homologation data for one fictional road/race car. SI units throughout. */
public final class VehicleSpec {
    public final String id;
    public final String name;
    public final String carClass;
    public final double massKg;
    public final double wheelbaseM;
    public final double trackWidthM;
    public final double cgHeightM;
    public final double frontWeightFraction;
    public final double yawInertiaKgM2;
    public final double wheelRadiusM;
    public final double wheelInertiaKgM2;
    public final double peakTorqueNm;
    public final double redlineRpm;
    public final double finalDrive;
    public final double[] gearRatios;
    public final double cdA;
    public final double downforceNPerMps2;
    public final double brakeTorqueNm;
    public final double baseTireMu;
    public final DriveLayout driveLayout;

    public enum DriveLayout { RWD, FWD, AWD }

    public VehicleSpec(String id, String name, String carClass,
                       double massKg, double wheelbaseM, double trackWidthM,
                       double cgHeightM, double frontWeightFraction, double yawInertiaKgM2,
                       double wheelRadiusM, double wheelInertiaKgM2,
                       double peakTorqueNm, double redlineRpm, double finalDrive,
                       double[] gearRatios, double cdA, double downforceNPerMps2,
                       double brakeTorqueNm, double baseTireMu, DriveLayout driveLayout) {
        this.id = id;
        this.name = name;
        this.carClass = carClass;
        this.massKg = massKg;
        this.wheelbaseM = wheelbaseM;
        this.trackWidthM = trackWidthM;
        this.cgHeightM = cgHeightM;
        this.frontWeightFraction = frontWeightFraction;
        this.yawInertiaKgM2 = yawInertiaKgM2;
        this.wheelRadiusM = wheelRadiusM;
        this.wheelInertiaKgM2 = wheelInertiaKgM2;
        this.peakTorqueNm = peakTorqueNm;
        this.redlineRpm = redlineRpm;
        this.finalDrive = finalDrive;
        this.gearRatios = gearRatios.clone();
        this.cdA = cdA;
        this.downforceNPerMps2 = downforceNPerMps2;
        this.brakeTorqueNm = brakeTorqueNm;
        this.baseTireMu = baseTireMu;
        this.driveLayout = driveLayout;
    }

    public static VehicleSpec clubRwd() {
        return new VehicleSpec("club-rwd", "Apex Club R", "STREET", 1240, 2.62, 1.57,
                0.51, 0.53, 1850, 0.315, 1.25, 315, 7400, 3.91,
                new double[]{3.21, 2.13, 1.48, 1.13, 0.91, 0.76},
                0.66, 0.28, 1950, 1.02, DriveLayout.RWD);
    }

    public static VehicleSpec driftRwd() {
        return new VehicleSpec("drift-rwd", "Apex Drift 350", "DRIFT", 1285, 2.67, 1.59,
                0.49, 0.53, 1920, 0.326, 1.30, 430, 7800, 3.73,
                new double[]{3.05, 2.02, 1.43, 1.10, 0.88, 0.73},
                0.72, 0.20, 2050, 0.98, DriveLayout.RWD);
    }

    public static VehicleSpec gt4Rwd() {
        return new VehicleSpec("gt4-rwd", "Apex GT4", "TRACK", 1320, 2.74, 1.62,
                0.45, 0.51, 2050, 0.335, 1.35, 510, 7900, 3.65,
                new double[]{2.95, 2.05, 1.56, 1.25, 1.02, 0.84},
                0.78, 1.15, 2350, 1.25, DriveLayout.RWD);
    }

    public static VehicleSpec rallyAwd() {
        return new VehicleSpec("rally-awd", "Apex Rally X", "RALLY", 1420, 2.58, 1.60,
                0.54, 0.57, 2140, 0.34, 1.45, 520, 7200, 4.10,
                new double[]{3.35, 2.25, 1.62, 1.24, 1.00, 0.82},
                0.82, 0.34, 2400, 1.13, DriveLayout.AWD);
    }

    public static VehicleSpec prototypeAwd() {
        return new VehicleSpec("prototype-awd", "Apex P1", "PROTOTYPE", 910, 2.90, 1.78,
                0.31, 0.43, 1680, 0.335, 1.15, 720, 9800, 3.20,
                new double[]{2.80, 2.10, 1.65, 1.34, 1.12, 0.95, 0.82},
                0.92, 3.75, 2800, 1.48, DriveLayout.AWD);
    }
}
