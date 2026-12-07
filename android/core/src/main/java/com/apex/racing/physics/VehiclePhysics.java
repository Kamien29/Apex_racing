package com.apex.racing.physics;

import java.util.Arrays;

/**
 * Four-wheel vehicle model for a mobile racing game.
 * It uses load-sensitive normal forces, a Pacejka-style tyre curve, a combined-slip
 * friction ellipse, wheel rotational inertia, drivetrain torque, aero and a damped
 * four-corner suspension approximation. It is a game-oriented model, not an OEM tyre rig.
 */
public final class VehiclePhysics {
    public static final String PHYSICS_VERSION = "apex-java-0.2.0";
    public static final double GRAVITY = 9.80665;
    public static final double FIXED_STEP = 1.0 / 120.0;
    private static final double AIR_DENSITY = 1.225;
    private static final int FL = 0, FR = 1, RL = 2, RR = 3;

    public enum Compound { STREET, SPORT, SEMI_SLICK, SLICK, WET, DRIFT }

    public static final class Setup {
        public Compound compound = Compound.SPORT;
        public double frontPressurePsi = 29.0;
        public double rearPressurePsi = 30.0;
        public double frontCamberDeg = -2.0;
        public double rearCamberDeg = -1.5;
        public double frontToeDeg = 0.05;
        public double rearToeDeg = 0.10;
        public double brakeBias = 0.60;
        public double differentialLock = 0.58;
        public double frontSpringNpm = 39000;
        public double rearSpringNpm = 36000;
        public double frontDamper = 4200;
        public double rearDamper = 3900;
        public double steeringRatio = 1.0;
        public boolean abs = true;
        public boolean tractionControl = true;
        public boolean stabilityControl = false;
        public boolean automaticGearbox = true;
    }

    public static final class Environment {
        public double wetness = 0.0;          // 0 dry, 1 standing-water game state
        public double surfaceGrip = 1.0;      // 1 asphalt, < 1 gravel/grass
        public double ambientTempC = 22.0;
        public double roadTempC = 28.0;
        public double windLongitudinalMps = 0.0;
        public double windLateralMps = 0.0;
        public double slopeRadians = 0.0;
        public double bumpAmplitudeM = 0.0;
    }

    public static final class Controls {
        public double throttle;
        public double brake;
        public double steer;                  // -1 left, +1 right
        public boolean handbrake;
        public boolean boost;
        public int gearChange;                // -1 down, +1 up, 0 automatic/no request
    }

    public static final class State {
        public double x, z, heading;
        public double vx, vy, yawRate;
        public double steeringAngle;
        public int gear = 1;
        public double rpm = 1100;
        public double fuelLitres = 48;
        public double ersPercent = 100;
        public double damage;
        public double tireWear;
        public double tireTempC = 78;
        public double brakeTempC = 110;
        public double longitudinalAccel;
        public double lateralAccel;
        public double driftAngleDeg;
        public double slipRatioAverage;
        public double slipAngleAverageDeg;
        public double engineLoad;
        public double boostHeat;
        public double bodyPitch;
        public double bodyRoll;
        public double bodyPitchVelocity;
        public double bodyRollVelocity;
        public double elapsedSeconds;
        public double[] wheelOmega = new double[4];
        public double[] wheelLoadN = new double[4];
        public double[] wheelSlipRatio = new double[4];
        public double[] wheelSlipAngleRad = new double[4];
        public double[] wheelSlipRatioRelaxed = new double[4];
        public double[] wheelSlipAngleRelaxedRad = new double[4];
        public double[] wheelLongForceN = new double[4];
        public double[] wheelLatForceN = new double[4];
        public double[] suspensionCompressionM = new double[4];
        public boolean absActive;
        public boolean tcsActive;
        public boolean offTrack;

        public State() { Arrays.fill(wheelLoadN, 0); }

        public double speedKph() { return Math.sqrt(vx * vx + vy * vy) * 3.6; }
        public double speedMps() { return Math.sqrt(vx * vx + vy * vy); }
        public double driftAngleRadians() { return Math.atan2(Math.abs(vy), Math.max(0.5, Math.abs(vx))); }
    }

    private VehiclePhysics() { }

