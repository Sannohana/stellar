package stellar.ritual;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class AstrolabeAltarBlock extends BaseEntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 3, 15),
            Block.box(4, 3, 4, 12, 10, 12),
            Block.box(2, 10, 2, 14, 14, 14)
    );

    public AstrolabeAltarBlock() {
        super(Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(3.5f, 12.0f)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .requiresCorrectToolForDrops()
                .lightLevel(state -> state.getValue(ACTIVE) ? 14 : 7));
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AstrolabeAltarBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, RitualRegistry.ASTROLABE_ALTAR_BE.get(),
                level.isClientSide ? AstrolabeAltarBlockEntity::clientTick : AstrolabeAltarBlockEntity::serverTick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof AstrolabeAltarBlockEntity altar)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        ItemStack held = player.getItemInHand(hand);
        if (altar.isActive()) {
            player.displayClientMessage(Component.translatable("message.stellar_spells.altar.active"), true);
            return InteractionResult.CONSUME;
        }

        // Sneaking or empty hand pops the last inserted item (unless a complete recipe is waiting for sky conditions,
        // or the altar is empty and conditions aren't met — in which case show the sky condition reminder right away).
        if (player.isShiftKeyDown() || held.isEmpty()) {
            if (!player.isShiftKeyDown() && altar.hasMatchingRecipe()) {
                Component reason = altar.blockingReason();
                if (reason != null) {
                    player.displayClientMessage(reason, true);
                    return InteractionResult.CONSUME;
                }
                altar.tryStartRitual();
                return InteractionResult.CONSUME;
            }
            ItemStack removed = altar.popItem();
            if (!removed.isEmpty()) {
                if (!player.getInventory().add(removed)) player.drop(removed, false);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.BLOCKS, 0.7f, 1.3f);
                return InteractionResult.CONSUME;
            }
            if (!player.isShiftKeyDown()) {
                Component reason = altar.blockingReason();
                if (reason != null) {
                    player.displayClientMessage(reason, true);
                    return InteractionResult.CONSUME;
                }
            }
            return InteractionResult.PASS;
        }

        if (altar.insertOne(held)) {
            if (!player.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.85f, 1.15f + altar.itemCount() * 0.05f);
            Component reason = altar.blockingReason();
            if (altar.hasMatchingRecipe()) {
                if (reason != null) {
                    player.displayClientMessage(reason, true);
                } else {
                    altar.tryStartRitual();
                    if (altar.altitudeTier() > 0) {
                        player.displayClientMessage(Component.translatable("message.stellar_spells.altar.high_altitude"), true);
                    }
                }
            } else if (reason != null) {
                player.displayClientMessage(reason, true);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof AstrolabeAltarBlockEntity altar) {
            for (ItemStack stack : altar.items()) {
                if (!stack.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, stack);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
