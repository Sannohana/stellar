package stellar.domain.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import stellar.Stellar;
import stellar.domain.*;

@Mod.EventBusSubscriber(modid = Stellar.ID, value = Dist.CLIENT)
public final class DomainRenderer {
    private static final Map<UUID, DomainMessage> DOMAINS = new HashMap<>();
    private static final ResourceLocation FISH = new ResourceLocation(Stellar.ID, "textures/entity/domain_goldfish.png");
    private static final ResourceLocation CLOCK_RING = new ResourceLocation(Stellar.ID, "textures/entity/domain_clock_ring.png");
    private static final ResourceLocation GEARS = new ResourceLocation(Stellar.ID, "textures/entity/domain_gears.png");
    private static final ResourceLocation TALISMAN = new ResourceLocation(Stellar.ID, "textures/entity/domain_talisman.png");
    private static final float WATER_Y = -0.04f;
    private static final double TAU = 2.0 * Math.PI;
    private static final Matrix4f IDENTITY = new Matrix4f();

    private static ShaderInstance aurora, lake, lit, voxel;
    private static VertexBuffer shrine, plate, shell, water, skyBox, sceneProps, boundaryStars;
    private static VertexBuffer bridgeEntry, bridgeReg, bridgeAcc, bridgeEnd;
    private static VertexBuffer[] wallLayers;

    private static final Map<UUID, DomainMessage> shells = new HashMap<>();
    private static final Map<UUID, Long> dissolving = new HashMap<>();

    // Interactive water ripple ring buffer: {x, z, startAge, strength} in domain-local coords.
    private static final float[][] RIPPLES = new float[8][4];
    private static int rippleCursor = 0;
    private static long lastRippleTick = -1;
    private static double lastPlayerX = Double.NaN, lastPlayerZ = Double.NaN;

    // Candidate warm lantern light positions in domain-local space (closest 8 uploaded per frame).
    private static final float[][] LANTERN_LIGHTS = buildLanternLights();

    private static float[][] buildLanternLights() {
        List<float[]> list = new ArrayList<>();
        // Bridge entrance & wharf stone lanterns.
        list.add(new float[]{-7.2f, 3.0f, -0.6f});
        list.add(new float[]{ 7.2f, 3.0f, -0.6f});
        list.add(new float[]{-6.0f, 3.4f, 81.2f});
        list.add(new float[]{ 6.0f, 3.4f, 81.2f});
        // Accent bridge hanging lanterns (every 16 blocks: spans 0, 2, 4, 6, 8 -> z = 0.5, 16.5, ...).
        for (int z = 0; z < DomainShape.LENGTH; z += 16) {
            list.add(new float[]{-6.0f, 2.2f, z + 0.5f});
            list.add(new float[]{ 6.0f, 2.2f, z + 0.5f});
        }
        // Shrine stairs, courtyard, and eaves hanging lanterns (centered at z = SHRINE_CENTER = 104).
        int sc = DomainShape.SHRINE_CENTER;
        list.add(new float[]{-12.2f, 3.3f, sc - 20.5f});
        list.add(new float[]{ 12.2f, 3.3f, sc - 20.5f});
        list.add(new float[]{-10.5f, 15.8f, sc - 12.8f});
        list.add(new float[]{ 10.5f, 15.8f, sc - 12.8f});
        list.add(new float[]{-18.2f, 15.8f, sc - 12.8f});
        list.add(new float[]{ 18.2f, 15.8f, sc - 12.8f});
        list.add(new float[]{  0.0f, 9.5f, sc - 9.8f});
        // Midground islet lanterns.
        list.add(new float[]{-48.6f, 3.2f, 13.5f});
        list.add(new float[]{ 50.4f, 3.2f, 17.3f});
        list.add(new float[]{-64.0f, 3.5f, 67.0f});
        list.add(new float[]{ 62.2f, 3.5f, 69.2f});
        return list.toArray(new float[0][]);
    }

