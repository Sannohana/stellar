package stellar.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent.Stage;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import stellar.StellarEffect;

@EventBusSubscriber(
    modid = "stellar_spells",
    value = {Dist.CLIENT}
)
public final class StellarSky {
    private static final ResourceLocation BEAM_TEX = new ResourceLocation("stellar_spells",
            "textures/entity/starlight_beam.png");
    private static final int FULL_BRIGHT = 0xf000f0;
    private static final int CHARGE_TIMEOUT = 8;
    private static final float IMPACT_DURATION = 28.0F;
    private static final double ZENITH_Y = 56.0;
    private static final int[] PALETTE = {0xffe6a8, 0xffb899, 0xb589ff, 0x76b6ff, 0x66eeff};
    private static final int WHITE = 0xffffff;
    private static final int PALE_GOLD = 0xfff7d6;
    private static final int GOLD = 0xffe6a3;
    private static final int CYAN = 0x7aefff;
    private static final int VIOLET = 0xbc8fff;
    private static final LinkedHashMap<Integer, Active> charges = new LinkedHashMap<>();
    private static final List<Active> impacts = new ArrayList<>();
    private static ClientLevel world;
    private static BooleanSupplier shaderActiveProbe;
    private static final int RING_SIDES = 64;
    private static final double[] cos = new double[RING_SIDES + 1];
    private static final double[] sin = new double[RING_SIDES + 1];

    private static boolean isShaderPackInUse() {
        if (shaderActiveProbe == null) {
            shaderActiveProbe = detectShaderProbe();
        }

        return shaderActiveProbe.getAsBoolean();
    }

    private static BooleanSupplier detectShaderProbe() {
        for (String apiName : new String[]{"net.irisshaders.iris.api.v0.IrisApi", "net.coderbot.iris.api.v0.IrisApi"}) {
            try {
                Class<?> apiClass = Class.forName(apiName);
                Object instance = apiClass.getMethod("getInstance").invoke(null);
                Method probe = apiClass.getMethod("isShaderPackInUse");
                return () -> {
                    try {
                        return (boolean) probe.invoke(instance);
                    } catch (ReflectiveOperationException unavailable) {
                        return false;
                    }
                };
            } catch (ReflectiveOperationException missingApi) {
                // Try the other Iris API package used on this Minecraft version.
            }
        }

        return () -> false;
    }

    private static void setWorld(ClientLevel level) {
        if (world != level) {
            charges.clear();
            impacts.clear();
            world = level;
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel level && world == level) {
            setWorld(null);
        }
    }

    public static void accept(StellarEffect effect) {
        setWorld(Minecraft.getInstance().level);
        if (world != null) {
            long tick = world.getGameTime();
            if (effect.impact()) {
                charges.remove(effect.caster());
                impacts.add(new Active(effect, tick));
                if (impacts.size() > 32) {
                    impacts.remove(0);
                }

                spawnImpactParticles(effect);
            } else {
                charges.put(effect.caster(), new Active(effect, tick));
                if (charges.size() > 32) {
                    charges.remove(charges.keySet().iterator().next());
                }

                spawnChargeParticles(effect);
            }
        }
    }

    private static void spawnChargeParticles(StellarEffect effect) {
        Entity target = world.getEntity(effect.target());
        double x = target != null ? target.getX() : effect.x();
        double y = target != null ? target.getY() : effect.y();
        double z = target != null ? target.getZ() : effect.z();
        double radius = 1.2 + 2.0 * Math.sin((double)effect.progress() * Math.PI);

        for (int i = 0; i < 6; ++i) {
            double angle = ((double)effect.progress() * 7.0 + (double)i * 1.047) % (Math.PI * 2D);
            double particleX = x + radius * Math.cos(angle);
            double particleZ = z + radius * Math.sin(angle);
            double particleY = y + (double)effect.height() + 2.4 + (double)(i % 3) * 0.45;
            world.addParticle(i % 2 == 0 ? ParticleTypes.FIREWORK : ParticleTypes.END_ROD, true, particleX, particleY,
                    particleZ, -Math.sin(angle) * 0.05, 0.05, Math.cos(angle) * 0.05);
        }
    }

    private static void spawnImpactParticles(StellarEffect effect) {
        for (int i = 0; i < 36; ++i) {
            double angle = (double)i * 0.17453292519943295;
            double speed = 0.18 + (double)(i % 5) * 0.09;
            world.addParticle(i % 2 == 0 ? ParticleTypes.FIREWORK : ParticleTypes.END_ROD, true,
                    effect.x() + Math.cos(angle) * 2.1, effect.y() + 0.35, effect.z() + Math.sin(angle) * 2.1,
                    Math.cos(angle) * speed, 0.08 + (double)(i % 4) * 0.07, Math.sin(angle) * speed);
        }

        for (int j = 0; j < 28; ++j) {
            double phase = (double)j * 1.15;
            double height = effect.y() + 1.5 + (double)j * 1.9;
            world.addParticle(j % 2 == 0 ? ParticleTypes.FIREWORK : ParticleTypes.GLOW, true,
                    effect.x() + Math.cos(phase) * (1.6 + (double)(j % 3) * 0.55), height,
                    effect.z() + Math.sin(phase) * (1.6 + (double)(j % 3) * 0.55), -Math.sin(phase) * 0.04, 0.04,
                    Math.cos(phase) * 0.04);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != Stage.AFTER_BLOCK_ENTITIES || (charges.isEmpty() && impacts.isEmpty())) return;
        Minecraft minecraft = Minecraft.getInstance();
        setWorld(minecraft.level);
        if (world == null || (charges.isEmpty() && impacts.isEmpty())) return;

        float partialTick = event.getPartialTick();
        long tick = world.getGameTime();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        Vec3 camera = event.getCamera().getPosition();
        Quaternionf rotation = event.getCamera().rotation();
        Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(rotation);
        Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(rotation);
        PoseStack poses = event.getPoseStack();
        RenderType solid = RenderType.beaconBeam(BEAM_TEX, false);
        VertexConsumer solidBuffer = buffers.getBuffer(solid);
        renderCharges(poses, camera, right, up, partialTick, tick, solidBuffer, false);
        renderImpacts(poses, camera, right, up, partialTick, tick, solidBuffer, false);
        buffers.endBatch(solid);
        if (!isShaderPackInUse()) {
            RenderType glow = RenderType.beaconBeam(BEAM_TEX, true);
            VertexConsumer glowBuffer = buffers.getBuffer(glow);
            renderCharges(poses, camera, right, up, partialTick, tick, glowBuffer, true);
            renderImpacts(poses, camera, right, up, partialTick, tick, glowBuffer, true);
            buffers.endBatch(glow);
        }
    }

