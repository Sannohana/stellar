package stellar.curio;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * Reserved base class for Stellar Spells Curios accessories (rings, necklaces, charms, cloaks, bracers).
 * Subclasses can declaratively add attributes and override domain / starlight spell lifecycle hooks
 * without modifying core spell or domain classes.
 */
public abstract class StarlightCurioItem extends Item implements ICurioItem {
    protected StarlightCurioItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    /** Override to contribute attribute modifiers while equipped in a Curios slot. */
    protected void buildAttributes(SlotContext slotContext, UUID uuid, ItemStack stack,
                                   ImmutableMultimap.Builder<Attribute, AttributeModifier> builder) {}

    @Override
    public final Multimap<Attribute, AttributeModifier> getAttributeModifiers(SlotContext slotContext, UUID uuid, ItemStack stack) {
        var builder = ImmutableMultimap.<Attribute, AttributeModifier>builder();
        buildAttributes(slotContext, uuid, stack, builder);
        return builder.build();
    }

    @Override
    public boolean canEquipFromUse(SlotContext slotContext, ItemStack stack) {
        return true;
    }

    /** Multiplier on the Astral Shrine health sacrifice (1.0 = default 50% current HP, 0.5 = 25%, 0.0 = free). */
    public float domainHealthCostMultiplier(LivingEntity caster, ItemStack stack) {
        return 1.0f;
    }

    /** Additional Astral Shrine duration in ticks (20 ticks = 1 second). */
    public int domainExtraDurationTicks(LivingEntity caster, ItemStack stack) {
        return 0;
    }

    /** Bonus duration ticks granted when the caster defeats an enemy inside Astral Shrine. */
    public int domainKillDurationBonusTicks(LivingEntity caster, LivingEntity victim, ItemStack stack) {
        return 0;
    }

    /** Optional mana cost multiplier for Starlight school spells (e.g., water/night charms). */
    public float starlightManaCostMultiplier(LivingEntity caster, ItemStack stack, AbstractSpell spell) {
        return 1.0f;
    }

    /** Invoked on the server when the wearer enters an Astral Shrine domain. */
    public void onDomainEnter(LivingEntity entity, ItemStack stack) {}

    /** Invoked on the server after the wearer casts any Starlight school spell. */
    public void onStarlightSpellCast(LivingEntity caster, AbstractSpell spell, ItemStack stack) {}
}
