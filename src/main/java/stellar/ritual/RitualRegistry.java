package stellar.ritual;

import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import stellar.Stellar;
import stellar.meteor.FallenStarBlock;

public final class RitualRegistry {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Stellar.ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, Stellar.ID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(ForgeRegistries.RECIPE_TYPES, Stellar.ID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, Stellar.ID);

    public static final RegistryObject<Block> ASTROLABE_ALTAR =
            BLOCKS.register("astrolabe_altar", AstrolabeAltarBlock::new);
    public static final RegistryObject<Block> FALLEN_STAR =
            BLOCKS.register("fallen_star", FallenStarBlock::new);

    public static final RegistryObject<BlockEntityType<AstrolabeAltarBlockEntity>> ASTROLABE_ALTAR_BE =
            BLOCK_ENTITIES.register("astrolabe_altar",
                    () -> BlockEntityType.Builder.of(AstrolabeAltarBlockEntity::new, ASTROLABE_ALTAR.get()).build(null));

    public static final RegistryObject<RecipeType<StargazingRecipe>> STARGAZING_TYPE =
            RECIPE_TYPES.register("stargazing", () -> new RecipeType<>() {
                @Override public String toString() { return Stellar.ID + ":stargazing"; }
            });

    public static final RegistryObject<RecipeSerializer<StargazingRecipe>> STARGAZING_SERIALIZER =
            RECIPE_SERIALIZERS.register("stargazing", StargazingRecipe.Serializer::new);

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
        RECIPE_TYPES.register(bus);
        RECIPE_SERIALIZERS.register(bus);
    }

    private RitualRegistry() {}
}
