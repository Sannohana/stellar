package stellar.ritual;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;
import stellar.item.ModItems;

/**
 * Single-block Astrolabe Altar entity:
 * - Requires open sky + clear weather + nighttime (no moon-phase or midnight gate).
 * - High altitude speeds up the ritual and unlocks a small summit bonus (Y >= 110 / Y >= 150).
 * - Safely pauses/aborts without consuming items if conditions break mid-ritual.
 */
public final class AstrolabeAltarBlockEntity extends BlockEntity {
    public static final int CAPACITY = 16;
    public static final int HIGH_ALTITUDE_Y = 110;
    public static final int SUMMIT_ALTITUDE_Y = 150;

    private final NonNullList<ItemStack> items = NonNullList.withSize(CAPACITY, ItemStack.EMPTY);
    private boolean active;
    private int progress;
    private int totalTicks = 240;

    public AstrolabeAltarBlockEntity(BlockPos pos, BlockState state) {
        super(RitualRegistry.ASTROLABE_ALTAR_BE.get(), pos, state);
    }

    public List<ItemStack> items() { return items; }
    public boolean isActive() { return active; }
    public int progress() { return progress; }
    public int totalTicks() { return Math.max(1, totalTicks); }
    public float ritualFraction() { return active ? Math.min(1f, (float) progress / totalTicks()) : 0f; }

    public int itemCount() {
        int n = 0;
        for (var s : items) if (!s.isEmpty()) n++;
        return n;
    }

    /** 0 = standard, 1 = high altitude (Y >= 110), 2 = cloud-piercing summit (Y >= 150). */
    public int altitudeTier() {
        int y = worldPosition.getY();
        if (y >= SUMMIT_ALTITUDE_Y) return 2;
        if (y >= HIGH_ALTITUDE_Y) return 1;
        return 0;
    }

    public static int durationFor(int y, int baseTicks) {
        if (y >= SUMMIT_ALTITUDE_Y) return Math.max(40, Math.round(baseTicks * 0.34f));
        if (y >= HIGH_ALTITUDE_Y) return Math.max(40, Math.round(baseTicks * 0.58f));
        return Math.max(40, baseTicks);
    }

    public boolean insertOne(ItemStack source) {
        if (source.isEmpty() || active) return false;
        for (int i = 0; i < CAPACITY; i++) {
            if (items.get(i).isEmpty()) {
                ItemStack one = source.copy();
                one.setCount(1);
                items.set(i, one);
                sync();
                return true;
            }
        }
        return false;
    }

    public ItemStack popItem() {
        if (active) return ItemStack.EMPTY;
        for (int i = CAPACITY - 1; i >= 0; i--) {
            if (!items.get(i).isEmpty()) {
                ItemStack out = items.get(i);
                items.set(i, ItemStack.EMPTY);
                sync();
                return out;
            }
        }
        return ItemStack.EMPTY;
    }

    public Optional<StargazingRecipe> findRecipe() {
        if (level == null) return Optional.empty();
        for (StargazingRecipe recipe : level.getRecipeManager().getAllRecipesFor(RitualRegistry.STARGAZING_TYPE.get())) {
            if (recipe.matchesItems(items)) return Optional.of(recipe);
        }
        return Optional.empty();
    }

    public boolean hasMatchingRecipe() { return findRecipe().isPresent(); }

    /** True during astronomical night when stars are visible (13000..23000 day ticks), unaffected by cached skyDarken. */
    public static boolean isNight(Level level) {
        long tod = Math.floorMod(level.getDayTime(), 24000L);
        return tod >= 13000L && tod < 23000L;
    }

    /** True when there is no ceiling dimension and no blocking block anywhere above {@code pos}. */
    public static boolean hasOpenSky(Level level, BlockPos pos) {
        return !level.dimensionType().hasCeiling()
                && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY() + 1;
    }

    /**
     * Returns null when all sky conditions (open sky + nighttime + clear weather) are satisfied.
     * Priority: open sky -> nighttime (shown first when both daytime and raining) -> clear weather.
     */
    @Nullable
    public Component blockingReason() {
        if (level == null) return Component.translatable("message.stellar_spells.altar.need_sky");
        if (!hasOpenSky(level, worldPosition)) {
            return Component.translatable("message.stellar_spells.altar.need_sky");
        }
        if (!isNight(level)) {
            return Component.translatable("message.stellar_spells.altar.need_night");
        }
        if (isBadWeather(level)) {
            return Component.translatable("message.stellar_spells.altar.need_clear");
        }
        return null;
    }

    /** Checks both interpolated rain/thunder levels and immediate levelData flags so /weather changes apply immediately. */
    public static boolean isBadWeather(Level level) {
        return level.isRaining() || level.isThundering()
                || level.getLevelData().isRaining() || level.getLevelData().isThundering();
    }

    public boolean canRitualRun() { return blockingReason() == null; }

