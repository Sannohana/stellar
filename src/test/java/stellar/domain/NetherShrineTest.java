package stellar.domain;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import stellar.Stellar;

@GameTestHolder(Stellar.ID)
@PrefixGameTestTemplate(false)
public class NetherShrineTest {
    @GameTest(template="domain_test",batch="nether",timeoutTicks=1650)
    public static void underBedrock(GameTestHelper test) {
        ServerLevel nether=test.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos floor=new BlockPos(80,62,80);
        var chunk=new net.minecraft.world.level.ChunkPos(floor);
        boolean pinned=nether.setChunkForced(chunk.x,chunk.z,true);
        test.startSequence().thenWaitUntil(()->test.assertTrue(nether.isPositionEntityTicking(floor)
                && nether.areEntitiesLoaded(chunk.toLong()),"waiting for Nether chunk"))
                .thenExecute(()->exercise(test,nether,floor,chunk,pinned));
    }

    private static void exercise(GameTestHelper test,ServerLevel nether,BlockPos floor,
                                  net.minecraft.world.level.ChunkPos chunk,boolean pinned) {
        var originals=new java.util.HashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        for (var column : new BlockPos[]{floor,floor.east(3),floor.east(5)}) {
            for (int dy=-8;dy<=12;dy++) {
                var pos=column.above(dy);
                originals.put(pos,nether.getBlockState(pos));
                nether.setBlockAndUpdate(pos,(dy==-8 || dy==0 || dy==12 ? Blocks.NETHERRACK : Blocks.AIR).defaultBlockState());
            }
        }
        Cow caster=cow(nether,floor.above()), flyer=cow(nether,floor.east(3).above(6)),
                lower=cow(nether,floor.east(5).below(7));
        caster.setYRot(0);
        var spell=(ShrineDomainSpell)SpellRegistry.getSpell(ShrineDomainSpell.ID);
        test.assertTrue(spell.checkPreCastConditions(nether,1,caster,null),"cast under a solid ceiling");
        ShrineDomains.open(nether,caster,spell);
        test.runAfterDelay(128,()->{
            test.assertTrue(ShrineDomains.empowered(caster),"Nether shrine is active: "+caster.position()+" captured="+caster.getPersistentData().contains(AstralRealm.RETURN));
            test.assertTrue(flyer.getPersistentData().contains(AstralRealm.RETURN),"airborne target captured");
            test.assertTrue(!lower.getPersistentData().contains(AstralRealm.RETURN),"separate lower room excluded");
        });
        test.runAfterDelay(1340,()->{
            test.assertTrue(caster.blockPosition().equals(floor.above()),"returned to original cavern");
            caster.discard(); flyer.discard(); lower.discard();
            originals.forEach(nether::setBlockAndUpdate);
            if (pinned) nether.setChunkForced(chunk.x,chunk.z,false);
            test.succeed();
        });
    }

    private static Cow cow(ServerLevel level,BlockPos pos) {
        Cow cow=EntityType.COW.create(level);
        cow.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        cow.setNoGravity(true); cow.setNoAi(true); cow.setPersistenceRequired();
        cow.setInvulnerable(true);
        level.addFreshEntity(cow);
        return cow;
    }
}
