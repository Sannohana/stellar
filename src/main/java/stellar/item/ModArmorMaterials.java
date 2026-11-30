package stellar.item;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import stellar.Stellar;

public enum ModArmorMaterials implements ArmorMaterial {

    RADIANCE;

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> 11 * 37;
            case CHESTPLATE -> 16 * 37;
            case LEGGINGS -> 15 * 37;
            case BOOTS -> 13 * 37;
        };
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return switch (type) {
            case HELMET -> 8;
            case CHESTPLATE -> 13;
            case LEGGINGS -> 10;
            case BOOTS -> 7;
        };
    }

    @Override
    public int getEnchantmentValue() {
        return 35;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_NETHERITE;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(ModItems.STARLIGHT.get());
    }

    @Override
    public String getName() {
        return Stellar.ID + ":radiance";
    }

    @Override
    public float getToughness() {
        return 7.5f;
    }

    @Override
    public float getKnockbackResistance() {
        return 0.2f;
    }
}