    public static void step(State s, Controls c, VehicleSpec spec, Setup setup, Environment env, double dt) {
        if (s == null || c == null || spec == null || setup == null || env == null) return;
        dt = clamp(dt, 0.0, 1.0 / 45.0);
        if (dt <= 0.0) return;

        double throttle = clamp(c.throttle, 0, 1);
        double brake = clamp(c.brake, 0, 1);
        double steer = clamp(c.steer, -1, 1);
        double speed = Math.max(0.0, s.vx);
        double wet = clamp(env.wetness, 0, 1);
        s.elapsedSeconds += dt;
        double surface = clamp(env.surfaceGrip, 0.2, 1.25);

        // Speed-sensitive steering prevents unrealistic full lock at high speed.
        double maxSteer = Math.toRadians(34.0) / (1.0 + speed * 0.038);
        double targetSteer = steer * maxSteer * setup.steeringRatio;
        s.steeringAngle += (targetSteer - s.steeringAngle) * Math.min(1.0, dt * 7.5);

        // Aero loads and moving air are applied before tyre forces are evaluated.
        double airSpeed = Math.max(0.0, speed - env.windLongitudinalMps);
        double drag = 0.5 * AIR_DENSITY * spec.cdA * airSpeed * airSpeed;
        double downforce = spec.downforceNPerMps2 * airSpeed * airSpeed;
        double normalTotal = spec.massKg * GRAVITY + downforce;

        // Engine / gearbox model. Engine torque is mapped through the selected gear.
        updateGearAndRpm(s, c, spec, setup);
        double torqueCurve = engineTorqueFactor(s.rpm, spec.redlineRpm);
        double engineTorque = spec.peakTorqueNm * torqueCurve * (1.0 - 0.35 * s.damage);
        double ratio = spec.gearRatios[clampInt(s.gear - 1, 0, spec.gearRatios.length - 1)] * spec.finalDrive;
        double engineWheelTorque = engineTorque * ratio * 0.88;
        double boostTorque = 0.0;
        if (c.boost && s.ersPercent > 0.5) {
            boostTorque = Math.min(125.0, 125.0 * s.ersPercent / 100.0) * ratio * 0.45;
            s.ersPercent = Math.max(0.0, s.ersPercent - 13.0 * dt);
            s.boostHeat = clamp(s.boostHeat + 0.7 * dt, 0, 1);
        } else {
            s.ersPercent = Math.min(100.0, s.ersPercent + (brake > 0.05 ? 10.0 : 1.9) * dt);
            s.boostHeat = Math.max(0.0, s.boostHeat - 0.12 * dt);
        }
        double drivenTorque = (engineWheelTorque + boostTorque) * throttle;
        if (s.fuelLitres <= 0.05) drivenTorque = 0.0;

        // Previous-step acceleration gives a first-order longitudinal load transfer.
        double longTransfer = spec.massKg * s.longitudinalAccel * spec.cgHeightM / spec.wheelbaseM;
        longTransfer = clamp(longTransfer, -normalTotal * 0.24, normalTotal * 0.24);
        double frontBase = normalTotal * spec.frontWeightFraction - longTransfer;
        double rearBase = normalTotal - frontBase;
        double latTransfer = Math.abs(spec.massKg * s.lateralAccel * spec.cgHeightM / spec.trackWidthM);
        latTransfer = Math.min(latTransfer, normalTotal * 0.18);
        double frontLatTransfer = latTransfer * spec.frontWeightFraction;
        double rearLatTransfer = latTransfer * (1.0 - spec.frontWeightFraction);
        double frontHalf = spec.wheelbaseM * 0.5 * spec.frontWeightFraction;
        double rearHalf = spec.wheelbaseM - frontHalf;
        double wheelbaseFraction = frontHalf / Math.max(0.1, frontHalf + rearHalf);
        double wheelXFront = spec.wheelbaseM * (1.0 - wheelbaseFraction);
        double wheelXRear = -spec.wheelbaseM * wheelbaseFraction;
        double halfTrack = spec.trackWidthM * 0.5;

        double tempTarget = setup.compound == Compound.WET ? 72.0 : setup.compound == Compound.DRIFT ? 86.0 : 94.0;
        tempTarget += clamp((env.roadTempC - 25.0) * 0.18, -5.0, 7.0);
        double thermalGrip = clamp(1.0 - Math.abs(s.tireTempC - tempTarget) * 0.0030, 0.72, 1.02);
        double wearGrip = 1.0 - 0.42 * clamp(s.tireWear, 0, 1);
        double waterGrip = waterFactor(setup.compound, wet);
        double pressureFront = pressureFactor(setup.frontPressurePsi);
        double pressureRear = pressureFactor(setup.rearPressurePsi);
        double damageGrip = 1.0 - 0.35 * clamp(s.damage, 0, 1);
        double baseMu = spec.baseTireMu * compoundFactor(setup.compound) * waterGrip * thermalGrip * wearGrip * damageGrip * surface;
        double muFront = baseMu * pressureFront;
        double muRear = baseMu * pressureRear;
        if (setup.compound == Compound.DRIFT) muRear *= 0.94;

        double totalFx = 0, totalFy = 0, yawMoment = 0;
        double slipRatioSum = 0, slipAngleSum = 0;
        double avgTireSlip = 0;
        s.absActive = false;
        s.tcsActive = false;

        // Distribution depends on layout. RWD and drift builds use a locked rear diff.
        double frontDriveShare = spec.driveLayout == VehicleSpec.DriveLayout.FWD ? 1.0
                : spec.driveLayout == VehicleSpec.DriveLayout.AWD ? 0.42 : 0.0;
        double rearDriveShare = 1.0 - frontDriveShare;
        double rearLeftShare = 0.5, rearRightShare = 0.5;
        double leftWheelSpeed = s.wheelOmega[RL] * spec.wheelRadiusM;
        double rightWheelSpeed = s.wheelOmega[RR] * spec.wheelRadiusM;
        double diffBias = clamp((leftWheelSpeed - rightWheelSpeed) * setup.differentialLock * 0.025, -0.22, 0.22);
        rearLeftShare -= diffBias;
        rearRightShare += diffBias;

        double brakeFade = s.brakeTempC > 720 ? clamp(1.0 - (s.brakeTempC - 720) * 0.00072, 0.68, 1.0) : 1.0;
        double brakeFrontTotal = spec.brakeTorqueNm * brake * setup.brakeBias * brakeFade;
        double brakeRearTotal = spec.brakeTorqueNm * brake * (1.0 - setup.brakeBias) * brakeFade;
        if (c.handbrake) brakeRearTotal += spec.brakeTorqueNm * 0.95;

        for (int i = 0; i < 4; i++) {
            boolean front = i == FL || i == FR;
            double axleBase = front ? frontBase : rearBase;
            double transfer = front ? frontLatTransfer : rearLatTransfer;
            boolean outsideWheel = (s.lateralAccel >= 0.0) ? (i == FL || i == RL) : (i == FR || i == RR);
            double fz = axleBase * 0.5 + (outsideWheel ? transfer : -transfer);
            fz = clamp(fz, 100.0, normalTotal * 0.48);
            s.wheelLoadN[i] = fz;

            // Damped quarter-car spring response. Compression is retained for rendering/telemetry.
            double spring = front ? setup.frontSpringNpm : setup.rearSpringNpm;
            double damper = front ? setup.frontDamper : setup.rearDamper;
            double roadBump = clamp(env.bumpAmplitudeM, 0.0, 0.08) * Math.sin(s.elapsedSeconds * 8.0 + i * 1.7);
            double targetCompression = clamp(fz / Math.max(10000.0, spring) + roadBump, 0.015, 0.19);
            double compressionVelocity = (targetCompression - s.suspensionCompressionM[i]) / Math.max(dt, 1e-4);
            double dampedTarget = targetCompression + clamp(compressionVelocity * damper / spring, -0.035, 0.035);
            s.suspensionCompressionM[i] += (clamp(dampedTarget, 0.0, 0.22) - s.suspensionCompressionM[i]) * Math.min(1.0, dt * 18.0);

            double delta = front ? s.steeringAngle : 0.0;
            double toe = Math.toRadians(front ? setup.frontToeDeg : -setup.rearToeDeg);
            double wheelSteer = delta + (i == FL || i == RL ? toe : -toe);
            double wheelX = front ? wheelXFront : wheelXRear;
            double wheelY = (i == FL || i == RL) ? -halfTrack : halfTrack;
            double vxWheel = s.vx - s.yawRate * wheelY;
            double vyWheel = s.vy + s.yawRate * wheelX;
            double cos = Math.cos(wheelSteer), sin = Math.sin(wheelSteer);
            double vLong = vxWheel * cos + vyWheel * sin;
            double vLat = vyWheel * cos - vxWheel * sin;
            double rawSlipAngle = -Math.atan2(vLat, Math.max(1.2, Math.abs(vLong)));
            double wheelSurfaceSpeed = s.wheelOmega[i] * spec.wheelRadiusM;
            double rawSlipRatio = (wheelSurfaceSpeed - vLong) / Math.max(3.0, Math.abs(vLong));
            rawSlipRatio = clamp(rawSlipRatio, -2.5, 2.5);

            // Tyre relaxation: the contact patch force builds over a finite distance,
            // rather than changing instantaneously with a steering or torque input.
            double relaxationLength = clamp(0.20 + Math.abs(vLong) * 0.008, 0.20, 0.78);
            double relaxationBlend = 1.0 - Math.exp(-Math.max(1.0, Math.abs(vLong)) * dt / relaxationLength);
            s.wheelSlipRatioRelaxed[i] += (rawSlipRatio - s.wheelSlipRatioRelaxed[i]) * relaxationBlend;
            s.wheelSlipAngleRelaxedRad[i] += (rawSlipAngle - s.wheelSlipAngleRelaxedRad[i]) * relaxationBlend;
            double slipRatio = s.wheelSlipRatioRelaxed[i];
            double slipAngle = s.wheelSlipAngleRelaxedRad[i];
            s.wheelSlipAngleRad[i] = rawSlipAngle;
            s.wheelSlipRatio[i] = rawSlipRatio;
            slipRatioSum += Math.abs(slipRatio);
            slipAngleSum += Math.abs(slipAngle);

            double axleMu = front ? muFront : muRear;
            double referenceLoad = spec.massKg * GRAVITY * (front ? spec.frontWeightFraction : (1.0 - spec.frontWeightFraction)) * 0.5;
            double mu = axleMu * loadSensitivityFactor(fz, referenceLoad);
            double camber = front ? setup.frontCamberDeg : setup.rearCamberDeg;
            double camberOptimum = front ? -2.4 : -1.8;
            double camberMultiplier = clamp(1.0 - Math.abs(camber - camberOptimum) * 0.012, 0.82, 1.03);
            double fxTyre = mu * fz * magicFormula(slipRatio, 10.5, 1.62, 0.96);
            double fyTyre = mu * fz * camberMultiplier * magicFormula(slipAngle, 8.6, 1.34, 0.97);

            double driveShare = front ? frontDriveShare * 0.5 : rearDriveShare * (i == RL ? rearLeftShare : rearRightShare);
            double driveTorque = drivenTorque * driveShare;
            double brakeTorque = front ? brakeFrontTotal * 0.5 : brakeRearTotal * 0.5;
            double brakeDirection = Math.abs(s.wheelOmega[i]) < 0.5 ? Math.signum(vLong) : Math.signum(s.wheelOmega[i]);

            // Brake torque is reduced when ABS detects a heavily locked rolling wheel.
            if (setup.abs && slipRatio < -0.22 && brakeTorque > 0) {
                brakeTorque *= 0.43;
                s.absActive = true;
            }
            // TCS controls wheelspin torque, while disabling it leaves the slip visible.
            if (setup.tractionControl && slipRatio > 0.20 && driveTorque > 0) {
                driveTorque *= clamp(1.0 - (slipRatio - 0.20) * 2.4, 0.18, 1.0);
                s.tcsActive = true;
            }

            // Combined-slip friction ellipse: longitudinal and lateral demand share one tyre budget.
            // Use the saturated longitudinal force for wheel torque reaction as well.
            double limit = Math.max(100.0, mu * fz);
            double usage = Math.sqrt((fxTyre * fxTyre + fyTyre * fyTyre) / (limit * limit));
            if (usage > 1.0) {
                fxTyre /= usage;
                fyTyre /= usage;
            }

            double wheelBrakeTorque = brakeTorque * brakeDirection;
            double wheelAngularAcceleration = (driveTorque - wheelBrakeTorque - fxTyre * spec.wheelRadiusM)
                    / Math.max(0.12, spec.wheelInertiaKgM2);
            s.wheelOmega[i] += wheelAngularAcceleration * dt;
            s.wheelOmega[i] = clamp(s.wheelOmega[i], -15.0, 360.0);

            // Rotate wheel-frame forces back into the chassis frame.
            double fxBody = fxTyre * cos - fyTyre * sin;
            double fyBody = fxTyre * sin + fyTyre * cos;
            s.wheelLongForceN[i] = fxBody;
            s.wheelLatForceN[i] = fyBody;
            totalFx += fxBody;
            totalFy += fyBody;
            yawMoment += wheelX * fyBody - wheelY * fxBody;
            avgTireSlip += clamp(usage, 0, 1.4);
        }

        // Body equations in longitudinal/lateral coordinates, including yaw coupling and grade.
        double rolling = 0.014 * spec.massKg * GRAVITY * (speed > 0.1 ? 1.0 : 0.0);
        double gradeForce = spec.massKg * GRAVITY * Math.sin(env.slopeRadians);
        double ax = (totalFx - drag - rolling - gradeForce) / spec.massKg + s.vy * s.yawRate;
        double relativeAirLateral = s.vy - env.windLateralMps;
        double sideWindForce = -0.5 * AIR_DENSITY * spec.cdA * 0.20 * relativeAirLateral * Math.abs(relativeAirLateral);
        double ay = (totalFy + sideWindForce) / spec.massKg - s.vx * s.yawRate;

        if (setup.stabilityControl && speed > 8.0) {
            double desiredYaw = (s.vx / Math.max(1.0, spec.wheelbaseM)) * Math.tan(s.steeringAngle);
            double yawError = s.yawRate - desiredYaw;
            double correction = clamp(yawError * 0.55, -0.25, 0.25);
            ay -= correction * Math.min(4.0, speed * 0.15);
        }

        s.vx = clamp(s.vx + ax * dt, -5.0, 115.0);
        s.vy = clamp(s.vy + ay * dt, -Math.max(4.0, Math.abs(s.vx) * 0.85), Math.max(4.0, Math.abs(s.vx) * 0.85));
        double yawAcceleration = yawMoment / Math.max(300.0, spec.yawInertiaKgM2);
        s.yawRate = clamp(s.yawRate + yawAcceleration * dt, -3.2, 3.2);
        s.yawRate *= 1.0 - Math.min(0.08, dt * 0.08);
        s.heading += s.yawRate * dt;
        s.x += (Math.sin(s.heading) * s.vx + Math.cos(s.heading) * s.vy) * dt;
        s.z += (Math.cos(s.heading) * s.vx - Math.sin(s.heading) * s.vy) * dt;
        s.longitudinalAccel = ax;
        s.lateralAccel = ay;
        s.slipRatioAverage = slipRatioSum * 0.25;
        s.slipAngleAverageDeg = Math.toDegrees(slipAngleSum * 0.25);
        s.driftAngleDeg = Math.toDegrees(Math.atan2(Math.abs(s.vy), Math.max(0.5, Math.abs(s.vx))));
        s.engineLoad = throttle;

        // Body pitch/roll use a critically damped approximation for camera and car visuals.
        double pitchTarget = clamp(-ax * 0.0065, -0.10, 0.12);
        double rollTarget = clamp(-ay * 0.0060, -0.13, 0.13);
        s.bodyPitchVelocity += (pitchTarget - s.bodyPitch) * 45.0 * dt;
        s.bodyPitchVelocity *= Math.max(0.0, 1.0 - 10.5 * dt);
        s.bodyPitch += s.bodyPitchVelocity * dt;
        s.bodyRollVelocity += (rollTarget - s.bodyRoll) * 42.0 * dt;
        s.bodyRollVelocity *= Math.max(0.0, 1.0 - 10.0 * dt);
        s.bodyRoll += s.bodyRollVelocity * dt;

        // Temperature, wear, fuel and brake fade.
        double slipWork = avgTireSlip * 0.25;
        double cooling = (s.tireTempC - env.ambientTempC) * (0.024 + 0.00045 * speed);
        s.tireTempC = clamp(s.tireTempC + dt * (1.2 + speed * 0.018 + slipWork * 5.2 + brake * 0.4 - cooling), 32, 165);
        double brakeCooling = (s.brakeTempC - env.ambientTempC) * (0.035 + speed * 0.0016);
        s.brakeTempC = clamp(s.brakeTempC + dt * (brake * (70.0 + speed * 1.5) + (c.handbrake ? 30.0 : 0.0) - brakeCooling), 40, 1150);
        double wetWear = wet > 0.35 && setup.compound != Compound.WET ? 1.25 : 1.0;
        s.tireWear = clamp(s.tireWear + dt * 0.00055 * (0.45 + speed / 38.0 + slipWork * 0.42) * wetWear, 0, 1);
        s.fuelLitres = Math.max(0, s.fuelLitres - dt * (0.0008 + throttle * (0.0013 + speed * 0.000025)));
        s.damage = clamp(s.damage, 0, 1);
        if (Math.abs(s.vx) < 0.15 && throttle < 0.02) s.vx = 0.0;
    }

