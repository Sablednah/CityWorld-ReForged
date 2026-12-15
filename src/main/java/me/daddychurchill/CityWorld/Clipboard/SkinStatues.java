package me.daddychurchill.CityWorld.Clipboard;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import me.daddychurchill.CityWorld.CityWorldMod;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Statues of players, built from their skins (7.4): one block for each pixel of a skin picture, in the nearest of
 * the common blocks ({@code cityworld/statue_palette.json}: wool, concrete, terracotta, planks, worked stone),
 * filled with black wool, on a round plinth. The owner's ask (2026-11-27): "can we make a block generator pixel=1
 * block nearest colour match (excluding rare blocks ...). We can then retire the schematics".
 *
 * <p>A skin is a {@code .png} as Minecraft saves one (64 by 64, or the old 64 by 32), named for the player:
 * CityWorld's own in {@code /cityworld/statues/} (listed in its {@code index.txt}: Sablednah, Ed Churchill and Technoblade), a server's in {@code
 * config/cityworld/statues/}. Each becomes a schematic named {@code statue_<name>} in the Roundabout and Park
 * families, as the hand-built statues were, so everything that works on a schematic works on it: turning, decay,
 * fit-outs, finds. A skin with the name of a bundled Roundabout or Park schematic takes that schematic's place.
 * Nothing is fetched: the picture is a file, so the same seed builds the same statue on every machine that has it.
 */
public final class SkinStatues {

    private SkinStatues() {}

    public static final String PREFIX = "statue_";
    private static final String ROOT = "/cityworld/statues/";
    /** The clip: a paved course, two courses of plinth, and the figure (32 tall, 16 across its arms, 8 through its head). */
    private static final int SIZE = 16, BASE = 3, TALL = BASE + 32;
    private static final String FILL = "minecraft:black_wool", PAVING = "minecraft:smooth_stone",
            PLINTH = "minecraft:stone_bricks";

    /** One skin: the statue's name, whether it is CityWorld's own, and the picture's bytes. */
    record Skin(String name, boolean bundled, byte[] png) {}

    private static Path folder() {
        try {
            return FMLPaths.CONFIGDIR.get().resolve("cityworld").resolve("statues");
        } catch (Throwable t) {
            return null; // FML not initialised (a plan-only probe): the folder is simply not read
        }
    }

    /** Creates the drop-in folder and a note in it, once. */
    public static void ensureFolder() {
        Path folder = folder();
        if (folder == null)
            return;
        try {
            Files.createDirectories(folder);
            Path readme = folder.resolve("README.txt");
            if (!Files.exists(readme))
                Files.writeString(readme, """
                        CityWorld statues

                        Put a player's skin here as <name>.png (the 64x64 picture Minecraft itself uses: the file you
                        upload at minecraft.net, or download from a skin site) and CityWorld builds a statue of it,
                        one block for each pixel, in roundabouts and parks of new chunks. It is found as
                        statue_<name>, and a statue_<name>.yml beside it may set what any schematic's .yml may
                        (OddsOfAppearance, Title, ...).

                        A skin named like one of CityWorld's own statues takes that statue's place.
                        """);
        } catch (IOException e) {
            CityWorldMod.LOGGER.warn("SkinStatues: could not prepare {}", folder, e);
        }
    }

