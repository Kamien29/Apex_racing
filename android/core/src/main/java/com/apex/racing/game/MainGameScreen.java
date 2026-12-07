package com.apex.racing.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.apex.racing.career.CarCatalog;
import com.apex.racing.network.ApiClient;
import com.apex.racing.physics.DriftScoring;
import com.apex.racing.physics.VehiclePhysics;
import com.apex.racing.tracks.TrackCatalog;
import java.util.ArrayList;
import java.util.List;

/** Main menu, career hub, online screens, driving school and 3D time-attack session. */
public final class MainGameScreen extends ScreenAdapter {
    private enum Page { HOME, GARAGE, PROFILE, LEADERBOARD, TUTORIAL, SETUP, RACE }
    private static final float UI_W=1280f, UI_H=720f;
    private final ApexRacingGame app;
    private final SpriteBatch batch=new SpriteBatch();
    private final ShapeRenderer shapes=new ShapeRenderer();
    private final BitmapFont font=new BitmapFont();
    private final OrthographicCamera uiCamera=new OrthographicCamera();
    private final FitViewport viewport=new FitViewport(UI_W,UI_H,uiCamera);
    private final List<UiButton> buttons=new ArrayList<>();
    private final DriftScoring driftScoring=new DriftScoring();
    private final VehiclePhysics.Environment environment=new VehiclePhysics.Environment();
    private final VehiclePhysics.Controls playerControls=new VehiclePhysics.Controls();
    private Page page=Page.HOME;
    private TrackWorld world;
    private TrackCatalog.Track selectedTrack;
    private int selectedCarIndex;
    private int lessonIndex;
    private String status="Witamy na torze. Wybierz samochód i ruszaj.";
    private float statusTime=5f;
    private boolean loading;
    private boolean paused;
    private boolean raceFinished;
    private boolean lapUploaded;
    private String leaderboardText="Połącz się z API, aby pobrać wyniki online.";
    private String profileText="Profil lokalny";
    private double accumulator;
    private long lapStartNanos;
    private long bestLapMs;
    private long lastLapMs;
    private long raceStartNanos;
    private int currentLap=1;
    private int completedLaps;
    private double progressAngle;
    private double previousTrackAngle;
    private long raceDriftScore;
    private boolean driftMode;
    private boolean setupAbs=true, setupTcs=true, setupStability=false;
    private VehiclePhysics.Compound selectedCompound=VehiclePhysics.Compound.SPORT;
    private int steeringPointer=-1, throttlePointer=-1, brakePointer=-1, handbrakePointer=-1;
    private double touchSteer;
    private boolean touchThrottle, touchBrake, touchHandbrake;
    private int pendingGearChange;
    private int pageScroll;
    private String onlineName="";
    private long sessionRewardXp;
    private long sessionRewardCredits;

    private static final String[] LESSON_TITLES={
            "01 / Controls & weight transfer", "02 / Braking markers", "03 / Racing line", 
            "04 / Trail braking", "05 / Drift initiation", "06 / Counter-steer & throttle"
    };
    private static final String[] LESSON_TEXT={
            "Płynnie zwiększaj gaz. Nagłe odjęcie i dodanie obciążenia zmienia docisk kół. Hamowanie przenosi nacisk na oś przednią, przyspieszanie na tylną.",
            "Hamuj przed wejściem w zakręt. Zacznij od punktu referencyjnego, a następnie przesuwaj go później, zachowując margines bezpieczeństwa.",
            "Ustaw auto po zewnętrznej, traf w apex i otwieraj kierownicę na wyjściu. Nie ścinaj tarki, jeżeli wypycha cię poza limit toru.",
            "Stopniowo zwalniaj pedał hamulca podczas skręcania. Trail braking pomaga obracać samochód, ale zbyt duże hamowanie przeciąży przednie opony.",
            "Drift rozpocznij transferem masy lub krótkim hamulcem ręcznym. Utrzymuj kąt gazem, nie samym skrętem kół.",
            "Gdy tył wyprzedza przód, skręć w kierunku poślizgu i moduluj gaz. Małe korekty są szybsze niż gwałtowne ruchy kierownicą."
    };

