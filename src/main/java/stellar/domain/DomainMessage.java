package stellar.domain;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import stellar.Stellar;
import stellar.domain.client.DomainRenderer;

public record DomainMessage(ResourceLocation dimension, UUID owner, DomainShape shape, long start,
                            long active, int roofY, int[] road, boolean removed) {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Stellar.ID, "shrine"), () -> "1", "1"::equals, "1"::equals);

    public static void register() {
        CHANNEL.registerMessage(0, DomainMessage.class, DomainMessage::write, DomainMessage::read, (msg, ctx) -> {
            var net = ctx.get();
            net.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> DomainRenderer.receive(msg)));
            net.setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    void broadcast(ServerLevel level) { CHANNEL.send(PacketDistributor.DIMENSION.with(level::dimension), this); }
    void send(ServerPlayer player) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), this); }

    private void write(FriendlyByteBuf b) {
        b.writeResourceLocation(dimension);
        b.writeUUID(owner);
        b.writeDouble(shape.origin().x);
        b.writeDouble(shape.origin().y);
        b.writeDouble(shape.origin().z);
        b.writeFloat(shape.yaw());
        b.writeLong(start);
        b.writeLong(active);
        b.writeInt(roofY);
        for (int y : road) b.writeInt(y);
        b.writeBoolean(removed);
    }
    private static DomainMessage read(FriendlyByteBuf b) {
        var dim = b.readResourceLocation();
        var id = b.readUUID();
        var shape = new DomainShape(new Vec3(b.readDouble(), b.readDouble(), b.readDouble()), b.readFloat());
        long start = b.readLong(), active = b.readLong();
        int roof = b.readInt();
        int[] road = new int[DomainShape.ROAD_POINTS];
        for (int i = 0; i < road.length; i++) road[i] = b.readInt();
        return new DomainMessage(dim, id, shape, start, active, roof, road, b.readBoolean());
    }
}
