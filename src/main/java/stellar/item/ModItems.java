package stellar.item;

import stellar.Stellar;
import stellar.ritual.RitualRegistry;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.item.ArmorItem;

public final class ModItems {

    public static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(
            ForgeRegistries.ITEMS,
            Stellar.ID
        );

    public static final RegistryObject<Item> STARDUST =
        ITEMS.register("stardust",
            () -> new Item(
                new Item.Properties()
                    .stacksTo(64)
                    .rarity(Rarity.UNCOMMON)
            )
        );

    public static final RegistryObject<Item> STARLIGHT=
        ITEMS.register("starlight",     
            () -> new Item(
                new Item.Properties()
                    .stacksTo(64)
                    .rarity(Rarity.EPIC)
            )
        );

    public static final RegistryObject<Item> ASTROLABE_ALTAR =
        ITEMS.register("astrolabe_altar",
            () -> new BlockItem(
                RitualRegistry.ASTROLABE_ALTAR.get(),
                new Item.Properties()
                    .stacksTo(16)
                    .rarity(Rarity.RARE)
            )
        );
private static RegistryObject<Item> registerRadianceArmor(
        String name,
        ArmorItem.Type type) {

    return ITEMS.register(name,
        () -> new RadianceArmorItem(
            ModArmorMaterials.RADIANCE,
            type,
            new Item.Properties()
                .rarity(Rarity.EPIC)
                .fireResistant()
        )
    );
}
public static final RegistryObject<Item> RADIANCE_HELMET =
    registerRadianceArmor(
        "radiance_helmet", ArmorItem.Type.HELMET);

public static final RegistryObject<Item> RADIANCE_CHESTPLATE =
    registerRadianceArmor(
        "radiance_chestplate", ArmorItem.Type.CHESTPLATE);

public static final RegistryObject<Item> RADIANCE_LEGGINGS =
    registerRadianceArmor(
        "radiance_leggings", ArmorItem.Type.LEGGINGS);

public static final RegistryObject<Item> RADIANCE_BOOTS =
    registerRadianceArmor(
        "radiance_boots", ArmorItem.Type.BOOTS);

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}