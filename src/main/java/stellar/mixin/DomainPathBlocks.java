package stellar.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import stellar.domain.DomainFloor;

@Mixin(PathNavigationRegion.class)
public abstract class DomainPathBlocks {
    @Shadow @Final protected Level level;

    @Inject(method="getBlockState",at=@At("HEAD"),cancellable=true)
    private void stellar$walkableFloor(BlockPos pos,CallbackInfoReturnable<BlockState> result) {
        if (pos.getY()<level.getMaxBuildHeight()+DomainFloor.OFFSET-2) return;
        var state=DomainFloor.state(level,pos);
        if (state!=null) result.setReturnValue(state);
    }
}
