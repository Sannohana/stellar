package stellar.item;

import io.redspace.ironsspellbooks.api.events.SpellDamageEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import stellar.Stellar;
import stellar.domain.ShrineDomainSpell;
import stellar.ward.WardRegistry;

@GameTestHolder(Stellar.ID)
@PrefixGameTestTemplate(false)
public class RadianceSetBonusTest {
    private static void equipFullSet(LivingEntity entity) {
        entity.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.RADIANCE_HELMET.get()));
        entity.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.RADIANCE_CHESTPLATE.get()));
        entity.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.RADIANCE_LEGGINGS.get()));
        entity.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.RADIANCE_BOOTS.get()));
    }

    @GameTest(template = "domain_test", batch = "radiance", timeoutTicks = 120)
    public static void fullSetMechanics(GameTestHelper test) {
        ServerLevel level = test.getLevel();
        long savedTime = level.getDayTime();

        BlockPos originAbs = test.absolutePos(BlockPos.ZERO);
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, originAbs.getX(), originAbs.getZ());
        int spawnY = Math.max(surface + 2, originAbs.getY() + 2);

        Cow wearer = EntityType.COW.create(level);
        wearer.moveTo(originAbs.getX() + 0.5, spawnY, originAbs.getZ() + 0.5, 0, 0);
        wearer.setNoGravity(true);
        wearer.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        wearer.setHealth(100.0f);
        level.addFreshEntity(wearer);

        Zombie undead = EntityType.ZOMBIE.create(level);
        undead.moveTo(originAbs.getX() + 4.5, spawnY, originAbs.getZ() + 0.5, 0, 0);
        undead.setNoGravity(true);
        undead.setNoAi(true);
        undead.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        undead.setHealth(200.0f);
        level.addFreshEntity(undead);

        equipFullSet(wearer);
        test.assertTrue(RadianceArmorItem.identifyArmorCount(wearer) == 4 && RadianceArmorItem.hasFullSet(wearer),
                "wearer should have full Radiance set equipped");

        // 1) Fall & fire immunity.
        wearer.hurt(level.damageSources().fall(), 25.0f);
        wearer.hurt(level.damageSources().inFire(), 25.0f);
        test.assertTrue(wearer.getHealth() == 100.0f, "full set must be immune to fall & fire damage, hp=" + wearer.getHealth());

        // 2) 30% all-damage reduction (magic bypasses armor, so 10 -> 7.0 damage).
        wearer.invulnerableTime = 0;
        wearer.hurt(level.damageSources().magic(), 10.0f);
        test.assertTrue(Math.abs(wearer.getHealth() - 93.0f) < 0.05f,
                "full set should reduce all damage by 30%, expected 93.0 got " + wearer.getHealth());

        // 3) +50% damage against undead (indirectMagic bypasses zombie's natural 2 armor -> 10 * 1.5 = 15).
        undead.invulnerableTime = 0;
        undead.hurt(level.damageSources().indirectMagic(wearer, wearer), 10.0f);
        test.assertTrue(Math.abs(undead.getHealth() - 185.0f) < 0.05f,
                "full set should deal +50% damage to undead, expected 185.0 got " + undead.getHealth());

        // 4) Low-HP / lethal hit automatically triggers 3s Blessing of the Stars and prevents death.
        wearer.invulnerableTime = 0;
        wearer.hurt(level.damageSources().magic(), 200.0f);
        test.assertTrue(wearer.isAlive() && WardRegistry.protects(wearer),
                "lethal hit should trigger Starlight Shield protection");

        // 5) Open-sky nighttime mana cost reduction (-10% via SpellOnCastEvent).
        level.setDayTime(18000L);
        Player mockPlayer = test.makeMockPlayer();
        mockPlayer.setPos(originAbs.getX() + 0.5, spawnY + 4.0, originAbs.getZ() + 0.5);
        equipFullSet(mockPlayer);
        var school = SchoolRegistry.getSchool(Stellar.SCHOOL);
        var castEvent = new SpellOnCastEvent(mockPlayer, ShrineDomainSpell.ID.toString(), 1, 100, school, CastSource.SPELLBOOK);
        MinecraftForge.EVENT_BUS.post(castEvent);
        test.assertTrue(castEvent.getManaCost() == 90,
                "open-sky night should reduce mana cost by 10%, expected 90 got " + castEvent.getManaCost());

        // 6) 3-stack Radiant Brand detonates on the 3rd spell hit (spaced past 10-tick ICD).
        var spell = SpellRegistry.getSpell(ShrineDomainSpell.ID);
        var spellSource = spell.getDamageSource(wearer);
        float hpBeforeMarks = undead.getHealth();
        MinecraftForge.EVENT_BUS.post(new SpellDamageEvent(undead, 5.0f, spellSource));
        test.assertTrue(undead.getHealth() == hpBeforeMarks, "1st stack should not detonate yet");

        test.runAfterDelay(12, () -> {
            MinecraftForge.EVENT_BUS.post(new SpellDamageEvent(undead, 5.0f, spellSource));
            test.assertTrue(undead.getHealth() == hpBeforeMarks, "2nd stack should not detonate yet");
        });

        test.runAfterDelay(24, () -> {
            MinecraftForge.EVENT_BUS.post(new SpellDamageEvent(undead, 5.0f, spellSource));
            test.assertTrue(undead.getHealth() < hpBeforeMarks - 5.0f,
                    "3rd stack should detonate stardust burst on target, hp=" + undead.getHealth());
            test.assertTrue(undead.getPersistentData().getInt("stellar_radiance_mark_stacks") == 0,
                    "stacks should reset after detonation");
            wearer.discard();
            undead.discard();
            level.setDayTime(savedTime);
            test.succeed();
        });
    }
}
