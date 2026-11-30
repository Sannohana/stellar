package stellar.ward.client;

import java.util.HashMap;
import java.util.Map;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import stellar.ward.WardRegistry;

@Mod.EventBusSubscriber(modid="stellar_spells",value=Dist.CLIENT)
public final class GuardAura extends Particle {
    private static final Map<LivingEntity,GuardAura> ACTIVE=new HashMap<>();
    private static final ResourceLocation STAR=new ResourceLocation("stellar_spells","particle/ward_star");
    private static final int[] COLORS={0xffdd87,0x8beaff,0xc09aff,0xffdea5,0x92baff,0xe4b1ff};
    private final LivingEntity owner;
    private GuardAura(ClientLevel world,LivingEntity owner) {
        super(world,owner.getX(),owner.getY(),owner.getZ());
        this.owner=owner;
        follow();
    }
    @SubscribeEvent public static void observe(LivingEvent.LivingTickEvent event) {
        var entity=event.getEntity();
        if (!(entity.level() instanceof ClientLevel level) || !WardRegistry.protects(entity)) return;
        var previous=ACTIVE.get(entity);
        if(previous!=null && previous.isAlive()) return;
        var aura=new GuardAura(level,entity);
        ACTIVE.put(entity,aura);
        Minecraft.getInstance().particleEngine.add(aura);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if(event.getLevel() instanceof ClientLevel level)
            ACTIVE.entrySet().removeIf(entry->entry.getValue().level==level);
    }
    private void follow() {
        double x=owner.getX(),y=owner.getY(),z=owner.getZ();
        setPos(x,y,z);
        setBoundingBox(new AABB(x-2,y-.35,z-2,x+2,y+owner.getBbHeight()+.8,z+2));
    }
    @Override public void tick() {
        if(owner.isRemoved() || !WardRegistry.protects(owner)) {
            remove();
            ACTIVE.remove(owner,this);
        } else follow();
    }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_OPAQUE; }
    @Override public void render(VertexConsumer out,Camera camera,float partial) {
        var status=owner.getEffect(WardRegistry.EFFECT.get());
        if(status==null || status.getDuration()==0) return;
        var atlas=(TextureAtlas)Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        var sprite=atlas.getSprite(STAR);
        var right=new Vector3f(1,0,0).rotate(camera.rotation());
        var up=new Vector3f(0,1,0).rotate(camera.rotation());
        var position=owner.getPosition(partial);
        var eye=camera.getPosition();
        var sky=new Stars(out,sprite,right,up,position.x-eye.x,
                position.y-eye.y,position.z-eye.z);
        double time=owner.tickCount+partial, height=owner.getBbHeight();
        double fade=status.getDuration()<0?1:Math.min(1,(status.getDuration()-partial)/5);
        for(int i=0;i<12;i++) {
            boolean upper=i>=6;
            double phase=i*Math.PI/3+(upper?-.064:.077)*time;
            double radius=(upper?1.13:1.31)+.08*Math.sin(time*.1+i);
            double y=height*(upper?.69:.38)+.38*Math.sin(phase+(upper?1.2:0));
            double size=(.105+.075*(1+Math.sin(time*.19+i*2))*.5)*fade;
            sky.draw(radius*Math.cos(phase),y,radius*Math.sin(phase),size,COLORS[i%6]);
            for(int k=1;k<=3;k++) {
                double a=phase+(upper?1:-1)*k*.092;
                sky.draw(radius*Math.cos(a),y-.028*k,radius*Math.sin(a),size*(.58-.11*k),COLORS[i%6]);
            }
        }
        for(int i=0;i<8;i++) {
            double t=(time*.015+i*.125)%1,a=i*2.4+time*.023;
            sky.draw(1.3*Math.cos(a),t*(height+.55),1.3*Math.sin(a),
                    (.028+.047*Math.sin(t*Math.PI))*fade,COLORS[(i+2)%6]);
        }
    }
    private record Stars(VertexConsumer out,TextureAtlasSprite sprite,Vector3f right,Vector3f up,
                         double x,double y,double z) {
        void draw(double dx,double dy,double dz,double size,int color) {
            corner(dx,dy,dz,-size,-size,sprite.getU1(),sprite.getV1(),color);
            corner(dx,dy,dz,-size, size,sprite.getU1(),sprite.getV0(),color);
            corner(dx,dy,dz, size, size,sprite.getU0(),sprite.getV0(),color);
            corner(dx,dy,dz, size,-size,sprite.getU0(),sprite.getV1(),color);
        }
        private void corner(double dx,double dy,double dz,double a,double b,float u,float v,int color) {
            out.vertex(x+dx+right.x*a+up.x*b,y+dy+right.y*a+up.y*b,z+dz+right.z*a+up.z*b)
                    .uv(u,v).color(color>>16,(color>>8)&255,color&255,255).uv2(240,240).endVertex();
        }
    }
}
