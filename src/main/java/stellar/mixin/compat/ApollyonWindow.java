package stellar.mixin.compat;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import stellar.domain.ApollyonHit;

@Pseudo
@Mixin(targets="com.mega.revelationfix.common.apollyon.common.ApollyonDamageWindow", remap=false)
public abstract class ApollyonWindow {
    // local 7 is the damage after the encounter's own attack reducer; keep that reduction.
    @ModifyVariable(method="prepareHealthChange(FF)Lcom/mega/revelationfix/common/apollyon/common/ApollyonDamageWindow$HealthChange;",
            at=@At(value="STORE"), index=8, require=0)
    private boolean stellar$outsideWindow(boolean inWindow) {
        return inWindow && !ApollyonHit.active();
    }
}
