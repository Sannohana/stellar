package stellar;

import java.util.Optional;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import stellar.client.StellarSky;

public record StellarEffect(int caster, int target, double x, double y, double z,
                           float height, float progress, int duration, boolean impact) {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            Stellar.id("sky"), () -> "1", "1"::equals, "1"::equals);

    static void register() {
        CHANNEL.registerMessage(0, StellarEffect.class, StellarEffect::write, StellarEffect::read,
                (effect, ctx) -> {
                    var network = ctx.get();
                    network.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> StellarSky.accept(effect)));
                    network.setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
    static void charge(ServerLevel level, LivingEntity caster, LivingEntity target, MagicData data) {
        int duration = Math.max(1, data.getCastDuration());
        send(level, caster, target, 1f - (float)data.getCastDurationRemaining()/duration, duration, false);
    }
    static void strike(ServerLevel level, LivingEntity caster, LivingEntity target) {
        send(level, caster, target, 1, 1, true);
    }
    private static void send(ServerLevel level, LivingEntity caster, LivingEntity target, float progress,
                             int duration, boolean impact) {
        var msg = new StellarEffect(caster.getId(), target.getId(), target.getX(),
                target.getY(), target.getZ(), target.getBbHeight(), progress, duration, impact);
        CHANNEL.send(PacketDistributor.NEAR.with(PacketDistributor.TargetPoint.p(
                msg.x, msg.y, msg.z, 192, level.dimension())), msg);
    }
    private void write(FriendlyByteBuf b) {
        b.writeInt(caster); b.writeInt(target);
        b.writeDouble(x); b.writeDouble(y); b.writeDouble(z);
        b.writeFloat(height); b.writeFloat(progress); b.writeInt(duration); b.writeBoolean(impact);
    }
    private static StellarEffect read(FriendlyByteBuf b) {
        return new StellarEffect(b.readInt(), b.readInt(), b.readDouble(), b.readDouble(), b.readDouble(),
                b.readFloat(), b.readFloat(), b.readInt(), b.readBoolean());
    }
}
