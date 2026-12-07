package com.apex.racing.game;

import com.apex.racing.physics.VehiclePhysics;
import com.apex.racing.tracks.TrackCatalog;

/** Preview-point racing line controller with curvature-limited target speed and simple defensive spacing. */
public final class AiDriver {
    private AiDriver() { }

    public static VehiclePhysics.Controls calculate(TrackWorld.Racer racer, TrackCatalog.Track track, double dt, double wetness) {
        VehiclePhysics.State s=racer.state;
        VehiclePhysics.Controls c=racer.controls;
        double theta=track.angleAt(s.x,s.z);
        double speed=s.speedMps();
        double lookAhead=0.13+speed*0.0032;
        double targetTheta=theta+lookAhead;
        double tx=track.centerX(targetTheta);
        double tz=track.centerZ(targetTheta);
        double desiredHeading=Math.atan2(tx-s.x,tz-s.z);
        double headingError=normalise(desiredHeading-s.heading);
        double curvature=track.radiusX*track.radiusZ/Math.pow(
                track.radiusX*track.radiusX*Math.pow(Math.cos(theta),2)
                +track.radiusZ*track.radiusZ*Math.pow(Math.sin(theta),2),1.5);
        double lateralLimit=VehiclePhysics.GRAVITY*track.grip*(1.0-wetness*0.35)*0.82;
        double cornerSpeed=Math.sqrt(Math.max(1.0,lateralLimit/Math.max(0.001,curvature)));
        double targetSpeed=VehiclePhysics.clamp(Math.min(50.0,cornerSpeed)*(0.88+racer.aiAggression*0.15),18.0,53.0);
        double desiredSteer=headingError*1.65-s.yawRate*0.17;
        c.steer=VehiclePhysics.clamp(desiredSteer,-1,1);
        c.throttle=VehiclePhysics.clamp((targetSpeed-speed)*0.16,0,1);
        c.brake=VehiclePhysics.clamp((speed-targetSpeed-0.8)*0.18,0,1);
        c.handbrake=false;
        c.boost=false;
        c.gearChange=0;
        return c;
    }

    private static double normalise(double a) {
        while(a>Math.PI)a-=Math.PI*2;
        while(a<-Math.PI)a+=Math.PI*2;
        return a;
    }
}
