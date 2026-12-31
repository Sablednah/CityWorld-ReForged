package me.daddychurchill.CityWorld.integration;

import java.util.List;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

import me.daddychurchill.CityWorld.CityWorldGenerator;
import me.daddychurchill.CityWorld.worldgen.Railways;

/**
 * A train mod's own track for the railways between cities ({@code worldgen/Railways}), in place of vanilla rails.
 * The line is planned, cut, banked, bridged and bored as it always is; {@code worldgen/RailwayDrawing} asks
 * {@link TrackKits#of} once a line, and where it answers with a kit the drawing lays no rail, powered rail or redstone
 * of its own and the kit lays its track on the finished bed instead:
 * <ul>
 * <li>{@link #draw} as the chunk is shaped (a generation worker, the chunk only: after the bed, the platforms and the
 * buffers of every column are in);</li>
 * <li>{@link #sweep} after vanilla's decoration, over the 3x3 chunks decoration can write to (what a feature took is
 * laid again), and {@link #keeps} names the kit's blocks so that the line's own sweep leaves them standing;</li>
 * <li>{@link #loaded} and {@link #tick} on the server thread, for a mod that keeps a network of its own beside the
 * blocks (Create's track graph).</li>
 * </ul>
 * A kit is a pure function of the line ({@link Railways.Link}: its cells, and its {@link Railways.Runs} for a mod
 * that lays straights and curves) and must never read the real level from {@code draw} or {@code sweep}. It must
 * not need its mod's classes to load: a kit is asked {@link #available} in a game without the mod.
 */
public interface TrackKit {

    /** The kit's name, as {@code cities.railways.track} gives it and as the world remembers it for each line. */
    String id();

    /** Whether the mod is installed and its blocks were found. */
    boolean available();

    /** Whether the kit can lay this line (one it cannot is laid in vanilla rails). The same answer every time. */
    boolean lays(Railways.Link link);

    /** The kit's track on this line, in this chunk: after the line's bed has been drawn without rails. */
    void draw(Railways railways, CityWorldGenerator context, ChunkAccess chunk, Railways.Link link);

    /** After decoration, over this chunk and the eight round it: the kit's track as planned, where a feature took it. */
    void sweep(Railways railways, CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk, Railways.Link link);

    /** Whether this is one of the kit's own blocks: the line's sweep does not clear it off the bed. */
    boolean keeps(BlockState state);

    /**
     * What is wrong with the kit's own layout of this line, or null: for the self-test and the survey. Asked whether
     * or not the mod is installed (the layout is the kit's arithmetic, not the mod's).
     */
    default String check(Railways.Link link) {
        return null;
    }

    /** A chunk this line passes near has come in at full (the server thread; must not load or wait for a chunk). */
    default void loaded(ServerLevel level, Railways railways, Railways.Link link) {
    }

    /** Once a server tick. */
    default void tick(MinecraftServer server) {
    }

    /** The server has stopped: nothing of one world is kept for the next. */
    default void clear() {
    }

    /**
     * For the railways' survey ({@code -Dcityworld.probe=survey:rails:gen:<n>}): what the kit planned for this line,
     * and what its mod made of it. {@code cells}: where to write the kit's planned blocks, one a line, for a readback.
     */
    default List<String> survey(ServerLevel level, CityWorldGenerator context, Railways railways, Railways.Link link,
            java.nio.file.Path cells) {
        return List.of();
    }

    // --- the railways of CityWorld's own land: straight tracks (worldgen/CountryTrack) ---------------------------------

    /**
     * Whether the kit can lay this straight track (one it cannot is laid in vanilla rails). The same answer every time.
     * A kit that has no straight tracks answers no, and the railways of CityWorld's land are rails.
     */
    default boolean laysStraight(StraightTrack track) {
        return false;
    }

    /**
     * The kit's track in this chunk, at the end of the chunk's decoration (a generation worker): after the line's bed,
     * its stations and its level crossings have been drawn without this track's rails. Written into {@code chunk}
     * (the chunk being decorated, as {@code level} holds it), never past it.
     */
    default void drawStraight(CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk, StraightTrack track) {
    }

    /** What is wrong with the kit's layout of this straight track, or null (as {@link #check}). */
    default String checkStraight(StraightTrack track) {
        return null;
    }

    /** A chunk this straight track passes near has come in at full (the server thread; as {@link #loaded}). */
    default void loadedStraight(ServerLevel level, StraightTrack track) {
    }

    /** For the survey of CityWorld land's railways: as {@link #survey}, for one straight track. */
    default List<String> surveyStraight(ServerLevel level, CityWorldGenerator context, StraightTrack track,
            java.nio.file.Path cells, int index) {
        return List.of();
    }
}