    public MainGameScreen(ApexRacingGame app) {
        this.app=app;
        selectedTrack=TrackCatalog.find(app.career.selectedTrackId);
        for(int i=0;i<CarCatalog.all().size();i++) if(CarCatalog.all().get(i).id.equals(app.career.selectedCarId)) selectedCarIndex=i;
        font.getData().setScale(1.13f);
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override public boolean touchDown(int screenX,int screenY,int pointer,int button) {
                Vector2 p=viewport.unproject(new Vector2(screenX,screenY));
                if(page==Page.RACE) {
                    if(p.x>UI_W-170 && p.y>UI_H-105) { paused=!paused; return true; }
                    if(raceFinished) { clickButton(p.x,p.y); return true; }
                    if(p.y<172 && p.x<330) { steeringPointer=pointer; touchSteer=p.x<165?-1.0:1.0; return true; }
                    if(p.y<172 && p.x>UI_W*0.85f) { throttlePointer=pointer; touchThrottle=true; return true; }
                    if(p.y<172 && p.x>UI_W*0.74f && p.x<=UI_W*0.85f) { brakePointer=pointer; touchBrake=true; return true; }
                    if(p.y<172 && p.x>UI_W*0.62f && p.x<=UI_W*0.74f) { handbrakePointer=pointer; touchHandbrake=true; return true; }
                }
                clickButton(p.x,p.y); return true;
            }
            @Override public boolean touchDragged(int screenX,int screenY,int pointer) {
                if(page==Page.RACE && pointer==steeringPointer) {
                    Vector2 p=viewport.unproject(new Vector2(screenX,screenY));
                    touchSteer=VehiclePhysics.clamp((p.x-165.0)/130.0,-1.0,1.0);
                }
                return true;
            }
            @Override public boolean touchUp(int screenX,int screenY,int pointer,int button) {
                if(pointer==steeringPointer){steeringPointer=-1;touchSteer=0;}
                if(pointer==throttlePointer){throttlePointer=-1;touchThrottle=false;}
                if(pointer==brakePointer){brakePointer=-1;touchBrake=false;}
                if(pointer==handbrakePointer){handbrakePointer=-1;touchHandbrake=false;}
                return true;
            }
            @Override public boolean keyDown(int keycode) {
                if(keycode==Input.Keys.ESCAPE || keycode==Input.Keys.BACK) {
                    if(page==Page.RACE) paused=!paused; else page=Page.HOME;
                    return true;
                }
                if(page==Page.RACE && !raceFinished) {
                    if(keycode==Input.Keys.SPACE) touchHandbrake=true;
                    if(keycode==Input.Keys.E) pendingGearChange=1;
                    if(keycode==Input.Keys.Q) pendingGearChange=-1;
                }
                return false;
            }
            @Override public boolean keyUp(int keycode) {
                if(keycode==Input.Keys.SPACE) touchHandbrake=false;
                return false;
            }
        });
    }

    @Override public void render(float delta) {
        float dt=Math.min(delta,0.05f);
        if(statusTime>0) statusTime-=dt;
        if(page==Page.RACE) renderRace(dt); else renderMenu();
    }

    private void renderMenu() {
        Gdx.gl.glClearColor(0.035f,0.045f,0.06f,1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);
        viewport.apply();
        batch.setProjectionMatrix(uiCamera.combined); shapes.setProjectionMatrix(uiCamera.combined);
        buttons.clear();
        drawPanel(28,28,UI_W-56,UI_H-56,0.055f,0.07f,0.09f,0.97f);
        drawTopBar();
        switch(page) {
            case HOME: drawHome(); break;
            case GARAGE: drawGarage(); break;
            case PROFILE: drawProfile(); break;
            case LEADERBOARD: drawLeaderboard(); break;
            case TUTORIAL: drawTutorial(); break;
            case SETUP: drawSetup(); break;
            default: drawHome(); break;
        }
        if(statusTime>0) drawStatus(status);
    }

    private void drawTopBar() {
        batch.begin();
        font.setColor(0.96f,0.97f,1f,1f);
        font.getData().setScale(1.6f); font.draw(batch,"APEX RACING",58,UI_H-55);
        font.getData().setScale(0.82f); font.setColor(0.44f,0.76f,0.92f,1f);
        font.draw(batch,"MOBILE SIM / JAVA EDITION",60,UI_H-78);
        font.setColor(0.84f,0.88f,0.92f,1f);
        font.draw(batch,app.career.driverName+"   •   LVL "+(1+app.career.xp/1000)+"   •   "+app.career.credits+" CR",UI_W-450,UI_H-52);
        font.draw(batch,app.api.isSignedIn()?"ONLINE PROFILE CONNECTED":"LOCAL PROFILE",UI_W-450,UI_H-75);
        font.getData().setScale(1.13f);
        batch.end();
    }

    private void drawHome() {
        batch.begin();
        font.getData().setScale(2.4f); font.setColor(1f,1f,1f,1f);
        font.draw(batch,"DRIVE THE LIMIT.",72,UI_H-160);
        font.getData().setScale(1.0f); font.setColor(0.60f,0.70f,0.78f,1f);
        font.draw(batch,"Four-wheel vehicle dynamics • drift scoring • driver progression",76,UI_H-193);
        font.draw(batch,"WYBRANY TOR: "+selectedTrack.name+"   |   AUTO: "+CarCatalog.find(app.career.selectedCarId).name,76,UI_H-226);
        font.draw(batch,"Najlepsze okrążenie lokalne: "+formatTime(app.career.bestLapMs)+"     Wyścigi: "+app.career.racesCompleted,76,UI_H-252);
        batch.end();
        button("TIME ATTACK / START RACE",76,UI_H-340,360,62,()->startRace(),true);
        button("GARAGE + CAR UNLOCK TREE",76,UI_H-420,360,62,()->{page=Page.GARAGE;pageScroll=0;},true);
        button("DRIVER PROFILE",76,UI_H-500,360,62,()->{page=Page.PROFILE;fetchProfile();},true);
        button("ONLINE LAP LEADERBOARD",472,UI_H-340,360,62,()->{page=Page.LEADERBOARD;fetchLeaderboard();},true);
        button("DRIVING SCHOOL / TUTORIAL",472,UI_H-420,360,62,()->{lessonIndex=Math.min(LESSON_TITLES.length-1,app.career.tutorialStep);page=Page.TUTORIAL;},true);
        button("CAR SETUP / ASSISTS",472,UI_H-500,360,62,()->page=Page.SETUP,true);
        button("NEXT TRACK  →",900,UI_H-340,290,62,()->{selectedTrack=TrackCatalog.next(selectedTrack);app.career.selectTrack(selectedTrack.id);},true);
        button("CONNECT ONLINE DRIVER",900,UI_H-420,290,62,()->connectGuest(),true);
        batch.begin(); font.getData().setScale(0.86f); font.setColor(0.58f,0.65f,0.72f,1f);
        font.draw(batch,"WASD / strzałki: jazda • Q/E: biegi • SPACE: ręczny • SHIFT: ERS",900,UI_H-475);
        font.draw(batch,"W trybie dotykowym używaj przycisków na ekranie.",900,UI_H-498);
        font.draw(batch,"Fizyka: "+VehiclePhysics.PHYSICS_VERSION,900,UI_H-521);
        font.getData().setScale(1.13f); batch.end();
    }

    private void drawGarage() {
        CarCatalog.Car car=CarCatalog.all().get(selectedCarIndex);
        batch.begin(); font.setColor(1f,1f,1f,1f); font.getData().setScale(1.8f); font.draw(batch,"GARAGE / UNLOCK TREE",74,UI_H-135);
        font.getData().setScale(0.93f); font.setColor(0.62f,0.70f,0.78f,1f);
        font.draw(batch,"Odblokowuj kolejne klasy samochodów, zdobywając XP i kredyty na torze.",76,UI_H-166);
        batch.end();
        List<CarCatalog.Car> cars=CarCatalog.all();
        for(int i=0;i<cars.size();i++) {
            CarCatalog.Car item=cars.get(i); float y=UI_H-250-i*57+pageScroll;
            if(y<95||y>UI_H-185) continue;
            boolean unlocked=app.career.isUnlocked(item.id);
            boolean can=app.career.canUnlock(item);
            drawCard(76,y-35,560,47,unlocked?0.12f:0.08f,unlocked?0.25f:0.12f,unlocked?0.18f:0.15f);
            batch.begin(); font.getData().setScale(0.95f); font.setColor(1f,1f,1f,1f);
            font.draw(batch,(unlocked?"✓ ":"○ ")+item.name+"   /   "+item.category,92,y-5);
            font.getData().setScale(0.72f); font.setColor(0.67f,0.74f,0.8f,1f);
            font.draw(batch,item.priceCredits+" CR  •  "+item.requiredXp+" XP  •  prerequisite: "+(item.requiredCarId==null?"STARTER":item.requiredCarId),92,y-25);
            batch.end();
            final int idx=i;
            button("VIEW",548,y-31,76,36,()->selectedCarIndex=idx,true);
        }
        drawCard(680,UI_H-515,520,325,0.09f,0.12f,0.16f);
        CarCatalog.Car selected=car;
        batch.begin(); font.setColor(1,1,1,1); font.getData().setScale(1.55f); font.draw(batch,selected.name,710,UI_H-225);
        font.getData().setScale(0.9f); font.setColor(0.62f,0.73f,0.82f,1f);
        font.draw(batch,selected.description,710,UI_H-255);
        font.setColor(0.91f,0.93f,0.96f,1f);
        font.draw(batch,"Mass: "+Math.round(selected.spec.massKg)+" kg",710,UI_H-310);
        font.draw(batch,"Torque: "+Math.round(selected.spec.peakTorqueNm)+" Nm",710,UI_H-340);
        font.draw(batch,"Drive: "+selected.spec.driveLayout+"",710,UI_H-370);
        font.draw(batch,"Tyre μ: "+String.format(java.util.Locale.US,"%.2f",selected.spec.baseTireMu),710,UI_H-400);
        font.draw(batch,"Aero CdA: "+String.format(java.util.Locale.US,"%.2f",selected.spec.cdA),710,UI_H-430);
        font.setColor(app.career.isUnlocked(selected.id)?new com.badlogic.gdx.graphics.Color(0.40f,0.90f,0.55f,1f):new com.badlogic.gdx.graphics.Color(1f,0.76f,0.28f,1f));
        font.draw(batch,app.career.isUnlocked(selected.id)?"UNLOCKED":"LOCKED • "+selected.priceCredits+" CR / "+selected.requiredXp+" XP",710,UI_H-470);
        font.getData().setScale(1.13f); batch.end();
        if(app.career.isUnlocked(selected.id)) {
            button("SELECT CAR",710,100,220,54,()->{app.career.selectCar(selected.id);status="Wybrano: "+selected.name;statusTime=3;},true);
        } else {
            button("UNLOCK CAR",710,100,220,54,()->unlockSelected(selected),app.career.canUnlock(selected));
        }
        button("BACK TO HUB",980,100,220,54,()->page=Page.HOME,true);
        button("↑",600,UI_H-230,45,38,()->pageScroll=Math.min(0,pageScroll+55),true);
        button("↓",600,102,45,38,()->pageScroll=Math.max(-260,pageScroll-55),true);
    }

    private void drawProfile() {
        batch.begin(); font.getData().setScale(1.8f); font.setColor(1,1,1,1); font.draw(batch,"DRIVER PROFILE",76,UI_H-145);
        font.getData().setScale(1.0f); font.setColor(0.70f,0.78f,0.85f,1f);
        font.draw(batch,"Twoje postępy, statystyki i tożsamość w rankingu online.",78,UI_H-180);
        font.setColor(0.96f,0.96f,0.98f,1f);
        font.draw(batch,"DRIVER TAG: "+app.career.driverName,90,UI_H-245);
        font.draw(batch,"LEVEL: "+(1+app.career.xp/1000)+"     XP: "+app.career.xp,90,UI_H-285);
        font.draw(batch,"CREDITS: "+app.career.credits,90,UI_H-325);
        font.draw(batch,"RACES COMPLETED: "+app.career.racesCompleted,90,UI_H-365);
        font.draw(batch,"BEST LAP: "+formatTime(app.career.bestLapMs),90,UI_H-405);
        font.draw(batch,"BEST DRIFT SCORE: "+app.career.driftScoreBest,90,UI_H-445);
        font.setColor(app.api.isSignedIn()?new com.badlogic.gdx.graphics.Color(0.35f,0.92f,0.56f,1f):new com.badlogic.gdx.graphics.Color(1f,0.72f,0.24f,1f));
        font.draw(batch,app.api.isSignedIn()?"ONLINE: CONNECTED":"ONLINE: NOT CONNECTED",90,UI_H-505);
        font.getData().setScale(0.86f); font.setColor(0.57f,0.66f,0.75f,1f);
        font.draw(batch,"Gość online zapisuje token na tym urządzeniu. Dodaj konto zewnętrzne przed zmianą telefonu.",90,UI_H-545);
        font.getData().setScale(1.13f); batch.end();
        button("CREATE GUEST DRIVER",760,UI_H-260,360,48,()->connectGuest(),true);
        button("REGISTER E-MAIL ACCOUNT",760,UI_H-322,360,48,()->registerAccount(),true);
        button("SIGN IN",760,UI_H-384,360,48,()->loginAccount(),true);
        button("RENAME DRIVER",760,UI_H-446,360,48,()->renameDriver(),true);
        button(app.api.isSignedIn()?"SIGN OUT":"REFRESH PROFILE",760,UI_H-508,360,48,()->{if(app.api.isSignedIn())app.api.signOut();else fetchProfile();},true);
        button("BACK",76,82,190,50,()->page=Page.HOME,true);
    }

    private void drawLeaderboard() {
        batch.begin(); font.getData().setScale(1.8f); font.setColor(1,1,1,1); font.draw(batch,"ONLINE LAP TIMES",76,UI_H-145);
        font.getData().setScale(1f); font.setColor(0.64f,0.72f,0.80f,1f);
        font.draw(batch,"TOR: "+selectedTrack.name+"   •   Global personal bests",78,UI_H-180);
        font.setColor(0.94f,0.95f,0.97f,1f);
        String[] lines=leaderboardText.split("\\n");
        for(int i=0;i<Math.min(lines.length,18);i++) font.draw(batch,lines[i],90,UI_H-238-i*27);
        font.getData().setScale(1.13f); batch.end();
        button("PREVIOUS TRACK",780,UI_H-290,210,48,()->{selectedTrack=TrackCatalog.all().get((TrackCatalog.all().indexOf(selectedTrack)+TrackCatalog.all().size()-1)%TrackCatalog.all().size());fetchLeaderboard();},true);
        button("NEXT TRACK",1000,UI_H-290,190,48,()->{selectedTrack=TrackCatalog.next(selectedTrack);fetchLeaderboard();},true);
        button("REFRESH",780,UI_H-365,410,48,()->fetchLeaderboard(),true);
        button("BACK",76,82,190,50,()->page=Page.HOME,true);
    }

    private void drawTutorial() {
        int idx=Math.min(lessonIndex,LESSON_TITLES.length-1);
        batch.begin(); font.getData().setScale(1.8f); font.setColor(1,1,1,1); font.draw(batch,"DRIVING SCHOOL",76,UI_H-145);
        font.getData().setScale(1.0f); font.setColor(0.65f,0.74f,0.82f,1f);
        font.draw(batch,"Lekcje prowadzenia: od kontroli masy po stabilny drift.",78,UI_H-180);
        font.setColor(0.97f,0.97f,0.99f,1f); font.getData().setScale(1.5f);
        font.draw(batch,LESSON_TITLES[idx],92,UI_H-265);
        font.getData().setScale(1.03f); font.setColor(0.80f,0.85f,0.90f,1f);
        wrapText(LESSON_TEXT[idx],92,UI_H-315,1050,42);
        font.setColor(0.44f,0.78f,0.93f,1f); font.draw(batch,"POSTĘP: "+app.career.tutorialStep+" / "+LESSON_TITLES.length,92,UI_H-495);
        font.getData().setScale(1.13f); batch.end();
        button("PREVIOUS",92,100,220,54,()->lessonIndex=Math.max(0,lessonIndex-1),true);
        button("COMPLETE LESSON",420,100,300,54,()->completeLesson(idx),true);
        button("NEXT LESSON",820,100,220,54,()->lessonIndex=Math.min(LESSON_TITLES.length-1,lessonIndex+1),true);
        button("BACK",1060,100,140,54,()->page=Page.HOME,true);
    }

    private void drawSetup() {
        batch.begin(); font.getData().setScale(1.8f); font.setColor(1,1,1,1); font.draw(batch,"VEHICLE SETUP",76,UI_H-145);
        font.getData().setScale(1.0f); font.setColor(0.72f,0.80f,0.87f,1f);
        font.draw(batch,"Asysty i ustawienia wpływają na zachowanie auta. Tryb drift nie wyłącza modelu opon.",80,UI_H-180);
        font.setColor(1,1,1,1);
        font.draw(batch,"ABS: "+setupAbs,100,UI_H-250);
        font.draw(batch,"TRACTION CONTROL: "+setupTcs,100,UI_H-300);
        font.draw(batch,"STABILITY CONTROL: "+setupStability,100,UI_H-350);
        font.draw(batch,"TYRE COMPOUND: "+selectedCompound,100,UI_H-400);
        font.draw(batch,"DRIFT SCORING MODE: "+(driftMode?"ON":"OFF"),100,UI_H-450);
        font.getData().setScale(1.13f); batch.end();
        button("TOGGLE ABS",720,UI_H-270,340,50,()->setupAbs=!setupAbs,true);
        button("TOGGLE TCS",720,UI_H-335,340,50,()->setupTcs=!setupTcs,true);
        button("TOGGLE STABILITY",720,UI_H-400,340,50,()->setupStability=!setupStability,true);
        button("CHANGE COMPOUND",720,UI_H-465,340,50,()->{VehiclePhysics.Compound[] all=VehiclePhysics.Compound.values();selectedCompound=all[(selectedCompound.ordinal()+1)%all.length];},true);
        button("TOGGLE DRIFT MODE",720,UI_H-530,340,50,()->driftMode=!driftMode,true);
        button("BACK",76,82,190,50,()->page=Page.HOME,true);
    }

    private void renderRace(float dt) {
        if(world==null) { startRace(); return; }
        Gdx.gl.glClearColor(0.36f,0.57f,0.70f,1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT|GL20.GL_DEPTH_BUFFER_BIT);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glEnable(GL20.GL_CULL_FACE);
        if(!paused && !raceFinished) updateRace(dt);
        world.render(dt);
        viewport.apply();
        drawRaceHud();
        if(paused && !raceFinished) drawPauseOverlay();
        if(raceFinished) drawResultsOverlay();
    }

    private void startRace() {
        if(world!=null){world.dispose();world=null;}
        CarCatalog.Car car=CarCatalog.find(app.career.selectedCarId);
        selectedTrack=TrackCatalog.find(app.career.selectedTrackId);
        world=new TrackWorld(selectedTrack,car);
        world.player.setup.compound=selectedCompound;
        world.player.setup.abs=setupAbs; world.player.setup.tractionControl=setupTcs; world.player.setup.stabilityControl=setupStability;
        world.player.setup.differentialLock=car.spec.driveLayout==com.apex.racing.physics.VehicleSpec.DriveLayout.RWD?0.72:0.48;
        environment.wetness=selectedTrack.wetness; environment.surfaceGrip=selectedTrack.grip;
        environment.ambientTempC=21; environment.roadTempC=27;
        for(TrackWorld.Racer r:world.opponents) r.setup.compound=selectedTrack.wetness>0.45?VehiclePhysics.Compound.WET:VehiclePhysics.Compound.SEMI_SLICK;
        currentLap=1; completedLaps=0; bestLapMs=0; lastLapMs=0; progressAngle=0;
        previousTrackAngle=0; raceStartNanos=System.nanoTime(); lapStartNanos=raceStartNanos;
        raceDriftScore=0; driftScoring.reset(); accumulator=0; paused=false; raceFinished=false; lapUploaded=false;
        touchSteer=0;touchThrottle=false;touchBrake=false;touchHandbrake=false;
        page=Page.RACE;
    }

    private void updateRace(float dt) {
        VehiclePhysics.State ps=world.player.state;
        playerControls.throttle=Math.max(touchThrottle?1:0,(Gdx.input.isKeyPressed(Input.Keys.W)||Gdx.input.isKeyPressed(Input.Keys.UP))?1:0);
        playerControls.brake=Math.max(touchBrake?1:0,(Gdx.input.isKeyPressed(Input.Keys.S)||Gdx.input.isKeyPressed(Input.Keys.DOWN))?1:0);
        double keySteer=(Gdx.input.isKeyPressed(Input.Keys.D)||Gdx.input.isKeyPressed(Input.Keys.RIGHT)?1:0)
                -(Gdx.input.isKeyPressed(Input.Keys.A)||Gdx.input.isKeyPressed(Input.Keys.LEFT)?1:0);
        playerControls.steer=touchSteer!=0?touchSteer:keySteer;
        playerControls.handbrake=touchHandbrake||Gdx.input.isKeyPressed(Input.Keys.SPACE);
        playerControls.boost=Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)||Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
        double fixed=VehiclePhysics.FIXED_STEP;
        accumulator+=Math.min(dt,0.05);
        int steps=0;
        while(accumulator>=fixed && steps<8 && !raceFinished) {
            updatePhysicsStep(fixed);
            accumulator-=fixed; steps++;
        }
        if(steps>=8) accumulator=0;
        driftScoring.update(ps,fixed*steps,driftMode);
        raceDriftScore=driftScoring.getTotalScore();
        if(statusTime>0) statusTime-=dt;
    }

    private void updatePhysicsStep(double dt) {
        TrackCatalog.Track track=selectedTrack;
        VehiclePhysics.State player=world.player.state;
        double playerOffset=track.distanceFromCenter(player.x,player.z);
        player.offTrack=playerOffset>track.roadWidth*0.5;
        environment.surfaceGrip=track.grip*(player.offTrack?0.42:1.0);
        world.player.setup.compound=selectedCompound;
        playerControls.gearChange=pendingGearChange;
        VehiclePhysics.step(player,playerControls,world.player.spec,world.player.setup,environment,dt);
        playerControls.gearChange=0; pendingGearChange=0;
        for(TrackWorld.Racer ai:world.opponents) {
            double offset=track.distanceFromCenter(ai.state.x,ai.state.z);
            ai.state.offTrack=offset>track.roadWidth*0.5;
            VehiclePhysics.Environment aiEnv=ai.environment;
            aiEnv.wetness=track.wetness; aiEnv.surfaceGrip=track.grip*(ai.state.offTrack?0.48:1.0);
            aiEnv.ambientTempC=environment.ambientTempC;
            aiEnv.roadTempC=environment.roadTempC;
            AiDriver.calculate(ai,track,dt,track.wetness);
            VehiclePhysics.step(ai.state,ai.controls,ai.spec,ai.setup,aiEnv,dt);
        }
        resolveCollisions();
        updateLapProgress();
        world.updateVisuals(dt);
    }

    private void resolveCollisions() {
        VehiclePhysics.State player=world.player.state;
        for(TrackWorld.Racer ai:world.opponents) {
            VehiclePhysics.State other=ai.state;
            double dx=player.x-other.x, dz=player.z-other.z;
            double d2=dx*dx+dz*dz;
            if(d2<7.2 && d2>0.0001) {
                double d=Math.sqrt(d2), nx=dx/d, nz=dz/d;
                double overlap=(2.7-d)*0.5;
                player.x+=nx*overlap; player.z+=nz*overlap;
                other.x-=nx*overlap; other.z-=nz*overlap;
                player.vx*=0.91; other.vx*=0.94;
                double impact=Math.abs(player.vx-other.vx);
                if(impact>3.2) {
                    player.damage=VehiclePhysics.clamp(player.damage+(impact-3.2)*0.0016,0,1);
                    other.damage=VehiclePhysics.clamp(other.damage+(impact-3.2)*0.0010,0,1);
                }
            }
        }
    }

    private void updateLapProgress() {
        VehiclePhysics.State p=world.player.state;
        double angle=selectedTrack.angleAt(p.x,p.z);
        double delta=angle-previousTrackAngle;
        while(delta>Math.PI)delta-=Math.PI*2;
        while(delta<-Math.PI)delta+=Math.PI*2;
        previousTrackAngle=angle;
        if(delta>0)progressAngle+=delta;
        if(progressAngle>=Math.PI*2.0) {
            progressAngle-=Math.PI*2.0;
            long now=System.nanoTime();
            lastLapMs=(now-lapStartNanos)/1_000_000L;
            if(bestLapMs==0||lastLapMs<bestLapMs)bestLapMs=lastLapMs;
            completedLaps++;
            status="OKRĄŻENIE "+completedLaps+" • "+formatTime(lastLapMs);
            statusTime=3.0f;
            if(completedLaps>=3)finishRace();
            else { currentLap=completedLaps+1; lapStartNanos=now; }
        }
    }

    private void finishRace() {
        if(raceFinished)return;
        raceFinished=true; paused=true;
        app.career.awardRace(bestLapMs,(int)Math.min(Integer.MAX_VALUE,raceDriftScore));
        sessionRewardXp=120; sessionRewardCredits=650;
        if(!lapUploaded && bestLapMs>0) {
            lapUploaded=true;
            app.api.submitLap(selectedTrack.id,world.player.carId,bestLapMs,raceDriftScore,result->{
                if(result.ok) {
                    JsonValue root=result.json();
                    if(root.has("xp"))app.career.syncProfile(root.getInt("xp",app.career.xp),root.getInt("credits",app.career.credits),null);
                    status="REKORD WYSŁANY DO RANKINGU ONLINE";statusTime=5;
                } else { status="Wynik zapisany lokalnie. "+(result.error==null?"Zaloguj się, aby wysłać online.":result.error);statusTime=6; }
            });
        }
    }

    private void drawRaceHud() {
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        buttons.clear();
        batch.setProjectionMatrix(uiCamera.combined);
        shapes.setProjectionMatrix(uiCamera.combined);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.015f,0.025f,0.035f,0.72f); shapes.rect(20,UI_H-112,430,92);
        shapes.rect(UI_W-315,UI_H-112,295,92);
        shapes.rect(20,18,UI_W-40,142);
        shapes.setColor(0.05f,0.08f,0.10f,0.90f); shapes.rect(20,18,330,142);
        shapes.end();
        VehiclePhysics.State p=world.player.state;
        batch.setProjectionMatrix(uiCamera.combined); batch.begin();
        font.getData().setScale(1.25f);font.setColor(1,1,1,1);
        font.draw(batch,"LAP "+Math.min(currentLap,3)+" / 3",42,UI_H-48);
        font.getData().setScale(2.0f);font.draw(batch,String.format(java.util.Locale.US,"%03d km/h",Math.round(p.speedKph())),42,UI_H-88);
        font.getData().setScale(0.93f);font.setColor(0.58f,0.83f,0.96f,1f);
        font.draw(batch,"GEAR "+p.gear+"   RPM "+Math.round(p.rpm),230,UI_H-50);
        font.draw(batch,"BEST "+formatTime(bestLapMs)+"   LAST "+formatTime(lastLapMs),230,UI_H-82);
        font.setColor(0.92f,0.95f,0.98f,1f);
        font.draw(batch,"TYRE "+Math.round(p.tireTempC)+"°C   BRAKE "+Math.round(p.brakeTempC)+"°C",UI_W-294,UI_H-48);
        font.draw(batch,"ERS "+Math.round(p.ersPercent)+"%   WEAR "+Math.round(p.tireWear*100)+"%",UI_W-294,UI_H-82);
        font.draw(batch,"DRIFT "+raceDriftScore+"   x"+String.format(java.util.Locale.US,"%.1f",driftScoring.getMultiplier()),42,130);
        font.draw(batch,"SLIP "+String.format(java.util.Locale.US,"%.1f°",p.driftAngleDeg)+"   GY "+String.format(java.util.Locale.US,"%.2f",p.lateralAccel/VehiclePhysics.GRAVITY),42,101);
        font.draw(batch,(p.absActive?"ABS ACTIVE  ":"ABS  ")+(p.tcsActive?"TCS ACTIVE":"TCS"),42,70);
        font.setColor(p.offTrack?new com.badlogic.gdx.graphics.Color(1f,0.45f,0.26f,1f):new com.badlogic.gdx.graphics.Color(0.55f,0.9f,0.65f,1f));
        font.draw(batch,p.offTrack?"OFF TRACK":"TRACK LIMIT OK",42,42);
        if(statusTime>0){font.setColor(1f,0.86f,0.45f,1f);font.draw(batch,status,450,UI_H-135);}
        font.getData().setScale(1.13f);batch.end();
        button("PAUSE",UI_W-146,UI_H-100,112,48,()->paused=!paused,true);
        drawTouchControls();
    }

    private void drawTouchControls() {
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(0.06f,0.08f,0.10f,0.50f);
        shapes.circle(105,100,60); shapes.circle(230,100,60);
        shapes.circle(UI_W-115,100,65); shapes.circle(UI_W-265,100,58); shapes.circle(UI_W-405,100,48);
        shapes.end();
        batch.begin();font.getData().setScale(1.2f);font.setColor(1,1,1,0.88f);
        font.draw(batch,"◀",86,108);font.draw(batch,"▶",211,108);
        font.draw(batch,"GAS",UI_W-142,108);font.draw(batch,"BRAKE",UI_W-301,108);font.draw(batch,"HANDBRAKE",UI_W-451,108);
        font.getData().setScale(1.13f);batch.end();
    }

    private void drawPauseOverlay() {
        drawPanel(390,190,500,330,0.025f,0.035f,0.05f,0.96f);
        batch.begin();font.getData().setScale(1.9f);font.setColor(1,1,1,1);font.draw(batch,"PAUSED",560,470);font.getData().setScale(1.13f);batch.end();
        button("RESUME",470,360,340,56,()->paused=false,true);
        button("RESTART SESSION",470,285,340,56,()->startRace(),true);
        button("EXIT TO HUB",470,210,340,56,()->{page=Page.HOME;paused=false;if(world!=null){world.dispose();world=null;}},true);
    }

    private void drawResultsOverlay() {
        drawPanel(360,165,560,390,0.02f,0.03f,0.045f,0.97f);
        batch.begin();font.getData().setScale(1.9f);font.setColor(1,1,1,1);font.draw(batch,"SESSION COMPLETE",410,510);
        font.getData().setScale(1.05f);font.setColor(0.78f,0.84f,0.9f,1f);
        font.draw(batch,"TRACK: "+selectedTrack.name,415,450);
        font.draw(batch,"BEST LAP: "+formatTime(bestLapMs),415,415);
        font.draw(batch,"DRIFT SCORE: "+raceDriftScore,415,380);
        font.draw(batch,"REWARD: +"+sessionRewardXp+" XP  /  +"+sessionRewardCredits+" CR",415,345);
        font.draw(batch,app.api.isSignedIn()?"ONLINE SUBMISSION: "+(lapUploaded?"SENT / CHECKING":"SENDING") : "ONLINE SUBMISSION: SIGN IN TO SUBMIT",415,310);
        font.getData().setScale(1.13f);batch.end();
        button("RACE AGAIN",410,210,220,56,()->startRace(),true);
        button("GARAGE",650,210,220,56,()->{page=Page.GARAGE;if(world!=null){world.dispose();world=null;}},true);
    }

    private void connectGuest() {
        if(!app.api.isConfigured()){toast("Ustaw api_base_url i wdroż backend Vercel.");return;}
        if(app.accountUi!=null) {
            app.accountUi.promptName("Online driver tag",app.career.driverName,clean->createGuest(clean));
        } else {
            Gdx.input.getTextInput(new Input.TextInputListener(){
                @Override public void input(String text) { createGuest(text); }
                @Override public void canceled() { }
            },"Online driver tag",app.career.driverName,"3–18 characters");
        }
    }

    private void createGuest(String value) {
        String clean=value==null?"":value.trim();
        if(clean.length()<3||clean.length()>18){toast("Nick musi mieć 3–18 znaków.");return;}
        loading=true; app.api.createGuest(clean,result->{loading=false;if(result.ok){app.career.setDriverName(clean);status="Kierowca online utworzony.";statusTime=4;fetchProfile();}
            else toast(result.json().getString("error",result.error==null?"Nie udało się połączyć.":result.error));});
    }

    private void registerAccount() {
        if(!app.api.isConfigured()){toast("Najpierw skonfiguruj backend Vercel.");return;}
        if(app.accountUi==null){toast("Registration form is available in the Android build only.");return;}
        app.accountUi.promptRegister((email,username,password)->{
            loading=true; app.api.register(email,username,password,result->{loading=false;
                if(result.ok){app.career.setDriverName(username);status="Konto utworzone i zsynchronizowane.";statusTime=4;fetchProfile();}
                else toast(result.json().getString("error",result.error==null?"Registration failed":result.error));
            });
        });
    }

    private void loginAccount() {
        if(!app.api.isConfigured()){toast("Najpierw skonfiguruj backend Vercel.");return;}
        if(app.accountUi==null){toast("Login form is available in the Android build only.");return;}
        app.accountUi.promptLogin((email,password)->{
            loading=true; app.api.login(email,password,result->{loading=false;
                if(result.ok){status="Zalogowano do profilu kierowcy.";statusTime=4;fetchProfile();}
                else toast(result.json().getString("error",result.error==null?"Login failed":result.error));
            });
        });
    }

    private void renameDriver() {
        if(app.accountUi!=null) app.accountUi.promptName("Driver name",app.career.driverName,text->saveDriverName(text));
        else Gdx.input.getTextInput(new Input.TextInputListener(){
            @Override public void input(String text) { saveDriverName(text); }
            @Override public void canceled() { }
        },"Driver name",app.career.driverName,"3–18 znaków");
    }
    private void saveDriverName(String text) {
        app.career.setDriverName(text);
        if(app.api.isSignedIn())app.api.updateUsername(app.career.driverName,r->{if(!r.ok)toast("Nazwa zmieniona lokalnie; synchronizacja nie powiodła się.");});
    }

    private void fetchProfile() {
        if(!app.api.isSignedIn()){profileText="Profil lokalny";return;}
        app.api.fetchProfile(result->{
            if(result.ok){
                JsonValue root=result.json();JsonValue p=root.get("player");
                if(p!=null){app.career.syncProfile(p.getInt("xp",app.career.xp),p.getInt("credits",app.career.credits),p.getString("username",app.career.driverName));profileText="Profil online zsynchronizowany";}
                app.api.fetchCars(carsResult->{
                    if(carsResult.ok){JsonValue all=carsResult.json().get("cars");java.util.Set<String> ids=new java.util.HashSet<>();
                        if(all!=null)for(JsonValue item=all.child;item!=null;item=item.next)if(item.getBoolean("unlocked",false))ids.add(item.getString("id",""));
                        app.career.mergeUnlocked(ids);
                    }
                });
                app.api.fetchTutorialProgress(tutorialResult->{
                    if(tutorialResult.ok){
                        JsonValue progress=tutorialResult.json().get("progress"); int completed=0;
                        if(progress!=null)for(JsonValue item=progress.child;item!=null;item=item.next)
                            if(item.getInt("stars",0)>0)completed=Math.max(completed,parseLessonNumber(item.getString("lessonId","")));
                        app.career.setTutorialStep(completed);
                    }
                });
            } else toast("Nie udało się odświeżyć profilu.");
        });
    }

    private void fetchLeaderboard() {
        leaderboardText="Ładowanie wyników online...";
        app.api.fetchLeaderboard(selectedTrack.id,result->{
            if(!result.ok){leaderboardText=result.error!=null?result.error:"Brak połączenia z API. Sprawdź adres i wdrożenie.";return;}
            JsonValue root=result.json();JsonValue rows=root.get("rows");StringBuilder out=new StringBuilder("RANK   DRIVER                     CAR                 LAP TIME\n\n");
            if(rows==null||rows.size==0)out.append("Brak zatwierdzonych czasów. Ustaw rekord i wyślij pierwsze okrążenie!");
            else for(JsonValue row:rows)out.append(String.format(java.util.Locale.US,"%-5s  %-23s %-18s %s\n",row.getString("rank","-"),row.getString("username","Driver"),row.getString("carName","Car"),formatTime(row.getLong("lapTimeMs",0))));
            leaderboardText=out.toString();
        });
    }

    private void unlockSelected(CarCatalog.Car car) {
        if(!app.career.canUnlock(car)){toast("Brakuje XP, kredytów lub wcześniejszego auta.");return;}
        if(app.api.isSignedIn()&&app.api.isConfigured()) {
            loading=true; app.api.unlockCar(car.id,result->{loading=false;if(result.ok){app.career.unlockLocal(car);status="Odblokowano "+car.name;statusTime=4;fetchProfile();}
                else toast(result.json().getString("error",result.error==null?"Unlock rejected":result.error));});
        } else if(app.career.unlockLocal(car)) toast("Odblokowano lokalnie: "+car.name+". Online: po zalogowaniu.");
    }

    private int parseLessonNumber(String lessonId) {
        try { return Integer.parseInt(lessonId.substring("lesson-".length())); }
        catch (Exception ignored) { return 0; }
    }

    private void completeLesson(int idx) {
        int next=idx+1;app.career.setTutorialStep(next);
        String id="lesson-"+(idx+1);
        if(app.api.isSignedIn())app.api.saveTutorialProgress(id,3,r->{if(!r.ok)toast("Lekcja zapisana lokalnie.");});
        status="Lekcja ukończona: "+LESSON_TITLES[idx];statusTime=4;
        lessonIndex=Math.min(LESSON_TITLES.length-1,idx+1);
    }

    private void toast(String message) { status=message; statusTime=5; }

    private void drawStatus(String message) {
        drawPanel(30,35,UI_W-60,42,0.10f,0.14f,0.18f,0.88f);
        batch.begin();font.getData().setScale(0.86f);font.setColor(0.95f,0.85f,0.55f,1f);font.draw(batch,message,52,62);font.getData().setScale(1.13f);batch.end();
    }

    private void drawPanel(float x,float y,float w,float h,float r,float g,float b,float a) {
        shapes.begin(ShapeRenderer.ShapeType.Filled);shapes.setColor(r,g,b,a);shapes.rect(x,y,w,h);shapes.end();
        shapes.begin(ShapeRenderer.ShapeType.Line);shapes.setColor(0.20f,0.28f,0.34f,0.8f);shapes.rect(x,y,w,h);shapes.end();
    }
    private void drawCard(float x,float y,float w,float h,float r,float g,float b) {
        shapes.begin(ShapeRenderer.ShapeType.Filled);shapes.setColor(r,g,b,0.92f);shapes.rect(x,y,w,h);shapes.end();
    }
    private void button(String text,float x,float y,float w,float h,Runnable action,boolean enabled) {
        float r=enabled?0.10f:0.07f, g=enabled?0.28f:0.08f, b=enabled?0.38f:0.10f;
        shapes.begin(ShapeRenderer.ShapeType.Filled);shapes.setColor(r,g,b,0.96f);shapes.rect(x,y,w,h);shapes.end();
        shapes.begin(ShapeRenderer.ShapeType.Line);shapes.setColor(enabled?0.26f:0.18f,enabled?0.51f:0.18f,enabled?0.64f:0.2f,1f);shapes.rect(x,y,w,h);shapes.end();
        batch.begin();font.getData().setScale(0.90f);font.setColor(enabled?1f:0.52f,enabled?1f:0.56f,enabled?1f:0.58f,1f);
        font.draw(batch,text,x+14,y+h*0.58f);font.getData().setScale(1.13f);batch.end();
        buttons.add(new UiButton(new Rectangle(x,y,w,h),action,enabled));
    }
    private void clickButton(float x,float y) {
        for(int i=buttons.size()-1;i>=0;i--){UiButton button=buttons.get(i);if(button.enabled&&button.bounds.contains(x,y)){button.action.run();return;}}
    }
    private void wrapText(String text,float x,float y,float maxWidth,float lineHeight) {
        String[] words=text.split(" ");StringBuilder line=new StringBuilder();int row=0;
        for(String word:words){String next=line.length()==0?word:line+" "+word;if(next.length()>maxWidth/12.0){font.draw(batch,line.toString(),x,y-row*lineHeight);row++;line.setLength(0);line.append(word);}else{if(line.length()>0)line.append(' ');line.append(word);}}
        if(line.length()>0)font.draw(batch,line.toString(),x,y-row*lineHeight);
    }
    private static String formatTime(long ms) {
        if(ms<=0)return "--:--.---";
        long min=ms/60000,sec=(ms%60000)/1000,millis=ms%1000;
        return String.format(java.util.Locale.US,"%02d:%02d.%03d",min,sec,millis);
    }
    private static final class UiButton {
        final Rectangle bounds;final Runnable action;final boolean enabled;
        UiButton(Rectangle bounds,Runnable action,boolean enabled){this.bounds=bounds;this.action=action;this.enabled=enabled;}
    }

    @Override public void resize(int width,int height) { viewport.update(width,height,true); if(world!=null)world.resize(width,height); }
    @Override public void pause() { if(page==Page.RACE)paused=true; }
    @Override public void dispose() { if(world!=null)world.dispose();batch.dispose();shapes.dispose();font.dispose(); }
}