    private static void renderCharges(PoseStack poses, Vec3 camera, Vector3f right, Vector3f up, float partialTick,
            long tick, VertexConsumer buffer, boolean glow) {
        Iterator<Active> iterator = charges.values().iterator();

        while (iterator.hasNext()) {
            Active active = iterator.next();
            StellarEffect effect = active.effect();
            float age = (float)(tick - active.tick()) + partialTick;
            if (age >= CHARGE_TIMEOUT) {
                iterator.remove();
            } else {
                Entity target = world.getEntity(effect.target());
                double x = effect.x();
                double y = effect.y();
                double z = effect.z();
                if (target != null) {
                    Vec3 position = target.getPosition(partialTick);
                    x = position.x;
                    y = position.y;
                    z = position.z;
                }

                float progress = clamp(effect.progress() + age / (float)effect.duration(), 0.0F, 1.0F);
                float time = (float)(tick % 24000L) + partialTick;
                poses.pushPose();
                poses.translate(x - camera.x, y - camera.y, z - camera.z);
                PoseStack.Pose pose = poses.last();
                Mesh mesh = new Mesh(buffer, pose.pose(), pose.normal(), right, up);
                if (glow) {
                    mesh.chargeGlow(effect.height(), progress, time);
                } else {
                    mesh.charge(effect.height(), progress, time);
                }

                poses.popPose();
            }
        }
    }

    private static void renderImpacts(PoseStack poses, Vec3 camera, Vector3f right, Vector3f up, float partialTick,
            long tick, VertexConsumer buffer, boolean glow) {
        Iterator<Active> iterator = impacts.iterator();

        while (iterator.hasNext()) {
            Active active = iterator.next();
            StellarEffect effect = active.effect();
            float age = (float)(tick - active.tick()) + partialTick;
            if (age >= IMPACT_DURATION) {
                iterator.remove();
            } else {
                poses.pushPose();
                poses.translate(effect.x() - camera.x, effect.y() - camera.y, effect.z() - camera.z);
                PoseStack.Pose pose = poses.last();
                Mesh mesh = new Mesh(buffer, pose.pose(), pose.normal(), right, up);
                if (glow) {
                    mesh.impactGlow(age);
                } else {
                    mesh.impact(age, effect.caster());
                }

                poses.popPose();
            }
        }
    }

    private static int palette(double phase) {
        double cycle = phase - Math.floor(phase);
        double scaled = cycle * (double)PALETTE.length;
        int index = (int)Math.floor(scaled) % PALETTE.length;
        int next = (index + 1) % PALETTE.length;
        float fraction = (float)(scaled - Math.floor(scaled));
        float blend = fraction * fraction * (3.0F - 2.0F * fraction);
        return lerpRgb(PALETTE[index], PALETTE[next], blend);
    }

