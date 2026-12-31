package me.daddychurchill.CityWorld.Support;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.compat.BlockFace;
import me.daddychurchill.CityWorld.compat.Material;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * A road's dressing from a road mod, derived from ONE pool pick: the surface block in {@code #cityworld:fittings/road}
 * (Macaw's Roads and Streets ships {@code mcwroads:asphalt}), and from its id the matching pieces by name —
 * {@code <surface>_broken_line}, {@code <surface>_crosswalk}, {@code <surface>_manhole}, the namespace's
 * {@code sidewalk_step} kerb, {@code roadsign_rod}, and any sign by name ({@code stop}, {@code dead_end},
 * {@code speedlimit_30}, {@code city_1_sign}…). One pick per world, so every street matches; null without the mod,
 * and every lot then draws what it drew before.
 *
 * <p>Deriving by name rather than a tag per piece is deliberate: a road mod names its pieces after its surface, and
 * a pack that wants another mod's road adds its surface to the tag and gets whatever pieces that mod names the same
 * way — a missing piece simply is not drawn.
 *
 * <p><b>A centre line in two halves</b> (7.4): a surface whose mod has {@code <surface>_half_broken_line} (or
 * {@code <surface>_half_line} for a solid one) gets its centre line from two of them, one each side of the road's
 * middle, each turned ({@code facing}) to put its stripe on the side that meets the other: two quarter-block
 * stripes making one half-block line (the cyberpunk mod's road). Tried before the one-block {@code _broken_line}.
 *
 * <p><b>Ultimate Car Mod</b> ({@code car:asphalt}) keeps its markings as thin "paint" blocks in the cell ABOVE the
 * road ({@code car:line_middle}, {@code car:arrow_zebras}…, each turned by {@code facing}), has no manhole or kerb
 * lip, and its signs are text: a {@code car:sign} on a {@code car:sign_post} with the words in its block entity. The
 * kit knows which it holds ({@link #paint}) and {@link #line}, {@link #zebra} and {@link #textSign} draw the right
 * way for either, so the road's own code never asks.
 */
public final class RoadKit {

    public final Material surface, brokenLine, crosswalk, manhole, kerb, rod;
    /** (8.2) The block a stop line is painted in ({@code <surface>_stop_line}, or the tag); null: the world's lines. */
    public final Material stopLine;
    /** The half of a centre line, its stripe on the side its facing names (null: none). */
    public final Material halfLine;
    /** Markings are paint blocks over the surface, and signs are text (Ultimate Car Mod). */
    public final boolean paint;
    private final Material textSignBlock;
    private final String namespace;
    /** The rod under a picture sign; Macaw's rod under its signs on an Ultimate Car Mod road. */
    public final Material pictureRod;
    private final String signNamespace;

    private RoadKit(Material surface, String id) {
        this.surface = surface;
        this.namespace = id.substring(0, id.indexOf(':'));
        this.paint = id.equals("car:asphalt");
        if (paint) {
            this.brokenLine = piece("car:line_middle"); // a dash a cell, its gaps at the cell's ends
            this.crosswalk = piece("car:arrow_zebras"); // one band a cell, across the cell: a stripe of the zebra
            this.manhole = null;
            this.kerb = null;
            this.stopLine = null;
            this.rod = piece("car:sign_post");
            this.textSignBlock = piece("car:sign");
            this.halfLine = null;
            // Macaw's Roads alongside: its picture signs where it has one (a limit, STOP), text for the rest
            this.signNamespace = piece("mcwroads:roadsign_rod") != null ? "mcwroads" : "car";
            this.pictureRod = piece(signNamespace + ":roadsign_rod");
        } else {
            // the edge-dashed line, not the "center" one: that stripe sits 3-6 px from one edge of its block, and a
            // one-column line on a twelve-wide road can only sit on the centre when the stripe hugs the column's edge
            // A surface whose mod does not name its pieces after it (Yuushya's asphalt and its `road_marking_0`)
            // has them named for it by tag, the surface's id in the tag's path:
            // #cityworld:road_kit/<namespace>/<path>/half_line, broken_line, crosswalk, manhole, kerb (7.4). The
            // name comes first, so a mod that follows the naming needs no tag.
            Material half = piece(id + "_half_broken_line");
            if (half == null)
                half = piece(id + "_half_line");
            this.halfLine = half != null ? half : tagged(id, "half_line");
            this.brokenLine = named(id, "broken_line");
            this.crosswalk = named(id, "crosswalk");
            this.manhole = named(id, "manhole");
            this.stopLine = named(id, "stop_line");
            Material step = piece(namespace + ":sidewalk_step");
            this.kerb = step != null ? step : tagged(id, "kerb");
            this.rod = piece(namespace + ":roadsign_rod");
            this.textSignBlock = null;
            this.signNamespace = namespace;
            this.pictureRod = rod;
        }
    }

    /**
     * The centre line's dash at a road cell: Macaw's edge-dashed block in the cell itself (facing south on a
     * north-south road puts its stripe on the column's east edge, the road's centre line between columns 7 and 8;
     * west on an east-west road), a paint dash over the surface (its dashes run with the road) otherwise.
     */
    public void line(RealBlocks chunk, int x, int y, int z, boolean roadRunsNS) {
        if (halfLine != null) {
            // two halves, column/row 7 and 8, their stripes on the 7|8 edge that runs down the middle
            if (roadRunsNS) {
                chunk.setBlockState(x, y, z, halfLine.withFacing(stripeOn(BlockFace.EAST)));
                chunk.setBlockState(x + 1, y, z, halfLine.withFacing(stripeOn(BlockFace.WEST)));
            } else {
                chunk.setBlockState(x, y, z, halfLine.withFacing(stripeOn(BlockFace.SOUTH)));
                chunk.setBlockState(x, y, z + 1, halfLine.withFacing(stripeOn(BlockFace.NORTH)));
            }
            return;
        }
        if (brokenLine == null)
            return;
        if (paint) {
            chunk.setBlock(x, y, z, surface);
            chunk.setBlockState(x, y + 1, z, brokenLine.withFacing(roadRunsNS ? BlockFace.NORTH : BlockFace.EAST));
        } else
            chunk.setBlockState(x, y, z, brokenLine.withFacing(roadRunsNS ? BlockFace.SOUTH : BlockFace.WEST));
    }

    /**
     * A zebra cell on a crossing arm: Macaw's block, its stripes along the road; a paint band over the surface,
     * laid along the road in every cell of the arm so the bands and their gaps make the stripes.
     */
    public void zebra(RealBlocks chunk, int x, int y, int z, boolean roadRunsNS) {
        if (crosswalk == null)
            return;
        if (paint) {
            chunk.setBlock(x, y, z, surface);
            chunk.setBlockState(x, y + 1, z, crosswalk.withFacing(roadRunsNS ? BlockFace.EAST : BlockFace.NORTH));
        } else
            chunk.setBlockState(x, y, z, crosswalk.withFacing(roadRunsNS ? BlockFace.NORTH : BlockFace.EAST));
    }

    /** Whether the kit draws a centre line at all (a one-block dashed line, or two halves). */
    public boolean hasLine() {
        return halfLine != null || brokenLine != null;
    }

    /** Whether the kit's signs are text on a post (Ultimate Car Mod) rather than pictures by name. */
    public boolean textSigns() {
        return textSignBlock != null;
    }

    /**
     * A text sign at a cell (the chunk being generated), turned to {@code facing}, the lines on both of its faces
     * (four a face, the mod draws about eighteen characters each). False when the kit has no text sign.
     */
    public boolean textSign(RealBlocks chunk, int x, int y, int z, BlockFace facing, String... lines) {
        if (textSignBlock == null)
            return false;
        var access = chunk.getWorld().getChunk(chunk.sectionX, chunk.sectionZ);
        if (!(access instanceof net.minecraft.world.level.chunk.ProtoChunk proto)
                || access instanceof net.minecraft.world.level.chunk.ImposterProtoChunk)
            return false;
        chunk.setBlockState(x, y, z, textSignBlock.withFacing(facing));
        int lift = me.daddychurchill.CityWorld.worldgen.ShiftedRegion.shiftOf(chunk.getWorld());
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("id", "car:sign");
        tag.putInt("x", chunk.getBlockX(x));
        tag.putInt("y", y + lift);
        tag.putInt("z", chunk.getBlockZ(z));
        for (int i = 0; i < 4; i++) {
            String line = i < lines.length && lines[i] != null ? lines[i] : "";
            if (line.length() > 20)
                line = line.substring(0, 20);
            tag.putString("text" + i, line);
            tag.putString("text" + (i + 4), line);
        }
        proto.setBlockEntityNbt(tag);
        return true;
    }

    /** One kit per generator (the pool is read once per world, not once per road chunk); never a static per seed. */
    private static final Map<CityWorldGenerator, Optional<RoadKit>> KITS =
            Collections.synchronizedMap(new WeakHashMap<>());

    /** The kit for this world, or null when the pool is empty (no road mod). The same pick for every road chunk. */
    public static RoadKit forWorld(CityWorldGenerator generator) {
        return KITS.computeIfAbsent(generator, g -> Optional.ofNullable(pick(g.getWorldSeed()))).orElse(null);
    }

    private static final Map<CityWorldGenerator, Map<String, Optional<RoadKit>>> BY_SURFACE =
            Collections.synchronizedMap(new WeakHashMap<>());

    /**
     * The kit for a road kind's own surface (8.0, worldgen/RoadKinds), or null where no mod marks that block: its
     * line, crossing, manhole and kerb found from the surface as {@link #forWorld}'s are from the world's. A plain
     * block (a dirt path, a concrete) has none and its road is marked with the kind's {@code lines} block.
     */
    public static RoadKit forSurface(CityWorldGenerator generator, Material surface) {
        if (surface == null || surface.getBlock() == null)
            return null;
        String id = BuiltInRegistries.BLOCK.getKey(surface.getBlock()).toString();
        RoadKit world = forWorld(generator);
        if (world != null && world.surface == surface)
            return world;
        return BY_SURFACE.computeIfAbsent(generator, g -> new java.util.concurrent.ConcurrentHashMap<>())
                .computeIfAbsent(id, i -> {
                    RoadKit kit = new RoadKit(surface, i);
                    boolean marks = kit.paint || kit.halfLine != null || kit.brokenLine != null || kit.crosswalk != null
                            || kit.manhole != null;
                    return Optional.ofNullable(marks ? kit : null);
                }).orElse(null);
    }

    private static RoadKit pick(long worldSeed) {
        // Ultimate Car Mod's road wins when it is in the pool (the owner's call: its roads, Macaw's signs); otherwise
        // one pick from the pool
        Material surface = piece("car:asphalt");
        if (surface == null || surface.getBlock() == null || !surface.getBlock().defaultBlockState().is(MaterialTags.FITTINGS_ROAD))
            surface = MaterialTags.pick(MaterialTags.FITTINGS_ROAD, new Odds(worldSeed ^ 0x524F414453L), null);
        if (surface == null || surface.getBlock() == null)
            return null;
        var key = BuiltInRegistries.BLOCK.getKey(surface.getBlock());
        return new RoadKit(surface, key.toString());
    }

    /** Whether a block is one of the kit's mod's (a sign or its rod): what a sweep of the road leaves standing. */
    public boolean owns(net.minecraft.world.level.block.state.BlockState state) {
        String ns = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace();
        return ns.equals(namespace) || ns.equals(signNamespace);
    }

    /** A picture sign by name (Macaw's Roads, also beside an Ultimate Car Mod road), or null without one. */
    public Material sign(String name) {
        return piece(signNamespace + ":" + name);
    }

    /**
     * The slab of a road surface, found by its name ({@code <surface>_slab}), or null where it has none. A drive
     * across a slab pavement is laid in it (7.4), level with the pavement either side.
     */
    public static Material slabOf(Material surface) {
        if (surface == null)
            return null;
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(surface.getBlockState().getBlock());
        Material slab = piece(id + "_slab");
        return slab != null && slab.getBlockState()
                .hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.SLAB_TYPE) ? slab : null;
    }

    /**
     * The facing that puts the half line's stripe on a side. A block's `facing` names that side unless the
     * furniture map says otherwise (`facingOffset`, as for any piece: Yuushya's edge-striped road block has its
     * stripe on the side clockwise of its facing, so it is declared 270).
     */
    private BlockFace stripeOn(BlockFace side) {
        return FurnitureTags.facingFor(halfLine, side);
    }

    /**
     * The post a street lamp stands on, where the lamp is a head and its post another block:
     * {@code #cityworld:street_lamp/<the lamp's namespace>/<its path>/post} (7.4; Yuushya's lantern on its post).
     * Null for a lamp that is its own post, stacked the post's height as before.
     */
    public static Material lampPost(Material lamp) {
        var key = BuiltInRegistries.BLOCK.getKey(lamp.getBlock());
        java.util.List<Material> found = MaterialTags.resolve(MaterialTags.key("cityworld:street_lamp/" + key.getNamespace()
                + "/" + key.getPath() + "/post"));
        return found.isEmpty() ? null : found.get(0);
    }

    private static Material named(String id, String name) {
        Material byName = piece(id + "_" + name);
        return byName != null ? byName : tagged(id, name);
    }

    /** The first block of {@code #cityworld:road_kit/<surface's namespace>/<its path>/<name>}; null where none. */
    private static Material tagged(String id, String name) {
        int colon = id.indexOf(':');
        java.util.List<Material> found = MaterialTags.resolve(MaterialTags.key("cityworld:road_kit/" + id.substring(0, colon)
                + "/" + id.substring(colon + 1) + "/" + name));
        return found.isEmpty() ? null : found.get(0);
    }

    private static Material piece(String id) {
        Material m = Material.of(id);
        return m == null || m == Material.AIR ? null : m;
    }
}
