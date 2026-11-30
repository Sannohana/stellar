package stellar.item;

import stellar.Stellar;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(
            Registries.CREATIVE_MODE_TAB,
            Stellar.ID
        );

    public static final RegistryObject<CreativeModeTab> STELLAR_TAB =
        TABS.register("stellar_tab",
            () -> CreativeModeTab.builder()
                .title(Component.translatable(
                    "item_group.stellar_spells.stellar_tab"
                ))
                .icon(() -> new ItemStack(
                    ModItems.STARLIGHT.get()
                ))
                .displayItems((parameters, output) -> {
                    for (RegistryObject<Item> item :
                            ModItems.ITEMS.getEntries()) {
                        output.accept(item.get());
                    }
                })
                .build()
        );

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }
}