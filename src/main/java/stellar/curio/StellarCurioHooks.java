package stellar.curio;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import java.util.function.BiConsumer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Dispatcher for equipped {@link StarlightCurioItem} accessories.
 * Already wired into Astral Shrine and Starlight spell casts so future accessories work out of the box.
 */
public final class StellarCurioHooks {
    public static void forEachEquipped(LivingEntity entity, BiConsumer<StarlightCurioItem, ItemStack> action) {
        if (entity == null) return;
        CuriosApi.getCuriosInventory(entity).ifPresent(handler -> {
            for (var result : handler.findCurios(stack -> stack.getItem() instanceof StarlightCurioItem)) {
                ItemStack stack = result.stack();
                if (stack.getItem() instanceof StarlightCurioItem curio) {
                    action.accept(curio, stack);
                }
            }
        });
    }

    public static float domainHealthCostMultiplier(LivingEntity caster) {
        float[] mult = {1.0f};
        forEachEquipped(caster, (curio, stack) -> mult[0] *= Math.max(0.0f, curio.domainHealthCostMultiplier(caster, stack)));
        return Mth.clamp(mult[0], 0.0f, 1.0f);
    }

    public static int domainExtraDurationTicks(LivingEntity caster) {
        int[] extra = {0};
        forEachEquipped(caster, (curio, stack) -> extra[0] += Math.max(0, curio.domainExtraDurationTicks(caster, stack)));
        return extra[0];
    }

    public static int domainKillDurationBonusTicks(LivingEntity caster, LivingEntity victim) {
        int[] extra = {0};
        forEachEquipped(caster, (curio, stack) -> extra[0] += Math.max(0, curio.domainKillDurationBonusTicks(caster, victim, stack)));
        return extra[0];
    }

    public static float starlightManaCostMultiplier(LivingEntity caster, AbstractSpell spell) {
        float[] mult = {1.0f};
        forEachEquipped(caster, (curio, stack) -> mult[0] *= Math.max(0.05f, curio.starlightManaCostMultiplier(caster, stack, spell)));
        return Mth.clamp(mult[0], 0.1f, 2.0f);
    }

    public static void notifyDomainEnter(LivingEntity entity) {
        forEachEquipped(entity, (curio, stack) -> curio.onDomainEnter(entity, stack));
    }

    public static void notifyStarlightCast(LivingEntity caster, AbstractSpell spell) {
        forEachEquipped(caster, (curio, stack) -> curio.onStarlightSpellCast(caster, spell, stack));
    }

    private StellarCurioHooks() {}
}
