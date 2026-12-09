package me.daddychurchill.CityWorld.network;

import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.function.Supplier;

import me.daddychurchill.CityWorld.CityWorldMod;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.api.MapMarkers;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * CityWorld's networking: the two questions a map mod's client-side UI needs the server to answer.
 *
 * <p>Both exist because the plan is server-side knowledge. A client can draw a map of where it has
 * been; only the server can say what CityWorld intends to build in a chunk nobody has walked into.
 *
 * <p>The channel is {@code optional()}: a vanilla client, or one without CityWorld, connects
 * perfectly well and simply never asks.
 */
public final class CityWorldNetwork {

    private CityWorldNetwork() {}

    /**
     * Answers hover questions off the server thread, on the shared planning pool. Planning an unvisited
     * platmap is tens to hundreds of milliseconds (measured), and a player sweeping the mouse across the
     * map would otherwise drag the tick along with it. Planned platmaps are cached and shared, so a second
     * question about the same area is nearly free.
     *
     * <p>Two limits, because any client with the mod can send these and each one may plan a platmap on
     * the pool (the ZARP audit, 2026-11-02): a request further than {@link #HOVER_REACH_CHUNKS} from the
     * player is dropped, and one request per player is in flight at a time — a sweep's later hovers are
     * dropped rather than queued, and the client asks again when the mouse rests.
     */
    private static final ExecutorService LOOKUP = me.daddychurchill.CityWorld.Support.Planners.POOL;
    private static final int HOVER_REACH_CHUNKS = 96;
    private static final java.util.Set<java.util.UUID> HOVER_IN_FLIGHT = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static final String VERSION = "1";

