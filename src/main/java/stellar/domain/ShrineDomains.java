package stellar.domain;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import stellar.Stellar;
import stellar.curio.StellarCurioHooks;

@Mod.EventBusSubscriber(modid = Stellar.ID)
public final class ShrineDomains {
    private static final Map<ServerLevel, Map<UUID, ShrineDomain>> LEVELS = new IdentityHashMap<>();
    private static final Map<LivingEntity, DomainPresence> PRESENCE = new IdentityHashMap<>();
    private static final ThreadLocal<LivingEntity> PAYING = new ThreadLocal<>();

    static void open(ServerLevel level, LivingEntity caster, ShrineDomainSpell spell) {
        var domains = LEVELS.computeIfAbsent(level, ignored -> new LinkedHashMap<>());
        var previous = domains.remove(caster.getUUID());
        if (previous != null) previous.close();
        var slots = new BitSet();
        for (var d : domains.values()) {
            double dx=d.exterior.origin().x-caster.getX(), dz=d.exterior.origin().z-caster.getZ();
            if (Math.hypot(dx,dz) <= 2*(DomainShape.RADIUS+8)) slots.set(d.slot);
        }
        var domain = new ShrineDomain(level, caster, spell, slots.nextClearBit(0));
        domains.put(caster.getUUID(), domain);
        PAYING.set(caster);
        try {
            float keepRatio = 1.0f - 0.5f * StellarCurioHooks.domainHealthCostMultiplier(caster);
            caster.setHealth(caster.getHealth() * keepRatio);
        }
        finally { PAYING.remove(); }
        domain.shell(false).broadcast(level);
    }

    public static boolean paying(LivingEntity entity) { return PAYING.get() == entity; }

    private static Map<UUID, ShrineDomain> domains(ServerLevel level) {
        return LEVELS.getOrDefault(level, Collections.emptyMap());
    }

    private static ShrineDomain owned(LivingEntity entity) {
        if (!(entity.level() instanceof ServerLevel level)) return null;
        var domain = domains(level).get(entity.getUUID());
        if (domain == null || !domain.live() || entity.isSpectator()) return null;
        if (domain.shape.contains(level, entity)) return domain;
        domain.protectionUntil = 0;
        return null;
    }

    public static boolean empowered(LivingEntity caster) { return owned(caster) != null; }

    public static boolean empoweredAttack(net.minecraft.world.damagesource.DamageSource source) {
        return source.getEntity() instanceof LivingEntity caster && empowered(caster);
    }

    public static boolean protectedAfterRevival(LivingEntity entity) {
        var domain = owned(entity);
        return domain != null && domain.protectionUntil > domain.level.getGameTime();
    }

    private static boolean hostile(LivingEntity entity, ServerLevel level) {
        if (entity.isSpectator()) return false;
        for (var domain : domains(level).values()) {
            if (!domain.owner.equals(entity.getUUID()) && domain.live() && domain.shape.contains(level, entity)) return true;
        }
        return false;
    }

    static boolean ownsPlatform(ServerLevel level, BlockPos pos) {
        for (var d : domains(level).values()) if (pos.equals(d.platform)) return true;
        return false;
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var domains = LEVELS.get(level);
        if (domains == null) return;
        boolean closed = false;
        for (var d : List.copyOf(domains.values())) {
            if (!d.tick() && domains.remove(d.owner, d)) {
                d.close();
                closed = true;
            }
        }
        if (domains.isEmpty()) LEVELS.remove(level);
        if (closed) {
            for (var entity : List.copyOf(PRESENCE.keySet())) {
                if (entity.level() == level) updatePresence(entity);
            }
        }
    }