    private static void updateGearAndRpm(State s, Controls c, VehicleSpec spec, Setup setup) {
        if (c.gearChange != 0) s.gear = clampInt(s.gear + c.gearChange, 1, spec.gearRatios.length);
        double wheelRpm = Math.abs(s.vx) / (2.0 * Math.PI * spec.wheelRadiusM) * 60.0;
        double currentRatio = spec.gearRatios[clampInt(s.gear - 1, 0, spec.gearRatios.length - 1)] * spec.finalDrive;
        s.rpm = clamp(Math.max(1000.0, wheelRpm * currentRatio), 1000.0, spec.redlineRpm + 250.0);
        if (setup.automaticGearbox && c.gearChange == 0) {
            if (s.rpm > spec.redlineRpm * 0.94 && s.gear < spec.gearRatios.length) s.gear++;
            else if (s.rpm < spec.redlineRpm * 0.31 && s.gear > 1 && s.vx > 5.0) s.gear--;
            currentRatio = spec.gearRatios[clampInt(s.gear - 1, 0, spec.gearRatios.length - 1)] * spec.finalDrive;
            s.rpm = clamp(Math.max(1000.0, wheelRpm * currentRatio), 1000.0, spec.redlineRpm + 250.0);
        }
    }

    static double loadSensitivityFactor(double wheelLoadN, double referenceLoadN) {
        double loadRatio = Math.max(0.25, wheelLoadN / Math.max(100.0, referenceLoadN));
        return clamp(Math.pow(loadRatio, -0.07), 0.90, 1.08);
    }

