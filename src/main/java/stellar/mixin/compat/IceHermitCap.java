package stellar.mixin.compat;

import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import stellar.domain.ShrineDomains;

@Pseudo
@Mixin(targets="com.mega.revelationfix.common.entity.boss.IceHermitEntity", remap=false)
public abstract class IceHermitCap {
    @Redirect(method="bossHurt", at=@At(value="INVOKE", target="Ljava/lang/Math;min(FF)F"), require=0)
    private float stellar$cap(float damage, float limit, DamageSource source, float raw, float cap) {
        return ShrineDomains.empoweredAttack(source) ? damage : Math.min(damage, limit);
    }
}
