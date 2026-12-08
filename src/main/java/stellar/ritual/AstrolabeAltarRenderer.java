package stellar.ritual;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import stellar.Stellar;

/**
 * Renders floating orbiting offerings and a miniature golden-violet rotating astrolabe
 * (plus ascending starlight focus beam during active stargazing rituals) above the Astrolabe Altar.
 */
public final class AstrolabeAltarRenderer implements BlockEntityRenderer<AstrolabeAltarBlockEntity> {
    public AstrolabeAltarRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Mod.EventBusSubscriber(modid = Stellar.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(RitualRegistry.ASTROLABE_ALTAR_BE.get(), AstrolabeAltarRenderer::new);
        }
    }

    @Override
    public void render(AstrolabeAltarBlockEntity altar, float partialTick, PoseStack poses,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        var level = altar.getLevel();
        if (level == null) return;
        float time = (level.getGameTime() % 24000L) + partialTick;
        float frac = altar.ritualFraction();

        List<ItemStack> present = new ArrayList<>();
        for (ItemStack s : altar.items()) if (!s.isEmpty()) present.add(s);

        // Render stored offerings orbiting above the pedestal, spiraling inward as the ritual completes.
        if (!present.isEmpty()) {
            var itemRenderer = Minecraft.getInstance().getItemRenderer();
            int n = present.size();
            double baseRadius = n == 1 ? 0.0 : (0.58 * (1.0 - 0.72 * frac * frac));
            double spinSpeed = 0.035 + frac * 0.16;
            for (int i = 0; i < n; i++) {
                double ang = time * spinSpeed + i * (2.0 * Math.PI / n);
                double ox = Math.cos(ang) * baseRadius;
                double oz = Math.sin(ang) * baseRadius;
                double oy = 1.26 + 0.08 * Math.sin(time * 0.08 + i) + frac * 0.48;
                poses.pushPose();
                poses.translate(0.5 + ox, oy, 0.5 + oz);
                poses.mulPose(Axis.YP.rotationDegrees(time * 2.5f + i * 35f));
                float scale = 0.42f * (1.0f - 0.25f * frac);
                poses.scale(scale, scale, scale);
                itemRenderer.renderStatic(present.get(i), ItemDisplayContext.FIXED, 0xf000f0,
                        OverlayTexture.NO_OVERLAY, poses, buffers, level, i);
                poses.popPose();
            }
        }

        // Miniature rotating astrolabe magic circle above the altar (bright & double-layered when active).
        boolean showRing = altar.isActive() || (AstrolabeAltarBlockEntity.isNight(level)
                && AstrolabeAltarBlockEntity.hasOpenSky(level, altar.getBlockPos()));
        if (!showRing) return;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        try {
            float alpha = altar.isActive() ? (0.65f + 0.35f * frac) : 0.32f;
            float ringR = altar.isActive() ? (0.82f + 0.45f * frac + altar.altitudeTier() * 0.12f) : 0.62f;

            poses.pushPose();
            poses.translate(0.5, 1.02 + frac * 0.25, 0.5);
            poses.mulPose(Axis.YP.rotationDegrees(time * (altar.isActive() ? 1.8f : 0.45f)));
            drawAstrolabeRing(poses.last().pose(), ringR, 0xffd27d, (int) (220 * alpha));
            poses.popPose();

            if (altar.isActive()) {
                poses.pushPose();
                poses.translate(0.5, 1.65 + frac * 0.55, 0.5);
                poses.mulPose(Axis.YP.rotationDegrees(-time * 2.4f));
                drawAstrolabeRing(poses.last().pose(), ringR * 0.68f, 0xc89eff, (int) (210 * alpha));
                poses.popPose();

                // Vertical starlight beam connecting the altar to the night sky as ritual progresses.
                float beamW = 0.05f + 0.14f * frac;
                float beamH = 4.0f + 18.0f * frac + altar.altitudeTier() * 4.0f;
                int beamA = (int) (145 * frac);
                drawBeam(poses.last().pose(), 0.5, 1.0, 0.5, beamW, beamH, 0xe8d4ff, beamA);
            }
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }
    }

    private static void drawAstrolabeRing(Matrix4f mat, float r, int rgb, int alpha) {
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int cr = rgb >> 16 & 255, cg = rgb >> 8 & 255, cb = rgb & 255;
        int segs = 48;
        float w = 0.022f;
        for (int i = 0; i < segs; i++) {
            double a0 = i * 2.0 * Math.PI / segs, a1 = (i + 1) * 2.0 * Math.PI / segs;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            b.vertex(mat, c0 * (r - w), 0, s0 * (r - w)).color(cr, cg, cb, alpha).endVertex();
            b.vertex(mat, c0 * (r + w), 0, s0 * (r + w)).color(cr, cg, cb, alpha).endVertex();
            b.vertex(mat, c1 * (r + w), 0, s1 * (r + w)).color(cr, cg, cb, alpha).endVertex();
            b.vertex(mat, c1 * (r - w), 0, s1 * (r - w)).color(cr, cg, cb, alpha).endVertex();
            if (i % 6 == 0) {
                float ir = r * 0.62f;
                double a2 = a0 + Math.PI * 0.75;
                float c2 = (float) Math.cos(a2), s2 = (float) Math.sin(a2);
                float dx = (s2 - s0) * 0.012f, dz = (c0 - c2) * 0.012f;
                b.vertex(mat, c0 * ir - dx, 0, s0 * ir - dz).color(cr, cg, cb, alpha * 3 / 4).endVertex();
                b.vertex(mat, c0 * ir + dx, 0, s0 * ir + dz).color(cr, cg, cb, alpha * 3 / 4).endVertex();
                b.vertex(mat, c2 * ir + dx, 0, s2 * ir + dz).color(cr, cg, cb, alpha * 3 / 4).endVertex();
                b.vertex(mat, c2 * ir - dx, 0, s2 * ir - dz).color(cr, cg, cb, alpha * 3 / 4).endVertex();
            }
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static void drawBeam(Matrix4f mat, double x, double y, double z, float w, float h, int rgb, int alpha) {
        if (alpha <= 2) return;
        var b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int cr = rgb >> 16 & 255, cg = rgb >> 8 & 255, cb = rgb & 255;
        b.vertex(mat, (float) (x - w), (float) y, (float) z).color(cr, cg, cb, alpha).endVertex();
        b.vertex(mat, (float) (x + w), (float) y, (float) z).color(cr, cg, cb, alpha).endVertex();
        b.vertex(mat, (float) (x + w), (float) (y + h), (float) z).color(cr, cg, cb, 0).endVertex();
        b.vertex(mat, (float) (x - w), (float) (y + h), (float) z).color(cr, cg, cb, 0).endVertex();

        b.vertex(mat, (float) x, (float) y, (float) (z - w)).color(cr, cg, cb, alpha).endVertex();
        b.vertex(mat, (float) x, (float) y, (float) (z + w)).color(cr, cg, cb, alpha).endVertex();
        b.vertex(mat, (float) x, (float) (y + h), (float) (z + w)).color(cr, cg, cb, 0).endVertex();
        b.vertex(mat, (float) x, (float) (y + h), (float) (z - w)).color(cr, cg, cb, 0).endVertex();
        BufferUploader.drawWithShader(b.end());
    }

    @Override public boolean shouldRenderOffScreen(AstrolabeAltarBlockEntity altar) { return altar.isActive(); }
}
