package stellar.meteor;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import stellar.Stellar;

/** Client-side shooting star ribbon & spark renderer for Falling Star events. */
@Mod.EventBusSubscriber(modid = Stellar.ID, value = Dist.CLIENT)
public final class MeteorRenderer {
    private static final List<ActiveMeteor> METEORS = new ArrayList<>();

    private record ActiveMeteor(MeteorMessage msg, long startTick) {}

    public static void accept(MeteorMessage msg) {
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        METEORS.add(new ActiveMeteor(msg, client.level.getGameTime()));
        if (METEORS.size() > 16) METEORS.remove(0);
    }

    @SubscribeEvent
    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) METEORS.clear();
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || METEORS.isEmpty()) return;
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        long now = client.level.getGameTime();
        float partial = event.getPartialTick();
        Vec3 cam = event.getCamera().getPosition();
        var camRot = event.getCamera().rotation();
        Vector3f right = new Vector3f(1, 0, 0).rotate(camRot);
        Vector3f up = new Vector3f(0, 1, 0).rotate(camRot);

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        var poses = event.getPoseStack();
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        Matrix4f mat = poses.last().pose();
        boolean drew = false;

        try {
            for (Iterator<ActiveMeteor> it = METEORS.iterator(); it.hasNext(); ) {
                ActiveMeteor am = it.next();
                MeteorMessage m = am.msg();
                if (!m.dimension().equals(client.level.dimension().location())) continue;
                float age = (now - am.startTick()) + partial;
                if (age > m.durationTicks() + 10f) {
                    it.remove();
                    continue;
                }
                float headT = Mth.clamp(age / m.durationTicks(), 0f, 1f);
                float tailT = Mth.clamp((age - 10f) / m.durationTicks(), 0f, 1f);
                if (headT <= tailT) continue;

                Vec3 head = pointAt(m, headT);
                Vec3 tail = pointAt(m, tailT);
                Vec3 dir = head.subtract(tail);
                if (dir.lengthSqr() < 1e-4) continue;
                Vec3 toCam = cam.subtract(head).normalize();
                Vec3 side = dir.cross(toCam);
                if (side.lengthSqr() < 1e-5) side = new Vec3(right.x, right.y, right.z);
                else side = side.normalize();

                // 6-segment tapered pink-violet-gold luminous comet tail.
                int segs = 6;
                for (int s = 0; s < segs; s++) {
                    float f0 = s / (float) segs, f1 = (s + 1) / (float) segs;
                    Vec3 p0 = pointAt(m, Mth.lerp(f0, tailT, headT)).subtract(cam);
                    Vec3 p1 = pointAt(m, Mth.lerp(f1, tailT, headT)).subtract(cam);
                    double w0 = 0.06 + 0.42 * f0 * f0;
                    double w1 = 0.06 + 0.42 * f1 * f1;
                    int a0 = (int) (220 * f0 * f0);
                    int a1 = (int) (245 * f1);
                    int c0 = f0 < 0.5f ? 0xd988ff : 0xffd288;
                    int c1 = f1 < 0.7f ? 0xffc8a8 : 0xfff8e8;
                    quad(b, mat, p0.subtract(side.scale(w0)), p0.add(side.scale(w0)),
                            p1.add(side.scale(w1)), p1.subtract(side.scale(w1)), c0, a0, c1, a1);
                }

                // Bright sparkling star head diamond.
                if (age <= m.durationTicks()) {
                    Vec3 hRel = head.subtract(cam);
                    float sz = 0.72f;
                    Vec3 rVec = new Vec3(right.x * sz, right.y * sz, right.z * sz);
                    Vec3 uVec = new Vec3(up.x * sz, up.y * sz, up.z * sz);
                    quad(b, mat, hRel.subtract(rVec), hRel.add(uVec), hRel.add(rVec), hRel.subtract(uVec),
                            0xfff5d6, 255, 0xffffff, 255);
                    if (client.level.random.nextInt(3) == 0) {
                        client.level.addParticle(ParticleTypes.END_ROD, head.x, head.y, head.z, 0, -0.02, 0);
                    }
                }
                drew = true;
            }
            if (drew) BufferUploader.drawWithShader(b.end());
            else b.end().release();
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private static Vec3 pointAt(MeteorMessage m, float t) {
        double x = Mth.lerp(t, m.startX(), m.endX());
        double z = Mth.lerp(t, m.startZ(), m.endZ());
        // Slight graceful celestial arc above the straight line.
        double y = Mth.lerp(t, m.startY(), m.endY()) + Math.sin(t * Math.PI) * 5.0;
        return new Vec3(x, y, z);
    }

    private static void quad(BufferBuilder b, Matrix4f mat, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
                             int c0, int a0, int c1, int a1) {
        b.vertex(mat, (float) p0.x, (float) p0.y, (float) p0.z).color(c0 >> 16 & 255, c0 >> 8 & 255, c0 & 255, a0).endVertex();
        b.vertex(mat, (float) p1.x, (float) p1.y, (float) p1.z).color(c0 >> 16 & 255, c0 >> 8 & 255, c0 & 255, a0).endVertex();
        b.vertex(mat, (float) p2.x, (float) p2.y, (float) p2.z).color(c1 >> 16 & 255, c1 >> 8 & 255, c1 & 255, a1).endVertex();
        b.vertex(mat, (float) p3.x, (float) p3.y, (float) p3.z).color(c1 >> 16 & 255, c1 >> 8 & 255, c1 & 255, a1).endVertex();
    }

    private MeteorRenderer() {}
}
