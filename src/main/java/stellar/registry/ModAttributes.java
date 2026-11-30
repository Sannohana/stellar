package stellar.registry;

import stellar.Stellar;

import io.redspace.ironsspellbooks.api.attribute.MagicRangedAttribute;

import net.minecraft.world.entity.ai.attributes.Attribute;

import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(
    modid = Stellar.ID,
    bus = Mod.EventBusSubscriber.Bus.MOD
)
public final class ModAttributes {

    public static final DeferredRegister<Attribute> ATTRIBUTES =
        DeferredRegister.create(
            ForgeRegistries.ATTRIBUTES,
            Stellar.ID
        );

    public static final RegistryObject<Attribute> STARLIGHT_SPELL_POWER =
        ATTRIBUTES.register("starlight_spell_power",
            () -> new MagicRangedAttribute(
                "attribute.stellar_spells.starlight_spell_power",
                1.0,
                -100.0,
                100.0
            ).setSyncable(true)
        );

    public static final RegistryObject<Attribute> STARLIGHT_MAGIC_RESIST =
        ATTRIBUTES.register("starlight_magic_resist",
            () -> new MagicRangedAttribute(
                "attribute.stellar_spells.starlight_magic_resist",
                1.0,
                -100.0,
                100.0
            ).setSyncable(true)
        );

    public static void register(IEventBus bus) {
        ATTRIBUTES.register(bus);
    }

    @SubscribeEvent
    public static void addEntityAttributes(
            EntityAttributeModificationEvent event) {

        for (var entityType : event.getTypes()) {
            event.add(entityType, STARLIGHT_SPELL_POWER.get());
            event.add(entityType, STARLIGHT_MAGIC_RESIST.get());
        }
    }
}