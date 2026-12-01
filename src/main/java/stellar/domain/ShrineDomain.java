package stellar.domain;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import io.redspace.ironsspellbooks.api.events.SpellDamageEvent;
import io.redspace.ironsspellbooks.damage.DamageSources;
import stellar.Stellar;

final class ShrineDomain {
    private static final TicketType<UUID> TICKET = TicketType.create("stellar_shrine", UUID::compareTo);
    final ServerLevel level;
    final UUID owner;
    final ShrineDomainSpell spell;
    final DomainShape shape;
    final long start;
    final ChunkPos roofChunk;
    final int[] road = new int[DomainShape.ROAD_POINTS];
    BlockPos platform;
    long active = -1;
    long protectionUntil;

    ShrineDomain(ServerLevel level, LivingEntity caster, ShrineDomainSpell spell) {
        this.level = level;
        this.spell = spell;
        owner = caster.getUUID();
        shape = new DomainShape(caster.position(), caster.getYRot());
        start = level.getGameTime();
        roofChunk = new ChunkPos(shape.column(DomainShape.SHRINE_CENTER));
        int last = caster.getBlockY();
        for (int i = 0; i < road.length; i++) {
            last = DomainShape.surface(level, shape.column(i * DomainShape.ROAD_STEP), last, last);
            road[i] = last;
        }
        // Only the landing chunk needs to become ready; ticket processing is asynchronous.
        level.getChunkSource().addRegionTicket(TICKET, roofChunk, 2, owner);
    }

    boolean live() {
        long now = level.getGameTime();
        return active >= 0 && now >= active && now < active + DomainShape.DURATION;
    }

    boolean tick() {
        long now = level.getGameTime();
        boolean roofReady = level.getChunkSource().getChunkNow(roofChunk.x, roofChunk.z) != null;
        if (platform == null && roofReady) {
            BlockPos column = shape.column(DomainShape.SHRINE_CENTER);
            int endRoad = road[road.length - 1];
            int bottom = DomainShape.surface(level, column, endRoad, endRoad);
            int maxRoof = level.getMaxBuildHeight() - 3;
            int roof = Mth.clamp(bottom + DomainShape.ROOF, level.getMinBuildHeight() + 1, maxRoof);
            for (int y = roof; y <= Math.min(maxRoof, roof + 8); y++) {
                BlockPos pos = column.atY(y);
                if (level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                        && level.getBlockState(pos.above(2)).isAir()
                        && level.setBlock(pos, ShrinePlatform.BLOCK.get().defaultBlockState(), 3)) {
                    platform = pos;
                    message(false).broadcast(level);
                    break;
                }
            }
        }
        if (active < 0 && now >= start + DomainShape.OPENING && (platform != null || roofReady)) {
            active = now;
            message(false).broadcast(level);
        }
        if (active < 0) return now < start + DomainShape.DURATION;
        if (!live()) return false;
        if ((now - active + 1) % 20 == 0) strike(false);
        return true;
    }

    void strike(boolean path) {
        var origin = shape.origin();
        int radius = DomainShape.RADIUS;
        var area = new AABB(origin.x-radius-1, level.getMinBuildHeight(), origin.z-radius-1,
                origin.x+radius+1, origin.y+DomainShape.HEIGHT+1, origin.z+radius+1);
        var caster = level.getEntity(owner);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (target.getUUID().equals(owner) || !target.isAlive() || target.isSpectator()
                    || (path && !shape.inPath(target.getBoundingBox())) || !shape.contains(level, target)) continue;
            float amount = path ? 200 : 5;
            DamageSource source;
            if (caster != null) {
                var magic = spell.getDamageSource(caster);
                var event = new SpellDamageEvent(target, amount, magic);
                if (MinecraftForge.EVENT_BUS.post(event)) continue;
                amount = event.getAmount();
                source = magic;
            } else {
                var key = ResourceKey.create(Registries.DAMAGE_TYPE, Stellar.SCHOOL);
                source = DamageSources.get(level, key);
            }
            if (!path) ShrineDomains.updatePresence(target);
            target.hurt(source, amount * DamageSources.getResist(target, spell.getSchoolType()));
        }
    }

    DomainMessage message(boolean removed) {
        int roof = platform == null ? road[road.length-1] + DomainShape.ROOF : platform.getY();
        return new DomainMessage(level.dimension().location(), owner, shape, start, active, roof, road, removed);
    }

    void close() {
        if (platform != null && level.getBlockState(platform).is(ShrinePlatform.BLOCK.get()))
            level.removeBlock(platform, false);
        level.getChunkSource().removeRegionTicket(TICKET, roofChunk, 2, owner);
        message(true).broadcast(level);
    }
}
