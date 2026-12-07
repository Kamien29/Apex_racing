package com.apex.racing.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.Environment;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.ModelBatch;
import com.badlogic.gdx.graphics.g3d.ModelInstance;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Array;
import com.apex.racing.career.CarCatalog;
import com.apex.racing.physics.VehiclePhysics;
import com.apex.racing.physics.VehicleSpec;
import com.apex.racing.tracks.TrackCatalog;

/** Lightweight procedural 3D circuit and car renderer. Vehicle dynamics live in VehiclePhysics. */
public final class TrackWorld {
    public static final class Racer {
        public final VehicleSpec spec;
        public final VehiclePhysics.State state = new VehiclePhysics.State();
        public final VehiclePhysics.Setup setup = new VehiclePhysics.Setup();
        public final VehiclePhysics.Environment environment = new VehiclePhysics.Environment();
        public final VehiclePhysics.Controls controls = new VehiclePhysics.Controls();
        public final boolean player;
        public final String carId;
        private final ModelInstance body, cabin;
        private final ModelInstance[] wheels = new ModelInstance[4];
        private double wheelRotation;
        public double aiAggression = 0.62;
        public int position;

        private Racer(VehicleSpec spec, String carId, boolean player, ModelBuilder builder, Color bodyColor) {
            this.spec=spec; this.carId=carId; this.player=player;
            Material bodyMaterial=new Material(ColorAttribute.createDiffuse(bodyColor));
            Material glassMaterial=new Material(ColorAttribute.createDiffuse(new Color(0.10f,0.17f,0.22f,1f)));
            Material tireMaterial=new Material(ColorAttribute.createDiffuse(new Color(0.055f,0.06f,0.07f,1f)));
            Model bodyModel=builder.createBox(2.02f,0.50f,4.35f,GL20.GL_TRIANGLES,bodyMaterial,VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
            Model cabinModel=builder.createBox(1.50f,0.62f,1.88f,GL20.GL_TRIANGLES,glassMaterial,VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
            Model wheelModel=builder.createCylinder(0.72f,0.32f,0.72f,18,GL20.GL_TRIANGLES,tireMaterial,VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
            body=new ModelInstance(bodyModel); cabin=new ModelInstance(cabinModel);
            for(int i=0;i<4;i++) wheels[i]=new ModelInstance(wheelModel);
            state.fuelLitres=45;
            setup.compound=player?VehiclePhysics.Compound.SPORT:VehiclePhysics.Compound.SEMI_SLICK;
            setup.abs=true; setup.tractionControl=true;
        }
        public void updateVisual(double dt) {
            wheelRotation += state.speedMps()/Math.max(0.2,spec.wheelRadiusM)*dt;
            float x=(float)state.x, z=(float)state.z;
            float yaw=(float)(state.heading*MathUtils.radiansToDegrees);
            float y=0.16f;
            body.transform.idt().translate(x,y+0.56f,z).rotate(Vector3.Y,yaw)
                    .rotate(Vector3.X,(float)(state.bodyPitch*MathUtils.radiansToDegrees))
                    .rotate(Vector3.Z,(float)(state.bodyRoll*MathUtils.radiansToDegrees));
            cabin.transform.idt().translate(x,y+1.02f,z-0.18f).rotate(Vector3.Y,yaw)
                    .rotate(Vector3.X,(float)(state.bodyPitch*MathUtils.radiansToDegrees))
                    .rotate(Vector3.Z,(float)(state.bodyRoll*MathUtils.radiansToDegrees));
            float side=0.92f, front=1.30f, rear=-1.30f;
            for(int i=0;i<4;i++) {
                float localX=(i==0||i==2)?-side:side;
                float localZ=(i<2)?front:rear;
                float localY=0.43f-(float)state.suspensionCompressionM[i]*0.55f;
                wheels[i].transform.idt().translate(x,y,z).rotate(Vector3.Y,yaw)
                        .translate(localX,localY,localZ)
                        .rotate(Vector3.Y,i<2?(float)(state.steeringAngle*MathUtils.radiansToDegrees):0)
                        .rotate(Vector3.Z,90).rotate(Vector3.X,(float)(wheelRotation*MathUtils.radiansToDegrees));
            }
        }
        public void render(ModelBatch batch, Environment environment) {
            batch.render(body,environment); batch.render(cabin,environment);
            for(ModelInstance wheel:wheels) batch.render(wheel,environment);
        }
        public void dispose() {
            body.model.dispose();
            if(cabin.model!=body.model)cabin.model.dispose();
            if(wheels.length>0 && wheels[0].model!=body.model && wheels[0].model!=cabin.model) wheels[0].model.dispose();
        }
    }

    public final TrackCatalog.Track track;
    public final Racer player;
    public final Array<Racer> opponents=new Array<>();
    private final ModelBatch modelBatch=new ModelBatch();
    private final Environment environment=new Environment();
    private final PerspectiveCamera camera=new PerspectiveCamera(66,1280,720);
    private final Vector3 desiredCameraPosition = new Vector3();
    private final Vector3 cameraTarget = new Vector3();
    private final Array<ModelInstance> scenery=new Array<>();
    private final Array<Model> ownedModels=new Array<>();

    public TrackWorld(TrackCatalog.Track track, CarCatalog.Car playerCar) {
        this.track=track;
        environment.set(new ColorAttribute(ColorAttribute.AmbientLight,0.60f,0.62f,0.66f,1f));
        environment.add(new DirectionalLight().set(0.92f,0.91f,0.84f,-0.45f,-1.0f,-0.24f));
        camera.near=0.1f; camera.far=950f; camera.fieldOfView=66f;
        ModelBuilder builder=new ModelBuilder();
        buildTrack(builder);
        player=new Racer(playerCar.spec,playerCar.id,true,builder,new Color(0.91f,0.19f,0.16f,1f));
        VehicleSpec[] aiSpecs={VehicleSpec.driftRwd(),VehicleSpec.gt4Rwd(),VehicleSpec.rallyAwd(),VehicleSpec.clubRwd(),VehicleSpec.prototypeAwd()};
        Color[] colors={new Color(0.1f,0.53f,0.88f,1f),new Color(0.88f,0.67f,0.12f,1f),new Color(0.25f,0.66f,0.38f,1f),new Color(0.68f,0.37f,0.88f,1f),new Color(0.9f,0.9f,0.9f,1f)};
        for(int i=0;i<aiSpecs.length;i++) {
            Racer racer=new Racer(aiSpecs[i],aiSpecs[i].id,false,builder,colors[i]);
            racer.aiAggression=0.48+i*0.095;
            double theta=-(i+1)*0.075;
            racer.state.x=track.centerX(theta);
            racer.state.z=track.centerZ(theta);
            double dx=track.radiusX*Math.cos(theta), dz=-track.radiusZ*Math.sin(theta);
            racer.state.heading=Math.atan2(dx,dz);
            racer.setup.compound=VehiclePhysics.Compound.SEMI_SLICK;
            racer.setup.automaticGearbox=true;
            opponents.add(racer);
        }
        player.state.x=track.centerX(0);
        player.state.z=track.centerZ(0);
        player.state.heading=Math.PI/2.0;
        player.state.fuelLitres=42;
        player.updateVisual(0);
        for(Racer racer:opponents) racer.updateVisual(0);
        camera.position.set((float)(player.state.x-11),7,(float)(player.state.z-8));
        camera.lookAt((float)player.state.x,0.5f,(float)player.state.z);
        camera.update();
    }

    private void buildTrack(ModelBuilder builder) {
        Material grass=new Material(ColorAttribute.createDiffuse(new Color(0.12f,0.22f,0.16f,1f)));
        Material asphalt=new Material(ColorAttribute.createDiffuse(new Color(0.19f,0.20f,0.22f,1f)));
        Material red=new Material(ColorAttribute.createDiffuse(new Color(0.80f,0.12f,0.12f,1f)));
        Material white=new Material(ColorAttribute.createDiffuse(new Color(0.82f,0.84f,0.83f,1f)));
        Material kerbRed=new Material(ColorAttribute.createDiffuse(new Color(0.76f,0.10f,0.10f,1f)));
        Material kerbWhite=new Material(ColorAttribute.createDiffuse(new Color(0.9f,0.9f,0.9f,1f)));
        Model ground=builder.createBox(620,0.5f,620,GL20.GL_TRIANGLES,grass,VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
        ownedModels.add(ground);
        Model road=builder.createBox((float)track.roadWidth,0.18f,24f,GL20.GL_TRIANGLES,asphalt,VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
        ownedModels.add(road);
        Model barrierRed=builder.createBox(0.75f,1.05f,18f,GL20.GL_TRIANGLES,red,VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
        Model barrierWhite=builder.createBox(0.75f,1.05f,18f,GL20.GL_TRIANGLES,white,VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
        ownedModels.add(barrierRed); ownedModels.add(barrierWhite);
        Model kerbR=builder.createBox(1.5f,0.18f,12f,GL20.GL_TRIANGLES,kerbRed,VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
        Model kerbW=builder.createBox(1.5f,0.18f,12f,GL20.GL_TRIANGLES,kerbWhite,VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
        ownedModels.add(kerbR); ownedModels.add(kerbW);
        ModelInstance groundInstance=new ModelInstance(ground); groundInstance.transform.setToTranslation(0,-0.56f,0); scenery.add(groundInstance);
        int pieces=64;
        for(int i=0;i<pieces;i++) {
            double theta=(Math.PI*2.0*i)/pieces;
            double x=track.centerX(theta), z=track.centerZ(theta);
            double dx=track.radiusX*Math.cos(theta), dz=-track.radiusZ*Math.sin(theta);
            float yaw=(float)(Math.atan2(dx,dz)*MathUtils.radiansToDegrees);
            ModelInstance piece=new ModelInstance(road);
            piece.transform.setToTranslation((float)x,-0.28f,(float)z).rotate(Vector3.Y,yaw); scenery.add(piece);
            double len=Math.sqrt(dx*dx+dz*dz); double rx=dz/len, rz=-dx/len;
            for(int side=-1;side<=1;side+=2) {
                float ox=(float)(x+rx*side*(track.roadWidth*0.5+1.15));
                float oz=(float)(z+rz*side*(track.roadWidth*0.5+1.15));
                ModelInstance barrier=new ModelInstance((i%2==0)?barrierRed:barrierWhite);
                barrier.transform.setToTranslation(ox,0.20f,oz).rotate(Vector3.Y,yaw); scenery.add(barrier);
                if(i%2==0) {
                    ModelInstance kerb=new ModelInstance(kerbR);
                    kerb.transform.setToTranslation((float)(x+rx*side*(track.roadWidth*0.5-0.65)),-0.16f,(float)(z+rz*side*(track.roadWidth*0.5-0.65))).rotate(Vector3.Y,yaw);
                    scenery.add(kerb);
                } else {
                    ModelInstance kerb=new ModelInstance(kerbW);
                    kerb.transform.setToTranslation((float)(x+rx*side*(track.roadWidth*0.5-0.65)),-0.16f,(float)(z+rz*side*(track.roadWidth*0.5-0.65))).rotate(Vector3.Y,yaw);
                    scenery.add(kerb);
                }
            }
        }
        // Start/finish gantry and marshal towers are intentionally low-poly placeholders.
        Model gantry=builder.createBox(0.8f,7f,0.8f,GL20.GL_TRIANGLES,white,VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
        Model sign=builder.createBox(22f,1.2f,0.8f,GL20.GL_TRIANGLES,red,VertexAttributes.Usage.Position|VertexAttributes.Usage.Normal);
        ownedModels.add(gantry); ownedModels.add(sign);
        ModelInstance leftPost=new ModelInstance(gantry); leftPost.transform.setToTranslation(-12,3,track.radiusZ+8); scenery.add(leftPost);
        ModelInstance rightPost=new ModelInstance(gantry); rightPost.transform.setToTranslation(12,3,track.radiusZ+8); scenery.add(rightPost);
        ModelInstance topSign=new ModelInstance(sign); topSign.transform.setToTranslation(0,6.1f,track.radiusZ+8); scenery.add(topSign);
    }

    public void resize(int width,int height) { camera.viewportWidth=Math.max(1,width); camera.viewportHeight=Math.max(1,height); camera.update(); }

    public void render(double dt) {
        updateCamera(dt);
        modelBatch.begin(camera);
        for(ModelInstance item:scenery) modelBatch.render(item,environment);
        player.render(modelBatch,environment);
        for(Racer racer:opponents) racer.render(modelBatch,environment);
        modelBatch.end();
    }

    private void updateCamera(double dt) {
        double h=player.state.heading;
        float desiredX=(float)(player.state.x-Math.sin(h)*10.5);
        float desiredZ=(float)(player.state.z-Math.cos(h)*10.5);
        float desiredY=6.2f+(float)(player.state.speedKph()*0.008);
        float blend=(float)Math.min(1.0,dt*4.5);
        desiredCameraPosition.set(desiredX,desiredY,desiredZ);
        camera.position.lerp(desiredCameraPosition,blend);
        camera.direction.set((float)Math.sin(h),-0.23f,(float)Math.cos(h)).nor();
        cameraTarget.set((float)(player.state.x+Math.sin(h)*9),0.7f,(float)(player.state.z+Math.cos(h)*9));
        camera.lookAt(cameraTarget); camera.up.set(Vector3.Y); camera.update();
    }

    public void updateVisuals(double dt) {
        player.updateVisual(dt);
        for(Racer racer:opponents) racer.updateVisual(dt);
    }

    public void dispose() {
        modelBatch.dispose();
        for(Racer racer:opponents) racer.dispose();
        player.dispose();
        for(Model model:ownedModels) model.dispose();
        scenery.clear(); opponents.clear();
    }
}
