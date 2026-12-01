package stellar.mixin.compat;

import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import stellar.domain.ShrineDomains;

@Pseudo
@Mixin(targets={"com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.LLibrary_Boss_Monster",
        "com.github.L_Ender.cataclysm.entity.InternalAnimationMonster.IABossMonsters.IABoss_monster"}, remap=false)
public abstract class CataclysmCap {
    @Redirect(method={"hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
            "m_6469_(Lnet/minecraft/world/damagesource/DamageSource;F)Z"},
            at=@At(value="INVOKE", target="Ljava/lang/Math;min(FF)F", ordinal=0), require=0)
    private float stellar$cap(float limit, float damage, DamageSource source, float raw) {
        return ShrineDomains.empoweredAttack(source) ? damage : Math.min(limit, damage);
    }
}
