package stellar.domain;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.gametest.*;
import stellar.Stellar;
import stellar.ward.WardRegistry;

@GameTestHolder(Stellar.ID)
@PrefixGameTestTemplate(false)
public class ShrineDomainTest {
    @GameTest(template="domain_test", timeoutTicks=1500)
    public static void shrineLifecycle(GameTestHelper test) {
        var level=test.getLevel();
        int pathSurface=surfaceY(test,0,2);
        int top=Math.max(surfaceY(test,0,0),Math.max(pathSurface,surfaceY(test,7,2)));
        int airY=Math.max(8,test.relativePos(new BlockPos(0,top+2,0)).getY());
        Cow caster=cow(test,0,airY,0), path=cow(test,0,airY,2), flank=cow(test,7,airY,2);
        Cow underground=cow(test,0,Math.min(airY-12,test.relativePos(new BlockPos(0,pathSurface-10,0)).getY()),2);
        caster.setYRot(0);
        caster.addEffect(new MobEffectInstance(WardRegistry.EFFECT.get(),5));
        flank.getAttribute(Attributes.ARMOR).setBaseValue(10);
        var spell=(ShrineDomainSpell)SpellRegistry.getSpell(ShrineDomainSpell.ID);
        check(test,spell.getManaCost(1)==2000 && spell.getSpellCooldown()==6000,"mana / cooldown");
        ShrineDomains.open(level,caster,spell);
        check(test,caster.getHealth()==200,"half current health, even while blessed");
        check(test,path.getHealth()==200 && flank.getHealth()==400,"opening strip including airborne targets");
        check(test,underground.getHealth()==400,"underground target unaffected");
        underground.discard();
        check(test,!ShrineDomains.empowered(caster),"buffs during opening");
        var center=caster.position();
        test.runAtTickTime(108,()->{
            check(test,ShrineDomains.empowered(caster),"active owner");
            check(test,caster.hasEffect(MobEffects.DAMAGE_BOOST) && !caster.hasEffect(MobEffects.GLOWING),"caster status");
            check(test,path.getHealth()==195 && flank.getHealth()==395,"fixed burn");
            check(test,flank.hasEffect(MobEffects.GLOWING) && flank.getArmorValue()==0,"enemy status");
            caster.hurt(level.damageSources().generic(),40);
            check(test,Math.abs(caster.getHealth()-196)<.01,"90% reduction");
            caster.hurt(level.damageSources().fellOutOfWorld(),10000);
            check(test,caster.getHealth()==200 && ShrineDomains.protectedAfterRevival(caster),"revive at half maximum");
            check(test,level.getBlockState(caster.blockPosition().below()).is(ShrinePlatform.BLOCK.get()),"roof support");
        });
        test.runAtTickTime(115,()->{
            caster.teleportTo(center.x+240,center.y,center.z);
            check(test,!ShrineDomains.empowered(caster) && !ShrineDomains.protectedAfterRevival(caster),"exit cancels immunity");
            caster.teleportTo(center.x,center.y,center.z);
            check(test,ShrineDomains.empowered(caster) && !ShrineDomains.protectedAfterRevival(caster),"re-entry");
        });
        test.runAtTickTime(180,()->{
            caster.hurt(level.damageSources().fellOutOfWorld(),10000);
            check(test,caster.getHealth()==200 && ShrineDomains.protectedAfterRevival(caster),"repeat revival");
        });
        test.runAtTickTime(1310,()->{
            check(test,!ShrineDomains.empowered(caster),"expired");
            check(test,flank.getArmorValue()==10 && !flank.hasEffect(MobEffects.GLOWING),
                    "cleanup armor="+flank.getArmorValue()+", glowing="+flank.hasEffect(MobEffects.GLOWING));
            test.succeed();
        });
    }
    private static int surfaceY(GameTestHelper test,int x,int z) {
        BlockPos abs=test.absolutePos(new BlockPos(x,0,z));
        return test.getLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,abs.getX(),abs.getZ());
    }
    private static Cow cow(GameTestHelper test,int x,int y,int z) {
        Cow cow=test.spawnWithNoFreeWill(EntityType.COW,new BlockPos(x,y,z));
        cow.setNoGravity(true);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        cow.setHealth(400);
        return cow;
    }
    private static void check(GameTestHelper test,boolean condition,String message) {
        if(!condition) test.fail(message);
    }
}