    public boolean tryStartRitual() {
        if (level == null || level.isClientSide || active) return false;
        var recipe = findRecipe();
        if (recipe.isEmpty() || !canRitualRun()) return false;
        active = true;
        progress = 0;
        totalTicks = durationFor(worldPosition.getY(), recipe.get().baseTicks());
        setBlockActive(true);
        level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.75f, 1.35f);
        sync();
        return true;
    }

    private void setBlockActive(boolean stateActive) {
        if (level != null && getBlockState().hasProperty(AstrolabeAltarBlock.ACTIVE)
                && getBlockState().getValue(AstrolabeAltarBlock.ACTIVE) != stateActive) {
            level.setBlock(worldPosition, getBlockState().setValue(AstrolabeAltarBlock.ACTIVE, stateActive), 3);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AstrolabeAltarBlockEntity altar) {
        if (!(level instanceof ServerLevel server)) return;
        if (!altar.active) {
            // Auto-start when valid ingredients are present and clear night arrives.
            if (level.getGameTime() % 20 == 0 && altar.hasMatchingRecipe() && altar.canRitualRun()) {
                altar.tryStartRitual();
            }
            return;
        }
        var match = altar.findRecipe();
        if (match.isEmpty() || !altar.canRitualRun()) {
            // Safely abort without losing ingredients.
            altar.active = false;
            altar.progress = 0;
            altar.setBlockActive(false);
            altar.sync();
            return;
        }
        altar.progress++;
        if (altar.progress % 10 == 0) {
            server.sendParticles(ParticleTypes.END_ROD,
                    pos.getX() + 0.5, pos.getY() + 1.35, pos.getZ() + 0.5,
                    2 + altar.altitudeTier(), 0.45, 0.25, 0.45, 0.02);
        }
        if (altar.progress % 25 == 0) {
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6f,
                    0.95f + 0.6f * altar.ritualFraction());
        }
        if (altar.progress >= altar.totalTicks) {
            altar.complete(server, match.get());
        } else if (altar.progress % 5 == 0) {
            altar.sync();
        }
    }

    private void complete(ServerLevel server, StargazingRecipe recipe) {
        for (int i = 0; i < CAPACITY; i++) items.set(i, ItemStack.EMPTY);
        active = false;
        progress = 0;
        setBlockActive(false);

        double cx = worldPosition.getX() + 0.5;
        double cy = worldPosition.getY() + 1.45;
        double cz = worldPosition.getZ() + 0.5;

        ItemEntity output = new ItemEntity(server, cx, cy, cz, recipe.resultCopy());
        output.setDeltaMovement(0, 0.14, 0);
        output.setNoGravity(false);
        server.addFreshEntity(output);

        // Summit altitude bonus (Y >= 150): 25% chance to condense +1 bonus Stardust!
        if (altitudeTier() >= 2 && server.random.nextFloat() < 0.25f) {
            ItemEntity bonus = new ItemEntity(server, cx, cy + 0.2, cz, new ItemStack(ModItems.STARDUST.get(), 1));
            bonus.setDeltaMovement((server.random.nextDouble() - 0.5) * 0.12, 0.18, (server.random.nextDouble() - 0.5) * 0.12);
            server.addFreshEntity(bonus);
        }

        // Descending mini starlight pillar particles + resonant chime.
        for (int y = 0; y < 18 + altitudeTier() * 6; y++) {
            server.sendParticles(ParticleTypes.END_ROD, cx, cy + y * 0.65, cz, 2, 0.08, 0.12, 0.08, 0.01);
        }
        server.sendParticles(ParticleTypes.FIREWORK, cx, cy, cz, 26 + altitudeTier() * 10, 0.35, 0.35, 0.35, 0.12);
        server.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.85f, 1.35f);
        server.playSound(null, worldPosition, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.0f, 0.9f);
        sync();
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AstrolabeAltarBlockEntity altar) {
        if (!altar.active) {
            if (isNight(level) && hasOpenSky(level, pos) && level.random.nextInt(14) == 0) {
                level.addParticle(ParticleTypes.END_ROD,
                        pos.getX() + 0.5 + (level.random.nextDouble() - 0.5) * 0.7,
                        pos.getY() + 1.05,
                        pos.getZ() + 0.5 + (level.random.nextDouble() - 0.5) * 0.7,
                        0, 0.025, 0);
            }
            return;
        }
        altar.progress = Math.min(altar.totalTicks, altar.progress + 1);
        float frac = altar.ritualFraction();
        double ang = level.getGameTime() * 0.22;
        double r = 1.15 * (1.0 - 0.65 * frac);
        level.addParticle(ParticleTypes.END_ROD,
                pos.getX() + 0.5 + Math.cos(ang) * r,
                pos.getY() + 1.2 + frac * 0.5,
                pos.getZ() + 0.5 + Math.sin(ang) * r,
                0, 0.04, 0);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.putBoolean("Active", active);
        tag.putInt("Progress", progress);
        tag.putInt("TotalTicks", totalTicks);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        active = tag.getBoolean("Active");
        progress = tag.getInt("Progress");
        totalTicks = Math.max(20, tag.getInt("TotalTicks"));
    }

    @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
