package stellar.meteor;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import stellar.Stellar;
import stellar.ritual.RitualRegistry;

/**
 * Periodically spawns Falling Star meteor events on clear nights in open-sky dimensions.
 * Meteors streak across the sky and leave a glowing FallenStarBlock that yields Stardust (never spell scrolls).
 */
@Mod.EventBusSubscriber(modid = Stellar.ID)
public final class MeteorEvents {
    private static final Map<ServerLevel, List<PendingMeteor>> ACTIVE = new IdentityHashMap<>();
    private static final int DEFAULT_FLIGHT_TICKS = 36;
    private static final int MAX_PENDING_PER_LEVEL = 6;

    private record PendingMeteor(BlockPos target, long impactTick) {}

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        long now = level.getGameTime();

        var list = ACTIVE.get(level);
        if (list != null) {
            for (var it = list.iterator(); it.hasNext(); ) {
                PendingMeteor m = it.next();
                if (now >= m.impactTick) {
                    land(level, m.target);
                    it.remove();
                }
            }
            if (list.isEmpty()) ACTIVE.remove(level);
        }

        // Only roll natural falling stars once per second on clear nights in open-sky dimensions.
        if (now % 20 != 0) return;
        if (level.dimensionType().hasCeiling() || !stellar.ritual.AstrolabeAltarBlockEntity.isNight(level)
                || level.isRaining() || level.isThundering()) return;
        if (list != null && list.size() >= MAX_PENDING_PER_LEVEL) return;

        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) return;

        for (ServerPlayer player : players) {
            if (player.isSpectator() || player.getY() > level.getMaxBuildHeight()) continue;
            // Average ~1 meteor per 120 seconds of clear night per player (~4-5 per full night).
            if (level.random.nextInt(120) != 0) continue;
            BlockPos spot = pickLandingSpot(level, player.blockPosition());
            if (spot != null) {
                triggerAt(level, spot, DEFAULT_FLIGHT_TICKS);
                break;
            }
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) ACTIVE.remove(level);
    }

    /** Triggers a shooting star arcing from high sky down to {@code target}. */
    public static boolean triggerAt(ServerLevel level, BlockPos target, int flightTicks) {
        if (!canPlaceStar(level, target)) return false;
        var rand = level.random;
        double ang = rand.nextDouble() * Math.PI * 2.0;
        double horiz = 42.0 + rand.nextDouble() * 34.0;
        double endX = target.getX() + 0.5, endY = target.getY() + 0.25, endZ = target.getZ() + 0.5;
        double startX = endX + Math.cos(ang) * horiz;
        double startY = Math.min(level.getMaxBuildHeight() + 48.0, endY + 75.0 + rand.nextDouble() * 30.0);
        double startZ = endZ + Math.sin(ang) * horiz;

        int ticks = Math.max(10, flightTicks);
        ACTIVE.computeIfAbsent(level, ignored -> new ArrayList<>())
                .add(new PendingMeteor(target.immutable(), level.getGameTime() + ticks));

        new MeteorMessage(level.dimension().location(), startX, startY, startZ, endX, endY, endZ, ticks)
                .sendNear(level);
        return true;
    }

    private static BlockPos pickLandingSpot(ServerLevel level, BlockPos around) {
        var rand = level.random;
        for (int attempt = 0; attempt < 8; attempt++) {
            double ang = rand.nextDouble() * Math.PI * 2.0;
            double dist = 24.0 + rand.nextDouble() * 40.0;
            int x = around.getX() + (int) Math.round(Math.cos(ang) * dist);
            int z = around.getZ() + (int) Math.round(Math.sin(ang) * dist);
            if (!level.isLoaded(new BlockPos(x, around.getY(), z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos candidate = new BlockPos(x, y, z);
            if (canPlaceStar(level, candidate)) return candidate;
        }
        return null;
    }

    public static boolean canPlaceStar(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || pos.getY() <= level.getMinBuildHeight() + 1 || pos.getY() >= level.getMaxBuildHeight() - 1) {
            return false;
        }
        if (level.dimensionType().hasCeiling()
                || level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY()) return false;
        BlockState here = level.getBlockState(pos);
        if (!here.isAir() && !here.canBeReplaced()) return false;
        if (!here.getFluidState().isEmpty()) return false;
        BlockState below = level.getBlockState(pos.below());
        if (!below.getFluidState().isEmpty()) return false;
        return below.isFaceSturdy(level, pos.below(), Direction.UP);
    }

    private static void land(ServerLevel level, BlockPos pos) {
        if (!canPlaceStar(level, pos)) return;
        level.setBlock(pos, RitualRegistry.FALLEN_STAR.get().defaultBlockState(), 3);
        double cx = pos.getX() + 0.5, cy = pos.getY() + 0.5, cz = pos.getZ() + 0.5;
        level.sendParticles(ParticleTypes.FIREWORK, cx, cy, cz, 22, 0.35, 0.35, 0.35, 0.14);
        level.sendParticles(ParticleTypes.END_ROD, cx, cy + 0.6, cz, 16, 0.25, 0.8, 0.25, 0.05);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 1.4f, 0.85f);
        level.playSound(null, pos, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.AMBIENT, 0.8f, 1.15f);
    }

    private MeteorEvents() {}
}
