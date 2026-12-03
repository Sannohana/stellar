package stellar.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import stellar.domain.DomainFloor;

@Mixin(net.minecraft.world.level.chunk.LevelChunk.class)
public abstract class DomainFloorCollision {
    @Inject(method="getBlockState",at=@At("HEAD"),cancellable=true)
    private void stellar$surface(BlockPos pos,CallbackInfoReturnable<BlockState> result) {
        var level=((net.minecraft.world.level.chunk.LevelChunk)(Object)this).getLevel();
        if (pos.getY()<level.getMaxBuildHeight()+DomainFloor.OFFSET-4) return;
        var state=DomainFloor.state(level,pos);
        if (state!=null) result.setReturnValue(state);
    }
}
