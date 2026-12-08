package stellar.domain;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import stellar.Stellar;
import stellar.curio.StellarCurioHooks;

@AutoSpellConfig
public final class ShrineDomainSpell extends AbstractSpell {
    public static final ResourceLocation ID = new ResourceLocation(Stellar.ID, "astral_shrine");
    private final DefaultConfig config = new DefaultConfig().setSchoolResource(Stellar.SCHOOL)
            .setMinRarity(SpellRarity.LEGENDARY).setMaxLevel(1).setCooldownSeconds(300).build();

    public ShrineDomainSpell() {
        baseManaCost = 2000;
        manaCostPerLevel = 0;
        castTime = 0;
    }

    @Override public ResourceLocation getSpellResource() { return ID; }
    @Override public CastType getCastType() { return CastType.INSTANT; }
    @Override public DefaultConfig getDefaultConfig() { return config; }

    @Override public boolean checkPreCastConditions(Level level, int rank, LivingEntity caster, MagicData data) {
        if (!caster.isAlive() || level.dimension().equals(AstralRealm.KEY)) return false;
        if (!(level instanceof ServerLevel server)) return true;
        int ground = DomainShape.ground(server,caster.blockPosition());
        return !caster.getPersistentData().contains(AstralRealm.RETURN)
                && caster.getBoundingBox().maxY > ground && caster.getY() <= ground + DomainShape.SHELL_HEIGHT;
    }

    @Override public void onCast(Level level, int rank, LivingEntity caster, CastSource source, MagicData data) {
        if (level instanceof ServerLevel server && checkPreCastConditions(level, rank, caster, data)) {
            ShrineDomains.open(server, caster, this);
            StellarCurioHooks.notifyStarlightCast(caster, this);
            super.onCast(level, rank, caster, source, data);
        }
    }
}
