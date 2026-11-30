package stellar.ward;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = "stellar_spells", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class WardRegistry {
    public static final ResourceLocation ID = StellarBlessing.ID;
    public static final RegistryObject<MobEffect> EFFECT = RegistryObject.create(ID, ForgeRegistries.MOB_EFFECTS);
    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(ForgeRegistries.Keys.MOB_EFFECTS, ID, BlessingEffect::new);
        event.register(SpellRegistry.SPELL_REGISTRY_KEY, ID, StellarBlessing::new);
    }
    public static boolean protects(LivingEntity entity) {
        // The health setter also runs while a new living entity is being constructed.
        if (!EFFECT.isPresent() || entity.getActiveEffectsMap()==null) return false;
        var effect=entity.getEffect(EFFECT.get());
        return effect!=null && effect.getDuration()!=0;
    }
    public static final class BlessingEffect extends MobEffect {
        public BlessingEffect() {
            super(MobEffectCategory.BENEFICIAL, 0xa99aff);
            addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE,"037c0d63-146a-4f0d-af1d-8cf26bb94a91",
                    1.0,AttributeModifier.Operation.ADDITION);
        }
        @Override public boolean isDurationEffectTick(int remaining,int amplifier) { return true; }
        @Override public void applyEffectTick(LivingEntity entity,int amplifier) {
            if (entity.level().isClientSide) return;
            if (entity.isOnFire()) entity.clearFire();
            if (entity.getTicksFrozen()>0) entity.setTicksFrozen(0);
        }
    }
}
