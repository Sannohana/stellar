package stellar.mixin.compat;

import net.minecraftforge.common.ForgeConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import stellar.domain.ApollyonHit;

@Mixin(value=ForgeConfigSpec.ConfigValue.class, remap=false)
public abstract class ApollyonConfigCap {
    @Inject(method="get", at=@At("HEAD"), cancellable=true)
    private void stellar$attackLimit(CallbackInfoReturnable<Object> result) {
        if (ApollyonHit.isCap(this)) result.setReturnValue(Double.valueOf(Float.MAX_VALUE));
    }
}
