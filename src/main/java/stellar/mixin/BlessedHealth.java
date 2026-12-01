package stellar.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import stellar.ward.WardRegistry;
import stellar.domain.ShrineDomains;

@Mixin(LivingEntity.class)
public abstract class BlessedHealth {
    @Inject(method="setHealth(F)V",at=@At("HEAD"),cancellable=true)
    private void stellar$protectHealth(float value,CallbackInfo info) {
        LivingEntity self=(LivingEntity)(Object)this;
        if (!ShrineDomains.paying(self) && (WardRegistry.protects(self) || ShrineDomains.protectedAfterRevival(self))
                && value < self.getHealth()) info.cancel();
    }
}
