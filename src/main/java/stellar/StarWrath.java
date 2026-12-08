package stellar;

import java.util.Optional;
import java.util.List;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.events.SpellDamageEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.*;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.MinecraftForge;

@AutoSpellConfig
public final class StarWrath extends AbstractSpell {
    static final int RANGE = 128;
    private static final ResourceLocation NAME = Stellar.id("star_wrath");
    private final DefaultConfig config = new DefaultConfig().setSchoolResource(Stellar.SCHOOL)
            .setMinRarity(SpellRarity.LEGENDARY).setMaxLevel(1).setCooldownSeconds(12).build();
    public StarWrath() {
        baseManaCost = 300;
        manaCostPerLevel = 0;
        castTime = 60;
        baseSpellPower = 500;
        spellPowerPerLevel = 0;
    }
    @Override public ResourceLocation getSpellResource() { return NAME; }
    @Override public DefaultConfig getDefaultConfig() { return config; }
    @Override public CastType getCastType() { return CastType.LONG; }
    @Override public Optional<SoundEvent> getCastStartSound() { return Optional.of(SoundEvents.BEACON_ACTIVATE); }
    @Override public Optional<SoundEvent> getCastFinishSound() { return Optional.empty(); }
    @Override public List<MutableComponent> getUniqueInfo(int rank, LivingEntity caster) {
        var damage = Utils.stringTruncation(getSpellPower(rank, caster), 1);
        return List.of(Component.translatable("ui.irons_spellbooks.damage", damage),
                Component.translatable("ui.stellar_spells.penetration"));
    }

    private static boolean visible(LivingEntity caster, LivingEntity target) {
        var ray = new ClipContext(caster.getEyePosition(), target.getEyePosition(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster);
        return caster.level().clip(ray).getType() == HitResult.Type.MISS;
    }
    private static boolean valid(LivingEntity caster, LivingEntity target) {
        return target != null && target != caster && target.isAlive() && !target.isSpectator()
                && caster.distanceToSqr(target) <= RANGE * RANGE
                && !DamageSources.isFriendlyFireBetween(caster, target) && visible(caster, target);
    }
    @Override public boolean checkPreCastConditions(Level level, int rank, LivingEntity caster, MagicData data) {
        return Utils.preCastTargetHelper(level, caster, data, this, RANGE, 0.25f, true,
                target -> valid(caster, target));
    }
    private static LivingEntity locked(ServerLevel level, MagicData data) {
        return data.getAdditionalCastData() instanceof TargetEntityCastData lock ? lock.getTarget(level) : null;
    }
    @Override public void onServerCastTick(Level level, int rank, LivingEntity caster, MagicData data) {
        if (!(level instanceof ServerLevel server) || data.getCastDurationRemaining() % 5 != 0) return;
        var target = locked(server, data);
        if (target != null) StellarEffect.charge(server, caster, target, data);
    }
    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (!(level instanceof ServerLevel server)) return;
        var target = locked(server, data);
        if (!valid(caster, target)) return;
        var damage = getDamageSource(caster);
        // Preserve Iron's cancellable spell event, then apply its school multiplier with 50% penetration.
        var event = new SpellDamageEvent(target, getSpellPower(rank, caster), damage);
        if (MinecraftForge.EVENT_BUS.post(event)) return;
        float multiplier = penetrated(DamageSources.getResist(target, getSchoolType()));
        caster.setLastHurtMob(target);
        StellarEffect.strike(server, caster, target);
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 2.0f, 0.85f);
        if (caster instanceof ServerPlayer player && caster.distanceToSqr(target) > 32*32) {
            player.playNotifySound(SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, .45f, .72f);
        }
        target.hurt(damage, event.getAmount() * multiplier);
        stellar.curio.StellarCurioHooks.notifyStarlightCast(caster, this);
        super.onCast(level, rank, caster, source, data);
    }
    static float penetrated(float multiplier) {
        return multiplier < 1 ? 0.5f + 0.5f * Math.max(0, multiplier) : multiplier;
    }
}
