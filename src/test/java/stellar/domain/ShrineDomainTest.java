package stellar.domain;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.Container;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.gametest.*;
import stellar.Stellar;
import stellar.ward.WardRegistry;

@GameTestHolder(Stellar.ID)
@PrefixGameTestTemplate(false)
public class ShrineDomainTest {
    @GameTest(template="domain_test", timeoutTicks=2000)
    public static void shrineLifecycle(GameTestHelper test) {
        var level=test.getLevel();
        int pathSurface=surfaceY(test,0,2);
        int top=Math.max(surfaceY(test,0,0),pathSurface);
        int airY=Math.max(8,test.relativePos(new BlockPos(0,top+2,0)).getY());
        int flankY=Math.max(airY,test.relativePos(new BlockPos(0,surfaceY(test,7,2)+2,0)).getY());
        int underY=Math.max(airY,test.relativePos(new BlockPos(0,surfaceY(test,3,2)+2,0)).getY());
        int distantY=Math.max(airY,test.relativePos(new BlockPos(0,surfaceY(test,0,24)+2,0)).getY());
        Cow caster=cow(test,0,airY,0), path=cow(test,0,airY,2), flank=cow(test,7,flankY,2);
        var home=caster.position();
        // This is an air pocket with a roof well above the caster's release height.
        test.setBlock(new BlockPos(3,underY+18,2),net.minecraft.world.level.block.Blocks.STONE);
        Cow underground=cow(test,3,underY,2);
        Cow high=cow(test,0,airY+DomainShape.SHELL_HEIGHT+2,2);
        Cow distant=cow(test,0,distantY,24);
        caster.setYRot(0);
        caster.addEffect(new MobEffectInstance(WardRegistry.EFFECT.get(),5));
        flank.getAttribute(Attributes.ARMOR).setBaseValue(10);
        var spell=(ShrineDomainSpell)SpellRegistry.getSpell(ShrineDomainSpell.ID);
        check(test,spell.getManaCost(1)==2000 && spell.getSpellCooldown()==6000,"mana / cooldown");
        var arena=level;
        ShrineDomains.open(level,caster,spell);
        check(test,caster.getHealth()==200,"half current health, even while blessed");
        test.runAtTickTime(30,()->{
            check(test,level.getEntity(caster.getUUID())==caster && path.getHealth()==400,"shell opens before transfer");
            check(test,!ShrineDomains.empowered(caster),"buffs during opening");
        });
        test.startSequence().thenWaitUntil(() -> {
            check(test,caster.getPersistentData().contains(AstralRealm.RETURN),
                    "waiting for shell closure (caster="+caster.position()+" ground="+DomainShape.ground(level,caster.blockPosition())+" alive="+caster.isAlive()+")");
        }).thenExecute(() -> afterTransfer(test,arena,caster,path,flank,underground,high,distant,home,pathSurface));
    }

