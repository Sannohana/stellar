package stellar.domain;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The horizontal axes are fixed when casting, even when the caster looks straight up. */
public record DomainShape(Vec3 origin, float yaw, double forwardX, double forwardZ) {
    public static final int LENGTH = 80, WIDTH = 10, RADIUS = 126, HEIGHT = 200, SHELL_HEIGHT = 100;
    public static final int SHRINE_CENTER = LENGTH + 24, ROOF = 38;
    public static final int SHELL_TICKS = 40, SWEEP_TICKS = 36, OPENING = 80, DURATION = 1200;

    public DomainShape(Vec3 origin, float yaw) {
        this(origin, yaw, -Math.sin(Math.toRadians(yaw)), Math.cos(Math.toRadians(yaw)));
    }

    public BlockPos column(double distance) {
        return BlockPos.containing(origin.x + forwardX * distance, origin.y, origin.z + forwardZ * distance);
    }

    public static double bridgeLength(double age) {
        return LENGTH * Mth.clamp(age/SWEEP_TICKS,0,1);
    }

    public boolean onBridge(double x,double z,double length) {
        double dx=x-origin.x,dz=z-origin.z;
        double along=dx*forwardX+dz*forwardZ;
        return length>0 && along>=0 && along<=length && Math.abs(dx*forwardZ-dz*forwardX)<=WIDTH*.5;
    }

    public boolean inPath(AABB box, double from, double to) {
        double length = to - from, mid = (to + from) * .5;
        // Separating-axis test for a world-axis-aligned hitbox and the rotated bridge strip.
        double x = (box.minX + box.maxX) * .5 - origin.x - forwardX * mid;
        double z = (box.minZ + box.maxZ) * .5 - origin.z - forwardZ * mid;
        double hx = box.getXsize() * .5, hz = box.getZsize() * .5;
        double ax = Math.abs(forwardX), az = Math.abs(forwardZ);
        return Math.abs(x) <= hx + ax * length * .5 + az * WIDTH * .5
                && Math.abs(z) <= hz + az * length * .5 + ax * WIDTH * .5
                && Math.abs(x * forwardX + z * forwardZ) <= length * .5 + hx * ax + hz * az
                && Math.abs(x * forwardZ - z * forwardX) <= WIDTH * .5 + hx * az + hz * ax;
    }

    public boolean inLayer(double x,double y,double z) {
        double dx = x-origin.x, dz = z-origin.z;
        return y >= origin.y-4 && y <= origin.y+HEIGHT+8 && dx*dx+dz*dz <= (RADIUS+4)*(RADIUS+4);
    }

    public boolean contains(ServerLevel level, LivingEntity entity) {
        AABB box = entity.getBoundingBox();
        double dx = Mth.clamp(origin.x, box.minX, box.maxX) - origin.x;
        double dz = Mth.clamp(origin.z, box.minZ, box.maxZ) - origin.z;
        if (dx*dx + dz*dz > RADIUS*RADIUS || box.minY > origin.y + HEIGHT) return false;
        return box.maxY > origin.y;
    }

    // A true sphere whose above-ground cap meets both the footprint and the height limit.
    public static final double SHELL_RADIUS = (RADIUS * RADIUS + SHELL_HEIGHT * SHELL_HEIGHT) / (2.0 * SHELL_HEIGHT);

    public boolean insideShell(AABB box) {
        Vec3 center = origin.add(0, SHELL_HEIGHT - SHELL_RADIUS, 0);
        double dx = Mth.clamp(center.x, box.minX, box.maxX) - center.x;
        double dy = Mth.clamp(center.y, box.minY, box.maxY) - center.y;
        double dz = Mth.clamp(center.z, box.minZ, box.maxZ) - center.z;
        return dx*dx + dy*dy + dz*dz <= SHELL_RADIUS*SHELL_RADIUS;
    }

    /** Slide along the exterior of a closed shell while preserving tangential movement. */
    public Vec3 constrain(net.minecraft.world.level.Level level,LivingEntity entity,Vec3 motion) {
        Vec3 p=entity.getBoundingBox().getCenter();
        Vec3 offset=p.subtract(origin.add(0,SHELL_HEIGHT-SHELL_RADIUS,0));
        double c=offset.lengthSqr()-SHELL_RADIUS*SHELL_RADIUS;
        double inward=offset.dot(motion), length=motion.lengthSqr();
        if (c<0 || inward>=0 || length<1e-12) return motion;
        double disc=inward*inward-length*c;
        if (disc<0) return motion;
        double t=(-inward-Math.sqrt(disc))/length;
        if (t<0 || t>1) return motion;
        BlockPos contact=BlockPos.containing(p.add(motion.scale(t)));
        if (entity.getBoundingBox().maxY+t*motion.y <= surfaceForTarget(level,contact)) return motion;
        Vec3 normal=offset.add(motion.scale(t)).normalize();
        Vec3 rest=motion.scale(1-t);
        return motion.subtract(normal.scale(Math.min(0,rest.dot(normal)))).add(normal.scale(.002));
    }

    /** In a roofed world, a solid stratum between a lower target and the casting floor
     * separates two caverns. In open worlds the normal column height already excludes caves. */
    public int surfaceForTarget(Level level, BlockPos pos) {
        int floor=ground(level,pos);
        if (!level.dimensionType().hasCeiling() || floor==Integer.MAX_VALUE) return floor;
        // The Nether roof separates the playable cavern from builds above the bedrock.
        int roof=level.getMinBuildHeight()+level.dimensionType().logicalHeight();
        if ((origin.y>=roof)!=(pos.getY()>=roof)) return Integer.MAX_VALUE;
        if (pos.getY()>=origin.y) return floor;
        var cursor=pos.mutable();
        for (int y=pos.getY()+1; y<origin.y; y++) {
            if (level.getBlockState(cursor.setY(y)).blocksMotion()) return Integer.MAX_VALUE;
        }
        return floor;
    }

    public static int ground(Level level, BlockPos pos) {
        int cx=pos.getX()>>4, cz=pos.getZ()>>4;
        var chunk=level instanceof ServerLevel server ? server.getChunkSource().getChunkNow(cx,cz)
                : level.getChunk(cx,cz,ChunkStatus.FULL,false);
        if (chunk==null) return Integer.MAX_VALUE;
        int top=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos.getX()&15,pos.getZ()&15)+1;
        if (!level.dimensionType().hasCeiling() || pos.getY()>=top) return top;
        var cursor=pos.mutable();
        for (int y=pos.getY(); y>=level.getMinBuildHeight(); y--) {
            var block=chunk.getBlockState(cursor.setY(y));
            if (block.blocksMotion() || !block.getFluidState().isEmpty()) return y+1;
        }
        return level.getMinBuildHeight();
    }
}
