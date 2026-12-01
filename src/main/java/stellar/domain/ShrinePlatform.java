package stellar.domain;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.registries.*;
import stellar.Stellar;

/** A scheduled check also cleans a platform saved immediately before a server restart. */
public final class ShrinePlatform extends Block {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Stellar.ID);
    public static final RegistryObject<Block> BLOCK = BLOCKS.register("shrine_foothold", ShrinePlatform::new);
    private ShrinePlatform() {
        super(Properties.of().strength(-1, 3600000).noLootTable().noOcclusion().pushReaction(PushReaction.BLOCK));
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }
    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moved) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 20);
    }
    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (ShrineDomains.ownsPlatform(level, pos)) level.scheduleTick(pos, this, 20);
        else level.removeBlock(pos, false);
    }
}
