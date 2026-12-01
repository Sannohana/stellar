package stellar.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import stellar.domain.ApollyonHit;

@Pseudo
@Mixin(targets="com.Polarice3.Goety.common.entities.boss.Apostle", remap=false)
public abstract class ApollyonAttack {
    @WrapMethod(method={"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            "m_6469_(Lnet/minecraft/world/damagesource/DamageSource;F)Z"}, remap=false, require=0)
    private boolean stellar$hit(DamageSource source, float damage, Operation<Boolean> original) {
        return ApollyonHit.run((LivingEntity)(Object)this, source, () -> original.call(source, damage));
    }
}
