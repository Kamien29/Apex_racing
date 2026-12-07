package com.apex.racing.career;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import java.util.HashSet;
import java.util.Set;

/** Local-first career save. Online data is reconciled through the API after sign-in. */
public final class CareerProgress {
    private final Preferences prefs;
    private final Set<String> unlocked = new HashSet<>();
    public String driverName;
    public String selectedCarId;
    public String selectedTrackId;
    public int xp;
    public int credits;
    public int tutorialStep;
    public int racesCompleted;
    public int driftScoreBest;
    public long bestLapMs;

    public CareerProgress() {
        prefs = Gdx.app.getPreferences("apex-racing-career-v1");
        driverName = prefs.getString("driverName", "New Driver");
        selectedCarId = prefs.getString("selectedCarId", "club-rwd");
        selectedTrackId = prefs.getString("selectedTrackId", "harbor-gp");
        xp = prefs.getInteger("xp", 0);
        credits = prefs.getInteger("credits", 5000);
        tutorialStep = prefs.getInteger("tutorialStep", 0);
        racesCompleted = prefs.getInteger("racesCompleted", 0);
        driftScoreBest = prefs.getInteger("driftScoreBest", 0);
        bestLapMs = prefs.getLong("bestLapMs", 0L);
        for (String id : prefs.getString("unlockedCars", "club-rwd").split(",")) if (!id.trim().isEmpty()) unlocked.add(id.trim());
        unlocked.add("club-rwd");
    }
    public boolean isUnlocked(String carId) { return unlocked.contains(carId); }
    public Set<String> getUnlockedCars() { return new HashSet<>(unlocked); }
    public boolean canUnlock(CarCatalog.Car car) {
        return !isUnlocked(car.id) && xp >= car.requiredXp && credits >= car.priceCredits
                && (car.requiredCarId == null || isUnlocked(car.requiredCarId));
    }
    public boolean unlockLocal(CarCatalog.Car car) {
        if (!canUnlock(car)) return false;
        credits -= car.priceCredits;
        unlocked.add(car.id);
        save();
        return true;
    }
    public void selectCar(String id) { if (isUnlocked(id)) { selectedCarId=id; save(); } }
    public void selectTrack(String id) { selectedTrackId=id; save(); }
    public void awardRace(long lapMs, int driftScore) {
        racesCompleted++;
        xp += 120;
        credits += 650;
        driftScoreBest = Math.max(driftScoreBest, driftScore);
        if (lapMs > 0 && (bestLapMs == 0 || lapMs < bestLapMs)) bestLapMs=lapMs;
        save();
    }
    public void setDriverName(String value) {
        if (value != null && value.trim().length() >= 3 && value.trim().length() <= 18) {
            driverName=value.trim(); save();
        }
    }
    public void setTutorialStep(int step) { tutorialStep=Math.max(tutorialStep, step); save(); }
    public void syncProfile(int newXp, int newCredits, String name) {
        xp=Math.max(xp,newXp); credits=Math.max(credits,newCredits);
        if (name != null && !name.isEmpty()) driverName=name;
        save();
    }
    public void mergeUnlocked(Set<String> remote) { if (remote != null) unlocked.addAll(remote); save(); }
    public void save() {
        prefs.putString("driverName",driverName);
        prefs.putString("selectedCarId",selectedCarId);
        prefs.putString("selectedTrackId",selectedTrackId);
        prefs.putInteger("xp",xp); prefs.putInteger("credits",credits);
        prefs.putInteger("tutorialStep",tutorialStep); prefs.putInteger("racesCompleted",racesCompleted);
        prefs.putInteger("driftScoreBest",driftScoreBest); prefs.putLong("bestLapMs",bestLapMs);
        StringBuilder ids=new StringBuilder();
        for (String id : unlocked) { if (ids.length()>0) ids.append(','); ids.append(id); }
        prefs.putString("unlockedCars",ids.toString());
        prefs.flush();
    }
}
