package stellar.domain;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import io.redspace.ironsspellbooks.api.events.SpellDamageEvent;
import io.redspace.ironsspellbooks.damage.DamageSources;
import stellar.Stellar;
import stellar.curio.StellarCurioHooks;

final class ShrineDomain {
    private static final TicketType<UUID> TICKET = TicketType.create("stellar_shrine", UUID::compareTo);
    final ServerLevel level;
    final DomainShape exterior;
    final UUID session = UUID.randomUUID();
    final Map<UUID, LivingEntity> occupants = new HashMap<>();
    final Set<UUID> struck = new HashSet<>();
    final int slot;
    long entered = -1;
    int swept;
    int extraDuration;
    final UUID owner;
    final ShrineDomainSpell spell;
    final DomainShape shape;
    final long start;
    final ChunkPos roofChunk;
    BlockPos platform;
    long active = -1;
    long protectionUntil;

    ShrineDomain(ServerLevel level, LivingEntity caster, ShrineDomainSpell spell, int slot) {
        this.level = level;
        this.spell = spell;
        this.slot = slot;
        owner = caster.getUUID();
        extraDuration = StellarCurioHooks.domainExtraDurationTicks(caster);
        int ground = DomainShape.ground(level,caster.blockPosition());
        exterior = new DomainShape(new Vec3(caster.getX(),ground,caster.getZ()), caster.getYRot());
        // Same ServerLevel, same horizontal footprint and tracking chunks. A vertical layer
        // separates terrain and overlapping battles without rewriting a single terrain block.
        int floor = level.getMaxBuildHeight() + DomainFloor.OFFSET + slot * 768;
        shape = new DomainShape(new Vec3(caster.getX(),floor,caster.getZ()), caster.getYRot());
        start = level.getGameTime();
        roofChunk = new ChunkPos(shape.column(DomainShape.SHRINE_CENTER));
        level.getChunkSource().addRegionTicket(TICKET, roofChunk, 2, owner);
    }

    private List<LivingEntity> candidates() {
        Vec3 c = exterior.origin().add(0,DomainShape.SHELL_HEIGHT - DomainShape.SHELL_RADIUS,0);
        double r = DomainShape.SHELL_RADIUS;
        return level.getEntitiesOfClass(LivingEntity.class,new AABB(c,c).inflate(r+1),
                e -> e.isAlive() && !e.isSpectator() && exterior.insideShell(e.getBoundingBox())
                        && e.getBoundingBox().maxY > exterior.surfaceForTarget(level,e.blockPosition()));
    }

    private Vec3 landing(LivingEntity e) {
        double altitude = Math.max(0,e.getY() - DomainShape.ground(level,e.blockPosition()));
        return shape.origin().add(e.getX()-exterior.origin().x,Math.min(altitude,DomainShape.HEIGHT),e.getZ()-exterior.origin().z);
    }

    private boolean enter() {
        var group = candidates();
        group.sort(Comparator.comparing(e -> !e.getUUID().equals(owner)));
        if (group.isEmpty() || !group.get(0).getUUID().equals(owner)) return false;
        var addresses = new HashMap<UUID,CompoundTag>();
        for (var e : group) addresses.put(e.getUUID(), AstralRealm.returnPoint(e,session));
        entered = level.getGameTime();
        message(false).broadcast(level);
        for (var e : group) {
            Vec3 dest = landing(e);
            var tag = addresses.get(e.getUUID());
            ChunkPos chunk = new ChunkPos(BlockPos.containing(dest));
            tag.putLong("chunk",chunk.toLong());
            e.getPersistentData().put(AstralRealm.RETURN,tag);
            var traveler = AstralRealm.move(e,level,dest);
            if (traveler == null) {
                e.getPersistentData().remove(AstralRealm.RETURN);
                if (e.getUUID().equals(owner)) return false;
                continue;
            }
            occupants.put(e.getUUID(),traveler);
            AstralRealm.ticket(level,e.getUUID(),chunk,true);
            StellarCurioHooks.notifyDomainEnter(traveler);
        }
        remount(level,addresses);
        shell(false).broadcast(level);
        return true;
    }

    private static void remount(ServerLevel world, Map<UUID,CompoundTag> addresses) {
        addresses.forEach((id,tag) -> {
            if (tag.hasUUID("vehicle") && world.getEntity(id) instanceof LivingEntity rider
                    && world.getEntity(tag.getUUID("vehicle")) instanceof LivingEntity mount)
                rider.startRiding(mount,true);
        });
    }