    /**
     * The channel. {@code acceptMissingOr} on BOTH sides is how Forge 1.20.1 spells what NeoForge's
     * {@code registrar.optional()} meant: a client without CityWorld — or a server without it —
     * still connects, and simply never speaks on this channel.
     */
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(CityWorldMod.MODID, "main"), () -> VERSION,
            NetworkRegistry.acceptMissingOr(VERSION), NetworkRegistry.acceptMissingOr(VERSION));

    /** Called straight from {@link CityWorldMod}: 1.20.1 has no payload-registration event. */
    public static void register() {
        int id = 0;
        CHANNEL.registerMessage(id++, CityPlanTogglePayload.class, CityPlanTogglePayload::encode,
                CityPlanTogglePayload::decode, CityWorldNetwork::handleToggle);
        CHANNEL.registerMessage(id++, LotInfoRequestPayload.class, LotInfoRequestPayload::encode,
                LotInfoRequestPayload::decode, CityWorldNetwork::handleLotInfoRequest);
        CHANNEL.registerMessage(id++, LotInfoPayload.class, LotInfoPayload::encode,
                LotInfoPayload::decode, CityWorldNetwork::handleLotInfo);
    }

    private static void handleToggle(CityPlanTogglePayload payload, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                MapMarkers.setCityPlanBudget(player.getUUID(), payload.keep());
                MapMarkers.setCityPlan(player.getUUID(), payload.on());
            }
        });
        context.setPacketHandled(true);
    }

    /**
     * Looks the chunk's plan up and sends it back. The lookup itself runs off the server thread; only
     * grabbing the player's level happens on it.
     */
    private static void handleLotInfoRequest(LotInfoRequestPayload payload, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null)
                return;
            if (Math.abs(payload.chunkX() - (player.blockPosition().getX() >> 4)) > HOVER_REACH_CHUNKS
                    || Math.abs(payload.chunkZ() - (player.blockPosition().getZ() >> 4)) > HOVER_REACH_CHUNKS)
                return; // too far to be a map hover: dropped, no answer
            if (!HOVER_IN_FLIGHT.add(player.getUUID()))
                return; // one at a time per player; the client asks again when the mouse rests
            ServerLevel level = player.serverLevel();
            LOOKUP.execute(() -> {
                String summary;
                try {
                    summary = describe(level, payload.chunkX(), payload.chunkZ());
                } catch (Throwable t) {
                    CityWorldMod.LOGGER.debug("Lot info lookup failed at {}, {}", payload.chunkX(),
                            payload.chunkZ(), t);
                    summary = "";
                } finally {
                    HOVER_IN_FLIGHT.remove(player.getUUID());
                }
                final String answer = summary;
                level.getServer().execute(() -> CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new LotInfoPayload(payload.chunkX(), payload.chunkZ(), answer)));
            });
        });
        context.setPacketHandled(true);
    }

    /**
     * Words one chunk's plan for a map tooltip. Reads through the public {@link CityWorldAPI}, the
     * same door other mods use, so this and {@code /cityinfo} can never drift apart.
     */
    public static String describe(ServerLevel level, int chunkX, int chunkZ) {
        Optional<LotInfo> maybe = CityWorldAPI.lotAt(level, new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8));
        if (maybe.isEmpty())
            return "";
        LotInfo info = maybe.get();
        String district = title(info.contextFamily().name());
        StringBuilder text = new StringBuilder();
        // where it is (7.5): the district and its city where they differ ("Brent, London"), else the place; the
        // wild between cities is nobody's, as on the map overlay
        if (!"NATURE".equals(info.contextFamily().name())) {
            BlockPos at = new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8);
            String place = CityWorldAPI.placeName(level, at).orElse(null);
            String city = CityWorldAPI.cityName(level, at).orElse(null);
            if (place != null && !place.isBlank()) {
                text.append(place);
                if (city != null && !city.isBlank() && !city.equalsIgnoreCase(place))
                    text.append(", ").append(city);
                text.append(" · ");
            }
        }
        text.append(district);
        // "Farm · farm · Potato field" says farm twice; a lot named after its own district adds
        // nothing, so it steps aside for what the lot actually holds.
        String kind = readable(info.lotClass());
        if (!kind.equalsIgnoreCase(district))
            text.append(" · ").append(kind);
        if (info.schematicName() != null)
            text.append(" · ").append(info.schematicName());
        if (info.shop() != null)
            text.append(" · ").append(me.daddychurchill.CityWorld.api.CityWorldAPI.shopLine(info));
        if (info.interior() != null)
            text.append(" · ").append(info.interior());
        // the payload carries at most 256 characters, and writing more throws
        return text.length() <= LotInfoPayload.MAX ? text.toString() : text.substring(0, LotInfoPayload.MAX - 1) + "…";
    }

    /** {@code HIGHRISE} -> {@code Highrise}. */
    private static String title(String name) {
        return name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT);
    }

    /**
     * {@code OfficeTowerLot} -> {@code office tower}: the class name is the lot's real identity, and
     * using it means a lot kind added later needs nothing here.
     *
     * <p>Three of them are named for what they are in the code rather than what a player sees, so
     * they are translated: {@code ClipboardLot} is a placed schematic, {@code NatureLot} is
     * unbuilt ground, and {@code ConcreteLot} is a paved lot.
     */
    private static String readable(String lotClass) {
        String name = lotClass.endsWith("Lot") ? lotClass.substring(0, lotClass.length() - 3) : lotClass;
        String spaced = name.replaceAll("(?<=[a-z0-9])(?=[A-Z])", " ").toLowerCase(Locale.ROOT);
        return switch (spaced) {
            case "clipboard" -> "schematic";
            case "nature" -> "open ground";
            case "concrete" -> "paved lot";
            default -> spaced;
        };
    }

    /**
     * Client-side handler. {@code CityPlanClient} imports client classes, so it is named only inside
     * the enqueued lambda — a dedicated server registering this payload never loads it.
     */
    private static void handleLotInfo(LotInfoPayload payload, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context context = ctx.get();
        context.enqueueWork(() -> me.daddychurchill.CityWorld.client.CityPlanClient.accept(payload));
        context.setPacketHandled(true);
    }
}
