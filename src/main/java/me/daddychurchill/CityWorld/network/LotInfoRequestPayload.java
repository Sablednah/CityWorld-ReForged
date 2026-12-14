package me.daddychurchill.CityWorld.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Client -> server: "what is planned in this chunk?", asked as the mouse moves over the map.
 *
 * <p>The client cannot answer it. CityWorld's plan lives on the server, and for a chunk nobody has
 * visited it does not exist anywhere else at all — which is the whole point of showing it.
 */
public record LotInfoRequestPayload(int chunkX, int chunkZ) implements net.fabricmc.fabric.api.networking.v1.FabricPacket {

    /** FABRIC (1.20.1): Fabric API's packet type, the later lines' payload Type; same channel id. */
    public static final net.fabricmc.fabric.api.networking.v1.PacketType<LotInfoRequestPayload> TYPE =
            net.fabricmc.fabric.api.networking.v1.PacketType.create(
                    new net.minecraft.resources.ResourceLocation(me.daddychurchill.CityWorld.CityWorldMod.MODID, "lot_info_request"),
                    LotInfoRequestPayload::decode);

    @Override
    public void write(FriendlyByteBuf buf) {
        encode(this, buf);
    }

    @Override
    public net.fabricmc.fabric.api.networking.v1.PacketType<?> getType() {
        return TYPE;
    }

    public static void encode(LotInfoRequestPayload payload, FriendlyByteBuf buf) {
        buf.writeVarInt(payload.chunkX);
        buf.writeVarInt(payload.chunkZ);
    }

    public static LotInfoRequestPayload decode(FriendlyByteBuf buf) {
        return new LotInfoRequestPayload(buf.readVarInt(), buf.readVarInt());
    }
}
