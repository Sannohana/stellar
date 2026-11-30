package stellar.ward;

import java.util.List;
import java.util.Optional;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import stellar.Stellar;

@AutoSpellConfig
public final class StellarBlessing extends AbstractSpell {
    public static final ResourceLocation ID = new ResourceLocation("stellar_spells","stellar_blessing");
    public static final int DURATION = 100;
    private final DefaultConfig defaults = new DefaultConfig().setSchoolResource(Stellar.SCHOOL)
            .setMinRarity(SpellRarity.LEGENDARY).setMaxLevel(1).setCooldownSeconds(20).build();
    public StellarBlessing() {
        baseManaCost = 500;
        manaCostPerLevel = 0;
        castTime = 0;
    }
    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public DefaultConfig getDefaultConfig() { return defaults; }
    @Override public CastType getCastType() { return CastType.INSTANT; }
    @Override public Optional<SoundEvent> getCastFinishSound() { return Optional.of(SoundEvents.AMETHYST_BLOCK_CHIME); }
    @Override public List<MutableComponent> getUniqueInfo(int level, LivingEntity caster) {
        return List.of(Component.translatable("ui.stellar_spells.stellar_blessing.duration"));
    }
    @Override public void onCast(Level level,int rank,LivingEntity caster,CastSource source,MagicData data) {
        if (!(level instanceof ServerLevel)) return;
        caster.addEffect(createWard(WardRegistry.EFFECT.get()),caster);
        if (WardRegistry.protects(caster)) WardProtection.cleanse(caster);
        super.onCast(level,rank,caster,source,data);
    }
    static MobEffectInstance createWard(MobEffect type) {
        // Separate vanilla HUD visibility from the orbiting star particles.
        var ward = new MobEffectInstance(type,DURATION,0,false,false,true);
        ward.setCurativeItems(List.of());
        return ward;
    }
}