    @SubscribeEvent
    public static void living(LivingEvent.LivingTickEvent event) {
        var entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level)) return;
        // Fallback safety net: if a dead/dying entity is still above build height in a domain
        // (e.g. a modded boss bypassing LivingDeathEvent during tickDeath), return it into valid build bounds.
        if (!entity.isAlive() && entity.getY() >= level.getMaxBuildHeight()) {
            var d = domainAt(level, entity.getX(), entity.getY(), entity.getZ());
            if (d != null || entity.getPersistentData().contains(AstralRealm.RETURN)) {
                AstralRealm.restoreForDeath(entity, d != null ? d.exterior.origin() : null);
                return;
            }
        }
        if (entity.getPersistentData().contains(AstralRealm.RETURN)) {
            var tag = entity.getPersistentData().getCompound(AstralRealm.RETURN);
            ShrineDomain domain = null;
            for (var d : domains(level).values()) {
                if (d.session.equals(tag.getUUID("session"))) { domain = d; break; }
            }
            if (domain == null) {
                if (entity.tickCount % 20 == 1) AstralRealm.restore(entity);
                return;
            }
            if (domain.occupants.putIfAbsent(entity.getUUID(),entity) == null)
                AstralRealm.ticket(level,entity.getUUID(),entity.chunkPosition(),true);
        }
        if (LEVELS.containsKey(level) || PRESENCE.containsKey(entity)) updatePresence(entity);
    }

    static void updatePresence(LivingEntity entity) {
        var level = (ServerLevel) entity.level();
        boolean owner = empowered(entity), hostile = hostile(entity, level);
        if (owner || hostile) PRESENCE.computeIfAbsent(entity, ignored -> new DomainPresence()).apply(entity, owner, hostile);
        else clearPresence(entity);
    }

    static void clearPresence(LivingEntity entity) {
        var presence = PRESENCE.remove(entity);
        if (presence != null) presence.apply(entity, false, false);
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof LivingEntity living) {
            clearPresence(living);
            var domain = domains(level).get(living.getUUID());
            if (domain != null) domain.protectionUntil = 0;
        }
    }

    @SubscribeEvent public static void stopping(net.minecraftforge.event.server.ServerStoppingEvent event) {
        for (var level : event.getServer().getAllLevels()) {
            var domains = LEVELS.remove(level);
            if (domains != null) domains.values().forEach(ShrineDomain::close);
        }
    }

    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var active = LEVELS.remove(level);
        if (active != null) active.values().forEach(ShrineDomain::close);
        for (var entity : List.copyOf(PRESENCE.keySet())) if (entity.level() == level) clearPresence(entity);
    }

    @SubscribeEvent public static void joined(PlayerEvent.PlayerLoggedInEvent event) { sync(event.getEntity()); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { sync(event.getEntity()); }
    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event) { sync(event.getEntity()); }
    private static void sync(Player player) {
        if (!(player instanceof ServerPlayer server)) return;
        for (var domain : domains(server.serverLevel()).values()) {
            domain.shell(false).send(server);
            if (domain.entered >= 0) domain.message(false).send(server);
        }
    }

    public static Vec3 outsideMotion(LivingEntity entity,Vec3 motion) {
        if (entity.isSpectator() || motion.lengthSqr()<1e-12) return motion;
        if (!(entity.level() instanceof ServerLevel level))
            return stellar.domain.client.DomainRenderer.outsideMotion(entity,motion);
        for (var d : domains(level).values())
            if (d.entered>=0) motion=d.exterior.constrain(level,entity,motion);
        return motion;
    }

    static double bridgeLength(ServerLevel level,DomainShape shape) {
        for (var domain : domains(level).values()) if (domain.shape==shape && domain.entered>=0)
            return DomainShape.bridgeLength(level.getGameTime()-domain.entered);
        return 0;
    }

    public static DomainShape layerAt(ServerLevel level, double x, double y, double z) {
        var domain = domainAt(level, x, y, z);
        return domain != null ? domain.shape : null;
    }

    private static ShrineDomain domainAt(ServerLevel level, double x, double y, double z) {
        for (var domain : domains(level).values()) {
            if (domain.entered >= 0 && domain.shape.inLayer(x, y, z)) return domain;
        }
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void attack(LivingAttackEvent event) {
        if (protectedAfterRevival(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void hurt(LivingHurtEvent event) {
        if (protectedAfterRevival(event.getEntity())) event.setCanceled(true);
        else if (empowered(event.getEntity())) event.setAmount(event.getAmount() * .1f);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void totem(LivingUseTotemEvent event) {
        var entity = event.getEntity();
        if (entity instanceof Player && entity.level() instanceof ServerLevel level
                && (owned(entity) != null || hostile(entity, level))) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        var entity = event.getEntity();
        var domain = owned(entity);
        if (domain == null) return;
        var roof = domain.platform;
        var level = domain.level;
        // Command removal or construction on top of the foothold should not teleport into a solid block.
        if (roof == null) return;
        event.setCanceled(true);
        entity.setHealth(entity.getMaxHealth() * .5f);
        entity.teleportTo(roof.getX()+.5, roof.getY()+1, roof.getZ()+.5);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.fallDistance = 0;
        entity.clearFire();
        domain.protectionUntil = Math.min(level.getGameTime()+100, domain.active+DomainShape.DURATION+domain.extraDuration);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void domainKill(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        var victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        if (event.getSource().getEntity() instanceof LivingEntity killer) {
            var domain = owned(killer);
            if (domain != null && !domain.owner.equals(victim.getUUID()) && domain.shape.contains(level, victim)) {
                int bonus = StellarCurioHooks.domainKillDurationBonusTicks(killer, victim);
                if (bonus > 0) domain.extraDuration = Math.min(domain.extraDuration + bonus, 600);
            }
        }
        // Return any genuinely dying entity out of the elevated out-of-build-height combat layer
        // so death drops, gravestone mods, and boss death-loot chests (e.g. Goety Apollyon) place cleanly.
        if (victim.getY() >= level.getMaxBuildHeight()) {
            var d = domainAt(level, victim.getX(), victim.getY(), victim.getZ());
            if (d != null || victim.getPersistentData().contains(AstralRealm.RETURN)) {
                AstralRealm.restoreForDeath(victim, d != null ? d.exterior.origin() : null);
            }
        }
    }
}
