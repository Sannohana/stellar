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
    private static ShaderInstance aurora;
    private static VertexBuffer wall, shrine, plate;
    private static final double TAU = 2*Math.PI;

    @Mod.EventBusSubscriber(modid=Stellar.ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Shaders {
        @SubscribeEvent public static void register(RegisterShadersEvent event) throws IOException {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    new ResourceLocation(Stellar.ID,"shrine_aurora"),DefaultVertexFormat.POSITION_TEX), shader -> aurora=shader);
        }
    }

    public static void receive(DomainMessage message) {
        if (message.removed()) DOMAINS.remove(message.owner());
        else DOMAINS.put(message.owner(),message);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        DOMAINS.clear();
        if (wall != null) {
            wall.close(); shrine.close(); plate.close();
            wall=null; shrine=null; plate=null;
        }
    }
    private static void prepare() {
        if (wall!=null) return;
        shrine=ShrineMesh.bake(ShrineMesh::shrine);
        plate=ShrineMesh.bake(ShrineMesh::astrolabe);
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
    private static void wallVertex(BufferBuilder b,int side,int sides,float h) {
        double a=TAU*side/sides, r=DomainShape.RADIUS+Math.max(0,h-.76)*19;
        b.vertex(Math.sin(a)*r,h*DomainShape.HEIGHT,Math.cos(a)*r).uv((float)side/sides,h).endVertex();
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || DOMAINS.isEmpty()) return;
        var client=Minecraft.getInstance();
        if(client.level==null || aurora==null) return;
        prepare();
        var poses=event.getPoseStack();
        var eye=event.getCamera().getPosition();
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        try {
            for(var msg:DOMAINS.values()) {
                if(!msg.dimension().equals(client.level.dimension().location())) continue;
                var center=msg.shape().origin();
                if(eye.distanceToSqr(center)>800*800) continue;
                long now=client.level.getGameTime();
                if(msg.active()>=0 && now>=msg.active()+DomainShape.DURATION) continue;
                float age=Math.max(0,(now-msg.start())+event.getPartialTick());
                poses.pushPose();
                poses.translate(center.x-eye.x,center.y-eye.y,center.z-eye.z);
                poses.mulPose(Axis.YP.rotationDegrees(-msg.shape().yaw()));
                RenderSystem.depthMask(true);
                road(poses,msg,age);
                float rise=Mth.clamp((age-36)/27f,0,1);
                if(rise>0) {
                    var roof=msg.shape().column(DomainShape.SHRINE_CENTER);
                    var local=new Vec3(roof.getX()+.5-center.x,0,roof.getZ()+.5-center.z);
                    double x=local.x*msg.shape().forwardZ()-local.z*msg.shape().forwardX();
                    double z=local.x*msg.shape().forwardX()+local.z*msg.shape().forwardZ();
                    poses.pushPose();
                    poses.translate(x,msg.roofY()-DomainShape.ROOF-center.y,z);
                    poses.scale(1,rise,1);
                    draw(shrine,poses,event.getProjectionMatrix(),GameRenderer.getPositionColorShader());
                    poses.popPose();
                    RenderSystem.depthMask(false);
                    sky(poses,event,msg,x,z,age);
                }
                RenderSystem.depthMask(false);
                fish(poses,event,msg,age);
                if(age>59) {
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

    private static void draw(VertexBuffer mesh,PoseStack pose,Matrix4f projection,ShaderInstance shader) {
        mesh.bind(); mesh.drawWithShader(pose.last().pose(),projection,shader); VertexBuffer.unbind();
    }
    private static double roadY(DomainMessage msg,double z) {
        double point=Mth.clamp(z/DomainShape.ROAD_STEP,0,msg.road().length-1);
        int i=(int)point;
        return Mth.lerp(point-i,msg.road()[i],msg.road()[Math.min(i+1,msg.road().length-1)])-msg.shape().origin().y+.08;
    }

    private static void road(PoseStack poses,DomainMessage msg,float age) {
        double length=DomainShape.LENGTH*Mth.clamp(age/36,0,1);
        if(length<=0) return;
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        var mat=poses.last().pose();
        for(int z=0;z<length;z+=2) {
            double end=Math.min(z+2,length), y=roadY(msg,z), Y=roadY(msg,end);
            for(int tile=0;tile<5;tile++) {
                double x=-5+tile*2;
                strip(b,mat,x+.025,x+1.975,z,end-.015,y,Y,
                        (tile+z/2)%2==0?0x756a83:0x877988,216);
            }
            strip(b,mat,-5,-4.76,z,end,y+.02,Y+.02,0xffce7d,246);
            strip(b,mat,4.76,5,z,end,y+.02,Y+.02,0xffce7d,246);
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(b.end());
    }
    private static void strip(BufferBuilder b,Matrix4f m,double x,double X,double z,double Z,double y,double Y,int c,int alpha) {
        vertex(b,m,x,y,z,c,alpha); vertex(b,m,X,y,z,c,alpha);
        vertex(b,m,X,Y,Z,c,alpha); vertex(b,m,x,Y,Z,c,alpha);
    }
    private static void vertex(BufferBuilder b,Matrix4f m,double x,double y,double z,int c,int a) {
        b.vertex(m,(float)x,(float)y,(float)z).color(c>>16&255,c>>8&255,c&255,a).endVertex();
    }

    private static void fish(PoseStack poses,RenderLevelStageEvent event,DomainMessage msg,float age) {
        double length=DomainShape.LENGTH*Mth.clamp(age/36,0,1);
        if(length<4) return;
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
        var facing=new Quaternionf().rotateY((float)Math.toRadians(msg.shape().yaw())).mul(event.getCamera().rotation());
        for(int i=0;i<22;i++) {
            double phase=i*2.39996, z=4+i*8.8+2*Math.sin(age*.017+phase);
            if(z>length) continue;
            double side=i%2==0?-1:1;
            poses.pushPose();
            poses.translate(side*(6.2+.6*Math.sin(age*.04+phase)),roadY(msg,z)+1.3+.46*Math.sin(age*.046+phase),z);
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
