package stellar.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;

import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.Nullable;
import stellar.registry.ModAttributes;
import java.nio.charset.StandardCharsets;
import java.util.List;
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
    // 星辉套装流光色板：星蓝 -> 紫罗兰 -> 樱粉 -> 流光金
    private static final int[] STARLIGHT_GRADIENT = { 0x9ED2FF, 0xC68BFF, 0xFFB4DC, 0xFFE28A };

    public static int identifyArmorCount(LivingEntity entity) {
        if (entity == null) {
            return 0;
        }
        int count = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ARMOR) {
                var itemStack = entity.getItemBySlot(slot);
                if (itemStack.getItem() instanceof RadianceArmorItem) {
                    count++;
                }
            }
        }
        return count;
    }

    public static boolean hasFullSet(LivingEntity entity) {
        return identifyArmorCount(entity) == 4;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level world, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, world, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.stellar_spells.radiance_armor").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        if (FMLEnvironment.dist.isClient()) {
            if (RadianceClientHelper.localPlayerHasFullSet()) {
                addFlowingGradientLines(tooltip, "tooltip.stellar_spells.radiance_armor_full_set_bonus", STARLIGHT_GRADIENT, 3600L);
                if (RadianceClientHelper.isShiftDown()) {
                    String detail = Component.translatable("tooltip.stellar_spells.radiance_armor_full_set_detail").getString();
                    for (String line : detail.split("\\n", -1)) {
                        tooltip.add(Component.literal(line).withStyle(style -> style.withColor(0xD8C8FF)));
                    }
                } else {
                    tooltip.add(Component.translatable("tooltip.stellar_spells.hold_shift")
                            .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                }
            } else {
                tooltip.add(Component.translatable("tooltip.stellar_spells.radiance_armor_full_set_bonus_inactive")
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }

    private static void addFlowingGradientLines(List<Component> tooltip, String key, int[] palette, long periodMs) {
        String raw = Component.translatable(key).getString();
        String[] lines = raw.split("\\n", -1);
        for (int lineIdx = 0; lineIdx < lines.length; lineIdx++) {
            tooltip.add(flowingGradient(lines[lineIdx], palette, periodMs, lineIdx * 0.12f));
        }
    }

    private static MutableComponent flowingGradient(String text, int[] palette, long periodMs, float phaseOffset) {
        MutableComponent result = Component.empty();
        int len = text.length();
        float time = (Util.getMillis() % periodMs) / (float) periodMs;
        int n = palette.length;
        for (int i = 0; i < len; i++) {
            float pos = (float) i / Math.max(1, len);
            float cycle = ((pos - time + phaseOffset) % 1.0f + 1.0f) % 1.0f;
            float scaled = cycle * n;
            int idx = (int) scaled % n;
            int next = (idx + 1) % n;
            int rgb = lerpColor(palette[idx], palette[next], scaled - (int) scaled);
            result.append(Component.literal(String.valueOf(text.charAt(i)))
                    .withStyle(style -> style.withColor(rgb)));
        }
        return result;
    }

    private static int lerpColor(int c1, int c2, float t) {
        int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = Math.round(r1 + (r2 - r1) * t);
        int g = Math.round(g1 + (g2 - g1) * t);
        int b = Math.round(b1 + (b2 - b1) * t);
        return (r << 16) | (g << 8) | b;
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