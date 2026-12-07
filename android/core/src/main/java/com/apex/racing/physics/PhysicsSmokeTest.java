package com.apex.racing.physics;

/** Plain-Java smoke tests. Run with tools/run-physics-tests.sh. */
public final class PhysicsSmokeTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        VehicleSpec spec = VehicleSpec.clubRwd();
        VehiclePhysics.Setup setup = new VehiclePhysics.Setup();
        VehiclePhysics.Environment env = new VehiclePhysics.Environment();
        VehiclePhysics.State car = new VehiclePhysics.State();
        VehiclePhysics.Controls c = new VehiclePhysics.Controls();
        for (int i = 0; i < 1200; i++) {
            c.throttle = 0.78;
            VehiclePhysics.step(car, c, spec, setup, env, VehiclePhysics.FIXED_STEP);
        }
        check(car.speedKph() > 40, "car should accelerate");
        check(car.rpm >= 1000, "engine rpm should remain valid");
        check(car.wheelLoadN[0] > 100, "front-left load should be positive");
        check(car.wheelLoadN[3] > 100, "rear-right load should be positive");

        double dryGrip = VehiclePhysics.estimateGrip(VehiclePhysics.Compound.SLICK, 0.0, 94, 0, 1.0);
        double wetGrip = VehiclePhysics.estimateGrip(VehiclePhysics.Compound.SLICK, 0.9, 94, 0, 1.0);
        double wetTireGrip = VehiclePhysics.estimateGrip(VehiclePhysics.Compound.WET, 0.9, 72, 0, 1.0);
        check(dryGrip > wetGrip, "slick should lose grip in standing water");
        check(wetTireGrip > wetGrip, "wet tyre should outperform slick on wet surface");

        c.throttle = 0; c.brake = 1;
        double beforeBrake = car.speedKph();
        for (int i = 0; i < 360; i++) VehiclePhysics.step(car, c, spec, setup, env, VehiclePhysics.FIXED_STEP);
        check(car.speedKph() < beforeBrake, "brake should reduce speed");
        check(car.brakeTempC > 110, "brakes should heat under repeated braking");

        car = new VehiclePhysics.State();
        c.brake = 0; c.throttle = 0.62; c.steer = 0.9;
        for (int i = 0; i < 900; i++) VehiclePhysics.step(car, c, spec, setup, env, VehiclePhysics.FIXED_STEP);
        check(Math.abs(car.yawRate) > 0.01, "steering should create yaw response");
        check(Math.abs(car.heading) > 0.05, "steering should change heading");

        car = new VehiclePhysics.State();
        car.vx = 20; car.vy = 8; car.driftAngleDeg = Math.toDegrees(Math.atan2(8, 20));
        DriftScoring score = new DriftScoring();
        for (int i = 0; i < 500; i++) score.update(car, 1.0 / 120.0, true);
        check(score.getTotalScore() > 0, "valid drift should score points");

        double highLoadMu = VehiclePhysics.loadSensitivityFactor(6000, 3000);
        double lowLoadMu = VehiclePhysics.loadSensitivityFactor(1500, 3000);
        check(lowLoadMu > highLoadMu, "tyre friction coefficient should be load-sensitive");
        check(highLoadMu > 0.90 && highLoadMu <= 1.08, "load sensitivity must remain bounded");

        VehiclePhysics.State transientCar = new VehiclePhysics.State();
        transientCar.vx = 24.0;
        transientCar.vy = 4.0;
        VehiclePhysics.Controls transientControls = new VehiclePhysics.Controls();
        transientControls.steer = 1.0;
        VehiclePhysics.step(transientCar, transientControls, spec, setup, env, VehiclePhysics.FIXED_STEP);
        check(Math.abs(transientCar.wheelSlipAngleRelaxedRad[0]) < Math.abs(transientCar.wheelSlipAngleRad[0]),
                "tyre slip angle should build through relaxation length");
        check(Double.isFinite(transientCar.wheelLongForceN[0]) && Double.isFinite(transientCar.wheelLatForceN[0]),
                "wheel telemetry forces should remain finite");

        VehiclePhysics.State bumpCar = new VehiclePhysics.State();
        VehiclePhysics.Environment bumpy = new VehiclePhysics.Environment();
        bumpy.bumpAmplitudeM = 0.05;
        VehiclePhysics.step(bumpCar, new VehiclePhysics.Controls(), spec, setup, bumpy, VehiclePhysics.FIXED_STEP);
        check(bumpCar.suspensionCompressionM[0] != bumpCar.suspensionCompressionM[1],
                "road surface variation should affect individual wheel suspension");

        VehiclePhysics.State windCar = new VehiclePhysics.State();
        VehiclePhysics.Environment windy = new VehiclePhysics.Environment();
        windy.windLateralMps = 10.0;
        VehiclePhysics.step(windCar, new VehiclePhysics.Controls(), spec, setup, windy, VehiclePhysics.FIXED_STEP);
        check(windCar.vy > 0.0, "lateral wind should produce a side-force response");

        VehiclePhysics.State stress = new VehiclePhysics.State();
        VehiclePhysics.Environment variableWeather = new VehiclePhysics.Environment();
        for (int i = 0; i < 12000; i++) {
            VehiclePhysics.Controls input = new VehiclePhysics.Controls();
            input.throttle = 0.58 + 0.30 * Math.sin(i * 0.003);
            input.brake = i % 900 < 110 ? 0.35 : 0.0;
            input.steer = Math.sin(i * 0.011);
            input.handbrake = i % 3200 < 5;
            input.boost = i % 1200 < 240;
            variableWeather.wetness = 0.15 + 0.18 * (0.5 + 0.5 * Math.sin(i * 0.0007));
            VehiclePhysics.step(stress, input, spec, setup, variableWeather, VehiclePhysics.FIXED_STEP);
        }
        check(Double.isFinite(stress.vx) && Double.isFinite(stress.vy) && Double.isFinite(stress.yawRate),
                "long mixed-input simulation should remain finite");
        check(stress.speedKph() <= 420.0 && stress.tireWear >= 0.0 && stress.tireWear <= 1.0,
                "long simulation should preserve configured state bounds");

        System.out.println("PHYSICS_TESTS_OK: 17 assertions");
    }
}