    private static int lerpRgb(int start, int end, float blend) {
        int startR = start >> 16 & 255;
        int startG = start >> 8 & 255;
        int startB = start & 255;
        int endR = end >> 16 & 255;
        int endG = end >> 8 & 255;
        int endB = end & 255;
        int r = Math.round((float)startR + (float)(endR - startR) * blend);
        int g = Math.round((float)startG + (float)(endG - startG) * blend);
        int b = Math.round((float)startB + (float)(endB - startB) * blend);
        return r << 16 | g << 8 | b;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double lerp(double t, double start, double end) {
        return start + (end - start) * t;
    }

    private static int scaleRgb(int rgb, float brightness) {
        float scale = clamp(brightness, 0.0F, 1.0F);
        int r = Math.round((float)(rgb >> 16 & 255) * scale);
        int g = Math.round((float)(rgb >> 8 & 255) * scale);
        int b = Math.round((float)(rgb & 255) * scale);
        return r << 16 | g << 8 | b;
    }

    private static float smoothstep(float start, float end, float value) {
        float t = clamp((value - start) / (end - start), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static double hash(int seed, int index, int salt) {
        int bits = seed * 374761393 + index * 668265263 + salt * Integer.MAX_VALUE;
        bits = (bits ^ bits >> 13) * 1274126177;
        return (double)((bits ^ bits >> 16) & Integer.MAX_VALUE) / (double)Integer.MAX_VALUE;
    }

    static {
        for (int i = 0; i <= RING_SIDES; ++i) {
            double angle = (double)i * 2.0 * Math.PI / (double) RING_SIDES;
            cos[i] = Math.cos(angle);
            sin[i] = Math.sin(angle);
        }
    }

    private static record Active(StellarEffect effect, long tick) {
    }

    private static record Mesh(VertexConsumer buffer, Matrix4f matrix, Matrix3f normalMatrix, Vector3f camRight,
            Vector3f camUp) {
        private void vertex(double x, double y, double z, float u, float v, int rgb, float alpha, float nx, float ny,
                float nz) {
            int r = rgb >> 16 & 255;
            int g = rgb >> 8 & 255;
            int b = rgb & 255;
            int a = clamp(Math.round(255.0F * alpha), 0, 255);
            buffer.vertex(matrix, (float)x, (float)y, (float)z)
                    .color(r, g, b, a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(FULL_BRIGHT)
                    .normal(normalMatrix, nx, ny, nz).endVertex();
        }

        private void quadUv(
                double x0, double y0, double z0, float u0, float v0, int color0,
                double x1, double y1, double z1, float u1, float v1, int color1,
                double x2, double y2, double z2, float u2, float v2, int color2,
                double x3, double y3, double z3, float u3, float v3, int color3,
                float alpha) {
            double abX = x1 - x0;
            double abY = y1 - y0;
            double abZ = z1 - z0;
            double adX = x3 - x0;
            double adY = y3 - y0;
            double adZ = z3 - z0;
            double crossX = abY * adZ - abZ * adY;
            double crossY = abZ * adX - abX * adZ;
            double crossZ = abX * adY - abY * adX;
            double length = Math.sqrt(crossX * crossX + crossY * crossY + crossZ * crossZ);
            float nx = length > 1.0E-6D ? (float)(crossX / length) : 0.0F;
            float ny = length > 1.0E-6D ? (float)(crossY / length) : 1.0F;
            float nz = length > 1.0E-6D ? (float)(crossZ / length) : 0.0F;
            vertex(x0, y0, z0, u0, v0, color0, alpha, nx, ny, nz);
            vertex(x1, y1, z1, u1, v1, color1, alpha, nx, ny, nz);
            vertex(x2, y2, z2, u2, v2, color2, alpha, nx, ny, nz);
            vertex(x3, y3, z3, u3, v3, color3, alpha, nx, ny, nz);
        }

        private void quadDoubleUv(
                double x0, double y0, double z0, float u0, float v0, int color0,
                double x1, double y1, double z1, float u1, float v1, int color1,
                double x2, double y2, double z2, float u2, float v2, int color2,
                double x3, double y3, double z3, float u3, float v3, int color3,
                float alpha) {
            quadUv(
                    x0, y0, z0, u0, v0, color0,
                    x1, y1, z1, u1, v1, color1,
                    x2, y2, z2, u2, v2, color2,
                    x3, y3, z3, u3, v3, color3,
                    alpha);
            quadUv(
                    x3, y3, z3, u3, v3, color3,
                    x2, y2, z2, u2, v2, color2,
                    x1, y1, z1, u1, v1, color1,
                    x0, y0, z0, u0, v0, color0,
                    alpha);
        }

        private void quadDouble(
                double x0, double y0, double z0, int color0,
                double x1, double y1, double z1, int color1,
                double x2, double y2, double z2, int color2,
                double x3, double y3, double z3, int color3,
                float alpha) {
            quadDoubleUv(
                    x0, y0, z0, 0.5F, 0.5F, color0,
                    x1, y1, z1, 0.5F, 0.5F, color1,
                    x2, y2, z2, 0.5F, 0.5F, color2,
                    x3, y3, z3, 0.5F, 0.5F, color3,
                    alpha);
        }

        private void ring(double y, double radius, double width, double tilt, double angle, double hue, double cycles,
                float brightness, float alpha, boolean highlight) {
            if (radius <= 0.02 || width <= 0.004 || brightness <= 0.01F) return;

            double inner = Math.max(0.01, radius - width);
            double mid = 0.5 * (radius + inner);
            double cosTilt = Math.cos(angle);
            double sinTilt = Math.sin(angle);
            float vOffset = (float)(hue * 2.5);

            for (int i = 0; i < RING_SIDES; ++i) {
                int next = i + 1;
                double y0 = y + tilt * (cos[i] * cosTilt + sin[i] * sinTilt);
                double y1 = y + tilt * (cos[next] * cosTilt + sin[next] * sinTilt);
                int color0 = palette(hue + (double)i / (double) RING_SIDES * cycles);
                int color1 = palette(hue + (double)next / (double) RING_SIDES * cycles);
                int edge0 = scaleRgb(color0, brightness);
                int edge1 = scaleRgb(color1, brightness);
                float v0 = vOffset + (float)i * 0.12F;
                float v1 = vOffset + (float)next * 0.12F;
                if (highlight) {
                    int center0 = scaleRgb(lerpRgb(color0, WHITE, 0.72F), brightness);
                    int center1 = scaleRgb(lerpRgb(color1, WHITE, 0.72F), brightness);
                    quadDoubleUv(
                            radius * cos[i], y0, radius * sin[i], 0.0F, v0, edge0,
                            radius * cos[next], y1, radius * sin[next], 0.0F, v1, edge1,
                            mid * cos[next], y1, mid * sin[next], 0.5F, v1, center1,
                            mid * cos[i], y0, mid * sin[i], 0.5F, v0, center0,
                            alpha);
                    quadDoubleUv(
                            mid * cos[i], y0, mid * sin[i], 0.5F, v0, center0,
                            mid * cos[next], y1, mid * sin[next], 0.5F, v1, center1,
                            inner * cos[next], y1, inner * sin[next], 1.0F, v1, edge1,
                            inner * cos[i], y0, inner * sin[i], 1.0F, v0, edge0,
                            alpha);
                } else {
                    quadDoubleUv(
                            radius * cos[i], y0, radius * sin[i], 0.1F, v0, edge0,
                            radius * cos[next], y1, radius * sin[next], 0.1F, v1, edge1,
                            inner * cos[next], y1, inner * sin[next], 0.9F, v1, edge1,
                            inner * cos[i], y0, inner * sin[i], 0.9F, v0, edge0,
                            alpha);
                }
            }
        }

        private void prism(double bottom, double top, double lowerRadius, double upperRadius, int sides,
                double rotation, int lowerColor, int upperColor, float alpha) {
            if (lowerRadius <= 0.01 && upperRadius <= 0.01) return;

            double step = (Math.PI * 2D) / (double)sides;

            for (int i = 0; i < sides; ++i) {
                double angle0 = rotation + (double)i * step;
                double angle1 = rotation + (double)(i + 1) * step;
                double cos0 = Math.cos(angle0);
                double sin0 = Math.sin(angle0);
                double cos1 = Math.cos(angle1);
                double sin1 = Math.sin(angle1);
                quadUv(
                        lowerRadius * cos0, bottom, lowerRadius * sin0, 0.5F, 0.0F, lowerColor,
                        upperRadius * cos0, top, upperRadius * sin0, 0.5F, 4.0F, upperColor,
                        upperRadius * cos1, top, upperRadius * sin1, 0.5F, 4.0F, upperColor,
                        lowerRadius * cos1, bottom, lowerRadius * sin1, 0.5F, 0.0F, lowerColor,
                        alpha);
            }
        }

        private void coreColumn(double bottom, double top, float scale, float brightness, double age) {
            int bands = 20;
            int sides = 10;
            double innerRadius = 0.27 * (double)scale;
            double outerRadius = 0.48 * (double)scale;
            double rotation = age * 0.22;

            for (int band = 0; band < bands; ++band) {
                double t0 = (double)band / (double)bands;
                double t1 = (double)(band + 1) / (double)bands;
                double y0 = lerp(t0, bottom, top);
                double y1 = lerp(t1, bottom, top);
                float pulse0 = (float)Math.pow(0.5 + 0.5 * Math.sin(t0 * 14.0 - age * 1.3), 2.0);
                float pulse1 = (float)Math.pow(0.5 + 0.5 * Math.sin(t1 * 14.0 - age * 1.3), 2.0);
                int color0 = scaleRgb(lerpRgb(PALE_GOLD, WHITE, 0.58F + 0.42F * pulse0), brightness);
                int color1 = scaleRgb(lerpRgb(PALE_GOLD, WHITE, 0.58F + 0.42F * pulse1), brightness);
                float v0 = (float)(t0 * 7.0 - age * 0.55);
                float v1 = (float)(t1 * 7.0 - age * 0.55);
                double angleStep = (Math.PI * 2D) / (double)sides;

                for (int side = 0; side < sides; ++side) {
                    double angle0 = rotation + (double)side * angleStep;
                    double angle1 = rotation + (double)(side + 1) * angleStep;
                    quadUv(
                            innerRadius * Math.cos(angle0), y0, innerRadius * Math.sin(angle0), 0.3F, v0, color0,
                            innerRadius * Math.cos(angle0), y1, innerRadius * Math.sin(angle0), 0.3F, v1, color1,
                            innerRadius * Math.cos(angle1), y1, innerRadius * Math.sin(angle1), 0.7F, v1, color1,
                            innerRadius * Math.cos(angle1), y0, innerRadius * Math.sin(angle1), 0.7F, v0, color0,
                            1.0F);
                }
            }

            int fins = 6;

            for (int fin = 0; fin < fins; ++fin) {
                double angle = rotation * 0.8 + (double)fin * Math.PI / 3.0;
                double cosAngle = Math.cos(angle);
                double sinAngle = Math.sin(angle);
                double offsetX = -sinAngle * 0.04 * (double)scale;
                double offsetZ = cosAngle * 0.04 * (double)scale;
                double tipRadius = outerRadius + (fin % 2 == 0 ? 0.34 : 0.22) * (double)scale;
                int tipColor = scaleRgb(fin % 2 == 0 ? GOLD : lerpRgb(GOLD, CYAN, 0.35F), brightness * 0.92F);
                int coreColor = scaleRgb(WHITE, brightness);
                quadDoubleUv(
                        innerRadius * cosAngle - offsetX, bottom, innerRadius * sinAngle - offsetZ, 0.5F, 0.0F, coreColor,
                        tipRadius * cosAngle, bottom, tipRadius * sinAngle, 0.05F, 0.0F, tipColor,
                        tipRadius * cosAngle, top, tipRadius * sinAngle, 0.05F, 8.0F, tipColor,
                        innerRadius * cosAngle - offsetX, top, innerRadius * sinAngle - offsetZ, 0.5F, 8.0F, coreColor,
                        1.0F);
            }
        }

        private void lineSegment(double x0, double y0, double z0, double x1, double y1, double z1, double width,
                int color0, int color1, float alpha) {
            double dx = x1 - x0;
            double dy = y1 - y0;
            double dz = z1 - z0;
            double horizontal = Math.hypot(dx, dz);
            double wingX;
            double wingY;
            double wingZ;
            double crossX;
            double crossY;
            double crossZ;
            if (horizontal > 1.0E-4D) {
                wingX = -dz / horizontal * width;
                wingY = 0.0;
                wingZ = dx / horizontal * width;
                crossX = 0.0;
                crossY = width;
                crossZ = 0.0;
            } else {
                wingX = width;
                wingY = 0.0;
                wingZ = 0.0;
                crossX = 0.0;
                crossY = 0.0;
                crossZ = width;
            }

            quadDouble(
                    x0 - wingX, y0 - wingY, z0 - wingZ, color0,
                    x0 + wingX, y0 + wingY, z0 + wingZ, color0,
                    x1 + wingX, y1 + wingY, z1 + wingZ, color1,
                    x1 - wingX, y1 - wingY, z1 - wingZ, color1,
                    alpha);
            quadDouble(
                    x0 - crossX, y0 - crossY, z0 - crossZ, color0,
                    x0 + crossX, y0 + crossY, z0 + crossZ, color0,
                    x1 + crossX, y1 + crossY, z1 + crossZ, color1,
                    x1 - crossX, y1 - crossY, z1 - crossZ, color1,
                    alpha);
        }

        private void billboardStar(double x, double y, double z, double size, double rotation, int centerColor,
                int tipColor, int diagonalColor, float alpha) {
            if (size <= 0.015) return;

            double cosRot = Math.cos(rotation);
            double sinRot = Math.sin(rotation);
            double rightX = (double)camRight.x * cosRot - (double)camUp.x * sinRot;
            double rightY = (double)camRight.y * cosRot - (double)camUp.y * sinRot;
            double rightZ = (double)camRight.z * cosRot - (double)camUp.z * sinRot;
            double upX = (double)camRight.x * sinRot + (double)camUp.x * cosRot;
            double upY = (double)camRight.y * sinRot + (double)camUp.y * cosRot;
            double upZ = (double)camRight.z * sinRot + (double)camUp.z * cosRot;
            double halfWidth = size * 0.095;
            double shortRay = size * 0.44;
            double shortWidth = size * 0.055;

            for (int i = 0; i < 4; ++i) {
                double cosAngle = Math.cos((double)i * Math.PI * 0.5);
                double sinAngle = Math.sin((double)i * Math.PI * 0.5);
                double rayX = rightX * cosAngle + upX * sinAngle;
                double rayY = rightY * cosAngle + upY * sinAngle;
                double rayZ = rightZ * cosAngle + upZ * sinAngle;
                double sideX = -rightX * sinAngle + upX * cosAngle;
                double sideY = -rightY * sinAngle + upY * cosAngle;
                double sideZ = -rightZ * sinAngle + upZ * cosAngle;
                quadDouble(
                        x, y, z, centerColor,
                        x + rayX * size * 0.22 + sideX * halfWidth, y + rayY * size * 0.22 + sideY * halfWidth, z + rayZ * size * 0.22 + sideZ * halfWidth, centerColor,
                        x + rayX * size, y + rayY * size, z + rayZ * size, tipColor,
                        x + rayX * size * 0.22 - sideX * halfWidth, y + rayY * size * 0.22 - sideY * halfWidth, z + rayZ * size * 0.22 - sideZ * halfWidth, centerColor,
                        alpha);
            }

            for (int j = 0; j < 4; ++j) {
                double angle = (Math.PI / 4D) + (double)j * Math.PI * 0.5;
                double cosDiag = Math.cos(angle);
                double sinDiag = Math.sin(angle);
                double diagX = rightX * cosDiag + upX * sinDiag;
                double diagY = rightY * cosDiag + upY * sinDiag;
                double diagZ = rightZ * cosDiag + upZ * sinDiag;
                double edgeX = -rightX * sinDiag + upX * cosDiag;
                double edgeY = -rightY * sinDiag + upY * cosDiag;
                double edgeZ = -rightZ * sinDiag + upZ * cosDiag;
                quadDouble(
                        x, y, z, centerColor,
                        x + diagX * shortRay * 0.28 + edgeX * shortWidth, y + diagY * shortRay * 0.28 + edgeY * shortWidth, z + diagZ * shortRay * 0.28 + edgeZ * shortWidth, centerColor,
                        x + diagX * shortRay, y + diagY * shortRay, z + diagZ * shortRay, diagonalColor,
                        x + diagX * shortRay * 0.28 - edgeX * shortWidth, y + diagY * shortRay * 0.28 - edgeY * shortWidth, z + diagZ * shortRay * 0.28 - edgeZ * shortWidth, centerColor,
                        alpha);
            }
        }

        private void diamondShard(double x, double y, double z, double height, double width, int tipColor,
                int edgeColor, float alpha) {
            if (height <= 0.01 || width <= 0.005) return;

            double rightX = (double)camRight.x * width;
            double rightY = (double)camRight.y * width;
            double rightZ = (double)camRight.z * width;
            double upX = (double)camUp.x * height;
            double upY = (double)camUp.y * height;
            double upZ = (double)camUp.z * height;
            quadDouble(
                    x - rightX, y - rightY, z - rightZ, edgeColor,
                    x + upX, y + upY, z + upZ, tipColor,
                    x + rightX, y + rightY, z + rightZ, edgeColor,
                    x - upX, y - upY, z - upZ, edgeColor,
                    alpha);
        }

        private void helicalRibbon(double bottom, double top, double radius0, double radius1, double startAngle,
                double turns, double rotation, double width, double hue, double cycles, double scroll, int segments,
                float brightness, float whiteMix, double time, int strand, boolean highlight, float alpha) {
            if (top - bottom < 0.2 || width < 0.004 || brightness <= 0.01F) return;

            for (int i = 0; i < segments; ++i) {
                double t0 = (double)i / (double)segments;
                double t1 = (double)(i + 1) / (double)segments;
                double y0 = lerp(t0, bottom, top);
                double y1 = lerp(t1, bottom, top);
                double r0 = lerp(t0, radius0, radius1);
                double r1 = lerp(t1, radius0, radius1);
                double width0 = width * Math.max(0.32, Math.min(1.0, Math.min(t0 * 16.0, (1.0 - t0) * 16.0)));
                double width1 = width * Math.max(0.32, Math.min(1.0, Math.min(t1 * 16.0, (1.0 - t1) * 16.0)));
                double angle0 = startAngle + rotation + turns * Math.PI * 2.0 * t0;
                double angle1 = startAngle + rotation + turns * Math.PI * 2.0 * t1;
                int color0 = palette(hue + t0 * cycles - scroll);
                int color1 = palette(hue + t1 * cycles - scroll);
                int edge0 = scaleRgb(color0, brightness);
                int edge1 = scaleRgb(color1, brightness);
                float v0 = (float)(t0 * 6.0 - scroll * 3.5);
                float v1 = (float)(t1 * 6.0 - scroll * 3.5);
                if (highlight) {
                    float pulse0 = (float)Math.pow(0.5 + 0.5 * Math.sin(t0 * 15.0 - time * 1.4 + (double)strand * 1.7),
                            3.0);
                    float pulse1 = (float)Math.pow(0.5 + 0.5 * Math.sin(t1 * 15.0 - time * 1.4 + (double)strand * 1.7),
                            3.0);
                    int core0 = scaleRgb(lerpRgb(color0, WHITE, clamp(whiteMix + (1.0F - whiteMix) * pulse0 * 0.9F, 0.0F, 1.0F)),
                            brightness);
                    int core1 = scaleRgb(lerpRgb(color1, WHITE, clamp(whiteMix + (1.0F - whiteMix) * pulse1 * 0.9F, 0.0F, 1.0F)),
                            brightness);
                    double x0 = r0 * Math.cos(angle0);
                    double z0 = r0 * Math.sin(angle0);
                    double x1 = r1 * Math.cos(angle1);
                    double z1 = r1 * Math.sin(angle1);
                    quadDoubleUv(
                            r0 * Math.cos(angle0 - width0), y0, r0 * Math.sin(angle0 - width0), 0.0F, v0, edge0,
                            x0, y0, z0, 0.5F, v0, core0,
                            x1, y1, z1, 0.5F, v1, core1,
                            r1 * Math.cos(angle1 - width1), y1, r1 * Math.sin(angle1 - width1), 0.0F, v1, edge1,
                            alpha);
                    quadDoubleUv(
                            x0, y0, z0, 0.5F, v0, core0,
                            r0 * Math.cos(angle0 + width0), y0, r0 * Math.sin(angle0 + width0), 1.0F, v0, edge0,
                            r1 * Math.cos(angle1 + width1), y1, r1 * Math.sin(angle1 + width1), 1.0F, v1, edge1,
                            x1, y1, z1, 0.5F, v1, core1,
                            alpha);
                } else {
                    quadDoubleUv(
                            r0 * Math.cos(angle0 - width0), y0, r0 * Math.sin(angle0 - width0), 0.35F, v0, edge0,
                            r0 * Math.cos(angle0 + width0), y0, r0 * Math.sin(angle0 + width0), 0.65F, v0, edge0,
                            r1 * Math.cos(angle1 + width1), y1, r1 * Math.sin(angle1 + width1), 0.65F, v1, edge1,
                            r1 * Math.cos(angle1 - width1), y1, r1 * Math.sin(angle1 - width1), 0.35F, v1, edge1,
                            alpha);
                }
            }
        }

        private void lightningBolt(double bottom, double top, double radius, double rotation, int bolt, int seed,
                float scale, float brightness, float alpha) {
            if (top - bottom < 4.0 || scale <= 0.08F || brightness <= 0.05F) return;

            int segments = 18;
            double prevX = 0.0;
            double prevY = 0.0;
            double prevZ = 0.0;
            double prevOuterX = 0.0;
            double prevOuterZ = 0.0;
            int prevColor = WHITE;
            int prevOuterColor = VIOLET;

            for (int i = 0; i <= segments; ++i) {
                double t = (double)i / (double)segments;
                double y = lerp(t, bottom, top);
                double radialJitter = (hash(bolt, i, seed) - 0.5) * 1.1;
                double angleJitter = (hash(bolt + 31, i, seed) - 0.5) * 0.65;
                double r = radius + radialJitter;
                double angle = rotation + t * Math.PI * 1.5 + angleJitter;
                double x = r * Math.cos(angle);
                double z = r * Math.sin(angle);
                double outerX = x + Math.cos(angle + 1.2) * 0.11;
                double outerZ = z + Math.sin(angle + 1.2) * 0.11;
                int color = scaleRgb(lerpRgb(CYAN, WHITE, 0.65F), brightness);
                int outerColor = scaleRgb(palette(0.45 + t * 0.65 + (double)bolt * 0.2), brightness);
                if (i > 0) {
                    lineSegment(prevX, prevY, prevZ, x, y, z, 0.042 * (double)scale, prevColor, color, alpha);
                    lineSegment(prevOuterX, prevY, prevOuterZ, outerX, y, outerZ, 0.028 * (double)scale,
                            prevOuterColor, outerColor, alpha);
                    if (i > 3 && i < segments - 3 && hash(bolt + 97, i, seed) > 0.72) {
                        double branchAngle = angle + (hash(bolt + 53, i, seed) - 0.5) * 1.1;
                        double branchRadius = r + 0.65 + hash(bolt + 71, i, seed) * 0.65;
                        double branchY = y - (1.3 + hash(bolt + 19, i, seed) * 2.0);
                        lineSegment(x, y, z, branchRadius * Math.cos(branchAngle), branchY,
                                branchRadius * Math.sin(branchAngle), 0.026 * (double)scale, color,
                                scaleRgb(VIOLET, brightness * 0.75F), alpha);
                    }
                }

                prevX = x;
                prevY = y;
                prevZ = z;
                prevOuterX = outerX;
                prevOuterZ = outerZ;
                prevColor = color;
                prevOuterColor = outerColor;
            }
        }

        private void charge(float height, float progress, float time) {
            double rotation = (double)time * 0.095 + (double)progress * 5.0;
            double hue = (double)time * 0.032;
            double pulse = 0.85 + 0.25 * Math.sin((double)time * 0.45);
            double starSize = (0.58 + 0.16 * Math.sin((double)progress * Math.PI)) * pulse;
            billboardStar(0.0, (double)height + 0.72, 0.0, starSize, rotation * 0.35, WHITE, GOLD, CYAN, 1.0F);
            float opening = smoothstep(0.0F, 0.45F, progress);
            double floorRadius = 1.2 + 2.0 * (double)opening;
            ring(0.14, floorRadius, 0.11, 0.0, 0.0, hue, 1.5, 0.72F + 0.28F * progress, 0.95F, true);
            double ringY = (double)height + 3.0;
            double ringRadius = 1.15 + 2.35 * Math.sin((double)progress * Math.PI);
            ring(ringY, ringRadius, 0.12, 0.52, rotation, hue, 2.0, 0.96F, 0.95F, true);
            ring(ringY, ringRadius * 0.8, 0.1, -0.52, rotation * 1.15, hue + 0.5, 2.0, 0.96F, 0.95F, true);
            int connectedStars = (int)Math.ceil((double)progress * 6.0);

            for (int i = 0; i < 6; ++i) {
                double angle = rotation + (double)i * Math.PI / 3.0;
                double x = ringRadius * Math.cos(angle);
                double y = ringY + 0.52 * Math.cos(angle - rotation);
                double z = ringRadius * Math.sin(angle);
                int color = palette(hue + (double)i / 6.0);
                double twinkle = 0.7 + 0.45 * Math.sin((double)time * 0.55 + (double)i * 1.1);
                billboardStar(x, y, z, 0.34 * twinkle, -rotation * 0.4 + (double)i, WHITE, color, GOLD, 1.0F);
                if (i < connectedStars) {
                    double nextAngle = angle + 2.0943951023931953;
                    double nextX = ringRadius * Math.cos(nextAngle);
                    double nextY = ringY + 0.52 * Math.cos(nextAngle - rotation);
                    double nextZ = ringRadius * Math.sin(nextAngle);
                    lineSegment(x, y, z, nextX, nextY, nextZ, 0.025, lerpRgb(color, WHITE, 0.55F),
                            lerpRgb(palette(hue + (double)(i + 2) / 6.0), WHITE, 0.55F), 0.92F);
                }
            }

            int strands = 5;

            for (int strand = 0; strand < strands; ++strand) {
                double strandAngle = (double)strand * Math.PI * 2.0 / (double)strands;
                helicalRibbon(0.25, ringY + 0.6, floorRadius * 0.82, ringRadius * 0.72, strandAngle, 1.2,
                        rotation * 0.9, 0.045, (double)strand / (double)strands, 0.9, hue * 1.6, 28,
                        0.55F + 0.45F * progress, 0.65F, (double)time, strand, true, 0.9F);
            }

            float zenithProgress = smoothstep(0.08F, 0.92F, progress);
            if (zenithProgress > 0.02F) {
                float zenithBrightness = 0.42F + 0.58F * zenithProgress;
                double middleRadius = 3.35 * (double)zenithProgress;
                double outerRadius = 4.95 * (double)zenithProgress;
                double innerRadius = 1.75 * (double)zenithProgress;
                ring(ZENITH_Y, middleRadius, 0.14, 0.0, 0.0, -hue, 2.0, zenithBrightness, 0.95F, true);
                ring(56.32, outerRadius, 0.09, 0.0, 0.0, hue + 0.35, 3.0, zenithBrightness * 0.88F, 0.9F, true);
                ring(55.72, innerRadius, 0.08, 0.0, 0.0, hue + 0.6, 1.5, zenithBrightness, 0.95F, true);

                for (int ray = 0; ray < 6; ++ray) {
                    double rayAngle = -rotation * 0.75 + (double)ray * Math.PI / 3.0;
                    double outerX = middleRadius * Math.cos(rayAngle);
                    double outerZ = middleRadius * Math.sin(rayAngle);
                    double innerX = innerRadius * Math.cos(rayAngle + 0.45);
                    double innerZ = innerRadius * Math.sin(rayAngle + 0.45);
                    int rayColor = scaleRgb(palette(hue + (double)ray / 6.0), zenithBrightness);
                    lineSegment(outerX, ZENITH_Y, outerZ, innerX, 55.72, innerZ, 0.032, rayColor,
                            scaleRgb(WHITE, zenithBrightness), 0.9F);
                    billboardStar(outerX, ZENITH_Y, outerZ, 0.48 * (double)zenithProgress, rotation * 0.3 + (double)ray,
                            WHITE, rayColor, GOLD, 0.95F);
                }

                if (progress > 0.48F) {
                    float ribbonProgress = smoothstep(0.48F, 0.98F, progress);
                    double ribbonBottom = lerp((double)ribbonProgress, 52.0, ringY + 2.5);

                    for (int ribbon = 0; ribbon < 4; ++ribbon) {
                        double ribbonAngle = (double)ribbon * Math.PI * 2.0 / 4.0;
                        helicalRibbon(ribbonBottom, ZENITH_Y, 1.35, 2.4 * (double)zenithProgress, ribbonAngle, 1.3,
                                rotation * 1.4, 0.035, (double)ribbon / 4.0, 1.0, hue * 2.0, 28,
                                0.6F * ribbonProgress + 0.3F, 0.75F, (double)time, ribbon, false, 0.85F);
                    }
                }
            }
        }

        private void chargeGlow(float height, float progress, float time) {
            double rotation = (double)time * 0.095 + (double)progress * 5.0;
            double hue = (double)time * 0.032;
            double ringY = (double)height + 3.0;
            double radius = 1.15 + 2.35 * Math.sin((double)progress * Math.PI);
            ring(ringY, radius + 0.14, 0.42, 0.52, rotation, hue, 2.0, 0.35F, 0.28F, false);
            float zenithProgress = smoothstep(0.08F, 0.92F, progress);
            if (zenithProgress > 0.1F) {
                ring(ZENITH_Y, 3.35 * (double)zenithProgress + 0.2, 0.55, 0.0, 0.0, -hue, 2.0, 0.4F * zenithProgress,
                        0.32F, false);
            }
        }

        private void impact(float age, int caster) {
            float fall = clamp(age / 1.4F, 0.0F, 1.0F);
            double bottom = lerp((double)fall, ZENITH_Y, 0.12);
            float fade;
            if (age <= 14.0F) {
                fade = 1.0F;
            } else {
                float elapsed = clamp((age - 14.0F) / 14.0F, 0.0F, 1.0F);
                fade = (1.0F - elapsed) * (1.0F - elapsed);
            }

            if (fade <= 0.02F) return;

            float scale = 0.2F + 0.8F * fade;
            float brightness = Math.min(1.0F, 0.38F + 0.62F * fade);
            double rotation = (double)age * 0.24;
            double hue = (double)age * 0.085;
            coreColumn(bottom, 56.3, scale, brightness, (double)age);
            double fraction = (ZENITH_Y - bottom) / ZENITH_Y;
            int segments = Math.max(12, (int)Math.round(96.0 * fraction));
            int outerStrands = 6;

            for (int strand = 0; strand < outerStrands; ++strand) {
                double angle = (double)strand * Math.PI * 2.0 / (double)outerStrands;
                helicalRibbon(bottom, ZENITH_Y, 2.48, 2.48, angle, 2.2 * fraction, rotation, 0.112 * (double)scale,
                        (double)strand / (double)outerStrands, 1.45 * fraction, hue, segments, brightness, 0.66F,
                        (double)age, strand, true, 1.0F);
            }

            int innerStrands = 5;

            for (int inner = 0; inner < innerStrands; ++inner) {
                double innerAngle = (double)inner * Math.PI * 2.0 / (double)innerStrands + 0.35;
                helicalRibbon(bottom, ZENITH_Y, 2.12, 2.12, innerAngle, -2.4 * fraction, -rotation * 1.25,
                        0.072 * (double)scale, 0.5 + (double)inner / (double)innerStrands, 1.35 * fraction,
                        -hue * 0.85, segments, brightness * 0.95F, 0.62F, (double)age, inner + 10, true, 1.0F);
            }

            for (int filament = 0; filament < 3; ++filament) {
                double forwardAngle = (double)filament * Math.PI * 2.0 / 3.0 + 0.7;
                helicalRibbon(bottom, ZENITH_Y, 1.35, 1.35, forwardAngle, 3.2 * fraction, rotation * 1.9,
                        0.028 * (double)scale, 0.25 + (double)filament / 3.0, 1.9 * fraction, hue * 1.45, segments,
                        brightness, 0.85F, (double)age, filament + 20, false, 1.0F);
                double reverseAngle = (double)filament * Math.PI * 2.0 / 3.0 + 0.25;
                helicalRibbon(bottom, ZENITH_Y, 2.68, 2.68, reverseAngle, -1.75 * fraction, -rotation * 1.55,
                        0.024 * (double)scale, 0.7 + (double)filament / 3.0, 1.6 * fraction, -hue * 1.2, segments,
                        brightness, 0.88F, (double)age, filament + 30, false, 1.0F);
            }

            ring(ZENITH_Y, 3.38, 0.14 * (double)scale, 0.0, 0.0, -hue, 2.0, brightness, 1.0F, true);
            ring(56.35, 4.55 + (double)age * 0.04, 0.085 * (double)scale, 0.0, 0.0, hue + 0.4, 2.5,
                    brightness * 0.88F, 0.95F, true);

            for (double bandY : new double[]{14.0, 28.0, 42.0}) {
                if (bottom < bandY - 0.5) {
                    ring(bandY, 2.58, 0.048 * (double)scale, 0.0, 0.0, hue + bandY * 0.02, 2.0, brightness * 0.92F,
                            0.95F, true);
                }
            }

            if (fall >= 0.95F) {
                ring(0.14, 3.36, 0.14 * (double)scale, 0.0, 0.0, hue + 0.5, 2.0, brightness, 1.0F, true);
                ring(0.18, 2.82, 0.065 * (double)scale, 0.0, 0.0, -hue, 2.0, brightness * 0.9F, 0.95F, true);

                for (int spoke = 0; spoke < 12; ++spoke) {
                    double spokeAngle = rotation * 0.65 + (double)spoke * Math.PI / 6.0;
                    double fromRadius = 3.4;
                    double toRadius = 3.82 + 0.12 * Math.sin((double)age * 0.6 + (double)spoke);
                    int tipColor = scaleRgb(lerpRgb(palette(hue + (double)spoke / 12.0), WHITE, 0.5F), brightness);
                    lineSegment(fromRadius * Math.cos(spokeAngle), 0.16, fromRadius * Math.sin(spokeAngle),
                            toRadius * Math.cos(spokeAngle), 0.16, toRadius * Math.sin(spokeAngle),
                            0.028 * (double)scale, scaleRgb(WHITE, brightness), tipColor, 1.0F);
                }

                float waveFade = Math.max(0.0F, 1.0F - (age - 1.0F) / 27.0F);
                if (waveFade > 0.02F) {
                    ring(0.16, 3.3 + (double)age * 0.46, 0.18 * (double)waveFade, 0.0, 0.0, -hue, 2.0, waveFade,
                            0.95F, true);
                    if (age > 2.5F) {
                        float secondWaveFade = Math.max(0.0F, 1.0F - (age - 2.5F) / 25.5F);
                        ring(0.18, 2.7 + (double)(age - 2.5F) * 0.3, 0.1 * (double)secondWaveFade, 0.0, 0.0,
                                hue + 0.25, 2.0, secondWaveFade * 0.9F, 0.9F, true);
                    }
                }
            }

            int seed = (int)Math.floor((double)(age * 0.67F)) + caster * 17;

            for (int bolt = 0; bolt < 4; ++bolt) {
                double boltAngle = (double)bolt * (Math.PI / 2D) + rotation * 0.5;
                lightningBolt(Math.max(bottom + 1.0, 1.2), 55.0, 2.78, boltAngle, bolt, seed, scale, brightness,
                        1.0F);
            }

            renderSparkleStars(bottom, age, caster, scale, brightness, rotation, hue, fall >= 0.95F);
        }

        private void renderSparkleStars(double bottom, float age, int caster, float scale, float brightness,
                double rotation, double hue, boolean grounded) {
            int count = 34;

            for (int i = 0; i < count; ++i) {
                double heightSeed = hash(caster + 11, i, 1);
                double radiusSeed = hash(caster + 23, i, 2);
                double angleSeed = hash(caster + 37, i, 3);
                double y = 0.8 + (heightSeed * 54.0 + (double)age * (0.45 + radiusSeed * 0.45)) % 54.2;
                if (!(y < bottom + 0.3) && !(y > 55.7)) {
                    double radius = 1.65 + radiusSeed * 1.65;
                    double angle = angleSeed * Math.PI * 2.0 + rotation * (i % 2 == 0 ? 0.9 : -0.75) + y * 0.14;
                    double phase = (double)age * (0.95 + heightSeed * 1.1) + angleSeed * 12.0;
                    double pulse = Math.pow(Math.max(0.0, 0.5 + 0.5 * Math.sin(phase)), 3.2);
                    double size = (0.2 + 0.56 * pulse) * (double)scale;
                    if (!(size < 0.08)) {
                        int color = scaleRgb(palette(hue + heightSeed * 2.0 + y * 0.02), brightness);
                        int tipColor = scaleRgb(palette(hue + radiusSeed * 2.0 + 0.35), brightness * 0.9F);
                        int centerColor = scaleRgb(WHITE, brightness);
                        billboardStar(radius * Math.cos(angle), y, radius * Math.sin(angle), size,
                                angleSeed * 0.8 + (double)age * 0.08, centerColor, color, tipColor, 1.0F);
                    }
                }
            }

            for (int ray = 0; ray < 6; ++ray) {
                double rayAngle = -rotation * 0.5 + (double)ray * Math.PI / 3.0;
                double rayPulse = 0.72 + 0.36 * Math.sin((double)age * 0.75 + (double)ray * 1.05);
                int rayColor = scaleRgb(palette(hue + (double)ray / 6.0), brightness);
                billboardStar(3.38 * Math.cos(rayAngle), ZENITH_Y, 3.38 * Math.sin(rayAngle),
                        0.72 * rayPulse * (double)scale, rayAngle * 0.5, scaleRgb(WHITE, brightness), rayColor, GOLD,
                        1.0F);
                if (grounded && ray % 2 == 0) {
                    billboardStar(3.36 * Math.cos(rayAngle + 0.4), 0.35, 3.36 * Math.sin(rayAngle + 0.4),
                            0.64 * rayPulse * (double)scale, -rayAngle * 0.5, scaleRgb(WHITE, brightness), rayColor,
                            CYAN, 1.0F);
                }
            }

            for (int shard = 0; shard < 18; ++shard) {
                double phaseSeed = hash(caster + 71, shard, 5);
                double speedSeed = hash(caster + 89, shard, 7);
                double shardY = 0.4 + (phaseSeed * 13.0 + (double)age * (0.4 + speedSeed * 0.35)) % 13.5;
                if (!(shardY < bottom)) {
                    double shardRadius = 1.6 + speedSeed * 2.6;
                    double shardAngle = phaseSeed * Math.PI * 2.0 + rotation * 0.55 + shardY * 0.2;
                    float shimmer = (float)(0.55 + 0.45 * Math.sin((double)age * 1.1 + (double)shard * 1.9));
                    int shardColor = scaleRgb(palette(hue + (double)shard * 0.17), brightness * shimmer);
                    int shardTip = scaleRgb(WHITE, brightness);
                    diamondShard(shardRadius * Math.cos(shardAngle), shardY, shardRadius * Math.sin(shardAngle),
                            (0.24 + 0.14 * speedSeed) * (double)scale, (0.09 + 0.05 * phaseSeed) * (double)scale,
                            shardTip, shardColor, 1.0F);
                }
            }
        }

        private void impactGlow(float age) {
            float fall = clamp(age / 1.4F, 0.0F, 1.0F);
            double bottom = lerp((double)fall, ZENITH_Y, 0.12);
            float fade = age <= 14.0F ? 1.0F : clamp(1.0F - (age - 14.0F) / 14.0F, 0.0F, 1.0F);
            fade *= fade;
            if (fade <= 0.02F) return;

            prism(bottom, 56.3, 0.92, 0.88, 12, 0.0, scaleRgb(GOLD, fade), scaleRgb(WHITE, fade), 0.3F * fade);
            prism(bottom, 56.3, 2.7, 2.7, 16, 0.0, scaleRgb(CYAN, fade), scaleRgb(VIOLET, fade), 0.12F * fade);
            ring(ZENITH_Y, 3.65, 0.65, 0.0, 0.0, (double)age * 0.05, 2.0, fade, 0.24F * fade, false);
            if (fall >= 0.95F) {
                ring(0.15, 3.6 + (double)age * 0.46, 0.7, 0.0, 0.0, (double)(-age) * 0.05, 2.0, fade, 0.22F * fade,
                        false);
            }
        }
    }
}
