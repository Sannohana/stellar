package stellar.ward;

import java.util.List;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid="stellar_spells")
public final class WardProtection {
    public static boolean harmful(MobEffectInstance effect) {
        return effect.getEffect().getCategory() == MobEffectCategory.HARMFUL;
    }
    static void cleanse(LivingEntity caster) {
        for (var effect : List.copyOf(caster.getActiveEffects())) {
            if (harmful(effect)) caster.removeEffect(effect.getEffect());
        }
        caster.clearFire();
        caster.setTicksFrozen(0);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attack(LivingAttackEvent event) {
        if (WardRegistry.protects(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void damage(LivingDamageEvent event) {
        if (WardRegistry.protects(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void knockback(LivingKnockBackEvent event) {
        if (WardRegistry.protects(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void explosion(ExplosionEvent.Detonate event) {
        // Vanilla explosions apply a separate velocity impulse and a player motion packet after damage.
        event.getAffectedEntities().removeIf(entity -> entity instanceof LivingEntity living && WardRegistry.protects(living));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void applicable(MobEffectEvent.Applicable event) {
        if (harmful(event.getEffectInstance()) && WardRegistry.protects(event.getEntity())) event.setResult(Event.Result.DENY);
    }
    @SubscribeEvent public static void added(MobEffectEvent.Added event) {
        var entity = event.getEntity();
        if (entity.level() instanceof ServerLevel level && event.getEffectInstance().getEffect()==WardRegistry.EFFECT.get())
            level.getChunkSource().broadcast(entity,new ClientboundUpdateMobEffectPacket(entity.getId(),event.getEffectInstance()));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void removed(MobEffectEvent.Remove event) {
        var entity=event.getEntity();
        if (entity.level() instanceof ServerLevel level && event.getEffect()==WardRegistry.EFFECT.get())
            level.getChunkSource().broadcast(entity,new ClientboundRemoveMobEffectPacket(entity.getId(),event.getEffect()));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void expired(MobEffectEvent.Expired event) {
        var entity=event.getEntity();
        if (entity.level() instanceof ServerLevel level && event.getEffectInstance().getEffect()==WardRegistry.EFFECT.get())
            level.getChunkSource().broadcast(entity,new ClientboundRemoveMobEffectPacket(entity.getId(),WardRegistry.EFFECT.get()));
    }
    @SubscribeEvent public static void track(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof LivingEntity living
                && WardRegistry.protects(living))
            player.connection.send(new ClientboundUpdateMobEffectPacket(living.getId(),living.getEffect(WardRegistry.EFFECT.get())));
    }
}
