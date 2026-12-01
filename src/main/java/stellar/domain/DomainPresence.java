package stellar.domain;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import stellar.mixin.DomainEffectAccess;
import stellar.registry.ModAttributes;

/** Own only the domain's temporary modifiers and short-lived vanilla effect layers. */
final class DomainPresence {
    private static final AttributeModifier ARMOR = modifier("7610d052-c302-4b7a-b0ad-789f2666ecdd", -1);
    private static final AttributeModifier TOUGHNESS = modifier("ed07623e-082e-4730-a5bb-0e70bf0091ea", -1);
    private static final AttributeModifier POWER = modifier("e90a76db-709a-499c-a640-3add57cf4a88", 1);
    private static final int LEASE = 30;
    private final Map<MobEffect, MobEffectInstance> supplied = new HashMap<>();

    void apply(LivingEntity entity, boolean owner, boolean hostile) {
        attribute(entity, Attributes.ARMOR, ARMOR, hostile);
        attribute(entity, Attributes.ARMOR_TOUGHNESS, TOUGHNESS, hostile);
        attribute(entity, ModAttributes.STARLIGHT_SPELL_POWER.get(), POWER, owner);
        effect(entity, MobEffects.DAMAGE_BOOST, 2, owner);
        effect(entity, MobEffects.MOVEMENT_SPEED, 1, owner);
        effect(entity, MobEffects.GLOWING, 0, hostile);
    }

    private static AttributeModifier modifier(String id, double amount) {
        return new AttributeModifier(UUID.fromString(id), "Astral Shrine", amount, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }

    private static void attribute(LivingEntity entity, Attribute type, AttributeModifier modifier, boolean needed) {
        var attribute = entity.getAttribute(type);
        if (attribute == null) return;
        if (needed && !attribute.hasModifier(modifier)) attribute.addTransientModifier(modifier);
        if (!needed && attribute.hasModifier(modifier)) attribute.removeModifier(modifier);
    }

    private void effect(LivingEntity entity, MobEffect type, int amplifier, boolean needed) {
        var current = entity.getEffect(type);
        if (needed) {
            if (current != null && (current.getAmplifier() > amplifier || (current.getAmplifier() == amplifier
                    && (current.isInfiniteDuration() || current.getDuration() > 5)))) return;
            var layer = new MobEffectInstance(type, LEASE, amplifier, false, false, true);
            if (entity.addEffect(layer)) supplied.put(type, entity.getEffect(type));
            return;
        }
        var previous = supplied.remove(type);
        if (previous == null || previous != current || current.getAmplifier() != amplifier
                || current.isInfiniteDuration() || current.getDuration() > LEASE) return;
        var hidden = ((DomainEffectAccess)current).stellar$getHidden();
        entity.removeEffect(type);
        if (hidden != null) entity.addEffect(hidden);
    }
}
