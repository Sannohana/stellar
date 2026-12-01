package stellar.domain;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The horizontal axes are fixed when casting, even when the caster looks straight up. */
public record DomainShape(Vec3 origin, float yaw, double forwardX, double forwardZ) {
    public static final int LENGTH = 200, WIDTH = 10, RADIUS = 224, HEIGHT = 200;
    public static final int SHRINE_CENTER = 212, ROOF = 16;
    public static final int OPENING = 80, DURATION = 1200;
    public static final int ROAD_STEP = 8, ROAD_POINTS = LENGTH / ROAD_STEP + 1;

    public DomainShape(Vec3 origin, float yaw) {
        this(origin, yaw, -Math.sin(Math.toRadians(yaw)), Math.cos(Math.toRadians(yaw)));
    }

    public static BlockPos shrineColumn(LivingEntity caster) {
        return new DomainShape(caster.position(), caster.getYRot()).column(SHRINE_CENTER);
    }

    public BlockPos column(double distance) {
        return BlockPos.containing(origin.x + forwardX * distance, origin.y, origin.z + forwardZ * distance);
    }

    public boolean inPath(AABB box) {
        // Separating-axis test for a world-axis-aligned hitbox and the rotated 10 x 200 strip.
        double x = (box.minX + box.maxX) * .5 - origin.x - forwardX * LENGTH * .5;
        double z = (box.minZ + box.maxZ) * .5 - origin.z - forwardZ * LENGTH * .5;
        double hx = box.getXsize() * .5, hz = box.getZsize() * .5;
        double ax = Math.abs(forwardX), az = Math.abs(forwardZ);
        return Math.abs(x) <= hx + ax * LENGTH * .5 + az * WIDTH * .5
                && Math.abs(z) <= hz + az * LENGTH * .5 + ax * WIDTH * .5
                && Math.abs(x * forwardX + z * forwardZ) <= LENGTH * .5 + hx * ax + hz * az
                && Math.abs(x * forwardZ - z * forwardX) <= WIDTH * .5 + hx * az + hz * ax;
    }

    public boolean contains(ServerLevel level, LivingEntity entity) {
        AABB box = entity.getBoundingBox();
        double dx = Mth.clamp(origin.x, box.minX, box.maxX) - origin.x;
        double dz = Mth.clamp(origin.z, box.minZ, box.maxZ) - origin.z;
        if (dx*dx + dz*dz > RADIUS*RADIUS || box.minY > origin.y + HEIGHT) return false;
        int referenceY = Mth.floor(Math.max(origin.y, entity.getY()));
        return box.maxY > surface(level, entity.blockPosition(), referenceY, level.getMinBuildHeight());
    }

    static int surface(ServerLevel level, BlockPos pos, int referenceY, int fallback) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return fallback;
        int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX() & 15, pos.getZ() & 15);
        // The temporary roof block must not turn the entire column underneath into a cave.
        if (chunk.getBlockState(pos.atY(y)).is(ShrinePlatform.BLOCK.get())) {
            do { y--; } while (y >= level.getMinBuildHeight() && chunk.getBlockState(pos.atY(y)).isAir());
        }
        int skySurface = y + 1;
        // Overhangs, roofs, or the Nether ceiling should not shadow an open space around referenceY.
        if (skySurface > referenceY + 12) {
            int probe = Mth.clamp(referenceY + 1, level.getMinBuildHeight(), level.getMaxBuildHeight() - 1);
            if (!blocksDomainSurface(chunk.getBlockState(pos.atY(probe)))) {
                for (int scan = probe - 1; scan >= level.getMinBuildHeight(); scan--) {
                    if (blocksDomainSurface(chunk.getBlockState(pos.atY(scan)))) return scan + 1;
                }
                return level.getMinBuildHeight();
            }
        }
        return skySurface;
    }

    private static boolean blocksDomainSurface(BlockState state) {
        if (state.is(ShrinePlatform.BLOCK.get()) || state.getBlock() instanceof LeavesBlock) return false;
        return state.blocksMotion() || !state.getFluidState().isEmpty();
    }
}