    private static void afterTransfer(GameTestHelper test,net.minecraft.server.level.ServerLevel arena,
                                      Cow caster,Cow path,Cow flank,Cow underground,Cow high,Cow distant,
                                      net.minecraft.world.phys.Vec3 home,int pathSurface) {
        var level=test.getLevel();
        var entry=flank.getPersistentData().getCompound(AstralRealm.RETURN);
        var flankHome=new net.minecraft.world.phys.Vec3(entry.getDouble("x"),entry.getDouble("y"),entry.getDouble("z"));
        var captured=caster.getPersistentData().getCompound(AstralRealm.RETURN);
        var ownerHome=new net.minecraft.world.phys.Vec3(captured.getDouble("x"),captured.getDouble("y"),captured.getDouble("z"));
        var deck=BlockPos.containing(home.x,level.getMaxBuildHeight()+DomainFloor.OFFSET,home.z+16);
        test.runAfterDelay(2,()->{
            check(test,level.getBlockState(deck).isAir(),"bridge has not reached the far span");
            check(test,caster.level()==level && level.getEntity(caster.getUUID())==caster && Math.hypot(caster.getX()-ownerHome.x,caster.getZ()-ownerHome.z)<1.0,"capture preserves world, horizontal position and entity");
            Cow first=arrived(test,arena,path),last=arrived(test,arena,distant);
            check(test,first.getHealth()==200 && last.getHealth()==400,"wave reaches nearby airborne target first");
            check(test,Math.abs(first.getY()-(level.getMaxBuildHeight()+512)-(home.y-pathSurface))<.01,"airborne altitude preserved");
        });
        test.runAfterDelay(50,()->{
            check(test,level.getBlockState(deck).is(net.minecraft.world.level.block.Blocks.DARK_OAK_SLAB),"solid deck follows sweep");
            var water=deck.offset(9,-1,0);
            check(test,!level.getBlockState(water).getCollisionShape(level,water).isEmpty()
                    && level.getFluidState(water.above()).isEmpty(),"walkable dry surface beside bridge");
            check(test,arrived(test,arena,distant).getHealth()==200,"distant target struck once");
            check(test,arrived(test,arena,flank).getHealth()==400,"off-path target captured without opening damage");
            check(test,level.getEntity(underground.getUUID())==underground && underground.getHealth()==400,"roof shelters cave");
            check(test,level.getEntity(high.getUUID())==high && high.getHealth()==400,"above shell stays home");
            // Regression test (Goety Apollyon crash): a mob dying inside the elevated domain must be returned
            // inside valid build height so boss death-loot chests / graves get a non-null BlockEntity Container.
            Cow victim=arrived(test,arena,distant);
            check(test,victim.getY()>=level.getMaxBuildHeight(),"victim is inside elevated domain before death");
            victim.hurt(arena.damageSources().fellOutOfWorld(),10000);
            BlockPos deathPos=victim.blockPosition();
            check(test,!level.isOutsideBuildHeight(deathPos),"dying entity returned inside build height: "+deathPos);
            var prevChestBlock=level.getBlockState(deathPos);
            level.setBlockAndUpdate(deathPos,Blocks.CHEST.defaultBlockState());
            check(test,level.getBlockEntity(deathPos) instanceof Container,"death loot chest container must be non-null at "+deathPos);
            level.setBlockAndUpdate(deathPos,prevChestBlock);
        });
        test.runAfterDelay(109,()->{
            Cow owner=arrived(test,arena,caster),side=arrived(test,arena,flank);
            var spectatorPos=high.position();
            high.teleportTo(home.x+DomainShape.RADIUS+4,DomainShape.ground(level,BlockPos.containing(home))+1,home.z);
            var step=new net.minecraft.world.phys.Vec3(-14,0,0);
            check(test,ShrineDomains.outsideMotion(high,step).x>step.x,"closed shell blocks outside walking");
            high.teleportTo(spectatorPos.x,spectatorPos.y,spectatorPos.z);
            check(test,ShrineDomains.empowered(owner),"active owner");
            check(test,owner.hasEffect(MobEffects.DAMAGE_BOOST) && !owner.hasEffect(MobEffects.GLOWING),"caster status");
            check(test,arrived(test,arena,path).getHealth()==195 && side.getHealth()==395,"fixed burn");
            check(test,side.hasEffect(MobEffects.GLOWING) && side.getArmorValue()==0,"enemy status");
            var down=side.getBoundingBox().move(0,-(side.getY()-level.getMaxBuildHeight()-512)-.1,0);
            check(test,level.getBlockCollisions(side,down).iterator().hasNext(),"flat combat floor collision");
            var virtualFloor=BlockPos.containing(side.getX(),level.getMaxBuildHeight()+DomainFloor.OFFSET-1,side.getZ());
            var navigation=new net.minecraft.world.level.PathNavigationRegion(level,virtualFloor.offset(-2,-2,-2),virtualFloor.offset(2,2,2));
            check(test,!navigation.getBlockState(virtualFloor).isAir(),"walking mobs can locate the floor");
            owner.hurt(arena.damageSources().generic(),40);
            check(test,Math.abs(owner.getHealth()-196)<.01,"90% reduction");
            owner.hurt(arena.damageSources().fellOutOfWorld(),10000);
            check(test,owner.getHealth()==200 && ShrineDomains.protectedAfterRevival(owner),"revive at half maximum");
            check(test,arena.getBlockState(owner.blockPosition().below()).is(ShrinePlatform.BLOCK.get()),"roof support");
        });
        test.runAfterDelay(218,()->{
            var owner=arrived(test,arena,caster);
            owner.hurt(arena.damageSources().fellOutOfWorld(),10000);
            check(test,owner.getHealth()==200 && ShrineDomains.protectedAfterRevival(owner),"repeat revival");
            owner.teleportTo(owner.getX()+DomainShape.RADIUS+4,owner.getY(),owner.getZ());
            check(test,!ShrineDomains.empowered(owner) && !ShrineDomains.protectedAfterRevival(owner),"exit cancels immunity");
        });
        test.runAfterDelay(230,()->{
            check(test,arrived(test,level,caster).position().distanceTo(ownerHome)<.1,"early exit returns to source");
        });
        // An outsider can build during the battle. Return to the saved X/Z and the
        // first unobstructed standing height if the old landing is now covered.
        var originalBlock=BlockPos.containing(flankHome);
        var before=level.getBlockState(originalBlock);
        var expected=new java.util.concurrent.atomic.AtomicReference<>(flankHome);
        test.runAfterDelay(1270,()->{
            check(test,flank.getPersistentData().contains(AstralRealm.RETURN),"fixture remains inside until expiration");
            level.setBlockAndUpdate(originalBlock,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            var standing=flank.getDimensions(flank.getPose()).makeBoundingBox(flankHome);
            int lift=0;
            while (level.getBlockCollisions(flank,standing.move(0,lift,0)).iterator().hasNext()) lift++;
            expected.set(flankHome.add(0,lift,0));
        });
        test.runAfterDelay(1300,()->{
            Cow side=arrived(test,level,flank);
            check(test,side.getArmorValue()==10 && !side.hasEffect(MobEffects.GLOWING),"post-return cleanup");
            check(test,!side.getPersistentData().contains(AstralRealm.RETURN),"return address cleared");
            level.setBlockAndUpdate(originalBlock,before);
            check(test,side.position().distanceTo(expected.get())<.1,
                    "safe return: "+side.position()+" expected "+expected.get());
            for (var animal : new Cow[]{caster,path,flank,high,underground,distant}) animal.discard();
            test.succeed();
        });
    }

    private static Cow arrived(GameTestHelper test,net.minecraft.server.level.ServerLevel level,Cow previous) {
        var entity=level.getEntity(previous.getUUID());
        check(test,entity instanceof Cow,"missing traveler "+previous.getUUID()+" in "+level.dimension().location());
        return (Cow)entity;
    }

    private static int surfaceY(GameTestHelper test,int x,int z) {
        BlockPos abs=test.absolutePos(new BlockPos(x,0,z));
        return test.getLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,abs.getX(),abs.getZ());
    }
    private static Cow cow(GameTestHelper test,int x,int y,int z) {
        Cow cow=test.spawnWithNoFreeWill(EntityType.COW,new BlockPos(x,y,z));
        cow.setNoGravity(true);
        // Keep the airborne fixtures in the capture strip during repeated damage pulses.
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        cow.setHealth(400);
        return cow;
    }
    private static void check(GameTestHelper test,boolean condition,String message) {
        if(!condition) test.fail(message);
    }
}
