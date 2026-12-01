package stellar.domain;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.ForgeConfigSpec;
import java.util.function.BooleanSupplier;

/** Revelation settles one attack across hurt, damage events and a later health write. */
public final class ApollyonHit {
    private static final ThreadLocal<LivingEntity> TARGET = new ThreadLocal<>();

    public static boolean run(LivingEntity target, DamageSource source, BooleanSupplier original) {
        var previous = TARGET.get();
        if (ShrineDomains.empoweredAttack(source)) TARGET.set(target);
        else TARGET.remove();
        try { return original.getAsBoolean(); }
        finally {
            if (previous == null) TARGET.remove();
            else TARGET.set(previous);
        }
    }
    public static boolean active() { return TARGET.get() != null; }
    public static boolean targeting(Object target) { return target != null && target == TARGET.get(); }

    public static boolean isCap(Object config) {
        if (!active()) return false;
        return config == Config.CAP;
    }
    private static final class Config {
        static final ForgeConfigSpec.ConfigValue<?> CAP = find();
        private static ForgeConfigSpec.ConfigValue<?> find() {
            try {
                return (ForgeConfigSpec.ConfigValue<?>)Class.forName("z1gned.goetyrevelation.config.ModConfig")
                        .getField("APOLLYON_HURT_LIMIT").get(null);
            } catch (ReflectiveOperationException absent) { return null; }
        }
    }
}
