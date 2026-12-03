package stellar.domain.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import stellar.Stellar;
import stellar.domain.*;

@Mod.EventBusSubscriber(modid=Stellar.ID, value=Dist.CLIENT)
public final class DomainRenderer {
    private static final Map<UUID, DomainMessage> DOMAINS = new HashMap<>();
    private static final ResourceLocation FISH = new ResourceLocation(Stellar.ID,"textures/entity/domain_goldfish.png");
    private static ShaderInstance aurora, lake;
    private static VertexBuffer wall, shrine, plate, shell, bridge, water, skyBox;
    private static final Map<UUID,DomainMessage> shells = new HashMap<>();
    private static final Map<UUID,Long> dissolving = new HashMap<>();
    private static final Matrix4f IDENTITY = new Matrix4f();
    private static final double TAU = 2*Math.PI;

    @Mod.EventBusSubscriber(modid=Stellar.ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Shaders {
        @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    new ResourceLocation(Stellar.ID,"shrine_aurora"),DefaultVertexFormat.POSITION_TEX), shader -> aurora=shader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    new ResourceLocation(Stellar.ID,"shrine_lake"),DefaultVertexFormat.POSITION), shader -> lake=shader);
        }
    }

    public static void receive(DomainMessage message) {
        var map=message.exterior()?shells:DOMAINS;
        if (message.removed()) {
            var client=Minecraft.getInstance();
            if (message.exterior() && client.level!=null && map.containsKey(message.owner()))
                dissolving.putIfAbsent(message.owner(),client.level.getGameTime());
            else map.remove(message.owner());
        } else {
            if (message.exterior()) dissolving.remove(message.owner());
            map.put(message.owner(),message);
        }
    }

    public static Vec3 outsideMotion(net.minecraft.world.entity.LivingEntity entity,Vec3 motion) {
        for (var shell : shells.values()) {
            if (shell.active()>=0 && shell.dimension().equals(entity.level().dimension().location())
                    && !dissolving.containsKey(shell.owner()))
                motion=shell.shape().constrain(entity.level(),entity,motion);
        }
        return motion;
    }

    public static DomainShape layerAt(net.minecraft.world.level.Level level,double x,double y,double z) {
        for (var msg : DOMAINS.values())
            if (msg.dimension().equals(level.dimension().location()) && msg.shape().inLayer(x,y,z)) return msg.shape();
        return null;
    }

    public static double bridgeLength(net.minecraft.world.level.Level level,DomainShape shape) {
        for (var msg : DOMAINS.values()) if (msg.shape()==shape)
            return DomainShape.bridgeLength(level.getGameTime()-msg.start());
        return 0;
    }

    public static boolean roofReady(net.minecraft.world.level.Level level,DomainShape shape) {
        for (var msg : DOMAINS.values()) {
            if (msg.shape()==shape) return level.getGameTime()-msg.start()>=63;
        }
        return false;
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value,0,1);
        return t*t*(3-2*t);
    }

    private static void veil(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) return;
        float opacity = 0;
        for (var msg : com.google.common.collect.Iterables.concat(shells.values(),DOMAINS.values())) {
            if (!msg.dimension().equals(mc.level.dimension().location()) || dissolving.containsKey(msg.owner())) continue;
            float age = mc.level.getGameTime()-msg.start()+event.getPartialTick();
            if (msg.exterior()) {
                if (age < 22 || msg.active() >= 0 || !msg.shape().insideShell(mc.player.getBoundingBox())) continue;
                var pos = mc.player.blockPosition();
                if (mc.player.getBoundingBox().maxY <= mc.level.getHeight(
                        net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos.getX(),pos.getZ())) continue;
                opacity = Math.max(opacity,smooth((age-22)/(DomainShape.SHELL_TICKS-22)));
            } else if (msg.shape().inLayer(mc.player.getX(),mc.player.getY(),mc.player.getZ())) {
                opacity = Math.max(opacity,1-smooth(age/14));
            }
        }
        if (opacity > 0) {
            prepare();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1,1,1,opacity);
            // AFTER_LEVEL supplies a pose stack with projection already baked in.
            shell.bind();
            shell.drawWithShader(IDENTITY,event.getProjectionMatrix(),GameRenderer.getPositionColorShader());
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1,1,1,1);
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        DOMAINS.clear();
        shells.clear();
        dissolving.clear();
        if (wall != null) {
            wall.close(); shrine.close(); plate.close(); shell.close(); bridge.close(); water.close(); skyBox.close();
            wall=null; shrine=null; plate=null; shell=null;
        }
    }
    private static void prepare() {
        if (wall!=null) return;
        bridge=ShrineMesh.bake(ShrineMesh::bridgeSpan);
        skyBox=environmentMesh(true);
        water=environmentMesh(false);
        shrine=ShrineMesh.bake(ShrineMesh::shrine);
        plate=ShrineMesh.bake(ShrineMesh::astrolabe);
        shell=ShrineMesh.bake(ShrineMesh::sphere);
        var builder=new BufferBuilder(8192);
        builder.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX);
        int segments=144;
        for(int i=0;i<segments;i++) {
            for(int band=0;band<2;band++) {
                float bottom=band==0?0:.76f, top=band==0?.76f:1;
                wallVertex(builder,i,segments,bottom); wallVertex(builder,i+1,segments,bottom);
                wallVertex(builder,i+1,segments,top); wallVertex(builder,i,segments,top);
            }
        }
        wall=new VertexBuffer(VertexBuffer.Usage.STATIC);
        wall.bind(); wall.upload(builder.end()); VertexBuffer.unbind();
    }
    private static VertexBuffer environmentMesh(boolean sky) {
        var b=new BufferBuilder(512);
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION);
        if (sky) {
            int r=16;
            for (int side=0;side<4;side++) {
                double a=(side+.5)*Math.PI/2, c=a+Math.PI/2;
                double x=r*Math.cos(a),z=r*Math.sin(a),X=r*Math.cos(c),Z=r*Math.sin(c);
                b.vertex(x,-r,z).endVertex(); b.vertex(X,-r,Z).endVertex();
                b.vertex(X,r,Z).endVertex(); b.vertex(x,r,z).endVertex();
            }
            double edge=r/Math.sqrt(2);
            b.vertex(-edge,r,-edge).endVertex(); b.vertex(edge,r,-edge).endVertex();
            b.vertex(edge,r,edge).endVertex(); b.vertex(-edge,r,edge).endVertex();
        } else {
            double r=DomainShape.RADIUS*4;
            b.vertex(-r,0,-r).endVertex(); b.vertex(r,0,-r).endVertex();
            b.vertex(r,0,r).endVertex(); b.vertex(-r,0,r).endVertex();
        }
        var mesh=new VertexBuffer(VertexBuffer.Usage.STATIC);
        mesh.bind(); mesh.upload(b.end()); VertexBuffer.unbind();
        return mesh;
    }

    private static void wallVertex(BufferBuilder b,int side,int sides,float h) {
        double a=TAU*side/sides, r=DomainShape.RADIUS+Math.max(0,h-.76)*19;
        b.vertex(Math.sin(a)*r,h*DomainShape.HEIGHT,Math.cos(a)*r).uv((float)side/sides,h).endVertex();
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (DOMAINS.isEmpty() && shells.isEmpty()) return;
        var client=Minecraft.getInstance();
        if (client.level==null) return;
        if (event.getStage()==RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            veil(event);
            return;
        }
        var camera=event.getCamera().getPosition();
        DomainShape inside=layerAt(client.level,camera.x,camera.y,camera.z);
        if (inside!=null && event.getStage()==RenderLevelStageEvent.Stage.AFTER_SKY) {
            background(event,inside);
            return;
        }
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        dissolving.entrySet().removeIf(entry -> {
            if (client.level.getGameTime()-entry.getValue() < 18) return false;
            shells.remove(entry.getKey());
            return true;
        });
        prepare();
        var poses=event.getPoseStack();
        var eye=event.getCamera().getPosition();
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        try {
            for(var msg:(inside==null?shells:DOMAINS).values()) {
                if (inside!=null && msg.shape()!=inside) continue;
                if(!msg.dimension().equals(client.level.dimension().location())) continue;
                var center=msg.shape().origin();
                if(eye.distanceToSqr(center)>800*800) continue;
                long now=client.level.getGameTime();
                if(!msg.exterior() && msg.active()>=0 && now>=msg.active()+DomainShape.DURATION) continue;
                float age=Math.max(0,(now-msg.start())+event.getPartialTick());
                poses.pushPose();
                poses.translate(center.x-eye.x,center.y-eye.y,center.z-eye.z);
                poses.mulPose(Axis.YP.rotationDegrees(-msg.shape().yaw()));
                RenderSystem.depthMask(true);
                if (msg.exterior()) {
                    float growth=smooth(age/DomainShape.SHELL_TICKS);
                    float fade=smooth(age/(DomainShape.SHELL_TICKS*.9f));
                    if (dissolving.containsKey(msg.owner()))
                        fade *= 1-smooth((now-dissolving.get(msg.owner())+event.getPartialTick())/18);
                    float r=(float)DomainShape.SHELL_RADIUS*(.02f+.98f*growth);
                    poses.translate(0,(DomainShape.SHELL_HEIGHT-DomainShape.SHELL_RADIUS)*growth,0);
                    poses.scale(r,r,r);
                    RenderSystem.depthMask(fade>=1);
                    RenderSystem.setShaderColor(1,1,1,fade);
                    draw(shell,poses,event.getProjectionMatrix(),GameRenderer.getPositionColorShader());
                    RenderSystem.setShaderColor(1,1,1,1);
                    poses.popPose();
                    continue;
                }
                var roof=msg.shape().column(DomainShape.SHRINE_CENTER);
                var local=new Vec3(roof.getX()+.5-center.x,0,roof.getZ()+.5-center.z);
                double x=local.x*msg.shape().forwardZ()-local.z*msg.shape().forwardX();
                double z=local.x*msg.shape().forwardX()+local.z*msg.shape().forwardZ();
                float rise=Mth.clamp((age-DomainShape.SWEEP_TICKS)/27f,0,1);
                // Draw the reflected architecture behind the transparent water first.
                poses.pushPose();
                poses.scale(1,-1,1);
                architecture(poses,event,age,rise,x,z);
                poses.popPose();
                if (lake!=null) {
                    var delta=eye.subtract(center);
                    lake.safeGetUniform("Eye").set((float)(delta.x*msg.shape().forwardZ()-delta.z*msg.shape().forwardX()),
                            (float)delta.y,(float)(delta.x*msg.shape().forwardX()+delta.z*msg.shape().forwardZ()));
                    lake.safeGetUniform("Age").set(age);
                    lake.safeGetUniform("Surface").set(1f);
                    draw(water,poses,event.getProjectionMatrix(),lake);
                }
                architecture(poses,event,age,rise,x,z);
                if (rise>0) {
                    RenderSystem.depthMask(false);
                    sky(poses,event,msg,x,z,age);
                }
                RenderSystem.depthMask(false);
                fish(poses,event,msg,age);
                if(age>59 && aurora!=null) {
                    aurora.safeGetUniform("Age").set(age);
                    aurora.safeGetUniform("Reveal").set(Mth.clamp((age-59)/21,0,1));
                    draw(wall,poses,event.getProjectionMatrix(),aurora);
                }
                poses.popPose();
            }
        } finally {
            VertexBuffer.unbind();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1,1,1,1);
        }
    }

    private static void background(RenderLevelStageEvent event,DomainShape shape) {
        var pose=event.getPoseStack();
        var m=pose.last().pose();
        var b=Tesselator.getInstance().getBuilder();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1,1,1,1);
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        for (int i=0;i<64;i++) {
            double a=i*TAU/64,c=(i+1)*TAU/64;
            double x=32*Math.cos(a),z=32*Math.sin(a),X=32*Math.cos(c),Z=32*Math.sin(c);
            vertex(b,m,x,-32,z,0x151321,255); vertex(b,m,X,-32,Z,0x151321,255);
            vertex(b,m,X,0,Z,0x242039,255); vertex(b,m,x,0,z,0x242039,255);
            vertex(b,m,x,0,z,0x242039,255); vertex(b,m,X,0,Z,0x242039,255);
            vertex(b,m,X,32,Z,0x0b0a1a,255); vertex(b,m,x,32,z,0x0b0a1a,255);
            vertex(b,m,x,32,z,0x0b0a1a,255); vertex(b,m,X,32,Z,0x0b0a1a,255);
            vertex(b,m,0,32,0,0x0b0a1a,255); vertex(b,m,0,32,0,0x0b0a1a,255);
            vertex(b,m,x,-32,z,0x151321,255); vertex(b,m,X,-32,Z,0x151321,255);
            vertex(b,m,0,-32,0,0x151321,255); vertex(b,m,0,-32,0,0x151321,255);
        }
        for(int i=1;i<=480;i++) {
            double a=i*2.399963,h=(i-.5)/480,r=Math.sqrt(1-h*h);
            double x=30*r*Math.cos(a),z=30*r*Math.sin(a),y=30*h;
            double size=i%7==0?.043:.024,dx=size*Math.sin(a),dz=-size*Math.cos(a);
            vertex(b,m,x-dx,y,z-dz,0xbab2d2,255); vertex(b,m,x,y+size,z,0xd6d0e2,255);
            vertex(b,m,x+dx,y,z+dz,0xbab2d2,255); vertex(b,m,x,y-size,z,0xbab2d2,255);
        }
        BufferUploader.drawWithShader(b.end());
        if (lake!=null) {
            prepare();
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-shape.yaw()));
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            lake.safeGetUniform("Surface").set(0f);
            for (var msg : DOMAINS.values()) if (msg.shape()==shape)
                lake.safeGetUniform("Age").set(Minecraft.getInstance().level.getGameTime()-msg.start()+event.getPartialTick());
            draw(skyBox,pose,event.getProjectionMatrix(),lake);
            pose.popPose();
            RenderSystem.disableBlend();
        }
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
    }

    private static void draw(VertexBuffer mesh,PoseStack pose,Matrix4f projection,ShaderInstance shader) {
        mesh.bind(); mesh.drawWithShader(pose.last().pose(),projection,shader); VertexBuffer.unbind();
    }
    private static void architecture(PoseStack poses,RenderLevelStageEvent event,float age,float rise,double x,double z) {
        double length=DomainShape.bridgeLength(age);
        var shader=GameRenderer.getPositionColorShader();
        for (int start=0;start<length;start+=8) {
            poses.pushPose();
            poses.translate(0,0,start);
            poses.scale(1,1,(float)Math.min(1,(length-start)/8));
            draw(bridge,poses,event.getProjectionMatrix(),shader);
            poses.popPose();
        }
        if (rise>0) {
            poses.pushPose();
            poses.translate(x,0,z); poses.scale(1,rise,1);
            draw(shrine,poses,event.getProjectionMatrix(),shader);
            poses.popPose();
        }
    }

    private static void vertex(BufferBuilder b,Matrix4f m,double x,double y,double z,int c,int a) {
        b.vertex(m,(float)x,(float)y,(float)z).color(c>>16&255,c>>8&255,c&255,a).endVertex();
    }

    private static void fish(PoseStack poses,RenderLevelStageEvent event,DomainMessage msg,float age) {
        double length=DomainShape.bridgeLength(age);
        if(length<4) return;
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        var facing=new Quaternionf().rotateY((float)Math.toRadians(msg.shape().yaw())).mul(event.getCamera().rotation());
        for(int i=0;i<DomainShape.LENGTH/8;i++) {
            double phase=i*2.39996, z=4+i*8.0+2*Math.sin(age*.017+phase);
            if(z>length) continue;
            double side=i%2==0?-1:1;
            poses.pushPose();
            poses.translate(side*(6.2+.6*Math.sin(age*.04+phase)),1.38+.46*Math.sin(age*.046+phase),z);
            poses.mulPose(facing);
            poses.mulPose(Axis.ZP.rotation((float)(.1*Math.sin(age*.055+phase))));
            var mat=poses.last().pose();
            float w=(float)(1.65+.28*Math.sin(phase)), h=w*.5f;
            // Separate the tail into strips so it undulates without moving the head.
            for(int j=0;j<6;j++) {
                float u=j/6f,U=(j+1)/6f;
                float y=(float)(.19*(1-u)*(1-u)*Math.sin(age*.14+phase+4*u));
                float Y=(float)(.19*(1-U)*(1-U)*Math.sin(age*.14+phase+4*U));
                float x=(2*u-1)*w*(float)side, X=(2*U-1)*w*(float)side;
                sprite(b,mat,x,y-h,u,1); sprite(b,mat,X,Y-h,U,1);
                sprite(b,mat,X,Y+h,U,0); sprite(b,mat,x,y+h,u,0);
            }
            poses.popPose();
        }
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0,FISH);
        BufferUploader.drawWithShader(b.end());
    }
    private static void sprite(BufferBuilder b,Matrix4f m,float x,float y,float u,float v) {
        b.vertex(m,x,y,0).uv(u,v).color(255,225,173,166).endVertex();
    }

    private static void sky(PoseStack poses,RenderLevelStageEvent event,DomainMessage msg,double x,double z,float age) {
        float appear=Mth.clamp((age-47)/30,0,1);
        if(appear<=0) return;
        double roof=msg.roofY()+1-msg.shape().origin().y;
        for(int i=0;i<3;i++) {
            float radius=(24+i*13)*appear;
            poses.pushPose();
            poses.translate(x,roof+105+i*14,z);
            poses.mulPose(Axis.YP.rotationDegrees(age*(i%2==0?.24f:-.32f)+i*33));
            poses.scale(radius,1,radius);
            draw(plate,poses,event.getProjectionMatrix(),GameRenderer.getPositionColorShader());
            poses.popPose();
        }
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        var m=poses.last().pose();
        for(int i=0;i<86;i++) {
            double angle=i*2.39996+age*.0008, radius=3+22*((i*.618034)%1);
            double X=x+radius*Math.cos(angle), Z=z+radius*Math.sin(angle);
            double top=roof+105, bottom=roof+5+32*((i*.387)%1);
            double drop=top-(top-bottom)*((age*.011+i*.618034)%1);
            int color=i%3==0?0xc3a3ff:0xffdd98;
            strand(b,m,X,Z,bottom,top,.038,color,(int)(68*appear));
            strand(b,m,X,Z,drop,drop+1.1,.12,color,(int)(230*appear));
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(b.end());
    }
    private static void strand(BufferBuilder b,Matrix4f m,double x,double z,double bottom,double top,double w,int c,int a) {
        vertex(b,m,x-w,bottom,z,c,a); vertex(b,m,x+w,bottom,z,c,a);
        vertex(b,m,x+w,top,z,c,a); vertex(b,m,x-w,top,z,c,a);
        vertex(b,m,x,bottom,z-w,c,a); vertex(b,m,x,bottom,z+w,c,a);
        vertex(b,m,x,top,z+w,c,a); vertex(b,m,x,top,z-w,c,a);
    }
}