    boolean live() {
        long now = level.getGameTime();
        return active >= 0 && now >= active && now < active + DomainShape.DURATION + extraDuration;
    }

    boolean tick() {
        long now = level.getGameTime();
        if (entered < 0 && now >= start + DomainShape.SHELL_TICKS && !enter()) return false;
        if (entered < 0) return true;
        for (var it = occupants.values().iterator(); it.hasNext();) {
            var traveler = it.next();
            var tag = traveler.getPersistentData().getCompound(AstralRealm.RETURN);
            if (traveler.isRemoved() || traveler.level() != level || !traveler.isAlive()) {
                if (!traveler.isRemoved() && traveler.level() == level && !traveler.isAlive()
                        && traveler.getY() >= level.getMaxBuildHeight()) {
                    AstralRealm.restoreForDeath(traveler, exterior.origin());
                } else if (tag.contains("chunk")) {
                    AstralRealm.ticket(level, traveler.getUUID(), new ChunkPos(tag.getLong("chunk")), false);
                }
                it.remove();
            } else if (!shape.contains(level,traveler)) {
                if (AstralRealm.restore(traveler) != null) it.remove();
            } else {
                var chunk = traveler.chunkPosition();
                if (tag.getLong("chunk") != chunk.toLong()) {
                    AstralRealm.ticket(level,traveler.getUUID(),chunk,true);
                    AstralRealm.ticket(level,traveler.getUUID(),new ChunkPos(tag.getLong("chunk")),false);
                    tag.putLong("chunk",chunk.toLong());
                }
            }
        }
        long age = now - entered;
        if (age > swept && swept < DomainShape.SWEEP_TICKS) {
            int next = (int)Math.min(age,DomainShape.SWEEP_TICKS);
            double previous=DomainShape.bridgeLength(swept), front=DomainShape.bridgeLength(next);
            // Make room for the rising deck underneath grounded participants.
            for (var e : occupants.values()) {
                if (e.getY()>=shape.origin().y-.01 && e.getY()<shape.origin().y+.5
                        && shape.onBridge(e.getX(),e.getZ(),front) && !shape.onBridge(e.getX(),e.getZ(),previous))
                    e.teleportTo(e.getX(),shape.origin().y+.5,e.getZ());
            }
            strike(true,previous,front);
            swept = next;
        }
        if (platform == null && age >= 63)
            platform = shape.column(DomainShape.SHRINE_CENTER).above(DomainShape.ROOF);
        if (active < 0 && age >= DomainShape.OPENING && platform != null) {
            active = now;
            message(false).broadcast(level);
        }
        if (active < 0) return age < DomainShape.DURATION;
        if (!live()) return false;
        if ((now-active+1)%20 == 0) strike(false,0,0);
        return true;
    }

    void strike(boolean path, double from, double to) {
        var origin = shape.origin();
        int radius = DomainShape.RADIUS;
        var area = new AABB(origin.x-radius-1, origin.y-1, origin.z-radius-1,
                origin.x+radius+1, origin.y+DomainShape.HEIGHT+1, origin.z+radius+1);
        var caster = level.getEntity(owner);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (target.getUUID().equals(owner) || !target.isAlive() || target.isSpectator()
                    || !shape.contains(level, target)
                    || (path && (!shape.inPath(target.getBoundingBox(),from,to) || !struck.add(target.getUUID())))) continue;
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
        int roof = platform == null ? (int)shape.origin().y + DomainShape.ROOF : platform.getY();
        return new DomainMessage(level.dimension().location(), owner, shape, entered, active, roof, false, removed);
    }

    DomainMessage shell(boolean removed) {
        return new DomainMessage(level.dimension().location(),owner,exterior,start,entered,0,true,removed);
    }

    void close() {
        shell(true).broadcast(level);
        var returned = new HashMap<UUID,CompoundTag>();
        occupants.forEach((id,e) -> {
            var tag = e.getPersistentData().getCompound(AstralRealm.RETURN);
            if (!e.isRemoved() && e.level()==level && e.isAlive() && tag.hasUUID("session") && session.equals(tag.getUUID("session"))) {
                if (AstralRealm.restore(e) != null) returned.put(id,tag);
            } else if (tag.contains("chunk")) {
                AstralRealm.ticket(level,id,new ChunkPos(tag.getLong("chunk")),false);
            }
        });
        remount(level,returned);
        level.getChunkSource().removeRegionTicket(TICKET, roofChunk, 2, owner);
        message(true).broadcast(level);
    }
}