    private static double magicFormula(double slip, double b, double c, double e) {
        double bs = b * slip;
        return Math.sin(c * Math.atan(bs - e * (bs - Math.atan(bs))));
    }

    private static double engineTorqueFactor(double rpm, double redline) {
        double normalized = clamp(rpm / Math.max(1.0, redline), 0.0, 1.2);
        double rise = 0.78 + 0.24 * Math.sin(Math.min(1.0, normalized) * Math.PI * 0.82);
        double fall = normalized > 0.88 ? 1.0 - (normalized - 0.88) * 1.1 : 1.0;
        return clamp(rise * fall, 0.48, 1.08);
    }

    private static double compoundFactor(Compound compound) {
        switch (compound) {
            case STREET: return 0.91;
            case SPORT: return 1.00;
            case SEMI_SLICK: return 1.12;
            case SLICK: return 1.24;
            case WET: return 0.98;
            case DRIFT: return 0.94;
            default: return 1.0;
        }
    }

    private static double waterFactor(Compound compound, double wet) {
        switch (compound) {
            case WET: return 0.78 + Math.min(1.0, wet * 1.8) * 0.34;
            case STREET: return 1.0 - wet * 0.58;
            case SPORT: return 1.0 - wet * 0.64;
            case SEMI_SLICK: return 1.0 - wet * 0.75;
            case SLICK: return 1.0 - wet * 0.84;
            case DRIFT: return 1.0 - wet * 0.68;
            default: return 1.0;
        }
    }

    private static double pressureFactor(double psi) {
        return clamp(1.0 - Math.abs(psi - 29.0) * 0.009, 0.88, 1.02);
    }

    public static double estimateGrip(Compound compound, double wetness, double tireTempC, double wear, double baseMu) {
        double target = compound == Compound.WET ? 72.0 : compound == Compound.DRIFT ? 86.0 : 94.0;
        double thermal = clamp(1.0 - Math.abs(tireTempC - target) * 0.003, 0.72, 1.02);
        return baseMu * compoundFactor(compound) * waterFactor(compound, clamp(wetness, 0, 1))
                * thermal * (1.0 - 0.42 * clamp(wear, 0, 1));
    }

    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
