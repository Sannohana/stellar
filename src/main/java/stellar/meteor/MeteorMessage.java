package stellar.meteor;

import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import stellar.Stellar;

public record MeteorMessage(ResourceLocation dimension,
                            double startX, double startY, double startZ,
                            double endX, double endY, double endZ,
                            int durationTicks) {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Stellar.ID, "meteor"), () -> "1", "1"::equals, "1"::equals);

    public static void register() {
        CHANNEL.registerMessage(0, MeteorMessage.class, MeteorMessage::write, MeteorMessage::read, (msg, ctx) -> {
            var net = ctx.get();
            net.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> MeteorRenderer.accept(msg)));
            net.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public void sendNear(ServerLevel level) {
        CHANNEL.send(PacketDistributor.NEAR.with(() ->
                new PacketDistributor.TargetPoint(endX, endY, endZ, 192.0, level.dimension())), this);
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeDouble(startX); buf.writeDouble(startY); buf.writeDouble(startZ);
        buf.writeDouble(endX); buf.writeDouble(endY); buf.writeDouble(endZ);
        buf.writeVarInt(durationTicks);
    }

    private static MeteorMessage read(FriendlyByteBuf buf) {
        return new MeteorMessage(
                buf.readResourceLocation(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readDouble(), buf.readDouble(), buf.readDouble(),
                buf.readVarInt());
    }
}
