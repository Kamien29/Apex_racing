package com.apex.racing.tracks;

import java.util.Arrays;
import java.util.List;

public final class TrackCatalog {
    public static final class Track {
        public final String id, name, location, layout;
        public final double radiusX, radiusZ, roadWidth, lengthMeters, grip, wetness;
        public final int difficulty;
        public Track(String id, String name, String location, String layout,
                     double radiusX, double radiusZ, double roadWidth, double lengthMeters,
                     double grip, double wetness, int difficulty) {
            this.id=id; this.name=name; this.location=location; this.layout=layout;
            this.radiusX=radiusX; this.radiusZ=radiusZ; this.roadWidth=roadWidth;
            this.lengthMeters=lengthMeters; this.grip=grip; this.wetness=wetness; this.difficulty=difficulty;
        }
        public double centerX(double theta) { return radiusX * Math.sin(theta); }
        public double centerZ(double theta) { return radiusZ * Math.cos(theta); }
        public double angleAt(double x, double z) { return Math.atan2(x / radiusX, z / radiusZ); }
        public double distanceFromCenter(double x, double z) {
            double a=angleAt(x,z); double dx=x-centerX(a); double dz=z-centerZ(a);
            return Math.sqrt(dx*dx+dz*dz);
        }
        public boolean isOnRoad(double x, double z) { return distanceFromCenter(x,z) <= roadWidth * 0.5; }
    }
    private static final List<Track> ALL = Arrays.asList(
            new Track("harbor-gp", "Harbor GP", "Port Azure", "Coastal Grand Prix", 110, 150, 18, 820, 1.00, 0.0, 2),
            new Track("mountain-ring", "Mountain Ring", "Alpine Ridge", "Technical uphill loop", 96, 142, 15, 765, 0.96, 0.08, 4),
            new Track("drift-dock", "Drift Dock", "East Works", "Open drift arena", 84, 112, 22, 660, 0.92, 0.0, 1)
    );
    private TrackCatalog() { }
    public static List<Track> all() { return ALL; }
    public static Track find(String id) { for (Track t : ALL) if (t.id.equals(id)) return t; return ALL.get(0); }
    public static Track next(Track current) { int i=ALL.indexOf(current); return ALL.get((i+1)%ALL.size()); }
}
