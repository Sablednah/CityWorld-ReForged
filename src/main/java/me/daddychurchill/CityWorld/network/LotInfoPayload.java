package me.daddychurchill.CityWorld.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Server -> client: what is planned in one chunk, already worded for display
 * ("Highrise · OfficeTowerLot · bakery · marble lobby").
 *
 * <p>A formatted string rather than the structured {@code LotInfo}: the client only ever shows it,
 * and the server already owns the vocabulary — a new lot kind or shop type then needs no client
 * change at all. An empty summary means "nothing planned here" (not a CityWorld level).
 */
public record LotInfoPayload(int chunkX, int chunkZ, String summary) implements net.fabricmc.fabric.api.networking.v1.FabricPacket {

    /** FABRIC (1.20.1): Fabric API's packet type, the later lines' payload Type; same channel id. */
    public static final net.fabricmc.fabric.api.networking.v1.PacketType<LotInfoPayload> TYPE =
            net.fabricmc.fabric.api.networking.v1.PacketType.create(
                    new net.minecraft.resources.ResourceLocation(me.daddychurchill.CityWorld.CityWorldMod.MODID, "lot_info"),
                    LotInfoPayload::decode);

    @Override
    public void write(FriendlyByteBuf buf) {
        encode(this, buf);
    }

    @Override
    public net.fabricmc.fabric.api.networking.v1.PacketType<?> getType() {
        return TYPE;
    }

    /** The longest summary carried, in characters. */
    public static final int MAX = 256;

    public static void encode(LotInfoPayload payload, FriendlyByteBuf buf) {
        buf.writeVarInt(payload.chunkX);
        buf.writeVarInt(payload.chunkZ);
        buf.writeUtf(payload.summary, MAX);
    }

    public static LotInfoPayload decode(FriendlyByteBuf buf) {
        return new LotInfoPayload(buf.readVarInt(), buf.readVarInt(), buf.readUtf(MAX));
    }
}
