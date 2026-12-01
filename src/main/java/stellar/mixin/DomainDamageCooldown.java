package stellar.mixin;

import net.minecraft.tags.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import stellar.domain.ShrineDomains;

@Mixin(DamageSource.class)
public abstract class DomainDamageCooldown {
    @org.spongepowered.asm.mixin.Unique private static final net.minecraft.resources.ResourceLocation STELLAR_BUCKET =
            new net.minecraft.resources.ResourceLocation("cataclysm", "bypasses_hurt_time");
    @Inject(method="is(Lnet/minecraft/tags/TagKey;)Z", at=@At("HEAD"), cancellable=true)
    private void stellar$allowRapidHits(TagKey<DamageType> tag, CallbackInfoReturnable<Boolean> callback) {
        if ((tag == DamageTypeTags.BYPASSES_COOLDOWN || tag.location().equals(STELLAR_BUCKET)) && ((DamageSource)(Object)this).getEntity() instanceof LivingEntity caster
                && ShrineDomains.empowered(caster)) callback.setReturnValue(true);
    }
}
