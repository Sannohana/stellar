package stellar.item;

import io.redspace.ironsspellbooks.api.events.SpellDamageEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.network.ClientboundSyncMana;
import io.redspace.ironsspellbooks.setup.Messages;
import java.util.List;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import stellar.Stellar;
import stellar.domain.ShrineDomains;
import stellar.registry.ModAttributes;
import stellar.ritual.AstrolabeAltarBlockEntity;
import stellar.ward.WardRegistry;

/**
 * 「辉光再现之日」四件套全套效果事件处理器：
 * 1. 免疫摔落伤害与火焰伤害
 * 2. 全伤害来源 30% 减伤（不含 /kill 与虚空）
 * 3. 对亡灵生物额外造成 50% 伤害
 * 4. 绝境星盾：血量被压至 30% 以下或致死时，自动触发 3 秒「星辰的加护」（60 秒冷却）
 * 5. 净世回蓝：击杀亡灵生物恢复 30 点铁魔法法力
 * 6. 辉光烙印：法术命中目标叠加星印，满 3 层在目标身上星屑爆裂 + 彩光一闪并造成额外星辉伤害
 * 7. 苍穹共鸣：露天夜空或星仪神域内施法蓝耗降低 10%，且阻止自然幻翼在周围生成
 */
@Mod.EventBusSubscriber(modid = Stellar.ID)
public final class RadianceSetBonus {
    private static final String SHIELD_CD_KEY = "stellar_radiance_shield_cd";
    private static final String MARK_STACKS_KEY = "stellar_radiance_mark_stacks";
    private static final String MARK_LAST_KEY = "stellar_radiance_mark_last";

    public static final int SHIELD_DURATION_TICKS = 60;      // 3 秒星辰的加护
    public static final long SHIELD_COOLDOWN_TICKS = 1200L;  // 60 秒内置冷却
    public static final float UNDEAD_KILL_MANA = 30.0f;      // 击杀亡灵回蓝量
    public static final int MARK_TRIGGER_STACKS = 3;         // 星印满层数
    public static final long MARK_ICD_TICKS = 10L;           // 同目标 0.5 秒叠层防抖（防多段技能瞬间叠满）
    public static final long MARK_EXPIRE_TICKS = 160L;       // 8 秒未续则清空星印

