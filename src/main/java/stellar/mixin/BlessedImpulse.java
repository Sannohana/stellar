package stellar.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import stellar.ward.WardRegistry;

@Mixin(Entity.class)
public abstract class BlessedImpulse {
    @Inject(method="push(DDD)V",at=@At("HEAD"),cancellable=true)
    private void stellar$blockImpulse(double x,double y,double z,CallbackInfo info) {
        if ((Object)this instanceof LivingEntity living && WardRegistry.protects(living)) info.cancel();
    }
}
