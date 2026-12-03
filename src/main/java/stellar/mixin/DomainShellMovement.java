package stellar.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import stellar.domain.ShrineDomains;

@Mixin(Entity.class)
public abstract class DomainShellMovement {
    @ModifyVariable(method="move",at=@At("HEAD"),argsOnly=true)
    private Vec3 stellar$closedShell(Vec3 motion) {
        return (Object)this instanceof LivingEntity living ? ShrineDomains.outsideMotion(living,motion) : motion;
    }
}