    @Mod.EventBusSubscriber(modid = Stellar.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Shaders {
        @SubscribeEvent
        public static void register(RegisterShadersEvent event) throws IOException {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    new ResourceLocation(Stellar.ID, "shrine_aurora"), DefaultVertexFormat.POSITION_TEX), shader -> aurora = shader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    new ResourceLocation(Stellar.ID, "shrine_lake"), DefaultVertexFormat.POSITION), shader -> lake = shader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    new ResourceLocation(Stellar.ID, "shrine_lit"), DefaultVertexFormat.POSITION_COLOR_NORMAL), shader -> lit = shader);
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    new ResourceLocation(Stellar.ID, "shrine_voxel"), DefaultVertexFormat.BLOCK), shader -> voxel = shader);
        }

        @SubscribeEvent
        public static void atlasReload(TextureStitchEvent.Post event) {
            if (TextureAtlas.LOCATION_BLOCKS.equals(event.getAtlas().location())) {
                RenderSystem.recordRenderCall(DomainRenderer::releaseMeshes);
            }
        }
    }

    public static void receive(DomainMessage message) {
        var map = message.exterior() ? shells : DOMAINS;
        if (message.removed()) {
            var client = Minecraft.getInstance();
            if (message.exterior() && client.level != null && map.containsKey(message.owner()))
                dissolving.putIfAbsent(message.owner(), client.level.getGameTime());
            else map.remove(message.owner());
        } else {
            if (message.exterior()) dissolving.remove(message.owner());
            map.put(message.owner(), message);
        }
    }

    public static Vec3 outsideMotion(LivingEntity entity, Vec3 motion) {
        for (var shell : shells.values()) {
            if (shell.active() >= 0 && shell.dimension().equals(entity.level().dimension().location())
                    && !dissolving.containsKey(shell.owner()))
                motion = shell.shape().constrain(entity.level(), entity, motion);
        }
        return motion;
    }

    public static DomainShape layerAt(net.minecraft.world.level.Level level, double x, double y, double z) {
        for (var msg : DOMAINS.values())
            if (msg.dimension().equals(level.dimension().location()) && msg.shape().inLayer(x, y, z)) return msg.shape();
        return null;
    }

    public static double bridgeLength(net.minecraft.world.level.Level level, DomainShape shape) {
        for (var msg : DOMAINS.values()) if (msg.shape() == shape)
            return DomainShape.bridgeLength(level.getGameTime() - msg.start());
        return 0;
    }

    public static boolean roofReady(net.minecraft.world.level.Level level, DomainShape shape) {
        for (var msg : DOMAINS.values()) {
            if (msg.shape() == shape) return level.getGameTime() - msg.start() >= 63;
        }
        return false;
    }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /**
     * Smooth piecewise-integrated "Time Freeze" (时光凝固) clock:
     * flows at 1.0x during domain opening (0..70 ticks), decelerates sharply across 70..86 ticks
     * down to 0.055x suspended slow-motion, then thaws gracefully during ending lantern ascension.
     */
    private static float frozenAge(float age, float endingAscend) {
        float thaw = endingAscend * endingAscend * 28.0f;
        if (age <= 70f) return age + thaw;
        if (age < 86f) {
            float dt = age - 70f;
            float slowed = 0.055f * dt + 0.945f * (0.5f * dt + (16f / (2f * (float) Math.PI)) * (float) Math.sin(Math.PI * dt / 16f));
            return 70f + slowed + thaw;
        }
        return 70f + 8.44f + (age - 86f) * 0.055f + thaw;
    }

    /** 0 during opening/ending, 1 during the suspended time-freeze plateau. */
    private static float freezeAmount(float age, float endingAscend) {
        return smooth((age - 70f) / 16f) * (1f - endingAscend);
    }

    private static void veil(RenderLevelStageEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) return;
        float opacity = 0;
        for (var msg : com.google.common.collect.Iterables.concat(shells.values(), DOMAINS.values())) {
            if (!msg.dimension().equals(mc.level.dimension().location()) || dissolving.containsKey(msg.owner())) continue;
            float age = mc.level.getGameTime() - msg.start() + event.getPartialTick();
            if (msg.exterior()) {
                if (age < 22 || msg.active() >= 0 || !msg.shape().insideShell(mc.player.getBoundingBox())) continue;
                var pos = mc.player.blockPosition();
                if (mc.player.getBoundingBox().maxY <= msg.shape().surfaceForTarget(mc.level, pos)) continue;
                opacity = Math.max(opacity, smooth((age - 22) / (DomainShape.SHELL_TICKS - 22)));
            } else if (msg.shape().inLayer(mc.player.getX(), mc.player.getY(), mc.player.getZ())) {
                opacity = Math.max(opacity, 1 - smooth(age / 14));
            }
        }
        if (opacity > 0) {
            prepare();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1, 1, 1, opacity);
            shell.bind();
            shell.drawWithShader(IDENTITY, event.getProjectionMatrix(), GameRenderer.getPositionColorShader());
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) return;
        DOMAINS.clear();
        shells.clear();
        dissolving.clear();
        for (float[] r : RIPPLES) { r[2] = -999f; r[3] = 0f; }
        lastRippleTick = -1;
        lastPlayerX = Double.NaN;
        releaseMeshes();
    }

    private static void releaseMeshes() {
        if (wallLayers != null) {
            for (var w : wallLayers) w.close();
            wallLayers = null;
            shrine.close(); plate.close(); shell.close(); water.close(); skyBox.close();
            bridgeEntry.close(); bridgeReg.close(); bridgeAcc.close(); bridgeEnd.close();
            sceneProps.close(); boundaryStars.close();
            shrine = null; plate = null; shell = null; water = null; skyBox = null;
            bridgeEntry = null; bridgeReg = null; bridgeAcc = null; bridgeEnd = null;
            sceneProps = null; boundaryStars = null;
        }
    }

    private static void prepare() {
        if (wallLayers != null) return;
        bridgeEntry = ShrineVoxels.bakeBridgeEntrance();
        bridgeReg = ShrineVoxels.bakeBridgeSpan(false);
        bridgeAcc = ShrineVoxels.bakeBridgeSpan(true);
        bridgeEnd = ShrineVoxels.bakeBridgeWharf();
        shrine = ShrineVoxels.bakeShrine();
        sceneProps = ShrineVoxels.bakeSceneProps();
        boundaryStars = ShrineMesh.bake(ShrineMesh::boundaryStars);
        plate = ShrineMesh.bake(ShrineMesh::astrolabe);
        shell = ShrineMesh.bake(ShrineMesh::sphere);
        skyBox = environmentMesh(true);
        water = environmentMesh(false);

        // 3 concentric parallax aurora curtain shells with submerged base (-2 blocks) to eliminate z-fighting.
        double[] radii = {DomainShape.RADIUS, DomainShape.RADIUS + 5.5, DomainShape.RADIUS + 12.0};
        wallLayers = new VertexBuffer[radii.length];
        for (int l = 0; l < radii.length; l++) {
            wallLayers[l] = buildWallMesh(radii[l]);
        }
    }

    private static VertexBuffer buildWallMesh(double baseRadius) {
        var builder = new BufferBuilder(12288);
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        int segments = 144;
        float[] heights = {-2.0f, 8.0f, 152.0f, DomainShape.HEIGHT};
        for (int i = 0; i < segments; i++) {
            for (int band = 0; band < heights.length - 1; band++) {
                wallVertex(builder, i, segments, baseRadius, heights[band]);
                wallVertex(builder, i + 1, segments, baseRadius, heights[band]);
                wallVertex(builder, i + 1, segments, baseRadius, heights[band + 1]);
                wallVertex(builder, i, segments, baseRadius, heights[band + 1]);
            }
        }
        var buf = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buf.bind();
        buf.upload(builder.end());
        VertexBuffer.unbind();
        return buf;
    }

    private static void wallVertex(BufferBuilder b, int side, int sides, double baseRadius, float y) {
        double a = TAU * side / sides;
        float h = Math.max(0f, y / DomainShape.HEIGHT);
        double r = baseRadius + Math.max(0, h - 0.76) * 20.0;
        b.vertex(Math.sin(a) * r, y, Math.cos(a) * r).uv((float) side / sides, h).endVertex();
    }

    private static VertexBuffer environmentMesh(boolean sky) {
        var b = new BufferBuilder(512);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        if (sky) {
            int r = 16;
            for (int side = 0; side < 4; side++) {
                double a = (side + 0.5) * Math.PI / 2.0, c = a + Math.PI / 2.0;
                double x = r * Math.cos(a), z = r * Math.sin(a), X = r * Math.cos(c), Z = r * Math.sin(c);
                b.vertex(x, -r, z).endVertex(); b.vertex(X, -r, Z).endVertex();
                b.vertex(X, r, Z).endVertex(); b.vertex(x, r, z).endVertex();
            }
            double edge = r / Math.sqrt(2);
            b.vertex(-edge, r, -edge).endVertex(); b.vertex(edge, r, -edge).endVertex();
            b.vertex(edge, r, edge).endVertex(); b.vertex(-edge, r, edge).endVertex();
        } else {
            double r = DomainShape.RADIUS * 4;
            b.vertex(-r, WATER_Y, -r).endVertex(); b.vertex(r, WATER_Y, -r).endVertex();
            b.vertex(r, WATER_Y, r).endVertex(); b.vertex(-r, WATER_Y, r).endVertex();
        }
        var mesh = new VertexBuffer(VertexBuffer.Usage.STATIC);
        mesh.bind(); mesh.upload(b.end()); VertexBuffer.unbind();
        return mesh;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (DOMAINS.isEmpty() && shells.isEmpty()) return;
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        var camera = event.getCamera().getPosition();
        DomainShape inside = layerAt(client.level, camera.x, camera.y, camera.z);
        client.getMainRenderTarget().bindWrite(true);
        var view = new PoseStack();
        view.mulPoseMatrix(new Matrix4f(new Matrix3f(RenderSystem.getInverseViewRotationMatrix()).invert()));
        var previousProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
        var previousSort = RenderSystem.getVertexSorting();
        var modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(event.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
        try {
            prepare();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            if (inside != null) {
                GL11.glDepthRange(1, 1);
                try { background(event, view, inside); }
                finally { GL11.glDepthRange(0, 1); }
            }
            scene(event, view, inside);
            veil(event);
        } finally {
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(previousProjection, previousSort);
        }
    }

    private static void emitRipple(float x, float z, float age, float strength) {
        RIPPLES[rippleCursor][0] = x;
        RIPPLES[rippleCursor][1] = z;
        RIPPLES[rippleCursor][2] = age;
        RIPPLES[rippleCursor][3] = strength;
        rippleCursor = (rippleCursor + 1) & 7;
    }

    private static void updateRipples(Minecraft client, DomainMessage msg, float age) {
        long tick = client.level.getGameTime();
        if (tick == lastRippleTick) return;
        lastRippleTick = tick;
        var center = msg.shape().origin();
        // Player footsteps on the mirror lake outside the bridge generate interactive ripples.
        if (client.player != null && msg.shape().inLayer(client.player.getX(), client.player.getY(), client.player.getZ())) {
            double px = client.player.getX(), pz = client.player.getZ();
            double moved = Double.isNaN(lastPlayerX) ? 0 : Math.hypot(px - lastPlayerX, pz - lastPlayerZ);
            lastPlayerX = px; lastPlayerZ = pz;
            if (moved > 0.08 && client.player.getY() < center.y + 0.35 && tick % 7 == 0) {
                double dx = px - center.x, dz = pz - center.z;
                float lx = (float) (dx * msg.shape().forwardZ() - dz * msg.shape().forwardX());
                float lz = (float) (dx * msg.shape().forwardX() + dz * msg.shape().forwardZ());
                if (!msg.shape().onBridge(px, pz, DomainShape.bridgeLength(age))) {
                    emitRipple(lx, lz, age, 0.95f);
                }
            }
        }
        // Periodic gentle ripples from koi gliding near the bridge.
        if (tick % 19 == 0 && age > 10) {
            int k = (int) ((tick / 19) % 10);
            float side = (k % 2 == 0) ? -1f : 1f;
            float rx = side * (6.8f + (k % 5) * 1.4f);
            float rz = 6.0f + k * 7.2f;
            if (rz <= DomainShape.bridgeLength(age)) {
                emitRipple(rx, rz, age, 0.58f);
            }
        }
    }

    private static void uploadLitLights(Vector3f eyeLocal) {
        if (lit == null) return;
        lit.safeGetUniform("Eye").set(eyeLocal.x, eyeLocal.y, eyeLocal.z);
        // Select the 8 nearest lanterns to the camera for warm point lighting.
        int count = LANTERN_LIGHTS.length;
        int[] best = new int[8];
        float[] bestD2 = new float[8];
        Arrays.fill(best, -1);
        Arrays.fill(bestD2, Float.MAX_VALUE);
        for (int i = 0; i < count; i++) {
            float[] l = LANTERN_LIGHTS[i];
            float dx = l[0] - eyeLocal.x, dy = l[1] - eyeLocal.y, dz = l[2] - eyeLocal.z;
            float d2 = dx * dx + dy * dy + dz * dz;
            int worst = 0;
            for (int k = 1; k < 8; k++) if (bestD2[k] > bestD2[worst]) worst = k;
            if (d2 < bestD2[worst]) {
                bestD2[worst] = d2;
                best[worst] = i;
            }
        }
        for (int k = 0; k < 8; k++) {
            var u = lit.safeGetUniform("Light" + k);
            if (best[k] >= 0) {
                float[] l = LANTERN_LIGHTS[best[k]];
                u.set(l[0], l[1], l[2]);
            } else {
                u.set(0f, -999f, 0f);
            }
        }
    }

    private static void scene(RenderLevelStageEvent event, PoseStack poses, DomainShape inside) {
        var client = Minecraft.getInstance();
        dissolving.entrySet().removeIf(entry -> {
            if (client.level.getGameTime() - entry.getValue() < 18) return false;
            shells.remove(entry.getKey());
            return true;
        });
        var eye = event.getCamera().getPosition();
        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        try {
            for (var msg : (inside == null ? shells : DOMAINS).values()) {
                if (inside != null && msg.shape() != inside) continue;
                if (!msg.dimension().equals(client.level.dimension().location())) continue;
                var center = msg.shape().origin();
                if (eye.distanceToSqr(center) > 800 * 800) continue;
                long now = client.level.getGameTime();
                if (!msg.exterior() && msg.active() >= 0 && now >= msg.active() + DomainShape.DURATION) continue;
                float age = Math.max(0, (now - msg.start()) + event.getPartialTick());
                poses.pushPose();
                poses.translate(center.x - eye.x, center.y - eye.y, center.z - eye.z);
                poses.mulPose(Axis.YP.rotationDegrees(-msg.shape().yaw()));
                RenderSystem.depthMask(true);

                if (msg.exterior()) {
                    float growth = smooth(age / DomainShape.SHELL_TICKS);
                    float fade = smooth(age / (DomainShape.SHELL_TICKS * 0.9f));
                    if (dissolving.containsKey(msg.owner()))
                        fade *= 1 - smooth((now - dissolving.get(msg.owner()) + event.getPartialTick()) / 18f);
                    float r = (float) DomainShape.SHELL_RADIUS * (0.02f + 0.98f * growth);
                    poses.translate(0, (DomainShape.SHELL_HEIGHT - DomainShape.SHELL_RADIUS) * growth, 0);
                    poses.scale(r, r, r);
                    RenderSystem.depthMask(fade >= 1);
                    RenderSystem.setShaderColor(1, 1, 1, fade);
                    draw(shell, poses, event.getProjectionMatrix(), GameRenderer.getPositionColorShader());
                    RenderSystem.setShaderColor(1, 1, 1, 1);
                    poses.popPose();
                    continue;
                }

                updateRipples(client, msg, age);

                var delta = eye.subtract(center);
                Vector3f eyeLocal = new Vector3f(
                        (float) (delta.x * msg.shape().forwardZ() - delta.z * msg.shape().forwardX()),
                        (float) delta.y,
                        (float) (delta.x * msg.shape().forwardX() + delta.z * msg.shape().forwardZ()));
                uploadLitLights(eyeLocal);

                var roof = msg.shape().column(DomainShape.SHRINE_CENTER);
                var local = new Vec3(roof.getX() + 0.5 - center.x, 0, roof.getZ() + 0.5 - center.z);
                double sx = local.x * msg.shape().forwardZ() - local.z * msg.shape().forwardX();
                double sz = local.x * msg.shape().forwardX() + local.z * msg.shape().forwardZ();
                float rise = smooth((age - DomainShape.SWEEP_TICKS) / 27f);
                float propRise = smooth(age / 42f);
                float endingAscend = 0f;
                if (msg.active() >= 0) {
                    float remaining = (msg.active() + DomainShape.DURATION) - (now + event.getPartialTick());
                    if (remaining < 85f) endingAscend = smooth((85f - remaining) / 85f);
                }
                float fAge = frozenAge(age, endingAscend);
                float freeze = freezeAmount(age, endingAscend);

                // === PASS A: UNDERWATER MIRROR REFLECTIONS ===
                poses.pushPose();
                poses.translate(0, 2.0 * WATER_Y, 0);
                poses.scale(1, -1, 1);
                RenderSystem.depthMask(true);
                architecture(poses, event, age, rise, propRise, sx, sz, eyeLocal, true);
                RenderSystem.depthMask(false);
                floatingLanterns(poses, age, endingAscend, true);
                if (rise > 0) {
                    sky(poses, event, msg, sx, sz, age, fAge, true);
                    hangingMeteors(poses, age, fAge, rise, true);
                }
                if (age > 55) auroraCurtains(poses, event, age, eyeLocal, true);
                poses.popPose();

                // === PASS B: DUAL-SPACETIME UNDERWATER GEARS & SUBMERGED GLOWING KOI ===
                RenderSystem.depthMask(false);
                underwaterGears(poses, sx, sz, age, propRise);
                submergedKoi(poses, event, msg, age);

                // === PASS C: MIRROR LAKE PLANE (y = WATER_Y, Fresnel inverted alpha + interactive ripples) ===
                RenderSystem.depthMask(true);
                if (lake != null) {
                    lake.safeGetUniform("Eye").set(eyeLocal.x, eyeLocal.y, eyeLocal.z);
                    lake.safeGetUniform("Age").set(age);
                    lake.safeGetUniform("Surface").set(1f);
                    for (int i = 0; i < 8; i++) {
                        lake.safeGetUniform("Ripple" + i).set(RIPPLES[i][0], RIPPLES[i][1], RIPPLES[i][2], RIPPLES[i][3]);
                    }
                    draw(water, poses, event.getProjectionMatrix(), lake);
                }

                // === PASS D: REAL UPRIGHT MINECRAFT VOXEL ARCHITECTURE ===
                RenderSystem.depthMask(true);
                architecture(poses, event, age, rise, propRise, sx, sz, eyeLocal, false);

                // === PASS E: TRANSLUCENT, TIME-FREEZE & ATMOSPHERIC LAYERS ===
                RenderSystem.depthMask(false);
                waterMist(poses, age, propRise);
                floatingLanterns(poses, age, endingAscend, false);
                fish(poses, event, msg, age, fAge, freeze);
                petalsAndFireflies(poses, event, msg, age, fAge, freeze, propRise);
                if (rise > 0) {
                    hangingMeteors(poses, age, fAge, rise, false);
                    sky(poses, event, msg, sx, sz, age, fAge, false);
                }
                if (age > 55) {
                    auroraCurtains(poses, event, age, eyeLocal, false);
                    float starFade = smooth((age - 55) / 26f);
                    RenderSystem.setShaderColor(1, 1, 1, starFade);
                    draw(boundaryStars, poses, event.getProjectionMatrix(), GameRenderer.getPositionColorShader());
                    RenderSystem.setShaderColor(1, 1, 1, 1);
                }
                poses.popPose();
            }
        } finally {
            VertexBuffer.unbind();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    private static void auroraCurtains(PoseStack poses, RenderLevelStageEvent event, float age, Vector3f eyeLocal, boolean reflect) {
        if (aurora == null || wallLayers == null) return;
        float reveal = Mth.clamp((age - 55f) / 25f, 0f, 1f);
        aurora.safeGetUniform("Age").set(age);
        aurora.safeGetUniform("Reveal").set(reveal);
        aurora.safeGetUniform("Reflect").set(reflect ? 1f : 0f);
        aurora.safeGetUniform("Eye").set(eyeLocal.x, eyeLocal.y, eyeLocal.z);
        // Draw back-to-front outer parallax layers first so inner waterline stays crisp.
        for (int l = wallLayers.length - 1; l >= 0; l--) {
            if (reflect && l == 2) continue; // Skip farthest subtle layer in reflection for perf.
            aurora.safeGetUniform("Layer").set((float) l);
            draw(wallLayers[l], poses, event.getProjectionMatrix(), aurora);
        }
    }

    private static void background(RenderLevelStageEvent event, PoseStack pose, DomainShape shape) {
        var m = pose.last().pose();
        var b = Tesselator.getInstance().getBuilder();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 64; i++) {
            double a = i * TAU / 64.0, c = (i + 1) * TAU / 64.0;
            double x = 32 * Math.cos(a), z = 32 * Math.sin(a), X = 32 * Math.cos(c), Z = 32 * Math.sin(c);
            // 6:3:1 disciplined deep starry midnight sky so warm shrine, sakura, clock & glowing focal points pop.
            vertex(b, m, x, -32, z, 0x0b0b1a, 255); vertex(b, m, X, -32, Z, 0x0b0b1a, 255);
            vertex(b, m, X, 0, Z, 0x16142c, 255); vertex(b, m, x, 0, z, 0x16142c, 255);
            vertex(b, m, x, 0, z, 0x16142c, 255); vertex(b, m, X, 0, Z, 0x16142c, 255);
            vertex(b, m, X, 32, Z, 0x050510, 255); vertex(b, m, x, 32, z, 0x050510, 255);
            vertex(b, m, x, 32, z, 0x050510, 255); vertex(b, m, X, 32, Z, 0x050510, 255);
            vertex(b, m, 0, 32, 0, 0x050510, 255); vertex(b, m, 0, 32, 0, 0x050510, 255);
            vertex(b, m, x, -32, z, 0x0b0b1a, 255); vertex(b, m, X, -32, Z, 0x0b0b1a, 255);
            vertex(b, m, 0, -32, 0, 0x0b0b1a, 255); vertex(b, m, 0, -32, 0, 0x0b0b1a, 255);
        }
        for (int i = 1; i <= 540; i++) {
            double a = i * 2.399963, h = (i - 0.5) / 540.0, r = Math.sqrt(1 - h * h);
            double x = 30 * r * Math.cos(a), z = 30 * r * Math.sin(a), y = 30 * h;
            double size = i % 7 == 0 ? 0.048 : 0.025, dx = size * Math.sin(a), dz = -size * Math.cos(a);
            int c = i % 11 == 0 ? 0xffd7ec : (i % 5 == 0 ? 0xc8e4ff : 0xd0caee);
            vertex(b, m, x - dx, y, z - dz, c, 255); vertex(b, m, x, y + size, z, 0xffffff, 255);
            vertex(b, m, x + dx, y, z + dz, c, 255); vertex(b, m, x, y - size, z, c, 255);
        }
        BufferUploader.drawWithShader(b.end());
        if (lake != null) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-shape.yaw()));
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            lake.safeGetUniform("Surface").set(0f);
            for (var msg : DOMAINS.values()) if (msg.shape() == shape)
                lake.safeGetUniform("Age").set(Minecraft.getInstance().level.getGameTime() - msg.start() + event.getPartialTick());
            draw(skyBox, pose, event.getProjectionMatrix(), lake);
            pose.popPose();
            RenderSystem.disableBlend();
        }
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
    }

    private static void draw(VertexBuffer mesh, PoseStack pose, Matrix4f projection, ShaderInstance shader) {
        mesh.bind();
        mesh.drawWithShader(pose.last().pose(), projection, shader);
        VertexBuffer.unbind();
    }

    private static void drawVoxel(VertexBuffer mesh, PoseStack pose, Matrix4f localMat, Matrix4f projection,
                                  Vector3f eyeLocal, boolean reflect) {
        RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS);
        if (voxel == null) {
            draw(mesh, pose, projection, GameRenderer.getRendertypeCutoutMippedShader());
            return;
        }
        voxel.safeGetUniform("LocalMat").set(localMat);
        voxel.safeGetUniform("Reflect").set(reflect ? 1f : 0f);
        voxel.safeGetUniform("Eye").set(eyeLocal.x, eyeLocal.y, eyeLocal.z);
        draw(mesh, pose, projection, voxel);
    }

    private static void architecture(PoseStack poses, RenderLevelStageEvent event, float age, float rise, float propRise,
                                     double sx, double sz, Vector3f eyeLocal, boolean reflect) {
        var proj = event.getProjectionMatrix();
        double length = DomainShape.bridgeLength(age);
        Matrix4f localMat = new Matrix4f();

        // Entrance Grand Torii at z = 2.
        if (length > 0.5) {
            localMat.identity();
            drawVoxel(bridgeEntry, poses, localMat, proj, eyeLocal, reflect);
        }
        // Alternating Accent (with submerged pilings + taller lanterns) & Regular 8-block timber bridge spans.
        for (int start = 0; start < length; start += 8) {
            float spanScale = (float) Math.min(1.0, (length - start) / 8.0);
            boolean accent = ((start / 8) % 2 == 0);
            poses.pushPose();
            poses.translate(0, 0, start);
            poses.scale(1, 1, spanScale);
            localMat.identity().translate(0, 0, start).scale(1, 1, spanScale);
            drawVoxel(accent ? bridgeAcc : bridgeReg, poses, localMat, proj, eyeLocal, reflect);
            poses.popPose();
        }
        // Wharf landing at the shrine end of the bridge.
        if (length >= DomainShape.LENGTH - 1.0) {
            localMat.identity();
            drawVoxel(bridgeEnd, poses, localMat, proj, eyeLocal, reflect);
        }
        // Grand Three-Pavilion Lakeside Stilt Shrine rising at z = SHRINE_CENTER.
        if (rise > 0.002f) {
            poses.pushPose();
            poses.translate(sx, 0, sz);
            poses.scale(1, rise, 1);
            localMat.identity().translate((float) sx, 0, (float) sz).scale(1, rise, 1);
            drawVoxel(shrine, poses, localMat, proj, eyeLocal, reflect);
            poses.popPose();
        }
        // Colossal Weeping Cherry Blossom Islands, Closer Islets & Lily Pads.
        if (propRise > 0.002f) {
            poses.pushPose();
            poses.scale(1, propRise, 1);
            localMat.identity().scale(1, propRise, 1);
            drawVoxel(sceneProps, poses, localMat, proj, eyeLocal, reflect);
            poses.popPose();
        }
    }

    /** 64 floating glowing paper lanterns (Toro Nagashi) drifting on water, ascending into sky at finale! */
    private static void floatingLanterns(PoseStack poses, float age, float endingAscend, boolean reflect) {
        float appear = smooth((age - 14f) / 36f);
        if (appear <= 0.01f) return;
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        var m = poses.last().pose();
        int count = 64;
        for (int i = 0; i < count; i++) {
            double h1 = frac(Math.sin(i * 12.9898 + 78.233) * 43758.5453);
            double h2 = frac(Math.sin(i * 93.9898 + 11.713) * 28461.1231);
            double h3 = frac(Math.sin(i * 41.1234 + 52.871) * 19283.4512);
            double angle = (i + h1) * (TAU / count);
            double baseR = 11.0 + Math.pow(h2, 0.72) * 86.0;
            double driftR = baseR + age * (0.012 + 0.010 * h3);
            if (driftR > 114.0) driftR = 14.0 + ((driftR - 14.0) % 100.0);
            double lx = Math.cos(angle + age * 0.00045) * driftR;
            double lz = 26.0 + Math.sin(angle + age * 0.00045) * driftR;
            // Keep clear of bridge, giant cherry islands, closer islets, and wide three-pavilion shrine!
            if (Math.abs(lx) < 6.8 && lz > -4 && lz < 84) lx += (lx < 0 ? -7.5 : 7.5);
            if (Math.abs(lx) < 40 && lz > 84 && lz < 120) continue;
            if (Math.hypot(Math.abs(lx) - 38.0, lz - 42.0) < 13.5) continue;
            if (Math.hypot(Math.abs(lx) - 21.0, lz - 23.0) < 6.8) continue;

            double bob = 0.045 * Math.sin(age * 0.08 + i * 1.7);
            // At domain finale, lanterns rise from the water and float up toward the high astrolabe!
            double lift = endingAscend > 0 ? endingAscend * endingAscend * (38.0 + 55.0 * h3) : 0.0;
            double y0 = WATER_Y + 0.05 + bob + lift;
            double s = 0.34 + 0.14 * h1;
            double h = 0.62 + 0.18 * h2;
            int aWood = (int) ((reflect ? 165 : 235) * appear);
            int aGlow = (int) ((reflect ? 190 : 250) * appear);
            // Wooden floating base tray.
            quadFlat(b, m, lx - s * 1.35, y0, lz - s * 1.35, lx + s * 1.35, y0, lz + s * 1.35, 0x4b2a28, aWood);
            // 4 glowing paper sides.
            int paperCol = i % 5 == 0 ? 0xffd0a8 : 0xffd482;
            quadWall(b, m, lx - s, lz - s, lx + s, lz - s, y0, y0 + h, paperCol, aGlow);
            quadWall(b, m, lx + s, lz - s, lx + s, lz + s, y0, y0 + h, paperCol, aGlow);
            quadWall(b, m, lx + s, lz + s, lx - s, lz + s, y0, y0 + h, paperCol, aGlow);
            quadWall(b, m, lx - s, lz + s, lx - s, lz - s, y0, y0 + h, paperCol, aGlow);
            // Soft warm halo around each lantern.
            double hr = s * 2.4;
            int aHalo = (int) ((reflect ? 52 : 76) * appear);
            quadWall(b, m, lx - hr, lz, lx + hr, lz, y0 - 0.1, y0 + h + 0.35, 0xffb866, aHalo);
            quadWall(b, m, lx, lz - hr, lx, lz + hr, y0 - 0.1, y0 + h + 0.35, 0xffb866, aHalo);
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(b.end());
    }

    /** Soft low-lying mist ribbons skimming the water around islets & outer lake. */
    private static void waterMist(PoseStack poses, float age, float propRise) {
        if (propRise <= 0.02f) return;
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        var m = poses.last().pose();
        int strips = 24;
        for (int i = 0; i < strips; i++) {
            double ang = i * (TAU / strips) + age * 0.0005 * (i % 2 == 0 ? 1 : -1);
            double r = 34.0 + (i % 4) * 21.0;
            double cx = Math.cos(ang) * r, cz = 36.0 + Math.sin(ang) * r;
            double halfW = 14.0 + (i % 3) * 6.0;
            double tx = -Math.sin(ang) * halfW, tz = Math.cos(ang) * halfW;
            double yBot = WATER_Y + 0.04;
            double yTop = yBot + 2.4 + (i % 3) * 0.9;
            int col = i % 2 == 0 ? 0x3b4172 : 0x2e4b6b;
            int aBot = (int) (32 * propRise);
            // Soft vertical gradient: faint at bottom, 0 at top so there is no hard horizontal edge.
            vertex(b, m, cx - tx, yBot, cz - tz, col, aBot);
            vertex(b, m, cx + tx, yBot, cz + tz, col, aBot);
            vertex(b, m, cx + tx, yTop, cz + tz, col, 0);
            vertex(b, m, cx - tx, yTop, cz - tz, col, 0);
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(b.end());
    }

    /** Dual-spacetime underwater counter-rotating golden gears & clock inscriptions visible beneath the mirror lake. */
    private static void underwaterGears(PoseStack poses, double sx, double sz, float age, float propRise) {
        if (propRise <= 0.02f) return;
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        try {
            // Mid-bridge submerged clockwork sanctuary (centered at x = 0, z = 44).
            texturedHorizDisc(poses, GEARS, 0.0, WATER_Y - 0.30, 44.0, 44.0f, -age * 0.085f,
                    255, 206, 132, (int) (108 * propRise));
            texturedHorizDisc(poses, CLOCK_RING, 0.0, WATER_Y - 0.24, 44.0, 30.0f, age * 0.055f,
                    255, 224, 182, (int) (96 * propRise));
            // Shrine courtyard submerged grand gearwheel (centered at sx, sz - 10).
            texturedHorizDisc(poses, GEARS, sx, WATER_Y - 0.34, sz - 10.0, 52.0f, age * 0.068f,
                    246, 196, 126, (int) (94 * propRise));
            texturedHorizDisc(poses, CLOCK_RING, sx, WATER_Y - 0.26, sz - 10.0, 36.0f, -age * 0.045f,
                    255, 214, 174, (int) (88 * propRise));
        } finally {
            RenderSystem.defaultBlendFunc();
        }
    }

    private static void texturedHorizDisc(PoseStack poses, ResourceLocation tex, double cx, double y, double cz,
                                          float radius, float rotDeg, int r, int g, int bCol, int a) {
        if (a <= 1) return;
        poses.pushPose();
        poses.translate(cx, y, cz);
        poses.mulPose(Axis.YP.rotationDegrees(rotDeg));
        var m = poses.last().pose();
        var buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buf.vertex(m, -radius, 0f, -radius).uv(0f, 0f).color(r, g, bCol, a).endVertex();
        buf.vertex(m,  radius, 0f, -radius).uv(1f, 0f).color(r, g, bCol, a).endVertex();
        buf.vertex(m,  radius, 0f,  radius).uv(1f, 1f).color(r, g, bCol, a).endVertex();
        buf.vertex(m, -radius, 0f,  radius).uv(0f, 1f).color(r, g, bCol, a).endVertex();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, tex);
        BufferUploader.drawWithShader(buf.end());
        poses.popPose();
    }

    /** 8 poised luminous shooting stars hanging high across the sky, drifting in ultra-slow motion during time-freeze. */
    private static void hangingMeteors(PoseStack poses, float age, float fAge, float appear, boolean reflect) {
        if (appear <= 0.02f) return;
        // {x0, y0, z0, vx, vy, vz, tailLen, coreCol, tailCol}
        double[][] meteors = {
                {-76, 118,  48,  0.34, -0.26,  0.14, 24.0, 0xfff6d2, 0xff9ad6},
                { 82, 128,  56, -0.32, -0.24,  0.16, 26.0, 0xfff4cc, 0xa892ff},
                {-46, 140, 126,  0.28, -0.28, -0.10, 28.0, 0xfff8dc, 0xffbe7c},
                { 54, 134, 132, -0.26, -0.27, -0.12, 25.0, 0xfff6d6, 0x90d8ff},
                {-94,  92,  84,  0.30, -0.22,  0.10, 20.0, 0xffeed0, 0xffa6d8},
                { 92,  96,  90, -0.30, -0.22,  0.12, 22.0, 0xfff2d0, 0xb896ff},
                {-22, 112, 148,  0.22, -0.25, -0.14, 23.0, 0xfff6d8, 0xffc686},
                { 28, 108, 150, -0.22, -0.24, -0.15, 22.0, 0xfff6d8, 0xff9cd0}
        };
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        try {
            var b = Tesselator.getInstance().getBuilder();
            b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            var m = poses.last().pose();
            float aScale = (reflect ? 0.52f : 1.0f) * appear;
            for (int i = 0; i < meteors.length; i++) {
                double[] mt = meteors[i];
                double progress = (fAge * 0.42 + i * 11.0) % 72.0;
                double hx = mt[0] + mt[3] * progress;
                double hy = mt[1] + mt[4] * progress;
                double hz = mt[2] + mt[5] * progress;
                double vLen = Math.sqrt(mt[3] * mt[3] + mt[4] * mt[4] + mt[5] * mt[5]);
                double dx = -mt[3] / vLen, dy = -mt[4] / vLen, dz = -mt[5] / vLen;
                double tailLen = mt[6];
                int coreCol = (int) mt[7];
                int tailCol = (int) mt[8];
                float twinkle = 0.82f + 0.18f * (float) Math.sin(age * 0.12 + i * 2.3);
                // Two perpendicular ribbon planes along the comet tail so it reads cleanly from any camera angle.
                double px1 = -dz, py1 = 0.0, pz1 = dx;
                double pLen1 = Math.max(0.001, Math.hypot(px1, pz1));
                px1 /= pLen1; pz1 /= pLen1;
                double px2 = dy * pz1 - dz * py1, py2 = dz * px1 - dx * pz1, pz2 = dx * py1 - dy * px1;

                double tx = hx + dx * tailLen, ty = hy + dy * tailLen, tz = hz + dz * tailLen;
                double mx = hx + dx * (tailLen * 0.34), my = hy + dy * (tailLen * 0.34), mz = hz + dz * (tailLen * 0.34);
                double wHead = 0.85, wMid = 0.44;
                int aHead = (int) (235 * twinkle * aScale);
                int aMid  = (int) (135 * twinkle * aScale);

                // Plane 1: head -> mid -> tail tip.
                vertex(b, m, hx - px1 * wHead, hy - py1 * wHead, hz - pz1 * wHead, coreCol, aHead);
                vertex(b, m, hx + px1 * wHead, hy + py1 * wHead, hz + pz1 * wHead, coreCol, aHead);
                vertex(b, m, mx + px1 * wMid,  my + py1 * wMid,  mz + pz1 * wMid,  tailCol, aMid);
                vertex(b, m, mx - px1 * wMid,  my - py1 * wMid,  mz - pz1 * wMid,  tailCol, aMid);

                vertex(b, m, mx - px1 * wMid,  my - py1 * wMid,  mz - pz1 * wMid,  tailCol, aMid);
                vertex(b, m, mx + px1 * wMid,  my + py1 * wMid,  mz + pz1 * wMid,  tailCol, aMid);
                vertex(b, m, tx, ty, tz, tailCol, 0);
                vertex(b, m, tx, ty, tz, tailCol, 0);

                // Plane 2: perpendicular ribbon.
                vertex(b, m, hx - px2 * wHead, hy - py2 * wHead, hz - pz2 * wHead, coreCol, aHead);
                vertex(b, m, hx + px2 * wHead, hy + py2 * wHead, hz + pz2 * wHead, coreCol, aHead);
                vertex(b, m, mx + px2 * wMid,  my + py2 * wMid,  mz + pz2 * wMid,  tailCol, aMid);
                vertex(b, m, mx - px2 * wMid,  my - py2 * wMid,  mz - pz2 * wMid,  tailCol, aMid);

                vertex(b, m, mx - px2 * wMid,  my - py2 * wMid,  mz - pz2 * wMid,  tailCol, aMid);
                vertex(b, m, mx + px2 * wMid,  my + py2 * wMid,  mz + pz2 * wMid,  tailCol, aMid);
                vertex(b, m, tx, ty, tz, tailCol, 0);
                vertex(b, m, tx, ty, tz, tailCol, 0);

                // Bright star-flare core cross at the meteor head.
                double flare = 1.65 * twinkle;
                vertex(b, m, hx - px1 * flare, hy - py1 * flare, hz - pz1 * flare, 0xffffff, aHead);
                vertex(b, m, hx + px2 * flare, hy + py2 * flare, hz + pz2 * flare, coreCol, aHead);
                vertex(b, m, hx + px1 * flare, hy + py1 * flare, hz + pz1 * flare, 0xffffff, aHead);
                vertex(b, m, hx - px2 * flare, hy - py2 * flare, hz - pz2 * flare, coreCol, aHead);
            }
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferUploader.drawWithShader(b.end());
        } finally {
            RenderSystem.defaultBlendFunc();
        }
    }

    /** Underwater glowing koi gliding smoothly beneath the mirror lake surface (y = -0.36 .. -0.14). */
    private static void submergedKoi(PoseStack poses, RenderLevelStageEvent event, DomainMessage msg, float age) {
        double length = DomainShape.bridgeLength(age);
        if (length < 4) return;
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int i = 0; i < 20; i++) {
            double phase = i * 2.39996;
            double side = (i % 2 == 0) ? -1.0 : 1.0;
            double orbit = age * (0.015 + (i % 3) * 0.004) + phase;
            double z = 5.0 + (i * 4.1) + 4.5 * Math.sin(orbit);
            if (z > length + 6.0) continue;
            double x = side * (7.2 + (i % 4) * 3.4 + 2.2 * Math.cos(orbit * 0.8));
            double y = WATER_Y - 0.18 - (i % 3) * 0.12;
            double heading = Math.atan2(-2.2 * 0.8 * Math.sin(orbit * 0.8) * side, 4.5 * Math.cos(orbit));

            poses.pushPose();
            poses.translate(x, y, z);
            poses.mulPose(Axis.YP.rotation((float) heading));
            var mat = poses.last().pose();
            float w = 1.45f + 0.25f * (float) Math.sin(phase), h = w * 0.48f;
            for (int j = 0; j < 6; j++) {
                float u = j / 6f, U = (j + 1) / 6f;
                float sway0 = (float) (0.24 * (1 - u) * (1 - u) * Math.sin(age * 0.16 + phase + 4 * u));
                float sway1 = (float) (0.24 * (1 - U) * (1 - U) * Math.sin(age * 0.16 + phase + 4 * U));
                float z0 = (2 * u - 1) * w, z1 = (2 * U - 1) * w;
                // Flat horizontal swimming koi visible from above through translucent water.
                b.vertex(mat, sway0 - h, 0, z0).uv(u, 1).color(255, 200, 130, 205).endVertex();
                b.vertex(mat, sway1 - h, 0, z1).uv(U, 1).color(255, 200, 130, 205).endVertex();
                b.vertex(mat, sway1 + h, 0, z1).uv(U, 0).color(255, 226, 170, 205).endVertex();
                b.vertex(mat, sway0 + h, 0, z0).uv(u, 0).color(255, 226, 170, 205).endVertex();
            }
            poses.popPose();
        }
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, FISH);
        BufferUploader.drawWithShader(b.end());
    }

    /**
     * Ethereal luminous goldfish leaping beside the bridge with Time-Freeze afterimage ghost trails
     * and suspended blue-gold water splash droplets around each breach arc.
     */
    private static void fish(PoseStack poses, RenderLevelStageEvent event, DomainMessage msg, float age, float fAge, float freeze) {
        double length = DomainShape.bridgeLength(age);
        if (length < 4) return;
        var facing = new Quaternionf().rotateY((float) Math.toRadians(msg.shape().yaw())).mul(event.getCamera().rotation());
        Vector3f right = new Vector3f(1, 0, 0).rotate(facing);
        Vector3f up = new Vector3f(0, 1, 0).rotate(facing);

        // Pass 1: Goldfish bodies + 3 luminous afterimage trails behind each leaping arc.
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        int count = DomainShape.LENGTH / 8;
        float ghostScale = 0.40f + 0.60f * freeze;
        for (int i = 0; i < count; i++) {
            double phase = i * 2.39996;
            double side = i % 2 == 0 ? -1 : 1;
            double zMain = 4.0 + i * 8.0 + 2.6 * Math.sin(fAge * 0.022 + phase);
            if (zMain > length) continue;

            // Render back-to-front: 3 faint afterimage ghosts, then the main luminous goldfish.
            for (int ghost = 3; ghost >= 0; ghost--) {
                float tEval = fAge - ghost * 3.6f;
                double z = 4.0 + i * 8.0 + 2.6 * Math.sin(tEval * 0.022 + phase);
                double x = side * (6.3 + 1.05 * Math.sin(tEval * 0.044 + phase));
                double arc = Math.sin(tEval * 0.052 + phase);
                double y = 0.35 + 2.15 * Math.pow(Math.max(0.0, arc * 0.5 + 0.5), 0.9);
                float pitch = (float) (0.28 * Math.cos(tEval * 0.052 + phase));

                int rCol, gCol, bCol, alpha;
                if (ghost == 0) {
                    rCol = 255; gCol = 228; bCol = 176; alpha = 210;
                } else {
                    float fade = (4 - ghost) / 4.0f;
                    rCol = 185 + (int) (55 * fade);
                    gCol = 225;
                    bCol = 255;
                    alpha = (int) ((34 + 62 * fade * fade) * ghostScale);
                }

                poses.pushPose();
                poses.translate(x, y, z);
                poses.mulPose(facing);
                poses.mulPose(Axis.ZP.rotation(pitch * (float) side));
                var mat = poses.last().pose();
                float scale = ghost == 0 ? 1.0f : (1.0f - ghost * 0.07f);
                float w = (float) (1.68 + 0.28 * Math.sin(phase)) * scale, h = w * 0.5f;
                for (int j = 0; j < 6; j++) {
                    float u = j / 6f, U = (j + 1) / 6f;
                    float yw = (float) (0.19 * (1 - u) * (1 - u) * Math.sin(tEval * 0.14 + phase + 4 * u));
                    float YW = (float) (0.19 * (1 - U) * (1 - U) * Math.sin(tEval * 0.14 + phase + 4 * U));
                    float xw = (2 * u - 1) * w * (float) side, XW = (2 * U - 1) * w * (float) side;
                    sprite(b, mat, xw, yw - h, u, 1, rCol, gCol, bCol, alpha);
                    sprite(b, mat, XW, YW - h, U, 1, rCol, gCol, bCol, alpha);
                    sprite(b, mat, XW, YW + h, U, 0, rCol, gCol, bCol, alpha);
                    sprite(b, mat, xw, yw + h, u, 0, rCol, gCol, bCol, alpha);
                }
                poses.popPose();
            }
        }
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, FISH);
        BufferUploader.drawWithShader(b.end());

        // Pass 2: Frozen blue-gold water splash droplets suspended mid-air around each leaping goldfish.
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        try {
            var sb = Tesselator.getInstance().getBuilder();
            sb.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            var m = poses.last().pose();
            float splashAlphaBoost = 0.55f + 0.45f * freeze;
            for (int i = 0; i < count; i++) {
                double phase = i * 2.39996;
                double side = i % 2 == 0 ? -1 : 1;
                double bz = 4.0 + i * 8.0 + 2.6 * Math.sin(fAge * 0.022 + phase);
                if (bz > length) continue;
                double bx = side * (6.3 + 1.05 * Math.sin(fAge * 0.044 + phase));
                for (int d = 0; d < 9; d++) {
                    double h1 = frac(Math.sin((i * 17 + d) * 43.17) * 19283.41);
                    double h2 = frac(Math.sin((i * 29 + d) * 71.83) * 31415.92);
                    double ang = (d / 9.0) * TAU + phase;
                    double rad = 0.45 + 1.45 * h1;
                    double tDrop = frac(h2 + fAge * 0.012);
                    double dx = bx + Math.cos(ang) * rad * (0.4 + 0.8 * tDrop);
                    double dz = bz + Math.sin(ang) * rad * (0.4 + 0.8 * tDrop);
                    double dy = WATER_Y + 0.14 + Math.sin(tDrop * Math.PI) * (0.85 + 1.35 * h2);
                    float sz = (0.08f + 0.07f * (float) h1) * (0.75f + 0.25f * (float) Math.sin(age * 0.14 + d + i));
                    int col = (d % 3 == 0) ? 0xffe296 : 0x8ee4ff;
                    int a = (int) (Math.sin(tDrop * Math.PI) * 215 * splashAlphaBoost);
                    float rx = right.x * sz, ry = right.y * sz, rz = right.z * sz;
                    float ux = up.x * sz, uy = up.y * sz, uz = up.z * sz;
                    vertex(sb, m, dx - rx, dy - ry, dz - rz, col, a);
                    vertex(sb, m, dx + ux, dy + uy, dz + uz, 0xffffff, a);
                    vertex(sb, m, dx + rx, dy + ry, dz + rz, col, a);
                    vertex(sb, m, dx - ux, dy - uy, dz - uz, col, a);
                }
            }
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferUploader.drawWithShader(sb.end());
        } finally {
            RenderSystem.defaultBlendFunc();
        }
    }

    /** Drifting sakura petals (~240, suspended in Time-Freeze with motion streaks) and gently rising starlight fireflies (~140). */
    private static void petalsAndFireflies(PoseStack poses, RenderLevelStageEvent event, DomainMessage msg,
                                           float age, float fAge, float freeze, float appear) {
        if (appear <= 0.02f) return;
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        var camRot = new Quaternionf().rotateY((float) Math.toRadians(msg.shape().yaw())).mul(event.getCamera().rotation());
        Vector3f right = new Vector3f(1, 0, 0).rotate(camRot);
        Vector3f up = new Vector3f(0, 1, 0).rotate(camRot);
        var m = poses.last().pose();

        // 240 drifting cherry blossom petals — flow during opening, then suspend mid-fall when time freezes!
        int[] petalCols = {0xfbbad4, 0xf8a0c2, 0xffd7e8};
        for (int i = 0; i < 240; i++) {
            double h1 = frac(Math.sin(i * 19.19 + 3.7) * 43758.5453);
            double h2 = frac(Math.sin(i * 47.31 + 9.2) * 23421.6311);
            double h3 = frac(Math.sin(i * 83.17 + 1.4) * 18273.9182);
            double life = frac(h3 + fAge * (0.0024 + 0.0015 * h1));
            double px = (h1 - 0.5) * 145.0 + Math.sin(fAge * 0.028 + i) * 3.8 + life * 12.0;
            double pz = -15.0 + h2 * 155.0 + Math.cos(fAge * 0.023 + i * 1.3) * 3.2 - life * 9.0;
            double py = 36.0 * (1.0 - life) + 0.3;
            double spin = fAge * 0.09 + i * 2.1;
            float sz = 0.14f + 0.09f * (float) h2;
            float cx = (float) Math.cos(spin) * sz, sy = (float) Math.sin(spin) * sz * 0.65f;
            float rx = right.x * cx + up.x * sy, ry = right.y * cx + up.y * sy, rz = right.z * cx + up.z * sy;
            float ux = -right.x * sy + up.x * cx, uy = -right.y * sy + up.y * cx, uz = -right.z * sy + up.z * cx;
            int alpha = (int) (Math.sin(life * Math.PI) * 220 * appear);
            int col = petalCols[i % petalCols.length];
            vertex(b, m, px - rx - ux, py - ry - uy, pz - rz - uz, col, alpha);
            vertex(b, m, px + rx - ux, py + ry - uy, pz + rz - uz, col, alpha);
            vertex(b, m, px + rx + ux, py + ry + uy, pz + rz + uz, col, alpha);
            vertex(b, m, px - rx + ux, py - ry + uy, pz - rz + uz, col, alpha);

            // Subtle translucent frozen motion-trail behind larger petals during Time Freeze.
            if (freeze > 0.08f && i % 3 == 0 && alpha > 30) {
                double tx = px - 0.55, ty = py + 0.85, tz = pz + 0.42;
                float sw = sz * 0.45f;
                float srx = right.x * sw, sry = right.y * sw, srz = right.z * sw;
                int trailA = (int) (alpha * 0.42f * freeze);
                vertex(b, m, px - srx, py - sry, pz - srz, col, trailA);
                vertex(b, m, px + srx, py + sry, pz + srz, col, trailA);
                vertex(b, m, tx + srx * 0.25f, ty + sry * 0.25f, tz + srz * 0.25f, 0xffe4f2, 0);
                vertex(b, m, tx - srx * 0.25f, ty - sry * 0.25f, tz - srz * 0.25f, 0xffe4f2, 0);
            }
        }

        // 140 rising luminous starlight fireflies / motes drifting softly above the mirror lake.
        float moteAge = age * 0.45f;
        for (int i = 0; i < 140; i++) {
            double h1 = frac(Math.sin(i * 71.13 + 5.1) * 31415.9265);
            double h2 = frac(Math.sin(i * 37.77 + 2.9) * 27182.8182);
            double h3 = frac(Math.sin(i * 11.43 + 8.3) * 16180.3398);
            double life = frac(h3 + moteAge * (0.0028 + 0.0018 * h2));
            double ang = h1 * TAU;
            double rad = 7.0 + Math.sqrt(h2) * 102.0;
            double px = Math.cos(ang) * rad + Math.sin(moteAge * 0.03 + i) * 1.4;
            double pz = 28.0 + Math.sin(ang) * rad + Math.cos(moteAge * 0.027 + i) * 1.4;
            double py = 0.25 + life * (16.0 + 22.0 * h1);
            float pulse = 0.55f + 0.45f * (float) Math.sin(age * 0.09 + i * 3.1);
            float sz = (0.10f + 0.09f * (float) h1) * pulse;
            int alpha = (int) (Math.sin(life * Math.PI) * 220 * pulse * appear);
            int col = i % 3 == 0 ? 0xd2b4ff : (i % 3 == 1 ? 0xffe094 : 0x9ef0ff);
            float rx = right.x * sz, ry = right.y * sz, rz = right.z * sz;
            float ux = up.x * sz, uy = up.y * sz, uz = up.z * sz;
            vertex(b, m, px - rx, py - ry, pz - rz, col, alpha);
            vertex(b, m, px + ux, py + uy, pz + uz, 0xffffff, alpha);
            vertex(b, m, px + rx, py + ry, pz + rz, col, alpha);
            vertex(b, m, px - ux, py - uy, pz - uz, col, alpha);
        }

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(b.end());
    }

    /** Dual-layer overhead Gothic Roman-numeral × Japanese Mizuhiki celestial clock + counter-rotating gears & starlight curtain. */
    private static void sky(PoseStack poses, RenderLevelStageEvent event, DomainMessage msg,
                            double x, double z, float age, float fAge, boolean reflect) {
        float appear = smooth((age - 47f) / 30f);
        if (appear <= 0) return;
        double roof = msg.roofY() + 1 - msg.shape().origin().y;

        // Subtle geometric astrolabe halo rings framing the grand celestial clock.
        RenderSystem.setShaderColor(1, 1, 1, reflect ? 0.42f * appear : 0.78f * appear);
        for (int i = 0; i < 3; i++) {
            float radius = (26 + i * 15) * appear;
            poses.pushPose();
            poses.translate(x, roof + 104 + i * 14, z);
            poses.mulPose(Axis.YP.rotationDegrees(age * (i % 2 == 0 ? 0.16f : -0.22f) + i * 33));
            poses.scale(radius, 1, radius);
            draw(plate, poses, event.getProjectionMatrix(), GameRenderer.getPositionColorShader());
            poses.popPose();
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);

        // Dual-layer textured Gothic Roman-numeral × Japanese Mizuhiki clock dial & counter-rotating golden planetary gears!
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        try {
            texturedHorizDisc(poses, CLOCK_RING, x, roof + 108, z, 48.0f * appear, -age * 0.055f,
                    255, 238, 214, (int) ((reflect ? 132 : 232) * appear));
            texturedHorizDisc(poses, GEARS, x, roof + 120, z, 36.0f * appear, age * 0.105f,
                    255, 214, 152, (int) ((reflect ? 98 : 192) * appear));
        } finally {
            RenderSystem.defaultBlendFunc();
        }
        if (reflect) return;

        // 86 luminous starlight curtain strands hanging from the celestial clock canopy (droplets slow during Time Freeze!).
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        var m = poses.last().pose();
        for (int i = 0; i < 86; i++) {
            double angle = i * 2.39996 + fAge * 0.0008, radius = 4 + 26 * ((i * 0.618034) % 1);
            double X = x + radius * Math.cos(angle), Z = z + radius * Math.sin(angle);
            double top = roof + 107, bottom = roof + 8 + 32 * ((i * 0.387) % 1);
            double drop = top - (top - bottom) * ((fAge * 0.011 + i * 0.618034) % 1);
            int color = i % 3 == 0 ? 0xc3a3ff : 0xffdd98;
            strand(b, m, X, Z, bottom, top, 0.038, color, (int) (64 * appear));
            strand(b, m, X, Z, drop, drop + 1.2, 0.13, color, (int) (235 * appear));
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferUploader.drawWithShader(b.end());
    }

    private static double frac(double v) { return v - Math.floor(v); }

    private static void sprite(BufferBuilder b, Matrix4f m, float x, float y, float u, float v, int r, int g, int bCol, int a) {
        b.vertex(m, x, y, 0).uv(u, v).color(r, g, bCol, a).endVertex();
    }

    private static void vertex(BufferBuilder b, Matrix4f m, double x, double y, double z, int c, int a) {
        b.vertex(m, (float) x, (float) y, (float) z).color(c >> 16 & 255, c >> 8 & 255, c & 255, a).endVertex();
    }

    private static void quadFlat(BufferBuilder b, Matrix4f m, double x0, double y, double z0, double x1, double y1, double z1, int c, int a) {
        vertex(b, m, x0, y, z0, c, a); vertex(b, m, x1, y, z0, c, a);
        vertex(b, m, x1, y1, z1, c, a); vertex(b, m, x0, y1, z1, c, a);
    }

    private static void quadWall(BufferBuilder b, Matrix4f m, double x0, double z0, double x1, double z1, double y0, double y1, int c, int a) {
        vertex(b, m, x0, y0, z0, c, a); vertex(b, m, x1, y0, z1, c, a);
        vertex(b, m, x1, y1, z1, c, a); vertex(b, m, x0, y1, z0, c, a);
    }

    private static void strand(BufferBuilder b, Matrix4f m, double x, double z, double bottom, double top, double w, int c, int a) {
        vertex(b, m, x - w, bottom, z, c, a); vertex(b, m, x + w, bottom, z, c, a);
        vertex(b, m, x + w, top, z, c, a); vertex(b, m, x - w, top, z, c, a);
        vertex(b, m, x, bottom, z - w, c, a); vertex(b, m, x, bottom, z + w, c, a);
        vertex(b, m, x, top, z + w, c, a); vertex(b, m, x, top, z - w, c, a);
    }
}
