package stellar.domain;

import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.ITeleporter;
import net.minecraftforge.common.world.ForgeChunkManager;
import stellar.Stellar;

public final class AstralRealm {
    public static final ResourceKey<Level> KEY = ResourceKey.create(Registries.DIMENSION,
            new ResourceLocation(Stellar.ID, "astral_realm"));
    static final String RETURN = "stellar_shrine_return";

    static CompoundTag returnPoint(LivingEntity entity, UUID session) {
        var tag = new CompoundTag();
        tag.putUUID("session", session);
        tag.putString("dimension", entity.level().dimension().location().toString());
        tag.putDouble("x",entity.getX()); tag.putDouble("y",entity.getY()); tag.putDouble("z",entity.getZ());
        if (entity.getVehicle() instanceof LivingEntity vehicle) tag.putUUID("vehicle", vehicle.getUUID());
        return tag;
    }

    static LivingEntity move(LivingEntity entity, ServerLevel destination, Vec3 point) {
        if (entity.level() == destination) {
            entity.stopRiding();
            entity.teleportTo(point.x,point.y,point.z);
            entity.fallDistance = 0;
            return entity;
        }
        // Only orphan recovery from the earlier dimension-based release can reach this branch.
        destination.getChunkAt(BlockPos.containing(point));
        entity.stopRiding();
        Entity moved = entity.changeDimension(destination, new ITeleporter() {
            @Override public PortalInfo getPortalInfo(Entity traveler, ServerLevel dest, Function<ServerLevel, PortalInfo> vanilla) {
                return new PortalInfo(point, traveler.getDeltaMovement(), traveler.getYRot(), traveler.getXRot());
            }
            @Override public Entity placeEntity(Entity traveler, ServerLevel current, ServerLevel dest, float yaw,
                                                Function<Boolean, Entity> reposition) {
                return reposition.apply(false);
            }
            @Override public boolean playTeleportSound(net.minecraft.server.level.ServerPlayer player, ServerLevel from, ServerLevel to) {
                return false;
            }
        });
        if (!(moved instanceof LivingEntity living) || moved.level() != destination) return null;
        living.fallDistance = 0;
        return living;
    }

    // Forge persists this ticket together with the arena chunk. A stranded mob can tick
    // and use its own return address even after a server restart without any players nearby.
    static void ticket(ServerLevel level, UUID entity, ChunkPos chunk, boolean add) {
        ForgeChunkManager.forceChunk(level, Stellar.ID, entity, chunk.x, chunk.z, add, true);
    }

    static LivingEntity restore(LivingEntity entity) {
        var arena = (ServerLevel)entity.level();
        var tag = entity.getPersistentData().getCompound(RETURN);
        var id = ResourceLocation.tryParse(tag.getString("dimension"));
        if (id == null) return null;
        var home = arena.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,id));
        if (home == null) return null;
        var p = new Vec3(tag.getDouble("x"),tag.getDouble("y"),tag.getDouble("z"));
        home.getChunkAt(BlockPos.containing(p));
        // If terrain was built at the return address, find headroom in that column.
        while (p.y < home.getMaxBuildHeight() && home.getBlockCollisions(entity,
                entity.getBoundingBox().move(p.subtract(entity.position()))).iterator().hasNext()) p = p.add(0,1,0);
        ShrineDomains.clearPresence(entity);
        var back = move(entity, home, p);
        if (back != null) {
            back.setDeltaMovement(Vec3.ZERO);
            back.hurtMarked = true;
            back.getPersistentData().remove(RETURN);
            if (tag.contains("chunk")) ticket(arena, entity.getUUID(), new ChunkPos(tag.getLong("chunk")), false);
        }
        return back;
    }

    /**
     * Moves a dying entity out of the elevated out-of-build-height domain layer back into valid
     * buildable world coordinates before death drops or mod death-chest handlers (e.g. Goety Apollyon,
     * gravestone mods) call {@code setBlock} / {@code getBlockEntity} at {@code entity.blockPosition()}.
     */
    static void restoreForDeath(LivingEntity entity, Vec3 fallbackGround) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        var tag = entity.getPersistentData().getCompound(RETURN);
        double tx, ty, tz;
        if (tag.contains("x") && tag.contains("y") && tag.contains("z")) {
            tx = tag.getDouble("x");
            ty = tag.getDouble("y");
            tz = tag.getDouble("z");
        } else if (fallbackGround != null) {
            tx = entity.getX();
            ty = DomainShape.ground(level, BlockPos.containing(entity.getX(), fallbackGround.y, entity.getZ())) + 1.0;
            tz = entity.getZ();
        } else {
            tx = entity.getX();
            ty = DomainShape.ground(level, BlockPos.containing(entity.getX(), level.getSeaLevel(), entity.getZ())) + 1.0;
            tz = entity.getZ();
        }
        double minY = level.getMinBuildHeight() + 1.0;
        double maxY = level.getMaxBuildHeight() - 2.0;
        Vec3 p = new Vec3(tx, Mth.clamp(ty, minY, maxY), tz);
        level.getChunkAt(BlockPos.containing(p));
        while (p.y < maxY && level.getBlockCollisions(entity,
                entity.getBoundingBox().move(p.subtract(entity.position()))).iterator().hasNext()) {
            p = p.add(0, 1, 0);
        }
        p = new Vec3(p.x, Mth.clamp(p.y, minY, maxY), p.z);
        ShrineDomains.clearPresence(entity);
        entity.stopRiding();
        entity.teleportTo(p.x, p.y, p.z);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.fallDistance = 0;
        entity.getPersistentData().remove(RETURN);
        if (tag.contains("chunk")) ticket(level, entity.getUUID(), new ChunkPos(tag.getLong("chunk")), false);
    }

    private AstralRealm() {}
}
