package stellar.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;

import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import stellar.registry.ModAttributes;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class RadianceArmorItem extends ArmorItem {

    private final Type armorType;

    public RadianceArmorItem(
            ArmorMaterial material,
            Type type,
            Properties properties) {

        super(material, type, properties);
        this.armorType = type;
    }

    @Override
    public Multimap<Attribute, AttributeModifier>
            getDefaultAttributeModifiers(EquipmentSlot slot) {

        var original = super.getDefaultAttributeModifiers(slot);

        if (slot != armorType.getSlot()) {
            return original;
        }

        var builder =
            ImmutableMultimap.<Attribute, AttributeModifier>builder();

        // 保留原版防具属性
        builder.putAll(original);

        // 所有部位共有的法术强度
        addModifier(
            builder,
            AttributeRegistry.SPELL_POWER.get(),
            "spell_power",
            0.25,
            AttributeModifier.Operation.MULTIPLY_BASE
        );
        //所有部位的星辉法术强度
        addModifier(
            builder,
            ModAttributes.STARLIGHT_SPELL_POWER.get(),
            "starlight_spell_power",
            0.30,
            AttributeModifier.Operation.MULTIPLY_BASE
        );

        // 不同部位的独立属性
        switch (armorType) {
            case HELMET -> {
                addMana(builder, 100);
                addModifier(
                    builder,
                    AttributeRegistry.CAST_TIME_REDUCTION.get(),
                    "cast_time",
                    0.25,
                    AttributeModifier.Operation.MULTIPLY_BASE
                );
            }
            case CHESTPLATE -> {
                addMana(builder, 200);
                addModifier(
                    builder,
                    AttributeRegistry.SPELL_RESIST.get(),
                    "spell_resist",
                    0.15,
                    AttributeModifier.Operation.MULTIPLY_BASE
                );
            }
            case LEGGINGS -> {
                addMana(builder, 150);
                addModifier(
                    builder,
                    AttributeRegistry.MANA_REGEN.get(),
                    "mana_regen",
                    0.20,
                    AttributeModifier.Operation.MULTIPLY_BASE
                );
            }
            case BOOTS -> {
                addMana(builder, 50);
                addModifier(
                    builder,
                    AttributeRegistry.COOLDOWN_REDUCTION.get(),
                    "cooldown",
                    0.30,
                    AttributeModifier.Operation.MULTIPLY_BASE
                );
            }
        }

        return builder.build();
    }

    private void addMana(
            ImmutableMultimap.Builder<Attribute, AttributeModifier> builder,
            double amount) {

        addModifier(
            builder,
            AttributeRegistry.MAX_MANA.get(),
            "max_mana",
            amount,
            AttributeModifier.Operation.ADDITION
        );
    }

    private void addModifier(
            ImmutableMultimap.Builder<Attribute, AttributeModifier> builder,
            Attribute attribute,
            String name,
            double amount,
            AttributeModifier.Operation operation) {

        String key = "stellar_spells:radiance/"
            + armorType.getName() + "/" + name;

        UUID uuid = UUID.nameUUIDFromBytes(
            key.getBytes(StandardCharsets.UTF_8)
        );

        builder.put(
            attribute,
            new AttributeModifier(
                uuid, key, amount, operation
            )
        );
    }
}