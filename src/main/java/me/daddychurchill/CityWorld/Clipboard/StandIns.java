package me.daddychurchill.CityWorld.Clipboard;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import me.daddychurchill.CityWorld.CityWorldMod;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;

/**
 * A schematic drawn in a newer Minecraft, read by an older one (7.4). Vanilla can upgrade a structure but not bring
 * one down: a block this game does not have loads as air, and nothing says so, so a church of pale oak, shelves and
 * tuff bricks stood on 1.20.1 as a third of a church. Here every block a schematic names that this game lacks is
 * swapped for the nearest it has, by the rules in {@code cityworld/schematic_standins.json} (in the jar; the same
 * file on every line), and the first time a schematic needs it the log says what was swapped and what, having no
 * stand-in, was left out. A schematic whose blocks all exist is not touched and nothing is logged: on the newest
 * line everything loads as drawn.
 */
final class StandIns {

    private StandIns() {
    }

    private record Rule(String before, String after, String toBefore, String toAfter, boolean wild, boolean toWild,
            List<String> keep,
            Map<String, String> set, boolean dropData) {
        /** The id this rule turns {@code name} into, or null when it is not this rule's. */
        String apply(String name) {
            if (!wild)
                return name.equals(before) ? toBefore : null;
            if (name.length() < before.length() + after.length() || !name.startsWith(before) || !name.endsWith(after))
                return null;
            // a "to" with no * is the whole answer (every copper trapdoor is an iron one)
            return toWild ? toBefore + name.substring(before.length(), name.length() - after.length()) + toAfter : toBefore;
        }
    }

    private static volatile List<Rule> rules;
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();
    /** The schematic being read on this thread, for the log line (Clipboard.load sets it). */
    static final ThreadLocal<String> READING = new ThreadLocal<>();

    private static List<Rule> rules() {
        List<Rule> have = rules;
        if (have != null)
            return have;
        List<Rule> out = new ArrayList<>();
        try (var in = StandIns.class.getResourceAsStream("/cityworld/schematic_standins.json")) {
            if (in != null) {
                JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (JsonElement e : root.getAsJsonArray("rules")) {
                    JsonObject r = e.getAsJsonObject();
                    String from = r.get("from").getAsString(), to = r.get("to").getAsString();
                    int star = from.indexOf('*'), toStar = to.indexOf('*');
                    List<String> keep = null;
                    if (r.has("keep")) {
                        keep = new ArrayList<>();
                        for (JsonElement k : r.getAsJsonArray("keep"))
                            keep.add(k.getAsString());
                    }
                    Map<String, String> set = new LinkedHashMap<>();
                    if (r.has("set"))
                        for (var s : r.getAsJsonObject("set").entrySet())
                            set.put(s.getKey(), s.getValue().getAsString());
                    out.add(new Rule(star < 0 ? from : from.substring(0, star), star < 0 ? "" : from.substring(star + 1),
                            toStar < 0 ? to : to.substring(0, toStar), toStar < 0 ? "" : to.substring(toStar + 1), star >= 0,
                            toStar >= 0, keep, set, r.has("drop_data") && r.get("drop_data").getAsBoolean()));
                }
            }
        } catch (Exception e) {
            CityWorldMod.LOGGER.warn("CityWorld schematics: could not read the stand-in rules: {}", e.toString());
        }
        return rules = List.copyOf(out);
    }

    /** The data version of Minecraft 1.21.5, from which a sign keeps a line as plain text and not as JSON in a string. */
    private static final int PLAIN_SIGN_TEXT = 4325;

