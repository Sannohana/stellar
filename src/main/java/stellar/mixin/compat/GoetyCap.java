package stellar.mixin.compat;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import stellar.domain.ShrineDomains;

@Pseudo
@Mixin(targets="com.Polarice3.Goety.utils.MobUtil", remap=false)
public abstract class GoetyCap {
    @Redirect(method="bossHurt", at=@At(value="INVOKE", target="Ljava/lang/Math;min(FF)F"), require=0)
    private static float stellar$cap(float damage, float limit, LivingEntity victim, DamageSource source, float raw, float cap) {
        return ShrineDomains.empoweredAttack(source) ? damage : Math.min(damage, limit);
    }
}