    /** Every skin, CityWorld's first (in its index's order), then the folder's by name; a folder's wins a shared name. */
    static List<Skin> skins() {
        Map<String, Skin> found = new LinkedHashMap<>();
        try (InputStream in = SkinStatues.class.getResourceAsStream(ROOT + "index.txt")) {
            if (in != null)
                try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) {
                        line = line.trim();
                        if (!line.toLowerCase(Locale.ROOT).endsWith(".png"))
                            continue;
                        try (InputStream png = SkinStatues.class.getResourceAsStream(ROOT + line)) {
                            if (png != null)
                                found.put(nameOf(line), new Skin(nameOf(line), true, png.readAllBytes()));
                        }
                    }
                }
        } catch (IOException e) {
            CityWorldMod.LOGGER.warn("SkinStatues: failed to read the bundled skins", e);
        }
        Path folder = folder();
        if (folder != null && Files.isDirectory(folder))
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder, "*.png")) {
                List<Path> files = new ArrayList<>();
                stream.forEach(files::add);
                files.sort((a, b) -> a.getFileName().toString().compareToIgnoreCase(b.getFileName().toString()));
                for (Path file : files) {
                    String name = nameOf(file.getFileName().toString());
                    found.put(name, new Skin(name, false, Files.readAllBytes(file)));
                }
            } catch (IOException e) {
                CityWorldMod.LOGGER.warn("SkinStatues: failed to read {}", folder, e);
            }
        return new ArrayList<>(found.values());
    }

    private static String nameOf(String file) {
        String name = file.substring(0, file.length() - 4).toLowerCase(Locale.ROOT);
        StringBuilder out = new StringBuilder();
        for (char c : name.toCharArray())
            out.append(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' ? c : '_');
        return out.toString();
    }

    /** The sidecar of a statue with none of its own: as rare as the hand-built ones were, and named. */
    static byte[] sidecar(Skin skin) {
        Path folder = folder();
        if (!skin.bundled() && folder != null) {
            Path own = folder.resolve(PREFIX + skin.name() + ".yml");
            if (Files.exists(own))
                try {
                    return Files.readAllBytes(own);
                } catch (IOException e) {
                    CityWorldMod.LOGGER.warn("SkinStatues: could not read {}", own, e);
                }
        }
        String title = Character.toUpperCase(skin.name().charAt(0)) + skin.name().substring(1);
        return ("GroundLevelY: 0\nFlipableX: false\nFlipableZ: false\nOddsOfAppearance: 0.02\nBroadcastLocation: false\n"
                + "Decayable: true\nTitle: \"Statue of " + title + "\"\n").getBytes(StandardCharsets.UTF_8);
    }

    // ---- the palette ----------------------------------------------------------------------------------------

    private static volatile String[] paletteIds;
    private static volatile int[][] paletteRgb;

    private static void loadPalette() {
        if (paletteIds != null)
            return;
        List<String> ids = new ArrayList<>();
        List<int[]> rgb = new ArrayList<>();
        try (InputStream in = SkinStatues.class.getResourceAsStream("/cityworld/statue_palette.json")) {
            if (in != null) {
                JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (Map.Entry<String, JsonElement> e : root.entrySet()) {
                    // a block this game does not have (the table is one file for every version) is left out
                    if (me.daddychurchill.CityWorld.compat.Material.of(e.getKey()) == me.daddychurchill.CityWorld.compat.Material.AIR)
                        continue;
                    JsonArray c = e.getValue().getAsJsonArray();
                    ids.add(e.getKey());
                    rgb.add(new int[] { c.get(0).getAsInt(), c.get(1).getAsInt(), c.get(2).getAsInt() });
                }
            }
        } catch (IOException | RuntimeException e) {
            CityWorldMod.LOGGER.warn("SkinStatues: failed to read the palette", e);
        }
        if (ids.isEmpty()) {
            ids.add("minecraft:white_wool");
            rgb.add(new int[] { 234, 236, 237 });
        }
        paletteRgb = rgb.toArray(new int[0][]);
        paletteIds = ids.toArray(new String[0]);
    }

    /** The block nearest a colour, by the eye's weighting of red, green and blue. */
    static String nearest(int argb) {
        loadPalette();
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255, best = 0;
        long least = Long.MAX_VALUE;
        for (int i = 0; i < paletteRgb.length; i++) {
            int[] c = paletteRgb[i];
            long mean = (r + c[0]) / 2, dr = r - c[0], dg = g - c[1], db = b - c[2];
            long d = ((512 + mean) * dr * dr >> 8) + 4 * dg * dg + ((767 - mean) * db * db >> 8);
            if (d < least) {
                least = d;
                best = i;
            }
        }
        return paletteIds[best];
    }

    // ---- the figure -----------------------------------------------------------------------------------------

    /**
     * A block inside the figure, where no face shows. Never a painted pixel: those all come back opaque. It was -1
     * until 7.7.1, which is also opaque pure white (0xFFFFFFFF), so every pure-white pixel of a skin was built as the
     * black wool core (Technoblade's shirt; the first bundled skin with pure white in it).
     */
    static final int INSIDE = 0;

    /** The block a statue's cell takes for what {@link Part#pixel} answers there. */
    static String block(int pixel) {
        return pixel == INSIDE ? FILL : nearest(pixel);
    }

    /**
     * One box of the player model: where it stands in the figure (x across with the player's RIGHT at high x, y up,
     * z from the front), its size, where its faces lie on the skin and on the skin's second layer, and whether it is
     * read mirrored (an old skin's left limbs are its right ones turned over).
     */
    private record Part(int x, int y, int z, int w, int h, int d, int u, int v, int u2, int v2, boolean mirror) {

        /** The pixel a block of this box shows, or {@link #INSIDE} for a block inside it. lu from the player's right, lv from the top, ld from the front. */
        int pixel(BufferedImage skin, int lu, int lv, int ld) {
            int su = mirror ? w - 1 - lu : lu;
            int pu, pv;
            if (ld == 0) { // the front
                pu = d + su;
                pv = d + lv;
            } else if (ld == d - 1) { // the back, read from behind
                pu = d + w + d + (w - 1 - su);
                pv = d + lv;
            } else if (lu == 0 || lu == w - 1) { // a side: the right one's strip runs back to front, the left's front to back
                boolean right = (lu == 0) != mirror;
                pu = right ? d - 1 - ld : d + w + ld;
                pv = d + lv;
            } else if (lv == 0) { // the top
                pu = d + su;
                pv = d - 1 - ld;
            } else if (lv == h - 1) { // underneath
                pu = d + w + su;
                pv = d - 1 - ld;
            } else
                return INSIDE;
            if (u2 >= 0 && v2 + pv < skin.getHeight()) { // the second layer (a hat, a jacket), where it is painted
                int over = skin.getRGB(u2 + pu, v2 + pv);
                if ((over >>> 24) >= 128)
                    return over | 0xFF000000;
            }
            int base = skin.getRGB(u + pu, v + pv);
            return (base >>> 24) >= 128 ? base | 0xFF000000 : 0xFF000000;
        }
    }

    private static List<Part> parts(BufferedImage skin) {
        boolean old = skin.getHeight() < 64;
        // a slim skin's arms are three wide: the fourth column of its arm is not painted
        boolean slim = !old && (skin.getRGB(54, 20) >>> 24) == 0;
        int arm = slim ? 3 : 4;
        List<Part> parts = new ArrayList<>();
        // (a hat's layer painted solid from edge to edge is no hat: an old skin saved without transparency, which
        // the game also reads as bare-headed)
        boolean hat = false;
        for (int x = 32; x < 64 && !hat; x++)
            for (int y = 0; y < 16 && !hat; y++)
                hat = (skin.getRGB(x, y) >>> 24) < 128;
        parts.add(new Part(4, 24, 4, 8, 8, 8, 0, 0, hat ? 32 : -1, 0, false));                   // head
        parts.add(new Part(4, 12, 6, 8, 12, 4, 16, 16, old ? -1 : 16, 32, false));                // body
        parts.add(new Part(12, 12, 6, arm, 12, 4, 40, 16, old ? -1 : 40, 32, false));             // right arm
        parts.add(new Part(8, 0, 6, 4, 12, 4, 0, 16, old ? -1 : 0, 32, false));                   // right leg
        if (old) {
            parts.add(new Part(4 - arm, 12, 6, arm, 12, 4, 40, 16, -1, 0, true));                 // left arm
            parts.add(new Part(4, 0, 6, 4, 12, 4, 0, 16, -1, 0, true));                           // left leg
        } else {
            parts.add(new Part(4 - arm, 12, 6, arm, 12, 4, 32, 48, 48, 48, false));
            parts.add(new Part(4, 0, 6, 4, 12, 4, 16, 48, 0, 48, false));
        }
        return parts;
    }

    /** The statue as a structure file's bytes (what a {@code .nbt} holds), ready for {@link Clipboard#load}. */
    static byte[] template(Skin skin) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(skin.png()));
        if (image == null || image.getWidth() != 64 || (image.getHeight() != 64 && image.getHeight() != 32))
            throw new IOException("not a 64x64 (or 64x32) skin picture");
        String[][][] cells = new String[SIZE][TALL][SIZE];
        for (int x = 0; x < SIZE; x++)
            for (int z = 0; z < SIZE; z++) {
                cells[x][0][z] = PAVING;
                double dx = x - 7.5, dz = z - 7.5, far = dx * dx + dz * dz;
                if (far <= 5.3 * 5.3)
                    cells[x][1][z] = PLINTH;
                if (far <= 4.3 * 4.3)
                    cells[x][2][z] = PLINTH;
            }
        Map<Integer, String> picked = new HashMap<>();
        for (Part part : parts(image))
            for (int lu = 0; lu < part.w(); lu++)
                for (int lv = 0; lv < part.h(); lv++)
                    for (int ld = 0; ld < part.d(); ld++) {
                        int pixel = part.pixel(image, lu, lv, ld);
                        // the player's right is the high x of its box
                        int x = part.x() + part.w() - 1 - lu, y = BASE + part.y() + part.h() - 1 - lv, z = part.z() + ld;
                        cells[x][y][z] = pixel == INSIDE ? FILL : picked.computeIfAbsent(pixel, SkinStatues::nearest);
                    }
        Map<String, Integer> palette = new LinkedHashMap<>();
        ListTag blocks = new ListTag();
        for (int y = 0; y < TALL; y++)
            for (int z = 0; z < SIZE; z++)
                for (int x = 0; x < SIZE; x++) {
                    if (cells[x][y][z] == null)
                        continue;
                    CompoundTag block = new CompoundTag();
                    block.put("pos", ints(x, y, z));
                    block.putInt("state", palette.computeIfAbsent(cells[x][y][z], k -> palette.size()));
                    blocks.add(block);
                }
        ListTag states = new ListTag();
        // The game's own writer: 26.3 reads a palette state as {id, properties}, and a template stamped with this
        // version is not upgraded, so {Name} decoded as air and every statue stood as an empty plinth (owner's 26.3
        // Fabric world, 2026-12-15; NeoForge 26.3 the same).
        for (String id : palette.keySet())
            states.add(net.minecraft.nbt.NbtUtils.writeBlockState(
                    me.daddychurchill.CityWorld.compat.Material.of(id).getBlockState()));
        CompoundTag root = new CompoundTag();
        root.putInt("DataVersion", SharedConstants.WORLD_VERSION);
        root.put("size", ints(SIZE, TALL, SIZE));
        root.put("palette", states);
        root.put("blocks", blocks);
        root.put("entities", new ListTag());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, out);
        return out.toByteArray();
    }

    /** How many skins are read here: {CityWorld's own, the config folder's}. */
    public static int[] count() {
        int own = 0, folder = 0;
        for (Skin skin : skins())
            if (skin.bundled())
                own++;
            else
                folder++;
        return new int[] { own, folder };
    }

    /**
     * For the self-test: a skin painted here (white all over, a red face, a blue left leg on the second layer) is
     * built, read back as a schematic and looked at. Null when all is as it should be, else what is not.
     */
    public static String selfCheck() {
        try {
            BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
            for (int x = 0; x < 64; x++)
                for (int y = 0; y < 32; y++)
                    skin.setRGB(x, y, y < 16 && x >= 32 ? 0 : 0xFFFFFFFF); // the hat's layer left clear
            for (int x = 16; x < 48; x++)
                for (int y = 48; y < 64; y++)
                    skin.setRGB(x, y, 0xFFFFFFFF);
            for (int x = 8; x < 16; x++)
                for (int y = 8; y < 16; y++)
                    skin.setRGB(x, y, 0xFFB02E26); // the face
            for (int x = 0; x < 16; x++)
                for (int y = 48; y < 64; y++)
                    skin.setRGB(x, y, 0xFF3C44AA); // the left leg's second layer
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(skin, "png", png);
            Skin made = new Skin("selftest", true, png.toByteArray());
            Clipboard clip = Clipboard.load(PREFIX + made.name(), PasteProvider.SchematicFamily.ROUNDABOUT, "selftest.nbt",
                    new ByteArrayInputStream(template(made)), new ByteArrayInputStream(sidecar(made)));
            if (clip.sizeX != SIZE || clip.sizeY != TALL || clip.sizeZ != SIZE)
                return "a statue is " + clip.sizeX + " x " + clip.sizeY + " x " + clip.sizeZ;
            if (!"Statue of Selftest".equals(clip.title))
                return "a statue's title is " + clip.title;
            List<Part> parts = parts(skin);
            Part head = parts.get(0), leg = parts.get(parts.size() - 1);
            // through block(), as the statue is built: the white crown read as "inside" (black wool) until 7.7.1, and a
            // check that asked nearest() alone could not see it
            String face = block(head.pixel(skin, 3, 3, 0)), crown = block(head.pixel(skin, 3, 0, 3)),
                    shin = block(leg.pixel(skin, 1, 6, 0));
            if (!face.contains("red") || !crown.contains("white") && !crown.contains("snow") && !crown.contains("quartz")
                    || !shin.contains("blue"))
                return "a face of " + face + ", a crown of " + crown + ", a shin of " + shin;
            if (head.pixel(skin, 3, 3, 3) != INSIDE)
                return "the middle of a head is not inside it";
            return null;
        } catch (IOException | RuntimeException e) {
            return e.toString();
        }
    }

    private static ListTag ints(int a, int b, int c) {
        ListTag list = new ListTag();
        list.add(IntTag.valueOf(a));
        list.add(IntTag.valueOf(b));
        list.add(IntTag.valueOf(c));
        return list;
    }
}