    /**
     * A sign written by 1.21.5 or later, read by an older game: its lines are plain text (or a compound), which the
     * older game reads as broken JSON and shows blank. Each is rewritten as the JSON text that game expects. Nothing
     * to do on a game that is itself 1.21.5 or later.
     */
    private static void signs(CompoundTag tag, int dataVersion) {
        if (dataVersion < PLAIN_SIGN_TEXT || net.minecraft.SharedConstants.WORLD_VERSION >= PLAIN_SIGN_TEXT)
            return;
        ListTag list = tag.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag nbt = list.getCompound(i).getCompound("nbt");
            for (String side : new String[] { "front_text", "back_text" }) {
                if (!nbt.contains(side, net.minecraft.nbt.Tag.TAG_COMPOUND))
                    continue;
                CompoundTag text = nbt.getCompound(side);
                if (!(text.get("messages") instanceof ListTag lines))
                    continue;
                ListTag fixed = new ListTag();
                for (int k = 0; k < lines.size(); k++) {
                    String line = lines.get(k) instanceof CompoundTag c ? c.getString("text") : lines.get(k).getAsString();
                    boolean json = line.startsWith("{") || line.startsWith("\"") || line.startsWith("[");
                    fixed.add(net.minecraft.nbt.StringTag.valueOf(json ? line
                            : "{\"text\":" + new com.google.gson.JsonPrimitive(line) + "}"));
                }
                text.put("messages", fixed);
                text.remove("filtered_messages");
            }
        }
    }

    private static boolean exists(HolderGetter<Block> blocks, String name) {
        ResourceLocation id = ResourceLocation.tryParse(name);
        return id != null && blocks.get(ResourceKey.create(Registries.BLOCK, id)).isPresent();
    }

    /**
     * Swaps, in a structure tag's palette, every block this game does not have for its stand-in, and logs it once
     * for the schematic. Answers the same tag (changed in place).
     */
    static CompoundTag apply(CompoundTag tag, int dataVersion, HolderGetter<Block> blocks) {
        List<ListTag> palettes = new ArrayList<>();
        if (tag.contains("palette", net.minecraft.nbt.Tag.TAG_LIST))
            palettes.add(tag.getList("palette", net.minecraft.nbt.Tag.TAG_COMPOUND));
        if (tag.contains("palettes", net.minecraft.nbt.Tag.TAG_LIST)) {
            ListTag all = tag.getList("palettes", net.minecraft.nbt.Tag.TAG_LIST);
            for (int i = 0; i < all.size(); i++)
                palettes.add(all.getList(i));
        }
        if (palettes.isEmpty())
            return tag;
        ListTag first = palettes.get(0);
        // which palette entries are of a block this game lacks, and what each becomes (null: nothing stands in)
        Map<Integer, String> missing = new TreeMap<>();
        Set<Integer> dropData = new java.util.HashSet<>();
        Map<Integer, String> was = new TreeMap<>();
        for (ListTag palette : palettes)
            for (int i = 0; i < palette.size(); i++) {
                CompoundTag entry = palette.getCompound(i);
                String name = entry.getString("Name");
                if (name.isEmpty() || Templates.isAir(name) || exists(blocks, name))
                    continue;
                String now = name;
                CompoundTag props = entry.getCompound("Properties").copy();
                boolean drop = false;
                for (int turn = 0; turn < 4 && !exists(blocks, now); turn++) {
                    String next = null;
                    for (Rule rule : rules()) {
                        next = rule.apply(now);
                        if (next == null)
                            continue;
                        if (rule.keep() != null)
                            for (String key : List.copyOf(props.getAllKeys()))
                                if (!rule.keep().contains(key))
                                    props.remove(key);
                        rule.set().forEach(props::putString);
                        drop |= rule.dropData();
                        break;
                    }
                    if (next == null)
                        break;
                    now = next;
                }
                boolean found = exists(blocks, now);
                if (palette == first) {
                    was.put(i, name);
                    missing.put(i, found ? now : null);
                    if (!found || drop)
                        dropData.add(i);
                }
                if (found) {
                    entry.putString("Name", now);
                    if (props.isEmpty())
                        entry.remove("Properties");
                    else
                        entry.put("Properties", props);
                }
            }
        signs(tag, dataVersion);
        if (was.isEmpty())
            return tag;
        // count them, and leave behind the data of a block that became another kind of block
        Map<String, Integer> swapped = new TreeMap<>(), lost = new TreeMap<>();
        ListTag list = tag.getList("blocks", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag block = list.getCompound(i);
            int state = block.contains("state") ? block.getInt("state") : -1;
            String name = was.get(state);
            if (name == null)
                continue;
            String to = missing.get(state);
            String shortName = name.replace("minecraft:", "");
            if (to == null)
                lost.merge(shortName, 1, Integer::sum);
            else
                swapped.merge(shortName + " -> " + to.replace("minecraft:", ""), 1, Integer::sum);
            if (dropData.contains(state))
                block.remove("nbt");
        }
        String name = READING.get() == null ? "a schematic" : "'" + READING.get() + "'";
        if (LOGGED.add(name + swapped.keySet() + lost.keySet())) {
            StringBuilder line = new StringBuilder();
            swapped.forEach((k, n) -> line.append(line.length() == 0 ? "" : ", ").append(k).append(" x").append(n));
            if (!swapped.isEmpty())
                CityWorldMod.LOGGER.info("CityWorld schematic {} names blocks this Minecraft does not have (it was saved by data "
                        + "version {}): {} block(s) stand in for them: {}", name, dataVersion,
                        swapped.values().stream().mapToInt(Integer::intValue).sum(), line);
            if (!lost.isEmpty()) {
                StringBuilder gone = new StringBuilder();
                lost.forEach((k, n) -> gone.append(gone.length() == 0 ? "" : ", ").append(k).append(" x").append(n));
                CityWorldMod.LOGGER.warn("CityWorld schematic {}: {} block(s) with no stand-in were left out: {}", name,
                        lost.values().stream().mapToInt(Integer::intValue).sum(), gone);
            }
        }
        return tag;
    }
}
