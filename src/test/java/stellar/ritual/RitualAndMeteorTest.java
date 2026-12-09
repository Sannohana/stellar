package stellar.ritual;

import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import stellar.Stellar;
import stellar.item.ModItems;
import stellar.meteor.MeteorEvents;

@GameTestHolder(Stellar.ID)
@PrefixGameTestTemplate(false)
public class RitualAndMeteorTest {
    @GameTest(template = "domain_test", batch = "ritual", timeoutTicks = 400)
    public static void altarAndMeteorLifecycle(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        long savedTime = level.getDayTime();
        // Verify old crafting table recipe for starlight was replaced by stargazing ritual recipe.
        var starlightId = new ResourceLocation(Stellar.ID, "starlight");
        var recipe = level.getRecipeManager().byKey(starlightId).orElse(null);
        test.assertTrue(recipe instanceof StargazingRecipe, "starlight recipe should be stargazing ritual");
        test.assertTrue(recipe.getType() == RitualRegistry.STARGAZING_TYPE.get()
                && recipe.getType() != RecipeType.CRAFTING, "starlight must not be a crafting table recipe");

        // Verify Cherry Grove Shrine structure, NBT template, and chest loot table all load cleanly.
        var shrineId = new ResourceLocation(Stellar.ID, "cherry_shrine");
        var structReg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        test.assertTrue(structReg.containsKey(ResourceKey.create(Registries.STRUCTURE, shrineId)),
                "cherry_shrine structure should be registered");
        test.assertTrue(level.getStructureManager().get(shrineId).isPresent(),
                "cherry_shrine.nbt placeholder template should load cleanly");
        var shrineLoot = level.getServer().getLootData().getLootTable(new ResourceLocation(Stellar.ID, "chests/cherry_shrine"));
        test.assertTrue(shrineLoot != LootTable.EMPTY, "cherry_shrine chest loot table should load cleanly");

        // Verify high altitude speeds up ritual duration without locking out low altitudes.
        int baseDur = AstrolabeAltarBlockEntity.durationFor(64, 240);
        int highDur = AstrolabeAltarBlockEntity.durationFor(120, 240);
        int summitDur = AstrolabeAltarBlockEntity.durationFor(160, 240);
        test.assertTrue(baseDur == 240 && highDur < baseDur && summitDur < highDur,
                "altitude speedup expected: " + baseDur + " > " + highDur + " > " + summitDur);

        // Place an Astrolabe Altar at high altitude (Y = 160) in open air above terrain.
        BlockPos originAbs = test.absolutePos(BlockPos.ZERO);
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, originAbs.getX(), originAbs.getZ());
        BlockPos altarPos = new BlockPos(originAbs.getX(), Math.max(160, surface + 4), originAbs.getZ());
        BlockPos roofPos = altarPos.above(4);
        BlockPos meteorBase = new BlockPos(originAbs.getX() + 4, Math.max(160, surface + 3), originAbs.getZ());
        BlockPos meteorPos = meteorBase.above();

        var origAltar = level.getBlockState(altarPos);
        var origRoof = level.getBlockState(roofPos);
        var origMBase = level.getBlockState(meteorBase);
        var origMPos = level.getBlockState(meteorPos);

        level.setBlockAndUpdate(altarPos, RitualRegistry.ASTROLABE_ALTAR.get().defaultBlockState());
        level.setBlockAndUpdate(meteorBase, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(meteorPos, Blocks.AIR.defaultBlockState());

        var altar = (AstrolabeAltarBlockEntity) level.getBlockEntity(altarPos);
        test.assertTrue(altar != null, "altar block entity missing");

        // Insert 1 Nether Star + 4 Arcane Essence + 4 Amethyst Shards in mixed order.
        altar.insertOne(new ItemStack(Items.AMETHYST_SHARD));
        altar.insertOne(new ItemStack(ItemRegistry.ARCANE_ESSENCE.get()));
        altar.insertOne(new ItemStack(Items.NETHER_STAR));
        for (int i = 0; i < 3; i++) {
            altar.insertOne(new ItemStack(Items.AMETHYST_SHARD));
            altar.insertOne(new ItemStack(ItemRegistry.ARCANE_ESSENCE.get()));
        }
        test.assertTrue(altar.hasMatchingRecipe(), "altar should recognize 1 nether star + 4 arcane essence + 4 amethyst");

        // 1) Daytime blocks the ritual with need_night (both clear and rainy daytime show need_night first).
        level.setDayTime(6000);
        level.setWeatherParameters(6000, 0, false, false);
        test.assertTrue(!altar.canRitualRun() && !altar.tryStartRitual(), "daytime must block stargazing ritual");
        test.assertTrue(altar.blockingReason() != null && altar.blockingReason().toString().contains("altar.need_night"),
                "sunny daytime should show need_night");

        level.setWeatherParameters(0, 6000, true, false);
        test.assertTrue(altar.blockingReason() != null && altar.blockingReason().toString().contains("altar.need_night"),
                "rainy daytime should prioritize need_night");

        // 1b) Rainy night blocks with need_clear.
        level.setDayTime(18000);
        test.assertTrue(altar.blockingReason() != null && altar.blockingReason().toString().contains("altar.need_clear"),
                "rainy night should show need_clear");
        level.setWeatherParameters(6000, 0, false, false);

        // 2) Roof at night blocks the ritual with need_sky.
        level.setBlockAndUpdate(roofPos, Blocks.STONE.defaultBlockState());
        test.assertTrue(!altar.canRitualRun() && !altar.tryStartRitual(), "obstructed sky must block stargazing ritual");
        test.assertTrue(altar.blockingReason() != null && altar.blockingReason().toString().contains("altar.need_sky"),
                "obstructed sky should show need_sky");

        // 3) Clear open night at summit altitude starts and finishes in summitDur (~82 ticks).
        level.setBlockAndUpdate(roofPos, Blocks.AIR.defaultBlockState());
        test.assertTrue(altar.canRitualRun() && altar.tryStartRitual(), "clear open night should start ritual");
        test.assertTrue(altar.totalTicks() == summitDur, "summit altar should run at summit duration");

        // 4) Trigger a Falling Star targeting meteorPos (lands in 12 ticks).
        test.assertTrue(MeteorEvents.triggerAt(level, meteorPos, 12), "falling star trigger should succeed");

        test.runAfterDelay(20, () -> {
            test.assertTrue(level.getBlockState(meteorPos).is(RitualRegistry.FALLEN_STAR.get()),
                    "falling star should place FallenStarBlock on landing");
        });

        test.runAfterDelay(summitDur + 6, () -> {
            test.assertTrue(!altar.isActive() && altar.itemCount() == 0, "altar should finish and consume offerings");
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(altarPos).inflate(3.0));
            int starlightCount = 0;
            for (var drop : drops) {
                if (drop.getItem().is(ModItems.STARLIGHT.get())) starlightCount += drop.getItem().getCount();
                drop.discard();
            }
            test.assertTrue(starlightCount == 4, "ritual should produce 4 starlight, got " + starlightCount);

            // Cleanup world changes.
            level.setBlockAndUpdate(altarPos, origAltar);
            level.setBlockAndUpdate(roofPos, origRoof);
            level.setBlockAndUpdate(meteorPos, origMPos);
            level.setBlockAndUpdate(meteorBase, origMBase);
            level.setDayTime(savedTime);
            test.succeed();
        });
    }
}
