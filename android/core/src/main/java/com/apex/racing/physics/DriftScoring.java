package com.apex.racing.physics;

/** FR-Legends-inspired drift scoring layer; it scores a physical slide, it does not replace tyre dynamics. */
public final class DriftScoring {
    private double chainTimer;
    private double chainMultiplier = 1.0;
    private long totalScore;
    private long lastAward;
    private double fractionalScore;
    private boolean drifting;

    public void reset() {
        chainTimer = 0;
        chainMultiplier = 1.0;
        totalScore = 0;
        lastAward = 0;
        fractionalScore = 0;
        drifting = false;
    }

    public void update(VehiclePhysics.State car, double dt, boolean driftMode) {
        double angle = car.driftAngleDeg;
        double speed = car.speedKph();
        boolean valid = driftMode && speed >= 35.0 && angle >= 12.0 && angle <= 68.0
                && !car.offTrack && car.damage < 0.92;
        if (valid) {
            drifting = true;
            chainTimer = 2.25;
            double angleQuality = 1.0 - Math.abs(angle - 32.0) / 55.0;
            double speedFactor = VehiclePhysics.clamp((speed - 30.0) / 95.0, 0.25, 1.45);
            double slipFactor = VehiclePhysics.clamp(car.slipRatioAverage + 0.55, 0.45, 1.25);
            double award = dt * (speed * 0.72) * Math.max(0.12, angleQuality) * speedFactor * slipFactor * chainMultiplier;
            fractionalScore += award;
            lastAward = (long) Math.floor(fractionalScore);
            fractionalScore -= lastAward;
            totalScore += lastAward;
            chainMultiplier = Math.min(4.0, chainMultiplier + dt * 0.12);
        } else {
            lastAward = 0;
            chainTimer = Math.max(0.0, chainTimer - dt);
            if (chainTimer <= 0.0) {
                drifting = false;
                chainMultiplier = 1.0;
            }
        }
    }

    public long getTotalScore() { return totalScore; }
    public long getLastAward() { return lastAward; }
    public double getMultiplier() { return chainMultiplier; }
    public boolean isDrifting() { return drifting; }
    public double getChainTimer() { return chainTimer; }
}
