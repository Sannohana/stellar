package stellar.domain;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Collision surfaces in the same world's elevated combat layer, independent of terrain chunks. */
public final class DomainFloor {
    public static final int OFFSET=512;

    private DomainFloor() {}

    public static DomainShape at(Level level,double x,double y,double z) {
        if (y < level.getMaxBuildHeight()+OFFSET-4) return null;
        if (level instanceof ServerLevel server) return ShrineDomains.layerAt(server,x,y,z);
        return stellar.domain.client.DomainRenderer.layerAt(level,x,y,z);
    }

    public static boolean roof(Level level, DomainShape shape, BlockPos pos) {
        return pos.equals(shape.column(DomainShape.SHRINE_CENTER).above(DomainShape.ROOF))
                && (level instanceof ServerLevel server ? ShrineDomains.ownsPlatform(server,pos)
                : stellar.domain.client.DomainRenderer.roofReady(level,shape));
    }

    public static BlockState state(Level level,BlockPos pos) {
        DomainShape shape=at(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5);
        if (shape==null) return null;
        if (pos.getY()==(int)shape.origin().y-1)
            return Blocks.GLASS.defaultBlockState();
        if (pos.getY()==(int)shape.origin().y) {
            double length=level instanceof ServerLevel server ? ShrineDomains.bridgeLength(server,shape)
                    : stellar.domain.client.DomainRenderer.bridgeLength(level,shape);
            if (shape.onBridge(pos.getX()+.5,pos.getZ()+.5,length)) return Blocks.DARK_OAK_SLAB.defaultBlockState();
        }
        return roof(level,shape,pos) ? ShrinePlatform.BLOCK.get().defaultBlockState() : null;
    }
}
