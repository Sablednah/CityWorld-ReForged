package me.daddychurchill.CityWorld;

import java.util.Locale;
import java.util.Set;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.commands.SharedSuggestionProvider;

import me.daddychurchill.CityWorld.Clipboard.Clipboard;
import me.daddychurchill.CityWorld.Clipboard.ClipboardLot;
import me.daddychurchill.CityWorld.Clipboard.SchematicLibrary;
import me.daddychurchill.CityWorld.Plats.PlatLot;
import me.daddychurchill.CityWorld.Plats.RoadLot;
import me.daddychurchill.CityWorld.Support.AbstractCachedYs;
import me.daddychurchill.CityWorld.Support.PlatMap;
import me.daddychurchill.CityWorld.api.CityWorldAPI;
import me.daddychurchill.CityWorld.api.LotInfo;
import me.daddychurchill.CityWorld.api.MapMarkers;
import me.daddychurchill.CityWorld.worldgen.CityWorldBiomes;
import me.daddychurchill.CityWorld.worldgen.CityWorldChunkGenerator;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The CityWorld command tree — the modern Brigadier port of upstream's {@code CommandCityWorld} /
 * {@code CommandCityInfo} / {@code CommandCityChunk}.
 *
 * <ul>
 *   <li>{@code /cityinfo} — anyone. Reports the plan under the player: context, lot, and how the
 *       planner graded the terrain. Read-only. (Originally contributed to upstream by Sablednah,
 *       PR #4; that attribution is preserved here.)</li>
 *   <li>{@code /cityworld} / {@code /cityworld leave} — op. Teleports into the {@code cityworld:city}
 *       dimension (and back to the overworld), landing on the surface at the player's X/Z. That dimension
 *       is the overworld's <em>pristine twin</em> ({@code twin_of} + {@code decayed: false}): the same city
 *       before the fall — no decay, no overgrowth.</li>
 * </ul>
 *
 * <p>{@code /citychunk} is intentionally not ported: its {@code regen} relied on Bukkit's runtime
 * {@code World.regenerateChunk}, which modern Minecraft has no safe equivalent for (chunks can only
 * be reset by deleting region files while the world is unloaded).
 */
public final class CityWorldCommands {

    /** The dimension registered in {@code data/cityworld/dimension/city.json}. */
    private static final ResourceKey<Level> CITY = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(CityWorldMod.MODID, "city"));

    private CityWorldCommands() {}

    /**
     * Tab-completion for a schematic-name argument — the same distinct building names
     * {@code /cityschem list} prints ({@link SchematicLibrary#names()}, bundled + drop-in). Prefix
     * matching is case-insensitive and copes with names containing spaces, since the argument is a
     * greedy string.
     */
    private static final SuggestionProvider<CommandSourceStack> SUGGEST_SCHEMATICS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(SchematicLibrary.names(), builder);

    /** The well-known landmark lot kinds offered as tab-completions for {@code /cityfind lot}. The match
     *  itself is a free substring against every lot's class name (so any lot type is findable — e.g.
     *  "office", "warehouse"), but these are the fun, rare ones worth pointing people at. */
    private static final java.util.List<String> LOT_KINDS = java.util.List.of(
            "zoo", "biodome", "saucer", "airship", "balloon", "blimp", "fishpond", "cornershop", "castle",
            "oilplatform", "radiotower", "watertower", "monument", "library", "museum", "campground",
            "mineentrance", "bunker", "farm", "park", "mall", "subwaystation", "hospital");

    /** {@link #LOT_KINDS} and every building kind from data: the fire and police stations, and a pack's own. */
    private static java.util.List<String> lotKinds() {
        java.util.List<String> kinds = new java.util.ArrayList<>(LOT_KINDS);
        for (var kind : me.daddychurchill.CityWorld.worldgen.BuildingCatalog.all())
            if (!kinds.contains(kind.path()))
                kinds.add(kind.path());
        return kinds;
    }

    private static final SuggestionProvider<CommandSourceStack> SUGGEST_LOTKINDS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(lotKinds(), builder);

    /** The streets of the platmap the player is standing in: almost always planned already, so offering
     *  them costs next to nothing per keystroke. Streets further out are still found by typing the name. */
    private static final SuggestionProvider<CommandSourceStack> SUGGEST_STREETS = (ctx, builder) -> {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null || !(player.serverLevel().getChunkSource().getGenerator() instanceof CityWorldChunkGenerator city))
            return builder.buildFuture();
        CityWorldGenerator context = city.getContext(player.serverLevel());
        // a suggestion runs per keystroke on the server thread: answer from the plan if it exists, never make one
        PlatMap pm = context.peekPlatMap(player.blockPosition().getX() >> 4, player.blockPosition().getZ() >> 4);
        if (pm == null)
            return builder.buildFuture();
        java.util.Set<String> names = new java.util.TreeSet<>();
        for (int x = 0; x < PlatMap.Width; x++)
            for (int z = 0; z < PlatMap.Width; z++)
                if (pm.getLot(x, z) instanceof RoadLot road) {
                    boolean[] runs = road.getStreetDirections(pm, x, z);
                    if (runs[0])
                        names.add(road.getStreetName(context, true));
                    if (runs[1])
                        names.add(road.getStreetName(context, false));
                }
        return SharedSuggestionProvider.suggest(names, builder);
    };

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cityinfo")
                .requires(CityWorldPermissions.check(CityWorldPermissions.INFO))
                .executes(CityWorldCommands::cityInfo));

        dispatcher.register(Commands.literal("cityworld")
                .requires(CityWorldPermissions.check(CityWorldPermissions.TELEPORT))
                .executes(ctx -> teleport(ctx, CITY, "Entering the city..."))
                .then(Commands.literal("leave")
                        .executes(ctx -> teleport(ctx, Level.OVERWORLD, "Leaving CityWorld... come back soon!"))));

        dispatcher.register(Commands.literal("cityschem")
                .requires(CityWorldPermissions.check(CityWorldPermissions.SCHEMATIC))
                .then(Commands.literal("list")
                        .executes(CityWorldCommands::listSchematics))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .suggests(SUGGEST_SCHEMATICS)
                        .executes(CityWorldCommands::pasteSchematic)));

        // /citymap [on|off] — the city plan overlay (districts and streets) on an installed map mod's
        // map. On by default; this is how a player turns it off, and how anyone checks whether a map
        // mod picked CityWorld up at all.
        dispatcher.register(Commands.literal("citymap")
                .requires(CityWorldPermissions.check(CityWorldPermissions.INFO))
                .executes(ctx -> cityMap(ctx, null))
                .then(Commands.literal("on").executes(ctx -> cityMap(ctx, Boolean.TRUE)))
                .then(Commands.literal("off").executes(ctx -> cityMap(ctx, Boolean.FALSE)))
                // How many plan overlays this player's client will hold before the furthest are
                // dropped. Here as well as in the map mod's own options, because a player without
                // CityWorld installed client-side has no options screen to set it in.
                .then(Commands.literal("keep")
                        .then(Commands.argument("overlays", com.mojang.brigadier.arguments.IntegerArgumentType
                                .integer(MapMarkers.MIN_PLAN_BUDGET, MapMarkers.MAX_PLAN_BUDGET))
                                .executes(CityWorldCommands::cityMapKeep))));

        // /cityfind <name>  (report nearest) or  /cityfind tp <name>  (and teleport there). tp is a
        // literal before the name because the name is greedy (schematic names have spaces).
        //   /cityfind lot <kind> [tp order: lot tp <kind>]  finds a lot by TYPE (zoo, biodome, saucer,
        //   balloon, castle, …) rather than a schematic name — the rare landmarks are hard to stumble on.
        //   /cityfind lots  lists the well-known kinds. (Literals win over the greedy name arg in Brigadier,
        //   so "lot"/"lots" never get swallowed as a schematic name — same trick the "tp" literal uses.)
        dispatcher.register(Commands.literal("cityfind")
                .requires(CityWorldPermissions.check(CityWorldPermissions.FIND))
                .then(Commands.literal("tp")
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .suggests(SUGGEST_SCHEMATICS)
                                .executes(ctx -> findSchematic(ctx, true))))
                // /cityfind city [tp] — a vanilla-terrain world's cities are a long walk apart
                .then(Commands.literal("city")
                        .then(Commands.literal("tp").executes(ctx -> findCity(ctx, true)))
                        .executes(ctx -> findCity(ctx, false)))
                .then(Commands.literal("river")
                        .then(Commands.literal("tp").executes(ctx -> findRiver(ctx, true)))
                        .executes(ctx -> findRiver(ctx, false)))
                .then(Commands.literal("lots")
                        .executes(CityWorldCommands::listLotKinds))
                .then(Commands.literal("lot")
                        .then(Commands.literal("tp")
                                .then(Commands.argument("kind", StringArgumentType.word())
                                        .suggests(SUGGEST_LOTKINDS)
                                        .executes(ctx -> findLot(ctx, true))))
                        .then(Commands.argument("kind", StringArgumentType.word())
                                .suggests(SUGGEST_LOTKINDS)
                                .executes(ctx -> findLot(ctx, false))))
                // street names have spaces in, so the name takes the rest of the line
                .then(Commands.literal("street")
                        .then(Commands.literal("tp")
                                .then(Commands.argument("street", StringArgumentType.greedyString())
                                        .suggests(SUGGEST_STREETS)
                                        .executes(ctx -> findStreet(ctx, true))))
                        .then(Commands.argument("street", StringArgumentType.greedyString())
                                .suggests(SUGGEST_STREETS)
                                .executes(ctx -> findStreet(ctx, false))))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .suggests(SUGGEST_SCHEMATICS)
                        .executes(ctx -> findSchematic(ctx, false))));

        dispatcher.register(Commands.literal("cityexport")
                .requires(CityWorldPermissions.check(CityWorldPermissions.EXPORT))
                .executes(ctx -> exportSettings(ctx, "cityworld-settings"))
                .then(Commands.argument("name", StringArgumentType.greedyString())
                        .executes(ctx -> exportSettings(ctx, StringArgumentType.getString(ctx, "name")))));

        // /cwlocate <biome> [tp] — like vanilla /locate biome, but driven by CityWorld's own climate map
        // (vanilla /locate is blind here: the biome source only reports a plains fallback). Add "tp" to
        // teleport to the match.
        //
        //   /cwlocate structure <id>        report the nearest one
        //   /cwlocate structure tp <id>     and teleport onto it
        //
        // Vanilla's own /locate structure already reports a position; what this adds is the teleport, and
        // it answers a question vanilla's cannot: our generator filters placements through
        // #cityworld:allowed and the world's own "structures" settings, so a structure that is installed
        // but NOT switched on is simply not found here. That distinguishes "the mod is loaded" from "the
        // tag (or the Structures page) took", which the /locate autocomplete cannot — it lists the
        // structure registry either way.
        //
        // "tp" is a literal BEFORE the id for the same reason the schematic search does it: the id is a
        // greedy argument (namespaced ids contain a colon, which StringArgumentType.word() rejects), so a
        // trailing literal would be swallowed by it.
        dispatcher.register(Commands.literal("cwlocate")
                .requires(CityWorldPermissions.check(CityWorldPermissions.FIND))
                .then(Commands.literal("structure")
                        .then(Commands.literal("tp")
                                .then(Commands.argument("id", StringArgumentType.greedyString())
                                        .suggests(SUGGEST_STRUCTURES)
                                        .executes(ctx -> locateStructure(ctx, true))))
                        .then(Commands.argument("id", StringArgumentType.greedyString())
                                .suggests(SUGGEST_STRUCTURES)
                                .executes(ctx -> locateStructure(ctx, false))))
                .then(Commands.argument("biome", StringArgumentType.word())
                        .executes(ctx -> locateBiome(ctx, false))
                        .then(Commands.literal("tp")
                                .executes(ctx -> locateBiome(ctx, true)))));
    }

    /** Every structure id in the world's registry. Declared here rather than beside the other
     *  SUGGEST_* constants so this addition touches one region of the file, not two. */
    private static final SuggestionProvider<CommandSourceStack> SUGGEST_STRUCTURES = (ctx, builder) ->
            SharedSuggestionProvider.suggest(
                    ctx.getSource().registryAccess().lookupOrThrow(Registries.STRUCTURE).listElements()
                            .map(CityWorldCommands::structureId).sorted().toList(),
                    builder);

    /**
     * A structure holder's id as a plain string.
     *
     * <p><b>⚠ This is the one line in this file that differs per Minecraft line.</b> {@code ResourceKey}
     * exposes {@code identifier()} on 1.21.11+ and {@code location()} on 1.20.1 — the
     * {@code ResourceLocation -> ResourceLocation} rename took the accessor with it, and there is no common
     * String-returning alternative: 1.20.1's {@code Holder} has no {@code getRegisteredName()} (added
     * later), so nothing spans all six lines. The divergence is deliberately confined to this one
     * expression, so a cherry-pick conflicts here and nowhere else.
     *
     * <p>Built on {@code unwrapKey()} rather than {@code key()} because the latter exists only on
     * {@code Holder.Reference}, while this must accept any holder.
     */
    private static String structureId(net.minecraft.core.Holder<
            net.minecraft.world.level.levelgen.structure.Structure> holder) {
        return holder.unwrapKey().map(k -> k.location().toString()).orElse("");
    }

    // ------------------------------------------------------------------ /cwlocate structure

    /** Chunks to search out for a structure, matching vanilla {@code /locate}'s own radius. */
    private static final int LOCATE_STRUCTURE_CHUNKS = 100;

    /**
     * Finds the nearest instance of one structure, and optionally teleports onto it.
     *
     * <p><b>This runs on the server thread, unlike {@link #locateBiome}.</b> That one scans off a daemon
     * thread because classifying a biome is pure arithmetic; {@code findNearestMapStructure} is not — it
     * reads the level and its chunk source, and vanilla's own {@code /locate} runs it on the server
     * thread for exactly that reason. Moving it off-thread would be a data race whose symptom is rare
     * and unreproducible, which is the worst kind to go looking for later.
     *
     * <p>The search is analytic, so it finds structures in land that has never been generated — and in a
     * CityWorld world it only finds what {@code #cityworld:allowed} and the world's {@code structures}
     * settings permit, which makes it a direct test of whether a compatibility datapack, or a box ticked
     * on the Structures page, actually took.
     */
    private static int locateStructure(CommandContext<CommandSourceStack> ctx, boolean teleport)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        String query = StringArgumentType.getString(ctx, "id").trim().toLowerCase(Locale.ROOT);

        // Match on the full id, or on the path alone so "village_plains" works as well as
        // "minecraft:village_plains". The id type is deliberately never named: it is ResourceLocation on the
        // 1.21+ lines and ResourceLocation on 1.20.1, and naming it would break the cherry-pick.
        var lookup = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        var match = lookup.listElements()
                .filter(h -> {
                    String id = structureId(h);
                    return id.equals(query) || id.endsWith(":" + query);
                })
                .findFirst();
        if (match.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("No structure called '" + query
                    + "'. Tab-completion lists every structure this world has registered."));
            return 0;
        }

        var holder = match.get();
        String name = structureId(holder);
        ChunkGenerator generator = level.getChunkSource().getGenerator();

        ctx.getSource().sendSuccess(() -> Component.literal("Searching for " + name + "..."), false);

        com.mojang.datafixers.util.Pair<BlockPos,
                net.minecraft.core.Holder<net.minecraft.world.level.levelgen.structure.Structure>> found;
        try {
            found = generator.findNearestMapStructure(level,
                    net.minecraft.core.HolderSet.direct(holder), player.blockPosition(),
                    LOCATE_STRUCTURE_CHUNKS, false);
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("The search failed: " + e));
            return 0;
        }

        if (found == null) {
            player.sendSystemMessage(Component.literal("Found no " + name + " within "
                    + (LOCATE_STRUCTURE_CHUNKS * 16) + " blocks."
                    + (generator instanceof CityWorldChunkGenerator
                            ? "  (A CityWorld world places only the structures switched on for it: the Structures"
                                    + " page of the Customize screen, or \"structures\" in its world settings.)"
                            : "")));
            return 0;
        }

        BlockPos at = found.getFirst();
        double dist = Math.hypot(at.getX() - player.getX(), at.getZ() - player.getZ());
        player.sendSystemMessage(found("Nearest " + name + " at ", at.getX(), at.getZ(),
                "  (" + Math.round(dist) + " blocks "
                + compass(at.getX() - player.getX(), at.getZ() - player.getZ()) + ")"
                + mark(player, name, at.getX(), at.getZ()), "/cwlocate structure tp " + name));

        if (teleport) {
            // Force the target chunk so the heightmap is real before reading it — the position comes back
            // from placement maths and the land there may never have been generated.
            level.getChunk(at.getX() >> 4, at.getZ() >> 4);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
            player.teleportTo(level, at.getX() + 0.5, y, at.getZ() + 0.5, Set.<RelativeMovement>of(),
                    player.getYRot(), player.getXRot());
            player.sendSystemMessage(Component.literal("Teleported to the nearest " + name + "."));
        }
        return 1;
    }

    // ------------------------------------------------------------------ /cityinfo

    private static int cityInfo(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();

        // Read the plan through the public introspection API (the same one other mods use), so this
        // command and CityWorldAPI can never drift apart.
        java.util.Optional<LotInfo> maybe = CityWorldAPI.lotAt(player.serverLevel(), player.blockPosition());
        if (maybe.isEmpty()) {
            ctx.getSource().sendFailure(Component.literal("This world is not generated by CityWorld."));
            return 0;
        }
        LotInfo info = maybe.get();

        line(ctx, "at", "chunk " + info.chunk().x + ", " + info.chunk().z);
        line(ctx, "context", info.contextClass() + " (" + info.contextFamily() + ")");
        line(ctx, "lot", info.lotClass() + " (" + info.lotStyle() + ")");
        if (info.interior() != null)
            line(ctx, info.isRoad() ? "street" : "interior", info.interior());
        if (info.shop() != null)
            line(ctx, "shop", me.daddychurchill.CityWorld.api.CityWorldAPI.shopLine(info));
        if (info.schematicName() != null)
            line(ctx, "schematic", info.schematicName());
        line(ctx, "roads", Integer.toString(info.roadCount()));
        line(ctx, "nature", String.format("%.0f%%", info.naturePercent() * 100.0));
        return 1;
    }

    private static void line(CommandContext<CommandSourceStack> ctx, String key, String value) {
        ctx.getSource().sendSuccess(() -> Component.literal(key + ": " + value), false);
    }

    // ------------------------------------------------------------------ /cityschem <name>

    private static int pasteSchematic(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        String name = StringArgumentType.getString(ctx, "name");

        Clipboard clip = SchematicLibrary.get(name);
        if (clip == null) {
            ctx.getSource().sendFailure(Component.literal(
                    "No classic schematic named '" + name + "'. Try /cityschem list."));
            return 0;
        }

        BlockPos at = player.blockPosition();
        clip.paste(level, at.getX(), at.getY(), at.getZ(), level.getRandom());
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Pasted '" + clip.name + "' [" + clip.family + "] (" + clip.sizeX + "x" + clip.sizeY + "x"
                        + clip.sizeZ + ") at " + at.getX() + ", " + at.getY() + ", " + at.getZ()), true);
        return 1;
    }

    /**
     * A find's answer, its coordinates as vanilla's {@code /locate} shows them: green, in square brackets, and a
     * click puts the command that goes there in the chat box (the find's own {@code tp} form, which lands on the
     * ground; a bare {@code /tp} to x and z would put the player inside whatever stands there).
     */
    private static Component found(String before, int x, int z, String after, String command) {
        Component coordinates = net.minecraft.network.chat.ComponentUtils.wrapInSquareBrackets(
                Component.literal("x=" + x + " z=" + z)).withStyle(style -> style
                        .withColor(net.minecraft.ChatFormatting.GREEN)
                        .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND, command))
                        .withHoverEvent(new net.minecraft.network.chat.HoverEvent(net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT,
                                Component.translatable("chat.coordinates.tooltip"))));
        return Component.literal(before).append(coordinates).append(Component.literal(after));
    }

    private static int listSchematics(CommandContext<CommandSourceStack> ctx) {
        java.util.List<String> names = SchematicLibrary.names();
        ctx.getSource().sendSuccess(() -> Component.literal(
                names.size() + " classic schematics: " + String.join(", ", names)), false);
        return 1;
    }

    // ------------------------------------------------------------------ /citymap

    /**
     * Turns the city plan overlay on or off for the caller, or reports its state when {@code want} is
     * null. With no map mod installed there is nothing to draw, and saying so plainly beats silently
     * accepting a setting that does nothing.
     */
    private static int cityMap(CommandContext<CommandSourceStack> ctx, Boolean want) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!MapMarkers.cityPlanAvailable()) {
            ctx.getSource().sendFailure(Component.literal(
                    "No map mod is installed that CityWorld can draw on (JourneyMap is supported)."));
            return 0;
        }
        if (want != null)
            MapMarkers.setCityPlan(player.getUUID(), want);
        boolean on = MapMarkers.wantsCityPlan(player.getUUID());
        ctx.getSource().sendSuccess(() -> Component.literal("City plan overlay is " + (on ? "on" : "off")
                + " — districts and streets" + (on ? " are drawn on your map." : " are hidden.")), false);
        return 1;
    }

    /** {@code /citymap keep <n>} — the caller's overlay ceiling. */
    private static int cityMapKeep(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        int overlays = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "overlays");
        MapMarkers.setCityPlanBudget(player.getUUID(), overlays);
        ctx.getSource().sendSuccess(() -> Component.literal("City plan will keep up to " + overlays
                + " overlays on your map (about " + (overlays / 2) + " platmaps of ground). Lower it if "
                + "your map feels heavy."), false);
        return 1;
    }

    // ------------------------------------------------------------------ map markers

    /**
     * Drops what a find located onto the player's map, when a map mod is installed (JourneyMap and
     * friends hook {@link MapMarkers}); returns the phrase to append to the chat line, or "" when
     * nothing is listening.
     *
     * <p>Marking is automatic rather than a {@code wp} sub-command: a player who just searched for
     * the nearest zoo wants it on the map, and removing a waypoint is one click. Y is the world
     * surface at the spot — this runs on the server thread after the search, so asking the heightmap
     * is cheap only for chunks already generated; an ungenerated one falls back to sea level rather
     * than generating a chunk just to place a pin.
     */
    private static String mark(ServerPlayer player, String label, int x, int z) {
        if (!MapMarkers.hasListeners())
            return "";
        ServerLevel level = player.serverLevel();
        int y = level.hasChunk(x >> 4, z >> 4)
                ? level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z)
                : level.getSeaLevel();
        MapMarkers.playerMark(new MapMarkers.PlayerMark(player.getUUID(), level.dimension(), label, x, y, z));
        return "  — marked on your map";
    }

    // ------------------------------------------------------------------ /cityfind <name>

    /** Where a matching building was found. */
    private record Found(String name, String family, int x, int z, double dist, String compass) {}

    /** Rings of platmaps to search out from the player before giving up (10 chunks = 160 blocks each).
     *  Large, because rare wild/ocean builds (a lone lighthouse) can be thousands of blocks out; the
     *  {@link #FIND_BUDGET_MS} wall-clock cap keeps a genuine miss from planning the whole disc. */
    private static final int FIND_MAX_RINGS = 60; // 9600 blocks

    /** Give up the (off-thread) search after this long and report how far it actually reached — each
     *  platmap is a full deterministic plan (~tens of ms), so an unbounded miss could run for minutes.
     *  The search runs off the server thread (the player keeps playing) and platmaps are cached across
     *  calls, so repeated /cityfind from the same area reach steadily further out. */
    private static final long FIND_BUDGET_MS = 120_000;

    private static int findSchematic(CommandContext<CommandSourceStack> ctx, boolean teleport)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        MinecraftServer server = ctx.getSource().getServer();
        String query = StringArgumentType.getString(ctx, "name").trim();

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        if (!(generator instanceof CityWorldChunkGenerator cityGenerator)) {
            ctx.getSource().sendFailure(Component.literal("This world is not generated by CityWorld."));
            return 0;
        }
        CityWorldGenerator context = cityGenerator.getContext(level);
        ChunkPos pos = player.chunkPosition();
        double playerX = player.getX();
        double playerZ = player.getZ();

        ctx.getSource().sendSuccess(() -> Component.literal("Searching for '" + query + "'..."), false);

        // Planning is off-thread (a wide sweep can plan hundreds of platmaps — too slow for the server
        // thread's tick watchdog). getPlatMap is deterministic and thread-safe, so this is safe; the
        // result is delivered back on the server thread via server.execute.
        me.daddychurchill.CityWorld.Support.Planners.run(() -> {
            int[] reachedRing = { 0 };
            Found best = search(context, query, pos.x, pos.z, playerX, playerZ, reachedRing);
            server.execute(() -> {
                if (best == null) {
                    player.sendSystemMessage(Component.literal("Found no '" + query + "' within "
                            + (reachedRing[0] * PlatMap.Width * 16) + " blocks (searched as far as it could "
                            + "in the time budget — try again from closer, or it may be rarer/further out)."));
                    return;
                }
                player.sendSystemMessage(found("Nearest '" + best.name() + "' [" + best.family() + "] at ", best.x(),
                        best.z(), "  (" + Math.round(best.dist()) + " blocks " + best.compass() + ")"
                                + mark(player, best.name(), best.x(), best.z()), "/cityfind tp " + query));
                if (teleport) {
                    // force the target chunk to generate so the heightmap is real, then drop onto it
                    level.getChunk(best.x() >> 4, best.z() >> 4);
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, best.x(), best.z());
                    player.teleportTo(level, best.x() + 0.5, y, best.z() + 0.5, Set.<RelativeMovement>of(), player.getYRot(),
                            player.getXRot());
                    player.sendSystemMessage(Component.literal("Teleported to the nearest '" + best.name() + "'."));
                }
            });
        });
        return 1;
    }

    private static Found search(CityWorldGenerator context, String query, int px, int pz,
            double playerX, double playerZ, int[] reachedRing) {
        String q = query.toLowerCase(Locale.ROOT);
        int pmX0 = Math.floorDiv(px, PlatMap.Width) * PlatMap.Width;
        int pmZ0 = Math.floorDiv(pz, PlatMap.Width) * PlatMap.Width;
        Found best = null;
        int foundRing = -1;
        long deadline = System.nanoTime() + FIND_BUDGET_MS * 1_000_000L;
        for (int r = 0; r <= FIND_MAX_RINGS; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r)
                        continue; // only the outer ring at radius r
                    PlatMap pm = context.getPlatMap(pmX0 + dx * PlatMap.Width, pmZ0 + dz * PlatMap.Width);
                    Found hit = scanPlatMap(pm, q, playerX, playerZ);
                    if (hit != null && (best == null || hit.dist() < best.dist()))
                        best = hit;
                }
            }
            reachedRing[0] = r;
            if (best != null && foundRing < 0)
                foundRing = r;
            // once found, scan one more ring (a nearer one can sit in an adjacent platmap), then stop
            if (foundRing >= 0 && r >= foundRing + 1)
                break;
            // still nothing? stop once the time budget is spent — planning a whole wide disc of platmaps
            // for a build that isn't there (or is very far) would otherwise run for minutes.
            if (best == null && System.nanoTime() > deadline)
                break;
        }
        return best;
    }

    private static Found scanPlatMap(PlatMap pm, String q, double playerX, double playerZ) {
        Found best = null;
        for (int x = 0; x < PlatMap.Width; x++) {
            for (int z = 0; z < PlatMap.Width; z++) {
                // Match the file name OR the .yml Title, and display the title — the chat announce uses
                // the title ("The Statue of Liberty"), so the finder must accept and echo the same name
                // a player just read, not only the raw file name ("liberty"). Title defaults to the name.
                if (pm.getLot(x, z) instanceof ClipboardLot clip
                        && (clip.getClip().name.toLowerCase(Locale.ROOT).contains(q)
                                || clip.getClip().title.toLowerCase(Locale.ROOT).contains(q))) {
                    int wx = clip.getChunkX() * 16 + 8;
                    int wz = clip.getChunkZ() * 16 + 8;
                    double dist = Math.hypot(wx - playerX, wz - playerZ);
                    if (best == null || dist < best.dist())
                        best = new Found(clip.getClip().title, clip.getClip().family.name(), wx, wz, dist,
                                compass(wx - playerX, wz - playerZ));
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ /cityfind lot <kind>

    private static int listLotKinds(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Findable lot kinds (any lot's type also works as a substring): "
                        + String.join(", ", lotKinds())), false);
        return 1;
    }

    /** Find the nearest lot whose class name matches {@code kind} (e.g. "saucer" -> FlyingSaucerLot). Same
     *  off-thread ring-search as {@link #findSchematic}, matching on the planned lot's TYPE rather than a
     *  schematic name — the way to hunt down the rare landmarks (zoos, biodomes, saucers, castles). */
    private static int findLot(CommandContext<CommandSourceStack> ctx, boolean teleport)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        MinecraftServer server = ctx.getSource().getServer();
        String kind = StringArgumentType.getString(ctx, "kind").trim().toLowerCase(Locale.ROOT);

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        if (!(generator instanceof CityWorldChunkGenerator cityGenerator)) {
            ctx.getSource().sendFailure(Component.literal("This world is not generated by CityWorld."));
            return 0;
        }
        CityWorldGenerator context = cityGenerator.getContext(level);
        ChunkPos pos = player.chunkPosition();
        double playerX = player.getX();
        double playerZ = player.getZ();

        ctx.getSource().sendSuccess(() -> Component.literal("Searching for a '" + kind + "' lot..."), false);

        me.daddychurchill.CityWorld.Support.Planners.run(() -> {
            int[] reachedRing = { 0 };
            Found best = searchLot(context, kind, pos.x, pos.z, playerX, playerZ, reachedRing);
            server.execute(() -> {
                if (best == null) {
                    player.sendSystemMessage(Component.literal("Found no '" + kind + "' lot within "
                            + (reachedRing[0] * PlatMap.Width * 16) + " blocks (searched as far as it could in "
                            + "the time budget — it may be rare, style-specific, or further out; try again "
                            + "from closer). /cityfind lots lists the well-known kinds."));
                    return;
                }
                player.sendSystemMessage(found("Nearest " + best.name() + " [" + best.family() + "] at ", best.x(),
                        best.z(), "  (" + Math.round(best.dist()) + " blocks " + best.compass() + ")"
                                + mark(player, best.name(), best.x(), best.z()), "/cityfind lot tp " + kind));
                if (teleport) {
                    level.getChunk(best.x() >> 4, best.z() >> 4);
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, best.x(), best.z());
                    player.teleportTo(level, best.x() + 0.5, y, best.z() + 0.5, Set.<RelativeMovement>of(), player.getYRot(),
                            player.getXRot());
                    player.sendSystemMessage(Component.literal("Teleported to the nearest " + best.name() + "."));
                }
            });
        });
        return 1;
    }

    /** {@code /cityfind city [tp]}: the nearest city of a vanilla-terrain world ("terrain": "vanilla"). */
    private static int findCity(CommandContext<CommandSourceStack> ctx, boolean teleport) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        MinecraftServer server = ctx.getSource().getServer();
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator cityGenerator)
                || cityGenerator.citySites() == null) {
            ctx.getSource().sendFailure(Component.literal("This world's cities are everywhere: /cityfind city is "
                    + "for a CityWorld: Vanilla world, where they are far apart."));
            return 0;
        }
        var sites = cityGenerator.citySites();
        int playerX = player.getBlockX(), playerZ = player.getBlockZ();
        ctx.getSource().sendSuccess(() -> Component.literal("Searching for the nearest city..."), false);
        me.daddychurchill.CityWorld.Support.Planners.run(() -> {
            var site = sites.nearest(playerX, playerZ, 6);
            server.execute(() -> {
                if (site == null) {
                    player.sendSystemMessage(Component.literal("Found no city within "
                            + 6 * sites.cell() + " blocks."));
                    return;
                }
                player.sendSystemMessage(found("Nearest city at ", site.centreX(), site.centreZ(),
                        ", streets at y=" + (site.level() + 1) + "  (" + Math.round(Math.hypot(site.centreX() - playerX,
                                site.centreZ() - playerZ)) + " blocks away, " + site.districts() + " districts across)",
                        "/cityfind city tp"));
                if (teleport) {
                    level.getChunk(site.centreX() >> 4, site.centreZ() >> 4);
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, site.centreX(), site.centreZ());
                    player.teleportTo(level, site.centreX() + 0.5, y, site.centreZ() + 0.5, Set.<RelativeMovement>of(),
                            player.getYRot(), player.getXRot());
                    player.sendSystemMessage(Component.literal("Teleported to the nearest city."));
                }
            });
        });
        return 1;
    }

    /** The nearest river water on CityWorld's own land (settings {@code cities.rivers}), within 96 chunks. */
    private static int findRiver(CommandContext<CommandSourceStack> ctx, boolean teleport) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        MinecraftServer server = ctx.getSource().getServer();
        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator cityGenerator)
                || cityGenerator.citySites() != null) {
            ctx.getSource().sendFailure(Component.literal("/cityfind river is for CityWorld's own land, with Rivers on."));
            return 0;
        }
        var shape = cityGenerator.getContext(level).shapeProvider;
        int px = player.getBlockX() >> 4, pz = player.getBlockZ() >> 4;
        ctx.getSource().sendSuccess(() -> Component.literal("Searching for the nearest river..."), false);
        me.daddychurchill.CityWorld.Support.Planners.run(() -> {
            int[] found = null;
            search:
            for (int r = 0; r <= 96; r++)
                for (int dx = -r; dx <= r; dx++)
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r || !shape.refusesLotAt(px + dx, pz + dz))
                            continue;
                        for (int x = 0; x < 16 && found == null; x++)
                            for (int z = 0; z < 16 && found == null; z++) {
                                int bx = ((px + dx) << 4) + x, bz = ((pz + dz) << 4) + z;
                                int water = shape.riverWaterAt(bx, bz);
                                if (water != me.daddychurchill.CityWorld.worldgen.RiverNetwork.NONE)
                                    found = new int[] { bx, water, bz };
                            }
                        if (found != null)
                            break search;
                    }
            int[] at = found;
            server.execute(() -> {
                if (at == null) {
                    player.sendSystemMessage(Component.literal("Found no river within 1536 blocks (is Rivers on?)."));
                    return;
                }
                player.sendSystemMessage(found("Nearest river at ", at[0], at[2], ", water at y="
                        + at[1] + "  (" + Math.round(Math.hypot(at[0] - player.getX(), at[2] - player.getZ())) + " blocks away)",
                        "/cityfind river tp"));
                if (teleport) {
                    level.getChunk(at[0] >> 4, at[2] >> 4);
                    player.teleportTo(level, at[0] + 0.5, at[1] + 1, at[2] + 0.5, Set.<RelativeMovement>of(),
                            player.getYRot(), player.getXRot());
                }
            });
        });
        return 1;
    }

    private static Found searchLot(CityWorldGenerator context, String kind, int px, int pz,
            double playerX, double playerZ, int[] reachedRing) {
        return searchPlatMaps(context, px, pz, reachedRing, pm -> scanPlatMapForLot(pm, kind, playerX, playerZ));
    }

    /** Ring-search platmaps out from chunk ({@code px}, {@code pz}) for the nearest hit {@code scan} reports,
     *  one ring past the first hit and within {@link #FIND_BUDGET_MS}. Shared by the lot and street finds. */
    private static Found searchPlatMaps(CityWorldGenerator context, int px, int pz, int[] reachedRing,
            java.util.function.Function<PlatMap, Found> scan) {
        int pmX0 = Math.floorDiv(px, PlatMap.Width) * PlatMap.Width;
        int pmZ0 = Math.floorDiv(pz, PlatMap.Width) * PlatMap.Width;
        Found best = null;
        int foundRing = -1;
        long deadline = System.nanoTime() + FIND_BUDGET_MS * 1_000_000L;
        for (int r = 0; r <= FIND_MAX_RINGS; r++) {
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r)
                        continue;
                    PlatMap pm = context.getPlatMap(pmX0 + dx * PlatMap.Width, pmZ0 + dz * PlatMap.Width);
                    Found hit = scan.apply(pm);
                    if (hit != null && (best == null || hit.dist() < best.dist()))
                        best = hit;
                }
            reachedRing[0] = r;
            if (best != null && foundRing < 0)
                foundRing = r;
            if (foundRing >= 0 && r >= foundRing + 1)
                break;
            if (best == null && System.nanoTime() > deadline)
                break;
        }
        return best;
    }

    private static Found scanPlatMapForLot(PlatMap pm, String kind, double playerX, double playerZ) {
        Found best = null;
        for (int x = 0; x < PlatMap.Width; x++)
            for (int z = 0; z < PlatMap.Width; z++) {
                PlatLot lot = pm.getLot(x, z);
                if (lot == null)
                    continue;
                // a building kind from data answers to its id ("fire_station", "firestation"), not its class
                var kindOf = me.daddychurchill.CityWorld.worldgen.BuildingCatalog.entryOf(lot);
                String data = kindOf != null ? kindOf.path().toLowerCase(Locale.ROOT) : null;
                if (data != null ? !(data.contains(kind) || data.replace("_", "").contains(kind))
                        : !lot.getClass().getSimpleName().toLowerCase(Locale.ROOT).contains(kind))
                    continue;
                int wx = lot.getChunkX() * 16 + 8;
                int wz = lot.getChunkZ() * 16 + 8;
                double dist = Math.hypot(wx - playerX, wz - playerZ);
                if (best == null || dist < best.dist())
                    best = new Found(data != null ? lot.getInteriorDescription()
                            : prettyLotName(lot.getClass().getSimpleName()), lot.style.name(), wx, wz,
                            dist, compass(wx - playerX, wz - playerZ));
            }
        return best;
    }

    // ------------------------------------------------------------------ /cityfind street <name>

    /** Find the nearest road on a street whose name contains {@code street}, ignoring case: "5th",
     *  "cara samara", "west old". The same off-thread ring search as {@link #findLot}. */
    private static int findStreet(CommandContext<CommandSourceStack> ctx, boolean teleport)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        MinecraftServer server = ctx.getSource().getServer();
        String query = StringArgumentType.getString(ctx, "street").trim().toLowerCase(Locale.ROOT);

        if (!(level.getChunkSource().getGenerator() instanceof CityWorldChunkGenerator cityGenerator)) {
            ctx.getSource().sendFailure(Component.literal("This world is not generated by CityWorld."));
            return 0;
        }
        CityWorldGenerator context = cityGenerator.getContext(level);
        if (!context.getSettings().includeNamedRoads) {
            ctx.getSource().sendFailure(Component.literal("This world has named roads turned off."));
            return 0;
        }
        // From the block position, not ChunkPos: its fields are x/z on 1.21.11 and x()/z() from 26.1, and
        // this way the method is the same source on every version branch.
        int chunkX = player.blockPosition().getX() >> 4;
        int chunkZ = player.blockPosition().getZ() >> 4;
        double playerX = player.getX();
        double playerZ = player.getZ();

        ctx.getSource().sendSuccess(() -> Component.literal("Searching for a street matching '" + query + "'..."),
                false);

        me.daddychurchill.CityWorld.Support.Planners.run(() -> {
            int[] reachedRing = { 0 };
            Found best = searchPlatMaps(context, chunkX, chunkZ, reachedRing,
                    pm -> scanPlatMapForStreet(context, pm, query, playerX, playerZ));
            server.execute(() -> {
                if (best == null) {
                    player.sendSystemMessage(Component.literal("Found no street matching '" + query + "' within "
                            + (reachedRing[0] * PlatMap.Width * 16) + " blocks."));
                    return;
                }
                player.sendSystemMessage(found("Nearest " + best.name() + " at ", best.x(), best.z(),
                        "  (" + Math.round(best.dist()) + " blocks " + best.compass() + ")"
                                + mark(player, best.name(), best.x(), best.z()), "/cityfind street tp " + query));
                if (teleport) {
                    level.getChunk(best.x() >> 4, best.z() >> 4);
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, best.x(), best.z());
                    player.teleportTo(level, best.x() + 0.5, y, best.z() + 0.5, Set.<RelativeMovement>of(), player.getYRot(),
                            player.getXRot());
                    player.sendSystemMessage(Component.literal("Teleported to " + best.name() + "."));
                }
            });
        });
        return 1;
    }

    /** The nearest road chunk in this platmap on a street matching {@code query}, counting a street only
     *  where it actually runs — a junction answers for both of its streets, a straight road for one. */
    private static Found scanPlatMapForStreet(CityWorldGenerator context, PlatMap pm, String query, double playerX,
            double playerZ) {
        Found best = null;
        for (int x = 0; x < PlatMap.Width; x++)
            for (int z = 0; z < PlatMap.Width; z++) {
                if (!(pm.getLot(x, z) instanceof RoadLot road))
                    continue;
                boolean[] runs = road.getStreetDirections(pm, x, z);
                for (int d = 0; d < 2; d++) {
                    if (!runs[d])
                        continue;
                    String name = road.getStreetName(context, d == 0);
                    if (!name.toLowerCase(Locale.ROOT).contains(query))
                        continue;
                    int wx = road.getChunkX() * 16 + 8;
                    int wz = road.getChunkZ() * 16 + 8;
                    double dist = Math.hypot(wx - playerX, wz - playerZ);
                    if (best == null || dist < best.dist())
                        best = new Found(name, "street", wx, wz, dist, compass(wx - playerX, wz - playerZ));
                }
            }
        return best;
    }

    /** "FlyingSaucerLot" -> "Flying Saucer" — drop the Lot suffix and space the camel-case for the report. */
    private static String prettyLotName(String simpleName) {
        String base = simpleName.endsWith("Lot") ? simpleName.substring(0, simpleName.length() - 3) : simpleName;
        return base.replaceAll("(?<=[a-z0-9])(?=[A-Z])", " ");
    }

    private static String compass(double dx, double dz) {
        // Minecraft axes: +X is east, +Z is south.
        String ns = dz < -8 ? "N" : dz > 8 ? "S" : "";
        String ew = dx < -8 ? "W" : dx > 8 ? "E" : "";
        String dir = ns + ew;
        return dir.isEmpty() ? "here" : dir;
    }

    // ------------------------------------------------------------------ /cwlocate <biome>

    /** Chunk rings to search out before giving up (~2560 blocks). */
    private static final int LOCATE_MAX_CHUNK_RINGS = 160;

    private static int locateBiome(CommandContext<CommandSourceStack> ctx, boolean teleport)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();
        MinecraftServer server = ctx.getSource().getServer();
        String raw = StringArgumentType.getString(ctx, "biome").trim().toLowerCase(Locale.ROOT);
        String query = raw.contains(":") ? raw.substring(raw.indexOf(':') + 1) : raw; // strip minecraft:

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        if (!(generator instanceof CityWorldChunkGenerator cityGenerator)) {
            ctx.getSource().sendFailure(Component.literal("This world is not generated by CityWorld."));
            return 0;
        }
        if (!(cityGenerator.getBiomeSource() instanceof CityWorldBiomes classifier)) {
            ctx.getSource().sendFailure(
                    Component.literal("This world doesn't use CityWorld's climate biome map (CLASSIC style?)."));
            return 0;
        }
        CityWorldGenerator context = cityGenerator.getContext(level);
        boolean decayed = context.getSettings().includeDecayedNature;
        ChunkPos pos = player.chunkPosition();
        double playerX = player.getX();
        double playerZ = player.getZ();

        ctx.getSource().sendSuccess(() -> Component.literal("Searching for biome '" + query + "'..."), false);

        // The classify is pure and deterministic (terrain height + climate noise), so scan off the server
        // thread like /cityfind; deliver the result back on the server thread.
        me.daddychurchill.CityWorld.Support.Planners.run(() -> {
            Found best = searchBiome(context, classifier, query, decayed, pos.x, pos.z, playerX, playerZ);
            server.execute(() -> {
                if (best == null) {
                    player.sendSystemMessage(Component.literal("Found no biome matching '" + query + "' within "
                            + (LOCATE_MAX_CHUNK_RINGS * 16) + " blocks."));
                    return;
                }
                player.sendSystemMessage(found("Nearest '" + best.name() + "' at ", best.x(), best.z(),
                        "  (" + Math.round(best.dist()) + " blocks " + best.compass() + ")"
                                + mark(player, best.name(), best.x(), best.z()), "/cwlocate " + query + " tp"));
                if (teleport) {
                    // force the target chunk to generate so the heightmap is real, then drop onto it
                    level.getChunk(best.x() >> 4, best.z() >> 4);
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, best.x(), best.z());
                    player.teleportTo(level, best.x() + 0.5, y, best.z() + 0.5, Set.<RelativeMovement>of(), player.getYRot(),
                            player.getXRot());
                    player.sendSystemMessage(Component.literal("Teleported to the nearest '" + best.name() + "'."));
                }
            });
        });
        return 1;
    }

    private static Found searchBiome(CityWorldGenerator context, CityWorldBiomes classifier, String query,
            boolean decayed, int pcx, int pcz, double playerX, double playerZ) {
        Found best = null;
        int foundRing = -1;
        for (int r = 0; r <= LOCATE_MAX_CHUNK_RINGS; r++) {
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r)
                        continue; // only the outer ring at radius r
                    int cx = pcx + dx, cz = pcz + dz;
                    String name = biomeAt(context, classifier, decayed, cx, cz);
                    if (name == null || !(name.equals(query) || name.contains(query)))
                        continue;
                    int wx = cx * 16 + 8, wz = cz * 16 + 8;
                    double dist = Math.hypot(wx - playerX, wz - playerZ);
                    if (best == null || dist < best.dist())
                        best = new Found(name, "", wx, wz, dist, compass(wx - playerX, wz - playerZ));
                }
            if (best != null && foundRing < 0)
                foundRing = r;
            if (foundRing >= 0 && r >= foundRing + 1)
                break; // scan one more ring in case a nearer match sits diagonally, then stop
        }
        return best;
    }

    /**
     * The biome this chunk really has — asked through the same lookup the world generates from.
     *
     * <p><b>It used to call {@code classify} directly, and so could only ever find CityWorld's own
     * biomes.</b> Everything that arrives by another route was invisible to the search: biome-mod
     * biomes from the TerraBlender bridge, the surface and shore pools, the cave pool. Reported as
     * "/cwlocate can't find BoP biomes when vanilla /locate can" — and vanilla could, because vanilla
     * asks the biome source rather than one branch inside it.
     *
     * <p>Falls back to {@code classify} only if the lookup declines (no bound context), which is the
     * same fallback {@code getNoiseBiome} itself uses.
     */
    private static String biomeAt(CityWorldGenerator context, CityWorldBiomes classifier, boolean decayed, int cx,
            int cz) {
        try {
            AbstractCachedYs ys = context.shapeProvider.getCachedYs(context, cx, cz);
            int terrainY = ys.getBlockY(8, 8);
            int wx = cx * 16 + 8, wz = cz * 16 + 8;
            var found = me.daddychurchill.CityWorld.worldgen.CityWorldBiomeLookup.biomeAt(classifier,
                    net.minecraft.core.QuartPos.fromBlock(wx),
                    net.minecraft.core.QuartPos.fromBlock(terrainY + 1),
                    net.minecraft.core.QuartPos.fromBlock(wz));
            if (found == null) {
                double temp = context.getTemperature(wx, wz);
                double humid = context.getHumidity(wx, wz);
                found = classifier.classify(context, terrainY, temp, humid, decayed);
            }
            return found.unwrapKey().map(k -> k.location().getPath()).orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    // ------------------------------------------------------------------ /cityexport [name]

    /**
     * Bottles the current world's <em>effective</em> settings into a ready-to-use datapack under
     * {@code config/cityworld/exports/<name>/}. The intended flow: trial a world in single-player
     * (Customize screen / a world style), then export it here to get a datapack to drop on a server.
     * Writes the entry the world reads ({@link me.daddychurchill.CityWorld.worldgen.SettingsDatapack#targetFor}): {@code modern} for the City
     * preset and the {@code /cityworld} dimension, {@code apocalypse} for Apocalypse, {@code default} for the
     * rest, or whatever entry a dimension names — and says which world type that pack is for.
     */
    private static int exportSettings(CommandContext<CommandSourceStack> ctx, String rawName)
            throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ServerLevel level = player.serverLevel();

        ChunkGenerator generator = level.getChunkSource().getGenerator();
        if (!(generator instanceof CityWorldChunkGenerator cityGenerator)) {
            ctx.getSource().sendFailure(Component.literal("This world is not generated by CityWorld."));
            return 0;
        }

        String name = sanitize(rawName);
        if (name.isEmpty())
            name = "cityworld-settings";
        me.daddychurchill.CityWorld.worldgen.CityWorldSettingsData data =
                cityGenerator.getContext(level).getSettings().toData();
        // what this world does about structures, said outright: left unset it would follow the age of whichever
        // world the pack is read by next
        data = data.withStructures(data.structures().resolved(cityGenerator.wideStructures()));
        java.nio.file.Path root = me.daddychurchill.CityWorld.platform.Platform.configDir()
                .resolve(CityWorldMod.MODID).resolve("exports").resolve(name);
        // the entry this world reads (or, for Customize's inline settings, the one its style's preset reads):
        // a pack written to any other entry is one the world never looks at
        me.daddychurchill.CityWorld.worldgen.SettingsDatapack.Target target =
                me.daddychurchill.CityWorld.worldgen.SettingsDatapack.targetFor(
                        cityGenerator.effectiveSettingsEntry(), cityGenerator.effectiveStyle());
        try {
            me.daddychurchill.CityWorld.worldgen.SettingsDatapack.writePack(root, target.namespace(), target.entry(),
                    data, "CityWorld settings exported from " + level.dimension().location());
        } catch (java.io.IOException | RuntimeException e) {
            ctx.getSource().sendFailure(Component.literal("Export failed: " + e.getMessage()));
            return 0;
        }

        final String shown = name;
        final String forWorld = target.worldType() != null
                ? "a world of type " + target.worldType() + " (server: level-type=" + target.worldType() + ")"
                : "a world whose generator names \"settings\": \"" + target.id() + "\"";
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Exported this world's settings to config/cityworld/exports/" + shown + " as " + target.id()
                        + ". Copy that folder into <world>/datapacks/ of " + forWorld
                        + ", before the world is created or then restart it."), true);
        return 1;
    }

    /** Folds a free-text name down to a safe folder name (lowercase, {@code [a-z0-9_-]}). */
    private static String sanitize(String s) {
        return s.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]+", "-").replaceAll("(^-+|-+$)", "");
    }

    // ------------------------------------------------------------------ /cityworld [leave]

    private static int teleport(CommandContext<CommandSourceStack> ctx, ResourceKey<Level> destination,
            String message) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        MinecraftServer server = ctx.getSource().getServer();

        ServerLevel target = server.getLevel(destination);
        if (target == null) {
            ctx.getSource().sendFailure(Component.literal(
                    "Destination dimension " + destination.location() + " is not loaded."));
            return 0;
        }
        if (player.serverLevel() == target) {
            ctx.getSource().sendFailure(Component.literal("You are already there."));
            return 0;
        }

        // Keep the player's horizontal position; drop them onto the surface at the destination. Force
        // the chunk to generate first so the heightmap is real rather than a default.
        int x = player.getBlockX();
        int z = player.getBlockZ();
        target.getChunk(x >> 4, z >> 4);
        int y = target.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);

        ctx.getSource().sendSuccess(() -> Component.literal(message), false);
        player.teleportTo(target, x + 0.5, y, z + 0.5, Set.<RelativeMovement>of(), player.getYRot(), player.getXRot());
        return 1;
    }
}
