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

@Mod.EventBusSubscriber(modid = Stellar.ID)
public final class ShrineDomains {
    private static final Map<ServerLevel, Map<UUID, ShrineDomain>> LEVELS = new IdentityHashMap<>();
    private static final Map<LivingEntity, DomainPresence> PRESENCE = new IdentityHashMap<>();
    private static final ThreadLocal<LivingEntity> PAYING = new ThreadLocal<>();

    static void open(ServerLevel level, LivingEntity caster, ShrineDomainSpell spell) {
        var domains = LEVELS.computeIfAbsent(level, ignored -> new LinkedHashMap<>());
        var previous = domains.remove(caster.getUUID());
        if (previous != null) previous.close();
        var domain = new ShrineDomain(level, caster, spell);
        domains.put(caster.getUUID(), domain);
        PAYING.set(caster);
        try { caster.setHealth(caster.getHealth() * .5f); }
        finally { PAYING.remove(); }
        domain.message(false).broadcast(level);
        domain.strike(true);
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

    @SubscribeEvent public static void living(LivingEvent.LivingTickEvent event) {
        var entity = event.getEntity();
        if (entity.level() instanceof ServerLevel level && (LEVELS.containsKey(level) || PRESENCE.containsKey(entity)))
            updatePresence(entity);
    }

    static void updatePresence(LivingEntity entity) {
        var level = (ServerLevel) entity.level();
        boolean owner = empowered(entity), hostile = hostile(entity, level);
        if (owner || hostile) PRESENCE.computeIfAbsent(entity, ignored -> new DomainPresence()).apply(entity, owner, hostile);
        else clearPresence(entity);
    }

    private static void clearPresence(LivingEntity entity) {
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
        if (player instanceof ServerPlayer server)
            for (var domain : domains(server.serverLevel()).values()) domain.message(false).send(server);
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
        if (roof == null || !level.getBlockState(roof).is(ShrinePlatform.BLOCK.get()) || !level.getBlockState(roof.above()).isAir()
                || !level.getBlockState(roof.above(2)).isAir()) return;
        event.setCanceled(true);
        entity.setHealth(entity.getMaxHealth() * .5f);
        entity.teleportTo(roof.getX()+.5, roof.getY()+1, roof.getZ()+.5);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.fallDistance = 0;
        entity.clearFire();
        domain.protectionUntil = Math.min(level.getGameTime()+100, domain.active+DomainShape.DURATION);
    }
}
