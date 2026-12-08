package stellar.meteor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Crystalline glowing cluster left behind by a falling star.
 * Drops Fallen Stardust via loot table (no spell scrolls), and gently fades away after sunrise.
 */
public final class FallenStarBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 11, 13);

    public FallenStarBlock() {
        super(Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_BLUE)
                .strength(0.6f, 2.0f)
                .sound(SoundType.AMETHYST_CLUSTER)
                .noOcclusion()
                .lightLevel(state -> 14)
                .pushReaction(PushReaction.DESTROY));
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 400);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // Uncollected fallen stars gracefully dissipate at dawn so worlds stay tidy.
        if (!stellar.ritual.AstrolabeAltarBlockEntity.isNight(level)) {
            level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    12, 0.35, 0.35, 0.35, 0.04);
            level.removeBlock(pos, false);
        } else {
            level.scheduleTick(pos, this, 400);
        }
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player != null) {
            level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.0f, 1.25f);
            // Gentle brief stargazer afterglow ambiance on harvest.
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 60, 0, true, false, true));
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double cx = pos.getX() + 0.5, cy = pos.getY() + 0.45, cz = pos.getZ() + 0.5;
        if (random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.END_ROD,
                    cx + (random.nextDouble() - 0.5) * 0.65,
                    cy + random.nextDouble() * 0.4,
                    cz + (random.nextDouble() - 0.5) * 0.65,
                    0, 0.04 + random.nextDouble() * 0.04, 0);
        }
        // Subtle tall rising beacon spark so players can spot the landing site from afar at night.
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.END_ROD, cx, cy + 0.6, cz, 0, 0.24, 0);
        }
    }
}