    private static final ResourceKey<DamageType> STARLIGHT_DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, Stellar.SCHOOL);

    // 防止星屑爆裂自身的伤害在某些模组环境下再次触发星印叠层造成递归
    private static final ThreadLocal<Boolean> DETONATING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private RadianceSetBonus() {}

    /**
     * 1) 免疫摔落伤害与火焰伤害：
     * 挂在 LivingAttackEvent（早于 LivingHurtEvent），可连受击红屏、击退和受击音效一并免除。
     */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !RadianceArmorItem.hasFullSet(entity)) return;

        DamageSource source = event.getSource();
        if (source.is(DamageTypeTags.IS_FALL)) {
            entity.fallDistance = 0f;
            event.setCanceled(true);
        } else if (source.is(DamageTypeTags.IS_FIRE)) {
            if (entity.isOnFire()) entity.clearFire();
            event.setCanceled(true);
        }
    }

    /**
     * 2) 亡灵 +50% 伤害、全来源 30% 免伤、以及「绝境星盾」触发。
     */
    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getAmount() <= 0f) return;

        // 进攻端：穿戴满套对亡灵生物额外造成 50% 伤害（近战、弓箭、法术均生效）
        if (event.getSource().getEntity() instanceof LivingEntity attacker
                && attacker != victim
                && RadianceArmorItem.hasFullSet(attacker)
                && victim.getMobType() == MobType.UNDEAD) {
            event.setAmount(event.getAmount() * 1.5f);
        }

        // 防御端：穿戴满套获得所有常规伤害 30% 减伤（跳过 /kill 与虚空等无视无敌的伤害）
        if (!RadianceArmorItem.hasFullSet(victim)) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;

        float reduced = event.getAmount() * 0.7f;
        event.setAmount(reduced);

        // 绝境星盾：本次伤害后血量 <= 30% 最大生命时，自动触发 3 秒「星辰的加护」（60 秒冷却）
        if (!WardRegistry.EFFECT.isPresent() || WardRegistry.protects(victim)) return;
        float remaining = victim.getHealth() - reduced;
        if (remaining <= victim.getMaxHealth() * 0.30f) {
            long now = victim.level().getGameTime();
            CompoundTag data = victim.getPersistentData();
            if (now >= data.getLong(SHIELD_CD_KEY)) {
                data.putLong(SHIELD_CD_KEY, now + SHIELD_COOLDOWN_TICKS);
                triggerStarShield(victim);
                // 若本次伤害本来会致死，直接抵消这一击保住穿戴者
                if (remaining <= 0f) {
                    event.setCanceled(true);
                }
            }
        }
    }

    private static void triggerStarShield(LivingEntity entity) {
        MobEffectInstance ward = new MobEffectInstance(
                WardRegistry.EFFECT.get(), SHIELD_DURATION_TICKS, 0, false, false, true);
        ward.setCurativeItems(List.of());
        entity.addEffect(ward);

        // 顺手清除所有负面效果（与星辰的加护表现一致）
        List<net.minecraft.world.effect.MobEffect> harmful = entity.getActiveEffects().stream()
                .map(MobEffectInstance::getEffect)
                .filter(e -> e.getCategory() == MobEffectCategory.HARMFUL)
                .toList();
        harmful.forEach(entity::removeEffect);
        if (entity.isOnFire()) entity.clearFire();

        if (entity.level() instanceof ServerLevel server) {
            double x = entity.getX(), y = entity.getY(0.5), z = entity.getZ();
            server.sendParticles(ParticleTypes.FLASH, x, y, z, 1, 0, 0, 0, 0);
            server.sendParticles(ParticleTypes.END_ROD, x, y, z, 18, 0.5, 0.7, 0.5, 0.14);
            server.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.1f, 1.3f);

            // 轻柔震退身边贴脸敌人，拉开安全身位
            AABB box = entity.getBoundingBox().inflate(4.5);
            for (LivingEntity nearby : server.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != entity && e.isAlive() && !e.isAlliedTo(entity))) {
                double dx = nearby.getX() - x, dz = nearby.getZ() - z;
                double dist = Math.max(0.2, Math.hypot(dx, dz));
                nearby.push((dx / dist) * 0.75, 0.28, (dz / dist) * 0.75);
                nearby.hurtMarked = true;
            }
        }
    }

    /**
     * 3) 净世回蓝：击杀亡灵生物立刻恢复 30 点铁魔法法力，并同步客户端蓝条。
     */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || victim.getMobType() != MobType.UNDEAD) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        if (!RadianceArmorItem.hasFullSet(player)) return;

        MagicData magic = MagicData.getPlayerMagicData(player);
        float maxMana = (float) player.getAttributeValue(AttributeRegistry.MAX_MANA.get());
        float nextMana = Math.min(maxMana, magic.getMana() + UNDEAD_KILL_MANA);
        if (nextMana > magic.getMana()) {
            magic.setMana(nextMana);
            Messages.sendToPlayer(new ClientboundSyncMana(magic), player);
        }
    }

    /**
     * 4) 辉光烙印：法术命中同一目标叠层，满 3 层在实体身上原地星屑爆裂 + 彩光一闪。
     */
    @SubscribeEvent
    public static void onSpellDamage(SpellDamageEvent event) {
        if (Boolean.TRUE.equals(DETONATING.get())) return;
        LivingEntity target = event.getEntity();
        if (!(target.level() instanceof ServerLevel server)) return;
        if (!(event.getSpellDamageSource().getEntity() instanceof LivingEntity caster)) return;
        if (caster == target || !RadianceArmorItem.hasFullSet(caster)) return;

        long now = server.getGameTime();
        CompoundTag tag = target.getPersistentData();
        long last = tag.getLong(MARK_LAST_KEY);
        if (now - last < MARK_ICD_TICKS) return;

        int stacks = (now - last > MARK_EXPIRE_TICKS) ? 0 : tag.getInt(MARK_STACKS_KEY);
        stacks++;
        tag.putLong(MARK_LAST_KEY, now);

        double x = target.getX(), y = target.getY(0.5), z = target.getZ();
        if (stacks < MARK_TRIGGER_STACKS) {
            tag.putInt(MARK_STACKS_KEY, stacks);
            // 轻量星印叠层提示粒子
            server.sendParticles(ParticleTypes.END_ROD, x, y, z, 4 + stacks * 2, 0.25, 0.35, 0.25, 0.04);
            return;
        }

        // 满 3 层：清空层数，直接在目标身上触发星屑爆裂 + 彩光一闪！
        tag.remove(MARK_STACKS_KEY);

        // 彩光一闪（原版单粒子爆闪，零卡顿）
        server.sendParticles(ParticleTypes.FLASH, x, y, z, 1, 0, 0, 0, 0);
        // 星屑四散（白光星点 + 星紫渐变流光金彩色星屑）
        server.sendParticles(ParticleTypes.END_ROD, x, y, z, 16, 0.35, 0.45, 0.35, 0.18);
        server.sendParticles(
                new DustColorTransitionOptions(new Vector3f(0.78f, 0.55f, 1.0f), new Vector3f(1.0f, 0.88f, 0.50f), 1.35f),
                x, y, z, 20, 0.55, 0.55, 0.55, 0.09);
        server.playSound(null, x, y, z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.9f, 1.35f);
        server.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.PLAYERS, 0.7f, 1.25f);

        // 伤害随穿戴者的星辉法术强度自然成长，且归属施法者（击杀亡灵也能正常触发回蓝和掉落）
        double power = caster.getAttributeValue(ModAttributes.STARLIGHT_SPELL_POWER.get());
        float burstDamage = (float) Math.max(10.0, 12.0 * Math.max(1.0, power));
        var holder = server.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(STARLIGHT_DAMAGE);
        DamageSource burstSource = new DamageSource(holder, caster);

        DETONATING.set(Boolean.TRUE);
        int prevInvuln = target.invulnerableTime;
        try {
            // 临时清零无敌帧，既保证星屑爆裂必中，也避免抢占后续触发法术本身的伤害判定
            target.invulnerableTime = 0;
            target.hurt(burstSource, burstDamage);
            target.invulnerableTime = prevInvuln;
            if (target.getMobType() == MobType.UNDEAD) {
                target.setSecondsOnFire(4);
            }
        } finally {
            DETONATING.set(Boolean.FALSE);
        }
    }

    /**
     * 5) 苍穹共鸣（减耗）：露天夜空或星仪神域内，施放法术蓝耗降低 10%。
     */
    @SubscribeEvent
    public static void onSpellCast(SpellOnCastEvent event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || !RadianceArmorItem.hasFullSet(player)) return;
        if (!inStarlightResonance(player)) return;

        int cost = event.getManaCost();
        if (cost > 1) {
            event.setManaCost(Math.max(1, Math.round(cost * 0.90f)));
        }
    }

    public static boolean inStarlightResonance(LivingEntity entity) {
        if (ShrineDomains.empowered(entity)) return true;
        return AstrolabeAltarBlockEntity.isNight(entity.level())
                && AstrolabeAltarBlockEntity.hasOpenSky(entity.level(), entity.blockPosition());
    }

    /**
     * 6) 苍穹共鸣（驱逐幻翼）：穿戴满套时，阻止自然幻翼在周围 48 格内生成。
     */
    @SubscribeEvent
    public static void onPhantomSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (!(event.getEntity() instanceof Phantom phantom)) return;
        if (event.getSpawnType() != MobSpawnType.NATURAL) return;

        Player near = event.getLevel().getNearestPlayer(phantom, 48.0);
        if (near != null && RadianceArmorItem.hasFullSet(near)) {
            event.setSpawnCancelled(true);
        }
    }
}
