package stellar;

import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.SchoolType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import stellar.domain.ShrineDomainSpell;
import stellar.domain.ShrinePlatform;
import stellar.domain.DomainMessage;
import stellar.item.ModItems;
import stellar.item.ModCreativeTabs;
import stellar.meteor.MeteorMessage;
import stellar.registry.ModAttributes;
import stellar.ritual.RitualRegistry;

@Mod(Stellar.ID)
public final class Stellar {
    public static final String ID = "stellar_spells";
    public static final ResourceLocation SCHOOL = id("starlight");
    static ResourceLocation id(String path) { return new ResourceLocation(ID, path); }

    public Stellar() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ShrinePlatform.BLOCKS.register(bus);
        RitualRegistry.register(bus);
        ModItems.register(bus);
        ModCreativeTabs.register(bus);
        ModAttributes.register(bus);
        var schools = DeferredRegister.create(SchoolRegistry.SCHOOL_REGISTRY_KEY, ID);
        schools.register("starlight", () -> new SchoolType(SCHOOL,
                ForgeRegistries.ITEMS.tags().createTagKey(id("starlight_focus")),
                Component.translatable("school.stellar_spells.starlight").withStyle(ChatFormatting.LIGHT_PURPLE),
                LazyOptional.of(() -> ModAttributes.STARLIGHT_SPELL_POWER.get()), LazyOptional.of(() -> ModAttributes.STARLIGHT_MAGIC_RESIST.get()), LazyOptional.of(() -> SoundEvents.AMETHYST_BLOCK_CHIME),
                ResourceKey.create(Registries.DAMAGE_TYPE, id("starlight"))));
        DeferredRegister<AbstractSpell> spells = DeferredRegister.create(SpellRegistry.SPELL_REGISTRY_KEY, ID);
        spells.register("star_wrath", StarWrath::new);
        spells.register(ShrineDomainSpell.ID.getPath(), ShrineDomainSpell::new);
        schools.register(bus);
        spells.register(bus);
        StellarEffect.register();
        DomainMessage.register();
        MeteorMessage.register();
    }
}
