package me.daddychurchill.CityWorld.integration;

import java.util.List;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;

import me.daddychurchill.CityWorld.CityWorldGenerator;

/**
 * A train mod's own track for the subway ({@code Support/Subway}), in place of its rails: the same tunnels, halls and
 * loops, drawn without rails, powered rails, redstone, stops or parked trains, and the mod's track laid in them
 * ({@link MetroKits}). A kit that is a {@link TrackKit} as well is found among {@link TrackKits#kits()} by its id.
 * Like a {@link TrackKit} it is a pure function of the line ({@link MetroLine}) where it draws, must never read the real
 * level from {@link #drawMetro}, and must not need its mod's classes to load.
 */
public interface MetroKit {

    /** The kit's name, as {@code subways.track} gives it. */
    String id();

    /** Whether the mod is installed and its blocks were found. */
    boolean available();

    /**
     * The kit's track of this line in this chunk, at the end of the chunk's decoration (a generation worker), after the
     * subway has been drawn without rails: written into {@code chunk} (the chunk being decorated), never past it.
     */
    void drawMetro(CityWorldGenerator context, WorldGenLevel level, ChunkAccess chunk, MetroLine line);

    /** What is wrong with the kit's own layout of this line, or null (the kit's arithmetic: asked without the mod too). */
    String checkMetro(MetroLine line);

    /** A chunk of this line has come in at full (the server thread: must not load or wait for a chunk). */
    void loadedMetro(ServerLevel level, MetroLine line);

    /**
     * For the subway's survey ({@code -Dcityworld.probe=survey:metro}): what the kit planned for this line and what its
     * mod made of it. {@code cells}: a file to append the kit's planned blocks to, one a line, for a readback.
     */
    List<String> surveyMetro(ServerLevel level, CityWorldGenerator context, MetroLine line, java.nio.file.Path cells);

    /** Whether the line is still being handed to the mod (the survey waits). */
    boolean inHandMetro(MetroLine line);
}
